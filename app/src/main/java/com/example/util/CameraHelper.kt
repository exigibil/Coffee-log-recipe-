package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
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
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume

class CameraHelper(private val context: Context) {

    private val recognizer: TextRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val barcodeScanner: BarcodeScanner = BarcodeScanning.getClient()
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainHandler: Handler = Handler(Looper.getMainLooper())

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null

    /**
     * Start CameraX preview and real-time OCR text analysis on the provided PreviewView.
     */
    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onTextRecognized: (String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder()
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            processImageProxy(imageProxy, onTextRecognized)
                        }
                    }

                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageCapture,
                    imageAnalysis
                )
            } catch (t: Throwable) {
                Log.e("CameraHelper", "Camera binding failed", t)
                onError(t)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalGetImage::class)
    private fun processImageProxy(
        imageProxy: ImageProxy,
        onTextRecognized: (String) -> Unit
    ) {
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val text = visionText.text.trim()
                    if (text.isNotBlank()) {
                        mainHandler.post { onTextRecognized(text) }
                    }
                }
                .addOnFailureListener { e ->
                    Log.w("CameraHelper", "Live frame OCR recognition failed", e)
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } else {
            imageProxy.close()
        }
    }

    /**
     * Obtains an InputImage from a Uri safely.
     * Tries ML Kit's native fromFilePath first, which handles all formats and EXIF data.
     * If an OutOfMemoryError or exception occurs on massive camera files, falls back to downsampling.
     */
    private fun getInputImageFromUri(uri: Uri): InputImage? {
        // 1. Try standard ML Kit loader first
        try {
            return InputImage.fromFilePath(context, uri)
        } catch (oom: OutOfMemoryError) {
            Log.w("CameraHelper", "OutOfMemoryError in fromFilePath, attempting downscaled fallback for $uri", oom)
        } catch (t: Throwable) {
            Log.w("CameraHelper", "fromFilePath failed ($t), attempting downscaled fallback for $uri")
        }

        // 2. Safe downsampled fallback using file descriptor
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val fd = pfd.fileDescriptor
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(fd, null, boundsOptions)

                val rawMax = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
                var inSampleSize = 1
                while (rawMax / (inSampleSize * 2) >= 1600) {
                    inSampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    this.inSampleSize = inSampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bitmap = BitmapFactory.decodeFileDescriptor(fd, null, decodeOptions)
                if (bitmap != null) {
                    return InputImage.fromBitmap(bitmap, 0)
                }
            }
        } catch (t: Throwable) {
            Log.e("CameraHelper", "Downscaled fallback failed for $uri", t)
        }

        return null
    }

    /**
     * Scan both OCR text and QR code / barcode from an image Uri.
     * Executed on a background thread and results dispatched to the main UI thread.
     */
    fun scanTextAndBarcodeFromUri(
        uri: Uri,
        onSuccess: (text: String, barcodeUrl: String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        cameraExecutor.execute {
            try {
                val image = getInputImageFromUri(uri)
                if (image == null) {
                    mainHandler.post { onError(IllegalArgumentException("Unable to decode photo")) }
                    return@execute
                }

                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        val text = visionText.text
                        barcodeScanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                var foundUrl = ""
                                for (barcode in barcodes) {
                                    val url = barcode.url?.url ?: barcode.rawValue
                                    if (!url.isNullOrBlank()) {
                                        val trimmed = url.trim()
                                        if (trimmed.startsWith("http://", ignoreCase = true) ||
                                            trimmed.startsWith("https://", ignoreCase = true) ||
                                            trimmed.contains(".ro") || trimmed.contains(".com") || trimmed.contains(".coffee")
                                        ) {
                                            foundUrl = trimmed
                                            break
                                        }
                                    }
                                }
                                mainHandler.post { onSuccess(text, foundUrl) }
                            }
                            .addOnFailureListener {
                                mainHandler.post { onSuccess(text, "") }
                            }
                    }
                    .addOnFailureListener { e ->
                        Log.e("CameraHelper", "OCR failed for image Uri", e)
                        mainHandler.post { onError(e) }
                    }
            } catch (t: Throwable) {
                Log.e("CameraHelper", "Failed to process photo from Uri", t)
                mainHandler.post { onError(t) }
            }
        }
    }

    /**
     * Scan text from an image Uri with callback on main thread.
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
     * Suspend function to scan text and QR code URL sequentially without thread conflicts or OOM.
     */
    suspend fun scanTextAndBarcodeFromUriAwait(uri: Uri): Pair<String, String> =
        suspendCancellableCoroutine { cont ->
            scanTextAndBarcodeFromUri(
                uri = uri,
                onSuccess = { text, url ->
                    if (cont.isActive) cont.resume(Pair(text, url))
                },
                onError = { _ ->
                    if (cont.isActive) cont.resume(Pair("", ""))
                }
            )
        }

    /**
     * Suspend function to safely scan text from an image Uri sequentially.
     */
    suspend fun scanTextFromUriAwait(uri: Uri): String =
        suspendCancellableCoroutine { cont ->
            scanTextFromUri(
                uri = uri,
                onSuccess = { text ->
                    if (cont.isActive) cont.resume(text)
                },
                onError = { _ ->
                    if (cont.isActive) cont.resume("")
                }
            )
        }

    /**
     * Scan text from a Bitmap object.
     */
    fun scanTextFromBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int = 0,
        onSuccess: (String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        try {
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    mainHandler.post { onSuccess(visionText.text) }
                }
                .addOnFailureListener { e ->
                    Log.e("CameraHelper", "OCR failed for bitmap", e)
                    mainHandler.post { onError(e) }
                }
        } catch (t: Throwable) {
            mainHandler.post { onError(t) }
        }
    }

    /**
     * Toggle camera torch / flashlight for scanning in low-light environments.
     */
    fun toggleTorch(enabled: Boolean) {
        camera?.cameraControl?.enableTorch(enabled)
    }

    /**
     * Unbind and stop camera resources.
     */
    fun stopCamera() {
        try {
            cameraProvider?.unbindAll()
            camera = null
        } catch (t: Throwable) {
            Log.w("CameraHelper", "Error unbinding camera", t)
        }
    }

    fun shutdown() {
        stopCamera()
        cameraExecutor.shutdown()
        recognizer.close()
        barcodeScanner.close()
    }
}
