package com.example.util

import android.content.Context
import android.graphics.Bitmap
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CameraHelper(private val context: Context) {

    companion object {
        private const val TAG = "CameraHelper"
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

    private val photoScanner = CameraPhotoScanner(
        context = context,
        safeCameraExecutor = safeCameraExecutor,
        getRecognizer = { recognizer },
        getBarcodeScanner = { barcodeScanner },
        isShutdown = { isShutdown }
    )

    val isClosed: Boolean
        get() = isShutdown

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null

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
                    val page = if (visionText != null) {
                        CameraBitmapAndOcrUtils.buildOcrScanPage(visionText, proxyWidth, proxyHeight, detectedBarcodeUrl)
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
                                    finishAndClose(visionText, CameraBitmapAndOcrUtils.extractValidPassportUrl(barcodes))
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

    suspend fun scanPageAndBitmapFromUriAwait(uri: Uri): ScannedPhotoResult =
        photoScanner.scanPageAndBitmapFromUriAwait(uri)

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

    fun scanTextAndBarcodeFromUri(
        uri: Uri,
        onSuccess: (text: String, barcodeUrl: String) -> Unit,
        onError: (Throwable) -> Unit
    ) = photoScanner.scanTextAndBarcodeFromUri(uri, onSuccess, onError)

    suspend fun scanTextFromUriAwait(uri: Uri): String = withContext(Dispatchers.IO) {
        scanTextAndBarcodeFromUriAwait(uri).first
    }

    suspend fun scanTextAndBarcodeFromUriAwait(uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val result = scanPageAndBitmapFromUriAwait(uri)
        try {
            result.page.text to result.page.barcodeUrl
        } finally {
            CameraBitmapAndOcrUtils.safeRecycle(result.uprightBitmap)
        }
    }

    fun scanTextFromBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int = 0,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) = photoScanner.scanTextFromBitmap(bitmap, rotationDegrees, onSuccess, onError)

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
        isShutdown = true
        stopCamera()
        cameraProvider = null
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
        try {
            rawCameraExecutor.shutdownNow()
        } catch (_: Throwable) {}
    }
}
