package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.FileCategory
import com.example.data.model.PublicFile

@Entity(tableName = "public_files")
data class FileEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val publicUrl: String,
    val fileSizeFormatted: String,
    val fileSizeBytes: Long,
    val category: String,
    val extension: String,
    val downloadsCount: Int,
    val createdAt: Long,
    val isVerified: Boolean,
    val uploader: String,
    val previewUrl: String? = null,
    val isOfflineBundled: Boolean = false,
    val localAssetPath: String? = null
) {
    fun toPublicFile(): PublicFile {
        val cat = try {
            FileCategory.valueOf(category)
        } catch (_: Exception) {
            FileCategory.OTHER
        }
        return PublicFile(
            id = id,
            title = title,
            description = description,
            publicUrl = publicUrl,
            fileSizeFormatted = fileSizeFormatted,
            fileSizeBytes = fileSizeBytes,
            category = cat,
            extension = extension,
            downloadsCount = downloadsCount,
            createdAt = createdAt,
            isVerified = isVerified,
            uploader = uploader,
            previewUrl = previewUrl,
            isOfflineBundled = isOfflineBundled,
            localAssetPath = localAssetPath
        )
    }

    companion object {
        fun fromPublicFile(file: PublicFile): FileEntity {
            return FileEntity(
                id = file.id,
                title = file.title,
                description = file.description,
                publicUrl = file.publicUrl,
                fileSizeFormatted = file.fileSizeFormatted,
                fileSizeBytes = file.fileSizeBytes,
                category = file.category.name,
                extension = file.extension,
                downloadsCount = file.downloadsCount,
                createdAt = file.createdAt,
                isVerified = file.isVerified,
                uploader = file.uploader,
                previewUrl = file.previewUrl,
                isOfflineBundled = file.isOfflineBundled,
                localAssetPath = file.localAssetPath
            )
        }
    }
}
