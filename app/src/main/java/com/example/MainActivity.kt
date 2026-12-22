package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ScanRecord
import com.example.ui.MainViewModel
import com.example.ui.PdfExportScope
import com.example.ui.UiEvent
import com.example.ui.components.ManualEntryDialog
import com.example.ui.components.PdfExportSheet
import com.example.ui.components.ScanResultSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PindaiKilatTheme
import com.example.util.PdfExportOptions
import com.example.util.PdfExporter
import kotlinx.coroutines.launch

private enum class AppTab(val labelRes: Int, val testTag: String) {
    SCAN(R.string.nav_scan, "nav_scan"),
    HISTORY(R.string.nav_history, "nav_history"),
    SETTINGS(R.string.nav_settings, "nav_settings"),
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            PindaiKilatTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
            ) {
                PindaiKilatApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun PindaiKilatApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val activeRecord by viewModel.activeRecord.collectAsStateWithLifecycle()
    val lastBatchRecord by viewModel.lastBatchRecord.collectAsStateWithLifecycle()
    val isDecodingImage by viewModel.isDecodingImage.collectAsStateWithLifecycle()
    val isExportingPdf by viewModel.isExportingPdf.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.SCAN) }
    var showManualDialog by remember { mutableStateOf(false) }
    var pdfSheetScope by remember { mutableStateOf<PdfExportScope?>(null) }

    // Pending SAF export state
    var pendingPdfRecords by remember { mutableStateOf<List<ScanRecord>>(emptyList()) }
    var pendingPdfOptions by remember { mutableStateOf(PdfExportOptions()) }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null && pendingPdfRecords.isNotEmpty()) {
            viewModel.exportPdfToUri(uri, pendingPdfRecords, pendingPdfOptions)
        }
    }

    val undoLabel = stringResource(R.string.history_undo)
    val noDataMsg = stringResource(R.string.pdf_no_data)

    // Back handler for secondary tabs & selection mode
    BackHandler(enabled = currentTab != AppTab.SCAN || historyState.isSelectionMode) {
        if (currentTab == AppTab.HISTORY && historyState.isSelectionMode) {
            viewModel.exitSelectionMode()
        } else {
            currentTab = AppTab.SCAN
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.undoRecord != null) undoLabel else null,
                        duration = if (event.undoRecord != null) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed && event.undoRecord != null) {
                        viewModel.restoreRecord(event.undoRecord)
                    }
                }
                is UiEvent.SharePdf -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Bagikan Laporan PDF"))
                    }.onFailure {
                        snackbarHostState.showSnackbar("Tidak ada aplikasi untuk membagikan PDF.")
                    }
                }
            }
        }
    }

    val startSavePdf: (List<ScanRecord>, PdfExportOptions) -> Unit = { records, options ->
        if (records.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar(noDataMsg) }
        } else {
            pendingPdfRecords = records
            pendingPdfOptions = options
            createPdfLauncher.launch(PdfExporter.suggestedFileName())
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            when (currentTab) {
                AppTab.SCAN -> ScannerScreen(
                    settings = settings,
                    lastBatchRecord = lastBatchRecord,
                    isDecodingImage = isDecodingImage,
                    isScannerActive = currentTab == AppTab.SCAN && activeRecord == null && !showManualDialog,
                    onBarcodeDetected = viewModel::onBarcodeDetectedFromCamera,
                    onPickImageUri = viewModel::decodeImageFromGallery,
                    onOpenManualEntry = { showManualDialog = true },
                    onOpenBatchRecord = viewModel::openRecordDetail,
                    onToggleBatchMode = viewModel::setBatchMode,
                    modifier = contentModifier,
                )

                AppTab.HISTORY -> HistoryScreen(
                    state = historyState,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onFilterChange = viewModel::setFilter,
                    onCycleSort = viewModel::cycleSort,
                    onItemClick = { record ->
                        if (historyState.isSelectionMode) {
                            viewModel.toggleItemSelected(record.id)
                        } else {
                            viewModel.openRecordDetail(record)
                        }
                    },
                    onItemLongClick = { record -> viewModel.toggleItemSelected(record.id) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onDeleteItem = viewModel::deleteRecord,
                    onToggleSelectionMode = viewModel::toggleSelectionMode,
                    onSelectAll = viewModel::selectAllFiltered,
                    onDeleteSelected = viewModel::deleteSelected,
                    onOpenPdfExport = { scopeSelected -> pdfSheetScope = scopeSelected },
                    onGoToScanner = { currentTab = AppTab.SCAN },
                    modifier = contentModifier,
                )

                AppTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    totalRecords = historyState.totalCount,
                    dbSizeBytes = historyState.dbSizeBytes,
                    onThemeModeChange = viewModel::setThemeMode,
                    onDynamicColorChange = viewModel::setDynamicColor,
                    onVibrateChange = viewModel::setVibrateOnScan,
                    onBeepChange = viewModel::setBeepOnScan,
                    onAutoSaveChange = viewModel::setAutoSaveHistory,
                    onPreventDupChange = viewModel::setPreventDuplicates,
                    onBatchModeChange = viewModel::setBatchMode,
                    onExportAllPdf = { pdfSheetScope = PdfExportScope.ALL },
                    onClearAllHistory = viewModel::clearAllHistory,
                    modifier = contentModifier,
                )
            }
        }

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { TabIcon(tab = tab, selected = selected) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                    mainContent(Modifier.weight(1f))
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { TabIcon(tab = tab, selected = selected) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                mainContent(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                )
            }
        }

        // Exporting PDF loading overlay
        AnimatedVisibility(
            visible = isExportingPdf,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = stringResource(R.string.pdf_exporting),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }

    // Active Scan Result / History Detail Bottom Sheet
    activeRecord?.let { record ->
        ScanResultSheet(
            record = record,
            onDismiss = viewModel::closeRecordDetail,
            onToggleFavorite = viewModel::toggleFavorite,
            onSaveNote = viewModel::updateNote,
            onExportPdf = { item ->
                startSavePdf(
                    listOf(item),
                    PdfExportOptions(
                        title = "Detail Barcode • ${item.displayTitle.take(28)}",
                        includeNotes = true,
                        includeSummary = false,
                    ),
                )
            },
            onDelete = viewModel::deleteRecord,
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        )
    }

    // Manual Entry Dialog
    if (showManualDialog) {
        ManualEntryDialog(
            onDismiss = { showManualDialog = false },
            onSubmit = { value, formatName, note ->
                viewModel.addManualBarcode(value, formatName, note)
            },
        )
    }

    // PDF Export Bottom Sheet
    pdfSheetScope?.let { initialScope ->
        PdfExportSheet(
            allCount = historyState.totalCount,
            filteredCount = historyState.filteredRecords.size,
            favoriteCount = historyState.favoriteCount,
            selectedCount = historyState.selectedIds.size,
            initialScope = initialScope,
            onDismiss = { pdfSheetScope = null },
            onSavePdf = { exportScope, options ->
                pdfSheetScope = null
                startSavePdf(viewModel.recordsForScope(exportScope), options)
            },
            onSharePdf = { exportScope, options ->
                pdfSheetScope = null
                viewModel.exportAndSharePdf(viewModel.recordsForScope(exportScope), options)
            },
        )
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean) {
    when (tab) {
        AppTab.SCAN -> Icon(
            painter = painterResource(R.drawable.ic_qr_scanner),
            contentDescription = stringResource(tab.labelRes),
            modifier = Modifier.size(24.dp),
        )
        AppTab.HISTORY -> Icon(
            painter = painterResource(R.drawable.ic_history),
            contentDescription = stringResource(tab.labelRes),
            modifier = Modifier.size(24.dp),
        )
        AppTab.SETTINGS -> Icon(
            imageVector = if (selected) Icons.Filled.Settings else Icons.Outlined.Settings,
            contentDescription = stringResource(tab.labelRes),
            modifier = Modifier.size(24.dp),
        )
    }
}
