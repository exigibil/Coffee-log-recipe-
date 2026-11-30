package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.LabelLanguageDictionary
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.text.Text
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max

data class ScannedPhotoResult(
    val page: OcrScanPage,
    val uprightBitmap: Bitmap?,
    val errorMessage: String? = null
)

internal object CameraBitmapAndOcrUtils {
    private const val TAG = "CameraHelper"
    const val PHOTO_DECODE_MAX_DIM = 1400

    fun buildOcrScanPage(
        visionText: Text,
        width: Int = 0,
        height: Int = 0,
        barcodeUrl: String = ""
    ): OcrScanPage {
        val lineBoxes = mutableListOf<OcrLineBox>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val rect = line.boundingBox
                val t = line.text.trim()
                if (t.isNotBlank() && rect != null) {
                    lineBoxes.add(
                        OcrLineBox(
                            text = t,
                            left = rect.left,
                            top = rect.top,
                            right = rect.right,
                            bottom = rect.bottom,
                            angle = line.angle
                        )
                    )
                }
            }
        }
        val sortedLines = lineBoxes.sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
        val rebuiltText = if (sortedLines.isNotEmpty()) {
            sortedLines.joinToString("\n") { it.text }
        } else {
            visionText.text.trim()
        }
        return OcrScanPage(
            text = rebuiltText,
            lines = sortedLines,
            barcodeUrl = barcodeUrl,
            width = width,
            height = height
        )
    }

    /**
     * Decodes a sampled ARGB_8888 bitmap from [uri] (max dimension ~1400 px) and applies EXIF orientation physically
     * so `0` degrees matches the EXIF-corrected orientation. Immediately recycles intermediate bitmaps.
     */
    fun decodeExifCorrectedBitmap(
        context: Context,
        uri: Uri,
        maxDim: Int = PHOTO_DECODE_MAX_DIM,
        oomFlag: AtomicBoolean? = null
    ): Bitmap? {
        return try {
            val exifOrientation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to read EXIF orientation for $uri", t)
                ExifInterface.ORIENTATION_NORMAL
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) {
                Log.w(TAG, "Image bounds invalid ($w x $h) for $uri")
                return null
            }

            var sampleSize = 1
            while ((w / (sampleSize * 2)) >= maxDim || (h / (sampleSize * 2)) >= maxDim) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawDecoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return null

            val decoded = if (max(rawDecoded.width, rawDecoded.height) > maxDim + 200) {
                val scaled = scaleBitmapForVision(rawDecoded, maxDim)
                if (scaled != null && scaled !== rawDecoded) {
                    safeRecycle(rawDecoded)
                    scaled
                } else {
                    rawDecoded
                }
            } else {
                rawDecoded
            }

            val matrix = Matrix()
            when (exifOrientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
            }

            if (matrix.isIdentity) {
                decoded
            } else {
                val transformed = try {
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                } catch (oom: OutOfMemoryError) {
                    oomFlag?.set(true)
                    safeRecycle(decoded)
                    throw oom
                }
                if (transformed !== decoded) {
                    safeRecycle(decoded)
                }
                transformed
            }
        } catch (oom: OutOfMemoryError) {
            oomFlag?.set(true)
            Log.e(TAG, "OutOfMemoryError decoding bitmap for $uri", oom)
            null
        } catch (t: Throwable) {
            Log.e(TAG, "Error decoding EXIF-corrected bitmap for $uri", t)
            null
        }
    }

    fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap? {
        if (degrees == 0) return source
        return try {
            if (source.isRecycled) return null
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "OutOfMemoryError rotating bitmap ${degrees}deg", oom)
            throw oom
        } catch (t: Throwable) {
            Log.w(TAG, "Failed rotating bitmap ${degrees}deg", t)
            null
        }
    }

    fun scaleBitmapForVision(source: Bitmap, maxSide: Int = PHOTO_DECODE_MAX_DIM): Bitmap? {
        return try {
            if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
            val largest = max(source.width, source.height)
            if (largest <= maxSide) {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                val ratio = maxSide.toFloat() / largest.toFloat()
                val dstW = (source.width * ratio).toInt().coerceAtLeast(1)
                val dstH = (source.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(source, dstW, dstH, true)
            }
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "OutOfMemoryError scaling bitmap for vision", oom)
            throw oom
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to scale bitmap for vision", t)
            null
        }
    }

    fun safeRecycle(bmp: Bitmap?) {
        try {
            if (bmp != null && !bmp.isRecycled) {
                bmp.recycle()
            }
        } catch (_: Throwable) {}
    }

    fun extractValidPassportUrl(barcodes: List<Barcode>): String {
        for (barcode in barcodes) {
            if (barcode.format != Barcode.FORMAT_QR_CODE && barcode.format != Barcode.FORMAT_UNKNOWN) {
                continue
            }
            val candidates = listOfNotNull(
                barcode.rawValue?.trim(),
                barcode.url?.url?.trim()
            )
            val valid = candidates
                .map { CoffeeLensParser.normalizeValidHttpUrl(it) }
                .filter { it.isNotBlank() }
                .maxByOrNull { it.length }
            if (!valid.isNullOrBlank()) {
                return valid
            }
        }
        return ""
    }

    fun shouldTryOtherRotations(page0: OcrScanPage, score0: Double): Boolean {
        if (page0.text.isBlank()) return true
        if (page0.lines.isEmpty()) return true
        val verticalCount = page0.lines.count { it.text.length >= 3 && it.height > it.width }
        val horizontalCount = page0.lines.count { it.text.length >= 3 && it.width >= it.height }
        if (verticalCount > horizontalCount) return true
        val meanAbsAngle = page0.lines.map { abs(it.angle) }.average()
        if (meanAbsAngle > 22.0) return true
        val spatialFieldCount = LabelLanguageDictionary.extractFieldsFromSpatialBlocks(page0.lines).size
        if (spatialFieldCount == 0 && score0 < 75.0) return true
        return false
    }

    fun prioritizeRotations(page0: OcrScanPage): List<Int> {
        val avgAngle = if (page0.lines.isNotEmpty()) page0.lines.map { it.angle }.average() else 0.0
        return when {
            avgAngle > 45.0 -> listOf(270, 90, 180)
            avgAngle < -45.0 -> listOf(90, 270, 180)
            else -> listOf(90, 270, 180)
        }
    }
}
