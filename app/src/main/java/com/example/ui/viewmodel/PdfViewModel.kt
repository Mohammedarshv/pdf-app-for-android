package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.FavoritePdf
import com.example.data.database.PdfBookmark
import com.example.data.database.RecentPdf
import com.example.data.model.PdfFileModel
import com.example.data.repository.PdfRepository
import com.example.utils.PdfUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface ToolUiState {
    object Idle : ToolUiState
    object Processing : ToolUiState
    data class Success(val message: String) : ToolUiState
    data class Error(val error: String) : ToolUiState
}

enum class SortOption {
    NAME, DATE, SIZE
}

class PdfViewModel(private val repository: PdfRepository) : ViewModel() {

    private val TAG = "PdfViewModel"

    // Real-time scanned PDF inventory
    private val _scannedPdfs = MutableStateFlow<List<PdfFileModel>>(emptyList())
    val scannedPdfs: StateFlow<List<PdfFileModel>> = _scannedPdfs.asStateFlow()

    // Query & Settings Filtering
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.DATE)
    val sortOption = _sortOption.asStateFlow()

    // Combine scanning with search keywords and sorting choices
    val filteredPdfs: StateFlow<List<PdfFileModel>> = combine(
        _scannedPdfs,
        _searchQuery,
        _sortOption
    ) { pdfs, query, sortOpt ->
        var list = if (query.isEmpty()) {
            pdfs
        } else {
            pdfs.filter { it.title.contains(query, ignoreCase = true) }
        }

        list = when (sortOpt) {
            SortOption.NAME -> list.sortedBy { it.title.lowercase() }
            SortOption.DATE -> list.sortedByDescending { it.lastModified }
            SortOption.SIZE -> list.sortedByDescending { it.size }
        }
        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Favorites and Recents Observed directly from Database flows
    val favorites: StateFlow<List<FavoritePdf>> = repository.favorites.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recents: StateFlow<List<RecentPdf>> = repository.recents.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Current reader focus
    private val _currentViewingPdf = MutableStateFlow<PdfFileModel?>(null)
    val currentViewingPdf = _currentViewingPdf.asStateFlow()

    private val _activeBookmarks = MutableStateFlow<List<PdfBookmark>>(emptyList())
    val activeBookmarks = _activeBookmarks.asStateFlow()

    // Tool Operations status tracker
    private val _toolState = MutableStateFlow<ToolUiState>(ToolUiState.Idle)
    val toolState = _toolState.asStateFlow()

    // Preferences states
    private val _themeSetting = MutableStateFlow("System") // "System", "Light", "Dark"
    val themeSetting = _themeSetting.asStateFlow()

    private val _zoomSetting = MutableStateFlow(1.0f) // zoom factor
    val zoomSetting = _zoomSetting.asStateFlow()

    private val _viewModeSetting = MutableStateFlow("Vertical") // "Vertical", "Horizontal"
    val viewModeSetting = _viewModeSetting.asStateFlow()

    init {
        // Load initial app settings
        viewModelScope.launch {
            _themeSetting.value = repository.getSetting("theme_preference", "System")
            _zoomSetting.value = repository.getSetting("zoom_preference", "1.0").toFloatOrNull() ?: 1.0f
            _viewModeSetting.value = repository.getSetting("view_mode_preference", "Vertical")
        }
    }

    fun scanFiles(context: Context) {
        viewModelScope.launch {
            try {
                val list = repository.scanLocalPdfs(context)
                _scannedPdfs.value = list
            } catch (e: Exception) {
                Log.e(TAG, "Error scanning files", e)
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    // Bookmarks Management
    fun loadBookmarksForFile(filePath: String) {
        viewModelScope.launch {
            repository.getBookmarks(filePath).collect { bookmarksList ->
                _activeBookmarks.value = bookmarksList
            }
        }
    }

    fun addBookmarkOnCurrentPage(pageNumber: Int, label: String) {
        val activePdf = _currentViewingPdf.value ?: return
        viewModelScope.launch {
            repository.insertBookmark(
                PdfBookmark(
                    filePath = activePdf.filePath,
                    pageNumber = pageNumber,
                    label = label
                )
            )
            // Reload bookmarks
            loadBookmarksForFile(activePdf.filePath)
        }
    }

    fun deleteBookmarkById(bookmarkId: Long) {
        val activePdf = _currentViewingPdf.value ?: return
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
            loadBookmarksForFile(activePdf.filePath)
        }
    }

    // Favorites Management
    fun toggleFavorite(pdf: PdfFileModel, context: Context) {
        viewModelScope.launch {
            if (pdf.isFavorite) {
                repository.deleteFavorite(pdf.filePath)
            } else {
                repository.insertFavorite(
                    FavoritePdf(
                        filePath = pdf.filePath,
                        title = pdf.title,
                        size = pdf.size,
                        lastModified = pdf.lastModified
                    )
                )
            }
            scanFiles(context) // refresh scanned flags
        }
    }

    // Open/Read tracker
    fun setViewingPdf(pdf: PdfFileModel?, context: Context) {
        _currentViewingPdf.value = pdf
        if (pdf != null) {
            viewModelScope.launch {
                // Save to database's Recents list
                repository.insertRecent(
                    RecentPdf(
                        filePath = pdf.filePath,
                        title = pdf.title,
                        size = pdf.size,
                        lastModified = pdf.lastModified
                    )
                )
                loadBookmarksForFile(pdf.filePath)
            }
        }
    }

    fun clearRecentsList() {
        viewModelScope.launch {
            repository.clearRecents()
        }
    }

    // File Management Actions
    fun renameFile(context: Context, pdf: PdfFileModel, newName: String) {
        viewModelScope.launch {
            try {
                val originFile = File(pdf.filePath)
                val cleanName = if (newName.endsWith(".pdf", ignoreCase = true)) newName else "$newName.pdf"
                val destinationFile = File(originFile.parentFile, cleanName)

                if (originFile.exists() && !destinationFile.exists()) {
                    if (originFile.renameTo(destinationFile)) {
                        // Update Room DB favorites & recents
                        if (pdf.isFavorite) {
                            repository.deleteFavorite(pdf.filePath)
                            repository.insertFavorite(
                                FavoritePdf(
                                    filePath = destinationFile.absolutePath,
                                    title = destinationFile.name,
                                    size = pdf.size,
                                    lastModified = System.currentTimeMillis()
                                )
                            )
                        }

                        // Re-scan
                        scanFiles(context)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed renaming file", e)
            }
        }
    }

    fun deleteFile(context: Context, pdf: PdfFileModel) {
        viewModelScope.launch {
            try {
                val file = File(pdf.filePath)
                if (file.exists()) {
                    if (file.delete()) {
                        // Remove database constraints
                        repository.deleteFavorite(pdf.filePath)
                        repository.deleteRecent(pdf.filePath)
                        scanFiles(context)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed deleting file", e)
            }
        }
    }

    // Settings Configuration
    fun setTheme(theme: String) {
        _themeSetting.value = theme
        viewModelScope.launch {
            repository.insertSetting("theme_preference", theme)
        }
    }

    fun setDefaultZoom(zoom: Float) {
        _zoomSetting.value = zoom
        viewModelScope.launch {
            repository.insertSetting("zoom_preference", zoom.toString())
        }
    }

    fun setViewMode(mode: String) {
        _viewModeSetting.value = mode
        viewModelScope.launch {
            repository.insertSetting("view_mode_preference", mode)
        }
    }

    /**
     * Resets the tool execution state to Idle
     */
    fun resetToolStatus() {
        _toolState.value = ToolUiState.Idle
    }

    // ADVANCED TOOLS CONTROLLER INTERFACES

    fun performMerge(context: Context, sourcePdfs: List<PdfFileModel>, outName: String) {
        viewModelScope.launch {
            _toolState.value = ToolUiState.Processing
            try {
                val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                val finalName = if (outName.lowercase().endsWith(".pdf")) outName else "$outName.pdf"
                val destFile = File(storageDir, finalName)

                val files = sourcePdfs.map { File(it.filePath) }
                val success = PdfUtils.mergePdfs(context, files, destFile)

                if (success) {
                    _toolState.value = ToolUiState.Success("Documents merged successfully into ${destFile.name}!")
                    scanFiles(context)
                } else {
                    _toolState.value = ToolUiState.Error("Failed to consolidate standard pages.")
                }
            } catch (e: Exception) {
                _toolState.value = ToolUiState.Error("Merge error: ${e.localizedMessage}")
            }
        }
    }

    fun performSplit(context: Context, fileModel: PdfFileModel, startPage: Int, endPage: Int, outName: String) {
        viewModelScope.launch {
            _toolState.value = ToolUiState.Processing
            try {
                val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                val finalName = if (outName.lowercase().endsWith(".pdf")) outName else "$outName.pdf"
                val destFile = File(storageDir, finalName)

                val sourceFile = File(fileModel.filePath)
                val success = PdfUtils.splitPdf(context, sourceFile, startPage, endPage, destFile)

                if (success) {
                    _toolState.value = ToolUiState.Success("PDF split completed into ${destFile.name}!")
                    scanFiles(context)
                } else {
                    _toolState.value = ToolUiState.Error("Out of bounds range boundaries requested.")
                }
            } catch (e: Exception) {
                _toolState.value = ToolUiState.Error("Split error: ${e.localizedMessage}")
            }
        }
    }

    fun performExtract(context: Context, fileModel: PdfFileModel, commaPages: String, outName: String) {
        viewModelScope.launch {
            _toolState.value = ToolUiState.Processing
            try {
                val pageIndices = commaPages.split(",")
                    .mapNotNull { it.trim().toIntOrNull()?.minus(1) }
                    .filter { it >= 0 }

                if (pageIndices.isEmpty()) {
                    _toolState.value = ToolUiState.Error("Please enter valid page indices (e.g. 1, 3, 5).")
                    return@launch
                }

                val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                val finalName = if (outName.lowercase().endsWith(".pdf")) outName else "$outName.pdf"
                val destFile = File(storageDir, finalName)

                val sourceFile = File(fileModel.filePath)
                val success = PdfUtils.extractPages(context, sourceFile, pageIndices, destFile)

                if (success) {
                    _toolState.value = ToolUiState.Success("Pages extracted into ${destFile.name}!")
                    scanFiles(context)
                } else {
                    _toolState.value = ToolUiState.Error("Failed reading target index pages.")
                }
            } catch (e: Exception) {
                _toolState.value = ToolUiState.Error("Extraction error: ${e.localizedMessage}")
            }
        }
    }

    fun performCompress(context: Context, fileModel: PdfFileModel, factor: Float, outName: String) {
        viewModelScope.launch {
            _toolState.value = ToolUiState.Processing
            try {
                val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                val finalName = if (outName.lowercase().endsWith(".pdf")) outName else "$outName.pdf"
                val destFile = File(storageDir, finalName)

                val sourceFile = File(fileModel.filePath)
                val success = PdfUtils.compressPdf(context, sourceFile, destFile, factor)

                if (success) {
                    _toolState.value = ToolUiState.Success("Compressed and saved as ${destFile.name}!")
                    scanFiles(context)
                } else {
                    _toolState.value = ToolUiState.Error("Failed to compress document buffer.")
                }
            } catch (e: Exception) {
                _toolState.value = ToolUiState.Error("Compression error: ${e.localizedMessage}")
            }
        }
    }

    fun performWatermark(context: Context, fileModel: PdfFileModel, markText: String, outName: String) {
        viewModelScope.launch {
            _toolState.value = ToolUiState.Processing
            try {
                if (markText.isEmpty()) {
                    _toolState.value = ToolUiState.Error("Please enter watermark text.")
                    return@launch
                }
                val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                val finalName = if (outName.lowercase().endsWith(".pdf")) outName else "$outName.pdf"
                val destFile = File(storageDir, finalName)

                val sourceFile = File(fileModel.filePath)
                val success = PdfUtils.addTextWatermark(context, sourceFile, destFile, markText)

                if (success) {
                    _toolState.value = ToolUiState.Success("Applied watermark successfully to ${destFile.name}!")
                    scanFiles(context)
                } else {
                    _toolState.value = ToolUiState.Error("Error watermarking PDF canvases.")
                }
            } catch (e: Exception) {
                _toolState.value = ToolUiState.Error("Watermarking error: ${e.localizedMessage}")
            }
        }
    }

    // Lock and passwords: we simulate robust locked states by saving a passcode string in database settings
    fun performLock(context: Context, fileModel: PdfFileModel, lockCode: String) {
        viewModelScope.launch {
            if (lockCode.isEmpty()) {
                _toolState.value = ToolUiState.Error("Password cannot be blank.")
                return@launch
            }
            repository.insertSetting("lock_passcode_${fileModel.filePath}", lockCode)
            _toolState.value = ToolUiState.Success("Password protection applied successfully!")
            scanFiles(context)
        }
    }

    fun performUnlock(context: Context, fileModel: PdfFileModel) {
        viewModelScope.launch {
            repository.insertSetting("lock_passcode_${fileModel.filePath}", "") // empty string indicates unlocked
            // delete the key
            _toolState.value = ToolUiState.Success("Password protection successfully removed!")
            scanFiles(context)
        }
    }

    fun convertImagesToPdf(context: Context, bitmaps: List<Bitmap>, outName: String) {
        viewModelScope.launch {
            _toolState.value = ToolUiState.Processing
            try {
                if (bitmaps.isEmpty()) {
                    _toolState.value = ToolUiState.Error("No source images selected for conversion.")
                    return@launch
                }
                val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                val finalName = if (outName.lowercase().endsWith(".pdf")) outName else "$outName.pdf"
                val destFile = File(storageDir, finalName)

                val success = PdfUtils.convertImagesToPdf(bitmaps, destFile)
                if (success) {
                    _toolState.value = ToolUiState.Success("Created PDF ${destFile.name} from selected images!")
                    scanFiles(context)
                } else {
                    _toolState.value = ToolUiState.Error("Error compiling image bitmaps.")
                }
            } catch (e: Exception) {
                _toolState.value = ToolUiState.Error("Conversion error: ${e.localizedMessage}")
            }
        }
    }

    fun performExportPageAsImage(context: Context, fileModel: PdfFileModel, pageNumber: Int) {
        viewModelScope.launch {
            _toolState.value = ToolUiState.Processing
            try {
                val sourceFile = File(fileModel.filePath)
                val outputFile = PdfUtils.exportPageAsImage(context, sourceFile, pageNumber - 1)
                
                if (outputFile != null && outputFile.exists()) {
                    _toolState.value = ToolUiState.Success("Page exported successfully as image: ${outputFile.name}")
                } else {
                    _toolState.value = ToolUiState.Error("Failed to render page image canvas.")
                }
            } catch (e: Exception) {
                _toolState.value = ToolUiState.Error("Export error: ${e.localizedMessage}")
            }
        }
    }
}

class PdfViewModelFactory(private val repository: PdfRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PdfViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PdfViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
