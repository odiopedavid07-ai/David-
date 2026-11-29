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

    private fun getInitialSeedFiles(): List<PublicFile> {
        val now = System.currentTimeMillis()
        return listOf(
            // Bundled Offline Assets (Work 100% offline with zero network)
            PublicFile(
                id = "offline-1",
                title = "ODIOPE Offline Starter Kit Bundle",
                description = "Bundled offline archive with 3D cube artwork, HD brand icon, and developer shell reference guide.",
                publicUrl = "asset://offline/odiope_offline_starter_kit.zip",
                fileSizeFormatted = "2.5 MB",
                fileSizeBytes = 2646668L,
                category = FileCategory.ARCHIVES,
                extension = "ZIP",
                downloadsCount = 19400,
                createdAt = now - 1000L * 60 * 15,
                isVerified = true,
                uploader = "ODIOPE Offline Vault",
                isOfflineBundled = true,
                localAssetPath = "offline/odiope_offline_starter_kit.zip"
            ),
            PublicFile(
                id = "offline-2",
                title = "ODIOPE Midnight OLED 1440p Wallpaper",
                description = "High-resolution vertical atmospheric OLED backdrop bundled locally for instant offline saving.",
                publicUrl = "asset://offline/odiope_midnight_oled_wallpaper.png",
                fileSizeFormatted = "3.2 MB",
                fileSizeBytes = 3379104L,
                category = FileCategory.WALLPAPERS,
                extension = "PNG",
                downloadsCount = 31250,
                createdAt = now - 1000L * 60 * 30,
                isVerified = true,
                uploader = "ODIOPE Offline Vault",
                isOfflineBundled = true,
                localAssetPath = "offline/odiope_midnight_oled_wallpaper.png"
            ),
            PublicFile(
                id = "offline-3",
                title = "ODIOPE Cyber Vault 1080p Banner Art",
                description = "Glassmorphic electric cyan vault 3D artwork bundled locally with full offline support.",
                publicUrl = "asset://offline/odiope_cyber_vault_4k.png",
                fileSizeFormatted = "2.9 MB",
                fileSizeBytes = 3026344L,
                category = FileCategory.WALLPAPERS,
                extension = "PNG",
                downloadsCount = 24800,
                createdAt = now - 1000L * 60 * 45,
                isVerified = true,
                uploader = "ODIOPE Offline Vault",
                isOfflineBundled = true,
                localAssetPath = "offline/odiope_cyber_vault_4k.png"
            ),
            PublicFile(
                id = "offline-4",
                title = "ODIOPE 3D Digital Cube Illustration",
                description = "High-resolution emerald & cyber blue 3D archive cube PNG bundled directly in the app.",
                publicUrl = "asset://offline/odiope_3d_cube_art.png",
                fileSizeFormatted = "1.7 MB",
                fileSizeBytes = 1784371L,
                category = FileCategory.WALLPAPERS,
                extension = "PNG",
                downloadsCount = 16200,
                createdAt = now - 1000L * 60 * 60,
                isVerified = true,
                uploader = "ODIOPE Offline Vault",
                isOfflineBundled = true,
                localAssetPath = "offline/odiope_3d_cube_art.png"
            ),
            PublicFile(
                id = "offline-5",
                title = "ODIOPE HD Brand App Icon (1024px)",
                description = "Lossless 1024x1024 PNG edition of the ODIOPE neon cloud download emblem.",
                publicUrl = "asset://offline/odiope_brand_icon_hd.png",
                fileSizeFormatted = "841 KB",
                fileSizeBytes = 860742L,
                category = FileCategory.WALLPAPERS,
                extension = "PNG",
                downloadsCount = 12100,
                createdAt = now - 1000L * 60 * 75,
                isVerified = true,
                uploader = "ODIOPE Offline Vault",
                isOfflineBundled = true,
                localAssetPath = "offline/odiope_brand_icon_hd.png"
            ),
            PublicFile(
                id = "offline-6",
                title = "Offline Developer & Shell Reference Guide",
                description = "Bundled Markdown handbook covering Linux shell commands, Git workflows, and checksum verification.",
                publicUrl = "asset://offline/odiope_offline_dev_handbook.md",
                fileSizeFormatted = "1.3 KB",
                fileSizeBytes = 1323L,
                category = FileCategory.DOCUMENTS,
                extension = "MD",
                downloadsCount = 27900,
                createdAt = now - 1000L * 60 * 90,
                isVerified = true,
                uploader = "ODIOPE Offline Vault",
                isOfflineBundled = true,
                localAssetPath = "offline/odiope_offline_dev_handbook.md"
            ),
            // Verified Public Online Files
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
                createdAt = now - 1000L * 60 * 60 * 2,
                isVerified = true,
                uploader = "ODIOPE Verified"
            ),
            PublicFile(
                id = "seed-2",
                title = "Midnight Synth Neon - Royalty Free MP3",
                description = "High fidelity studio chill electronic audio beat with synth pads and ambient sub-bass.",
                publicUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                fileSizeFormatted = "4.2 MB",
                fileSizeBytes = 4200000L,
                category = FileCategory.MEDIA,
                extension = "MP3",
                downloadsCount = 14320,
                createdAt = now - 1000L * 60 * 60 * 6,
                isVerified = true,
                uploader = "SoundPulse Beats"
            ),
            PublicFile(
                id = "seed-3",
                title = "The Linux Command Line - Official Free Book",
                description = "Complete authoritative guide for Linux bash scripting, shell utilities, and system commands.",
                publicUrl = "https://sourceforge.net/projects/linuxcommand/files/TLCL/19.01/TLCL-19.01.pdf/download",
                fileSizeFormatted = "3.8 MB",
                fileSizeBytes = 3800000L,
                category = FileCategory.DOCUMENTS,
                extension = "PDF",
                downloadsCount = 42100,
                createdAt = now - 1000L * 60 * 60 * 12,
                isVerified = true,
                uploader = "William Shotts"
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
                createdAt = now - 1000L * 60 * 60 * 24,
                isVerified = true,
                uploader = "VideoLAN Project"
            ),
            PublicFile(
                id = "seed-6",
                title = "7-Zip Portable Archiver Suite v24.09",
                description = "Ultra high-compression ratio archiver with LZMA2 algorithms for extracting zip, tar, 7z.",
                publicUrl = "https://github.com/ip7z/7zip/releases/download/24.09/7z2409-linux-x64.tar.xz",
                fileSizeFormatted = "1.5 MB",
                fileSizeBytes = 1500000L,
                category = FileCategory.ARCHIVES,
                extension = "TAR.XZ",
                downloadsCount = 18450,
                createdAt = now - 1000L * 60 * 60 * 30,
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
                createdAt = now - 1000L * 60 * 60 * 36,
                isVerified = true,
                uploader = "Scott Chacon"
            )
        )
    }
}
