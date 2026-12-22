package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScanRecord
import com.example.ui.HistoryFilter
import com.example.ui.HistorySort
import com.example.ui.HistoryUiState
import com.example.ui.PdfExportScope
import com.example.ui.components.CategoryIcon
import com.example.ui.components.FormatBadge
import com.example.ui.components.OfflineStatusPill
import com.example.ui.components.formatGroupHeader
import com.example.ui.components.formatTimeOnly
import com.example.ui.theme.MonoCodeStyle
import com.example.util.BarcodeHelper
import com.example.util.ScanCategory

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (HistoryFilter) -> Unit,
    onCycleSort: () -> Unit,
    onItemClick: (ScanRecord) -> Unit,
    onItemLongClick: (ScanRecord) -> Unit,
    onToggleFavorite: (ScanRecord) -> Unit,
    onDeleteItem: (ScanRecord) -> Unit,
    onToggleSelectionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onOpenPdfExport: (PdfExportScope) -> Unit,
    onGoToScanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchVisible by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }

    val todayLabel = stringResource(R.string.history_today)
    val yesterdayLabel = stringResource(R.string.history_yesterday)

    val groupedRecords = remember(state.filteredRecords, todayLabel, yesterdayLabel) {
        state.filteredRecords.groupBy {
            formatGroupHeader(it.timestamp, todayLabel, yesterdayLabel)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Top bar (regular or selection mode)
            if (state.isSelectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    IconButton(onClick = onToggleSelectionMode) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.history_cancel_select),
                        )
                    }
                    Text(
                        text = stringResource(R.string.history_selected_count, state.selectedIds.size),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onSelectAll,
                        modifier = Modifier.testTag("history_select_all_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.history_select_all),
                        )
                    }
                    IconButton(
                        onClick = { onOpenPdfExport(PdfExportScope.SELECTED) },
                        enabled = state.selectedIds.isNotEmpty(),
                        modifier = Modifier.testTag("history_export_selected_pdf"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pdf),
                            contentDescription = stringResource(R.string.history_export_pdf),
                        )
                    }
                    IconButton(
                        onClick = { showDeleteSelectedDialog = true },
                        enabled = state.selectedIds.isNotEmpty(),
                        modifier = Modifier.testTag("history_delete_selected_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.history_delete_selected),
                            tint = if (state.selectedIds.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.history_title),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.history_summary_total, state.totalCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("•", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                            Text(
                                text = stringResource(R.string.history_summary_formats, state.uniqueFormatCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible) onSearchQueryChange("")
                        },
                        modifier = Modifier.testTag("history_search_toggle"),
                    ) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.history_search_hint),
                        )
                    }
                    if (state.allRecords.isNotEmpty()) {
                        IconButton(
                            onClick = onToggleSelectionMode,
                            modifier = Modifier.testTag("history_select_mode_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_checklist),
                                contentDescription = stringResource(R.string.history_select_mode),
                            )
                        }
                    }
                }
            }

            // Search bar
            AnimatedVisibility(visible = searchVisible && !state.isSelectionMode) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.history_search_hint)) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.clear_search),
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("history_search_input"),
                )
            }

            // Filter chips + Sort
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                item {
                    FilterChip(
                        selected = state.filter == HistoryFilter.ALL,
                        onClick = { onFilterChange(HistoryFilter.ALL) },
                        label = { Text(stringResource(R.string.history_filter_all)) },
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == HistoryFilter.QR,
                        onClick = { onFilterChange(HistoryFilter.QR) },
                        label = { Text(stringResource(R.string.history_filter_qr)) },
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == HistoryFilter.PRODUCT,
                        onClick = { onFilterChange(HistoryFilter.PRODUCT) },
                        label = { Text(stringResource(R.string.history_filter_product)) },
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == HistoryFilter.OTHER_1D,
                        onClick = { onFilterChange(HistoryFilter.OTHER_1D) },
                        label = { Text(stringResource(R.string.history_filter_1d)) },
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == HistoryFilter.OTHER_2D,
                        onClick = { onFilterChange(HistoryFilter.OTHER_2D) },
                        label = { Text(stringResource(R.string.history_filter_2d)) },
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == HistoryFilter.FAVORITE,
                        onClick = { onFilterChange(HistoryFilter.FAVORITE) },
                        label = { Text(stringResource(R.string.history_filter_fav)) },
                    )
                }
            }

            // Compact summary & PDF Export bar
            if (state.allRecords.isNotEmpty() && !state.isSelectionMode) {
                val sortLabel = when (state.sort) {
                    HistorySort.NEWEST -> stringResource(R.string.history_sort_newest)
                    HistorySort.OLDEST -> stringResource(R.string.history_sort_oldest)
                    HistorySort.ALPHABETICAL -> stringResource(R.string.history_sort_az)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    TextButton(
                        onClick = onCycleSort,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("history_sort_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sort),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(sortLabel, style = MaterialTheme.typography.labelLarge)
                    }

                    FilledTonalButton(
                        onClick = {
                            val defaultScope = if (state.filteredRecords.size != state.allRecords.size) {
                                PdfExportScope.FILTERED
                            } else {
                                PdfExportScope.ALL
                            }
                            onOpenPdfExport(defaultScope)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("history_export_pdf_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pdf),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.history_export_pdf))
                    }
                }
            }

            // Main content list or empty state
            if (state.allRecords.isEmpty()) {
                HistoryEmptyState(
                    isFiltered = false,
                    onGoToScanner = onGoToScanner,
                    modifier = Modifier.weight(1f),
                )
            } else if (state.filteredRecords.isEmpty()) {
                HistoryEmptyState(
                    isFiltered = true,
                    onGoToScanner = onGoToScanner,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    groupedRecords.forEach { (header, itemsInGroup) ->
                        item(key = "header_$header") {
                            Text(
                                text = header,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                            )
                        }
                        items(itemsInGroup, key = { it.id }) { record ->
                            ScanHistoryCard(
                                record = record,
                                isSelectionMode = state.isSelectionMode,
                                isSelected = record.id in state.selectedIds,
                                onClick = { onItemClick(record) },
                                onLongClick = { onItemLongClick(record) },
                                onToggleFavorite = { onToggleFavorite(record) },
                                onDelete = { onDeleteItem(record) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteSelectedDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteSelectedDialog = false },
            title = { Text(stringResource(R.string.history_delete_confirm_title)) },
            text = { Text(stringResource(R.string.history_delete_selected_desc, state.selectedIds.size)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteSelectedDialog = false
                        onDeleteSelected()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteSelectedDialog = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScanHistoryCard(
    record: ScanRecord,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    val category = remember(record.category) { ScanCategory.fromCode(record.category) }
    val bgColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = if (isSelected) 2.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("history_item_card_${record.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    CategoryIcon(
                        category = category,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FormatBadge(formatName = record.format)
                    Text(
                        text = formatTimeOnly(record.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = record.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = record.rawValue,
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (record.note.isNotBlank()) {
                    Text(
                        text = record.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!isSelectionMode) {
                IconButton(onClick = onToggleFavorite) {
                    if (record.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = stringResource(R.string.result_favorite_remove),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_star_outline),
                            contentDescription = stringResource(R.string.result_favorite_add),
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.result_action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryEmptyState(
    isFiltered: Boolean,
    onGoToScanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(80.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_history),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(22.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(
                if (isFiltered) R.string.history_empty_filtered_title else R.string.history_empty_title,
            ),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isFiltered) R.string.history_empty_filtered_desc else R.string.history_empty_desc,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        OfflineStatusPill()
        if (!isFiltered) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onGoToScanner,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("history_start_scan_button"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_qr_scanner),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.history_start_scan))
            }
        }
    }
}
