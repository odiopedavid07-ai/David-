package com.example.data.repository

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgress
import com.example.data.model.DownloadStatus
import com.example.data.model.PublicFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

class DownloadHelper(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val scope: CoroutineScope
) {
    companion object {
        const val DOWNLOAD_CHANNEL_ID = "odiope_downloads_complete"
        const val DOWNLOAD_PROGRESS_CHANNEL_ID = "odiope_downloads_progress"

        fun formatBytes(bytes: Long): String {
            return when {
                bytes >= 1024L * 1024L * 1024L ->
                    String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L ->
                    String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024L ->
                    String.format(Locale.US, "%.1f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }

    init {
        ensureNotificationChannels()
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val completeChannel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                "Download Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when ODIOPE file downloads finish or fail"
                enableLights(true)
                enableVibration(true)
            }
            val progressChannel = NotificationChannel(
                DOWNLOAD_PROGRESS_CHANNEL_ID,
                "Active Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live download progress bars"
                setShowBadge(false)
            }
            manager.createNotificationChannels(listOf(completeChannel, progressChannel))
        }
    }

    fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun createOpenDownloadsPendingIntent(requestCode: Int): PendingIntent {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_downloads", true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun postDownloadProgressNotification(
        fileId: String,
        fileTitle: String,
        progressPercent: Int,
        detailText: String
    ) {
        if (!canPostNotifications()) return
        try {
            val notifId = fileId.hashCode()
            val notification = NotificationCompat.Builder(context, DOWNLOAD_PROGRESS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_download)
                .setColor(0xFF3988FF.toInt())
                .setContentTitle("Downloading $fileTitle")
                .setContentText(detailText)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progressPercent.coerceIn(0, 100), progressPercent <= 0)
                .setContentIntent(createOpenDownloadsPendingIntent(notifId))
                .build()
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Notification permission denied by user
        }
    }

    private fun postDownloadCompleteNotification(fileId: String, fileTitle: String, sizeLabel: String) {
        if (!canPostNotifications()) return
        try {
            val manager = NotificationManagerCompat.from(context)
            val progressNotifId = fileId.hashCode()
            manager.cancel(progressNotifId)

            val completeNotifId = progressNotifId + 1
            val notification = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_download)
                .setColor(0xFF00E599.toInt())
                .setContentTitle("Download complete")
                .setContentText("$fileTitle ($sizeLabel) • Tap to open")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(createOpenDownloadsPendingIntent(completeNotifId))
                .build()
            manager.notify(completeNotifId, notification)
        } catch (_: SecurityException) {
            // Notification permission denied by user
        }
    }

    private fun postDownloadFailedNotification(fileId: String, fileTitle: String, reason: String) {
        if (!canPostNotifications()) return
        try {
            val manager = NotificationManagerCompat.from(context)
            val progressNotifId = fileId.hashCode()
            manager.cancel(progressNotifId)

            val failNotifId = progressNotifId + 2
            val notification = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_download)
                .setColor(0xFFFF5A79.toInt())
                .setContentTitle("Download failed: $fileTitle")
                .setContentText(reason)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(createOpenDownloadsPendingIntent(failNotifId))
                .build()
            manager.notify(failNotifId, notification)
        } catch (_: SecurityException) {
            // Notification permission denied by user
        }
    }

    fun sendTestNotification(): Boolean {
        ensureNotificationChannels()
        if (!canPostNotifications()) return false
        return try {
            val testNotifId = 902026
            val notification = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_download)
                .setColor(0xFF3988FF.toInt())
                .setContentTitle("ODIOPE Notifications Active")
                .setContentText("You will receive instant alerts when files finish downloading.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(createOpenDownloadsPendingIntent(testNotifId))
                .build()
            NotificationManagerCompat.from(context).notify(testNotifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _activeDownloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val activeDownloads = _activeDownloads.asStateFlow()

    fun startDownload(file: PublicFile, onCompleted: (() -> Unit)? = null) {
        val assetPath = file.localAssetPath
        if (file.isOfflineBundled && !assetPath.isNullOrBlank()) {
            extractBundledOfflineAsset(file, assetPath, onCompleted)
            return
        }

        if (file.publicUrl.startsWith("local://")) {
            exportLocalImportedFile(file, onCompleted)
            return
        }

        val fileId = file.id
        val mimeType = resolveMimeType(file.extension)

        scope.launch(Dispatchers.IO) {
            if (!isNetworkAvailable()) {
                markFailed(file, "No internet connection. Try an Offline Ready file or reconnect.")
                return@launch
            }

            updateDownloadState(
                DownloadProgress(
                    downloadId = System.currentTimeMillis(),
                    fileId = fileId,
                    title = file.title,
                    progressPercent = 0,
                    bytesDownloaded = 0,
                    totalBytes = file.fileSizeBytes.coerceAtLeast(1024L * 1024L),
                    status = DownloadStatus.DOWNLOADING
                )
            )

            try {
                val request = Request.Builder()
                    .url(file.publicUrl)
                    .header("User-Agent", "ODIOPE-Android/1.0")
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        markFailed(file, "Server returned HTTP ${response.code}")
                        return@launch
                    }

                    val body = response.body
                    if (body == null) {
                        markFailed(file, "Empty response from server")
                        return@launch
                    }

                    val responseType = response.header("Content-Type")?.lowercase(Locale.ROOT) ?: ""
                    val extLower = file.extension.lowercase(Locale.ROOT)
                    if (responseType.contains("text/html") && extLower !in setOf("html", "htm")) {
                        markFailed(file, "URL points to a web page instead of a direct .$extLower file")
                        return@launch
                    }

                    val contentLength = body.contentLength().let { if (it > 0) it else file.fileSizeBytes }
                    val targetDir = File(context.filesDir, "downloads")
                    if (!targetDir.exists()) targetDir.mkdirs()

                    val safeFileName = file.title.replace(Regex("[^a-zA-Z0-9._-]"), "_") +
                        (if (file.extension.isNotBlank()) ".$extLower" else "")
                    val targetFile = File(targetDir, safeFileName)
                    val tempFile = File(targetDir, "$safeFileName.part")

                    var totalRead = 0L
                    val buffer = ByteArray(16 * 1024)
                    val startTime = System.currentTimeMillis()
                    var lastUiUpdate = 0L
                    var lastNotifUpdate = 0L

                    postDownloadProgressNotification(
                        fileId = fileId,
                        fileTitle = file.title,
                        progressPercent = 0,
                        detailText = "Starting download (${file.fileSizeFormatted})"
                    )

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                totalRead += read

                                val now = System.currentTimeMillis()
                                if (now - lastUiUpdate >= 120L) {
                                    lastUiUpdate = now
                                    val elapsedSec = (now - startTime) / 1000.0
                                    val speed = if (elapsedSec > 0) (totalRead / 1024.0) / elapsedSec else 0.0
                                    val percent = if (contentLength > 0) {
                                        ((totalRead * 100) / contentLength).toInt().coerceIn(0, 99)
                                    } else {
                                        50
                                    }

                                    updateDownloadState(
                                        DownloadProgress(
                                            downloadId = startTime,
                                            fileId = fileId,
                                            title = file.title,
                                            progressPercent = percent,
                                            bytesDownloaded = totalRead,
                                            totalBytes = contentLength.coerceAtLeast(totalRead),
                                            speedKbps = speed,
                                            status = DownloadStatus.DOWNLOADING
                                        )
                                    )

                                    if (now - lastNotifUpdate >= 600L) {
                                        lastNotifUpdate = now
                                        postDownloadProgressNotification(
                                            fileId = fileId,
                                            fileTitle = file.title,
                                            progressPercent = percent,
                                            detailText = "$percent% • ${formatBytes(totalRead)} / ${formatBytes(contentLength.coerceAtLeast(totalRead))}"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (targetFile.exists()) {
                        targetFile.delete()
                    }
                    tempFile.renameTo(targetFile)

                    saveToPublicDownloads(targetFile, safeFileName, mimeType)

                    val localUri = targetFile.absolutePath
                    updateDownloadState(
                        DownloadProgress(
                            downloadId = startTime,
                            fileId = fileId,
                            title = file.title,
                            progressPercent = 100,
                            bytesDownloaded = totalRead,
                            totalBytes = totalRead,
                            status = DownloadStatus.COMPLETED,
                            localUri = localUri
                        )
                    )

                    downloadDao.insertDownload(
                        DownloadEntity(
                            fileId = file.id,
                            title = file.title,
                            publicUrl = file.publicUrl,
                            localUri = localUri,
                            fileSizeFormatted = file.fileSizeFormatted,
                            downloadedAt = System.currentTimeMillis(),
                            status = "COMPLETED"
                        )
                    )

                    postDownloadCompleteNotification(file.id, file.title, formatBytes(totalRead))

                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Downloaded: ${file.title}", Toast.LENGTH_SHORT).show()
                        onCompleted?.invoke()
                    }
                }
            } catch (e: Exception) {
                markFailed(file, "Network unavailable or blocked (${e.javaClass.simpleName})")
            }
        }
    }

    private fun extractBundledOfflineAsset(
        file: PublicFile,
        assetPath: String,
        onCompleted: (() -> Unit)?
    ) {
        scope.launch(Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            try {
                val targetDir = File(context.filesDir, "downloads")
                if (!targetDir.exists()) targetDir.mkdirs()

                val fileName = assetPath.substringAfterLast('/')
                val targetFile = File(targetDir, fileName)
                val totalBytes = file.fileSizeBytes.coerceAtLeast(1024L)

                updateDownloadState(
                    DownloadProgress(
                        downloadId = startTime,
                        fileId = file.id,
                        title = file.title,
                        progressPercent = 15,
                        bytesDownloaded = 0L,
                        totalBytes = totalBytes,
                        speedKbps = 8500.0,
                        status = DownloadStatus.DOWNLOADING
                    )
                )

                var totalCopied = 0L
                val buffer = ByteArray(32 * 1024)
                context.assets.open(assetPath).use { input ->
                    FileOutputStream(targetFile).use { output ->
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            totalCopied += read
                        }
                    }
                }

                // Short smooth progress feedback for offline extraction
                updateDownloadState(
                    DownloadProgress(
                        downloadId = startTime,
                        fileId = file.id,
                        title = file.title,
                        progressPercent = 65,
                        bytesDownloaded = totalCopied / 2,
                        totalBytes = totalCopied.coerceAtLeast(1L),
                        speedKbps = 12400.0,
                        status = DownloadStatus.DOWNLOADING
                    )
                )
                delay(160)

                // Also export to Android public Downloads collection on Android 10+ (scoped storage, zero permission)
                saveToPublicDownloads(targetFile, fileName, resolveMimeType(file.extension))

                val localUri = targetFile.absolutePath
                updateDownloadState(
                    DownloadProgress(
                        downloadId = startTime,
                        fileId = file.id,
                        title = file.title,
                        progressPercent = 100,
                        bytesDownloaded = totalCopied,
                        totalBytes = totalCopied,
                        status = DownloadStatus.COMPLETED,
                        localUri = localUri
                    )
                )

                downloadDao.insertDownload(
                    DownloadEntity(
                        fileId = file.id,
                        title = file.title,
                        publicUrl = file.publicUrl,
                        localUri = localUri,
                        fileSizeFormatted = formatBytes(totalCopied),
                        downloadedAt = System.currentTimeMillis(),
                        status = "COMPLETED"
                    )
                )

                postDownloadCompleteNotification(file.id, file.title, formatBytes(totalCopied))

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Saved offline: $fileName", Toast.LENGTH_SHORT).show()
                    onCompleted?.invoke()
                }
            } catch (e: Exception) {
                markFailed(file, e.message ?: "Could not extract offline asset")
            }
        }
    }

    private fun exportLocalImportedFile(
        file: PublicFile,
        onCompleted: (() -> Unit)?
    ) {
        scope.launch(Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            try {
                val fileName = file.publicUrl.removePrefix("local://")
                val sourceFile = File(File(context.filesDir, "downloads"), fileName)
                if (!sourceFile.exists()) {
                    markFailed(file, "Local file not found in app storage")
                    return@launch
                }
                val fileSize = sourceFile.length()
                saveToPublicDownloads(sourceFile, fileName, resolveMimeType(file.extension))

                val localUri = sourceFile.absolutePath
                updateDownloadState(
                    DownloadProgress(
                        downloadId = startTime,
                        fileId = file.id,
                        title = file.title,
                        progressPercent = 100,
                        bytesDownloaded = fileSize,
                        totalBytes = fileSize,
                        status = DownloadStatus.COMPLETED,
                        localUri = localUri
                    )
                )

                downloadDao.insertDownload(
                    DownloadEntity(
                        fileId = file.id,
                        title = file.title,
                        publicUrl = file.publicUrl,
                        localUri = localUri,
                        fileSizeFormatted = formatBytes(fileSize),
                        downloadedAt = System.currentTimeMillis(),
                        status = "COMPLETED"
                    )
                )

                postDownloadCompleteNotification(file.id, file.title, formatBytes(fileSize))

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Saved to Downloads: $fileName", Toast.LENGTH_SHORT).show()
                    onCompleted?.invoke()
                }
            } catch (e: Exception) {
                markFailed(file, e.message ?: "Could not export local file")
            }
        }
    }

    private fun saveToPublicDownloads(sourceFile: File, displayName: String, mimeType: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ODIOPE")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (_: Exception) {
                // Internal filesDir copy already succeeded and works via FileProvider
            }
        } else {
            val hasLegacyStorage = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasLegacyStorage) return
            try {
                @Suppress("DEPRECATION")
                val downloadsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val odiopeDir = File(downloadsRoot, "ODIOPE")
                if (!odiopeDir.exists()) odiopeDir.mkdirs()
                val publicFile = File(odiopeDir, displayName)
                sourceFile.inputStream().use { input ->
                    FileOutputStream(publicFile).use { out -> input.copyTo(out) }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(publicFile.absolutePath),
                    arrayOf(mimeType),
                    null
                )
            } catch (_: Exception) {
                // Internal filesDir copy already succeeded and works via FileProvider
            }
        }
    }

    private suspend fun markFailed(file: PublicFile, reason: String) {
        updateDownloadState(
            DownloadProgress(
                downloadId = System.currentTimeMillis(),
                fileId = file.id,
                title = file.title,
                progressPercent = 0,
                bytesDownloaded = 0,
                totalBytes = file.fileSizeBytes,
                status = DownloadStatus.FAILED,
                errorMessage = reason
            )
        )
        postDownloadFailedNotification(file.id, file.title, reason)
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Download failed: $reason", Toast.LENGTH_LONG).show()
        }
    }

    private fun updateDownloadState(progress: DownloadProgress) {
        val map = _activeDownloads.value.toMutableMap()
        map[progress.fileId] = progress
        _activeDownloads.value = map
    }

    fun openFile(context: Context, localUri: String?) {
        if (localUri.isNullOrBlank()) {
            Toast.makeText(context, "File path not available", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val file = File(localUri)
            if (!file.exists()) {
                Toast.makeText(context, "Downloaded file no longer exists", Toast.LENGTH_SHORT).show()
                return
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val extension = file.extension.lowercase(Locale.ROOT)
            val mimeType = resolveMimeType(extension)

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(viewIntent, "Open ${file.name}"))
        } catch (_: Exception) {
            Toast.makeText(context, "No compatible app found to open this file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun resolveMimeType(extension: String): String {
        val ext = extension.lowercase(Locale.ROOT).trimStart('.')
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "zip" -> "application/zip"
            "md", "txt" -> "text/plain"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        }
    }

    fun openInBrowser(context: Context, url: String) {
        if (url.startsWith("asset://") || url.startsWith("local://")) {
            Toast.makeText(context, "This file is stored locally inside ODIOPE — tap Download File!", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open link: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareLink(context: Context, file: PublicFile) {
        try {
            val shareText = if (file.isOfflineBundled) {
                "\"${file.title}\" (${file.fileSizeFormatted}) is bundled free for offline access inside the ODIOPE Android app!"
            } else {
                "Download \"${file.title}\" (${file.fileSizeFormatted}) for free on ODIOPE.COM:\n${file.publicUrl}"
            }
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, shareText)
                type = "text/plain"
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share Public Download"))
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to share: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun copyToClipboard(context: Context, text: String, label: String = "Link") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
    }
}
