package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class SafeBitmapResult(val bitmap: Bitmap, val rotationDegrees: Int)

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
     * Safely decodes a Uri into a downscaled Bitmap (max dimension 1600px)
     * and reads EXIF rotation metadata to prevent OutOfMemoryError crashes on high-res camera photos.
     */
    fun loadSafeBitmapFromUri(uri: Uri, maxDimension: Int = 1600): SafeBitmapResult? {
        return try {
            // 1. Read bounds only (uses near-zero memory)
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: return null

            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) return null

            // 2. Calculate inSampleSize (power of 2) to scale down high-resolution camera photos
            var inSampleSize = 1
            val maxRaw = maxOf(rawWidth, rawHeight)
            while (maxRaw / (inSampleSize * 2) >= maxDimension) {
                inSampleSize *= 2
            }

            // 3. Decode downscaled bitmap safely
            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decodedBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            // 4. Read EXIF orientation to keep phone camera photos right-side up
            var rotationDegrees = 0
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                    rotationDegrees = when (orientation) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270
                        else -> 0
                    }
                }
            } catch (t: Throwable) {
                Log.w("CameraHelper", "Could not read EXIF orientation from $uri", t)
            }

            SafeBitmapResult(decodedBitmap, rotationDegrees)
        } catch (t: Throwable) {
            Log.e("CameraHelper", "Failed to decode Uri safely: $uri", t)
            null
        }
    }

    private suspend fun suspendTextRecognition(bitmap: Bitmap, rotationDegrees: Int): String =
        suspendCancellableCoroutine { cont ->
            try {
                val image = InputImage.fromBitmap(bitmap, rotationDegrees)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) cont.resume(visionText.text, onCancellation = null)
                    }
                    .addOnFailureListener { e ->
                        Log.w("CameraHelper", "OCR failed", e)
                        if (cont.isActive) cont.resume("", onCancellation = null)
                    }
            } catch (t: Throwable) {
                Log.e("CameraHelper", "Error in suspendTextRecognition", t)
                if (cont.isActive) cont.resume("", onCancellation = null)
            }
        }

    private suspend fun suspendBarcodeScanning(bitmap: Bitmap, rotationDegrees: Int): String =
        suspendCancellableCoroutine { cont ->
            try {
                val image = InputImage.fromBitmap(bitmap, rotationDegrees)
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
                        if (cont.isActive) cont.resume(foundUrl, onCancellation = null)
                    }
                    .addOnFailureListener { e ->
                        Log.w("CameraHelper", "Barcode scanning failed", e)
                        if (cont.isActive) cont.resume("", onCancellation = null)
                    }
            } catch (t: Throwable) {
                Log.e("CameraHelper", "Error in suspendBarcodeScanning", t)
                if (cont.isActive) cont.resume("", onCancellation = null)
            }
        }

    /**
     * Suspend function to scan text and QR code URL sequentially without memory spikes or thread deadlocks.
     */
    suspend fun scanTextAndBarcodeFromUriAwait(uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        var loadedBitmap: Bitmap? = null
        try {
            val safeResult = loadSafeBitmapFromUri(uri, maxDimension = 1600) ?: return@withContext Pair("", "")
            loadedBitmap = safeResult.bitmap
            val rotation = safeResult.rotationDegrees

            val text = suspendTextRecognition(safeResult.bitmap, rotation)
            val barcodeUrl = suspendBarcodeScanning(safeResult.bitmap, rotation)
            Pair(text, barcodeUrl)
        } catch (t: Throwable) {
            Log.e("CameraHelper", "scanTextAndBarcodeFromUriAwait failed for $uri", t)
            Pair("", "")
        } finally {
            try {
                if (loadedBitmap != null && !loadedBitmap.isRecycled) {
                    loadedBitmap.recycle()
                }
            } catch (_: Throwable) {}
        }
    }

    /**
     * Suspend function to safely scan text from an image Uri sequentially.
     */
    suspend fun scanTextFromUriAwait(uri: Uri): String = withContext(Dispatchers.IO) {
        var loadedBitmap: Bitmap? = null
        try {
            val safeResult = loadSafeBitmapFromUri(uri, maxDimension = 1600) ?: return@withContext ""
            loadedBitmap = safeResult.bitmap
            suspendTextRecognition(safeResult.bitmap, safeResult.rotationDegrees)
        } catch (t: Throwable) {
            Log.e("CameraHelper", "scanTextFromUriAwait failed for $uri", t)
            ""
        } finally {
            try {
                if (loadedBitmap != null && !loadedBitmap.isRecycled) {
                    loadedBitmap.recycle()
                }
            } catch (_: Throwable) {}
        }
    }

    /**
     * Scan text from an image Uri with safe downsampling and callback on main thread.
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
     * Scan both OCR text and QR code / barcode from an image Uri with safe downsampling.
     * All callbacks are dispatched on the main UI thread.
     */
    fun scanTextAndBarcodeFromUri(
        uri: Uri,
        onSuccess: (text: String, barcodeUrl: String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        cameraExecutor.execute {
            var loadedBitmap: Bitmap? = null
            try {
                val safeResult = loadSafeBitmapFromUri(uri, maxDimension = 1600)
                if (safeResult == null) {
                    mainHandler.post { onError(IllegalArgumentException("Could not load image from Uri")) }
                    return@execute
                }
                loadedBitmap = safeResult.bitmap
                val rotation = safeResult.rotationDegrees

                val textImage = InputImage.fromBitmap(safeResult.bitmap, rotation)
                recognizer.process(textImage)
                    .addOnSuccessListener { visionText ->
                        val text = visionText.text
                        val barcodeImage = InputImage.fromBitmap(safeResult.bitmap, rotation)
                        barcodeScanner.process(barcodeImage)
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
                                try {
                                    if (loadedBitmap != null && !loadedBitmap.isRecycled) loadedBitmap.recycle()
                                } catch (_: Throwable) {}
                                mainHandler.post { onSuccess(text, foundUrl) }
                            }
                            .addOnFailureListener {
                                try {
                                    if (loadedBitmap != null && !loadedBitmap.isRecycled) loadedBitmap.recycle()
                                } catch (_: Throwable) {}
                                mainHandler.post { onSuccess(text, "") }
                            }
                    }
                    .addOnFailureListener { e ->
                        try {
                            if (loadedBitmap != null && !loadedBitmap.isRecycled) loadedBitmap.recycle()
                        } catch (_: Throwable) {}
                        mainHandler.post { onError(e) }
                    }
            } catch (t: Throwable) {
                try {
                    if (loadedBitmap != null && !loadedBitmap.isRecycled) loadedBitmap.recycle()
                } catch (_: Throwable) {}
                mainHandler.post { onError(t) }
            }
        }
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
