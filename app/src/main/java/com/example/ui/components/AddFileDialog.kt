package com.example.ui.components

import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.FileCategory
import com.example.data.repository.DownloadHelper
import com.example.ui.theme.OdiopeBorder
import com.example.ui.theme.OdiopeBorderLight
import com.example.ui.theme.OdiopePrimary
import com.example.ui.theme.OdiopePrimaryGlow
import com.example.ui.theme.OdiopeSecondary
import com.example.ui.theme.OdiopeSurface
import com.example.ui.theme.OdiopeSurfaceVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@Composable
fun AddFileDialog(
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        publicUrl: String,
        fileSizeFormatted: String,
        category: FileCategory,
        extension: String,
        uploader: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var publicUrl by remember { mutableStateOf("") }
    var fileSizeFormatted by remember { mutableStateOf("12.5 MB") }
    var selectedCategory by remember { mutableStateOf(FileCategory.SOFTWARE) }
    var extension by remember { mutableStateOf("APK") }
    var uploader by remember { mutableStateOf("Public Contributor") }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val localFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val (displayName, sizeBytes) = withContext(Dispatchers.IO) {
                    var name = "shared_file"
                    var size = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            if (nameIdx != -1) name = cursor.getString(nameIdx) ?: name
                            if (sizeIdx != -1) size = cursor.getLong(sizeIdx)
                        }
                    }
                    val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val targetDir = File(context.filesDir, "downloads")
                    if (!targetDir.exists()) targetDir.mkdirs()
                    val destFile = File(targetDir, safeName)
                    var copiedBytes = 0L
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var r: Int
                            while (input.read(buf).also { r = it } != -1) {
                                output.write(buf, 0, r)
                                copiedBytes += r
                            }
                        }
                    }
                    safeName to if (size > 0) size else copiedBytes
                }

                val ext = displayName.substringAfterLast('.', "BIN").uppercase(Locale.ROOT)
                title = displayName.substringBeforeLast('.').ifBlank { displayName }
                extension = ext
                fileSizeFormatted = DownloadHelper.formatBytes(sizeBytes)
                publicUrl = "local://$displayName"
                selectedCategory = when (ext.lowercase(Locale.ROOT)) {
                    "png", "jpg", "jpeg", "webp" -> FileCategory.WALLPAPERS
                    "mp3", "wav", "ogg", "mp4" -> FileCategory.MEDIA
                    "zip", "7z", "tar", "gz" -> FileCategory.ARCHIVES
                    "pdf", "md", "txt", "doc", "docx" -> FileCategory.DOCUMENTS
                    else -> FileCategory.SOFTWARE
                }
                if (description.isBlank()) {
                    description = "Imported from device via Android Storage Access Framework ($fileSizeFormatted)."
                }
                errorMessage = null
                Toast.makeText(context, "Loaded local file: $displayName", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                errorMessage = "Could not import local file: ${e.message}"
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = OdiopeSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, OdiopeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .testTag("upload_file_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(OdiopePrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = null,
                                tint = OdiopePrimaryGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Share Public File",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "No login required • Free download",
                                style = MaterialTheme.typography.bodySmall,
                                color = OdiopeSecondary
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Quick Presets Helper
                Text(
                    text = "Quick Presets:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PresetChip(
                        label = "Alpine Linux",
                        onClick = {
                            title = "Alpine Linux Virtual v3.20 ISO"
                            publicUrl = "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/x86_64/alpine-virt-3.20.0-x86_64.iso"
                            fileSizeFormatted = "58.0 MB"
                            selectedCategory = FileCategory.SOFTWARE
                            extension = "ISO"
                        }
                    )
                    PresetChip(
                        label = "Lofi Beat WAV",
                        onClick = {
                            title = "Chill Horizon Synth Beat"
                            publicUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3"
                            fileSizeFormatted = "5.6 MB"
                            selectedCategory = FileCategory.MEDIA
                            extension = "MP3"
                        }
                    )
                    PresetChip(
                        label = "Dev Book PDF",
                        onClick = {
                            title = "Rust Programming Language Reference"
                            publicUrl = "https://doc.rust-lang.org/book/"
                            fileSizeFormatted = "8.2 MB"
                            selectedCategory = FileCategory.DOCUMENTS
                            extension = "PDF"
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { localFilePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_local_file_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = OdiopePrimaryGlow),
                    border = BorderStroke(1.dp, OdiopeBorderLight),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pick File from Device (No Permission Needed)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Title Input
                StyledTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "File Title *",
                    placeholder = "e.g. My Open Source Tool"
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Public URL Input
                StyledTextField(
                    value = publicUrl,
                    onValueChange = {
                        publicUrl = it
                        // Auto-extract extension if applicable
                        val clean = it.substringBefore('?').substringBefore('#')
                        val lastDot = clean.lastIndexOf('.')
                        if (lastDot != -1 && lastDot < clean.length - 1) {
                            extension = clean.substring(lastDot + 1).uppercase()
                        }
                    },
                    label = "Public Download URL *",
                    placeholder = "https://..."
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Category & Extension Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Category Selector Box
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(OdiopeSurfaceVariant)
                                    .border(1.dp, OdiopeBorderLight, RoundedCornerShape(10.dp))
                                    .clickable { categoryDropdownExpanded = true }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = selectedCategory.label,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            DropdownMenu(
                                expanded = categoryDropdownExpanded,
                                onDismissRequest = { categoryDropdownExpanded = false },
                                modifier = Modifier.background(OdiopeSurface)
                            ) {
                                FileCategory.values().filter { it != FileCategory.ALL && it != FileCategory.OFFLINE }.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label, color = Color.White) },
                                        onClick = {
                                            selectedCategory = cat
                                            categoryDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Extension Input
                    Column(modifier = Modifier.width(90.dp)) {
                        Text(
                            text = "Extension",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StyledTextField(
                            value = extension,
                            onValueChange = { extension = it.uppercase() },
                            label = "",
                            placeholder = "APK"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Size & Uploader Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "File Size",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StyledTextField(
                            value = fileSizeFormatted,
                            onValueChange = { fileSizeFormatted = it },
                            label = "",
                            placeholder = "e.g. 15.0 MB"
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Uploader",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StyledTextField(
                            value = uploader,
                            onValueChange = { uploader = it },
                            label = "",
                            placeholder = "Your Name / Handle"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Description Input
                StyledTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    placeholder = "Describe what this file is for…",
                    maxLines = 3
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Submit Button
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            errorMessage = "Please enter a file title"
                            return@Button
                        }
                        if (publicUrl.isBlank() || (!publicUrl.startsWith("http") && !publicUrl.startsWith("local://"))) {
                            errorMessage = "Please enter a valid HTTP/HTTPS URL or pick a local file"
                            return@Button
                        }
                        onSubmit(
                            title,
                            description,
                            publicUrl,
                            fileSizeFormatted,
                            selectedCategory,
                            extension,
                            uploader
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("submit_upload_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OdiopePrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Publish to Public Library",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(OdiopeSurfaceVariant)
            .border(1.dp, OdiopeBorderLight, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OdiopePrimaryGlow
        )
    }
}

@Composable
private fun StyledTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    maxLines: Int = 1
) {
    Column {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            },
            maxLines = maxLines,
            singleLine = maxLines == 1,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = OdiopeSurfaceVariant,
                unfocusedContainerColor = OdiopeSurfaceVariant,
                focusedBorderColor = OdiopePrimary,
                unfocusedBorderColor = OdiopeBorderLight,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )
    }
}
