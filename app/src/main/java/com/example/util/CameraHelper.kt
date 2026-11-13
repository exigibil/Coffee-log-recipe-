package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.common.Barcode
import java.io.InputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class CameraHelper(private val context: Context) {

    private val recognizer: TextRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val barcodeScanner: BarcodeScanner = BarcodeScanning.getClient()
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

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
            } catch (e: Exception) {
                Log.e("CameraHelper", "Camera binding failed", e)
                onError(e)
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
                        onTextRecognized(text)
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

    private data class DecodedInputImage(
        val inputImage: InputImage,
        val ownedBitmap: Bitmap? = null
    )

    /**
     * Safely load and downsample image from Uri to prevent OutOfMemoryError on modern 48MP+ cameras,
     * while respecting EXIF orientation metadata so text is not sideways.
     * Uses ARGB_8888 as required by ML Kit InputImage.fromBitmap for accurate, crash-free OCR.
     */
    private fun createSafeInputImage(uri: Uri): DecodedInputImage? {
        return try {
            val rotationDegrees = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270
                        else -> 0
                    }
                } ?: 0
            } catch (t: Throwable) {
                0
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) {
                return try {
                    DecodedInputImage(InputImage.fromFilePath(context, uri))
                } catch (t: Throwable) {
                    null
                }
            }

            var sampleSize = 1
            val maxDim = 1600
            while ((w / sampleSize) > maxDim || (h / sampleSize) > maxDim) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            if (bitmap != null) {
                DecodedInputImage(InputImage.fromBitmap(bitmap, rotationDegrees), bitmap)
            } else {
                try {
                    DecodedInputImage(InputImage.fromFilePath(context, uri))
                } catch (t: Throwable) {
                    null
                }
            }
        } catch (t: Throwable) {
            Log.e("CameraHelper", "Error preparing safe InputImage from uri: $uri", t)
            try {
                DecodedInputImage(InputImage.fromFilePath(context, uri))
            } catch (t2: Throwable) {
                null
            }
        }
    }

    private suspend fun processTextAwait(image: InputImage): String =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    if (cont.isActive) cont.resume(visionText.text)
                }
                .addOnFailureListener { e ->
                    Log.w("CameraHelper", "Photo OCR failed", e)
                    if (cont.isActive) cont.resume("")
                }
                .addOnCanceledListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    private suspend fun processBarcodeUrlAwait(image: InputImage): String =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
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
                    if (cont.isActive) cont.resume(foundUrl)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
                .addOnCanceledListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    /**
     * Scan text from an image Uri (e.g. selected from Photo Picker or Gallery).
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
        cameraExecutor.execute {
            val decoded = createSafeInputImage(uri)
            if (decoded == null) {
                ContextCompat.getMainExecutor(context).execute {
                    onError(Exception("Unable to decode image from selected photo"))
                }
                return@execute
            }
            val image = decoded.inputImage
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
                            decoded.ownedBitmap?.recycle()
                            onSuccess(text, foundUrl)
                        }
                        .addOnFailureListener {
                            decoded.ownedBitmap?.recycle()
                            onSuccess(text, "")
                        }
                        .addOnCanceledListener {
                            decoded.ownedBitmap?.recycle()
                            onSuccess(text, "")
                        }
                }
                .addOnFailureListener { e ->
                    decoded.ownedBitmap?.recycle()
                    Log.e("CameraHelper", "OCR failed for image Uri", e)
                    onError(e)
                }
                .addOnCanceledListener {
                    decoded.ownedBitmap?.recycle()
                    onError(Exception("OCR canceled"))
                }
        }
    }

    /**
     * Suspend function to scan text from an image Uri on Dispatchers.IO with OOM protection.
     */
    suspend fun scanTextFromUriAwait(uri: Uri): String = withContext(Dispatchers.IO) {
        scanTextAndBarcodeFromUriAwait(uri).first
    }

    /**
     * Suspend function to safely scan both text and barcode from an image Uri on Dispatchers.IO
     * with OOM protection, ARGB_8888 decoding, cancellation safety, and file-path fallback.
     */
    suspend fun scanTextAndBarcodeFromUriAwait(uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val decoded = createSafeInputImage(uri) ?: return@withContext Pair("", "")
        try {
            var text = withTimeoutOrNull(15000L) {
                processTextAwait(decoded.inputImage)
            }.orEmpty()

            val barcodeUrl = try {
                withTimeoutOrNull(4000L) {
                    processBarcodeUrlAwait(decoded.inputImage)
                }.orEmpty()
            } catch (t: Throwable) {
                Log.w("CameraHelper", "Barcode scan error for Uri: $uri", t)
                ""
            }

            if (text.isBlank()) {
                val fallbackImage = try {
                    InputImage.fromFilePath(context, uri)
                } catch (_: Throwable) {
                    null
                }
                if (fallbackImage != null) {
                    text = withTimeoutOrNull(15000L) {
                        processTextAwait(fallbackImage)
                    }.orEmpty()
                }
            }

            Pair(text, barcodeUrl)
        } catch (t: Throwable) {
            Log.w("CameraHelper", "Error in scanTextAndBarcodeFromUriAwait", t)
            Pair("", "")
        } finally {
            try {
                decoded.ownedBitmap?.recycle()
            } catch (_: Throwable) {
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
        onError: (Exception) -> Unit
    ) {
        try {
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    onSuccess(visionText.text)
                }
                .addOnFailureListener { e ->
                    Log.e("CameraHelper", "OCR failed for bitmap", e)
                    onError(e)
                }
        } catch (e: Exception) {
            onError(e)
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
        } catch (e: Exception) {
            Log.w("CameraHelper", "Error unbinding camera", e)
        }
    }

    fun shutdown() {
        stopCamera()
        cameraExecutor.shutdown()
        recognizer.close()
        barcodeScanner.close()
    }
}
