package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DownloadStatus
import com.example.data.model.FileCategory
import com.example.ui.MainViewModel
import com.example.ui.components.AddFileDialog
import com.example.ui.components.AdminPortalDialog
import com.example.ui.components.CategoryChips
import com.example.ui.components.DownloadManagerSheet
import com.example.ui.components.FileCard
import com.example.ui.components.FileDetailsBottomSheet
import com.example.ui.components.HeaderBar
import com.example.ui.components.HeroSection
import com.example.ui.components.SettingsDialog
import com.example.ui.theme.OdiopeBackground
import com.example.ui.theme.OdiopeBorderLight
import com.example.ui.theme.OdiopePrimary
import com.example.ui.theme.OdiopePrimaryGlow
import com.example.ui.theme.OdiopeSurface
import com.example.ui.theme.OdiopeSurfaceVariant

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    val allFiles by viewModel.allFiles.collectAsStateWithLifecycle()
    val filteredFiles by viewModel.filteredFiles.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()
    val downloadHistory by viewModel.downloadHistory.collectAsStateWithLifecycle()

    val selectedFileForDetails by viewModel.selectedFileForDetails.collectAsStateWithLifecycle()
    val showUploadDialog by viewModel.showUploadDialog.collectAsStateWithLifecycle()
    val showDownloadManagerSheet by viewModel.showDownloadManagerSheet.collectAsStateWithLifecycle()
    val showAdminDialog by viewModel.showAdminDialog.collectAsStateWithLifecycle()
    val showSettingsDialog by viewModel.showSettingsDialog.collectAsStateWithLifecycle()
    val isAdminMode by viewModel.isAdminMode.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val uiToast by viewModel.uiToast.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkNotificationGranted(): Boolean {
        val osRuntimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return osRuntimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun checkLegacyStorageGranted(): Boolean {
        return if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var hasNotificationPermission by remember { mutableStateOf(checkNotificationGranted()) }
    var hasLegacyStoragePermission by remember { mutableStateOf(checkLegacyStorageGranted()) }
    var permissionBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var initialPermissionPrompted by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        if (granted) {
            Toast.makeText(context, "Download notifications enabled", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                context,
                "Notifications denied — downloads still appear inside the Downloads Manager",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLegacyStoragePermission = granted || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        if (granted) {
            Toast.makeText(context, "Downloads folder permission granted", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = checkNotificationGranted()
                hasLegacyStoragePermission = checkLegacyStorageGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (!initialPermissionPrompted) {
            initialPermissionPrompted = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && !hasLegacyStoragePermission) {
                legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    LaunchedEffect(uiToast) {
        uiToast?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    // Category count map
    val categoryCounts = remember(allFiles) {
        val map = mutableMapOf<FileCategory, Int>()
        map[FileCategory.ALL] = allFiles.size
        map[FileCategory.OFFLINE] = allFiles.count { it.isOfflineBundled }
        FileCategory.values().filter { it != FileCategory.ALL && it != FileCategory.OFFLINE }.forEach { cat ->
            map[cat] = allFiles.count { it.category == cat }
        }
        map
    }

    val activeDownloadingCount = activeDownloads.values.count { it.status == DownloadStatus.DOWNLOADING }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(OdiopeBackground),
        containerColor = OdiopeBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        },
        topBar = {
            HeaderBar(
                activeDownloadCount = activeDownloadingCount,
                isAdminMode = isAdminMode,
                onOpenDownloads = { viewModel.setShowDownloadManagerSheet(true) },
                onOpenUpload = { viewModel.setShowUploadDialog(true) },
                onOpenAdmin = { viewModel.setShowAdminDialog(true) },
                onOpenSettings = { viewModel.setShowSettingsDialog(true) }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.setShowUploadDialog(true) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Share File", fontWeight = FontWeight.Bold) },
                containerColor = OdiopePrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("fab_share_file")
            )
        },
        bottomBar = {
            // Live downloading mini-bar indicator when downloads are in progress
            AnimatedVisibility(
                visible = activeDownloadingCount > 0,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                val latestDownload = activeDownloads.values.firstOrNull { it.status == DownloadStatus.DOWNLOADING }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(OdiopeSurface)
                        .border(1.dp, OdiopePrimary, RoundedCornerShape(12.dp))
                        .clickable { viewModel.setShowDownloadManagerSheet(true) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("active_download_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = OdiopePrimaryGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = latestDownload?.title ?: "Downloading...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${latestDownload?.progressPercent ?: 0}% • Tap to view all",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OdiopePrimaryGlow
                                )
                            }
                        }

                        Box(modifier = Modifier.width(100.dp)) {
                            LinearProgressIndicator(
                                progress = { (latestDownload?.progressPercent ?: 0) / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = OdiopePrimaryGlow,
                                trackColor = OdiopeSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWideScreen = maxWidth > 600.dp
            val gridColumns = if (isWideScreen) GridCells.Fixed(2) else GridCells.Fixed(1)

            LazyVerticalGrid(
                columns = gridColumns,
                contentPadding = PaddingValues(bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("public_file_grid")
            ) {
                // Hero Section spans all columns
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HeroSection(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                        selectedSort = selectedSort,
                        onSortChange = { viewModel.setSort(it) },
                        totalFilesCount = allFiles.size,
                        offlineCount = categoryCounts[FileCategory.OFFLINE] ?: 0
                    )
                }

                // Category Chips row spans all columns
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CategoryChips(
                        selectedCategory = selectedCategory,
                        onCategorySelect = { viewModel.setCategory(it) },
                        categoryCounts = categoryCounts
                    )
                }

                // Runtime Notification Permission prompt banner (Android 13+ when not yet granted)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !hasNotificationPermission &&
                    !permissionBannerDismissed
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(OdiopeSurface)
                                .border(1.dp, OdiopePrimary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("notification_permission_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = OdiopePrimaryGlow,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Enable Download Alerts",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Get notified when public or offline files finish saving.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OdiopePrimary,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("banner_allow_notifications_button")
                            ) {
                                Text(
                                    text = "Allow",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = { permissionBannerDismissed = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss notification banner",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Section Title Row
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Public File Library",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(OdiopeSurfaceVariant)
                                    .border(1.dp, OdiopeBorderLight, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${filteredFiles.size} items",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OdiopePrimaryGlow
                                )
                            }
                        }

                        if (searchQuery.isNotBlank() || selectedCategory != FileCategory.ALL) {
                            Text(
                                text = "Reset Filters",
                                style = MaterialTheme.typography.labelSmall,
                                color = OdiopePrimaryGlow,
                                modifier = Modifier.clickable {
                                    viewModel.setSearchQuery("")
                                    viewModel.setCategory(FileCategory.ALL)
                                }
                            )
                        }
                    }
                }

                // Empty State
                if (filteredFiles.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No files found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (searchQuery.isNotBlank()) "No files matching \"$searchQuery\" in ${selectedCategory.label}."
                                    else "No files available in this category yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    // File items
                    items(
                        items = filteredFiles,
                        key = { it.id }
                    ) { file ->
                        val downloadProgress = activeDownloads[file.id]
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            FileCard(
                                file = file,
                                downloadProgress = downloadProgress,
                                onDownloadClick = { viewModel.triggerDownload(file) },
                                onCardClick = { viewModel.selectFileForDetails(file) },
                                onShareClick = { viewModel.downloadHelper.shareLink(context, file) },
                                onCopyLinkClick = {
                                    viewModel.downloadHelper.copyToClipboard(
                                        context,
                                        file.publicUrl,
                                        "Download Link"
                                    )
                                },
                                onDeleteClick = if (isAdminMode) {
                                    { viewModel.deleteFile(file.id) }
                                } else null
                            )
                        }
                    }
                }

                // Footer branding matching HTML
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "© 2026 ODIOPE.COM | Free Public Downloads",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Fast, unrestricted downloads. No login or registration required.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Bottom Sheets & Dialogs
    selectedFileForDetails?.let { file ->
        FileDetailsBottomSheet(
            file = file,
            isAdminMode = isAdminMode,
            onDismiss = { viewModel.selectFileForDetails(null) },
            onDownload = { viewModel.triggerDownload(file) },
            onShare = { viewModel.downloadHelper.shareLink(context, file) },
            onCopyLink = { viewModel.downloadHelper.copyToClipboard(context, file.publicUrl, "File URL") },
            onOpenInBrowser = { viewModel.downloadHelper.openInBrowser(context, file.publicUrl) },
            onDelete = { viewModel.deleteFile(file.id) }
        )
    }

    if (showUploadDialog) {
        AddFileDialog(
            onDismiss = { viewModel.setShowUploadDialog(false) },
            onSubmit = { title, desc, url, size, category, ext, uploader ->
                viewModel.addPublicFile(title, desc, url, size, category, ext, uploader)
            }
        )
    }

    if (showDownloadManagerSheet) {
        DownloadManagerSheet(
            activeDownloads = activeDownloads,
            downloadsHistory = downloadHistory,
            onDismiss = { viewModel.setShowDownloadManagerSheet(false) },
            onOpenFile = { uri -> viewModel.downloadHelper.openFile(context, uri) },
            onClearHistory = { viewModel.clearDownloadsHistory() }
        )
    }

    if (showAdminDialog) {
        AdminPortalDialog(
            isAdminMode = isAdminMode,
            onDismiss = { viewModel.setShowAdminDialog(false) },
            onLogin = { pass -> viewModel.loginAdmin(pass) },
            onLogout = { viewModel.logoutAdmin() },
            onResetDefaults = { viewModel.resetSeedData() }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            isSyncing = isSyncing,
            isOnline = viewModel.downloadHelper.isNetworkAvailable(),
            hasNotificationPermission = hasNotificationPermission,
            hasLegacyStoragePermission = hasLegacyStoragePermission,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onRequestLegacyStoragePermission = {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            },
            onSendTestNotification = {
                if (!checkNotificationGranted()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        Toast.makeText(
                            context,
                            "Enable notifications in App Permissions to receive download alerts",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    val sent = viewModel.downloadHelper.sendTestNotification()
                    Toast.makeText(
                        context,
                        if (sent) "Notification sent! Check your status bar." else "Notifications blocked by system settings.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { viewModel.setShowSettingsDialog(false) },
            onSyncSupabase = { url, key -> viewModel.syncFromSupabase(url, key) },
            onResetDefaults = { viewModel.resetSeedData() }
        )
    }
}
