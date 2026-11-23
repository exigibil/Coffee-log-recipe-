package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeBean
import com.example.data.local.repository.CoffeeBeanRepository
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

sealed interface CoffeeBeanScanStatus {
    data object Idle : CoffeeBeanScanStatus
    data object Processing : CoffeeBeanScanStatus
    data class Identified(
        val bean: CoffeeBean,
        val parsedResult: ParsedLensResult,
        val extractedText: String
    ) : CoffeeBeanScanStatus

    data class Error(val message: String) : CoffeeBeanScanStatus
}

data class CoffeeBeanScanUiState(
    val status: CoffeeBeanScanStatus = CoffeeBeanScanStatus.Idle,
    val extractedText: String = "",
    val identifiedBean: CoffeeBean? = null,
    val parsedResult: ParsedLensResult = ParsedLensResult(),
    val lastSavedBeanId: Long? = null,
    val errorMessage: String? = null
) {
    val isProcessing: Boolean
        get() = status is CoffeeBeanScanStatus.Processing
}

class CoffeeBeanScannerViewModel @JvmOverloads constructor(
    application: Application,
    private val beanRepository: CoffeeBeanRepository = CoffeeBeanRepository(
        CoffeeDatabase.getDatabase(application).coffeeBeanDao()
    )
) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "CoffeeBeanScannerVM"
    }

    private val database = CoffeeDatabase.getDatabase(application)

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    internal var textRecognitionOverride: (suspend (InputImage) -> OcrScanPage)? = null
    private val customLabelModel: CoffeeLabelCustomModel by lazy {
        CoffeeLabelCustomModel.getInstance(getApplication())
    }

    private val _uiState = MutableStateFlow(CoffeeBeanScanUiState())
    val uiState: StateFlow<CoffeeBeanScanUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val savedBeans: StateFlow<List<CoffeeBean>> = beanRepository.allCoffeeBeans
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    val filteredBeans: StateFlow<List<CoffeeBean>> = _searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) beanRepository.allCoffeeBeans else beanRepository.searchCoffeeBeans(query)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalGetImage::class)
    fun processCameraImageProxy(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            safeCloseProxy(imageProxy)
            return
        }
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val width = imageProxy.width
        val height = imageProxy.height
        val inputImage = try {
            ensureMlKitInitialized()
            InputImage.fromMediaImage(mediaImage, rotationDegrees)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to create InputImage from camera frame", t)
            safeCloseProxy(imageProxy)
            _uiState.update {
                it.copy(
                    status = CoffeeBeanScanStatus.Error("Unable to read camera frame"),
                    errorMessage = t.localizedMessage ?: "Unable to read camera frame"
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                runTextRecognitionAndIdentify(inputImage, width, height)
            } finally {
                safeCloseProxy(imageProxy)
            }
        }
    }

    fun processCameraBitmap(bitmap: Bitmap, rotationDegrees: Int = 0) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            _uiState.update {
                it.copy(
                    status = CoffeeBeanScanStatus.Error("Invalid camera image"),
                    errorMessage = "Invalid camera image"
                )
            }
            return
        }
        ensureMlKitInitialized()
        val inputImage = InputImage.fromBitmap(bitmap, rotationDegrees)
        viewModelScope.launch {
            runTextRecognitionAndIdentify(inputImage, bitmap.width, bitmap.height)
        }
    }

    fun processCameraUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(status = CoffeeBeanScanStatus.Processing, errorMessage = null)
            }
            val inputImage = withContext(Dispatchers.IO) {
                try {
                    ensureMlKitInitialized()
                    InputImage.fromFilePath(getApplication(), uri)
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to load camera image from URI: $uri", t)
                    null
                }
            }
            if (inputImage == null) {
                _uiState.update {
                    it.copy(
                        status = CoffeeBeanScanStatus.Error("Could not read image from camera"),
                        errorMessage = "Could not read image from camera"
                    )
                }
                return@launch
            }
            runTextRecognitionAndIdentify(inputImage, inputImage.width, inputImage.height)
        }
    }

    fun processInputImage(image: InputImage) {
        viewModelScope.launch {
            runTextRecognitionAndIdentify(image, image.width, image.height)
        }
    }

    private suspend fun runTextRecognitionAndIdentify(
        image: InputImage,
        width: Int,
        height: Int
    ) {
        _uiState.update {
            it.copy(status = CoffeeBeanScanStatus.Processing, errorMessage = null)
        }

        try {
            val page = withContext(Dispatchers.IO) {
                val override = textRecognitionOverride
                if (override != null) {
                    override.invoke(image)
                } else {
                    val visionText = awaitRecognizeText(image)
                    if (visionText != null) {
                        extractOcrScanPage(visionText, width, height)
                    } else {
                        OcrScanPage(text = "", width = width, height = height)
                    }
                }
            }

            if (page.text.isBlank()) {
                _uiState.update {
                    it.copy(
                        status = CoffeeBeanScanStatus.Error("No text detected on coffee bag"),
                        extractedText = "",
                        errorMessage = "No text detected on coffee bag"
                    )
                }
                return
            }

            val parsed = parsePageForBean(page)
            val bean = CoffeeBean.fromParsedLensResult(parsed)

            _uiState.update {
                it.copy(
                    status = CoffeeBeanScanStatus.Identified(
                        bean = bean,
                        parsedResult = parsed,
                        extractedText = page.text
                    ),
                    extractedText = page.text,
                    identifiedBean = bean,
                    parsedResult = parsed,
                    errorMessage = null
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "Text recognition failed", t)
            val msg = t.localizedMessage ?: "Text recognition failed"
            _uiState.update {
                it.copy(
                    status = CoffeeBeanScanStatus.Error(msg),
                    errorMessage = msg
                )
            }
        }
    }

    suspend fun identifyCoffeeBeanFromText(
        rawText: String,
        lineBoxes: List<OcrLineBox> = emptyList(),
        width: Int = 0,
        height: Int = 0
    ): CoffeeBean {
        val page = OcrScanPage(
            text = rawText.trim(),
            lines = lineBoxes,
            width = width,
            height = height
        )
        val parsed = parsePageForBean(page)
        val bean = CoffeeBean.fromParsedLensResult(parsed)
        _uiState.update {
            it.copy(
                status = CoffeeBeanScanStatus.Identified(
                    bean = bean,
                    parsedResult = parsed,
                    extractedText = page.text
                ),
                extractedText = page.text,
                identifiedBean = bean,
                parsedResult = parsed,
                errorMessage = null
            )
        }
        return bean
    }

    private suspend fun parsePageForBean(page: OcrScanPage): ParsedLensResult {
        return withContext(Dispatchers.Default) {
            val existingCoffees = try {
                database.coffeeDao().getAllCoffeesList()
            } catch (_: Throwable) {
                emptyList()
            }
            val knownRoasters = try {
                val fromCoffees = existingCoffees.map { it.coffee.roaster }
                val fromRoasters = database.roasterDao().getRoastersList().map { it.name }
                (fromCoffees + fromRoasters)
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
                    .distinct()
            } catch (_: Throwable) {
                emptyList()
            }
            val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())
            CoffeeLensParser.parsePages(
                pages = listOf(page),
                knownRoasters = knownRoasters,
                existingCoffees = existingCoffees,
                preferredRecipeOrder = preferredOrder,
                customModel = customLabelModel
            )
        }
    }

    fun trainLabelModel(
        target: CustomLabelTarget,
        sampleLine: String,
        neighborHeader: String = ""
    ): CustomModelStats = customLabelModel.trainExample(
        target = target,
        rawLine = sampleLine,
        neighborHeader = neighborHeader
    )

    fun updateIdentifiedBean(transform: (CoffeeBean) -> CoffeeBean) {
        _uiState.update { cur ->
            val currentBean = cur.identifiedBean ?: CoffeeBean(name = "", roaster = "")
            val updated = transform(currentBean).copy(updatedAt = System.currentTimeMillis())
            cur.copy(
                identifiedBean = updated,
                status = if (cur.status is CoffeeBeanScanStatus.Identified) {
                    cur.status.copy(bean = updated)
                } else {
                    cur.status
                }
            )
        }
    }

    fun saveIdentifiedBean(beanOverride: CoffeeBean? = null) {
        val beanToSave = beanOverride ?: _uiState.value.identifiedBean ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val insertedId = beanRepository.insert(beanToSave)
            val persisted = if (beanToSave.id == 0L) beanToSave.copy(id = insertedId) else beanToSave
            _uiState.update {
                it.copy(
                    identifiedBean = persisted,
                    lastSavedBeanId = insertedId
                )
            }
        }
    }

    fun deleteBean(bean: CoffeeBean) {
        viewModelScope.launch(Dispatchers.IO) {
            beanRepository.delete(bean)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearScan() {
        _uiState.value = CoffeeBeanScanUiState()
    }

    private suspend fun awaitRecognizeText(image: InputImage): Text? {
        return suspendCancellableCoroutine { cont ->
            try {
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) cont.resume(visionText)
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "ML Kit TextRecognizer failed", e)
                        if (cont.isActive) cont.resume(null)
                    }
                    .addOnCanceledListener {
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (t: Throwable) {
                Log.w(TAG, "ML Kit TextRecognizer threw", t)
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun extractOcrScanPage(visionText: Text, width: Int, height: Int): OcrScanPage {
        val lineBoxes = mutableListOf<OcrLineBox>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val rect = line.boundingBox
                val text = line.text.trim()
                if (text.isNotBlank() && rect != null) {
                    lineBoxes.add(
                        OcrLineBox(
                            text = text,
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
            width = width,
            height = height
        )
    }

    private fun ensureMlKitInitialized() {
        try {
            MlKitContext.initializeIfNeeded(getApplication())
        } catch (_: Throwable) {}
    }

    private fun safeCloseProxy(imageProxy: ImageProxy) {
        try {
            imageProxy.close()
        } catch (_: Throwable) {}
    }

    override fun onCleared() {
        super.onCleared()
        try {
            recognizer.close()
        } catch (_: Throwable) {}
    }
}
