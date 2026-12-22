package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScanRecord
import com.example.ui.theme.MonoCodeStyle
import com.example.util.BarcodeHelper
import com.example.util.ScanCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanResultSheet(
    record: ScanRecord,
    onDismiss: () -> Unit,
    onToggleFavorite: (ScanRecord) -> Unit,
    onSaveNote: (ScanRecord, String) -> Unit,
    onExportPdf: (ScanRecord) -> Unit,
    onDelete: (ScanRecord) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val category = remember(record.category) { ScanCategory.fromCode(record.category) }
    val wifiInfo = remember(record.rawValue) { BarcodeHelper.parseWifi(record.rawValue) }
    var noteText by remember(record.id, record.note) { mutableStateOf(record.note) }
    val noteChanged = noteText.trim() != record.note.trim()

    val copiedMsg = stringResource(R.string.result_copied)
    val wifiCopiedMsg = stringResource(R.string.result_wifi_copied)
    val noAppMsg = stringResource(R.string.result_no_app_found)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    CategoryIcon(
                        category = category,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FormatBadge(formatName = record.format)
                        Text(
                            text = categoryLabel(category),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatFullTimestamp(record.timestamp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { onToggleFavorite(record) },
                    modifier = Modifier.testTag("result_favorite_button"),
                ) {
                    if (record.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = stringResource(R.string.result_favorite_remove),
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_star_outline),
                            contentDescription = stringResource(R.string.result_favorite_add),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("result_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.result_action_close),
                    )
                }
            }

            // Decoded payload card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (wifiInfo != null) {
                        WifiDetailRow(stringResource(R.string.result_detail_wifi_ssid), wifiInfo.ssid.ifBlank { "—" })
                        WifiDetailRow(stringResource(R.string.result_detail_wifi_security), wifiInfo.security)
                        WifiDetailRow(stringResource(R.string.result_detail_wifi_pass), wifiInfo.password.ifBlank { "(Tanpa sandi)" })
                    } else {
                        SelectionContainer {
                            Text(
                                text = record.rawValue,
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Smart primary action button
            val smartActionLabel = when (category) {
                ScanCategory.URL -> stringResource(R.string.result_action_open_url)
                ScanCategory.PHONE -> stringResource(R.string.result_action_call)
                ScanCategory.EMAIL -> stringResource(R.string.result_action_email)
                ScanCategory.SMS -> stringResource(R.string.result_action_sms)
                ScanCategory.GEO -> stringResource(R.string.result_action_map)
                ScanCategory.WIFI -> if (!wifiInfo?.password.isNullOrBlank()) stringResource(R.string.result_action_copy_wifi) else null
                else -> null
            }

            if (smartActionLabel != null) {
                Button(
                    onClick = {
                        if (category == ScanCategory.WIFI && !wifiInfo?.password.isNullOrBlank()) {
                            copyText(context, "Wi-Fi Password", wifiInfo.password)
                            onShowMessage(wifiCopiedMsg)
                        } else {
                            val opened = BarcodeHelper.openSmartAction(context, record.rawValue, category)
                            if (!opened) onShowMessage(noAppMsg)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("result_smart_action_button"),
                ) {
                    CategoryIcon(
                        category = category,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(smartActionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }

            // Quick utility action row (Copy, Share, PDF, Delete)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                QuickActionTile(
                    label = stringResource(R.string.result_action_copy),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("result_copy_button"),
                    onClick = {
                        copyText(context, "PindaiKilat", record.rawValue)
                        onShowMessage(copiedMsg)
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = stringResource(R.string.result_action_copy),
                        modifier = Modifier.size(20.dp),
                    )
                }
                QuickActionTile(
                    label = stringResource(R.string.result_action_share),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("result_share_button"),
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, record.rawValue)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, record.displayTitle))
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.result_action_share),
                        modifier = Modifier.size(20.dp),
                    )
                }
                QuickActionTile(
                    label = stringResource(R.string.result_action_export_pdf),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("result_export_pdf_button"),
                    onClick = { onExportPdf(record) },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pdf),
                        contentDescription = stringResource(R.string.result_action_export_pdf),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (record.id > 0L) {
                    QuickActionTile(
                        label = stringResource(R.string.result_action_delete),
                        isDestructive = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("result_delete_button"),
                        onClick = { onDelete(record) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.result_action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Personal note field
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(stringResource(R.string.result_note_label)) },
                    placeholder = { Text(stringResource(R.string.result_note_placeholder)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("result_note_input"),
                )
                if (noteChanged) {
                    FilledTonalButton(
                        onClick = { onSaveNote(record, noteText) },
                        modifier = Modifier
                            .align(Alignment.End)
                            .height(48.dp)
                            .testTag("result_save_note_button"),
                    ) {
                        Text(stringResource(R.string.result_note_save))
                    }
                }
            }

            // Generated offline barcode visual preview
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.result_preview_barcode),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BarcodePreviewImage(
                    rawValue = record.rawValue,
                    formatName = record.format,
                )
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("result_scan_again_button"),
            ) {
                Text(stringResource(R.string.result_action_scan_again))
            }
        }
    }
}

@Composable
private fun WifiDetailRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isDestructive) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier.height(64.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            icon()
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
