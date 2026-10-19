package com.uv.lumiqo.pdfreader

import android.app.PendingIntent
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SortBy {
    DATE_MODIFIED_DESC,
    DATE_MODIFIED_ASC,
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    SIZE_ASC
}

enum class FilterType {
    ALL,
    FAVORITES,
    RECENTS
}

sealed interface PendingAction {
    data class Delete(val pendingIntent: PendingIntent) : PendingAction
    data class Rename(val pendingIntent: PendingIntent, val pdfUri: String, val newName: String) : PendingAction
}

class PdfViewModel(context: Context) : ViewModel() {

    private val repository = PdfRepository(context)

    private val _pdfList = MutableStateFlow<List<PdfModel>>(emptyList())
    val pdfList: StateFlow<List<PdfModel>> = _pdfList.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filterType = MutableStateFlow(FilterType.ALL)
    val filterType: StateFlow<FilterType> = _filterType.asStateFlow()

    private val _sortBy = MutableStateFlow(SortBy.DATE_MODIFIED_DESC)
    val sortBy: StateFlow<SortBy> = _sortBy.asStateFlow()

    private val _pendingAction = MutableSharedFlow<PendingAction>()
    val pendingAction: SharedFlow<PendingAction> = _pendingAction.asSharedFlow()

    init {
        scanPdfs()
    }

    fun scanPdfs() {
        viewModelScope.launch {
            _isLoading.value = true
            val list = withContext(Dispatchers.IO) {
                repository.scanPdfs()
            }
            _pdfList.value = list
            _isLoading.value = false
        }
    }

    fun toggleFavorite(pdf: PdfModel) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.toggleFavorite(pdf.uriString)
            }
            // Update the local list state directly
            _pdfList.value = _pdfList.value.map {
                if (it.uriString == pdf.uriString) {
                    it.isFavorite = !it.isFavorite
                }
                it
            }
        }
    }

    fun openPdf(pdf: PdfModel) {
        viewModelScope.launch {
            val resolvedPageCount = withContext(Dispatchers.IO) {
                repository.addToRecent(pdf.uriString)
                repository.getOrResolvePageCount(pdf)
            }
            // Update last read time and page count locally
            _pdfList.value = _pdfList.value.map {
                if (it.uriString == pdf.uriString) {
                    it.lastReadTime = System.currentTimeMillis()
                    it.pageCount = resolvedPageCount
                }
                it
            }
        }
    }

    fun deletePdf(pdf: PdfModel) {
        viewModelScope.launch {
            val pendingIntent = withContext(Dispatchers.IO) {
                repository.deletePdf(pdf.uriString)
            }
            if (pendingIntent != null) {
                _pendingAction.emit(PendingAction.Delete(pendingIntent))
            } else {
                // If deleted directly (API < 29 or owned file on some versions)
                _pdfList.value = _pdfList.value.filter { it.uriString != pdf.uriString }
            }
        }
    }

    fun renamePdf(pdf: PdfModel, newName: String) {
        viewModelScope.launch {
            val pendingIntent = withContext(Dispatchers.IO) {
                repository.renamePdf(pdf.uriString, newName)
            }
            if (pendingIntent != null) {
                _pendingAction.emit(PendingAction.Rename(pendingIntent, pdf.uriString, newName))
            } else {
                // Rename succeeded directly
                scanPdfs()
            }
        }
    }

    fun onRenameApproved(pdfUri: String, newName: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.renamePdf(pdfUri, newName)
            }
            scanPdfs()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterType(filter: FilterType) {
        _filterType.value = filter
    }

    fun setSortBy(sort: SortBy) {
        _sortBy.value = sort
    }

    fun formatSize(bytes: Long): String {
        return repository.formatFileSize(bytes)
    }

    // Get helper function for UI to get list
    fun getFilteredAndSortedPdfs(): List<PdfModel> {
        var list = _pdfList.value

        // 1. Filter by tab / category
        list = when (_filterType.value) {
            FilterType.ALL -> list
            FilterType.FAVORITES -> list.filter { it.isFavorite }
            FilterType.RECENTS -> list.filter { it.lastReadTime > 0 }.sortedByDescending { it.lastReadTime }
        }

        // 2. Filter by search query
        val query = _searchQuery.value.trim()
        if (query.isNotEmpty()) {
            list = list.filter { it.displayName.contains(query, ignoreCase = true) }
        }

        // 3. Sort (if not recents tab, which is sorted by read time)
        if (_filterType.value != FilterType.RECENTS) {
            list = when (_sortBy.value) {
                SortBy.DATE_MODIFIED_DESC -> list.sortedByDescending { it.dateModified }
                SortBy.DATE_MODIFIED_ASC -> list.sortedBy { it.dateModified }
                SortBy.NAME_ASC -> list.sortedBy { it.displayName.lowercase() }
                SortBy.NAME_DESC -> list.sortedByDescending { it.displayName.lowercase() }
                SortBy.SIZE_DESC -> list.sortedByDescending { it.fileSize }
                SortBy.SIZE_ASC -> list.sortedBy { it.fileSize }
            }
        }

        return list
    }
}
