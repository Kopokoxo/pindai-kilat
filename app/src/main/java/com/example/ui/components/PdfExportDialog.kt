package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.PdfExportScope
import com.example.util.PdfExportOptions
import com.example.util.PdfExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfExportSheet(
    allCount: Int,
    filteredCount: Int,
    favoriteCount: Int,
    selectedCount: Int,
    initialScope: PdfExportScope,
    onDismiss: () -> Unit,
    onSavePdf: (PdfExportScope, PdfExportOptions) -> Unit,
    onSharePdf: (PdfExportScope, PdfExportOptions) -> Unit,
) {
    val defaultTitle = stringResource(R.string.pdf_default_title)
    var reportTitle by remember { mutableStateOf(defaultTitle) }
    var scope by remember { mutableStateOf(initialScope) }
    var includeNotes by remember { mutableStateOf(true) }
    var includeSummary by remember { mutableStateOf(true) }

    val activeCount = when (scope) {
        PdfExportScope.ALL -> allCount
        PdfExportScope.FILTERED -> filteredCount
        PdfExportScope.FAVORITE -> favoriteCount
        PdfExportScope.SELECTED -> selectedCount
    }
    val estKb = PdfExporter.estimatePdfSizeKb(activeCount)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pdf),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(9.dp),
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.pdf_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(R.string.pdf_est_info, activeCount, estKb),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = reportTitle,
                onValueChange = { reportTitle = it },
                label = { Text(stringResource(R.string.pdf_report_title_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_title_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.pdf_scope_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item {
                        FilterChip(
                            selected = scope == PdfExportScope.ALL,
                            onClick = { scope = PdfExportScope.ALL },
                            label = { Text(stringResource(R.string.pdf_scope_all, allCount)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = scope == PdfExportScope.FILTERED,
                            onClick = { scope = PdfExportScope.FILTERED },
                            label = { Text(stringResource(R.string.pdf_scope_filtered, filteredCount)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = scope == PdfExportScope.FAVORITE,
                            onClick = { scope = PdfExportScope.FAVORITE },
                            label = { Text(stringResource(R.string.pdf_scope_favorite, favoriteCount)) },
                        )
                    }
                    if (selectedCount > 0) {
                        item {
                            FilterChip(
                                selected = scope == PdfExportScope.SELECTED,
                                onClick = { scope = PdfExportScope.SELECTED },
                                label = { Text(stringResource(R.string.pdf_scope_selected, selectedCount)) },
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.pdf_include_summary),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = includeSummary,
                            onCheckedChange = { includeSummary = it },
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.pdf_include_notes),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = includeNotes,
                            onCheckedChange = { includeNotes = it },
                        )
                    }
                }
            }

            val options = PdfExportOptions(
                title = reportTitle.trim().ifBlank { defaultTitle },
                includeNotes = includeNotes,
                includeSummary = includeSummary,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = { onSharePdf(scope, options) },
                    enabled = activeCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pdf_share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.pdf_share_button))
                }
                Button(
                    onClick = { onSavePdf(scope, options) },
                    enabled = activeCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pdf_save_button"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pdf),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.pdf_save_button))
                }
            }
        }
    }
}
