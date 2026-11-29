package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AppKnowledgeSkillCatalog
import com.example.data.ai.BaristaChatContextBuilder
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatRole
import com.example.data.ai.BaristaChatService
import com.example.data.ai.BaristaChatUiState
import com.example.data.ai.KnowledgeRoomRepository
import com.example.data.ai.KnowledgeRoomRetriever
import com.example.data.lens.BrewParamField
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.equipment.EquipmentPrefs
import com.example.data.espresso.GrindSuggestion
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.espresso.LearnerShot
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.data.local.CoffeeDatabase
import com.example.data.local.dao.AtomicStopwatchSaveResult
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.EspressoShotHistoryEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.origin.CoffeeCountries
import com.example.data.repository.AutoNoteCleanupCandidate
import com.example.data.repository.CoffeeMatchingUtils
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.DuplicateCoffeeGroup
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.data.repository.FirestoreCoffeeRepository
import com.example.data.repository.MergeStats
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.LensMode
import com.example.util.CameraHelper
import com.example.util.ScannedPhotoResult
import com.example.util.SearchUtils
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.example.util.WaterPpmHelper
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

enum class ViewMode {
    CARDS,
    TABLE
}

enum class SyncStatus {
    SYNCED,
    PENDING_CHANGES,
    SYNCING,
    OFFLINE
}

sealed class SyncCheckState {
    data object Idle : SyncCheckState()
    data object Checking : SyncCheckState()
    data class Healthy(
        val localCoffees: Int,
        val remoteCoffees: Int,
        val localRecipes: Int,
        val remoteRecipes: Int,
        val checkedAt: Long
    ) : SyncCheckState()
    data class AttentionNeeded(
        val summary: String,
        val detail: String
    ) : SyncCheckState()
}

enum class CoffeeSortOption(val displayName: String) {
    ROASTER_DEFAULT("Roaster"),
    ORIGIN_COUNTRY("Origin Country"),
    REGION("Region"),
    VARIETY("Variety"),
    PROCESS("Process")
}

enum class BrewStopwatchMode {
    POUR_OVER,
    ESPRESSO
}

enum class StopwatchBrewType(
    val displayName: String,
    val isEspresso: Boolean,
    val defaultPourCount: Int
) {
    V60("V60", false, 3),
    SNAP("Snap", false, 3),
    CHEMEX("Chemex", false, 3),
    KALITA("Kalita Wave", false, 3),
    AEROPRESS("AeroPress", false, 2),
    BREW("BREW", false, 2),
    ESPRESSO("Espresso", true, 1)
}

data class PreparedPourStage(
    val stepNumber: Int,
    val label: String,
    val targetWaterMl: String,
    val elapsedMs: Long = 0L,
    val isCompleted: Boolean = false,
    val snapCount: Int = 0,
    val waitSec: Int = 0,
    val waitElapsedMs: Long = 0L
)

fun defaultPreparedPourStages(
    count: Int,
    existing: List<PreparedPourStage> = emptyList()
): List<PreparedPourStage> {
    val safeCount = count.coerceIn(1, 5)
    return (1..safeCount).map { step ->
        val prev = existing.getOrNull(step - 1)
        val defaultMl = when {
            safeCount == 1 -> "250"
            step == 1 -> "50"
            step == 2 -> "100"
            step == 3 -> "100"
            step == 4 -> "75"
            else -> "60"
        }
        PreparedPourStage(
            stepNumber = step,
            label = if (safeCount >= 2 && step == 1) "Bloom" else "Pour $step",
            targetWaterMl = prev?.targetWaterMl ?: defaultMl,
            elapsedMs = prev?.elapsedMs ?: 0L,
            isCompleted = prev?.isCompleted ?: false,
            snapCount = (prev?.snapCount ?: 0).coerceIn(0, 6),
            waitSec = (prev?.waitSec ?: 0).coerceIn(0, 600),
            waitElapsedMs = prev?.waitElapsedMs ?: 0L
        )
    }
}

data class PourOverSplit(
    val stepNumber: Int,
    val elapsedMs: Long,
    val stageDurationMs: Long,
    val pourGrams: Int? = null
)

data class EspressoShotRecord(
    val shotNumber: Int,
    val totalMs: Long,
    val firstDripMs: Long? = null,
    val doseGrams: String = "",
    val yieldGrams: String = "",
    val grindSize: String = "",
    val targetYieldGrams: String = yieldGrams,
    val ratio: String = "",
    val targetTimeSec: String = "",
    val waterPpm: String = "",
    val grinder: String = "",
    val coffeeKey: String = "",
    val coffeeName: String = "",
    val coffeeOrigin: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val id: Long = 0L
)

sealed class StopwatchSaveFeedback {
    data class AddedRecipeToExistingCoffee(
        val message: String = "Coffee already in your log: added a new recipe",
        val coffeeId: String,
        val addedRecipeId: String,
        val coffeeBefore: CoffeeEntity
    ) : StopwatchSaveFeedback()

    data class InfoMessage(
        val message: String,
        val coffeeId: String? = null
    ) : StopwatchSaveFeedback()
}

data class EspressoDialInEvaluation(
    val verdictTitle: String,
    val isOnTarget: Boolean,
    val summaryLine: String,
    val suggestions: List<String>,
    val grindSuggestion: GrindSuggestion? = null,
    val noLearningHint: String? = null
)

fun evaluateEspressoDialIn(
    state: BrewStopwatchState,
    learnedProfile: LearnedGrinderProfile? = null
): EspressoDialInEvaluation? {
    if (!state.brewType.isEspresso || state.isRunning || state.elapsedMs <= 0L) return null
    val actualSec = state.elapsedMs / 1000.0
    val targetSec = state.espressoTargetTimeSec.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: 28.0
    val dose = state.doseGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val targetYield = state.espressoYieldGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val actualYield = state.espressoActualYieldGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: targetYield
    val grind = state.espressoGrindSize.trim()

    val diffSec = actualSec - targetSec
    val absDiffSec = kotlin.math.abs(diffSec)
    val timeStatus = when {
        absDiffSec <= 2.0 -> "On Target"
        diffSec < -2.0 -> "Too Fast"
        else -> "Too Slow"
    }

    val ratioText = CoffeeMatchingUtils.formatBrewRatio(dose, actualYield)
    val flowRateText = if (actualYield != null && actualSec >= 1.0) {
        String.format(java.util.Locale.US, "%.1f g/s", actualYield / actualSec)
    } else null

    val suggestions = mutableListOf<String>()
    val grindRef = if (grind.isNotBlank()) " (from grind $grind)" else ""
    when {
        diffSec < -2.0 -> {
            suggestions.add("Grind finer$grindRef to slow extraction by ~${String.format(java.util.Locale.US, "%.1fs", absDiffSec)}.")
            suggestions.add("Check distribution & tamp evenness; if near your finest burr click, increase dose by +0.5g.")
        }
        diffSec > 2.0 -> {
            suggestions.add("Grind coarser$grindRef to speed up flow by ~${String.format(java.util.Locale.US, "%.1fs", absDiffSec)}.")
            suggestions.add("If flavor is overly bitter or shot choked, lower dose by 0.5g or use slightly gentler prep.")
        }
        else -> {
            suggestions.add("Shot time (${String.format(java.util.Locale.US, "%.1fs", actualSec)}) hit your ${String.format(java.util.Locale.US, "%.0fs", targetSec)} target window.")
        }
    }

    if (targetYield != null && actualYield != null) {
        val yieldDiff = actualYield - targetYield
        if (yieldDiff > 1.5) {
            suggestions.add("Actual yield (${actualYield.toInt()}g) ran +${String.format(java.util.Locale.US, "%.0fg", yieldDiff)} over ${targetYield.toInt()}g target — stop the pump 1–2s earlier or grind slightly finer.")
        } else if (yieldDiff < -1.5) {
            suggestions.add("Actual yield (${actualYield.toInt()}g) came up ${String.format(java.util.Locale.US, "%.0fg", -yieldDiff)} short of ${targetYield.toInt()}g target — pull slightly longer or coarsen grind 1 step.")
        }
    }

    state.espressoFirstDripMs?.let { preMs ->
        val preSec = preMs / 1000.0
        if (preSec < 3.5) {
            suggestions.add("Fast first drip (${String.format(java.util.Locale.US, "%.1fs", preSec)}): puck offered low resistance; finer grind will improve pre-infusion.")
        } else if (preSec > 11.0) {
            suggestions.add("Delayed first drip (${String.format(java.util.Locale.US, "%.1fs", preSec)}): puck is dense; try slightly coarser grind.")
        }
    }

    val isBalanced = absDiffSec <= 2.0 && (targetYield == null || actualYield == null || kotlin.math.abs(actualYield - targetYield) <= 1.5)
    val verdictTitle = when {
        isBalanced -> "KPI Target Met — Dialed In"
        diffSec < -2.0 -> "$timeStatus (-${String.format(java.util.Locale.US, "%.1fs", absDiffSec)}) · Grind Finer"
        diffSec > 2.0 -> "$timeStatus (+${String.format(java.util.Locale.US, "%.1fs", absDiffSec)}) · Grind Coarser"
        else -> "Adjust Yield Cutoff"
    }

    val summaryParts = buildList {
        add("Time ${String.format(java.util.Locale.US, "%.1fs", actualSec)} / ${String.format(java.util.Locale.US, "%.0fs", targetSec)} target")
        if (actualYield != null && targetYield != null) {
            add("Yield ${actualYield.toInt()}g / ${targetYield.toInt()}g")
        }
        if (ratioText != null) add("Ratio $ratioText")
        if (flowRateText != null) add(flowRateText)
    }

    val currentGrindNum = GrindTimeLearner.parseNumber(grind)
    val learnedSuggestion = if (learnedProfile?.secondsPerGrindUnit != null && currentGrindNum != null) {
        GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = actualSec,
            targetTimeSec = targetSec,
            currentGrind = currentGrindNum,
            profile = learnedProfile,
            toleranceSec = GrindTimeLearner.DEFAULT_TIME_TOLERANCE_SEC
        )
    } else null
    val noLearningHint = if (learnedProfile?.secondsPerGrindUnit == null) {
        "Log 2 shots with different grind settings and I will learn your grinder"
    } else null

    return EspressoDialInEvaluation(
        verdictTitle = verdictTitle,
        isOnTarget = isBalanced,
        summaryLine = summaryParts.joinToString(" · "),
        suggestions = suggestions,
        grindSuggestion = learnedSuggestion,
        noLearningHint = noLearningHint
    )
}

data class BrewStopwatchState(
    val mode: BrewStopwatchMode = BrewStopwatchMode.POUR_OVER,
    val brewType: StopwatchBrewType = StopwatchBrewType.V60,
    val isRunning: Boolean = false,
    val elapsedMs: Long = 0L,
    val pourCount: Int = 3,
    val preparedPours: List<PreparedPourStage> = defaultPreparedPourStages(3),
    val activePourIndex: Int = 0,
    val isWaitingBetweenPours: Boolean = false,
    val waitRemainingMs: Long = 0L,
    val waitTargetMs: Long = 0L,
    val waitFromPourIndex: Int? = null,
    val waitNextPourIndex: Int? = null,
    val pourSplits: List<PourOverSplit> = emptyList(),
    val espressoFirstDripMs: Long? = null,
    val espressoShots: List<EspressoShotRecord> = emptyList(),
    val shotHistory: List<EspressoShotRecord> = espressoShots,
    val doseGrams: String = "15",
    val targetWaterGrams: String = "250",
    val nextPourGrams: String = "50",
    val espressoYieldGrams: String = "36",
    val espressoTargetTimeSec: String = "28",
    val espressoGrindSize: String = "2.5",
    val espressoActualYieldGrams: String = "",
    val brewActualYieldMl: String = "",
    val waterPpm: String = "",
    val activeGrinder: String = "",
    val activeCoffeeKey: String = "",
    val activeCoffeeName: String = "",
    val espressoOrigin: String = ""
) {
    val targetWaterSumMl: Int
        get() = preparedPours.sumOf {
            it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
        }

    val currentStageElapsedMs: Long
        get() = preparedPours.getOrNull(activePourIndex)?.elapsedMs ?: 0L
}


enum class LensSide {
    SIDE_1,
    SIDE_2
}

enum class LensSideStatus {
    IDLE,
    QUEUED,
    ANALYZING,
    DONE,
    FAILED
}

data class LensSideScanState(
    val uri: Uri? = null,
    val status: LensSideStatus = LensSideStatus.IDLE,
    val page: OcrScanPage? = null,
    val errorMessage: String? = null
)

data class LensQueueState(
    val mode: LensMode = LensMode.ADD_NEW,
    val selectedCoffeeId: String? = null,
    val side1: LensSideScanState = LensSideScanState(),
    val side2: LensSideScanState = LensSideScanState(),
    val rawText: String = "",
    val parsedResult: ParsedLensResult = ParsedLensResult(),
    val scanStatusMessage: String? = null,
    val scanErrorDetail: String? = null,
    val isGeminiRunning: Boolean = false
) {
    val hasAnySideLoaded: Boolean
        get() = side1.uri != null || side2.uri != null
    val loadedSidesCount: Int
        get() = listOfNotNull(side1.uri, side2.uri).size
    val isScanningAny: Boolean
        get() = side1.status == LensSideStatus.QUEUED ||
            side1.status == LensSideStatus.ANALYZING ||
            side2.status == LensSideStatus.QUEUED ||
            side2.status == LensSideStatus.ANALYZING ||
            isGeminiRunning
}

private const val KEY_FRESH_EMPTY_DATABASE = "fresh_empty_database"

class CoffeeViewModel(application: Application) : AndroidViewModel(application) {
    private val database = CoffeeDatabase.getDatabase(application)
    private val prefs = application.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)
    val repository = CoffeeRepository(
        coffeeDao = database.coffeeDao(),
        roasterDao = database.roasterDao(),
        coroutineScope = viewModelScope,
        customRegionDao = database.customRegionDao(),
        shouldSeedWhenEmpty = { !prefs.getBoolean(KEY_FRESH_EMPTY_DATABASE, false) }
    )
    private var cameraHelperInstance: CameraHelper? = null
    private fun getOrCreateCameraHelper(): CameraHelper {
        val current = cameraHelperInstance
        if (current != null && !current.isClosed) {
            return current
        }
        return CameraHelper(getApplication()).also { cameraHelperInstance = it }
    }

    internal var lensPhotoScannerOverride: (suspend (Uri) -> ScannedPhotoResult)? = null
    internal var lensGeminiOverride: (suspend (List<Bitmap>, List<String>) -> GeminiVisionOutcome)? = null

    private data class ScanQueueTask(
        val side: LensSide,
        val uri: Uri,
        val generation: Long
    )

    private val _lensState = MutableStateFlow(LensQueueState())
    val lensState: StateFlow<LensQueueState> = _lensState.asStateFlow()

    private val customLabelModel: CoffeeLabelCustomModel by lazy {
        CoffeeLabelCustomModel.getInstance(getApplication())
    }
    private val _customModelStats = MutableStateFlow(CoffeeLabelCustomModel.getInstance(application).getStats())
    val customModelStats: StateFlow<CustomModelStats> = _customModelStats.asStateFlow()
    private val _trainedLabelExamples = MutableStateFlow(CoffeeLabelCustomModel.getInstance(application).getTrainedExamples())
    val trainedLabelExamples: StateFlow<List<TrainedLabelExample>> = _trainedLabelExamples.asStateFlow()

    private val lensExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("CoffeeViewModel", "Lens coroutine error", throwable)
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
    private val _duplicateRecipeGroupsToConfirm = MutableStateFlow<List<com.example.data.repository.DuplicateRecipeGroup>>(emptyList())
    val duplicateRecipeGroupsToConfirm: StateFlow<List<com.example.data.repository.DuplicateRecipeGroup>> = _duplicateRecipeGroupsToConfirm.asStateFlow()

    private val _duplicateCoffeeGroupsToConfirm = MutableStateFlow<List<DuplicateCoffeeGroup>>(emptyList())
    val duplicateCoffeeGroupsToConfirm: StateFlow<List<DuplicateCoffeeGroup>> = _duplicateCoffeeGroupsToConfirm.asStateFlow()

    private val _mergeDuplicatesStatus = MutableStateFlow<String?>(null)
    val mergeDuplicatesStatus: StateFlow<String?> = _mergeDuplicatesStatus.asStateFlow()

    private val _autoNoteCleanupToConfirm = MutableStateFlow<List<AutoNoteCleanupCandidate>>(emptyList())
    val autoNoteCleanupToConfirm: StateFlow<List<AutoNoteCleanupCandidate>> = _autoNoteCleanupToConfirm.asStateFlow()

    private val _isSavingStopwatch = MutableStateFlow(false)
    val isSavingStopwatch: StateFlow<Boolean> = _isSavingStopwatch.asStateFlow()

    private val _stopwatchFeedback = MutableSharedFlow<StopwatchSaveFeedback>(extraBufferCapacity = 8)
    val stopwatchFeedback: SharedFlow<StopwatchSaveFeedback> = _stopwatchFeedback.asSharedFlow()

    private val _openCoffeeRequest = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val openCoffeeRequest: SharedFlow<String> = _openCoffeeRequest.asSharedFlow()

    val allCoffees: StateFlow<List<CoffeeWithRecipes>> = repository.allCoffees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRoasters: StateFlow<List<RoasterEntity>> = repository.allRoasters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomRegions: StateFlow<List<CustomRegionEntity>> = repository.allCustomRegions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _startupWarning = MutableStateFlow<String?>(null)
    val startupWarning: StateFlow<String?> = _startupWarning.asStateFlow()

    fun dismissStartupWarning() {
        _startupWarning.value = null
    }

    // Remembered Grinder & Machine Equipment State (initialized before init collector)
    private val _equipmentState = MutableStateFlow(EquipmentPrefs.loadState(prefs, emptyList()))
    val equipmentState: StateFlow<EquipmentMemoryState> = _equipmentState.asStateFlow()

    val shotHistoryRepository = EspressoShotHistoryRepository(database.espressoShotHistoryDao())
    val knowledgeRoomRepository = KnowledgeRoomRepository(database.knowledgeRoomDao())

    val learnedGrinderProfiles: StateFlow<Map<String, LearnedGrinderProfile>> =
        database.grinderLearningDao().observeAll()
            .map { entities -> entities.associate { it.grinderKey to it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    init {
        val startupExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
            android.util.Log.e("CoffeeViewModel", "Startup initialization failed", throwable)
            _startupWarning.value = "Local storage warning: ${throwable.localizedMessage ?: "Startup error"}"
        }
        viewModelScope.launch {
            try {
                shotHistoryRepository.observeRecentShots().collect { mapped ->
                    _stopwatchState.update { st -> st.copy(shotHistory = mapped) }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
            }
        }
        viewModelScope.launch {
            allCoffees.collect { coffees ->
                _equipmentState.value = EquipmentPrefs.loadState(prefs, coffees)
            }
        }
        viewModelScope.launch(Dispatchers.IO + startupExceptionHandler) {
            try {
                CoffeeVarietyManager.init(application)
                startLensScanWorker()
                repository.awaitInitialSeed()
                repository.lastInitError?.let { err ->
                    _startupWarning.value = "Database startup warning: ${err.localizedMessage ?: "Could not load local data"}"
                }
                repository.scanAndNormalizeExistingDatabaseCoffees()
                checkForDuplicateRecipesOnce()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Startup coroutine error", t)
                _startupWarning.value = "Startup warning: ${t.localizedMessage ?: "Please check storage settings"}"
            }
        }
    }

    val allVarieties: StateFlow<List<String>> = CoffeeVarietyManager.allVarietiesFlow

    val normalizationHistory: StateFlow<List<com.example.data.repository.NormalizationSnapshot>> = repository.normalizationHistory

    fun revertNormalization(snapshotId: String) {
        viewModelScope.launch {
            repository.revertNormalization(snapshotId)
        }
    }

    fun revertAllNormalizations() {
        viewModelScope.launch {
            repository.revertAllNormalizations()
        }
    }

    fun scanAndNormalizeDatabase() {
        viewModelScope.launch {
            repository.scanAndNormalizeExistingDatabaseCoffees()
        }
    }

    fun addCustomVariety(name: String): String {
        return CoffeeVarietyManager.addCustomVariety(getApplication(), name)
    }

    private val _storageLocation = MutableStateFlow(StorageLocation.LOCAL)
    val storageLocation: StateFlow<StorageLocation> = _storageLocation.asStateFlow()

    private var firestoreRepo: FirestoreCoffeeRepository? = null
    private var activeUserId: String? = null
    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()
    private var cleanupFirestoreSync: (() -> Unit)? = null

    fun setPreferredGrinder(value: String) {
        EquipmentPrefs.setPreferredGrinder(prefs, value)
        _equipmentState.value = EquipmentPrefs.loadState(prefs, allCoffees.value)
        viewModelScope.launch {
            executeFirebaseSyncIfEnabled { uid ->
                val eq = _equipmentState.value
                firestoreRepo?.saveEquipmentDefaults(uid, eq.preferredGrinder, eq.preferredMachine)
            }
        }
    }

    fun setPreferredMachine(value: String) {
        EquipmentPrefs.setPreferredMachine(prefs, value)
        _equipmentState.value = EquipmentPrefs.loadState(prefs, allCoffees.value)
        viewModelScope.launch {
            executeFirebaseSyncIfEnabled { uid ->
                val eq = _equipmentState.value
                firestoreRepo?.saveEquipmentDefaults(uid, eq.preferredGrinder, eq.preferredMachine)
            }
        }
    }

    fun removeRememberedGrinder(value: String) {
        EquipmentPrefs.removeGrinder(prefs, value)
        _equipmentState.value = EquipmentPrefs.loadState(prefs, allCoffees.value)
    }

    fun removeRememberedMachine(value: String) {
        EquipmentPrefs.removeMachine(prefs, value)
        _equipmentState.value = EquipmentPrefs.loadState(prefs, allCoffees.value)
    }

    private fun rememberEquipmentUsed(grinder: String, machine: String) {
        if (grinder.isNotBlank()) EquipmentPrefs.rememberGrinder(prefs, grinder)
        if (machine.isNotBlank()) EquipmentPrefs.rememberMachine(prefs, machine)
        if (grinder.isNotBlank() || machine.isNotBlank()) {
            _equipmentState.value = EquipmentPrefs.loadState(prefs, allCoffees.value)
        }
    }

    // Theme & Brew Stopwatch State (initialized after prefs)
    private val _isDarkMode = MutableStateFlow(prefs.getBoolean("dark_mode_enabled", true))
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    fun setDarkMode(enabled: Boolean) {
        _isDarkMode.value = enabled
        prefs.edit().putBoolean("dark_mode_enabled", enabled).apply()
    }

    private val _stopwatchState = MutableStateFlow(BrewStopwatchState())
    val stopwatchState: StateFlow<BrewStopwatchState> = _stopwatchState.asStateFlow()
    private var stopwatchTickerJob: Job? = null
    private var stopwatchAnchorNano: Long = 0L
    private var stopwatchAccumulatedMs: Long = 0L
    private var stageAnchorNano: Long = 0L
    private var stageAccumulatedMs: Long = 0L
    private var waitAnchorNano: Long = 0L
    private var waitAccumulatedMs: Long = 0L
    private val shotHistoryMutex = Mutex()
    private val shotHistoryResetGen = AtomicLong(0L)

    // Sync State Tracking
    private val _isAutoSyncEnabled = MutableStateFlow(prefs.getBoolean("auto_sync_enabled", true))
    val isAutoSyncEnabled: StateFlow<Boolean> = _isAutoSyncEnabled.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatus.OFFLINE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _lastSyncTime = MutableStateFlow(
        prefs.getLong("last_sync_timestamp", 0L).let { if (it == 0L) null else it }
    )
    val lastSyncTime: StateFlow<Long?> = _lastSyncTime.asStateFlow()

    private val _pendingChangesCount = MutableStateFlow(prefs.getInt("pending_changes_count", 0))
    val pendingChangesCount: StateFlow<Int> = _pendingChangesCount.asStateFlow()

    private val _syncFeedbackMessage = MutableStateFlow<String?>(null)
    val syncFeedbackMessage: StateFlow<String?> = _syncFeedbackMessage.asStateFlow()

    private val _syncCheckState = MutableStateFlow<SyncCheckState>(SyncCheckState.Idle)
    val syncCheckState: StateFlow<SyncCheckState> = _syncCheckState.asStateFlow()

    internal interface FirestoreSyncDelegate {
        suspend fun fetchAllUserData(userId: String): Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>
        suspend fun fetchCustomRegions(userId: String): List<CustomRegionEntity>
        suspend fun syncAllLocalToFirebase(
            userId: String,
            coffees: List<CoffeeEntity>,
            recipes: List<RecipeEntity>,
            roasters: List<RoasterEntity>,
            authorName: String,
            customRegions: List<CustomRegionEntity>
        )
        suspend fun deleteCoffee(userId: String, coffeeId: String)
        suspend fun deleteRecipe(userId: String, recipeId: String)
        suspend fun fetchGrinderProfiles(userId: String): List<GrinderLearningEntity> = emptyList()
        suspend fun syncGrinderProfiles(userId: String, profiles: List<GrinderLearningEntity>) {}
        suspend fun syncEquipmentDefaults(userId: String, preferredGrinder: String, preferredMachine: String) {}
    }

    internal var syncHealthFetcherOverride: (suspend (String) -> Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>)? = null
    internal var syncDelegateOverride: FirestoreSyncDelegate? = null
    @Volatile
    private var isSyncReconciling: Boolean = false

    // Remote snapshot buffer & local-edit echo guard
    private var cachedRemoteCoffees: List<CoffeeEntity>? = null
    private var cachedRemoteRecipes: List<RecipeEntity>? = null
    private var cachedRemoteRoasters: List<RoasterEntity>? = null
    private val dirtyRecipeIds = mutableSetOf<String>()
    private var publicRecipesJob: Job? = null

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedRoasterFilter = MutableStateFlow("All")
    val selectedRoasterFilter: StateFlow<String> = _selectedRoasterFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(CoffeeSortOption.ROASTER_DEFAULT)
    val sortOption: StateFlow<CoffeeSortOption> = _sortOption.asStateFlow()

    private val _sortAscending = MutableStateFlow(true)
    val sortAscending: StateFlow<Boolean> = _sortAscending.asStateFlow()

    private val _viewMode = MutableStateFlow(ViewMode.CARDS)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _saveState = MutableStateFlow("saved")
    val saveState: StateFlow<String> = _saveState.asStateFlow()

    // Dialog state
    var isAddCoffeeOpen = MutableStateFlow(false)
    var isManageRoastersOpen = MutableStateFlow(false)
    var isLensOpen = MutableStateFlow(false)
    var isShareSyncOpen = MutableStateFlow(false)
    var isStorageSettingsOpen = MutableStateFlow(false)
    var isSettingsOpen = MutableStateFlow(false)
    var isCommunityRecipesOpen = MutableStateFlow(false)
    var isExportViewerOpen = MutableStateFlow(false)
    var activeRecipeAddCoffeeId = MutableStateFlow<String?>(null)
    var editingCoffee = MutableStateFlow<CoffeeWithRecipes?>(null)
    var editingRecipe = MutableStateFlow<Pair<String, RecipeEntity>?>(null) // coffeeId to RecipeEntity
    var copyModalText = MutableStateFlow<String?>(null)

    // Community Public Recipes & User Stars
    private val _publicRecipes = MutableStateFlow<List<com.example.data.model.PublicRecipe>>(emptyList())
    val publicRecipes: StateFlow<List<com.example.data.model.PublicRecipe>> = _publicRecipes.asStateFlow()

    private val _starredPublicRecipeIds = MutableStateFlow<Set<String>>(emptySet())
    val starredPublicRecipeIds: StateFlow<Set<String>> = _starredPublicRecipeIds.asStateFlow()

    private val _publicRecipeSearchQuery = MutableStateFlow("")
    val publicRecipeSearchQuery: StateFlow<String> = _publicRecipeSearchQuery.asStateFlow()

    val filteredPublicRecipes: StateFlow<List<com.example.data.model.PublicRecipe>> = combine(
        _publicRecipes,
        _publicRecipeSearchQuery
    ) { list, query ->
        if (query.isBlank()) {
            list
        } else {
            list.filter { recipe ->
                SearchUtils.matchesAny(
                    query,
                    recipe.coffeeName,
                    recipe.roaster,
                    recipe.origin,
                    recipe.tastingNotes,
                    recipe.grinder,
                    recipe.machine,
                    recipe.authorName,
                    recipe.notes
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredCoffees: StateFlow<List<CoffeeWithRecipes>> = combine(
        allCoffees,
        allRoasters,
        _searchQuery,
        _selectedRoasterFilter,
        combine(_sortOption, _sortAscending) { opt, asc -> opt to asc }
    ) { coffees, roasters, query, filter, sortPair ->
        val (sortOpt, ascending) = sortPair
        val q = query.trim().lowercase()
        val roasterOrder = roasters.map { it.name }

        val filtered = coffees.filter { cwr ->
            (filter == "All" || cwr.coffee.roaster == filter) &&
            (q.isEmpty() || matchQuery(cwr, q))
        }

        sortCoffees(filtered, roasters, sortOpt, ascending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun sortCoffees(
        coffees: List<CoffeeWithRecipes>,
        roasters: List<RoasterEntity>,
        sortOpt: CoffeeSortOption,
        ascending: Boolean = true
    ): List<CoffeeWithRecipes> {
        val roasterOrder = roasters.map { it.name }
        return coffees.sortedWith { a, b ->
            when (sortOpt) {
                CoffeeSortOption.ROASTER_DEFAULT -> {
                    val comp = compareWithBlanksLast(a.coffee.roaster, b.coffee.roaster, ascending)
                    if (comp != 0) {
                        comp
                    } else {
                        if (ascending) {
                            a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                        } else {
                            b.coffee.name.compareTo(a.coffee.name, ignoreCase = true)
                        }
                    }
                }
                CoffeeSortOption.ORIGIN_COUNTRY -> {
                    val comp = compareWithBlanksLast(a.coffee.originCountry, b.coffee.originCountry, ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
                CoffeeSortOption.REGION -> {
                    val comp = compareWithBlanksLast(a.coffee.region, b.coffee.region, ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
                CoffeeSortOption.VARIETY -> {
                    val comp = compareWithBlanksLast(a.coffee.variety.trim(), b.coffee.variety.trim(), ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
                CoffeeSortOption.PROCESS -> {
                    val comp = compareWithBlanksLast(a.coffee.process.trim(), b.coffee.process.trim(), ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
            }
        }
    }

    private fun compareWithBlanksLast(s1: String, s2: String, ascending: Boolean): Int {
        val b1 = s1.isBlank()
        val b2 = s2.isBlank()
        if (b1 && b2) return 0
        if (b1) return 1
        if (b2) return -1
        val result = s1.compareTo(s2, ignoreCase = true)
        return if (ascending) result else -result
    }

    fun setSortOption(option: CoffeeSortOption) {
        if (_sortOption.value == option) {
            _sortAscending.value = !_sortAscending.value
        } else {
            _sortOption.value = option
            _sortAscending.value = true
        }
    }

    fun toggleSortAscending() {
        _sortAscending.value = !_sortAscending.value
    }

    fun resetSort() {
        _sortOption.value = CoffeeSortOption.ROASTER_DEFAULT
        _sortAscending.value = true
    }

    private fun matchQuery(cwr: CoffeeWithRecipes, q: String): Boolean {
        val c = cwr.coffee
        if (SearchUtils.matchesAny(
                q, c.name, c.roaster, c.origin, c.process, c.variety, c.notes,
                c.farm, c.altitude, c.displayCountry, c.displayZone, c.roastLevel
            )
        ) {
            return true
        }

        return cwr.recipes.any { r ->
            SearchUtils.matchesAny(q, r.grinder, r.machine, r.grindSetting, r.roast, r.waterTemp, r.waterPpm, r.grinderUpgrade, r.notes)
        }
    }

    var currentAuthorName: String = "Coffee Barista"

    fun setStorageLocation(location: StorageLocation, userId: String? = null, databaseId: String? = null, authorName: String? = null) {
        _storageLocation.value = location
        activeUserId = userId
        _currentUserId.value = userId
        if (!authorName.isNullOrBlank()) {
            currentAuthorName = authorName
        }

        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        publicRecipesJob?.cancel()
        publicRecipesJob = null

        if (location == StorageLocation.FIREBASE && userId != null && !databaseId.isNullOrBlank()) {
            try {
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = FirestoreCoffeeRepository(db)
                firestoreRepo = repo

                if (_isAutoSyncEnabled.value) {
                    startFirestoreSync(userId, repo)
                } else {
                    _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
                }

                // Observe Public Community Recipes & per-user starred IDs
                publicRecipesJob = viewModelScope.launch {
                    try {
                        repo.observePublicRecipes().collect { list ->
                            _publicRecipes.value = list
                            val ids = list.map { it.id }
                            _starredPublicRecipeIds.value = repo.fetchUserStarredRecipeIds(userId, ids)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        android.util.Log.w("CoffeeViewModel", "Public recipes observer error", t)
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Failed to initialize Firestore sync", t)
                firestoreRepo = null
                _syncStatus.value = SyncStatus.OFFLINE
                _startupWarning.value = "Cloud sync paused: ${t.localizedMessage ?: "Connection unavailable"}"
            }
        } else {
            firestoreRepo = null
            _starredPublicRecipeIds.value = emptySet()
            _syncStatus.value = SyncStatus.OFFLINE
            _syncCheckState.value = SyncCheckState.AttentionNeeded(
                summary = "Local storage mode",
                detail = "Cloud sync is off. Switch to Firebase Cloud to verify backup."
            )
        }
    }

    private fun FirestoreCoffeeRepository.asSyncDelegate(): FirestoreSyncDelegate = object : FirestoreSyncDelegate {
        override suspend fun fetchAllUserData(userId: String) =
            this@asSyncDelegate.fetchAllUserData(userId)

        override suspend fun fetchCustomRegions(userId: String) =
            this@asSyncDelegate.fetchCustomRegions(userId)

        override suspend fun syncAllLocalToFirebase(
            userId: String,
            coffees: List<CoffeeEntity>,
            recipes: List<RecipeEntity>,
            roasters: List<RoasterEntity>,
            authorName: String,
            customRegions: List<CustomRegionEntity>
        ) = this@asSyncDelegate.syncAllLocalToFirebase(userId, coffees, recipes, roasters, authorName, customRegions)

        override suspend fun deleteCoffee(userId: String, coffeeId: String) =
            this@asSyncDelegate.deleteCoffee(userId, coffeeId)

        override suspend fun deleteRecipe(userId: String, recipeId: String) =
            this@asSyncDelegate.deleteRecipe(userId, recipeId)

        override suspend fun fetchGrinderProfiles(userId: String) =
            this@asSyncDelegate.fetchGrinderProfiles(userId)

        override suspend fun syncGrinderProfiles(userId: String, profiles: List<GrinderLearningEntity>) {
            profiles.forEach { this@asSyncDelegate.saveGrinderProfile(userId, it) }
        }

        override suspend fun syncEquipmentDefaults(userId: String, preferredGrinder: String, preferredMachine: String) {
            this@asSyncDelegate.saveEquipmentDefaults(userId, preferredGrinder, preferredMachine)
        }
    }

    private suspend fun mergeRemoteGrinderProfiles(remoteProfiles: List<GrinderLearningEntity>) {
        if (remoteProfiles.isEmpty()) return
        withContext(Dispatchers.IO) {
            remoteProfiles.forEach { remote ->
                val local = database.grinderLearningDao().getByKey(remote.grinderKey)
                if (local == null || remote.lastUpdated > local.lastUpdated) {
                    database.grinderLearningDao().upsert(remote)
                }
            }
        }
    }

    private suspend fun reconcileAndSyncWithFirestore(
        userId: String,
        delegate: FirestoreSyncDelegate,
        protectedRecipeIds: Set<String>
    ): MergeStats {
        isSyncReconciling = true
        try {
            repository.awaitInitialSeed()

            val preMergeCoffees = withContext(Dispatchers.IO) { database.coffeeDao().getAllCoffeesList() }
            val preMergeRoasters = withContext(Dispatchers.IO) { database.roasterDao().getRoastersList() }
            val preMergeCustomRegions = withContext(Dispatchers.IO) { database.customRegionDao().getAllCustomRegions() }
            val preMergeGrinderProfiles = withContext(Dispatchers.IO) { database.grinderLearningDao().getAllList() }

            // 1. Upload current local items to Firestore so local edits are preserved before fetch
            if (preMergeCoffees.isNotEmpty() || preMergeRoasters.isNotEmpty() || preMergeCustomRegions.isNotEmpty()) {
                delegate.syncAllLocalToFirebase(
                    userId = userId,
                    coffees = preMergeCoffees.map { it.coffee },
                    recipes = preMergeCoffees.flatMap { it.recipes },
                    roasters = preMergeRoasters,
                    authorName = currentAuthorName,
                    customRegions = preMergeCustomRegions
                )
            }
            if (preMergeGrinderProfiles.isNotEmpty()) {
                delegate.syncGrinderProfiles(userId, preMergeGrinderProfiles)
            }
            val eqState = _equipmentState.value
            if (eqState.preferredGrinder.isNotBlank() || eqState.preferredMachine.isNotBlank()) {
                delegate.syncEquipmentDefaults(userId, eqState.preferredGrinder, eqState.preferredMachine)
            }

            // 2. Fetch remote snapshot & merge into local Room with deduplication
            val (remoteCoffees, remoteRecipes, remoteRoasters) = delegate.fetchAllUserData(userId)
            val remoteCustomRegions = delegate.fetchCustomRegions(userId)
            if (remoteCustomRegions.isNotEmpty()) {
                repository.mergeCustomRegions(remoteCustomRegions)
            }
            val remoteGrinderProfiles = try {
                delegate.fetchGrinderProfiles(userId)
            } catch (_: Exception) {
                emptyList()
            }
            mergeRemoteGrinderProfiles(remoteGrinderProfiles)

            var stats = MergeStats(0, 0, 0, 0, 0)
            if (remoteCoffees.isNotEmpty() || remoteRecipes.isNotEmpty() || remoteRoasters.isNotEmpty()) {
                val recipesByCoffee = remoteRecipes.groupBy { it.coffeeId }
                val remoteCwr = remoteCoffees.map { c ->
                    CoffeeWithRecipes(c, recipesByCoffee[c.id] ?: emptyList())
                }
                stats = repository.mergeCoffeesAndRecipes(remoteCwr, remoteRoasters, protectedRecipeIds)
            }

            // 3. Reconcile post-merge local canonical state back to Firestore & remove superseded duplicate IDs
            val postMergeCoffees = withContext(Dispatchers.IO) { database.coffeeDao().getAllCoffeesList() }
            val postMergeRoasters = withContext(Dispatchers.IO) { database.roasterDao().getRoastersList() }
            val postMergeCustomRegions = withContext(Dispatchers.IO) { database.customRegionDao().getAllCustomRegions() }
            val postMergeGrinderProfiles = withContext(Dispatchers.IO) { database.grinderLearningDao().getAllList() }

            val postMergeCoffeeEntities = postMergeCoffees.map { it.coffee }
            val postMergeRecipeEntities = postMergeCoffees.flatMap { it.recipes }
            val postMergeCoffeeIds = postMergeCoffeeEntities.map { it.id }.toSet()
            val postMergeRecipeIds = postMergeRecipeEntities.map { it.id }.toSet()

            val obsoleteRemoteCoffeeIds = remoteCoffees.map { it.id }.toSet() - postMergeCoffeeIds
            val obsoleteRemoteRecipeIds = remoteRecipes.map { it.id }.toSet() - postMergeRecipeIds

            delegate.syncAllLocalToFirebase(
                userId = userId,
                coffees = postMergeCoffeeEntities,
                recipes = postMergeRecipeEntities,
                roasters = postMergeRoasters,
                authorName = currentAuthorName,
                customRegions = postMergeCustomRegions
            )
            if (postMergeGrinderProfiles.isNotEmpty()) {
                delegate.syncGrinderProfiles(userId, postMergeGrinderProfiles)
            }

            obsoleteRemoteRecipeIds.forEach { oldRecipeId ->
                try {
                    delegate.deleteRecipe(userId, oldRecipeId)
                } catch (_: Exception) {
                }
            }
            obsoleteRemoteCoffeeIds.forEach { oldCoffeeId ->
                try {
                    delegate.deleteCoffee(userId, oldCoffeeId)
                } catch (_: Exception) {
                }
            }

            cachedRemoteCoffees = postMergeCoffeeEntities
            cachedRemoteRecipes = postMergeRecipeEntities
            cachedRemoteRoasters = postMergeRoasters
            synchronized(dirtyRecipeIds) {
                dirtyRecipeIds.removeAll(postMergeRecipeIds)
            }

            return stats
        } finally {
            isSyncReconciling = false
        }
    }

    private fun startFirestoreSync(userId: String, repo: FirestoreCoffeeRepository) {
        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        _syncStatus.value = SyncStatus.SYNCING

        cleanupFirestoreSync = repo.listenToUserData(
            userId = userId,
            onCoffeesUpdated = { remoteCoffees ->
                cachedRemoteCoffees = remoteCoffees
                dispatchRemoteMergeIfReady()
            },
            onRecipesUpdated = { remoteRecipes ->
                cachedRemoteRecipes = remoteRecipes
                dispatchRemoteMergeIfReady()
            },
            onRoastersUpdated = { remoteRoasters ->
                cachedRemoteRoasters = remoteRoasters
                dispatchRemoteMergeIfReady()
            },
            onCustomRegionsUpdated = { remoteRegions ->
                viewModelScope.launch {
                    repository.mergeCustomRegions(remoteRegions)
                }
            },
            onGrinderProfilesUpdated = { remoteProfiles ->
                viewModelScope.launch {
                    mergeRemoteGrinderProfiles(remoteProfiles)
                }
            },
            onEquipmentDefaultsUpdated = { remoteGrinder, remoteMachine ->
                var changed = false
                if (_equipmentState.value.preferredGrinder.isBlank() && remoteGrinder.isNotBlank()) {
                    EquipmentPrefs.setPreferredGrinder(prefs, remoteGrinder)
                    changed = true
                }
                if (_equipmentState.value.preferredMachine.isBlank() && remoteMachine.isNotBlank()) {
                    EquipmentPrefs.setPreferredMachine(prefs, remoteMachine)
                    changed = true
                }
                if (changed) {
                    _equipmentState.value = EquipmentPrefs.loadState(prefs, allCoffees.value)
                }
            }
        )

        // Perform initial push, merge, and post-merge reconciliation
        viewModelScope.launch {
            try {
                val protectedIds = synchronized(dirtyRecipeIds) { dirtyRecipeIds.toSet() }
                reconcileAndSyncWithFirestore(
                    userId = userId,
                    delegate = syncDelegateOverride ?: repo.asSyncDelegate(),
                    protectedRecipeIds = protectedIds
                )
                checkForDuplicateRecipesOnce()
                _syncStatus.value = SyncStatus.SYNCED
                val now = System.currentTimeMillis()
                _lastSyncTime.value = now
                prefs.edit().putLong("last_sync_timestamp", now).apply()
                _pendingChangesCount.value = 0
                prefs.edit().putInt("pending_changes_count", 0).apply()
                performSyncHealthCheck()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
            }
        }
    }

    private fun dispatchRemoteMergeIfReady() {
        if (!_isAutoSyncEnabled.value || isSyncReconciling) return
        val coffees = cachedRemoteCoffees ?: return
        val recipes = cachedRemoteRecipes ?: return
        val roasters = cachedRemoteRoasters ?: emptyList()

        viewModelScope.launch {
            if (isSyncReconciling) return@launch
            val recipesByCoffee = recipes.groupBy { it.coffeeId }
            val cwrList = coffees.map { c ->
                CoffeeWithRecipes(c, recipesByCoffee[c.id] ?: emptyList())
            }
            val protectedIds = synchronized(dirtyRecipeIds) { dirtyRecipeIds.toSet() }
            repository.mergeCoffeesAndRecipes(cwrList, roasters, protectedIds)
            _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        _isAutoSyncEnabled.value = enabled
        prefs.edit().putBoolean("auto_sync_enabled", enabled).apply()

        if (enabled) {
            val uid = activeUserId
            val repo = firestoreRepo
            if (_storageLocation.value == StorageLocation.FIREBASE && uid != null && repo != null) {
                startFirestoreSync(uid, repo)
            }
        } else {
            cleanupFirestoreSync?.invoke()
            cleanupFirestoreSync = null
            if (_storageLocation.value == StorageLocation.FIREBASE) {
                if (_pendingChangesCount.value > 0) {
                    _syncStatus.value = SyncStatus.PENDING_CHANGES
                }
            }
        }
    }

    fun triggerFullDatabaseSync() {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.SYNCING
            _syncFeedbackMessage.value = "Starting full database synchronization..."

            try {
                val uid = activeUserId
                val delegate = syncDelegateOverride ?: firestoreRepo?.asSyncDelegate()
                if (_storageLocation.value == StorageLocation.FIREBASE && uid != null) {
                    if (delegate == null) {
                        _syncStatus.value = SyncStatus.PENDING_CHANGES
                        _syncFeedbackMessage.value = "Firebase connection unavailable."
                        return@launch
                    }

                    val protectedIds = synchronized(dirtyRecipeIds) { dirtyRecipeIds.toSet() }
                    val stats = reconcileAndSyncWithFirestore(
                        userId = uid,
                        delegate = delegate,
                        protectedRecipeIds = protectedIds
                    )

                    val now = System.currentTimeMillis()
                    _lastSyncTime.value = now
                    prefs.edit().putLong("last_sync_timestamp", now).apply()
                    _pendingChangesCount.value = 0
                    prefs.edit().putInt("pending_changes_count", 0).apply()
                    _syncStatus.value = SyncStatus.SYNCED
                    _syncFeedbackMessage.value = "Sync complete! ${stats.coffeesMerged} merged, ${stats.recipesUpserted} recipes updated."
                    performSyncHealthCheck()
                } else {
                    _syncStatus.value = SyncStatus.OFFLINE
                    _syncFeedbackMessage.value = "Local storage active. Switch to Firebase to sync across devices."
                    _syncCheckState.value = SyncCheckState.AttentionNeeded(
                        summary = "Local storage mode",
                        detail = "Cloud sync is off. Switch to Firebase Cloud to back up and sync across devices."
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _syncStatus.value = SyncStatus.PENDING_CHANGES
                _syncFeedbackMessage.value = "Sync failed: ${e.localizedMessage ?: "Network or connection error"}"
                _syncCheckState.value = SyncCheckState.AttentionNeeded(
                    summary = "Sync failed",
                    detail = e.localizedMessage ?: "Network or connection error"
                )
            }
        }
    }

    fun onLocalDatabaseUpdatedExternally() {
        viewModelScope.launch {
            val uid = activeUserId
            val delegate = syncDelegateOverride ?: firestoreRepo?.asSyncDelegate()
            if (_storageLocation.value == StorageLocation.FIREBASE && uid != null && delegate != null) {
                if (_isAutoSyncEnabled.value) {
                    triggerFullDatabaseSync()
                } else {
                    recordPendingChange()
                }
            }
        }
    }

    fun checkSyncHealth() {
        viewModelScope.launch {
            performSyncHealthCheck()
        }
    }

    private suspend fun performSyncHealthCheck() {
        _syncCheckState.value = SyncCheckState.Checking
        val uid = activeUserId
        val repo = firestoreRepo
        val delegate = syncDelegateOverride
        val override = syncHealthFetcherOverride
        if (_storageLocation.value != StorageLocation.FIREBASE || uid == null || (repo == null && override == null && delegate == null)) {
            _syncStatus.value = SyncStatus.OFFLINE
            _syncCheckState.value = SyncCheckState.AttentionNeeded(
                summary = "Local storage mode",
                detail = "Cloud sync is off. Switch to Firebase Cloud to back up and sync across devices."
            )
            return
        }

        try {
            repository.awaitInitialSeed()
            val localCoffeesList = withContext(Dispatchers.IO) {
                database.coffeeDao().getAllCoffeesList()
            }
            val localCoffeeIds = localCoffeesList.map { it.coffee.id }.toSet()
            val localRecipeIds = localCoffeesList.flatMap { it.recipes }.map { it.id }.toSet()
            val (remoteCoffees, remoteRecipes, _) = override?.invoke(uid)
                ?: delegate?.fetchAllUserData(uid)
                ?: repo!!.fetchAllUserData(uid)
            val remoteCoffeeIds = remoteCoffees.map { it.id }.toSet()
            val remoteRecipeIds = remoteRecipes.map { it.id }.toSet()

            val missingInCloudCoffees = (localCoffeeIds - remoteCoffeeIds).size
            val missingLocallyCoffees = (remoteCoffeeIds - localCoffeeIds).size
            val missingInCloudRecipes = (localRecipeIds - remoteRecipeIds).size
            val missingLocallyRecipes = (remoteRecipeIds - localRecipeIds).size
            val pending = _pendingChangesCount.value

            if (pending == 0 &&
                missingInCloudCoffees == 0 &&
                missingLocallyCoffees == 0 &&
                missingInCloudRecipes == 0 &&
                missingLocallyRecipes == 0
            ) {
                _syncStatus.value = SyncStatus.SYNCED
                _syncCheckState.value = SyncCheckState.Healthy(
                    localCoffees = localCoffeeIds.size,
                    remoteCoffees = remoteCoffeeIds.size,
                    localRecipes = localRecipeIds.size,
                    remoteRecipes = remoteRecipeIds.size,
                    checkedAt = System.currentTimeMillis()
                )
            } else {
                val details = buildList {
                    if (pending > 0) add("$pending pending local edit(s)")
                    if (missingInCloudCoffees > 0 || missingInCloudRecipes > 0) {
                        add("$missingInCloudCoffees coffee(s), $missingInCloudRecipes recipe(s) waiting upload")
                    }
                    if (missingLocallyCoffees > 0 || missingLocallyRecipes > 0) {
                        add("$missingLocallyCoffees coffee(s), $missingLocallyRecipes recipe(s) waiting download")
                    }
                }
                _syncStatus.value = SyncStatus.PENDING_CHANGES
                _syncCheckState.value = SyncCheckState.AttentionNeeded(
                    summary = "Sync out of date",
                    detail = details.joinToString(" · ")
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            _syncCheckState.value = SyncCheckState.AttentionNeeded(
                summary = "Sync check failed",
                detail = e.localizedMessage ?: "Unable to reach Firebase"
            )
        }
    }

    private fun recordPendingChange() {
        val count = _pendingChangesCount.value + 1
        _pendingChangesCount.value = count
        prefs.edit().putInt("pending_changes_count", count).apply()
        _syncStatus.value = SyncStatus.PENDING_CHANGES
        _syncCheckState.value = SyncCheckState.AttentionNeeded(
            summary = "Pending local changes",
            detail = "$count change(s) saved locally and waiting for cloud sync"
        )
    }

    private fun recordSyncSuccess() {
        _syncStatus.value = SyncStatus.SYNCED
        _pendingChangesCount.value = 0
        prefs.edit().putInt("pending_changes_count", 0).apply()
        val now = System.currentTimeMillis()
        _lastSyncTime.value = now
        prefs.edit().putLong("last_sync_timestamp", now).apply()
    }

    private suspend fun executeFirebaseSyncIfEnabled(syncAction: suspend (String) -> Unit) {
        val uid = activeUserId
        if (_storageLocation.value == StorageLocation.FIREBASE && uid != null) {
            if (_isAutoSyncEnabled.value) {
                try {
                    _syncStatus.value = SyncStatus.SYNCING
                    syncAction(uid)
                    recordSyncSuccess()
                } catch (e: Exception) {
                    recordPendingChange()
                }
            } else {
                recordPendingChange()
            }
        } else {
            _syncStatus.value = SyncStatus.OFFLINE
            recordPendingChange()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setRoasterFilter(filter: String) {
        _selectedRoasterFilter.value = filter
    }

    fun setViewMode(mode: ViewMode) {
        _viewMode.value = mode
    }

    fun updateCoffeeField(coffeeId: String, field: String, value: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeField(coffeeId, field, value)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(uid, updated)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun addCustomRegion(country: String, region: String) {
        if (country.isBlank() || region.isBlank()) return
        viewModelScope.launch {
            val saved = repository.addCustomRegion(country, region) ?: return@launch
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.saveCustomRegion(uid, saved)
            }
        }
    }

    fun updateCoffeeOrigin(coffeeId: String, country: String, zone: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeOrigin(coffeeId, country, zone)
            val savedCustom = if (country.isNotBlank() && zone.isNotBlank()) {
                repository.addCustomRegion(country, zone)
            } else null
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(uid, updated)
                }
                savedCustom?.let { firestoreRepo?.saveCustomRegion(uid, it) }
            }
            _saveState.value = "saved"
        }
    }

    fun updateCoffeeRoaster(coffeeId: String, newRoaster: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeField(coffeeId, "roaster", newRoaster)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(uid, updated)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun updateRecipeField(coffeeId: String, recipeId: String, field: String, value: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipeId) }
            try {
                repository.updateRecipeField(coffeeId, recipeId, field, value)
                if (field == "grinder" && value.isNotBlank()) {
                    rememberEquipmentUsed(value, "")
                } else if (field == "machine" && value.isNotBlank()) {
                    rememberEquipmentUsed("", value)
                }
                val updated = database.coffeeDao().getRecipeById(recipeId)
                if (updated != null) {
                    // Optimistically update snapshot cache so incoming cloud echoes cannot overwrite local changes
                    cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) updated else r
                    }
                    executeFirebaseSyncIfEnabled { uid ->
                        val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                        firestoreRepo?.saveRecipe(uid, updated, coffee, currentAuthorName)
                    }
                }
                _saveState.value = "saved"
            } catch (_: Exception) {
                _saveState.value = "error"
            } finally {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun addCoffee(
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String = "",
        altitude: String = "",
        process: String,
        variety: String,
        notes: String,
        roastLevel: String = ""
    ) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val newCoffeeId = repository.addCoffee(
                roaster = roaster,
                name = name,
                originCountry = originCountry,
                originZone = originZone,
                farm = farm,
                altitude = altitude,
                process = process,
                variety = variety,
                notes = notes,
                roastLevel = roastLevel
            )
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee, currentAuthorName) }
                }
                if (originCountry.isNotBlank() && originZone.isNotBlank()) {
                    repository.addCustomRegion(originCountry, originZone)?.let { reg ->
                        firestoreRepo?.saveCustomRegion(uid, reg)
                    }
                }
            }
            _saveState.value = "saved"
            isAddCoffeeOpen.value = false
        }
    }

    fun addCoffee(
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String,
        notes: String
    ) = addCoffee(roaster, name, originCountry, originZone, "", "", process, variety, notes, "")

    fun addCoffee(roaster: String, name: String, origin: String, process: String, variety: String, notes: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val newCoffeeId = repository.addCoffee(roaster, name, origin, process, variety, notes)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee, currentAuthorName) }
                }
            }
            _saveState.value = "saved"
            isAddCoffeeOpen.value = false
        }
    }

    fun deleteCoffee(coffeeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val childRecipeIds = database.coffeeDao().getRecipesForCoffee(coffeeId).map { it.id }
            repository.deleteCoffee(coffeeId)
            executeFirebaseSyncIfEnabled { uid ->
                childRecipeIds.forEach { recipeId ->
                    firestoreRepo?.deleteRecipe(uid, recipeId)
                }
                firestoreRepo?.deleteCoffee(uid, coffeeId)
            }
            _saveState.value = "saved"
        }
    }

    fun createRecipe(coffeeId: String, template: RecipeEntity? = null) {
        if (template != null) {
            rememberEquipmentUsed(template.grinder, template.machine)
        }
        viewModelScope.launch {
            _saveState.value = "saving…"
            val created = repository.createRecipe(coffeeId, template)
            executeFirebaseSyncIfEnabled { uid ->
                val cwr = database.coffeeDao().getCoffeeById(coffeeId)
                cwr?.coffee?.let { coffee ->
                    firestoreRepo?.saveRecipe(uid, created, coffee, currentAuthorName)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun updateRecipe(recipe: RecipeEntity) {
        rememberEquipmentUsed(recipe.grinder, recipe.machine)
        viewModelScope.launch {
            _saveState.value = "saving…"
            synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipe.id) }
            try {
                repository.updateRecipe(recipe)
                cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                    if (r.id == recipe.id) recipe else r
                }
                executeFirebaseSyncIfEnabled { uid ->
                    val coffee = database.coffeeDao().getCoffeeById(recipe.coffeeId)?.coffee
                    firestoreRepo?.saveRecipe(uid, recipe, coffee, currentAuthorName)
                }
                _saveState.value = "saved"
            } catch (_: Exception) {
                _saveState.value = "error"
            } finally {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipe.id) }
            }
        }
    }

    fun addRecipe(coffeeId: String) {
        createRecipe(coffeeId)
    }

    fun addBrewRecipe(coffeeId: String, brewMethod: String = "V60") {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val created = repository.addBrewRecipe(coffeeId, brewMethod)
            executeFirebaseSyncIfEnabled { uid ->
                val cwr = database.coffeeDao().getCoffeeById(coffeeId)
                cwr?.coffee?.let { coffee ->
                    firestoreRepo?.saveRecipe(uid, created, coffee, currentAuthorName)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun createBrewRecipeFromPreset(
        targetCoffeeId: String?,
        newCoffeeName: String,
        newCoffeeRoaster: String,
        preset: com.example.ui.dialogs.BrewGuidePreset,
        grinder: String = ""
    ) {
        if (grinder.isNotBlank()) {
            rememberEquipmentUsed(grinder, "")
        }
        viewModelScope.launch {
            _saveState.value = "saving…"
            val storedTemp = TempUnitHelper.parseUserInputToCelsiusStorage(preset.waterTemp, TempDisplayUnit.CELSIUS)
            val storedPpm = WaterPpmHelper.normalizeForStorage(preset.waterPpm)
            val template = RecipeEntity(
                id = "r_${java.util.UUID.randomUUID()}",
                coffeeId = targetCoffeeId.orEmpty(),
                grinder = grinder.trim(),
                grinderType = "Original",
                grinderUpgrade = "",
                machine = "",
                dose = preset.dose.trim(),
                yieldMl = preset.yieldMl.trim(),
                time = "${preset.timeSec.coerceAtLeast(0)}s",
                grindSetting = preset.grindSetting.trim(),
                waterTemp = storedTemp,
                roast = "Filter",
                notes = preset.notes.trim().take(200),
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = preset.brewMethod.trim(),
                targetWaterMl = preset.targetWaterMl.trim(),
                pourStagesJson = BrewRecipeCodec.encodePourStages(preset.stages),
                waterPpm = storedPpm
            )
            val resolvedCoffeeId = if (!targetCoffeeId.isNullOrBlank()) {
                val created = repository.createRecipe(targetCoffeeId, template)
                executeFirebaseSyncIfEnabled { uid ->
                    database.coffeeDao().getCoffeeById(targetCoffeeId)?.coffee?.let { coffee ->
                        firestoreRepo?.saveRecipe(uid, created, coffee, currentAuthorName)
                    }
                }
                targetCoffeeId
            } else {
                val cleanName = newCoffeeName.trim().ifBlank { preset.methodName }
                val cleanRoaster = newCoffeeRoaster.trim().ifBlank { "Unlabeled" }
                val createdId = repository.addCoffee(
                    roaster = cleanRoaster,
                    name = cleanName,
                    origin = "",
                    process = "",
                    variety = "",
                    notes = "",
                    recipe = template
                )
                executeFirebaseSyncIfEnabled { uid ->
                    database.coffeeDao().getCoffeeById(createdId)?.let { cwr ->
                        firestoreRepo?.saveCoffee(uid, cwr.coffee)
                        cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee, currentAuthorName) }
                    }
                }
                createdId
            }
            _stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage(
                    message = "Saved ${preset.brewMethod} recipe",
                    coffeeId = resolvedCoffeeId
                )
            )
            _saveState.value = "saved"
        }
    }

    fun updateBrewPourStages(coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipeId) }
            try {
                repository.updateBrewPourStages(coffeeId, recipeId, stages)
                val updated = database.coffeeDao().getRecipeById(recipeId)
                if (updated != null) {
                    cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) updated else r
                    }
                    executeFirebaseSyncIfEnabled { uid ->
                        val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                        firestoreRepo?.saveRecipe(uid, updated, coffee, currentAuthorName)
                    }
                }
                _saveState.value = "saved"
            } catch (_: Exception) {
                _saveState.value = "error"
            } finally {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun deleteRecipe(coffeeId: String, recipeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteRecipe(coffeeId, recipeId)
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteRecipe(uid, recipeId)
            }
            _saveState.value = "saved"
        }
    }

    fun addRoaster(name: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.addRoaster(name)
            executeFirebaseSyncIfEnabled { uid ->
                database.roasterDao().getRoastersList().find { it.name.equals(name.trim(), ignoreCase = true) }?.let { roaster ->
                    firestoreRepo?.saveRoaster(uid, roaster)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun renameRoaster(oldName: String, newName: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.renameRoaster(oldName, newName)
            if (_selectedRoasterFilter.value == oldName) {
                _selectedRoasterFilter.value = newName.trim()
            }
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteRoaster(uid, oldName)
                database.roasterDao().getRoastersList().find { it.name.equals(newName.trim(), ignoreCase = true) }?.let { roaster ->
                    firestoreRepo?.saveRoaster(uid, roaster)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun deleteRoaster(name: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteRoaster(name)
            if (_selectedRoasterFilter.value == name) {
                _selectedRoasterFilter.value = "All"
            }
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteRoaster(uid, name)
            }
            _saveState.value = "saved"
        }
    }

    fun refreshRoasters() {
        viewModelScope.launch {
            repository.syncRoastersWithCoffees()
        }
    }

    fun openManageRoasters() {
        viewModelScope.launch {
            repository.syncRoastersWithCoffees()
        }
        isManageRoastersOpen.value = true
    }

    fun resetToSeedData() {
        viewModelScope.launch {
            _saveState.value = "saving…"
            prefs.edit().putBoolean(KEY_FRESH_EMPTY_DATABASE, false).commit()
            repository.resetToSeedData()
            _selectedRoasterFilter.value = "All"
            _searchQuery.value = ""
            executeFirebaseSyncIfEnabled { uid ->
                val currentCoffees = allCoffees.first()
                val currentRoasters = allRoasters.first()
                firestoreRepo?.syncAllLocalToFirebase(
                    userId = uid,
                    coffees = currentCoffees.map { it.coffee },
                    recipes = currentCoffees.flatMap { it.recipes },
                    roasters = currentRoasters
                )
            }
            _saveState.value = "saved"
        }
    }

    fun clearLocalDatabase() {
        viewModelScope.launch {
            _saveState.value = "saving…"
            prefs.edit().putBoolean(KEY_FRESH_EMPTY_DATABASE, true).commit()
            repository.clearLocalDatabase()
            database.coffeeBeanDao().deleteAllCoffeeBeans()
            shotHistoryRepository.clearHistory()
            _selectedRoasterFilter.value = "All"
            _searchQuery.value = ""
            _syncCheckState.value = SyncCheckState.Idle
            _mergeDuplicatesStatus.value = null
            _saveState.value = "saved"
            _stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Local database cleared. Ready to start fresh!")
            )
        }
    }

    // Lens Smart Scanning & Non-Blocking Async FIFO Queue
    fun parseLensText(text: String): ParsedLensResult {
        val knownRoasters = knownRoasterNamesSnapshot()
        val order = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())
        return CoffeeLensParser.parse(text, knownRoasters, allCoffees.value, order, customLabelModel)
    }

    fun trainCustomLabelModel(
        target: CustomLabelTarget,
        sampleLine: String,
        neighborHeader: String = "",
        correctedValue: String = ""
    ) {
        val state = _lensState.value
        val activePages = listOfNotNull(state.side1.page, state.side2.page)
        val matchedBox = activePages.flatMap { it.lines }.firstOrNull { box ->
            box.text.trim().equals(sampleLine.trim(), ignoreCase = true) ||
                box.text.contains(sampleLine.trim(), ignoreCase = true)
        }
        val pageHeight = activePages.firstOrNull { matchedBox != null && it.lines.contains(matchedBox) }?.height ?: 0

        val updatedStats = customLabelModel.trainExample(
            target = target,
            rawLine = sampleLine,
            neighborHeader = neighborHeader,
            lineBox = matchedBox,
            pageHeight = pageHeight,
            correctedValue = correctedValue
        )
        _customModelStats.value = updatedStats
        _trainedLabelExamples.value = customLabelModel.getTrainedExamples()

        reapplyLensScanAfterModelChange(preserveManualWhenBlank = true)
    }

    fun removeCustomLabelExample(example: TrainedLabelExample) {
        _customModelStats.value = customLabelModel.removeExample(example)
        _trainedLabelExamples.value = customLabelModel.getTrainedExamples()
        reapplyLensScanAfterModelChange(preserveManualWhenBlank = false)
    }

    fun resetCustomLabelModel() {
        _customModelStats.value = customLabelModel.resetTraining()
        _trainedLabelExamples.value = emptyList()
        val state = _lensState.value
        val activePages = listOfNotNull(state.side1.page, state.side2.page)
        if (activePages.any { it.text.isNotBlank() }) {
            mergeCurrentOcrPages()
        } else if (state.rawText.isNotBlank()) {
            _lensState.update { it.copy(parsedResult = parseLensText(it.rawText)) }
        }
    }

    private fun reapplyLensScanAfterModelChange(preserveManualWhenBlank: Boolean = true) {
        val state = _lensState.value
        val activePages = listOfNotNull(state.side1.page, state.side2.page)
        if (activePages.any { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }) {
            mergeCurrentOcrPages()
        } else if (state.rawText.isNotBlank()) {
            val reparsed = parseLensText(state.rawText)
            _lensState.update { cur ->
                val next = if (preserveManualWhenBlank) {
                    reparsed.copy(
                        roaster = reparsed.roaster.ifBlank { cur.parsedResult.roaster },
                        name = reparsed.name.ifBlank { cur.parsedResult.name },
                        originCountry = reparsed.originCountry.ifBlank { cur.parsedResult.originCountry },
                        originZone = reparsed.originZone.ifBlank { cur.parsedResult.originZone },
                        farm = reparsed.farm.ifBlank { cur.parsedResult.farm },
                        origin = reparsed.origin.ifBlank { cur.parsedResult.origin },
                        altitude = reparsed.altitude.ifBlank { cur.parsedResult.altitude },
                        process = reparsed.process.ifBlank { cur.parsedResult.process },
                        variety = reparsed.variety.ifBlank { cur.parsedResult.variety },
                        roastLevel = reparsed.roastLevel.ifBlank { cur.parsedResult.roastLevel },
                        notes = reparsed.notes.ifBlank { cur.parsedResult.notes },
                        dose = reparsed.dose.ifBlank { cur.parsedResult.dose },
                        yieldMl = reparsed.yieldMl.ifBlank { cur.parsedResult.yieldMl },
                        time = reparsed.time.ifBlank { cur.parsedResult.time },
                        grindSetting = reparsed.grindSetting.ifBlank { cur.parsedResult.grindSetting },
                        waterTemp = reparsed.waterTemp.ifBlank { cur.parsedResult.waterTemp }
                    )
                } else {
                    reparsed
                }
                cur.copy(parsedResult = next)
            }
        }
    }

    private fun knownRoasterNamesSnapshot(): List<String> {
        val fromCoffees = allCoffees.value.map { it.coffee.roaster }
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        val fromEntities = allRoasters.value.map { it.name }
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        return (fromCoffees + fromEntities).distinct().sorted()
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

    private fun startLensScanWorker() {
        viewModelScope.launch(lensExceptionHandler) {
            for (task in scanQueueChannel) {
                try {
                    val expectedGen = when (task.side) {
                        LensSide.SIDE_1 -> side1Generation
                        LensSide.SIDE_2 -> side2Generation
                    }
                    if (task.generation != expectedGen) continue

                    updateSideState(task.side) {
                        it.copy(status = LensSideStatus.ANALYZING, errorMessage = null)
                    }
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
                            val latestGen = when (task.side) {
                                LensSide.SIDE_1 -> side1Generation
                                LensSide.SIDE_2 -> side2Generation
                            }
                            if (task.generation != latestGen) {
                                safeRecycleDeferred(scanned.uprightBitmap)
                                return@launch
                            }

                            if (task.side == LensSide.SIDE_1) {
                                replaceSideBitmapSafely(LensSide.SIDE_1, scanned.uprightBitmap)
                            } else {
                                replaceSideBitmapSafely(LensSide.SIDE_2, scanned.uprightBitmap)
                            }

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
                            val latestGen = when (task.side) {
                                LensSide.SIDE_1 -> side1Generation
                                LensSide.SIDE_2 -> side2Generation
                            }
                            if (task.generation == latestGen) {
                                scannedHasContent = false
                                scannedErrorMsg = t.localizedMessage ?: "Scan failed"
                                scannedCompleted = true
                            }
                        }
                    }
                    activeOcrJob = ocrJob
                    ocrJob.join()

                    val curGenAfter = when (task.side) {
                        LensSide.SIDE_1 -> side1Generation
                        LensSide.SIDE_2 -> side2Generation
                    }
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
                    android.util.Log.e("CoffeeViewModel", "Lens worker iteration failed", t)
                    updateSideState(task.side) {
                        it.copy(
                            status = LensSideStatus.FAILED,
                            errorMessage = t.localizedMessage ?: "Scan failed"
                        )
                    }
                    _lensState.update {
                        it.copy(
                            isGeminiRunning = false,
                            scanErrorDetail = t.localizedMessage ?: "Scan error"
                        )
                    }
                }
            }
        }
    }

    private fun mergeCurrentOcrPages() {
        val state = _lensState.value
        val pages = listOfNotNull(state.side1.page, state.side2.page)
            .filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        val combinedText = pages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        val barcodeUrl = pages.firstOrNull { it.barcodeUrl.isNotBlank() }?.barcodeUrl.orEmpty()
        val knownRoasters = knownRoasterNamesSnapshot()
        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())

        var parsed = if (pages.isNotEmpty()) {
            CoffeeLensParser.parsePages(
                pages = pages,
                knownRoasters = knownRoasters,
                existingCoffees = allCoffees.value,
                preferredRecipeOrder = preferredOrder,
                customModel = customLabelModel
            ).let { res ->
                if (barcodeUrl.isNotBlank() && res.passportUrl.isBlank()) res.copy(passportUrl = barcodeUrl) else res
            }
        } else {
            ParsedLensResult(rawText = combinedText, passportUrl = barcodeUrl)
        }

        if (state.mode == LensMode.UPDATE_EXISTING) {
            val targetId = state.selectedCoffeeId
            val chosen = if (targetId != null) {
                allCoffees.value.find { it.coffee.id == targetId }
            } else null
            if (chosen != null) {
                parsed = applyCoffeeToParsedResult(chosen, parsed, overwriteIdentity = false)
            }
        }

        val failedMsg = state.side1.errorMessage ?: state.side2.errorMessage
        _lensState.update {
            it.copy(
                rawText = combinedText,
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
        val barcodeUrl = pages.firstOrNull { it.barcodeUrl.isNotBlank() }?.barcodeUrl.orEmpty()
        val offlineParsed = stateSnapshot.parsedResult
        val knownRoasters = knownRoasterNamesSnapshot()
        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())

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

        val job = viewModelScope.launch(Dispatchers.IO + lensExceptionHandler) {
            try {
                val geminiOverride = lensGeminiOverride
                val outcome = if (geminiOverride != null) {
                    geminiOverride.invoke(bitmaps, knownRoasters)
                } else {
                    CoffeeLensGeminiScanner.extractFromImages(bitmaps, knownRoasters)
                }
                if (gen1AtStart != side1Generation || gen2AtStart != side2Generation) return@launch

                when (outcome) {
                    is GeminiVisionOutcome.Success -> {
                        var merged = CoffeeLensParser.mergeGeminiAndOcr(
                            gemini = outcome.result,
                            ocr = offlineParsed,
                            rawText = combinedText,
                            barcodeUrl = barcodeUrl,
                            preferredRecipeOrder = preferredOrder
                        )
                        if (_lensState.value.mode == LensMode.UPDATE_EXISTING) {
                            val targetId = _lensState.value.selectedCoffeeId
                            val chosen = targetId?.let { id -> allCoffees.value.find { it.coffee.id == id } }
                            if (chosen != null) {
                                merged = applyCoffeeToParsedResult(chosen, merged, overwriteIdentity = false)
                            }
                        }
                        if (merged.originCountry.isNotBlank() && merged.originZone.isNotBlank()) {
                            repository.addCustomRegion(merged.originCountry, merged.originZone)
                        }
                        _lensState.update {
                            it.copy(
                                isGeminiRunning = false,
                                parsedResult = merged,
                                scanStatusMessage = "Scanned ${it.loadedSidesCount} photo(s) with Gemini Vision + OCR ✓",
                                scanErrorDetail = null
                            )
                        }
                    }
                    is GeminiVisionOutcome.Failure -> {
                        _lensState.update {
                            it.copy(
                                isGeminiRunning = false,
                                scanStatusMessage = if (offlineParsed.hasAnyDetectedData() || combinedText.isNotBlank()) {
                                    "Offline OCR applied (${outcome.errorMessage})"
                                } else null,
                                scanErrorDetail = if (!offlineParsed.hasAnyDetectedData() && combinedText.isBlank()) {
                                    "No text detected. ${outcome.errorMessage}"
                                } else null
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Gemini Vision job failed", t)
                if (gen1AtStart == side1Generation && gen2AtStart == side2Generation) {
                    _lensState.update {
                        it.copy(
                            isGeminiRunning = false,
                            scanStatusMessage = if (offlineParsed.hasAnyDetectedData() || combinedText.isNotBlank()) {
                                "Offline OCR applied (${t.localizedMessage ?: "AI unavailable"})"
                            } else null,
                            scanErrorDetail = if (!offlineParsed.hasAnyDetectedData() && combinedText.isBlank()) {
                                "No text detected. ${t.localizedMessage ?: "Scan error"}"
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
                rawText = "",
                parsedResult = ParsedLensResult(),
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
            // Queue both sides back-to-back without dropping Side 1 when Side 2 arrives
            activeGeminiJob?.cancel()
            activeOcrJob?.cancel()
            replaceSideBitmapSafely(LensSide.SIDE_1, null)
            replaceSideBitmapSafely(LensSide.SIDE_2, null)
            val g1 = ++side1Generation
            val g2 = ++side2Generation
            _lensState.update { cur ->
                cur.copy(
                    side1 = LensSideScanState(uri = capped[0], status = LensSideStatus.QUEUED),
                    side2 = LensSideScanState(uri = capped[1], status = LensSideStatus.QUEUED),
                    rawText = "",
                    parsedResult = ParsedLensResult(),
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
                rawText = "",
                parsedResult = ParsedLensResult(),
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
        _lensState.update { cur ->
            LensQueueState(mode = cur.mode, selectedCoffeeId = cur.selectedCoffeeId)
        }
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
        _lensState.update { cur ->
            LensQueueState(mode = cur.mode, selectedCoffeeId = cur.selectedCoffeeId)
        }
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
                try {
                    if (!bitmap.isRecycled) bitmap.recycle()
                } catch (_: Throwable) {}
            }
        } else {
            try {
                if (!bitmap.isRecycled) bitmap.recycle()
            } catch (_: Throwable) {}
        }
    }

    private fun safeRecycleDeferred(bitmap: Bitmap?) {
        safeRecycleAfterJob(bitmap, activeGeminiJob)
    }

    fun setLensMode(mode: LensMode) {
        _lensState.update { cur ->
            var nextResult = cur.parsedResult
            var nextSelectedId = cur.selectedCoffeeId
            if (mode == LensMode.UPDATE_EXISTING) {
                val chosen = (nextSelectedId?.let { id -> allCoffees.value.find { it.coffee.id == id } })
                    ?: allCoffees.value.firstOrNull()
                if (chosen != null) {
                    nextSelectedId = chosen.coffee.id
                    nextResult = applyCoffeeToParsedResult(
                        chosen,
                        cur.parsedResult,
                        overwriteIdentity = cur.parsedResult.name.isBlank() && cur.parsedResult.roaster.isBlank()
                    )
                }
            }
            cur.copy(mode = mode, selectedCoffeeId = nextSelectedId, parsedResult = nextResult)
        }
    }

    fun setSelectedLensCoffee(coffeeId: String) {
        _lensState.update { cur ->
            val chosen = allCoffees.value.find { it.coffee.id == coffeeId }
            val nextResult = if (chosen != null) {
                applyCoffeeToParsedResult(chosen, cur.parsedResult, overwriteIdentity = true)
            } else cur.parsedResult
            cur.copy(selectedCoffeeId = coffeeId, parsedResult = nextResult)
        }
    }

    fun updateLensRawText(rawText: String) {
        val parsed = parseLensText(rawText)
        _lensState.update { cur ->
            cur.copy(rawText = rawText, parsedResult = parsed, scanStatusMessage = null, scanErrorDetail = null)
        }
    }

    fun updateLensParsedResult(transform: (ParsedLensResult) -> ParsedLensResult) {
        _lensState.update { cur ->
            cur.copy(parsedResult = transform(cur.parsedResult))
        }
    }

    fun applyLiveCameraPage(page: OcrScanPage) {
        try {
            val knownRoasters = knownRoasterNamesSnapshot()
            val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())
            val parsed = CoffeeLensParser.parsePages(
                pages = listOf(page),
                knownRoasters = knownRoasters,
                existingCoffees = allCoffees.value,
                preferredRecipeOrder = preferredOrder,
                customModel = customLabelModel
            )
            _lensState.update { cur ->
                val preservedUrl = parsed.passportUrl.ifBlank {
                    CoffeeLensParser.normalizeValidHttpUrl(page.barcodeUrl)
                        .ifBlank { cur.parsedResult.passportUrl }
                }
                val nextParsed = if (preservedUrl != parsed.passportUrl) {
                    parsed.copy(passportUrl = preservedUrl)
                } else parsed
                cur.copy(rawText = page.text, parsedResult = nextParsed)
            }
        } catch (t: Throwable) {
            android.util.Log.w("CoffeeViewModel", "Live camera OCR page parse error", t)
        }
    }

    fun swapAmbiguousRecipeOrder() {
        _lensState.update { cur ->
            val alts = cur.parsedResult.recipeAlternatives
            if (alts.size <= 1) return@update cur
            val currentIdx = alts.indexOfFirst { it.orderLabel == cur.parsedResult.recipeAppliedOrder }
            val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % alts.size
            val chosen = alts[nextIdx]
            BrewRecipeOrderPrefs.savePreferredOrder(getApplication(), chosen.fieldsOrder)
            cur.copy(
                parsedResult = cur.parsedResult.copy(
                    dose = chosen.dose,
                    grindSetting = chosen.grind,
                    yieldMl = chosen.yieldMl,
                    time = chosen.time,
                    recipeAppliedOrder = chosen.orderLabel,
                    recipeNeedsCheck = true
                )
            )
        }
    }

    private fun applyCoffeeToParsedResult(
        cwr: CoffeeWithRecipes,
        current: ParsedLensResult,
        overwriteIdentity: Boolean
    ): ParsedLensResult {
        val c = cwr.coffee
        val r = cwr.recipes.firstOrNull()
        val country = c.displayCountry
        val zone = c.displayZone
        val alt = if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude
        val fullOrigin = if (country.isNotBlank() && zone.isNotBlank()) {
            "$country · $zone"
        } else {
            country.ifBlank { zone }.ifBlank { c.displayOrigin }
        }
        return current.copy(
            roaster = if (overwriteIdentity) c.roaster.ifBlank { current.roaster } else current.roaster.ifBlank { c.roaster },
            name = if (overwriteIdentity) c.name.ifBlank { current.name } else current.name.ifBlank { c.name },
            originCountry = if (overwriteIdentity) country.ifBlank { current.originCountry } else current.originCountry.ifBlank { country },
            originZone = if (overwriteIdentity) zone.ifBlank { current.originZone } else current.originZone.ifBlank { zone },
            farm = if (overwriteIdentity) c.farm.ifBlank { current.farm } else current.farm.ifBlank { c.farm },
            altitude = if (overwriteIdentity) alt.ifBlank { current.altitude } else current.altitude.ifBlank { alt },
            origin = if (overwriteIdentity) fullOrigin.ifBlank { current.origin } else current.origin.ifBlank { fullOrigin },
            process = if (overwriteIdentity) c.process.ifBlank { current.process } else current.process.ifBlank { c.process },
            variety = if (overwriteIdentity) c.variety.ifBlank { current.variety } else current.variety.ifBlank { c.variety },
            notes = if (overwriteIdentity) c.notes.ifBlank { current.notes } else current.notes.ifBlank { c.notes },
            roastLevel = if (overwriteIdentity) c.roastLevel.ifBlank { current.roastLevel } else current.roastLevel.ifBlank { c.roastLevel },
            dose = current.dose.ifBlank { r?.dose.orEmpty() },
            yieldMl = current.yieldMl.ifBlank { r?.yieldMl.orEmpty() },
            time = current.time.ifBlank { r?.time.orEmpty() },
            grindSetting = current.grindSetting.ifBlank { r?.grindSetting.orEmpty() },
            waterTemp = current.waterTemp.ifBlank { r?.waterTemp.orEmpty() },
            grinder = current.grinder.ifBlank { r?.grinder.orEmpty() },
            grinderType = if (current.grinderType != "Original") current.grinderType else r?.grinderType.orEmpty().ifBlank { "Original" },
            grinderUpgrade = current.grinderUpgrade.ifBlank { r?.grinderUpgrade.orEmpty() },
            machine = current.machine.ifBlank { r?.machine.orEmpty() },
            roast = current.roast.ifBlank { r?.roast.orEmpty() },
            passportUrl = current.passportUrl.ifBlank { c.digitalPassportUrl }
        )
    }

    fun addCoffeeFromLens(result: ParsedLensResult) {
        rememberEquipmentUsed(result.grinder, result.machine)
        viewModelScope.launch(lensExceptionHandler) {
            try {
                _saveState.value = "saving…"
                val targetCoffeeId = repository.upsertCoffeeFromLens(result)
                val savedCustom = if (result.originCountry.isNotBlank() && result.originZone.isNotBlank()) {
                    repository.addCustomRegion(result.originCountry, result.originZone)
                } else null
                executeFirebaseSyncIfEnabled { uid ->
                    database.coffeeDao().getCoffeeById(targetCoffeeId)?.let { cwr ->
                        firestoreRepo?.saveCoffee(uid, cwr.coffee)
                        cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee, currentAuthorName) }
                    }
                    savedCustom?.let { firestoreRepo?.saveCustomRegion(uid, it) }
                }
                releaseLensCameraOnDismiss()
                _saveState.value = "saved"
                isLensOpen.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Error adding coffee from Lens", t)
                _saveState.value = "error"
            }
        }
    }

    fun updateCoffeeFromLens(coffeeId: String, result: ParsedLensResult) {
        rememberEquipmentUsed(result.grinder, result.machine)
        viewModelScope.launch(lensExceptionHandler) {
            try {
                _saveState.value = "saving…"
                val updatedCwr = repository.updateCoffeeFromLens(coffeeId, result)
                if (updatedCwr == null) {
                    _saveState.value = "error"
                    return@launch
                }
                val savedCustom = if (result.originCountry.isNotBlank() && result.originZone.isNotBlank()) {
                    repository.addCustomRegion(result.originCountry, result.originZone)
                } else null

                executeFirebaseSyncIfEnabled { uid ->
                    firestoreRepo?.saveCoffee(uid, updatedCwr.coffee)
                    updatedCwr.recipes.forEach { r ->
                        firestoreRepo?.saveRecipe(uid, r, updatedCwr.coffee, currentAuthorName)
                    }
                    savedCustom?.let { firestoreRepo?.saveCustomRegion(uid, it) }
                }

                releaseLensCameraOnDismiss()
                _saveState.value = "saved"
                isLensOpen.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Error updating coffee from Lens", t)
                _saveState.value = "error"
            }
        }
    }

    // Copy formatted text
    fun openCopyModal(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null) {
        copyModalText.value = repository.buildShareText(coffee, recipe)
    }

    fun setPublicRecipeSearchQuery(query: String) {
        _publicRecipeSearchQuery.value = query
    }

    fun toggleRecipePublicStatus(coffeeId: String, recipeId: String, isPublic: Boolean, authorName: String = "Coffee Barista") {
        viewModelScope.launch {
            _saveState.value = "saving…"
            synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipeId) }
            try {
                repository.setRecipePublicStatus(coffeeId, recipeId, isPublic)
                val targetRecipe = database.coffeeDao().getRecipeById(recipeId)
                val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                if (targetRecipe != null) {
                    cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) targetRecipe else r
                    }
                    executeFirebaseSyncIfEnabled { uid ->
                        if (coffee != null) {
                            firestoreRepo?.saveRecipe(uid, targetRecipe.copy(isPublic = isPublic), coffee, authorName)
                        }
                    }
                }
                _saveState.value = "saved"
            } finally {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun importCommunityRecipe(publicRecipe: com.example.data.model.PublicRecipe) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val newCoffeeId = repository.importPublicRecipe(publicRecipe)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee) }
                }
            }
            _saveState.value = "saved"
            isCommunityRecipesOpen.value = false
        }
    }

    fun toggleStarPublicRecipe(recipe: com.example.data.model.PublicRecipe) {
        val uid = activeUserId ?: return
        val repo = firestoreRepo ?: return

        val prevStarred = _starredPublicRecipeIds.value
        val prevRecipes = _publicRecipes.value
        val wasStarred = recipe.id in prevStarred

        // Optimistic update
        _starredPublicRecipeIds.value = if (wasStarred) prevStarred - recipe.id else prevStarred + recipe.id
        _publicRecipes.value = prevRecipes.map { item ->
            if (item.id == recipe.id) {
                val nextCount = if (wasStarred) (item.starCount - 1).coerceAtLeast(0) else item.starCount + 1
                item.copy(starCount = nextCount)
            } else {
                item
            }
        }

        viewModelScope.launch {
            try {
                val nowStarred = repo.toggleStarPublicRecipe(recipe.id, uid)
                val currentSet = _starredPublicRecipeIds.value
                _starredPublicRecipeIds.value = if (nowStarred) currentSet + recipe.id else currentSet - recipe.id
            } catch (_: Exception) {
                // Revert optimistic change on failure
                _starredPublicRecipeIds.value = prevStarred
                _publicRecipes.value = prevRecipes
            }
        }
    }

    fun deletePublicCommunityRecipe(recipe: com.example.data.model.PublicRecipe) {
        val uid = activeUserId ?: return
        if (recipe.authorId != uid) return
        val repo = firestoreRepo ?: return

        val prevRecipes = _publicRecipes.value
        _publicRecipes.value = prevRecipes.filterNot { it.id == recipe.id }

        viewModelScope.launch {
            _saveState.value = "saving…"
            val deleted = repo.deletePublicRecipe(recipe.id)
            if (deleted) {
                val localRecipe = database.coffeeDao().getRecipeById(recipe.id)
                if (localRecipe != null) {
                    repository.setRecipePublicStatus(localRecipe.coffeeId, localRecipe.id, false)
                    val coffee = database.coffeeDao().getCoffeeById(localRecipe.coffeeId)?.coffee
                    if (coffee != null) {
                        repo.saveRecipe(uid, localRecipe.copy(isPublic = false), coffee, currentAuthorName)
                    }
                }
                _saveState.value = "saved"
            } else {
                _publicRecipes.value = prevRecipes
                _saveState.value = "error"
            }
        }
    }

    private suspend fun checkForDuplicateRecipesOnce() {
        if (prefs.getBoolean("duplicate_recipe_cleanup_prompted_v1", false)) return
        val groups = repository.findDuplicateRecipeGroups()
        if (groups.isNotEmpty()) {
            _duplicateRecipeGroupsToConfirm.value = groups
        }
    }

    fun confirmDeleteDuplicateRecipes() {
        val groups = _duplicateRecipeGroupsToConfirm.value
        prefs.edit().putBoolean("duplicate_recipe_cleanup_prompted_v1", true).apply()
        _duplicateRecipeGroupsToConfirm.value = emptyList()
        if (groups.isEmpty()) return

        val idsToDelete = groups.flatMap { g -> g.duplicates.map { it.id } }
        viewModelScope.launch {
            repository.deleteDuplicateRecipesByIds(idsToDelete)
            executeFirebaseSyncIfEnabled { uid ->
                idsToDelete.forEach { recId ->
                    firestoreRepo?.deleteRecipe(uid, recId)
                }
            }
        }
    }

    fun dismissDuplicateCleanup() {
        prefs.edit().putBoolean("duplicate_recipe_cleanup_prompted_v1", true).apply()
        _duplicateRecipeGroupsToConfirm.value = emptyList()
    }

    // --- Dedicated Brew & Extraction Stopwatch ---

    private fun currentStageStopwatchMs(state: BrewStopwatchState = _stopwatchState.value): Long {
        return if (state.isRunning && !state.isWaitingBetweenPours && stageAnchorNano > 0L) {
            stageAccumulatedMs + ((System.nanoTime() - stageAnchorNano) / 1_000_000L).coerceAtLeast(0L)
        } else {
            val idx = state.activePourIndex.coerceIn(0, (state.preparedPours.size - 1).coerceAtLeast(0))
            stageAccumulatedMs.coerceAtLeast(state.preparedPours.getOrNull(idx)?.elapsedMs ?: 0L)
        }
    }

    private fun currentWaitElapsedMs(state: BrewStopwatchState = _stopwatchState.value, nowNano: Long = System.nanoTime()): Long {
        if (!state.isWaitingBetweenPours) return 0L
        return if (state.isRunning && waitAnchorNano > 0L) {
            waitAccumulatedMs + ((nowNano - waitAnchorNano) / 1_000_000L).coerceAtLeast(0L)
        } else {
            waitAccumulatedMs
        }
    }

    private fun currentElapsedStopwatchMs(): Long {
        val current = _stopwatchState.value
        val nowNano = System.nanoTime()
        return if (!current.brewType.isEspresso) {
            if (current.isWaitingBetweenPours) {
                val fromIdx = (current.waitFromPourIndex ?: current.activePourIndex)
                    .coerceIn(0, (current.preparedPours.size - 1).coerceAtLeast(0))
                val waitMs = currentWaitElapsedMs(current, nowNano)
                    .coerceAtMost(current.waitTargetMs.coerceAtLeast(0L))
                current.preparedPours.mapIndexed { i, stage ->
                    val w = if (i == fromIdx) waitMs else stage.waitElapsedMs
                    stage.elapsedMs + w
                }.sum()
            } else {
                val idx = current.activePourIndex.coerceIn(0, (current.preparedPours.size - 1).coerceAtLeast(0))
                val stageMs = currentStageStopwatchMs(current)
                current.preparedPours.mapIndexed { i, stage ->
                    val p = if (i == idx) stageMs else stage.elapsedMs
                    p + stage.waitElapsedMs
                }.sum()
            }
        } else if (current.isRunning && stopwatchAnchorNano > 0L) {
            stopwatchAccumulatedMs + ((nowNano - stopwatchAnchorNano) / 1_000_000L).coerceAtLeast(0L)
        } else {
            stopwatchAccumulatedMs.coerceAtLeast(current.elapsedMs)
        }
    }

    private fun stepStopwatchTick(nowNano: Long) {
        _stopwatchState.update { st ->
            if (!st.isRunning) return@update st
            if (!st.brewType.isEspresso) {
                if (st.isWaitingBetweenPours) {
                    val waitElapsed = waitAccumulatedMs + ((nowNano - waitAnchorNano) / 1_000_000L).coerceAtLeast(0L)
                    val fromIdx = (st.waitFromPourIndex ?: st.activePourIndex)
                        .coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                    val nextIdx = (st.waitNextPourIndex ?: (fromIdx + 1))
                        .coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                    val targetMs = st.waitTargetMs.coerceAtLeast(0L)
                    if (waitElapsed < targetMs) {
                        val remaining = (targetMs - waitElapsed).coerceAtLeast(0L)
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            if (i == fromIdx) stage.copy(waitElapsedMs = waitElapsed) else stage
                        }
                        val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(
                            preparedPours = updatedPours,
                            waitRemainingMs = remaining,
                            elapsedMs = totalMs
                        )
                    } else {
                        val overshoot = (waitElapsed - targetMs).coerceAtLeast(0L)
                        val baseNextMs = st.preparedPours.getOrNull(nextIdx)?.elapsedMs ?: 0L
                        stageAccumulatedMs = baseNextMs + overshoot
                        stageAnchorNano = nowNano
                        waitAccumulatedMs = 0L
                        waitAnchorNano = 0L
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            when (i) {
                                fromIdx -> stage.copy(waitElapsedMs = targetMs)
                                nextIdx -> stage.copy(elapsedMs = stageAccumulatedMs)
                                else -> stage
                            }
                        }
                        val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(
                            preparedPours = updatedPours,
                            activePourIndex = nextIdx,
                            isWaitingBetweenPours = false,
                            waitRemainingMs = 0L,
                            waitTargetMs = 0L,
                            waitFromPourIndex = null,
                            waitNextPourIndex = null,
                            elapsedMs = totalMs
                        )
                    }
                } else {
                    val idx = st.activePourIndex.coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                    val stageMs = stageAccumulatedMs + ((nowNano - stageAnchorNano) / 1_000_000L).coerceAtLeast(0L)
                    val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                        if (i == idx) stage.copy(elapsedMs = stageMs) else stage
                    }
                    val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                    st.copy(preparedPours = updatedPours, elapsedMs = totalMs)
                }
            } else {
                val live = stopwatchAccumulatedMs + ((nowNano - stopwatchAnchorNano) / 1_000_000L).coerceAtLeast(0L)
                st.copy(elapsedMs = live)
            }
        }
    }

    private fun launchStopwatchTicker() {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = viewModelScope.launch {
            while (true) {
                val nowNano = System.nanoTime()
                if (!_stopwatchState.value.isRunning) return@launch
                stepStopwatchTick(nowNano)
                kotlinx.coroutines.delay(50L)
            }
        }
    }

    fun setStopwatchBrewType(brewType: StopwatchBrewType) {
        val nextMode = if (brewType.isEspresso) BrewStopwatchMode.ESPRESSO else BrewStopwatchMode.POUR_OVER
        val wasRunning = _stopwatchState.value.isRunning
        if (wasRunning && _stopwatchState.value.mode != nextMode) {
            toggleStopwatchRunning()
        }
        _stopwatchState.update { state ->
            if (state.brewType == brewType) state
            else {
                val nextDose = when {
                    brewType.isEspresso && state.doseGrams == "15" -> "18"
                    !brewType.isEspresso && state.doseGrams == "18" -> "15"
                    else -> state.doseGrams
                }
                val hasElapsed = state.elapsedMs > 0L || state.preparedPours.any { it.elapsedMs > 0L || it.waitElapsedMs > 0L || it.isCompleted }
                val updatedPourCount = if (!brewType.isEspresso && !hasElapsed && state.pourCount == state.brewType.defaultPourCount) {
                    brewType.defaultPourCount
                } else state.pourCount
                val updatedPours = if (updatedPourCount != state.pourCount) {
                    defaultPreparedPourStages(updatedPourCount, state.preparedPours)
                } else state.preparedPours
                val summedWater = updatedPours.sumOf {
                    it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
                }
                state.copy(
                    mode = nextMode,
                    brewType = brewType,
                    pourCount = updatedPourCount,
                    preparedPours = updatedPours,
                    activePourIndex = state.activePourIndex.coerceIn(0, (updatedPours.size - 1).coerceAtLeast(0)),
                    doseGrams = nextDose,
                    targetWaterGrams = if (!brewType.isEspresso) summedWater.toString() else state.targetWaterGrams
                )
            }
        }
    }

    fun setStopwatchMode(mode: BrewStopwatchMode) {
        val currentType = _stopwatchState.value.brewType
        val targetType = when {
            mode == BrewStopwatchMode.ESPRESSO -> StopwatchBrewType.ESPRESSO
            currentType.isEspresso -> StopwatchBrewType.V60
            else -> currentType
        }
        setStopwatchBrewType(targetType)
    }

    fun setPourCount(count: Int) {
        val clamped = count.coerceIn(1, 5)
        _stopwatchState.update { state ->
            val updatedPours = defaultPreparedPourStages(clamped, state.preparedPours)
            val newIdx = state.activePourIndex.coerceIn(0, updatedPours.size - 1)
            val newSum = updatedPours.sumOf {
                it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
            }
            val totalMs = if (!state.brewType.isEspresso) updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs } else state.elapsedMs
            val cancelWait = state.isWaitingBetweenPours && (state.waitNextPourIndex ?: Int.MAX_VALUE) >= updatedPours.size
            if (cancelWait) {
                waitAccumulatedMs = 0L
                waitAnchorNano = 0L
            }
            if (!state.isWaitingBetweenPours || cancelWait) {
                stageAccumulatedMs = updatedPours.getOrNull(newIdx)?.elapsedMs ?: 0L
            }
            state.copy(
                pourCount = clamped,
                preparedPours = updatedPours,
                activePourIndex = newIdx,
                isWaitingBetweenPours = if (cancelWait) false else state.isWaitingBetweenPours,
                waitRemainingMs = if (cancelWait) 0L else state.waitRemainingMs,
                waitTargetMs = if (cancelWait) 0L else state.waitTargetMs,
                waitFromPourIndex = if (cancelWait) null else state.waitFromPourIndex,
                waitNextPourIndex = if (cancelWait) null else state.waitNextPourIndex,
                targetWaterGrams = newSum.toString(),
                elapsedMs = totalMs
            )
        }
    }

    fun updatePreparedPourSnapCount(stepNumber: Int, snapCount: Int) {
        val clamped = snapCount.coerceIn(0, 6)
        _stopwatchState.update { state ->
            val updatedPours = state.preparedPours.map { stage ->
                if (stage.stepNumber == stepNumber) stage.copy(snapCount = clamped) else stage
            }
            state.copy(preparedPours = updatedPours)
        }
    }

    fun updatePreparedPourWaitSec(stepNumber: Int, waitSec: Int) {
        val clamped = waitSec.coerceIn(0, 600)
        _stopwatchState.update { state ->
            val updatedPours = state.preparedPours.map { stage ->
                if (stage.stepNumber == stepNumber) stage.copy(waitSec = clamped) else stage
            }
            state.copy(preparedPours = updatedPours)
        }
    }

    fun updatePreparedPourWaterMl(stepNumber: Int, waterMl: String) {
        _stopwatchState.update { state ->
            val updatedPours = state.preparedPours.map { stage ->
                if (stage.stepNumber == stepNumber) stage.copy(targetWaterMl = waterMl) else stage
            }
            val newSum = updatedPours.sumOf {
                it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
            }
            state.copy(
                preparedPours = updatedPours,
                targetWaterGrams = newSum.toString()
            )
        }
    }

    fun toggleStopwatchRunning() {
        val state = _stopwatchState.value
        val now = System.nanoTime()
        if (state.isRunning) {
            stopwatchTickerJob?.cancel()
            stopwatchTickerJob = null
            if (!state.brewType.isEspresso) {
                if (state.isWaitingBetweenPours) {
                    val capturedWait = currentWaitElapsedMs(state, now).coerceAtMost(state.waitTargetMs.coerceAtLeast(0L))
                    waitAccumulatedMs = capturedWait
                    waitAnchorNano = 0L
                    _stopwatchState.update { st ->
                        val fromIdx = (st.waitFromPourIndex ?: st.activePourIndex)
                            .coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            if (i == fromIdx) stage.copy(waitElapsedMs = capturedWait) else stage
                        }
                        val remaining = (st.waitTargetMs - capturedWait).coerceAtLeast(0L)
                        val total = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(
                            isRunning = false,
                            preparedPours = updatedPours,
                            waitRemainingMs = remaining,
                            elapsedMs = total
                        )
                    }
                } else {
                    val capturedStage = currentStageStopwatchMs(state)
                    stageAccumulatedMs = capturedStage
                    stageAnchorNano = 0L
                    _stopwatchState.update { st ->
                        val idx = st.activePourIndex.coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            if (i == idx) stage.copy(elapsedMs = capturedStage) else stage
                        }
                        val total = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(isRunning = false, preparedPours = updatedPours, elapsedMs = total)
                    }
                }
            } else {
                val captured = currentElapsedStopwatchMs()
                stopwatchAccumulatedMs = captured
                stopwatchAnchorNano = 0L
                _stopwatchState.update { it.copy(isRunning = false, elapsedMs = captured) }
            }
        } else {
            if (!state.brewType.isEspresso) {
                if (state.isWaitingBetweenPours) {
                    waitAnchorNano = now
                } else {
                    val idx = state.activePourIndex.coerceIn(0, (state.preparedPours.size - 1).coerceAtLeast(0))
                    stageAccumulatedMs = state.preparedPours.getOrNull(idx)?.elapsedMs ?: 0L
                    stageAnchorNano = now
                }
            } else {
                stopwatchAccumulatedMs = state.elapsedMs.coerceAtLeast(stopwatchAccumulatedMs)
                stopwatchAnchorNano = now
            }
            _stopwatchState.update { it.copy(isRunning = true) }
            launchStopwatchTicker()
        }
    }

    fun resetStopwatch() {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = null
        stopwatchAccumulatedMs = 0L
        stopwatchAnchorNano = 0L
        stageAccumulatedMs = 0L
        stageAnchorNano = 0L
        waitAccumulatedMs = 0L
        waitAnchorNano = 0L
        _stopwatchState.update { state ->
            val clearedPours = state.preparedPours.map {
                it.copy(elapsedMs = 0L, isCompleted = false, waitElapsedMs = 0L)
            }
            state.copy(
                isRunning = false,
                elapsedMs = 0L,
                preparedPours = clearedPours,
                activePourIndex = 0,
                isWaitingBetweenPours = false,
                waitRemainingMs = 0L,
                waitTargetMs = 0L,
                waitFromPourIndex = null,
                waitNextPourIndex = null,
                pourSplits = emptyList(),
                espressoFirstDripMs = null,
                espressoActualYieldGrams = "",
                brewActualYieldMl = ""
            )
        }
    }

    fun advancePourStage() {
        val state = _stopwatchState.value
        if (state.brewType.isEspresso || state.preparedPours.isEmpty()) return

        val nowNano = System.nanoTime()

        // If currently counting down a wait between pours, clicking Skip/Next starts the next pour immediately
        if (state.isWaitingBetweenPours) {
            val fromIdx = (state.waitFromPourIndex ?: state.activePourIndex).coerceIn(0, state.preparedPours.size - 1)
            val nextIdx = (state.waitNextPourIndex ?: (fromIdx + 1)).coerceIn(0, state.preparedPours.size - 1)
            val capturedWait = currentWaitElapsedMs(state, nowNano).coerceAtMost(state.waitTargetMs.coerceAtLeast(0L))
            waitAccumulatedMs = 0L
            waitAnchorNano = 0L
            _stopwatchState.update { st ->
                val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                    if (i == fromIdx) stage.copy(waitElapsedMs = capturedWait) else stage
                }
                stageAccumulatedMs = updatedPours[nextIdx].elapsedMs
                stageAnchorNano = nowNano
                st.copy(
                    isRunning = true,
                    preparedPours = updatedPours,
                    activePourIndex = nextIdx,
                    isWaitingBetweenPours = false,
                    waitRemainingMs = 0L,
                    waitTargetMs = 0L,
                    waitFromPourIndex = null,
                    waitNextPourIndex = null,
                    elapsedMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                )
            }
            launchStopwatchTicker()
            return
        }

        val currentIdx = state.activePourIndex.coerceIn(0, state.preparedPours.size - 1)
        val capturedStageMs = currentStageStopwatchMs(state)
        val hasNextStage = currentIdx + 1 < state.preparedPours.size
        val configuredWaitSec = if (hasNextStage) state.preparedPours[currentIdx].waitSec.coerceIn(0, 600) else 0

        _stopwatchState.update { st ->
            val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                if (i == currentIdx) {
                    stage.copy(elapsedMs = capturedStageMs, isCompleted = true)
                } else {
                    stage
                }
            }
            var cumulativeMs = 0L
            val rebuiltSplits = updatedPours.filter { it.isCompleted }.map { stage ->
                cumulativeMs += stage.elapsedMs
                PourOverSplit(
                    stepNumber = stage.stepNumber,
                    elapsedMs = cumulativeMs,
                    stageDurationMs = stage.elapsedMs,
                    pourGrams = stage.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()
                )
            }
            val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }

            if (hasNextStage && configuredWaitSec > 0) {
                val nextIdx = currentIdx + 1
                val waitTarget = configuredWaitSec * 1000L
                stageAccumulatedMs = 0L
                stageAnchorNano = 0L
                waitAccumulatedMs = 0L
                waitAnchorNano = nowNano
                st.copy(
                    isRunning = true,
                    preparedPours = updatedPours,
                    isWaitingBetweenPours = true,
                    waitRemainingMs = waitTarget,
                    waitTargetMs = waitTarget,
                    waitFromPourIndex = currentIdx,
                    waitNextPourIndex = nextIdx,
                    pourSplits = rebuiltSplits,
                    elapsedMs = totalMs
                )
            } else if (hasNextStage) {
                val nextIdx = currentIdx + 1
                stageAccumulatedMs = updatedPours[nextIdx].elapsedMs
                stageAnchorNano = nowNano
                waitAccumulatedMs = 0L
                waitAnchorNano = 0L
                st.copy(
                    isRunning = true,
                    preparedPours = updatedPours,
                    activePourIndex = nextIdx,
                    isWaitingBetweenPours = false,
                    waitRemainingMs = 0L,
                    waitTargetMs = 0L,
                    waitFromPourIndex = null,
                    waitNextPourIndex = null,
                    pourSplits = rebuiltSplits,
                    elapsedMs = totalMs
                )
            } else {
                stopwatchTickerJob?.cancel()
                stopwatchTickerJob = null
                stageAccumulatedMs = capturedStageMs
                stageAnchorNano = 0L
                waitAccumulatedMs = 0L
                waitAnchorNano = 0L
                st.copy(
                    isRunning = false,
                    preparedPours = updatedPours,
                    activePourIndex = currentIdx,
                    isWaitingBetweenPours = false,
                    waitRemainingMs = 0L,
                    waitTargetMs = 0L,
                    waitFromPourIndex = null,
                    waitNextPourIndex = null,
                    pourSplits = rebuiltSplits,
                    elapsedMs = totalMs
                )
            }
        }

        if (hasNextStage) {
            launchStopwatchTicker()
        }
    }

    fun selectActivePourStage(index: Int) {
        val state = _stopwatchState.value
        if (state.brewType.isEspresso || index !in state.preparedPours.indices) return
        if (!state.isWaitingBetweenPours && index == state.activePourIndex) return
        val nowNano = System.nanoTime()
        val capturedStage = currentStageStopwatchMs(state)
        val capturedWait = currentWaitElapsedMs(state, nowNano).coerceAtMost(state.waitTargetMs.coerceAtLeast(0L))
        waitAccumulatedMs = 0L
        waitAnchorNano = 0L
        _stopwatchState.update { st ->
            val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                when {
                    st.isWaitingBetweenPours && i == (st.waitFromPourIndex ?: st.activePourIndex) ->
                        stage.copy(waitElapsedMs = capturedWait)
                    !st.isWaitingBetweenPours && i == st.activePourIndex ->
                        stage.copy(elapsedMs = capturedStage)
                    else -> stage
                }
            }
            stageAccumulatedMs = updatedPours[index].elapsedMs
            stageAnchorNano = if (st.isRunning) nowNano else 0L
            st.copy(
                preparedPours = updatedPours,
                activePourIndex = index,
                isWaitingBetweenPours = false,
                waitRemainingMs = 0L,
                waitTargetMs = 0L,
                waitFromPourIndex = null,
                waitNextPourIndex = null,
                elapsedMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
            )
        }
    }

    fun logPourSplit() {
        advancePourStage()
    }

    fun removePourSplit(stepNumber: Int) {
        _stopwatchState.update { state ->
            val updatedPours = state.preparedPours.map { stage ->
                if (stage.stepNumber == stepNumber) {
                    stage.copy(elapsedMs = 0L, isCompleted = false, waitElapsedMs = 0L)
                } else {
                    stage
                }
            }
            var cumulativeMs = 0L
            val rebuiltSplits = updatedPours.filter { it.isCompleted }.map { stage ->
                cumulativeMs += stage.elapsedMs
                PourOverSplit(
                    stepNumber = stage.stepNumber,
                    elapsedMs = cumulativeMs,
                    stageDurationMs = stage.elapsedMs,
                    pourGrams = stage.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()
                )
            }
            val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
            if (state.activePourIndex == stepNumber - 1) {
                stageAccumulatedMs = 0L
            }
            state.copy(
                preparedPours = updatedPours,
                pourSplits = rebuiltSplits,
                elapsedMs = totalMs
            )
        }
    }

    fun markEspressoFirstDrip() {
        val elapsed = currentElapsedStopwatchMs()
        _stopwatchState.update { it.copy(elapsedMs = elapsed, espressoFirstDripMs = elapsed) }
    }

    fun resolveActiveGrinderName(state: BrewStopwatchState = _stopwatchState.value): String {
        return GrindTimeLearner.resolveGrinderName(state.activeGrinder, _equipmentState.value.preferredGrinder)
    }

    fun getActiveLearnedProfile(state: BrewStopwatchState = _stopwatchState.value): LearnedGrinderProfile? {
        val key = GrindTimeLearner.resolveGrinderKey(state.activeGrinder, _equipmentState.value.preferredGrinder)
        return learnedGrinderProfiles.value[key]
    }

    fun updateStopwatchShotContext(grinder: String, coffeeKey: String, coffeeName: String) {
        _stopwatchState.update { st ->
            if (st.activeGrinder == grinder && st.activeCoffeeKey == coffeeKey && st.activeCoffeeName == coffeeName) {
                st
            } else {
                st.copy(
                    activeGrinder = grinder.trim(),
                    activeCoffeeKey = coffeeKey.trim(),
                    activeCoffeeName = coffeeName.trim()
                )
            }
        }
    }

    fun applySuggestedGrind(suggestedGrind: Double) {
        val formatted = GrindTimeLearner.formatCompactDecimal(suggestedGrind, 2)
        _stopwatchState.update { it.copy(espressoGrindSize = formatted) }
    }

    fun resetGrinderLearning(grinderName: String) {
        val key = GrindTimeLearner.resolveGrinderKey(grinderName, _equipmentState.value.preferredGrinder)
        viewModelScope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                database.grinderLearningDao().deleteByKey(key)
            }
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteGrinderProfile(uid, key)
            }
        }
    }

    fun recordEspressoShot() {
        val elapsed = currentElapsedStopwatchMs()
        if (elapsed <= 0L) return
        if (_stopwatchState.value.isRunning) {
            toggleStopwatchRunning()
        }
        val stateSnapshot = _stopwatchState.value
        val targetYield = stateSnapshot.espressoYieldGrams.trim()
        val actualYield = stateSnapshot.espressoActualYieldGrams.trim()
        val effectiveYield = actualYield.ifBlank { targetYield }
        val dose = stateSnapshot.doseGrams.trim()
        val grind = stateSnapshot.espressoGrindSize.trim()
        val ratio = CoffeeMatchingUtils.formatBrewRatio(dose, effectiveYield).orEmpty()
        val now = System.currentTimeMillis()
        val nextNumber = (stateSnapshot.espressoShots.maxOfOrNull { it.shotNumber } ?: 0) + 1
        val targetTime = stateSnapshot.espressoTargetTimeSec.trim()
        val ppm = WaterPpmHelper.normalizeForStorage(stateSnapshot.waterPpm)
        val defaultGrinder = _equipmentState.value.preferredGrinder
        val resolvedGrinder = GrindTimeLearner.resolveGrinderName(stateSnapshot.activeGrinder, defaultGrinder)
        val shotCoffeeKey = stateSnapshot.activeCoffeeKey.trim()
        val shotCoffeeName = stateSnapshot.activeCoffeeName.trim()
        val shotCoffeeOrigin = stateSnapshot.espressoOrigin.trim()

        val immediateRecord = EspressoShotRecord(
            shotNumber = nextNumber,
            totalMs = elapsed,
            firstDripMs = stateSnapshot.espressoFirstDripMs,
            doseGrams = dose,
            yieldGrams = effectiveYield,
            grindSize = grind,
            targetYieldGrams = targetYield,
            ratio = ratio,
            targetTimeSec = targetTime,
            waterPpm = ppm,
            grinder = resolvedGrinder,
            coffeeKey = shotCoffeeKey,
            coffeeName = shotCoffeeName,
            coffeeOrigin = shotCoffeeOrigin,
            timestamp = now
        )
        _stopwatchState.update { state ->
            val updatedList = (listOf(immediateRecord) + state.espressoShots)
                .take(EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT)
            state.copy(elapsedMs = elapsed, espressoShots = updatedList)
        }

        // Persist shot to local Room table & update private learned grinder profile (never touches recipe notes or Community)
        val genAtCapture = shotHistoryResetGen.get()
        viewModelScope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                if (shotHistoryResetGen.get() != genAtCapture) return@withLock
                shotHistoryRepository.recordShot(
                    EspressoShotHistoryEntity(
                        shotNumber = nextNumber,
                        totalMs = elapsed,
                        firstDripMs = stateSnapshot.espressoFirstDripMs,
                        doseGrams = dose,
                        targetYieldGrams = targetYield,
                        actualYieldGrams = actualYield,
                        grindSize = grind,
                        ratio = ratio,
                        targetTimeSec = targetTime,
                        waterPpm = ppm,
                        grinder = resolvedGrinder,
                        coffeeKey = shotCoffeeKey,
                        coffeeName = shotCoffeeName,
                        coffeeOrigin = shotCoffeeOrigin,
                        timestamp = now
                    ),
                    maxCount = EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT
                )

                val recentEntities = shotHistoryRepository.getRecentShots().reversed()
                val learnerShots = recentEntities.map { ent ->
                    LearnerShot(
                        grindSetting = GrindTimeLearner.parseNumber(ent.grindSize),
                        timeSec = ent.totalMs / 1000.0,
                        doseGrams = GrindTimeLearner.parseNumber(ent.doseGrams),
                        yieldGrams = GrindTimeLearner.parseNumber(ent.yieldGrams.ifBlank { ent.targetYieldGrams }),
                        targetTimeSec = GrindTimeLearner.parseNumber(ent.targetTimeSec),
                        timestamp = ent.timestamp,
                        coffeeKey = ent.coffeeKey,
                        grinder = ent.grinder
                    )
                }
                val grinderKey = GrindTimeLearner.normalizeKey(resolvedGrinder)
                val existing = database.grinderLearningDao().getByKey(grinderKey)?.toDomain()
                val updatedProfile = GrindTimeLearner.learnFromHistory(
                    existingProfile = existing,
                    historyShots = learnerShots,
                    defaultGrinder = defaultGrinder,
                    targetCoffeeKey = shotCoffeeKey,
                    targetGrinder = resolvedGrinder,
                    nowMs = now
                )
                if (updatedProfile != null) {
                    val entity = updatedProfile.toEntity()
                    database.grinderLearningDao().upsert(entity)
                    executeFirebaseSyncIfEnabled { uid ->
                        firestoreRepo?.saveGrinderProfile(uid, entity)
                    }
                }
            }
        }
    }

    fun deleteEspressoShot(shotId: Long, fallbackShotNumber: Int = -1) {
        _stopwatchState.update { st ->
            st.copy(
                espressoShots = st.espressoShots.filterNot {
                    (shotId > 0L && it.id == shotId) || (shotId <= 0L && it.shotNumber == fallbackShotNumber)
                }
            )
        }
    }

    fun resetEspressoShots() {
        _stopwatchState.update { it.copy(espressoShots = emptyList()) }
    }

    fun deleteEspressoShotFromHistory(shotId: Long, fallbackShotNumber: Int = -1) {
        _stopwatchState.update { st ->
            st.copy(
                shotHistory = st.shotHistory.filterNot {
                    (shotId > 0L && it.id == shotId) || (shotId <= 0L && it.shotNumber == fallbackShotNumber)
                }
            )
        }
        val genAtCapture = shotHistoryResetGen.get()
        viewModelScope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                if (shotHistoryResetGen.get() != genAtCapture) return@withLock
                shotHistoryRepository.deleteShot(shotId, fallbackShotNumber)
            }
        }
    }

    fun clearEspressoShotHistory() {
        shotHistoryResetGen.incrementAndGet()
        _stopwatchState.update { it.copy(shotHistory = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                shotHistoryRepository.clearHistory()
                // Deleting history must NOT erase learned grinder slopes; promote current learned values as base.
                val profiles = database.grinderLearningDao().getAllList()
                if (profiles.isNotEmpty()) {
                    val promoted = profiles.map { GrindTimeLearner.promoteBaseOnHistoryCleared(it.toDomain()).toEntity() }
                    database.grinderLearningDao().upsertAll(promoted)
                }
            }
        }
    }

    fun loadStopwatchFromShotHistory(shot: EspressoShotRecord) {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = null
        val loadedTotalMs = shot.totalMs.coerceAtLeast(0L)
        stopwatchAccumulatedMs = loadedTotalMs
        stopwatchAnchorNano = 0L
        val targetYieldToFill = shot.yieldGrams.trim().ifBlank { shot.targetYieldGrams.trim() }
        val targetTimeToFill = shot.targetTimeSec.trim().ifBlank {
            ((loadedTotalMs + 500L) / 1000L).toInt().coerceAtLeast(1).toString()
        }
        _stopwatchState.update { st ->
            st.copy(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = loadedTotalMs,
                espressoFirstDripMs = shot.firstDripMs,
                doseGrams = shot.doseGrams.trim().ifBlank { st.doseGrams },
                espressoYieldGrams = targetYieldToFill.ifBlank { st.espressoYieldGrams },
                espressoActualYieldGrams = "",
                espressoGrindSize = shot.grindSize.trim(),
                espressoTargetTimeSec = targetTimeToFill,
                waterPpm = shot.waterPpm.trim(),
                activeGrinder = shot.grinder.ifBlank { st.activeGrinder },
                activeCoffeeKey = shot.coffeeKey.ifBlank { st.activeCoffeeKey },
                activeCoffeeName = shot.coffeeName.ifBlank { st.activeCoffeeName },
                espressoOrigin = shot.coffeeOrigin.trim()
            )
        }
    }

    fun updateStopwatchEspressoOrigin(value: String) {
        _stopwatchState.update { it.copy(espressoOrigin = value) }
    }

    fun updateStopwatchWaterPpm(value: String) {
        _stopwatchState.update { it.copy(waterPpm = WaterPpmHelper.sanitizeInput(value)) }
    }

    fun updateStopwatchDose(value: String) {
        _stopwatchState.update { it.copy(doseGrams = value) }
    }

    fun updateStopwatchBrewActualYieldMl(value: String) {
        _stopwatchState.update { it.copy(brewActualYieldMl = value) }
    }

    fun updateStopwatchTargetWater(value: String) {
        _stopwatchState.update { it.copy(targetWaterGrams = value) }
    }

    fun updateStopwatchNextPourGrams(value: String) {
        _stopwatchState.update { state ->
            val idx = state.activePourIndex.coerceIn(0, (state.preparedPours.size - 1).coerceAtLeast(0))
            val updatedPours = state.preparedPours.mapIndexed { i, stage ->
                if (i == idx) stage.copy(targetWaterMl = value) else stage
            }
            val sumMl = updatedPours.sumOf {
                it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
            }
            state.copy(
                nextPourGrams = value,
                preparedPours = updatedPours,
                targetWaterGrams = sumMl.toString()
            )
        }
    }

    fun updateStopwatchYieldGrams(value: String) {
        _stopwatchState.update { it.copy(espressoYieldGrams = value) }
    }

    fun updateStopwatchTargetTimeSec(value: String) {
        _stopwatchState.update { it.copy(espressoTargetTimeSec = value) }
    }

    fun updateStopwatchGrindSize(value: String) {
        _stopwatchState.update { it.copy(espressoGrindSize = value) }
    }

    fun updateStopwatchActualYieldGrams(value: String) {
        _stopwatchState.update { it.copy(espressoActualYieldGrams = value) }
    }

    internal fun setStopwatchElapsedForTest(elapsedMs: Long) {
        val safe = elapsedMs.coerceAtLeast(0L)
        val current = _stopwatchState.value
        if (!current.brewType.isEspresso) {
            val idx = current.activePourIndex.coerceIn(0, (current.preparedPours.size - 1).coerceAtLeast(0))
            stageAccumulatedMs = safe
            stageAnchorNano = System.nanoTime()
            _stopwatchState.update { st ->
                val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                    if (i == idx) stage.copy(elapsedMs = safe) else stage
                }
                st.copy(
                    preparedPours = updatedPours,
                    elapsedMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                )
            }
        } else {
            stopwatchAccumulatedMs = safe
            stopwatchAnchorNano = System.nanoTime()
            _stopwatchState.update { it.copy(elapsedMs = safe) }
        }
    }

    internal fun advanceStopwatchTimeForTest(deltaMs: Long) {
        val safeDelta = deltaMs.coerceAtLeast(0L)
        val nowNano = System.nanoTime()
        val st = _stopwatchState.value
        if (!st.isRunning) return
        if (!st.brewType.isEspresso && st.isWaitingBetweenPours) {
            waitAccumulatedMs += safeDelta
            waitAnchorNano = nowNano
        } else if (!st.brewType.isEspresso) {
            stageAccumulatedMs += safeDelta
            stageAnchorNano = nowNano
        } else {
            stopwatchAccumulatedMs += safeDelta
            stopwatchAnchorNano = nowNano
        }
        stepStopwatchTick(nowNano)
    }

    private fun toBrewPourStageRecords(state: BrewStopwatchState): List<BrewPourStageRecord> {
        val isSnap = state.brewType == StopwatchBrewType.SNAP
        return state.preparedPours.mapIndexed { idx, stage ->
            val sec = ((stage.elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(0)
            val betweenWaitSec = if (idx < state.preparedPours.lastIndex) {
                stage.waitSec.coerceIn(0, 600)
            } else 0
            BrewPourStageRecord(
                stepNumber = stage.stepNumber,
                label = stage.label,
                waterMl = stage.targetWaterMl.trim(),
                timeSec = sec,
                snaps = if (isSnap && stage.snapCount > 0) stage.snapCount.coerceIn(0, 6) else null,
                waitSec = betweenWaitSec
            )
        }
    }

    private fun buildRecipeEntityFromStopwatch(
        coffeeId: String,
        state: BrewStopwatchState,
        totalSec: Int,
        grinder: String,
        machine: String,
        waterTemp: String
    ): RecipeEntity {
        if (!state.brewType.isEspresso) {
            val stageRecords = toBrewPourStageRecords(state)
            val summedTimeSec = BrewRecipeCodec.sumPourTimeSeconds(stageRecords).let { if (it > 0) it else totalSec }
            val targetWaterStr = state.targetWaterSumMl.takeIf { it > 0 }?.toString()
                ?: state.targetWaterGrams.trim()
            val yieldOut = state.brewActualYieldMl.trim().ifBlank { targetWaterStr }
            return RecipeEntity(
                id = "r_${java.util.UUID.randomUUID()}",
                coffeeId = coffeeId,
                grinder = grinder.trim(),
                grinderType = "Original",
                grinderUpgrade = "",
                machine = machine.trim(),
                dose = state.doseGrams.trim(),
                yieldMl = yieldOut,
                time = "${summedTimeSec}s",
                grindSetting = "",
                waterTemp = waterTemp.trim(),
                roast = "Filter",
                notes = "", // Personal notes must NOT receive brew recipe breakdown
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = state.brewType.displayName,
                targetWaterMl = targetWaterStr,
                pourStagesJson = BrewRecipeCodec.encodePourStages(stageRecords),
                waterPpm = WaterPpmHelper.normalizeForStorage(state.waterPpm)
            )
        }

        val yieldOut = state.espressoActualYieldGrams.trim().ifBlank { state.espressoYieldGrams.trim() }
        val grind = state.espressoGrindSize.trim()
        return RecipeEntity(
            id = "r_${java.util.UUID.randomUUID()}",
            coffeeId = coffeeId,
            grinder = grinder.trim(),
            grinderType = "Original",
            grinderUpgrade = "",
            machine = machine.trim(),
            dose = state.doseGrams.trim(),
            yieldMl = yieldOut,
            time = "${totalSec}s",
            grindSetting = grind,
            waterTemp = waterTemp.trim(),
            roast = "Espresso",
            notes = "", // Never write session history or auto-summary into Personal notes
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = WaterPpmHelper.normalizeForStorage(state.waterPpm)
        )
    }

    fun applyStopwatchToRecipe(coffeeId: String, recipeId: String) {
        if (_isSavingStopwatch.value) return
        val stateSnapshot = _stopwatchState.value
        val elapsed = currentElapsedStopwatchMs()
        val totalSec = ((elapsed + 500L) / 1000L).toInt().coerceAtLeast(0)
        if (totalSec <= 0) return

        _isSavingStopwatch.value = true
        viewModelScope.launch {
            _saveState.value = "saving…"
            if (recipeId.isNotBlank()) {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipeId) }
            }
            try {
                if (!stateSnapshot.brewType.isEspresso) {
                    val stageRecords = toBrewPourStageRecords(stateSnapshot)
                    val summedTimeSec = BrewRecipeCodec.sumPourTimeSeconds(stageRecords).let { if (it > 0) it else totalSec }
                    val targetWaterStr = stateSnapshot.targetWaterSumMl.takeIf { it > 0 }?.toString()
                        ?: stateSnapshot.targetWaterGrams.trim()
                    val yieldOut = stateSnapshot.brewActualYieldMl.trim().ifBlank { targetWaterStr }
                    val pourJson = BrewRecipeCodec.encodePourStages(stageRecords)

                    val existing = recipeId.takeIf { it.isNotBlank() }?.let { database.coffeeDao().getRecipeById(it) }
                    if (existing != null) {
                        val normalizedPpm = WaterPpmHelper.normalizeForStorage(stateSnapshot.waterPpm)
                        val updatedBrew = existing.copy(
                            recipeType = RECIPE_TYPE_BREW,
                            brewMethod = stateSnapshot.brewType.displayName,
                            dose = stateSnapshot.doseGrams.trim().ifBlank { existing.dose },
                            targetWaterMl = targetWaterStr.ifBlank { existing.targetWaterMl },
                            yieldMl = yieldOut.ifBlank { existing.yieldMl },
                            time = "${summedTimeSec}s",
                            pourStagesJson = pourJson,
                            waterPpm = normalizedPpm.ifBlank { existing.waterPpm }
                            // notes (Personal Memo) intentionally left untouched
                        )
                        repository.updateRecipe(updatedBrew)
                        cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                            if (r.id == existing.id) updatedBrew else r
                        }
                        executeFirebaseSyncIfEnabled { uid ->
                            val coffee = database.coffeeDao().getCoffeeById(existing.coffeeId)?.coffee
                            firestoreRepo?.saveRecipe(uid, updatedBrew, coffee, currentAuthorName)
                        }
                        _stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage("Updated recipe (${summedTimeSec}s)", existing.coffeeId)
                        )
                    } else {
                        // Target coffee has no brew recipe yet -> add a new Brew recipe
                        val newBrewTemplate = buildRecipeEntityFromStopwatch(
                            coffeeId = coffeeId,
                            state = stateSnapshot,
                            totalSec = summedTimeSec,
                            grinder = "",
                            machine = "",
                            waterTemp = ""
                        )
                        val created = repository.createRecipe(coffeeId, newBrewTemplate)
                        executeFirebaseSyncIfEnabled { uid ->
                            val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                            firestoreRepo?.saveRecipe(uid, created, coffee, currentAuthorName)
                        }
                        _stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage("Added new Brew recipe (${summedTimeSec}s)", coffeeId)
                        )
                    }
                    _saveState.value = "saved"
                    return@launch
                }

                val formattedTime = "${totalSec}s"
                val existing = recipeId.takeIf { it.isNotBlank() }?.let { database.coffeeDao().getRecipeById(it) }
                if (existing != null) {
                    // Strictly update the existing recipe by its id (never insert), never touch notes
                    val yieldOut = stateSnapshot.espressoActualYieldGrams.trim().ifBlank { stateSnapshot.espressoYieldGrams.trim() }
                    val normalizedPpm = WaterPpmHelper.normalizeForStorage(stateSnapshot.waterPpm)
                    val updatedEspresso = existing.copy(
                        dose = stateSnapshot.doseGrams.trim().ifBlank { existing.dose },
                        yieldMl = yieldOut.ifBlank { existing.yieldMl },
                        time = formattedTime,
                        grindSetting = stateSnapshot.espressoGrindSize.trim().ifBlank { existing.grindSetting },
                        waterPpm = normalizedPpm.ifBlank { existing.waterPpm }
                    )
                    repository.updateRecipe(updatedEspresso)
                    cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) updatedEspresso else r
                    }
                    executeFirebaseSyncIfEnabled { uid ->
                        val coffee = database.coffeeDao().getCoffeeById(existing.coffeeId)?.coffee
                        firestoreRepo?.saveRecipe(uid, updatedEspresso, coffee, currentAuthorName)
                    }
                    _stopwatchFeedback.tryEmit(
                        StopwatchSaveFeedback.InfoMessage("Updated recipe (${totalSec}s)", existing.coffeeId)
                    )
                } else {
                    val newEspressoTemplate = buildRecipeEntityFromStopwatch(
                        coffeeId = coffeeId,
                        state = stateSnapshot,
                        totalSec = totalSec,
                        grinder = "",
                        machine = "",
                        waterTemp = ""
                    )
                    val created = repository.createRecipe(coffeeId, newEspressoTemplate)
                    executeFirebaseSyncIfEnabled { uid ->
                        val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                        firestoreRepo?.saveRecipe(uid, created, coffee, currentAuthorName)
                    }
                    _stopwatchFeedback.tryEmit(
                        StopwatchSaveFeedback.InfoMessage("Added new Espresso recipe (${totalSec}s)", coffeeId)
                    )
                }
                _saveState.value = "saved"
            } catch (_: Exception) {
                _saveState.value = "error"
                _stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage("Failed to save recipe"))
            } finally {
                if (recipeId.isNotBlank()) {
                    synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipeId) }
                }
                _isSavingStopwatch.value = false
            }
        }
    }

    fun saveStopwatchAsNewRecipe(
        coffeeId: String,
        grinder: String = "",
        machine: String = "",
        waterTemp: String = "",
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = "",
        matchedFromExistingPrompt: Boolean = false
    ) {
        if (_isSavingStopwatch.value) return
        val stateSnapshot = _stopwatchState.value
        val elapsed = currentElapsedStopwatchMs()
        val totalSec = ((elapsed + 500L) / 1000L).toInt().coerceAtLeast(0)
        if (totalSec <= 0) return
        rememberEquipmentUsed(grinder, machine)

        val template = buildRecipeEntityFromStopwatch(
            coffeeId = coffeeId,
            state = stateSnapshot,
            totalSec = totalSec,
            grinder = grinder,
            machine = machine,
            waterTemp = waterTemp
        )
        _isSavingStopwatch.value = true
        viewModelScope.launch {
            _saveState.value = "saving…"
            try {
                when (val outcome = repository.saveStopwatchRecipeToExistingCoffee(
                    coffeeId = coffeeId,
                    recipe = template,
                    originCountry = originCountry,
                    originZone = originZone,
                    process = process,
                    variety = variety
                )) {
                    is AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee -> {
                        executeFirebaseSyncIfEnabled { uid ->
                            if (outcome.coffeeAfter != outcome.coffeeBefore) {
                                firestoreRepo?.saveCoffee(uid, outcome.coffeeAfter)
                            }
                            firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, currentAuthorName)
                        }
                        if (matchedFromExistingPrompt) {
                            _stopwatchFeedback.tryEmit(
                                StopwatchSaveFeedback.AddedRecipeToExistingCoffee(
                                    coffeeId = outcome.coffeeAfter.id,
                                    addedRecipeId = outcome.addedRecipe.id,
                                    coffeeBefore = outcome.coffeeBefore
                                )
                            )
                        } else {
                            _stopwatchFeedback.tryEmit(
                                StopwatchSaveFeedback.AddedRecipeToExistingCoffee(
                                    message = "Added new ${totalSec}s recipe to ${outcome.coffeeAfter.name}",
                                    coffeeId = outcome.coffeeAfter.id,
                                    addedRecipeId = outcome.addedRecipe.id,
                                    coffeeBefore = outcome.coffeeBefore
                                )
                            )
                        }
                        _saveState.value = "saved"
                    }
                    is AtomicStopwatchSaveResult.DuplicateRecipeSkipped -> {
                        _stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage(
                                message = "Same recipe already saved",
                                coffeeId = outcome.coffee.id
                            )
                        )
                        _saveState.value = "saved"
                    }
                    else -> {
                        _saveState.value = "error"
                    }
                }
            } catch (_: Exception) {
                _saveState.value = "error"
                _stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage("Failed to save recipe"))
            } finally {
                _isSavingStopwatch.value = false
            }
        }
    }

    fun saveStopwatchAsNewCoffeeWithRecipe(
        roaster: String,
        coffeeName: String,
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = "",
        grinder: String = "",
        machine: String = "",
        waterTemp: String = ""
    ) {
        if (_isSavingStopwatch.value) return
        val cleanName = coffeeName.trim()
        if (cleanName.isBlank()) return
        val stateSnapshot = _stopwatchState.value
        val elapsed = currentElapsedStopwatchMs()
        val totalSec = ((elapsed + 500L) / 1000L).toInt().coerceAtLeast(0)
        if (totalSec <= 0) return
        rememberEquipmentUsed(grinder, machine)

        val template = buildRecipeEntityFromStopwatch(
            coffeeId = "",
            state = stateSnapshot,
            totalSec = totalSec,
            grinder = grinder,
            machine = machine,
            waterTemp = waterTemp
        )
        _isSavingStopwatch.value = true
        viewModelScope.launch {
            _saveState.value = "saving…"
            try {
                when (val outcome = repository.saveStopwatchCoffeeOrAddRecipe(
                    roaster = roaster,
                    name = cleanName,
                    originCountry = originCountry,
                    originZone = originZone,
                    process = process,
                    variety = variety,
                    recipe = template
                )) {
                    is AtomicStopwatchSaveResult.CreatedNewCoffee -> {
                        executeFirebaseSyncIfEnabled { uid ->
                            firestoreRepo?.saveCoffee(uid, outcome.coffee)
                            firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffee, currentAuthorName)
                            if (originCountry.isNotBlank() && originZone.isNotBlank()) {
                                repository.addCustomRegion(originCountry.trim(), originZone.trim())?.let { reg ->
                                    firestoreRepo?.saveCustomRegion(uid, reg)
                                }
                            }
                        }
                        _stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage(
                                message = "Saved ${outcome.coffee.name} with ${totalSec}s recipe",
                                coffeeId = outcome.coffee.id
                            )
                        )
                        _saveState.value = "saved"
                    }
                    is AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee -> {
                        executeFirebaseSyncIfEnabled { uid ->
                            if (outcome.coffeeAfter != outcome.coffeeBefore) {
                                firestoreRepo?.saveCoffee(uid, outcome.coffeeAfter)
                            }
                            firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, currentAuthorName)
                        }
                        _stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.AddedRecipeToExistingCoffee(
                                message = "Coffee already in your log: added a new recipe",
                                coffeeId = outcome.coffeeAfter.id,
                                addedRecipeId = outcome.addedRecipe.id,
                                coffeeBefore = outcome.coffeeBefore
                            )
                        )
                        _saveState.value = "saved"
                    }
                    is AtomicStopwatchSaveResult.DuplicateRecipeSkipped -> {
                        _stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage(
                                message = "Same recipe already saved",
                                coffeeId = outcome.coffee.id
                            )
                        )
                        _saveState.value = "saved"
                    }
                }
            } catch (_: Exception) {
                _saveState.value = "error"
                _stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage("Failed to save coffee"))
            } finally {
                _isSavingStopwatch.value = false
            }
        }
    }

    fun undoAddedStopwatchRecipe(addedRecipeId: String, coffeeBefore: CoffeeEntity) {
        viewModelScope.launch {
            repository.revertAddedStopwatchRecipe(addedRecipeId, coffeeBefore)
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteRecipe(uid, addedRecipeId)
                firestoreRepo?.saveCoffee(uid, coffeeBefore)
            }
        }
    }

    fun openCoffeeFromSnackbar(coffeeId: String) {
        _searchQuery.value = ""
        _selectedRoasterFilter.value = "All"
        _viewMode.value = ViewMode.CARDS
        _openCoffeeRequest.tryEmit(coffeeId)
    }

    // --- One-time Settings Cleanup Tools (Preview + Explicit Confirm) ---

    fun clearMergeDuplicatesStatus() {
        _mergeDuplicatesStatus.value = null
    }

    fun scanForDuplicateCoffeesPreview(
        onResult: ((groupsCount: Int, extraCopiesCount: Int) -> Unit)? = null,
        onEmpty: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val groups = repository.findDuplicateCoffeeGroups()
            val extraCopies = groups.sumOf { it.extras.size }
            if (groups.isEmpty()) {
                _duplicateCoffeeGroupsToConfirm.value = emptyList()
                _mergeDuplicatesStatus.value = "No duplicate coffees found to merge."
                onEmpty()
            } else {
                _duplicateCoffeeGroupsToConfirm.value = groups
                _mergeDuplicatesStatus.value =
                    "Found ${groups.size} duplicate group(s) ($extraCopies extra copy/ies). Review below to merge."
            }
            onResult?.invoke(groups.size, extraCopies)
        }
    }

    fun confirmMergeDuplicateCoffees() {
        val groups = _duplicateCoffeeGroupsToConfirm.value
        _duplicateCoffeeGroupsToConfirm.value = emptyList()
        if (groups.isEmpty()) return

        viewModelScope.launch {
            val results = repository.mergeDuplicateCoffeeGroups(groups)
            executeFirebaseSyncIfEnabled { uid ->
                results.forEach { res ->
                    res.updatedKeeper?.let { keeper ->
                        firestoreRepo?.saveCoffee(uid, keeper)
                        val latest = database.coffeeDao().getCoffeeById(keeper.id)
                        latest?.recipes?.forEach { r ->
                            firestoreRepo?.saveRecipe(uid, r, keeper, currentAuthorName)
                        }
                    }
                    res.deletedRecipeIds.forEach { rid -> firestoreRepo?.deleteRecipe(uid, rid) }
                    res.deletedCoffeeIds.forEach { cid -> firestoreRepo?.deleteCoffee(uid, cid) }
                }
            }
            val mergedCopies = results.sumOf { it.deletedCoffeeIds.size }
            val msg = "Merged $mergedCopies duplicate coffee record(s)."
            _mergeDuplicatesStatus.value = msg
            _stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage(msg)
            )
        }
    }

    fun dismissDuplicateCoffeeCleanup() {
        val hadPending = _duplicateCoffeeGroupsToConfirm.value.isNotEmpty()
        _duplicateCoffeeGroupsToConfirm.value = emptyList()
        if (hadPending) {
            _mergeDuplicatesStatus.value = "Merge canceled. No coffees were changed."
        }
    }

    fun scanForAutoGeneratedShotNotesPreview(onEmpty: () -> Unit = {}) {
        viewModelScope.launch {
            val candidates = repository.findRecipesWithAutoGeneratedShotNotes()
            if (candidates.isEmpty()) {
                _autoNoteCleanupToConfirm.value = emptyList()
                onEmpty()
            } else {
                _autoNoteCleanupToConfirm.value = candidates
            }
        }
    }

    fun confirmCleanAutoGeneratedShotNotes() {
        val candidates = _autoNoteCleanupToConfirm.value
        _autoNoteCleanupToConfirm.value = emptyList()
        if (candidates.isEmpty()) return

        viewModelScope.launch {
            val updatedCount = repository.cleanAutoGeneratedShotNotes(candidates)
            executeFirebaseSyncIfEnabled { uid ->
                candidates.forEach { item ->
                    val cwr = database.coffeeDao().getCoffeeById(item.coffeeId)
                    val rec = cwr?.recipes?.find { it.id == item.recipeId }
                    if (rec != null && cwr != null) {
                        firestoreRepo?.saveRecipe(uid, rec, cwr.coffee, currentAuthorName)
                    }
                }
            }
            _stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Removed auto-generated shot text from $updatedCount recipe(s)")
            )
        }
    }

    fun dismissAutoNotesCleanup() {
        _autoNoteCleanupToConfirm.value = emptyList()
    }

    // -------------------------------------------------------------------------
    // Gemini Knowledge Agent & Per-User Knowledge Room
    // -------------------------------------------------------------------------

    private val _activeAgentEmail = MutableStateFlow<String?>(null)
    val activeAgentEmail: StateFlow<String?> = _activeAgentEmail.asStateFlow()

    private var activeAgentUid: String = ""
    private var activeAgentDisplayName: String = ""

    private val _isScanningKnowledge = MutableStateFlow(false)
    val isScanningKnowledge: StateFlow<Boolean> = _isScanningKnowledge.asStateFlow()

    private val _knowledgeEntriesState = MutableStateFlow<List<com.example.data.local.entity.KnowledgeRoomEntryEntity>>(emptyList())
    private val _userTokenAccountState = MutableStateFlow<com.example.data.local.entity.UserTokenAccountEntity?>(null)
    val knowledgeRoomList: StateFlow<List<com.example.data.local.entity.KnowledgeRoomEntryEntity>> = _knowledgeEntriesState.asStateFlow()
    val userTokenAccount: StateFlow<com.example.data.local.entity.UserTokenAccountEntity?> = _userTokenAccountState.asStateFlow()

    private var knowledgeObserveJob: Job? = null
    private var tokenObserveJob: Job? = null

    private val _baristaMessages = MutableStateFlow<List<BaristaChatMessage>>(emptyList())
    val baristaMessages: StateFlow<List<BaristaChatMessage>> = _baristaMessages.asStateFlow()

    private val _baristaUiState = MutableStateFlow<BaristaChatUiState>(BaristaChatUiState.Idle)
    val baristaUiState: StateFlow<BaristaChatUiState> = _baristaUiState.asStateFlow()

    private val _baristaFocusedCoffeeId = MutableStateFlow<String?>(null)
    val baristaFocusedCoffeeId: StateFlow<String?> = _baristaFocusedCoffeeId.asStateFlow()

    private val _baristaUseGoogleSearch = MutableStateFlow(false)
    val baristaUseGoogleSearch: StateFlow<Boolean> = _baristaUseGoogleSearch.asStateFlow()

    private var baristaChatJob: Job? = null
    private var lastBaristaPrompt: String? = null
    private var lastBaristaBitmap: Bitmap? = null

    fun setActiveAgentUser(email: String?, uid: String?, displayName: String?) {
        val normEmail = AppKnowledgeSkillCatalog.normalizeEmail(email).takeIf { it.isNotBlank() }
        val prevEmail = _activeAgentEmail.value
        activeAgentUid = uid.orEmpty()
        activeAgentDisplayName = displayName.orEmpty()

        if (prevEmail == normEmail) {
            if (normEmail != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    knowledgeRoomRepository.ensureTokenAccount(normEmail, activeAgentUid, activeAgentDisplayName)
                }
            }
            return
        }

        _activeAgentEmail.value = normEmail
        knowledgeObserveJob?.cancel()
        tokenObserveJob?.cancel()
        baristaChatJob?.cancel()
        _baristaMessages.value = emptyList()
        _baristaUiState.value = BaristaChatUiState.Idle

        if (normEmail == null) {
            _knowledgeEntriesState.value = emptyList()
            _userTokenAccountState.value = null
            return
        }

        knowledgeObserveJob = viewModelScope.launch {
            knowledgeRoomRepository.observeEntries(normEmail).collect { entries ->
                _knowledgeEntriesState.value = entries
            }
        }
        tokenObserveJob = viewModelScope.launch {
            knowledgeRoomRepository.observeTokenAccount(normEmail).collect { account ->
                _userTokenAccountState.value = account
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val account = knowledgeRoomRepository.ensureTokenAccount(
                userEmail = normEmail,
                userUid = activeAgentUid,
                displayName = activeAgentDisplayName
            )
            if (account.lastScanAt == 0L || knowledgeRoomRepository.getEntriesForEmail(normEmail).isEmpty()) {
                performKnowledgeScan(normEmail)
            }
        }
    }

    fun scanAppKnowledgeNow() {
        val email = _activeAgentEmail.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            performKnowledgeScan(email)
        }
    }

    private suspend fun performKnowledgeScan(email: String): Int {
        _isScanningKnowledge.value = true
        return try {
            val coffees = allCoffees.value.ifEmpty {
                withContext(Dispatchers.IO) { database.coffeeDao().getAllCoffeesList() }
            }
            val roasters = allRoasters.value.ifEmpty {
                withContext(Dispatchers.IO) { database.roasterDao().getRoastersList() }
            }
            val regions = allCustomRegions.value.ifEmpty {
                withContext(Dispatchers.IO) { database.customRegionDao().getAllCustomRegions() }
            }
            knowledgeRoomRepository.scanAppIntoKnowledgeRoom(
                userEmail = email,
                userUid = activeAgentUid,
                displayName = activeAgentDisplayName,
                allCoffees = coffees,
                roasters = roasters,
                customRegions = regions,
                equipment = _equipmentState.value,
                stopwatch = _stopwatchState.value,
                learnedGrinders = learnedGrinderProfiles.value
            )
        } finally {
            _isScanningKnowledge.value = false
        }
    }

    fun addCustomLearnedNote(title: String, content: String) {
        val email = _activeAgentEmail.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            knowledgeRoomRepository.saveLearnedMemory(
                userEmail = email,
                title = title,
                content = content,
                tags = "user note custom skill"
            )
        }
    }

    fun deleteKnowledgeEntry(entryId: String) {
        val email = _activeAgentEmail.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            knowledgeRoomRepository.deleteEntry(email, entryId)
        }
    }

    fun setBaristaFocusedCoffee(coffeeId: String?) {
        _baristaFocusedCoffeeId.value = coffeeId
    }

    fun setBaristaUseGoogleSearch(enabled: Boolean) {
        _baristaUseGoogleSearch.value = enabled
    }

    fun clearBaristaChat() {
        baristaChatJob?.cancel()
        baristaChatJob = null
        lastBaristaPrompt = null
        lastBaristaBitmap = null
        _baristaMessages.value = emptyList()
        _baristaUiState.value = BaristaChatUiState.Idle
    }

    fun sendBaristaMessage(prompt: String, attachedImage: Bitmap? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank() && attachedImage == null) return

        val focusId = _baristaFocusedCoffeeId.value
        val focusCoffeeLabel = focusId?.let { id ->
            allCoffees.value.firstOrNull { it.coffee.id == id }?.let { cwr ->
                listOf(cwr.coffee.roaster, cwr.coffee.name).filter { it.isNotBlank() }.joinToString(" · ")
            }
        }

        val priorHistory = _baristaMessages.value
        val userMessage = BaristaChatMessage(
            role = BaristaChatRole.USER,
            text = trimmed,
            focusCoffeeLabel = focusCoffeeLabel?.takeIf { it.isNotBlank() },
            hasAttachedPhoto = attachedImage != null
        )
        _baristaMessages.value = priorHistory + userMessage
        lastBaristaPrompt = trimmed
        lastBaristaBitmap = attachedImage
        launchBaristaStream(priorHistory = priorHistory, prompt = trimmed, attachedImage = attachedImage)
    }

    fun retryLastBaristaMessage() {
        val prompt = lastBaristaPrompt ?: return
        val current = _baristaMessages.value
        val priorHistory = if (current.lastOrNull()?.role == BaristaChatRole.USER) {
            current.dropLast(1)
        } else {
            current
        }
        launchBaristaStream(priorHistory = priorHistory, prompt = prompt, attachedImage = lastBaristaBitmap)
    }

    private fun launchBaristaStream(
        priorHistory: List<BaristaChatMessage>,
        prompt: String,
        attachedImage: Bitmap?
    ) {
        baristaChatJob?.cancel()
        baristaChatJob = viewModelScope.launch {
            val email = _activeAgentEmail.value
            if (email.isNullOrBlank()) {
                _baristaUiState.value = BaristaChatUiState.Error(
                    "Please sign in with Google to access your Knowledge Room and personal Gemini token quota."
                )
                return@launch
            }

            _baristaUiState.value = BaristaChatUiState.Loading
            val hasQuota = withContext(Dispatchers.IO) {
                knowledgeRoomRepository.hasRemainingDailyTokens(email)
            }
            if (!hasQuota) {
                _baristaUiState.value = BaristaChatUiState.Error(
                    "Daily Gemini token quota reached for $email. Your tokens reset tomorrow."
                )
                return@launch
            }

            var currentEntries = withContext(Dispatchers.IO) {
                knowledgeRoomRepository.getEntriesForEmail(email)
            }
            if (currentEntries.isEmpty()) {
                withContext(Dispatchers.IO) {
                    performKnowledgeScan(email)
                    currentEntries = knowledgeRoomRepository.getEntriesForEmail(email)
                }
            }

            val retrieval = KnowledgeRoomRetriever.retrieveForQuery(
                entries = currentEntries,
                userQuery = prompt,
                focusedCoffeeId = _baristaFocusedCoffeeId.value
            )

            val contextSummary = BaristaChatContextBuilder.buildContextSummary(
                allCoffees = allCoffees.value,
                focusedCoffeeId = _baristaFocusedCoffeeId.value,
                equipment = _equipmentState.value,
                stopwatch = _stopwatchState.value,
                userQuery = prompt,
                knowledgeRoomContext = retrieval.formattedKnowledgeContext
            )

            try {
                val useGoogle = _baristaUseGoogleSearch.value
                val result = BaristaChatService.streamAgentReply(
                    userEmail = email,
                    history = priorHistory,
                    userPrompt = prompt,
                    contextSummary = contextSummary,
                    attachedImage = attachedImage,
                    useGoogleSearch = useGoogle,
                    onChunk = { accumulated ->
                        _baristaUiState.value = BaristaChatUiState.Streaming(accumulated)
                    }
                )

                withContext(Dispatchers.IO) {
                    result.learnedFacts.forEach { fact ->
                        knowledgeRoomRepository.saveLearnedMemory(
                            userEmail = email,
                            title = fact.title,
                            content = fact.content
                        )
                    }
                    knowledgeRoomRepository.recordTokenUsage(
                        userEmail = email,
                        promptTokens = result.promptTokens,
                        completionTokens = result.completionTokens,
                        totalTokens = result.totalTokens
                    )
                }

                _baristaMessages.value = _baristaMessages.value + BaristaChatMessage(
                    role = BaristaChatRole.MODEL,
                    text = result.visibleText,
                    promptTokens = result.promptTokens,
                    completionTokens = result.completionTokens,
                    totalTokens = result.totalTokens,
                    matchedSkillTitles = retrieval.matchedSkillTitles,
                    learnedNoteTitle = result.learnedFacts.firstOrNull()?.title,
                    groundingSources = result.groundingSources,
                    modelUsed = result.modelUsed
                )
                _baristaUiState.value = BaristaChatUiState.Idle
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Failed to get a response from Gemini Knowledge Agent."
                _baristaUiState.value = BaristaChatUiState.Error(msg)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopwatchTickerJob?.cancel()
        baristaChatJob?.cancel()
        knowledgeObserveJob?.cancel()
        tokenObserveJob?.cancel()
        cleanupFirestoreSync?.invoke()
        publicRecipesJob?.cancel()
        releaseLensCameraOnDismiss()
        scanQueueChannel.close()
    }
}
