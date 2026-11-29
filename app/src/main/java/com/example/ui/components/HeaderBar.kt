package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OdiopeBorder
import com.example.ui.theme.OdiopePrimary
import com.example.ui.theme.OdiopePrimaryGlow
import com.example.ui.theme.OdiopeSecondary
import com.example.ui.theme.OdiopeSurface

@Composable
fun HeaderBar(
    activeDownloadCount: Int,
    isAdminMode: Boolean,
    onOpenDownloads: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OdiopeSurface)
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Brand Logo & Tagline
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("app_logo_title")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(OdiopePrimary, OdiopePrimaryGlow)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = "ODIOPE Cloud",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ODIOPE",
                            style = MaterialTheme.typography.titleLarge,
                            color = OdiopePrimaryGlow
                        )
                        Text(
                            text = ".COM",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        // Public Free indicator
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(OdiopeSecondary.copy(alpha = 0.15f))
                                .border(1.dp, OdiopeSecondary.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "FREE",
                                style = MaterialTheme.typography.labelSmall,
                                color = OdiopeSecondary,
                                fontSize = 9.sp
                            )
                        }
                    }

                    Text(
                        text = "Public File Library",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Action Icons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Upload / Add File Button
                IconButton(
                    onClick = onOpenUpload,
                    modifier = Modifier.testTag("upload_action_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Upload or Share File",
                        tint = OdiopePrimaryGlow
                    )
                }

                // Downloads Button with Live Badge
                IconButton(
                    onClick = onOpenDownloads,
                    modifier = Modifier.testTag("downloads_action_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (activeDownloadCount > 0) {
                                Badge(
                                    containerColor = OdiopeSecondary,
                                    contentColor = Color.Black
                                ) {
                                    Text(activeDownloadCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Downloads Manager",
                            tint = if (activeDownloadCount > 0) OdiopeSecondary else Color.White
                        )
                    }
                }

                // Admin status / login button
                IconButton(
                    onClick = onOpenAdmin,
                    modifier = Modifier.testTag("admin_action_button")
                ) {
                    Icon(
                        imageVector = if (isAdminMode) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = "Admin Portal",
                        tint = if (isAdminMode) OdiopeSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Settings
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_action_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    }
                }
            }
        }
        HorizontalDivider(color = OdiopeBorder, thickness = 1.dp)
    }
}
