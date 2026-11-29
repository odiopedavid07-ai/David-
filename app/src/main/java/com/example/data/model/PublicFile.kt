package com.example.data.model

enum class FileCategory(val label: String, val badgeColor: Long) {
    ALL("All Files", 0xFF3988FF),
    OFFLINE("Offline Ready", 0xFF00E599),
    SOFTWARE("Software & APKs", 0xFF38BDF8),
    DOCUMENTS("Documents & Books", 0xFFFF9F43),
    MEDIA("Audio & Music", 0xFF55BFFF),
    WALLPAPERS("Images & Wallpapers", 0xFFA855F7),
    ARCHIVES("Archives & Tools", 0xFFEC4899),
    OTHER("Other", 0xFF64748B)
}

enum class SortOption(val label: String) {
    RECENT("Newest First"),
    POPULAR("Most Downloaded"),
    SIZE_DESC("Largest Size"),
    SIZE_ASC("Smallest Size"),
    NAME("Name (A-Z)")
}

data class PublicFile(
    val id: String,
    val title: String,
    val description: String,
    val publicUrl: String,
    val fileSizeFormatted: String,
    val fileSizeBytes: Long = 0L,
    val category: FileCategory = FileCategory.OTHER,
    val extension: String = "",
    val downloadsCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val isVerified: Boolean = true,
    val uploader: String = "Public Contributor",
    val previewUrl: String? = null,
    val isOfflineBundled: Boolean = false,
    val localAssetPath: String? = null
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadProgress(
    val downloadId: Long,
    val fileId: String,
    val title: String,
    val progressPercent: Int,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val speedKbps: Double = 0.0,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING,
    val localUri: String? = null,
    val errorMessage: String? = null
)
