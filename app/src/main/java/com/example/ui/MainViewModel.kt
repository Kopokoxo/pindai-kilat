package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.ScanRecord
import com.example.data.ScanRepository
import com.example.data.UserSettings
import com.example.scanner.BarcodeDecoder
import com.example.scanner.DecodedBarcode
import com.example.ui.theme.ThemeMode
import com.example.util.BarcodeHelper
import com.example.util.FeedbackHelper
import com.example.util.PdfExportOptions
import com.example.util.PdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HistoryFilter {
    ALL,
    QR,
    PRODUCT,
    OTHER_1D,
    OTHER_2D,
    FAVORITE,
}

enum class HistorySort {
    NEWEST,
    OLDEST,
    ALPHABETICAL,
}

enum class PdfExportScope {
    ALL,
    FILTERED,
    FAVORITE,
    SELECTED,
}

sealed interface UiEvent {
    data class ShowMessage(val message: String, val undoRecord: ScanRecord? = null) : UiEvent
    data class SharePdf(val uri: Uri) : UiEvent
}

data class HistoryUiState(
    val allRecords: List<ScanRecord> = emptyList(),
    val filteredRecords: List<ScanRecord> = emptyList(),
    val searchQuery: String = "",
    val filter: HistoryFilter = HistoryFilter.ALL,
    val sort: HistorySort = HistorySort.NEWEST,
    val selectedIds: Set<Long> = emptySet(),
    val isSelectionMode: Boolean = false,
    val totalCount: Int = 0,
    val uniqueFormatCount: Int = 0,
    val favoriteCount: Int = 0,
    val dbSizeBytes: Long = 0L,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = ScanRepository(application, db.scanDao())
    private val preferences = AppPreferences(application)
    private val imageDecoder = BarcodeDecoder()

    val settings: StateFlow<UserSettings> = preferences.settings

    private val _searchQuery = MutableStateFlow("")
    private val _filter = MutableStateFlow(HistoryFilter.ALL)
    private val _sort = MutableStateFlow(HistorySort.NEWEST)
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _isSelectionMode = MutableStateFlow(false)
    private val _dbSizeBytes = MutableStateFlow(0L)

    private val _activeRecord = MutableStateFlow<ScanRecord?>(null)
    val activeRecord: StateFlow<ScanRecord?> = _activeRecord.asStateFlow()

    private val _lastBatchRecord = MutableStateFlow<ScanRecord?>(null)
    val lastBatchRecord: StateFlow<ScanRecord?> = _lastBatchRecord.asStateFlow()

    private val _isDecodingImage = MutableStateFlow(false)
    val isDecodingImage: StateFlow<Boolean> = _isDecodingImage.asStateFlow()

    private val _isExportingPdf = MutableStateFlow(false)
    val isExportingPdf: StateFlow<Boolean> = _isExportingPdf.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var lastScanValue: String? = null
    private var lastScanTimeMs: Long = 0L

    private data class HistoryControls(
        val query: String,
        val filter: HistoryFilter,
        val sort: HistorySort,
        val selectedIds: Set<Long>,
        val isSelectionMode: Boolean,
    )

    private val controlsFlow = combine(
        _searchQuery,
        _filter,
        _sort,
        _selectedIds,
        _isSelectionMode,
    ) { query, filter, sort, selectedIds, selectionMode ->
        HistoryControls(query, filter, sort, selectedIds, selectionMode)
    }

    val historyState: StateFlow<HistoryUiState> = combine(
        repository.allScans,
        controlsFlow,
        _dbSizeBytes,
    ) { allRecords, controls, dbSize ->
        val filtered = applyFilterAndSort(allRecords, controls.query, controls.filter, controls.sort)
        HistoryUiState(
            allRecords = allRecords,
            filteredRecords = filtered,
            searchQuery = controls.query,
            filter = controls.filter,
            sort = controls.sort,
            selectedIds = controls.selectedIds.intersect(allRecords.map { it.id }.toSet()),
            isSelectionMode = controls.isSelectionMode,
            totalCount = allRecords.size,
            uniqueFormatCount = allRecords.map { it.format }.distinct().size,
            favoriteCount = allRecords.count { it.isFavorite },
            dbSizeBytes = dbSize,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(),
    )

    init {
        refreshDbSize()
    }

    private fun refreshDbSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _dbSizeBytes.value = repository.getDatabaseSizeBytes()
        }
    }

    private fun applyFilterAndSort(
        records: List<ScanRecord>,
        query: String,
        filter: HistoryFilter,
        sort: HistorySort,
    ): List<ScanRecord> {
        val trimmedQuery = query.trim()
        val byFilter = records.filter { record ->
            when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.QR -> record.format == "QR_CODE"
                HistoryFilter.PRODUCT -> BarcodeHelper.isProductFormat(record.format)
                HistoryFilter.OTHER_1D -> BarcodeHelper.formatGroup(record.format) == "1D"
                HistoryFilter.OTHER_2D -> BarcodeHelper.formatGroup(record.format) == "2D" && record.format != "QR_CODE"
                HistoryFilter.FAVORITE -> record.isFavorite
            }
        }
        val byQuery = if (trimmedQuery.isEmpty()) {
            byFilter
        } else {
            byFilter.filter { record ->
                record.rawValue.contains(trimmedQuery, ignoreCase = true) ||
                    record.displayTitle.contains(trimmedQuery, ignoreCase = true) ||
                    record.note.contains(trimmedQuery, ignoreCase = true) ||
                    BarcodeHelper.formatLabel(record.format).contains(trimmedQuery, ignoreCase = true)
            }
        }
        return when (sort) {
            HistorySort.NEWEST -> byQuery.sortedByDescending { it.timestamp }
            HistorySort.OLDEST -> byQuery.sortedBy { it.timestamp }
            HistorySort.ALPHABETICAL -> byQuery.sortedBy { it.displayTitle.lowercase() }
        }
    }

    fun onBarcodeDetectedFromCamera(decoded: DecodedBarcode) {
        val currentSettings = settings.value
        val now = System.currentTimeMillis()
        if (currentSettings.preventDuplicates &&
            decoded.rawValue == lastScanValue &&
            (now - lastScanTimeMs) < 3_000L
        ) {
            return
        }
        // In single-scan mode, avoid firing again while detail sheet is open
        if (!currentSettings.batchMode && _activeRecord.value != null) {
            return
        }
        lastScanValue = decoded.rawValue
        lastScanTimeMs = now
        handleNewBarcode(decoded, forceOpenSheet = !currentSettings.batchMode)
    }

    fun decodeImageFromGallery(uri: Uri) {
        viewModelScope.launch {
            _isDecodingImage.value = true
            val decoded = withContext(Dispatchers.IO) {
                imageDecoder.decodeFromUri(getApplication(), uri)
            }
            _isDecodingImage.value = false
            if (decoded != null) {
                handleNewBarcode(decoded, forceOpenSheet = true)
            } else {
                _events.emit(UiEvent.ShowMessage("Tidak ada barcode yang terdeteksi pada gambar tersebut."))
            }
        }
    }

    fun addManualBarcode(rawValue: String, formatName: String, note: String) {
        val cleaned = rawValue.trim()
        if (cleaned.isEmpty()) return
        val category = BarcodeHelper.detectCategory(cleaned, formatName)
        val title = BarcodeHelper.buildDisplayTitle(cleaned, formatName, category)
        val record = ScanRecord(
            rawValue = cleaned,
            format = formatName,
            category = category.code,
            displayTitle = title,
            note = note.trim(),
            timestamp = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            val id = repository.insert(record)
            refreshDbSize()
            val saved = record.copy(id = id)
            _activeRecord.value = saved
            _lastBatchRecord.value = saved
        }
    }

    private fun handleNewBarcode(decoded: DecodedBarcode, forceOpenSheet: Boolean) {
        val currentSettings = settings.value
        FeedbackHelper.triggerScanFeedback(
            context = getApplication(),
            vibrate = currentSettings.vibrateOnScan,
            beep = currentSettings.beepOnScan,
        )
        val category = BarcodeHelper.detectCategory(decoded.rawValue, decoded.formatName)
        val title = BarcodeHelper.buildDisplayTitle(decoded.rawValue, decoded.formatName, category)
        val record = ScanRecord(
            rawValue = decoded.rawValue,
            format = decoded.formatName,
            category = category.code,
            displayTitle = title,
            timestamp = System.currentTimeMillis(),
        )

        viewModelScope.launch {
            val saved = if (currentSettings.autoSaveHistory) {
                val id = repository.insert(record)
                refreshDbSize()
                record.copy(id = id)
            } else {
                record
            }
            _lastBatchRecord.value = saved
            if (forceOpenSheet) {
                _activeRecord.value = saved
            }
        }
    }

    fun openRecordDetail(record: ScanRecord) {
        _activeRecord.value = record
    }

    fun closeRecordDetail() {
        _activeRecord.value = null
    }

    fun updateNote(record: ScanRecord, note: String) {
        val trimmed = note.trim()
        viewModelScope.launch {
            if (record.id > 0L) {
                repository.updateNote(record.id, trimmed)
                refreshDbSize()
            } else {
                // If auto-save was off, persist when user saves a note
                val id = repository.insert(record.copy(note = trimmed))
                refreshDbSize()
                _activeRecord.value = record.copy(id = id, note = trimmed)
                _events.emit(UiEvent.ShowMessage("Catatan disimpan"))
                return@launch
            }
            if (_activeRecord.value?.id == record.id) {
                _activeRecord.value = _activeRecord.value?.copy(note = trimmed)
            }
            if (_lastBatchRecord.value?.id == record.id) {
                _lastBatchRecord.value = _lastBatchRecord.value?.copy(note = trimmed)
            }
            _events.emit(UiEvent.ShowMessage("Catatan disimpan"))
        }
    }

    fun toggleFavorite(record: ScanRecord) {
        val next = !record.isFavorite
        viewModelScope.launch {
            if (record.id > 0L) {
                repository.updateFavorite(record.id, next)
            }
            if (_activeRecord.value?.id == record.id) {
                _activeRecord.value = _activeRecord.value?.copy(isFavorite = next)
            }
            if (_lastBatchRecord.value?.id == record.id) {
                _lastBatchRecord.value = _lastBatchRecord.value?.copy(isFavorite = next)
            }
        }
    }

    fun deleteRecord(record: ScanRecord) {
        viewModelScope.launch {
            if (record.id > 0L) {
                repository.deleteById(record.id)
                refreshDbSize()
            }
            if (_activeRecord.value?.id == record.id) {
                _activeRecord.value = null
            }
            if (_lastBatchRecord.value?.id == record.id) {
                _lastBatchRecord.value = null
            }
            _events.emit(UiEvent.ShowMessage("Item dihapus dari riwayat", undoRecord = record))
        }
    }

    fun restoreRecord(record: ScanRecord) {
        viewModelScope.launch {
            repository.insert(record.copy(id = 0))
            refreshDbSize()
        }
    }

    fun deleteSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteByIds(ids)
            refreshDbSize()
            exitSelectionMode()
            _events.emit(UiEvent.ShowMessage("${ids.size} item dihapus dari riwayat"))
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.deleteAll()
            refreshDbSize()
            _lastBatchRecord.value = null
            _activeRecord.value = null
            exitSelectionMode()
            _events.emit(UiEvent.ShowMessage("Semua riwayat telah dihapus"))
        }
    }

    // History filters & selection
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: HistoryFilter) {
        _filter.value = filter
    }

    fun cycleSort() {
        _sort.value = when (_sort.value) {
            HistorySort.NEWEST -> HistorySort.OLDEST
            HistorySort.OLDEST -> HistorySort.ALPHABETICAL
            HistorySort.ALPHABETICAL -> HistorySort.NEWEST
        }
    }

    fun setSort(sort: HistorySort) {
        _sort.value = sort
    }

    fun toggleSelectionMode() {
        val next = !_isSelectionMode.value
        _isSelectionMode.value = next
        if (!next) _selectedIds.value = emptySet()
    }

    fun toggleItemSelected(id: Long) {
        if (!_isSelectionMode.value) _isSelectionMode.value = true
        _selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAllFiltered() {
        _isSelectionMode.value = true
        _selectedIds.value = historyState.value.filteredRecords.map { it.id }.toSet()
    }

    fun exitSelectionMode() {
        _isSelectionMode.value = false
        _selectedIds.value = emptySet()
    }

    // PDF Export
    fun recordsForScope(scope: PdfExportScope): List<ScanRecord> {
        val state = historyState.value
        return when (scope) {
            PdfExportScope.ALL -> state.allRecords
            PdfExportScope.FILTERED -> state.filteredRecords
            PdfExportScope.FAVORITE -> state.allRecords.filter { it.isFavorite }
            PdfExportScope.SELECTED -> state.allRecords.filter { it.id in state.selectedIds }
        }
    }

    fun exportPdfToUri(uri: Uri, records: List<ScanRecord>, options: PdfExportOptions) {
        viewModelScope.launch {
            _isExportingPdf.value = true
            val result = withContext(Dispatchers.IO) {
                PdfExporter.exportToUri(getApplication(), uri, records, options)
            }
            _isExportingPdf.value = false
            result.fold(
                onSuccess = { _events.emit(UiEvent.ShowMessage("PDF berhasil disimpan (${records.size} data)")) },
                onFailure = { _events.emit(UiEvent.ShowMessage("Gagal membuat berkas PDF. Coba lagi.")) },
            )
        }
    }

    fun exportAndSharePdf(records: List<ScanRecord>, options: PdfExportOptions) {
        if (records.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Tidak ada data yang dipilih untuk diekspor."))
            }
            return
        }
        viewModelScope.launch {
            _isExportingPdf.value = true
            val result = withContext(Dispatchers.IO) {
                PdfExporter.exportToCacheForShare(getApplication(), records, options)
            }
            _isExportingPdf.value = false
            result.fold(
                onSuccess = { uri -> _events.emit(UiEvent.SharePdf(uri)) },
                onFailure = { _events.emit(UiEvent.ShowMessage("Gagal membuat berkas PDF. Coba lagi.")) },
            )
        }
    }

    // Preferences
    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    fun setDynamicColor(enabled: Boolean) = preferences.setDynamicColor(enabled)
    fun setVibrateOnScan(enabled: Boolean) = preferences.setVibrateOnScan(enabled)
    fun setBeepOnScan(enabled: Boolean) = preferences.setBeepOnScan(enabled)
    fun setAutoSaveHistory(enabled: Boolean) = preferences.setAutoSaveHistory(enabled)
    fun setPreventDuplicates(enabled: Boolean) = preferences.setPreventDuplicates(enabled)
    fun setBatchMode(enabled: Boolean) = preferences.setBatchMode(enabled)
}
