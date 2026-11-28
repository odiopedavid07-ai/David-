package com.example.data.repository

import com.example.data.local.FileDao
import com.example.data.local.FileEntity
import com.example.data.model.FileCategory
import com.example.data.model.PublicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.UUID

class FileRepository(
    private val fileDao: FileDao
) {
    private val okHttpClient = OkHttpClient()

    val publicFilesFlow: Flow<List<PublicFile>> = fileDao.getAllFilesFlow().map { entities ->
        entities.map { it.toPublicFile() }
    }

    suspend fun ensureInitialSeed() = withContext(Dispatchers.IO) {
        val count = fileDao.getFilesCount()
        if (count == 0) {
            val seedEntities = getInitialSeedFiles().map { FileEntity.fromPublicFile(it) }
            fileDao.insertFiles(seedEntities)
        }
    }

    suspend fun addPublicFile(
        title: String,
        description: String,
        publicUrl: String,
        fileSizeFormatted: String,
        category: FileCategory,
        extension: String,
        uploader: String = "Public Contributor"
    ): PublicFile = withContext(Dispatchers.IO) {
        val calculatedBytes = parseSizeToBytes(fileSizeFormatted)
        val file = PublicFile(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            description = description.trim(),
            publicUrl = publicUrl.trim(),
            fileSizeFormatted = fileSizeFormatted.trim(),
            fileSizeBytes = calculatedBytes,
            category = category,
            extension = extension.uppercase().trim(),
            downloadsCount = 0,
            createdAt = System.currentTimeMillis(),
            isVerified = true,
            uploader = uploader.trim()
        )
        fileDao.insertFile(FileEntity.fromPublicFile(file))
        file
    }

    suspend fun incrementDownload(fileId: String) = withContext(Dispatchers.IO) {
        fileDao.incrementDownloadCount(fileId)
    }

    suspend fun deleteFile(fileId: String) = withContext(Dispatchers.IO) {
        fileDao.deleteFileById(fileId)
    }

    suspend fun resetToDefaultSeed() = withContext(Dispatchers.IO) {
        fileDao.deleteAll()
        val seedEntities = getInitialSeedFiles().map { FileEntity.fromPublicFile(it) }
        fileDao.insertFiles(seedEntities)
    }

    suspend fun syncWithSupabase(supabaseUrl: String, anonKey: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = supabaseUrl.trim().trimEnd('/')
            val endpoint = "$cleanUrl/rest/v1/files?select=*&order=created_at.desc"

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", anonKey.trim())
                .addHeader("Authorization", "Bearer ${anonKey.trim()}")
                .get()
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("Supabase returned HTTP ${response.code}"))
            }

            val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response body"))
            val jsonArray = JSONArray(body)
            val newEntities = mutableListOf<FileEntity>()

            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.getJSONObject(i)
                val title = item.optString("title", "Untitled File")
                val desc = item.optString("description", "")
                val publicUrl = item.optString("public_url", "")
                val ext = item.optString("extension", extractExtension(publicUrl))
                val size = item.optString("file_size", "15.0 MB")
                val categoryStr = item.optString("category", "OTHER")

                val cat = try {
                    FileCategory.valueOf(categoryStr.uppercase())
                } catch (_: Exception) {
                    guessCategoryFromExt(ext)
                }

                val publicFile = PublicFile(
                    id = item.optString("id", UUID.randomUUID().toString()),
                    title = title,
                    description = desc,
                    publicUrl = publicUrl,
                    fileSizeFormatted = size,
                    fileSizeBytes = parseSizeToBytes(size),
                    category = cat,
                    extension = ext,
                    downloadsCount = item.optInt("downloads", (10..5000).random()),
                    createdAt = System.currentTimeMillis(),
                    isVerified = true,
                    uploader = item.optString("uploader", "ODIOPE Cloud")
                )
                newEntities.add(FileEntity.fromPublicFile(publicFile))
            }

            if (newEntities.isNotEmpty()) {
                fileDao.insertFiles(newEntities)
            }
            Result.success(newEntities.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractExtension(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val lastDot = clean.lastIndexOf('.')
        return if (lastDot != -1 && lastDot < clean.length - 1) {
            clean.substring(lastDot + 1).uppercase()
        } else "FILE"
    }

    private fun guessCategoryFromExt(ext: String): FileCategory {
        return when (ext.uppercase()) {
            "APK", "EXE", "DEB", "APP" -> FileCategory.SOFTWARE
            "PDF", "DOC", "DOCX", "EPUB", "TXT", "MD" -> FileCategory.DOCUMENTS
            "MP3", "WAV", "FLAC", "OGG", "AAC" -> FileCategory.MEDIA
            "JPG", "JPEG", "PNG", "WEBP", "SVG", "GIF" -> FileCategory.WALLPAPERS
            "ZIP", "TAR", "GZ", "7Z", "RAR" -> FileCategory.ARCHIVES
            else -> FileCategory.OTHER
        }
    }

    private fun parseSizeToBytes(sizeStr: String): Long {
        val trimmed = sizeStr.uppercase().trim()
        val value = Regex("[0-9.]+").find(trimmed)?.value?.toDoubleOrNull() ?: 10.0
        return when {
            trimmed.contains("GB") -> (value * 1024 * 1024 * 1024).toLong()
            trimmed.contains("MB") -> (value * 1024 * 1024).toLong()
            trimmed.contains("KB") -> (value * 1024).toLong()
            else -> (value * 1024 * 1024).toLong()
        }
    }

    private fun getInitialSeedFiles(): List<PublicFile> = listOf(
        PublicFile(
            id = "seed-1",
            title = "Termux Android Linux Terminal v0.118",
            description = "Android terminal emulator and Linux environment app without requiring device root.",
            publicUrl = "https://github.com/termux/termux-app/releases/download/v0.118.1/termux-app_v0.118.1+github-debug_universal.apk",
            fileSizeFormatted = "97.5 MB",
            fileSizeBytes = 97500000L,
            category = FileCategory.SOFTWARE,
            extension = "APK",
            downloadsCount = 28410,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 2,
            isVerified = true,
            uploader = "ODIOPE Verified"
        ),
        PublicFile(
            id = "seed-2",
            title = "Midnight Synth Neon - 24-bit Royalty Free WAV",
            description = "High fidelity studio chill electronic audio beat with synth pads and ambient sub-bass.",
            publicUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            fileSizeFormatted = "4.2 MB",
            fileSizeBytes = 4200000L,
            category = FileCategory.MEDIA,
            extension = "MP3",
            downloadsCount = 14320,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 6,
            isVerified = true,
            uploader = "SoundPulse Beats"
        ),
        PublicFile(
            id = "seed-3",
            title = "The Linux Command Line - Official Free Book",
            description = "Complete authoritative guide for Linux bash scripting, shell utilities, and system commands.",
            publicUrl = "https://linuxcommand.org/tlcl.php",
            fileSizeFormatted = "3.8 MB",
            fileSizeBytes = 3800000L,
            category = FileCategory.DOCUMENTS,
            extension = "PDF",
            downloadsCount = 42100,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 12,
            isVerified = true,
            uploader = "William Shotts"
        ),
        PublicFile(
            id = "seed-4",
            title = "Cosmic Nebula Deep Field 4K Wallpaper",
            description = "Ultra high resolution deep space cosmic telescope view, optimized for OLED displays.",
            publicUrl = "https://images.unsplash.com/photo-1462331940025-496dfbfc7564?q=80&w=2048&auto=format&fit=crop",
            fileSizeFormatted = "6.8 MB",
            fileSizeBytes = 6800000L,
            category = FileCategory.WALLPAPERS,
            extension = "JPG",
            downloadsCount = 38940,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 18,
            isVerified = true,
            uploader = "NASA Space Gallery",
            previewUrl = "https://images.unsplash.com/photo-1462331940025-496dfbfc7564?q=80&w=400&auto=format&fit=crop"
        ),
        PublicFile(
            id = "seed-5",
            title = "VLC Media Player Open Source v3.5.4",
            description = "Universal cross-platform media player playing MKV, MP4, FLAC, and high bit-rate streams.",
            publicUrl = "https://get.videolan.org/vlc-android/3.5.4/VLC-Android-3.5.4-arm64-v8a.apk",
            fileSizeFormatted = "34.2 MB",
            fileSizeBytes = 34200000L,
            category = FileCategory.SOFTWARE,
            extension = "APK",
            downloadsCount = 56900,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 24,
            isVerified = true,
            uploader = "VideoLAN Project"
        ),
        PublicFile(
            id = "seed-6",
            title = "7-Zip Portable Archiver Suite",
            description = "Ultra high-compression ratio archiver with LZMA2 algorithms for extracting zip, tar, 7z.",
            publicUrl = "https://www.7-zip.org/a/7z2408-linux-x64.tar.xz",
            fileSizeFormatted = "2.1 MB",
            fileSizeBytes = 2100000L,
            category = FileCategory.ARCHIVES,
            extension = "TAR.XZ",
            downloadsCount = 18450,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 30,
            isVerified = true,
            uploader = "Igor Pavlov"
        ),
        PublicFile(
            id = "seed-7",
            title = "Pro Git - Official Version Control Mastery",
            description = "In-depth guide covering branching, rebasing, remotes, GitHub workflows, and Git internals.",
            publicUrl = "https://github.com/progit/progit2/releases/download/2.1.433/progit.pdf",
            fileSizeFormatted = "11.6 MB",
            fileSizeBytes = 11600000L,
            category = FileCategory.DOCUMENTS,
            extension = "PDF",
            downloadsCount = 33800,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 36,
            isVerified = true,
            uploader = "Scott Chacon"
        ),
        PublicFile(
            id = "seed-8",
            title = "Cyberpunk Neo-Tokyo Rain 4K Wallpaper",
            description = "Futuristic neon reflection skyline in rainy Shinjuku alleyways with glowing billboards.",
            publicUrl = "https://images.unsplash.com/photo-1503899036084-c55cdd92da26?q=80&w=2048&auto=format&fit=crop",
            fileSizeFormatted = "5.4 MB",
            fileSizeBytes = 5400000L,
            category = FileCategory.WALLPAPERS,
            extension = "JPG",
            downloadsCount = 29600,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 42,
            isVerified = true,
            uploader = "Neon Dreams",
            previewUrl = "https://images.unsplash.com/photo-1503899036084-c55cdd92da26?q=80&w=400&auto=format&fit=crop"
        ),
        PublicFile(
            id = "seed-9",
            title = "Electronic Acoustic Drum Grooves Sample Pack",
            description = "Studio acoustic drums and electronic percussion loops for music production and remixing.",
            publicUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
            fileSizeFormatted = "7.2 MB",
            fileSizeBytes = 7200000L,
            category = FileCategory.MEDIA,
            extension = "MP3",
            downloadsCount = 11200,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 48,
            isVerified = true,
            uploader = "Acoustic Lab"
        ),
        PublicFile(
            id = "seed-10",
            title = "Developer Cheatsheet Pack (Docker, K8s, SQL)",
            description = "Quick syntax cards and command line cheat sheets for developers, sysadmins, and DevOps.",
            publicUrl = "https://raw.githubusercontent.com/denysdovhan/bash-handbook/master/README.md",
            fileSizeFormatted = "1.2 MB",
            fileSizeBytes = 1200000L,
            category = FileCategory.DOCUMENTS,
            extension = "MD",
            downloadsCount = 22100,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 54,
            isVerified = true,
            uploader = "DevCommunity"
        ),
        PublicFile(
            id = "seed-11",
            title = "Fastfetch Hardware Info Tool v2.30",
            description = "Lightweight, blazing-fast system architecture and GPU/CPU monitor for terminal power users.",
            publicUrl = "https://github.com/fastfetch-cli/fastfetch/releases/download/2.30.1/fastfetch-linux-amd64.tar.gz",
            fileSizeFormatted = "2.3 MB",
            fileSizeBytes = 2300000L,
            category = FileCategory.SOFTWARE,
            extension = "TAR.GZ",
            downloadsCount = 9800,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 60,
            isVerified = true,
            uploader = "Linus K."
        ),
        PublicFile(
            id = "seed-12",
            title = "Cyberpunk 3D Splash Scene Asset Bundle",
            description = "Open source 3D environment including volumetric lighting, materials, and textures for Blender 4.x.",
            publicUrl = "https://download.blender.org/demo/test/splash_3.6.blend",
            fileSizeFormatted = "48.2 MB",
            fileSizeBytes = 48200000L,
            category = FileCategory.ARCHIVES,
            extension = "BLEND",
            downloadsCount = 13700,
            createdAt = System.currentTimeMillis() - 1000L * 60 * 60 * 66,
            isVerified = true,
            uploader = "Blender Foundation"
        )
    )
}
