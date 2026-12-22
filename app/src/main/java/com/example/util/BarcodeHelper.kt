package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import java.util.Locale

enum class ScanCategory(val code: String) {
    URL("URL"),
    WIFI("WIFI"),
    EMAIL("EMAIL"),
    PHONE("PHONE"),
    SMS("SMS"),
    GEO("GEO"),
    CONTACT("CONTACT"),
    PRODUCT("PRODUCT"),
    TEXT("TEXT");

    companion object {
        fun fromCode(code: String): ScanCategory = entries.firstOrNull { it.code == code } ?: TEXT
    }
}

data class WifiInfo(
    val ssid: String,
    val password: String,
    val security: String,
)

data class SupportedFormatInfo(
    val zxingFormat: BarcodeFormat,
    val label: String,
    val group: String,
)

object BarcodeHelper {
    val supportedFormats: List<SupportedFormatInfo> = listOf(
        SupportedFormatInfo(BarcodeFormat.QR_CODE, "QR Code", "2D"),
        SupportedFormatInfo(BarcodeFormat.DATA_MATRIX, "Data Matrix", "2D"),
        SupportedFormatInfo(BarcodeFormat.AZTEC, "Aztec", "2D"),
        SupportedFormatInfo(BarcodeFormat.PDF_417, "PDF417", "2D"),
        SupportedFormatInfo(BarcodeFormat.EAN_13, "EAN-13", "Produk"),
        SupportedFormatInfo(BarcodeFormat.EAN_8, "EAN-8", "Produk"),
        SupportedFormatInfo(BarcodeFormat.UPC_A, "UPC-A", "Produk"),
        SupportedFormatInfo(BarcodeFormat.UPC_E, "UPC-E", "Produk"),
        SupportedFormatInfo(BarcodeFormat.CODE_128, "Code 128", "1D"),
        SupportedFormatInfo(BarcodeFormat.CODE_39, "Code 39", "1D"),
        SupportedFormatInfo(BarcodeFormat.CODE_93, "Code 93", "1D"),
        SupportedFormatInfo(BarcodeFormat.ITF, "ITF", "1D"),
        SupportedFormatInfo(BarcodeFormat.CODABAR, "Codabar", "1D"),
        SupportedFormatInfo(BarcodeFormat.RSS_14, "RSS-14", "1D"),
        SupportedFormatInfo(BarcodeFormat.RSS_EXPANDED, "RSS Expanded", "1D"),
    )

    val allZxingFormats: List<BarcodeFormat> = supportedFormats.map { it.zxingFormat }

    fun formatLabel(formatName: String): String {
        return supportedFormats.firstOrNull { it.zxingFormat.name == formatName }?.label
            ?: formatName.replace('_', ' ')
    }

    fun formatGroup(formatName: String): String {
        return supportedFormats.firstOrNull { it.zxingFormat.name == formatName }?.group ?: "1D"
    }

    fun isProductFormat(formatName: String): Boolean {
        return formatName == BarcodeFormat.EAN_13.name ||
            formatName == BarcodeFormat.EAN_8.name ||
            formatName == BarcodeFormat.UPC_A.name ||
            formatName == BarcodeFormat.UPC_E.name
    }

    fun detectCategory(raw: String, formatName: String): ScanCategory {
        val trimmed = raw.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        return when {
            lower.startsWith("http://") || lower.startsWith("https://") -> ScanCategory.URL
            lower.startsWith("wifi:") -> ScanCategory.WIFI
            lower.startsWith("mailto:") || lower.startsWith("matmsg:") -> ScanCategory.EMAIL
            lower.startsWith("tel:") -> ScanCategory.PHONE
            lower.startsWith("smsto:") || lower.startsWith("sms:") -> ScanCategory.SMS
            lower.startsWith("geo:") -> ScanCategory.GEO
            lower.startsWith("begin:vcard") || lower.startsWith("mecard:") -> ScanCategory.CONTACT
            isProductFormat(formatName) -> ScanCategory.PRODUCT
            trimmed.matches(Regex("^\\+?\\d{7,15}$")) && !isProductFormat(formatName) -> ScanCategory.PHONE
            else -> ScanCategory.TEXT
        }
    }

    fun buildDisplayTitle(raw: String, formatName: String, category: ScanCategory): String {
        val trimmed = raw.trim()
        return when (category) {
            ScanCategory.URL -> {
                val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
                uri?.host?.removePrefix("www.") ?: trimmed.take(40)
            }
            ScanCategory.WIFI -> parseWifi(trimmed)?.ssid?.ifBlank { "Jaringan Wi-Fi" } ?: "Jaringan Wi-Fi"
            ScanCategory.EMAIL -> trimmed.removePrefix("mailto:").removePrefix("MAILTO:").substringBefore("?").take(40)
            ScanCategory.PHONE -> trimmed.removePrefix("tel:").removePrefix("TEL:").take(32)
            ScanCategory.SMS -> trimmed.removePrefix("smsto:").removePrefix("SMSTO:").removePrefix("sms:").substringBefore(":").take(32)
            ScanCategory.GEO -> trimmed.removePrefix("geo:").substringBefore("?").take(40)
            ScanCategory.CONTACT -> extractContactName(trimmed) ?: "Kartu Kontak"
            ScanCategory.PRODUCT -> "${formatLabel(formatName)} • $trimmed"
            ScanCategory.TEXT -> trimmed.lineSequence().firstOrNull()?.take(48) ?: trimmed.take(48)
        }
    }

    fun parseWifi(raw: String): WifiInfo? {
        if (!raw.lowercase(Locale.ROOT).startsWith("wifi:")) return null
        val body = raw.substring(5)
        fun extract(key: String): String {
            val regex = Regex("(?:^|;)$key:((?:\\\\;|[^;])*)", RegexOption.IGNORE_CASE)
            return regex.find(body)?.groupValues?.getOrNull(1)
                ?.replace("\\;", ";")
                ?.replace("\\:", ":")
                ?.replace("\\\\", "\\")
                .orEmpty()
        }
        return WifiInfo(
            ssid = extract("S"),
            password = extract("P"),
            security = extract("T").ifBlank { "nopass" }.uppercase(Locale.ROOT),
        )
    }

    private fun extractContactName(raw: String): String? {
        raw.lineSequence().forEach { line ->
            if (line.startsWith("FN:", ignoreCase = true)) {
                return line.substring(3).trim().takeIf { it.isNotEmpty() }
            }
        }
        val mecardMatch = Regex("N:([^;]+)", RegexOption.IGNORE_CASE).find(raw)
        if (mecardMatch != null) {
            return mecardMatch.groupValues[1].replace(',', ' ').trim().takeIf { it.isNotEmpty() }
        }
        return null
    }

    fun generateBarcodeBitmap(content: String, formatName: String): Bitmap? {
        if (content.isBlank()) return null
        val format = runCatching { BarcodeFormat.valueOf(formatName) }.getOrNull() ?: BarcodeFormat.CODE_128
        val is2D = format == BarcodeFormat.QR_CODE ||
            format == BarcodeFormat.DATA_MATRIX ||
            format == BarcodeFormat.AZTEC
        val width = if (is2D) 420 else 720
        val height = if (is2D) 420 else 220

        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = MultiFormatWriter().encode(content, format, width, height, hints)
            val pixels = IntArray(matrix.width * matrix.height)
            for (y in 0 until matrix.height) {
                val offset = y * matrix.width
                for (x in 0 until matrix.width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    fun openSmartAction(context: Context, raw: String, category: ScanCategory): Boolean {
        val intent = when (category) {
            ScanCategory.URL -> Intent(Intent.ACTION_VIEW, Uri.parse(raw.trim()))
            ScanCategory.PHONE -> {
                val number = raw.trim().removePrefix("tel:").removePrefix("TEL:")
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            }
            ScanCategory.EMAIL -> {
                val mail = if (raw.trim().lowercase(Locale.ROOT).startsWith("mailto:")) {
                    raw.trim()
                } else {
                    "mailto:${raw.trim()}"
                }
                Intent(Intent.ACTION_SENDTO, Uri.parse(mail))
            }
            ScanCategory.SMS -> {
                val body = raw.trim().removePrefix("smsto:").removePrefix("SMSTO:").removePrefix("sms:")
                val number = body.substringBefore(":")
                val message = body.substringAfter(":", "")
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
                    if (message.isNotBlank()) putExtra("sms_body", message)
                }
            }
            ScanCategory.GEO -> Intent(Intent.ACTION_VIEW, Uri.parse(raw.trim()))
            else -> return false
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.getDefault(), "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
