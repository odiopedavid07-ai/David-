package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads_history")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileId: String,
    val title: String,
    val publicUrl: String,
    val localUri: String?,
    val fileSizeFormatted: String,
    val downloadedAt: Long = System.currentTimeMillis(),
    val status: String = "COMPLETED"
)
