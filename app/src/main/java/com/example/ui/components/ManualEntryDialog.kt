package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.google.zxing.BarcodeFormat

private val manualFormats = listOf(
    BarcodeFormat.QR_CODE to "QR Code",
    BarcodeFormat.EAN_13 to "EAN-13",
    BarcodeFormat.CODE_128 to "Code 128",
    BarcodeFormat.CODE_39 to "Code 39",
    BarcodeFormat.UPC_A to "UPC-A",
    BarcodeFormat.EAN_8 to "EAN-8",
    BarcodeFormat.DATA_MATRIX to "Data Matrix",
    BarcodeFormat.PDF_417 to "PDF417",
    BarcodeFormat.AZTEC to "Aztec",
)

@Composable
fun ManualEntryDialog(
    onDismiss: () -> Unit,
    onSubmit: (value: String, formatName: String, note: String) -> Unit,
) {
    var value by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedFormat by remember { mutableStateOf(BarcodeFormat.QR_CODE.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.manual_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.manual_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(stringResource(R.string.manual_value_label)) },
                    placeholder = { Text(stringResource(R.string.manual_value_placeholder)) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_value_input"),
                )
                Text(
                    text = stringResource(R.string.manual_format_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(manualFormats, key = { it.first.name }) { (format, label) ->
                        FilterChip(
                            selected = selectedFormat == format.name,
                            onClick = { selectedFormat = format.name },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.manual_note_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_note_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(value, selectedFormat, note)
                    onDismiss()
                },
                enabled = value.isNotBlank(),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("manual_save_button"),
            ) {
                Text(stringResource(R.string.manual_save))
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
    )
}
