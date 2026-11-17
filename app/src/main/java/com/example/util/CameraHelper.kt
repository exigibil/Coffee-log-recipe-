package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.data.lens.LabelLanguageDictionary
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ScannedPhotoResult(
    val page: OcrScanPage,
    val uprightBitmap: Bitmap?,
    val errorMessage: String? = null
)

class CameraHelper(private val context: Context) {

    companion object {
        private const val TAG = "CameraHelper"
        private const val PHOTO_DECODE_MAX_DIM = 1400
        private const val LIVE_ANALYSIS_THROTTLE_MS = 700L
        const val PHOTO_SCAN_OOM_ERROR = "Could not scan photo cleanly"
    }

    @Volatile
    private var isRecognizerInitialized = false
    @Volatile
    private var isBarcodeScannerInitialized = false

    private val recognizer: TextRecognizer by lazy {
        isRecognizerInitialized = true
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val barcodeScanner: BarcodeScanner by lazy {
        isBarcodeScannerInitialized = true
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }
    private val rawCameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val inFlightProxy = AtomicReference<ImageProxy?>(null)

    @Volatile
    private var isShutdown = false
    @Volatile
    private var isAnalysisPaused = false
    @Volatile
    private var lastAnalyzedFrameMs = 0L
    private val isProcessingFrame = AtomicBoolean(false)

    private val safeCameraExecutor = Executor { command ->
        if (isShutdown) return@Executor
        try {
            rawCameraExecutor.execute {
                if (!isShutdown) {
                    command.run()
                }
            }
        } catch (_: RejectedExecutionException) {
            // Ignore late callbacks if executor is shutting down or already shut down
        }
    }

    val isClosed: Boolean
        get() = isShutdown

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null

    /**
     * Start CameraX preview and real-time OCR text analysis on the provided PreviewView.
     * Binds Preview + ImageCapture + ImageAnalysis first, falling back to Preview + ImageAnalysis
     * when a device/emulator does not support 3 concurrent use cases.
     */
    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onTextRecognized: (String) -> Unit,
        onError: (Throwable) -> Unit,
        onPageRecognized: ((OcrScanPage) -> Unit)? = null
    ) {
        if (isShutdown) return
        isAnalysisPaused = false
        isProcessingFrame.set(false)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraProviderFuture = try {
            ProcessCameraProvider.getInstance(context)
        } catch (t: Throwable) {
            Log.e(TAG, "Unable to obtain ProcessCameraProvider", t)
            mainExecutor.execute { onError(t) }
            return
        }

        cameraProviderFuture.addListener({
            if (isShutdown || lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED) {
                return@addListener
            }
            try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider

                val cameraSelector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        onError(IllegalStateException("No camera available on this device"))
                        return@addListener
                    }
                }

                val preview = Preview.Builder()
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCapture = capture

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { ia ->
                        ia.setAnalyzer(safeCameraExecutor) { imageProxy ->
                            processImageProxy(imageProxy, onTextRecognized, onPageRecognized)
                        }
                    }
                imageAnalysis = analysis

                provider.unbindAll()
                camera = try {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        capture,
                        analysis
                    )
                } catch (bind3Err: Throwable) {
                    Log.w(TAG, "Preview+ImageCapture+ImageAnalysis unsupported; falling back to Preview+ImageAnalysis", bind3Err)
                    imageCapture = null
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        analysis
                    )
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Camera binding failed", t)
                onError(t)
            }
        }, mainExecutor)
    }

    fun pauseLiveAnalysis() {
        isAnalysisPaused = true
        try {
            imageAnalysis?.clearAnalyzer()
        } catch (_: Throwable) {}
    }

    @OptIn(ExperimentalGetImage::class)
    private fun processImageProxy(
        imageProxy: ImageProxy,
        onTextRecognized: (String) -> Unit,
        onPageRecognized: ((OcrScanPage) -> Unit)?
    ) {
        if (isShutdown || isAnalysisPaused) {
            safeCloseProxy(imageProxy)
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            safeCloseProxy(imageProxy)
            return
        }

        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastAnalyzedFrameMs < LIVE_ANALYSIS_THROTTLE_MS) {
            safeCloseProxy(imageProxy)
            return
        }
        if (!isProcessingFrame.compareAndSet(false, true)) {
            // Skip incoming frame while the previous frame is still being processed
            safeCloseProxy(imageProxy)
            return
        }
        lastAnalyzedFrameMs = now
        inFlightProxy.getAndSet(imageProxy)?.let { safeCloseProxy(it) }

        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val proxyWidth = imageProxy.width
        val proxyHeight = imageProxy.height
        val mainExecutor = ContextCompat.getMainExecutor(context)

        val image = try {
            InputImage.fromMediaImage(mediaImage, rotationDegrees)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to wrap mediaImage", t)
            isProcessingFrame.set(false)
            inFlightProxy.compareAndSet(imageProxy, null)
            safeCloseProxy(imageProxy)
            return
        }

        fun finishAndClose(visionText: Text?, detectedBarcodeUrl: String) {
            try {
                if (!isShutdown && !isAnalysisPaused) {
                    // Build OcrScanPage off the main thread (runs on safeCameraExecutor)
                    val page = if (visionText != null) {
                        buildOcrScanPage(visionText, proxyWidth, proxyHeight, detectedBarcodeUrl)
                    } else {
                        OcrScanPage(
                            text = "",
                            barcodeUrl = detectedBarcodeUrl,
                            width = proxyWidth,
                            height = proxyHeight
                        )
                    }
                    if (page.text.isNotBlank() || page.barcodeUrl.isNotBlank()) {
                        mainExecutor.execute {
                            if (!isShutdown && !isAnalysisPaused) {
                                try {
                                    if (page.text.isNotBlank()) onTextRecognized(page.text)
                                    onPageRecognized?.invoke(page)
                                } catch (cbErr: Throwable) {
                                    Log.w(TAG, "Live OCR callback error", cbErr)
                                }
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Live frame post-processing failed", t)
            } finally {
                isProcessingFrame.set(false)
                inFlightProxy.compareAndSet(imageProxy, null)
                safeCloseProxy(imageProxy)
            }
        }

        try {
            recognizer.process(image)
                .addOnSuccessListener(safeCameraExecutor) { visionText ->
                    if (isShutdown || isAnalysisPaused) {
                        finishAndClose(null, "")
                        return@addOnSuccessListener
                    }
                    try {
                        barcodeScanner.process(image)
                            .addOnSuccessListener(safeCameraExecutor) { barcodes ->
                                if (isShutdown || isAnalysisPaused) {
                                    finishAndClose(null, "")
                                } else {
                                    finishAndClose(visionText, extractValidPassportUrl(barcodes))
                                }
                            }
                            .addOnFailureListener(safeCameraExecutor) { e ->
                                Log.w(TAG, "Live frame barcode scan failed", e)
                                finishAndClose(visionText, "")
                            }
                            .addOnCanceledListener(safeCameraExecutor) {
                                finishAndClose(visionText, "")
                            }
                    } catch (t: Throwable) {
                        Log.w(TAG, "Barcode scanner invocation failed", t)
                        finishAndClose(visionText, "")
                    }
                }
                .addOnFailureListener(safeCameraExecutor) { e ->
                    Log.w(TAG, "Live frame OCR recognition failed", e)
                    finishAndClose(null, "")
                }
                .addOnCanceledListener(safeCameraExecutor) {
                    finishAndClose(null, "")
                }
        } catch (t: Throwable) {
            Log.w(TAG, "Text recognizer invocation failed", t)
            finishAndClose(null, "")
        }
    }

    private fun safeCloseProxy(imageProxy: ImageProxy) {
        try {
            imageProxy.close()
        } catch (_: Throwable) {}
    }

    private fun buildOcrScanPage(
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
    private fun decodeExifCorrectedBitmap(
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

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap? {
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

    private fun scaleBitmapForVision(source: Bitmap, maxSide: Int = PHOTO_DECODE_MAX_DIM): Bitmap? {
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

    private fun safeRecycle(bmp: Bitmap?) {
        try {
            if (bmp != null && !bmp.isRecycled) {
                bmp.recycle()
            }
        } catch (_: Throwable) {}
    }

    private suspend fun processVisionTextAwait(image: InputImage): Text? {
        if (isShutdown) return null
        return suspendCancellableCoroutine { cont ->
            try {
                recognizer.process(image)
                    .addOnSuccessListener(safeCameraExecutor) { visionText ->
                        if (!isShutdown && cont.isActive) cont.resume(visionText)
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

    private fun extractValidPassportUrl(barcodes: List<Barcode>): String {
        for (barcode in barcodes) {
            if (barcode.format != Barcode.FORMAT_QR_CODE && barcode.format != Barcode.FORMAT_UNKNOWN) {
                continue
            }
            val candidates = listOfNotNull(
                barcode.rawValue?.trim(),
                barcode.url?.url?.trim()
            )
            // Prefer the longest valid http/https URL so full path/query parameters are never truncated
            val valid = candidates
                .map { com.example.data.lens.CoffeeLensParser.normalizeValidHttpUrl(it) }
                .filter { it.isNotBlank() }
                .maxByOrNull { it.length }
            if (!valid.isNullOrBlank()) {
                return valid
            }
        }
        return ""
    }

    private suspend fun processBarcodeUrlAwait(image: InputImage): String {
        if (isShutdown) return ""
        return suspendCancellableCoroutine { cont ->
            try {
                barcodeScanner.process(image)
                    .addOnSuccessListener(safeCameraExecutor) { barcodes ->
                        val foundUrl = if (!isShutdown) extractValidPassportUrl(barcodes) else ""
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

    /**
     * Runs orientation-aware OCR + bounding-box extraction + QR scanning on a gallery photo [uri],
     * trying extra rotations ONLY when the 0° score is low, recycling intermediate and rotated
     * bitmaps right away, and catching OutOfMemoryError without crashing.
     */
    suspend fun scanPageAndBitmapFromUriAwait(uri: Uri): ScannedPhotoResult = withContext(Dispatchers.IO) {
        if (isShutdown) {
            return@withContext ScannedPhotoResult(page = OcrScanPage(text = ""), uprightBitmap = null)
        }
        val hitOom = AtomicBoolean(false)
        val baseBitmap = decodeExifCorrectedBitmap(uri, PHOTO_DECODE_MAX_DIM, hitOom)
        if (hitOom.get()) {
            return@withContext ScannedPhotoResult(
                page = OcrScanPage(text = ""),
                uprightBitmap = null,
                errorMessage = PHOTO_SCAN_OOM_ERROR
            )
        }
        if (baseBitmap == null) {
            Log.w(TAG, "Bitmap decode failed for $uri, attempting InputImage.fromFilePath fallback")
            return@withContext try {
                val fallbackImg = InputImage.fromFilePath(context, uri)
                val visionText = withTimeoutOrNull(15_000L) { processVisionTextAwait(fallbackImg) }
                val barcode = withTimeoutOrNull(4_000L) { processBarcodeUrlAwait(fallbackImg) }.orEmpty()
                val page = if (visionText != null) {
                    buildOcrScanPage(visionText, 0, 0, barcode)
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
                    errorMessage = PHOTO_SCAN_OOM_ERROR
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
                buildOcrScanPage(vision0, baseBitmap.width, baseBitmap.height, barcodeUrl)
            } else {
                OcrScanPage(text = "", barcodeUrl = barcodeUrl, width = baseBitmap.width, height = baseBitmap.height)
            }
            val score0 = LabelLanguageDictionary.scoreRecognizedPage(page0)

            var bestPage = page0
            var bestScore = score0

            val needsRotationSearch = shouldTryOtherRotations(page0, score0)
            if (needsRotationSearch) {
                val rotationOrder = prioritizeRotations(page0)
                Log.d(TAG, "0° score low ($score0); trying rotations $rotationOrder")
                for (deg in rotationOrder) {
                    val rotated = rotateBitmap(baseBitmap, deg) ?: continue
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
                            val pageRot = buildOcrScanPage(visionRot, rotated.width, rotated.height, barcodeUrl)
                            val scoreRot = LabelLanguageDictionary.scoreRecognizedPage(pageRot)
                            Log.d(TAG, "Rotation ${deg}° -> score=$scoreRot, lines=${pageRot.lines.size}")
                            if (scoreRot > bestScore) {
                                bestScore = scoreRot
                                bestPage = pageRot
                                safeRecycle(winningRotatedBitmap)
                                winningRotatedBitmap = rotated
                                keptAsWinner = true
                            }
                        }
                    } finally {
                        if (!keptAsWinner) {
                            safeRecycle(rotated)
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
            val visionBitmap = scaleBitmapForVision(winningSource, PHOTO_DECODE_MAX_DIM)

            Log.d(TAG, "Selected bestScore=$bestScore for $uri, textLength=${bestPage.text.length}, barcodeLen=${bestPage.barcodeUrl.length}")
            ScannedPhotoResult(page = bestPage, uprightBitmap = visionBitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "OutOfMemoryError scanning photo $uri", oom)
            ScannedPhotoResult(
                page = OcrScanPage(text = ""),
                uprightBitmap = null,
                errorMessage = PHOTO_SCAN_OOM_ERROR
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected error in scanPageAndBitmapFromUriAwait for $uri", t)
            ScannedPhotoResult(page = OcrScanPage(text = ""), uprightBitmap = null)
        } finally {
            safeRecycle(winningRotatedBitmap)
            safeRecycle(baseBitmap)
        }
    }

    private fun shouldTryOtherRotations(page0: OcrScanPage, score0: Double): Boolean {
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

    private fun prioritizeRotations(page0: OcrScanPage): List<Int> {
        val avgAngle = if (page0.lines.isNotEmpty()) page0.lines.map { it.angle }.average() else 0.0
        return when {
            avgAngle > 45.0 -> listOf(270, 90, 180)
            avgAngle < -45.0 -> listOf(90, 270, 180)
            else -> listOf(90, 270, 180)
        }
    }

    /**
     * Legacy compatibility: Scan text from an image Uri via callbacks.
     */
    fun scanTextFromUri(
        uri: Uri,
        onSuccess: (String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        scanTextAndBarcodeFromUri(
            uri = uri,
            onSuccess = { text, _ -> onSuccess(text) },
            onError = onError
        )
    }

    /**
     * Scan both OCR text and QR code / barcode from an image Uri with OOM protection.
     */
    fun scanTextAndBarcodeFromUri(
        uri: Uri,
        onSuccess: (text: String, barcodeUrl: String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        if (isShutdown) {
            onError(IllegalStateException("CameraHelper is shut down"))
            return
        }
        val mainExecutor = ContextCompat.getMainExecutor(context)
        safeCameraExecutor.execute {
            val oomFlag = AtomicBoolean(false)
            val bitmap = decodeExifCorrectedBitmap(uri, PHOTO_DECODE_MAX_DIM, oomFlag)
            if (bitmap == null) {
                mainExecutor.execute {
                    if (isShutdown) return@execute
                    val msg = if (oomFlag.get()) PHOTO_SCAN_OOM_ERROR else "Unable to decode image from selected photo"
                    onError(Exception(msg))
                }
                return@execute
            }
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(image)
                    .addOnSuccessListener(safeCameraExecutor) { visionText ->
                        if (isShutdown) {
                            safeRecycle(bitmap)
                            return@addOnSuccessListener
                        }
                        val text = visionText.text
                        try {
                            barcodeScanner.process(image)
                                .addOnSuccessListener(safeCameraExecutor) { barcodes ->
                                    val foundUrl = if (!isShutdown) extractValidPassportUrl(barcodes) else ""
                                    safeRecycle(bitmap)
                                    if (!isShutdown) mainExecutor.execute { onSuccess(text, foundUrl) }
                                }
                                .addOnFailureListener(safeCameraExecutor) {
                                    safeRecycle(bitmap)
                                    if (!isShutdown) mainExecutor.execute { onSuccess(text, "") }
                                }
                                .addOnCanceledListener(safeCameraExecutor) {
                                    safeRecycle(bitmap)
                                    if (!isShutdown) mainExecutor.execute { onSuccess(text, "") }
                                }
                        } catch (_: Throwable) {
                            safeRecycle(bitmap)
                            if (!isShutdown) mainExecutor.execute { onSuccess(text, "") }
                        }
                    }
                    .addOnFailureListener(safeCameraExecutor) { e ->
                        safeRecycle(bitmap)
                        Log.e(TAG, "OCR failed for image Uri", e)
                        if (!isShutdown) mainExecutor.execute { onError(e) }
                    }
                    .addOnCanceledListener(safeCameraExecutor) {
                        safeRecycle(bitmap)
                        if (!isShutdown) mainExecutor.execute { onError(Exception("OCR canceled")) }
                    }
            } catch (t: Throwable) {
                safeRecycle(bitmap)
                if (!isShutdown) mainExecutor.execute { onError(t) }
            }
        }
    }

    suspend fun scanTextFromUriAwait(uri: Uri): String = withContext(Dispatchers.IO) {
        scanTextAndBarcodeFromUriAwait(uri).first
    }

    suspend fun scanTextAndBarcodeFromUriAwait(uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val result = scanPageAndBitmapFromUriAwait(uri)
        try {
            result.page.text to result.page.barcodeUrl
        } finally {
            safeRecycle(result.uprightBitmap)
        }
    }

    fun scanTextFromBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int = 0,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (isShutdown) return
        val mainExecutor = ContextCompat.getMainExecutor(context)
        try {
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            recognizer.process(image)
                .addOnSuccessListener(safeCameraExecutor) { visionText ->
                    if (!isShutdown) mainExecutor.execute { onSuccess(visionText.text) }
                }
                .addOnFailureListener(safeCameraExecutor) { e ->
                    Log.e(TAG, "OCR failed for bitmap", e)
                    if (!isShutdown) mainExecutor.execute { onError(e) }
                }
        } catch (e: Exception) {
            if (!isShutdown) onError(e)
        }
    }

    fun toggleTorch(enabled: Boolean) {
        try {
            if (!isShutdown && camera?.cameraInfo?.hasFlashUnit() == true) {
                camera?.cameraControl?.enableTorch(enabled)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to toggle torch", t)
        }
    }

    fun stopCamera() {
        isAnalysisPaused = true
        isProcessingFrame.set(false)
        try {
            imageAnalysis?.clearAnalyzer()
        } catch (_: Throwable) {}
        try {
            cameraProvider?.unbindAll()
        } catch (t: Throwable) {
            Log.w(TAG, "Error unbinding camera", t)
        }
        inFlightProxy.getAndSet(null)?.let { safeCloseProxy(it) }
        camera = null
        imageAnalysis = null
        imageCapture = null
    }

    fun shutdown() {
        // 1. Mark shut down to ignore late callbacks, and stop analysis first
        isShutdown = true
        stopCamera()
        cameraProvider = null
        // 2. Close ML Kit recognizers before terminating the executor
        try {
            if (isRecognizerInitialized) {
                recognizer.close()
            }
        } catch (_: Throwable) {}
        try {
            if (isBarcodeScannerInitialized) {
                barcodeScanner.close()
            }
        } catch (_: Throwable) {}
        // 3. Shut down the underlying executor last
        try {
            rawCameraExecutor.shutdownNow()
        } catch (_: Throwable) {}
    }
}
