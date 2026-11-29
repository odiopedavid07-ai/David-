package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadProgress
import com.example.data.model.FileCategory
import com.example.data.model.PublicFile
import com.example.data.model.SortOption
import com.example.data.repository.DownloadHelper
import com.example.data.repository.FileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val fileRepository = FileRepository(database.fileDao())
    val downloadHelper = DownloadHelper(application, database.downloadDao(), viewModelScope)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(FileCategory.ALL)
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _selectedSort = MutableStateFlow(SortOption.RECENT)
    val selectedSort = _selectedSort.asStateFlow()

    val allFiles: StateFlow<List<PublicFile>> = fileRepository.publicFilesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val downloadHistory: StateFlow<List<DownloadEntity>> = database.downloadDao().getAllDownloadsFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeDownloads: StateFlow<Map<String, DownloadProgress>> = downloadHelper.activeDownloads

    val filteredFiles: StateFlow<List<PublicFile>> = combine(
        allFiles,
        _searchQuery,
        _selectedCategory,
        _selectedSort
    ) { files, query, category, sort ->
        var list = files

        // Category filter
        if (category == FileCategory.OFFLINE) {
            list = list.filter { it.isOfflineBundled }
        } else if (category != FileCategory.ALL) {
            list = list.filter { it.category == category }
        }

        // Search query filter (title, description, extension, uploader)
        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            list = list.filter {
                it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.extension.lowercase().contains(q) ||
                it.uploader.lowercase().contains(q)
            }
        }

        // Sorting
        when (sort) {
            SortOption.RECENT -> list.sortedByDescending { it.createdAt }
            SortOption.POPULAR -> list.sortedByDescending { it.downloadsCount }
            SortOption.SIZE_DESC -> list.sortedByDescending { it.fileSizeBytes }
            SortOption.SIZE_ASC -> list.sortedBy { it.fileSizeBytes }
            SortOption.NAME -> list.sortedBy { it.title.lowercase() }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedFileForDetails = MutableStateFlow<PublicFile?>(null)
    val selectedFileForDetails = _selectedFileForDetails.asStateFlow()

    private val _showUploadDialog = MutableStateFlow(false)
    val showUploadDialog = _showUploadDialog.asStateFlow()

    private val _showDownloadManagerSheet = MutableStateFlow(false)
    val showDownloadManagerSheet = _showDownloadManagerSheet.asStateFlow()

    private val _showAdminDialog = MutableStateFlow(false)
    val showAdminDialog = _showAdminDialog.asStateFlow()

    private val _showSettingsDialog = MutableStateFlow(false)
    val showSettingsDialog = _showSettingsDialog.asStateFlow()

    private val _isAdminMode = MutableStateFlow(false)
    val isAdminMode = _isAdminMode.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    private val _uiToast = MutableStateFlow<String?>(null)
    val uiToast = _uiToast.asStateFlow()

    init {
        viewModelScope.launch {
            fileRepository.ensureInitialSeed()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategory(category: FileCategory) {
        _selectedCategory.value = category
    }

    fun setSort(sort: SortOption) {
        _selectedSort.value = sort
    }

    fun selectFileForDetails(file: PublicFile?) {
        _selectedFileForDetails.value = file
    }

    fun setShowUploadDialog(show: Boolean) {
        _showUploadDialog.value = show
    }

    fun setShowDownloadManagerSheet(show: Boolean) {
        _showDownloadManagerSheet.value = show
    }

    fun setShowAdminDialog(show: Boolean) {
        _showAdminDialog.value = show
    }

    fun setShowSettingsDialog(show: Boolean) {
        _showSettingsDialog.value = show
    }

    fun triggerDownload(file: PublicFile) {
        viewModelScope.launch {
            fileRepository.incrementDownload(file.id)
            downloadHelper.startDownload(file) {
                _uiToast.value = "Download completed: ${file.title}"
            }
        }
    }

    fun addPublicFile(
        title: String,
        description: String,
        publicUrl: String,
        fileSizeFormatted: String,
        category: FileCategory,
        extension: String,
        uploader: String
    ) {
        viewModelScope.launch {
            fileRepository.addPublicFile(
                title = title,
                description = description,
                publicUrl = publicUrl,
                fileSizeFormatted = fileSizeFormatted,
                category = category,
                extension = extension,
                uploader = if (uploader.isBlank()) "Public Contributor" else uploader
            )
            _showUploadDialog.value = false
            _uiToast.value = "File shared to Public Library!"
        }
    }

    fun deleteFile(fileId: String) {
        viewModelScope.launch {
            fileRepository.deleteFile(fileId)
            if (_selectedFileForDetails.value?.id == fileId) {
                _selectedFileForDetails.value = null
            }
            _uiToast.value = "File removed from library"
        }
    }

    fun resetSeedData() {
        viewModelScope.launch {
            fileRepository.resetToDefaultSeed()
            _uiToast.value = "Restored 12 default public files"
        }
    }

    fun loginAdmin(password: String): Boolean {
        // Standard admin passcode check (admin / odiope2026 / demo)
        val isValid = password == "admin" || password == "odiope2026" || password == "123456"
        if (isValid) {
            _isAdminMode.value = true
            _showAdminDialog.value = false
            _uiToast.value = "Admin mode activated"
        }
        return isValid
    }

    fun logoutAdmin() {
        _isAdminMode.value = false
        _uiToast.value = "Logged out of Admin mode"
    }

    fun syncFromSupabase(url: String, anonKey: String) {
        if (url.isBlank() || anonKey.isBlank()) {
            _uiToast.value = "Please enter both Supabase URL and Anon Key"
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            val result = fileRepository.syncWithSupabase(url, anonKey)
            _isSyncing.value = false
            result.onSuccess { count ->
                _uiToast.value = "Synced $count files from Supabase!"
                _showSettingsDialog.value = false
            }.onFailure { err ->
                _uiToast.value = "Sync failed: ${err.message}"
            }
        }
    }

    fun clearDownloadsHistory() {
        viewModelScope.launch {
            database.downloadDao().clearAll()
            _uiToast.value = "Download history cleared"
        }
    }

    fun clearToast() {
        _uiToast.value = null
    }
}
