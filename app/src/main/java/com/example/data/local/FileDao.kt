package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FileDao {
    @Query("SELECT * FROM public_files ORDER BY createdAt DESC")
    fun getAllFilesFlow(): Flow<List<FileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFiles(files: List<FileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: FileEntity)

    @Query("UPDATE public_files SET downloadsCount = downloadsCount + 1 WHERE id = :fileId")
    suspend fun incrementDownloadCount(fileId: String)

    @Query("DELETE FROM public_files WHERE id = :fileId")
    suspend fun deleteFileById(fileId: String)

    @Query("SELECT COUNT(*) FROM public_files")
    suspend fun getFilesCount(): Int

    @Query("DELETE FROM public_files")
    suspend fun deleteAll()
}
