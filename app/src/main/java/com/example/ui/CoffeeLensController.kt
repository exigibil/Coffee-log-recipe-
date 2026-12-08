package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomModelStats
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.ui.dialogs.LensMode
import com.example.util.CameraHelper
import com.example.util.ScannedPhotoResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class CoffeeLensController(
    private val env: CoffeeVmEnv
) {
    private data class ScanQueueTask(
        val side: LensSide,
        val uri: Uri,
        val generation: Long
    )

    private var cameraHelperInstance: CameraHelper? = null
    private fun getOrCreateCameraHelper(): CameraHelper {
        val current = cameraHelperInstance
        if (current != null && !current.isClosed) {
            return current
        }
        return CameraHelper(env.application).also { cameraHelperInstance = it }
    }

    var lensPhotoScannerOverride: (suspend (Uri) -> ScannedPhotoResult)? = null
    var lensGeminiOverride: (suspend (List<Bitmap>, List<String>) -> GeminiVisionOutcome)? = null

    val _lensState = MutableStateFlow(LensQueueState())
    val lensState: StateFlow<LensQueueState> = _lensState.asStateFlow()

    val customLabelModel: CoffeeLabelCustomModel by lazy {
        CoffeeLabelCustomModel.getInstance(env.application)
    }
    val _customModelStats = MutableStateFlow(CoffeeLabelCustomModel.getInstance(env.application).getStats())
    val customModelStats: StateFlow<CustomModelStats> = _customModelStats.asStateFlow()

    val _trainedLabelExamples = MutableStateFlow(CoffeeLabelCustomModel.getInstance(env.application).getTrainedExamples())
    val trainedLabelExamples: StateFlow<List<TrainedLabelExample>> = _trainedLabelExamples.asStateFlow()

    val lensExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("CoffeeViewModel", "Lens coroutine error", throwable)
        _lensState.update {
            it.copy(
                isGeminiRunning = false,
                scanErrorDetail = throwable.localizedMessage ?: throwable.javaClass.simpleName
            )
        }
    }

    private var side1Generation = 0L
    private var side2Generation = 0L
    private var side1Bitmap: Bitmap? = null
    private var side2Bitmap: Bitmap? = null
    private var activeOcrJob: Job? = null
    private var activeGeminiJob: Job? = null
    private val scanQueueChannel = Channel<ScanQueueTask>(Channel.UNLIMITED)

    fun knownRoasterNamesSnapshot(): List<String> {
        val fromCoffees = env.allCoffees.value.map { it.coffee.roaster }
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        val fromEntities = env.allRoasters.value.map { it.name }
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        return (fromCoffees + fromEntities).distinct().sorted()
    }

    fun parseLensText(text: String): ParsedLensResult {
        val knownRoasters = knownRoasterNamesSnapshot()
        val order = BrewRecipeOrderPrefs.loadPreferredOrder(env.application)
        return CoffeeLensParser.parse(text, knownRoasters, env.allCoffees.value, order, customLabelModel)
    }

    private fun updateSideState(side: LensSide, transform: (LensSideScanState) -> LensSideScanState) {
        _lensState.update { cur ->
            if (side == LensSide.SIDE_1) {
                cur.copy(side1 = transform(cur.side1))
            } else {
                cur.copy(side2 = transform(cur.side2))
            }
        }
    }

    fun startLensScanWorker() {
        env.scope.launch(lensExceptionHandler) {
            for (task in scanQueueChannel) {
                try {
                    val expectedGen = if (task.side == LensSide.SIDE_1) side1Generation else side2Generation
                    if (task.generation != expectedGen) continue

                    updateSideState(task.side) { it.copy(status = LensSideStatus.ANALYZING, errorMessage = null) }
                    val sideLabel = if (task.side == LensSide.SIDE_1) "Side 1" else "Side 2"
                    _lensState.update {
                        it.copy(
                            scanStatusMessage = "Scanning $sideLabel with OCR & rotation detection…",
                            scanErrorDetail = null
                        )
                    }

                    var scannedPageResult: OcrScanPage? = null
                    var scannedHasContent = false
                    var scannedErrorMsg: String? = null
                    var scannedCompleted = false

                    val ocrJob = launch(Dispatchers.IO + lensExceptionHandler) {
                        try {
                            val override = lensPhotoScannerOverride
                            val scanned = if (override != null) {
                                override.invoke(task.uri)
                            } else {
                                getOrCreateCameraHelper().scanPageAndBitmapFromUriAwait(task.uri)
                            }
                            val latestGen = if (task.side == LensSide.SIDE_1) side1Generation else side2Generation
                            if (task.generation != latestGen) {
                                safeRecycleDeferred(scanned.uprightBitmap)
                                return@launch
                            }

                            replaceSideBitmapSafely(task.side, scanned.uprightBitmap)

                            val hasContent = scanned.uprightBitmap != null ||
                                scanned.page.text.isNotBlank() ||
                                scanned.page.barcodeUrl.isNotBlank()
                            scannedPageResult = scanned.page
                            scannedHasContent = hasContent && scanned.errorMessage == null
                            scannedErrorMsg = scanned.errorMessage ?: if (hasContent) null else "Unable to read photo"
                            scannedCompleted = true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            val latestGen = if (task.side == LensSide.SIDE_1) side1Generation else side2Generation
                            if (task.generation == latestGen) {
                                scannedHasContent = false
                                scannedErrorMsg = t.localizedMessage ?: "Scan failed"
                                scannedCompleted = true
                            }
                        }
                    }
                    activeOcrJob = ocrJob
                    ocrJob.join()

                    val curGenAfter = if (task.side == LensSide.SIDE_1) side1Generation else side2Generation
                    if (task.generation != curGenAfter) continue

                    if (scannedCompleted) {
                        updateSideState(task.side) {
                            it.copy(
                                status = if (scannedHasContent) LensSideStatus.DONE else LensSideStatus.FAILED,
                                page = scannedPageResult ?: it.page,
                                errorMessage = scannedErrorMsg
                            )
                        }
                    }

                    mergeCurrentOcrPages()

                    val stateAfter = _lensState.value
                    val stillWaitingForOcr = stateAfter.side1.status == LensSideStatus.QUEUED ||
                        stateAfter.side1.status == LensSideStatus.ANALYZING ||
                        stateAfter.side2.status == LensSideStatus.QUEUED ||
                        stateAfter.side2.status == LensSideStatus.ANALYZING

                    if (!stillWaitingForOcr && scanQueueChannel.isEmpty) {
                        runGeminiForLoadedBitmaps()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.e("CoffeeViewModel", "Lens worker iteration failed", t)
                    updateSideState(task.side) {
                        it.copy(status = LensSideStatus.FAILED, errorMessage = t.localizedMessage ?: "Scan failed")
                    }
                    _lensState.update {
                        it.copy(isGeminiRunning = false, scanErrorDetail = t.localizedMessage ?: "Scan error")
                    }
                }
            }
        }
    }

    fun mergeCurrentOcrPages() {
        val state = _lensState.value
        val pages = listOfNotNull(state.side1.page, state.side2.page)
            .filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        val combinedText = pages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        val barcodeUrl = pages.firstOrNull { it.barcodeUrl.isNotBlank() }?.barcodeUrl.orEmpty()
        val knownRoasters = knownRoasterNamesSnapshot()
        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(env.application)

        var parsed = if (pages.isNotEmpty()) {
            CoffeeLensParser.parsePages(
                pages = pages,
                knownRoasters = knownRoasters,
                existingCoffees = env.allCoffees.value,
                preferredRecipeOrder = preferredOrder,
                customModel = customLabelModel
            ).let { res ->
                if (barcodeUrl.isNotBlank() && res.passportUrl.isBlank()) res.copy(passportUrl = barcodeUrl) else res
            }
        } else {
            ParsedLensResult(rawText = combinedText, passportUrl = barcodeUrl)
        }

        val scannedSnapshot = if (pages.isNotEmpty() || combinedText.isNotBlank()) parsed else null
        if (state.mode == LensMode.UPDATE_EXISTING) {
            val chosen = state.selectedCoffeeId?.let { id -> env.allCoffees.value.find { it.coffee.id == id } }
            if (chosen != null) {
                parsed = applyCoffeeToParsedResult(
                    chosen, parsed, overwriteIdentity = false, scannedBaseline = scannedSnapshot,
                    preferredGrinder = env.equipmentState.value.preferredGrinder,
                    preferredMachine = env.equipmentState.value.preferredMachine
                )
            }
        }

        val failedMsg = state.side1.errorMessage ?: state.side2.errorMessage
        _lensState.update {
            it.copy(
                rawText = combinedText,
                scannedResult = scannedSnapshot,
                parsedResult = parsed,
                scanStatusMessage = when {
                    it.loadedSidesCount == 0 -> null
                    parsed.hasAnyDetectedData() -> "OCR complete for ${it.loadedSidesCount} side(s)"
                    combinedText.isNotBlank() -> "OCR text captured — fill any missing fields"
                    else -> it.scanStatusMessage
                },
                scanErrorDetail = when {
                    failedMsg != null && !parsed.hasAnyDetectedData() && combinedText.isBlank() -> failedMsg
                    it.loadedSidesCount > 0 &&
                        pages.isEmpty() &&
                        it.side1.status != LensSideStatus.QUEUED &&
                        it.side1.status != LensSideStatus.ANALYZING &&
                        it.side2.status != LensSideStatus.QUEUED &&
                        it.side2.status != LensSideStatus.ANALYZING -> "No readable text found on loaded photo(s)"
                    else -> null
                }
            )
        }
    }

    private suspend fun runGeminiForLoadedBitmaps() {
        val bitmaps = listOfNotNull(side1Bitmap, side2Bitmap)
            .filter { !it.isRecycled && it.width > 0 && it.height > 0 }
        val stateSnapshot = _lensState.value
        val pages = listOfNotNull(stateSnapshot.side1.page, stateSnapshot.side2.page)
            .filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        val combinedText = stateSnapshot.rawText
        val offlineParsed = stateSnapshot.parsedResult
        val knownRoasters = knownRoasterNamesSnapshot()
        if (bitmaps.isEmpty()) return

        activeGeminiJob?.cancel()
        val gen1AtStart = side1Generation
        val gen2AtStart = side2Generation
        _lensState.update {
            it.copy(
                isGeminiRunning = true,
                scanStatusMessage = "Analyzing handwriting & label with Gemini Vision…",
                scanErrorDetail = null
            )
        }

        val job = env.scope.launch(Dispatchers.IO + lensExceptionHandler) {
            try {
                val visionOutcome = executeLensGeminiVision(
                    env = env, bitmaps = bitmaps, pages = pages,
                    combinedText = combinedText, offlineParsed = offlineParsed,
                    knownRoasters = knownRoasters, geminiOverride = lensGeminiOverride,
                    stateSnapshot = _lensState.value
                )
                if (gen1AtStart != side1Generation || gen2AtStart != side2Generation || visionOutcome == null) return@launch
                _lensState.update {
                    it.copy(
                        isGeminiRunning = false,
                        scannedResult = visionOutcome.rawScanned,
                        parsedResult = visionOutcome.merged,
                        scanStatusMessage = "Scanned ${it.loadedSidesCount} photo(s) with Gemini Vision + OCR ✓",
                        scanErrorDetail = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = t.localizedMessage ?: "AI unavailable"
                if (gen1AtStart == side1Generation && gen2AtStart == side2Generation) {
                    _lensState.update {
                        it.copy(
                            isGeminiRunning = false,
                            scanStatusMessage = if (offlineParsed.hasAnyDetectedData() || combinedText.isNotBlank()) {
                                "Offline OCR applied ($msg)"
                            } else null,
                            scanErrorDetail = if (!offlineParsed.hasAnyDetectedData() && combinedText.isBlank()) {
                                "No text detected. $msg"
                            } else null
                        )
                    }
                }
            } finally {
                if (gen1AtStart == side1Generation && gen2AtStart == side2Generation) {
                    _lensState.update { it.copy(isGeminiRunning = false) }
                }
            }
        }
        activeGeminiJob = job
        job.join()
    }

    fun enqueueLensSidePhoto(side: LensSide, uri: Uri) {
        activeGeminiJob?.cancel()
        val currentAnalyzingSide = when {
            _lensState.value.side1.status == LensSideStatus.ANALYZING -> LensSide.SIDE_1
            _lensState.value.side2.status == LensSideStatus.ANALYZING -> LensSide.SIDE_2
            else -> null
        }
        if (currentAnalyzingSide == side) {
            activeOcrJob?.cancel()
        }

        val gen = if (side == LensSide.SIDE_1) {
            replaceSideBitmapSafely(LensSide.SIDE_1, null)
            ++side1Generation
        } else {
            replaceSideBitmapSafely(LensSide.SIDE_2, null)
            ++side2Generation
        }

        _lensState.update { cur ->
            val nextSide = LensSideScanState(uri = uri, status = LensSideStatus.QUEUED)
            cur.copy(
                side1 = if (side == LensSide.SIDE_1) nextSide else cur.side1,
                side2 = if (side == LensSide.SIDE_2) nextSide else cur.side2,
                rawText = "", scannedResult = null, parsedResult = ParsedLensResult(),
                isGeminiRunning = false,
                scanStatusMessage = "Queued ${if (side == LensSide.SIDE_1) "Side 1" else "Side 2"} for OCR…",
                scanErrorDetail = null
            )
        }
        scanQueueChannel.trySend(ScanQueueTask(side, uri, gen))
    }

    fun enqueueLensPhotos(uris: List<Uri>) {
        val capped = uris.take(2)
        if (capped.isEmpty()) return
        if (capped.size == 1) {
            enqueueLensSidePhoto(LensSide.SIDE_1, capped[0])
        } else {
            activeGeminiJob?.cancel()
            activeOcrJob?.cancel()
            replaceSideBitmapSafely(LensSide.SIDE_1, null)
            replaceSideBitmapSafely(LensSide.SIDE_2, null)
            val g1 = ++side1Generation
            val g2 = ++side2Generation
            _lensState.update {
                it.copy(
                    side1 = LensSideScanState(uri = capped[0], status = LensSideStatus.QUEUED),
                    side2 = LensSideScanState(uri = capped[1], status = LensSideStatus.QUEUED),
                    rawText = "", scannedResult = null, parsedResult = ParsedLensResult(),
                    isGeminiRunning = false,
                    scanStatusMessage = "Queued 2 photos for OCR…",
                    scanErrorDetail = null
                )
            }
            scanQueueChannel.trySend(ScanQueueTask(LensSide.SIDE_1, capped[0], g1))
            scanQueueChannel.trySend(ScanQueueTask(LensSide.SIDE_2, capped[1], g2))
        }
    }

    fun retryLensSide(side: LensSide) {
        val uri = if (side == LensSide.SIDE_1) _lensState.value.side1.uri else _lensState.value.side2.uri
        if (uri != null) enqueueLensSidePhoto(side, uri)
    }

    fun rescanLoadedLensPhotos() {
        val s1 = _lensState.value.side1.uri
        val s2 = _lensState.value.side2.uri
        when {
            s1 != null && s2 != null -> enqueueLensPhotos(listOf(s1, s2))
            s1 != null -> enqueueLensSidePhoto(LensSide.SIDE_1, s1)
            s2 != null -> enqueueLensSidePhoto(LensSide.SIDE_2, s2)
        }
    }

    fun clearLensSide(side: LensSide) {
        activeGeminiJob?.cancel()
        if ((side == LensSide.SIDE_1 && _lensState.value.side1.status == LensSideStatus.ANALYZING) ||
            (side == LensSide.SIDE_2 && _lensState.value.side2.status == LensSideStatus.ANALYZING)
        ) {
            activeOcrJob?.cancel()
        }
        if (side == LensSide.SIDE_1) {
            side1Generation++
            replaceSideBitmapSafely(LensSide.SIDE_1, null)
        } else {
            side2Generation++
            replaceSideBitmapSafely(LensSide.SIDE_2, null)
        }
        _lensState.update { cur ->
            cur.copy(
                side1 = if (side == LensSide.SIDE_1) LensSideScanState() else cur.side1,
                side2 = if (side == LensSide.SIDE_2) LensSideScanState() else cur.side2,
                rawText = "", scannedResult = null, parsedResult = ParsedLensResult(),
                isGeminiRunning = false,
                scanStatusMessage = null,
                scanErrorDetail = null
            )
        }
        if (_lensState.value.hasAnySideLoaded) {
            mergeCurrentOcrPages()
        }
    }

    fun clearAllLensState() {
        activeGeminiJob?.cancel()
        activeOcrJob?.cancel()
        side1Generation++
        side2Generation++
        side1Bitmap = null
        side2Bitmap = null
        _lensState.update { cur -> LensQueueState(mode = cur.mode, selectedCoffeeId = cur.selectedCoffeeId) }
    }

    fun releaseLensCameraOnDismiss() {
        val old1 = side1Bitmap
        val old2 = side2Bitmap
        val runningGemini = activeGeminiJob
        activeGeminiJob?.cancel()
        activeOcrJob?.cancel()
        side1Generation++
        side2Generation++
        side1Bitmap = null
        side2Bitmap = null
        _lensState.value = LensQueueState()
        safeRecycleAfterJob(old1, runningGemini)
        safeRecycleAfterJob(old2, runningGemini)
        cameraHelperInstance?.shutdown()
        cameraHelperInstance = null
    }

    private fun replaceSideBitmapSafely(side: LensSide, nextBitmap: Bitmap?) {
        val old = if (side == LensSide.SIDE_1) {
            side1Bitmap.also { side1Bitmap = nextBitmap }
        } else {
            side2Bitmap.also { side2Bitmap = nextBitmap }
        }
        if (old != null && old !== nextBitmap) {
            val runningGemini = activeGeminiJob
            if (runningGemini == null || !runningGemini.isActive) {
                safeRecycleAfterJob(old, null)
            }
        }
    }

    private fun safeRecycleAfterJob(bitmap: Bitmap?, job: Job?) {
        if (bitmap == null || bitmap.isRecycled) return
        if (job != null && job.isActive) {
            job.invokeOnCompletion {
                try { if (!bitmap.isRecycled) bitmap.recycle() } catch (_: Throwable) {}
            }
        } else {
            try { if (!bitmap.isRecycled) bitmap.recycle() } catch (_: Throwable) {}
        }
    }

    private fun safeRecycleDeferred(bitmap: Bitmap?) {
        safeRecycleAfterJob(bitmap, activeGeminiJob)
    }

    fun closeChannel() {
        scanQueueChannel.close()
    }
}
