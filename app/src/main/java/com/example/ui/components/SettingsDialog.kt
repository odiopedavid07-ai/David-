package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.OdiopeBorder
import com.example.ui.theme.OdiopeBorderLight
import com.example.ui.theme.OdiopePrimary
import com.example.ui.theme.OdiopePrimaryGlow
import com.example.ui.theme.OdiopeSecondary
import com.example.ui.theme.OdiopeSurface
import com.example.ui.theme.OdiopeSurfaceVariant

@Composable
fun SettingsDialog(
    isSyncing: Boolean,
    isOnline: Boolean,
    hasNotificationPermission: Boolean,
    hasLegacyStoragePermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestLegacyStoragePermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onDismiss: () -> Unit,
    onSyncSupabase: (url: String, key: String) -> Unit,
    onResetDefaults: () -> Unit
) {
    val context = LocalContext.current
    var supabaseUrl by remember { mutableStateOf("") }
    var anonKey by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = OdiopeSurface,
            border = BorderStroke(1.dp, OdiopeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_dialog")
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
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = OdiopePrimaryGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Settings & Permissions",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Permissions & Access Section
                Text(
                    text = "PERMISSIONS & DEVICE ACCESS",
                    style = MaterialTheme.typography.labelSmall,
                    color = OdiopePrimaryGlow,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Notification Permission Row
                PermissionRowCard(
                    icon = Icons.Default.NotificationsActive,
                    title = "Download Notifications",
                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (hasNotificationPermission) "Granted • Alerts when downloads finish"
                        else "Allow alerts for completed file downloads"
                    } else {
                        "Enabled automatically on Android ${Build.VERSION.RELEASE}"
                    },
                    isGranted = hasNotificationPermission,
                    actionLabel = if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Allow" else null,
                    onActionClick = onRequestNotificationPermission,
                    testTag = "permission_notifications_button"
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Storage / Scoped Downloads Row
                val needsLegacyStorage = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                PermissionRowCard(
                    icon = Icons.Default.FolderOpen,
                    title = "Downloads Storage",
                    subtitle = if (needsLegacyStorage) {
                        if (hasLegacyStoragePermission) "Granted • Saves files to Downloads/ODIOPE"
                        else "Required on Android 7–9 to save in Downloads"
                    } else {
                        "Scoped Storage • Saves to Downloads/ODIOPE (no popup needed)"
                    },
                    isGranted = !needsLegacyStorage || hasLegacyStoragePermission,
                    actionLabel = if (needsLegacyStorage && !hasLegacyStoragePermission) "Allow" else null,
                    onActionClick = onRequestLegacyStoragePermission,
                    testTag = "permission_storage_button"
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Internet & Network Access Row
                PermissionRowCard(
                    icon = Icons.Default.Wifi,
                    title = "Internet & Network Access",
                    subtitle = if (isOnline) {
                        "Granted automatically • Online & ready for public downloads"
                    } else {
                        "Granted automatically • Offline Mode (bundled assets still work)"
                    },
                    isGranted = isOnline,
                    actionLabel = null,
                    onActionClick = {},
                    testTag = "permission_network_status"
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSendTestNotification,
                        modifier = Modifier.testTag("test_notification_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = OdiopeSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Test Notification",
                            style = MaterialTheme.typography.labelSmall,
                            color = OdiopeSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier.testTag("open_app_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = OdiopePrimaryGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "App Permissions",
                            style = MaterialTheme.typography.labelSmall,
                            color = OdiopePrimaryGlow
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Supabase config section
                Text(
                    text = "SUPABASE BACKEND INTEGRATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = OdiopePrimaryGlow,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Connect your custom Supabase project (from the ODIOPE web template) to sync remote files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = supabaseUrl,
                    onValueChange = { supabaseUrl = it },
                    label = { Text("Supabase URL", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    placeholder = { Text("https://xyz.supabase.co", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                    singleLine = true,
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

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = anonKey,
                    onValueChange = { anonKey = it },
                    label = { Text("Supabase Anon Key", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    placeholder = { Text("eyJhbGciOi...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                    singleLine = true,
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

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onSyncSupabase(supabaseUrl, anonKey) },
                    enabled = !isSyncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sync_supabase_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OdiopePrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Syncing Files…")
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sync Files from Supabase")
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Library Maintenance
                Text(
                    text = "LIBRARY RESET",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedButton(
                    onClick = {
                        onResetDefaults()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = OdiopePrimaryGlow),
                    border = BorderStroke(1.dp, OdiopeBorderLight),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restore Default Public Library")
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Footer branding
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(OdiopeSurfaceVariant)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "ODIOPE.COM | Free Public Downloads",
                            style = MaterialTheme.typography.labelMedium,
                            color = OdiopePrimaryGlow,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "© 2026 ODIOPE • Public Domain & Open Source Hub",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    actionLabel: String?,
    onActionClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(OdiopeSurfaceVariant)
            .border(1.dp, OdiopeBorderLight, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isGranted) OdiopeSecondary else OdiopePrimaryGlow,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 14.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (actionLabel != null) {
            Button(
                onClick = onActionClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OdiopePrimary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag(testTag)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(OdiopeSecondary.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Active",
                    tint = OdiopeSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Active",
                    style = MaterialTheme.typography.labelSmall,
                    color = OdiopeSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

