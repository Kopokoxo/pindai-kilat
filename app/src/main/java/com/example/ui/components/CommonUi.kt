package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.OfflineBadgeGreen
import com.example.util.BarcodeHelper
import com.example.util.ScanCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CategoryIcon(
    category: ScanCategory,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    when (category) {
        ScanCategory.URL -> Icon(painterResource(R.drawable.ic_link), contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.WIFI -> Icon(painterResource(R.drawable.ic_wifi), contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.EMAIL -> Icon(Icons.Outlined.Email, contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.PHONE -> Icon(Icons.Outlined.Phone, contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.SMS -> Icon(painterResource(R.drawable.ic_sms), contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.GEO -> Icon(painterResource(R.drawable.ic_map), contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.CONTACT -> Icon(Icons.Outlined.Person, contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.PRODUCT -> Icon(painterResource(R.drawable.ic_barcode), contentDescription = null, tint = tint, modifier = modifier)
        ScanCategory.TEXT -> Icon(painterResource(R.drawable.ic_note), contentDescription = null, tint = tint, modifier = modifier)
    }
}

@Composable
fun categoryLabel(category: ScanCategory): String = when (category) {
    ScanCategory.URL -> stringResource(R.string.category_url)
    ScanCategory.WIFI -> stringResource(R.string.category_wifi)
    ScanCategory.EMAIL -> stringResource(R.string.category_email)
    ScanCategory.PHONE -> stringResource(R.string.category_phone)
    ScanCategory.SMS -> stringResource(R.string.category_sms)
    ScanCategory.GEO -> stringResource(R.string.category_geo)
    ScanCategory.CONTACT -> stringResource(R.string.category_contact)
    ScanCategory.PRODUCT -> stringResource(R.string.category_product)
    ScanCategory.TEXT -> stringResource(R.string.category_text)
}

@Composable
fun OfflineStatusPill(
    darkOverlay: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (darkOverlay) Color.Black.copy(alpha = 0.45f) else MaterialTheme.colorScheme.secondaryContainer
    val textColor = if (darkOverlay) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
    Surface(
        color = bgColor,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(OfflineBadgeGreen),
            )
            Text(
                text = stringResource(R.string.offline_badge),
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
            )
        }
    }
}

@Composable
fun FormatBadge(
    formatName: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        Text(
            text = BarcodeHelper.formatLabel(formatName),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun BarcodePreviewImage(
    rawValue: String,
    formatName: String,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(rawValue, formatName) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(rawValue, formatName) {
        bitmap = withContext(Dispatchers.Default) {
            BarcodeHelper.generateBarcodeBitmap(rawValue, formatName)
        }
    }

    val rendered = bitmap ?: return
    val isSquare = formatName == "QR_CODE" || formatName == "DATA_MATRIX" || formatName == "AZTEC"

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(14.dp),
    ) {
        Image(
            bitmap = rendered.asImageBitmap(),
            contentDescription = stringResource(R.string.result_preview_barcode),
            contentScale = ContentScale.Fit,
            modifier = if (isSquare) {
                Modifier.size(148.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            },
        )
    }
}

fun formatGroupHeader(timestamp: Long, todayLabel: String, yesterdayLabel: String): String {
    val nowCal = Calendar.getInstance()
    val targetCal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return todayLabel

    nowCal.add(Calendar.DAY_OF_YEAR, -1)
    val isYesterday = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) return yesterdayLabel

    return SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date(timestamp))
}

fun formatTimeOnly(timestamp: Long): String {
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
}

fun formatFullTimestamp(timestamp: Long): String {
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(timestamp))
}
