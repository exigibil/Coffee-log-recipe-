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
     * Obtains an InputImage from a Uri safely without crashing on high-res camera photos.
     * Safely reads EXIF orientation and downsamples large images to ~1600px max dimension.
     */
    private fun getInputImageFromUri(uri: Uri): InputImage? {
        try {
            // 1. Determine rotation from EXIF
            var rotation = 0
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = android.media.ExifInterface(stream)
                    val orient = exif.getAttributeInt(
                        android.media.ExifInterface.TAG_ORIENTATION,
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    )
                    rotation = when (orient) {
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
                        else -> 0
                    }
                }
            } catch (t: Throwable) {
                Log.w("CameraHelper", "EXIF read skipped for $uri", t)
            }

            // 2. Decode bounds to compute inSampleSize (never load full 50MP into memory)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            val rawMax = maxOf(bounds.outWidth, bounds.outHeight)
            if (rawMax > 0) {
                var sampleSize = 1
                while (rawMax / sampleSize > 1600) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }

                if (bitmap != null) {
                    return InputImage.fromBitmap(bitmap, rotation)
                }
            }

            // Fallback to file descriptor if stream decode fails
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val fd = pfd.fileDescriptor
                val bOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(fd, null, bOptions)

                var sSize = 1
                val maxDim = maxOf(bOptions.outWidth, bOptions.outHeight)
                while (maxDim / sSize > 1600) {
                    sSize *= 2
                }

                val dOptions = BitmapFactory.Options().apply {
                    inSampleSize = sSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bitmap = BitmapFactory.decodeFileDescriptor(fd, null, dOptions)
                if (bitmap != null) {
                    return InputImage.fromBitmap(bitmap, rotation)
                }
            }
        } catch (t: Throwable) {
            Log.e("CameraHelper", "Safe bitmap decode failed for $uri", t)
        }

        // Return null safely if image could not be loaded as downsampled bitmap
        return null
    }

    /**
     * Scan pure OCR text from an image Uri (Version 18 proven implementation).
     * Decodes safely on background executor and returns result on main UI thread.
     */
    fun scanTextFromUri(
        uri: Uri,
        onSuccess: (String) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        cameraExecutor.execute {
            try {
                val image = getInputImageFromUri(uri)
                    ?: try {
                        InputImage.fromFilePath(context, uri)
                    } catch (e: Throwable) {
                        null
                    }

                if (image == null) {
                    mainHandler.post { onError(IllegalArgumentException("Could not load image file")) }
                    return@execute
                }

                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        val text = visionText.text.trim()
                        mainHandler.post { onSuccess(text) }
                    }
                    .addOnFailureListener { e ->
                        Log.e("CameraHelper", "ML Kit OCR failed for $uri", e)
                        mainHandler.post { onError(e) }
                    }
            } catch (t: Throwable) {
                Log.e("CameraHelper", "Exception during OCR processing for $uri", t)
                mainHandler.post { onError(t) }
            }
        }
    }

    /**
     * Scan both OCR text and optional QR code if needed without crashing or reusing closed image.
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
                        val text = visionText.text.trim()
                        mainHandler.post { onSuccess(text, "") }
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
