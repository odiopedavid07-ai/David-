package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads_history ORDER BY downloadedAt DESC")
    fun getAllDownloadsFlow(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity): Long

    @Query("DELETE FROM downloads_history WHERE id = :id")
    suspend fun deleteDownload(id: Long)

    @Query("DELETE FROM downloads_history")
    suspend fun clearAll()
}
