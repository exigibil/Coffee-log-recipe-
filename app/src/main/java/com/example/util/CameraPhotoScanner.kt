package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.lens.LabelLanguageDictionary
import com.example.data.lens.OcrScanPage
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognizer
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class CameraPhotoScanner(
    private val context: Context,
    private val safeCameraExecutor: Executor,
    private val getRecognizer: () -> TextRecognizer,
    private val getBarcodeScanner: () -> BarcodeScanner,
    private val isShutdown: () -> Boolean
) {
    companion object {
        private const val TAG = "CameraHelper"
    }

    private suspend fun processVisionTextAwait(image: InputImage): Text? {
        if (isShutdown()) return null
        return suspendCancellableCoroutine { cont ->
            try {
                getRecognizer().process(image)
                    .addOnSuccessListener(safeCameraExecutor) { visionText ->
                        if (!isShutdown() && cont.isActive) cont.resume(visionText)
                        else if (cont.isActive) cont.resume(null)
                    }
                    .addOnFailureListener(safeCameraExecutor) { e ->
                        Log.w(TAG, "ML Kit OCR failed", e)
                        if (cont.isActive) cont.resume(null)
                    }
                    .addOnCanceledListener(safeCameraExecutor) {
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (t: Throwable) {
                Log.w(TAG, "ML Kit OCR invocation failed", t)
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun processBarcodeUrlAwait(image: InputImage): String {
        if (isShutdown()) return ""
        return suspendCancellableCoroutine { cont ->
            try {
                getBarcodeScanner().process(image)
                    .addOnSuccessListener(safeCameraExecutor) { barcodes ->
                        val foundUrl = if (!isShutdown()) CameraBitmapAndOcrUtils.extractValidPassportUrl(barcodes) else ""
                        if (cont.isActive) cont.resume(foundUrl)
                    }
                    .addOnFailureListener(safeCameraExecutor) { e ->
                        Log.w(TAG, "Barcode scan failed", e)
                        if (cont.isActive) cont.resume("")
                    }
                    .addOnCanceledListener(safeCameraExecutor) {
                        if (cont.isActive) cont.resume("")
                    }
            } catch (t: Throwable) {
                Log.w(TAG, "Barcode scan invocation failed", t)
                if (cont.isActive) cont.resume("")
            }
        }
    }

    suspend fun scanPageAndBitmapFromUriAwait(uri: Uri): ScannedPhotoResult = withContext(Dispatchers.IO) {
        if (isShutdown()) {
            return@withContext ScannedPhotoResult(page = OcrScanPage(text = ""), uprightBitmap = null)
        }
        val hitOom = AtomicBoolean(false)
        val baseBitmap = CameraBitmapAndOcrUtils.decodeExifCorrectedBitmap(
            context = context,
            uri = uri,
            maxDim = CameraBitmapAndOcrUtils.PHOTO_DECODE_MAX_DIM,
            oomFlag = hitOom
        )
        if (hitOom.get()) {
            return@withContext ScannedPhotoResult(
                page = OcrScanPage(text = ""),
                uprightBitmap = null,
                errorMessage = CameraHelper.PHOTO_SCAN_OOM_ERROR
            )
        }
        if (baseBitmap == null) {
            Log.w(TAG, "Bitmap decode failed for $uri, attempting InputImage.fromFilePath fallback")
            return@withContext try {
                val fallbackImg = InputImage.fromFilePath(context, uri)
                val visionText = withTimeoutOrNull(15_000L) { processVisionTextAwait(fallbackImg) }
                val barcode = withTimeoutOrNull(4_000L) { processBarcodeUrlAwait(fallbackImg) }.orEmpty()
                val page = if (visionText != null) {
                    CameraBitmapAndOcrUtils.buildOcrScanPage(visionText, 0, 0, barcode)
                } else {
                    OcrScanPage(text = "", barcodeUrl = barcode)
                }
                ScannedPhotoResult(page = page, uprightBitmap = null)
            } catch (e: CancellationException) {
                throw e
            } catch (oom: OutOfMemoryError) {
                Log.e(TAG, "OOM in InputImage.fromFilePath fallback for $uri", oom)
                ScannedPhotoResult(
                    page = OcrScanPage(text = ""),
                    uprightBitmap = null,
                    errorMessage = CameraHelper.PHOTO_SCAN_OOM_ERROR
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Fallback InputImage.fromFilePath failed for $uri", t)
                ScannedPhotoResult(page = OcrScanPage(text = ""), uprightBitmap = null)
            }
        }

        var winningRotatedBitmap: Bitmap? = null
        try {
            val baseInput = InputImage.fromBitmap(baseBitmap, 0)
            var barcodeUrl = try {
                withTimeoutOrNull(4_000L) { processBarcodeUrlAwait(baseInput) }.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Barcode scan error for $uri", t)
                ""
            }

            val vision0 = withTimeoutOrNull(12_000L) { processVisionTextAwait(baseInput) }
            val page0 = if (vision0 != null) {
                CameraBitmapAndOcrUtils.buildOcrScanPage(vision0, baseBitmap.width, baseBitmap.height, barcodeUrl)
            } else {
                OcrScanPage(text = "", barcodeUrl = barcodeUrl, width = baseBitmap.width, height = baseBitmap.height)
            }
            val score0 = LabelLanguageDictionary.scoreRecognizedPage(page0)

            var bestPage = page0
            var bestScore = score0

            val needsRotationSearch = CameraBitmapAndOcrUtils.shouldTryOtherRotations(page0, score0)
            if (needsRotationSearch) {
                val rotationOrder = CameraBitmapAndOcrUtils.prioritizeRotations(page0)
                Log.d(TAG, "0° score low ($score0); trying rotations $rotationOrder")
                for (deg in rotationOrder) {
                    val rotated = CameraBitmapAndOcrUtils.rotateBitmap(baseBitmap, deg) ?: continue
                    var keptAsWinner = false
                    try {
                        val inputRot = InputImage.fromBitmap(rotated, 0)
                        if (barcodeUrl.isBlank()) {
                            val rotBarcode = withTimeoutOrNull(3_000L) { processBarcodeUrlAwait(inputRot) }.orEmpty()
                            if (rotBarcode.isNotBlank()) {
                                barcodeUrl = rotBarcode
                                if (bestPage.barcodeUrl.isBlank()) {
                                    bestPage = bestPage.copy(barcodeUrl = barcodeUrl)
                                }
                            }
                        }

                        val visionRot = withTimeoutOrNull(12_000L) { processVisionTextAwait(inputRot) }
                        if (visionRot != null) {
                            val pageRot = CameraBitmapAndOcrUtils.buildOcrScanPage(visionRot, rotated.width, rotated.height, barcodeUrl)
                            val scoreRot = LabelLanguageDictionary.scoreRecognizedPage(pageRot)
                            Log.d(TAG, "Rotation ${deg}° -> score=$scoreRot, lines=${pageRot.lines.size}")
                            if (scoreRot > bestScore) {
                                bestScore = scoreRot
                                bestPage = pageRot
                                CameraBitmapAndOcrUtils.safeRecycle(winningRotatedBitmap)
                                winningRotatedBitmap = rotated
                                keptAsWinner = true
                            }
                        }
                    } finally {
                        if (!keptAsWinner) {
                            CameraBitmapAndOcrUtils.safeRecycle(rotated)
                        }
                    }
                }
            } else {
                Log.d(TAG, "0° orientation already crisp (score=$score0, lines=${page0.lines.size})")
            }

            if (barcodeUrl.isNotBlank() && bestPage.barcodeUrl.isBlank()) {
                bestPage = bestPage.copy(barcodeUrl = barcodeUrl)
            }

            val winningSource = winningRotatedBitmap ?: baseBitmap
            val visionBitmap = CameraBitmapAndOcrUtils.scaleBitmapForVision(
                winningSource,
                CameraBitmapAndOcrUtils.PHOTO_DECODE_MAX_DIM
            )

            Log.d(TAG, "Selected bestScore=$bestScore for $uri, textLength=${bestPage.text.length}, barcodeLen=${bestPage.barcodeUrl.length}")
            ScannedPhotoResult(page = bestPage, uprightBitmap = visionBitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "OutOfMemoryError scanning photo $uri", oom)
            ScannedPhotoResult(
                page = OcrScanPage(text = ""),
                uprightBitmap = null,
                errorMessage = CameraHelper.PHOTO_SCAN_OOM_ERROR
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected error in scanPageAndBitmapFromUriAwait for $uri", t)
            ScannedPhotoResult(page = OcrScanPage(text = ""), uprightBitmap = null)
        } finally {
            CameraBitmapAndOcrUtils.safeRecycle(winningRotatedBitmap)
            CameraBitmapAndOcrUtils.safeRecycle(baseBitmap)
        }
    }

    fun scanTextAndBarcodeFromUri(
        uri: Uri,
        onSuccess: (text: String, barcodeUrl: String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        if (isShutdown()) {
            onError(IllegalStateException("CameraHelper is shut down"))
            return
        }
        val mainExecutor = ContextCompat.getMainExecutor(context)
        safeCameraExecutor.execute {
            val oomFlag = AtomicBoolean(false)
            val bitmap = CameraBitmapAndOcrUtils.decodeExifCorrectedBitmap(
                context = context,
                uri = uri,
                maxDim = CameraBitmapAndOcrUtils.PHOTO_DECODE_MAX_DIM,
                oomFlag = oomFlag
            )
            if (bitmap == null) {
                mainExecutor.execute {
                    if (isShutdown()) return@execute
                    val msg = if (oomFlag.get()) CameraHelper.PHOTO_SCAN_OOM_ERROR else "Unable to decode image from selected photo"
                    onError(Exception(msg))
                }
                return@execute
            }
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                getRecognizer().process(image)
                    .addOnSuccessListener(safeCameraExecutor) { visionText ->
                        if (isShutdown()) {
                            CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                            return@addOnSuccessListener
                        }
                        val text = visionText.text
                        try {
                            getBarcodeScanner().process(image)
                                .addOnSuccessListener(safeCameraExecutor) { barcodes ->
                                    val foundUrl = if (!isShutdown()) CameraBitmapAndOcrUtils.extractValidPassportUrl(barcodes) else ""
                                    CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                                    if (!isShutdown()) mainExecutor.execute { onSuccess(text, foundUrl) }
                                }
                                .addOnFailureListener(safeCameraExecutor) {
                                    CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                                    if (!isShutdown()) mainExecutor.execute { onSuccess(text, "") }
                                }
                                .addOnCanceledListener(safeCameraExecutor) {
                                    CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                                    if (!isShutdown()) mainExecutor.execute { onSuccess(text, "") }
                                }
                        } catch (_: Throwable) {
                            CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                            if (!isShutdown()) mainExecutor.execute { onSuccess(text, "") }
                        }
                    }
                    .addOnFailureListener(safeCameraExecutor) { e ->
                        CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                        Log.e(TAG, "OCR failed for image Uri", e)
                        if (!isShutdown()) mainExecutor.execute { onError(e) }
                    }
                    .addOnCanceledListener(safeCameraExecutor) {
                        CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                        if (!isShutdown()) mainExecutor.execute { onError(Exception("OCR canceled")) }
                    }
            } catch (t: Throwable) {
                CameraBitmapAndOcrUtils.safeRecycle(bitmap)
                if (!isShutdown()) mainExecutor.execute { onError(t) }
            }
        }
    }

    fun scanTextFromBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int = 0,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (isShutdown()) return
        val mainExecutor = ContextCompat.getMainExecutor(context)
        try {
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            getRecognizer().process(image)
                .addOnSuccessListener(safeCameraExecutor) { visionText ->
                    if (!isShutdown()) mainExecutor.execute { onSuccess(visionText.text) }
                }
                .addOnFailureListener(safeCameraExecutor) { e ->
                    Log.e(TAG, "OCR failed for bitmap", e)
                    if (!isShutdown()) mainExecutor.execute { onError(e) }
                }
        } catch (e: Exception) {
            if (!isShutdown()) onError(e)
        }
    }
}
