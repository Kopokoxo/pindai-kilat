package com.example.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.example.util.BarcodeHelper
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

data class DecodedBarcode(
    val rawValue: String,
    val formatName: String,
)

class BarcodeDecoder {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to BarcodeHelper.allZxingFormats,
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.CHARACTER_SET to "UTF-8",
            ),
        )
    }

    private var frameCounter = 0

    fun decodeImageProxy(imageProxy: ImageProxy): DecodedBarcode? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val buffer = plane.buffer
        buffer.rewind()

        // Extract compact contiguous Y luminance array safely honoring rowStride
        val yData = ByteArray(width * height)
        if (rowStride == width) {
            buffer.get(yData, 0, minOf(yData.size, buffer.remaining()))
        } else {
            val rowBuffer = ByteArray(rowStride)
            for (row in 0 until height) {
                val bytesToRead = minOf(rowStride, buffer.remaining())
                if (bytesToRead <= 0) break
                buffer.get(rowBuffer, 0, bytesToRead)
                System.arraycopy(rowBuffer, 0, yData, row * width, minOf(width, bytesToRead))
            }
        }

        // Crop slightly toward the center reticle (85% of frame) for faster, cleaner reads
        val cropLeft = (width * 0.08f).toInt()
        val cropTop = (height * 0.08f).toInt()
        val cropWidth = (width * 0.84f).toInt().coerceAtLeast(1)
        val cropHeight = (height * 0.84f).toInt().coerceAtLeast(1)

        // Try upright first
        decodeYuv(yData, width, height, cropLeft, cropTop, cropWidth, cropHeight)?.let { return it }

        // Alternate frames also try 90-degree rotated luminance for vertical 1D barcodes
        frameCounter++
        if (frameCounter % 2 == 0) {
            val rotated = rotate90(yData, width, height)
            val rotWidth = height
            val rotHeight = width
            val rCropLeft = (rotWidth * 0.08f).toInt()
            val rCropTop = (rotHeight * 0.08f).toInt()
            val rCropWidth = (rotWidth * 0.84f).toInt().coerceAtLeast(1)
            val rCropHeight = (rotHeight * 0.84f).toInt().coerceAtLeast(1)
            decodeYuv(rotated, rotWidth, rotHeight, rCropLeft, rCropTop, rCropWidth, rCropHeight)?.let { return it }
        }

        return null
    }

    private fun decodeYuv(
        data: ByteArray,
        dataWidth: Int,
        dataHeight: Int,
        left: Int,
        top: Int,
        width: Int,
        height: Int,
    ): DecodedBarcode? {
        val source = PlanarYUVLuminanceSource(
            data,
            dataWidth,
            dataHeight,
            left,
            top,
            width,
            height,
            false,
        )
        return tryDecodeSource(source)
    }

    private fun tryDecodeSource(source: com.google.zxing.LuminanceSource): DecodedBarcode? {
        // Attempt 1: HybridBinarizer (best for QR/2D and uneven lighting)
        runCatching {
            val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
            reader.reset()
            return DecodedBarcode(result.text, result.barcodeFormat.name)
        }.onFailure {
            reader.reset()
            if (it !is NotFoundException) {
                // Continue gracefully to fallback binarizer
            }
        }
        // Attempt 2: GlobalHistogramBinarizer (often stronger for 1D linear barcodes)
        runCatching {
            val result = reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(source)))
            reader.reset()
            return DecodedBarcode(result.text, result.barcodeFormat.name)
        }.onFailure {
            reader.reset()
        }
        return null
    }

    private fun rotate90(data: ByteArray, width: Int, height: Int): ByteArray {
        val rotated = ByteArray(data.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                rotated[x * height + height - y - 1] = data[y * width + x]
            }
        }
        return rotated
    }

    fun decodeFromUri(context: Context, uri: Uri): DecodedBarcode? {
        val bitmap = loadSampledBitmap(context, uri, maxDimension = 1400) ?: return null
        return try {
            decodeBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeBitmap(bitmap: Bitmap): DecodedBarcode? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        tryDecodeSource(source)?.let { return it }
        // Try inverted luminance for white-on-dark QR codes
        return tryDecodeSource(source.invert())
    }

    private fun loadSampledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        } ?: return null

        val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        if (maxSide <= 0) return null

        var sampleSize = 1
        while (maxSide / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }
}
