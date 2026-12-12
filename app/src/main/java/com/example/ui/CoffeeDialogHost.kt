package com.example.ui

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatUiState
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.auth.AuthUiState
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.AddCoffeeDialog
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.CopyRecipeDialog
import com.example.ui.dialogs.ExportFileViewerDialog
import com.example.ui.dialogs.KnowledgeTab
import com.example.ui.dialogs.ManageRoastersDialog
import com.example.ui.dialogs.RoasterFilterDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.ShareSyncDialog

@Composable
internal fun CoffeeDialogHost(
    viewModel: CoffeeViewModel,
    authViewModel: AuthViewModel?,
    context: Context,
    allCoffeesList: List<CoffeeWithRecipes>,
    roasters: List<RoasterEntity>,
    filterRoaster: String,
    storageLocation: StorageLocation,
    currentUser: com.google.firebase.auth.FirebaseUser?,
    activeCloudUserId: String?,
    authUiState: AuthUiState?,
    syncStatus: SyncStatus,
    isAutoSyncEnabled: Boolean,
    lastSyncTime: Long?,
    pendingChangesCount: Int,
    syncFeedbackMessage: String?,
    syncCheckState: SyncCheckState,
    isDarkMode: Boolean,
    equipmentState: EquipmentMemoryState,
    learnedGrinderProfiles: Map<String, com.example.data.espresso.LearnedGrinderProfile>,
    stopwatchState: BrewStopwatchState,
    isSavingStopwatch: Boolean,
    snackbarHostState: SnackbarHostState,
    isAddCoffeeOpen: Boolean,
    isManageRoastersOpen: Boolean,
    isLensOpen: Boolean,
    isShareSyncOpen: Boolean,
    isExportViewerOpen: Boolean,
    exportInitialFormat: String,
    isCommunityRecipesOpen: Boolean,
    filteredPublicRecipes: List<com.example.data.model.PublicRecipe>,
    starredPublicRecipeIds: Set<String>,
    publicSearchQuery: String,
    copyModalText: String?,
    normalizationHistory: List<com.example.data.repository.NormalizationSnapshot>,
    duplicateRecipeGroups: List<com.example.data.repository.DuplicateRecipeGroup>,
    duplicateCoffeeGroups: List<com.example.data.repository.DuplicateCoffeeGroup>,
    mergeDuplicatesStatus: String?,
    autoNoteCleanupCandidates: List<com.example.data.repository.AutoNoteCleanupCandidate>,
    isSettingsOpen: Boolean,
    isStorageSettingsOpen: Boolean,
    isRoasterFilterDialogOpen: Boolean,
    onDismissRoasterFilter: () -> Unit,
    isNormalizationHistoryOpen: Boolean,
    onDismissNormalizationHistory: () -> Unit,
    isInfoMenuOpen: Boolean,
    onInfoMenuOpenChange: (Boolean) -> Unit,
    returnToInfoMenu: Boolean,
    onReturnToInfoMenuChange: (Boolean) -> Unit,
    isBrewAnalysisOpen: Boolean,
    onBrewAnalysisOpenChange: (Boolean) -> Unit,
    isVarietyTreeOpen: Boolean,
    onVarietyTreeOpenChange: (Boolean) -> Unit,
    isCoffeeKnowledgeOpen: Boolean,
    onCoffeeKnowledgeOpenChange: (Boolean) -> Unit,
    knowledgeInitialTab: KnowledgeTab,
    onKnowledgeInitialTabChange: (KnowledgeTab) -> Unit,
    knowledgeTargetCoffee: CoffeeWithRecipes?,
    onKnowledgeTargetCoffeeChange: (CoffeeWithRecipes?) -> Unit,
    isEspressoCompassOpen: Boolean,
    onEspressoCompassOpenChange: (Boolean) -> Unit,
    isStopwatchOpen: Boolean,
    onDismissStopwatch: () -> Unit,
    isBaristaChatOpen: Boolean,
    onDismissBaristaChat: () -> Unit,
    baristaMessages: List<BaristaChatMessage>,
    baristaUiState: BaristaChatUiState,
    baristaFocusedCoffeeId: String?,
    baristaUseGoogleSearch: Boolean,
    knowledgeEntries: List<com.example.data.local.entity.KnowledgeRoomEntryEntity>,
    userTokenAccount: com.example.data.local.entity.UserTokenAccountEntity?,
    isScanningKnowledge: Boolean
) {
    if (isAddCoffeeOpen) {
        AddCoffeeDialog(
            roasters = roasters,
            defaultRoaster = filterRoaster,
            onDismiss = { viewModel.isAddCoffeeOpen.value = false },
            onOpenLens = {
                viewModel.isAddCoffeeOpen.value = false
                viewModel.isLensOpen.value = true
            },
            onConfirm = { roaster, name, country, zone, farm, altitude, process, variety, notes ->
                viewModel.addCoffee(roaster, name, country, zone, farm, altitude, process, variety, notes)
            },
            onAddNewRoaster = { newName ->
                viewModel.addRoaster(newName)
            },
            onConfirmWithDetails = { roaster, name, country, zone, farm, altitude, process, variety, notes, roastLevel ->
                viewModel.addCoffee(roaster, name, country, zone, farm, altitude, process, variety, notes, roastLevel)
            },
            onCustomRegionAdded = { country, region ->
                viewModel.addCustomRegion(country, region)
            },
            onCustomRegionDeleted = { country, region ->
                viewModel.deleteCustomRegion(country, region)
            }
        )
    }

    if (isManageRoastersOpen) {
        ManageRoastersDialog(
            roasters = roasters,
            coffees = allCoffeesList,
            onAddRoaster = { viewModel.addRoaster(it) },
            onRenameRoaster = { oldN, newN -> viewModel.renameRoaster(oldN, newN) },
            onDeleteRoaster = { viewModel.deleteRoaster(it) },
            onDismiss = { viewModel.isManageRoastersOpen.value = false }
        )
    }

    copyModalText?.let { modalText ->
        CopyRecipeDialog(
            recipeText = modalText,
            onDismiss = { viewModel.copyModalText.value = null }
        )
    }

    if (isShareSyncOpen) {
        ShareSyncDialog(
            coffees = allCoffeesList,
            roasters = roasters,
            repository = viewModel.repository,
            mergeDuplicatesStatus = mergeDuplicatesStatus,
            onScanDuplicateCoffees = { viewModel.scanForDuplicateCoffeesPreview() },
            onBackToSettings = {
                viewModel.clearMergeDuplicatesStatus()
                viewModel.isShareSyncOpen.value = false
                viewModel.isSettingsOpen.value = true
            },
            onDismiss = {
                viewModel.clearMergeDuplicatesStatus()
                viewModel.isShareSyncOpen.value = false
            },
            onDataUpdated = { viewModel.onLocalDatabaseUpdatedExternally() }
        )
    }

    if (isExportViewerOpen) {
        ExportFileViewerDialog(
            coffees = allCoffeesList,
            roasters = roasters,
            repository = viewModel.repository,
            initialFormat = exportInitialFormat,
            onDismiss = { viewModel.isExportViewerOpen.value = false }
        )
    }

    if (isRoasterFilterDialogOpen) {
        RoasterFilterDialog(
            selectedRoaster = filterRoaster,
            allRoasters = roasters,
            allCoffees = allCoffeesList,
            onSelectRoaster = { viewModel.setRoasterFilter(it) },
            onOpenManageRoasters = { viewModel.isManageRoastersOpen.value = true },
            onDismiss = onDismissRoasterFilter
        )
    }

    if (isLensOpen) {
        CoffeeLensDialog(
            allCoffees = allCoffeesList,
            allRoasters = roasters,
            onDismiss = {
                viewModel.releaseLensCameraOnDismiss()
                viewModel.isLensOpen.value = false
            },
            onSaveNew = { result -> viewModel.addCoffeeFromLens(result) },
            onUpdateExisting = { coffeeId, result -> viewModel.updateCoffeeFromLens(coffeeId, result) },
            viewModel = viewModel,
            onCustomRegionAdded = { country, region -> viewModel.addCustomRegion(country, region) },
            onCustomRegionDeleted = { country, region -> viewModel.deleteCustomRegion(country, region) }
        )
    }

    if (isSettingsOpen || isStorageSettingsOpen) {
        val userGrinders by viewModel.userGrinders.collectAsStateWithLifecycle()
        SettingsDialog(
            currentLocation = storageLocation,
            currentUser = currentUser,
            syncStatus = syncStatus,
            isAutoSyncEnabled = isAutoSyncEnabled,
            lastSyncTime = lastSyncTime,
            pendingChangesCount = pendingChangesCount,
            syncFeedbackMessage = syncFeedbackMessage,
            totalCoffeesCount = allCoffeesList.size,
            totalRecipesCount = allCoffeesList.sumOf { it.recipes.size },
            syncCheckState = syncCheckState,
            isDarkMode = isDarkMode,
            onToggleDarkMode = { viewModel.setDarkMode(it) },
            onCheckSyncHealth = { viewModel.checkSyncHealth() },
            onToggleAutoSync = { viewModel.toggleAutoSync(it) },
            onTriggerFullSync = { viewModel.triggerFullDatabaseSync() },
            onSwitchStorageRequested = {
                authViewModel?.resetStorageChoice(fromSettings = true)
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            },
            onSignOutRequested = {
                authViewModel?.signOut(fromSettings = true)
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            },
            onOpenExportImport = {
                viewModel.clearMergeDuplicatesStatus()
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
                viewModel.isShareSyncOpen.value = true
            },
            onClearLocalDatabase = { viewModel.clearLocalDatabase() },
            onResetDatabase = { viewModel.resetToSeedData() },
            preferredGrinder = equipmentState.preferredGrinder,
            preferredMachine = equipmentState.preferredMachine,
            rememberedGrinders = equipmentState.rememberedGrinders,
            rememberedMachines = equipmentState.rememberedMachines,
            onSavePreferredGrinder = { viewModel.setPreferredGrinder(it) },
            onSavePreferredMachine = { viewModel.setPreferredMachine(it) },
            onRemoveRememberedGrinder = { viewModel.removeRememberedGrinder(it) },
            onRemoveRememberedMachine = { viewModel.removeRememberedMachine(it) },
            learnedGrinderProfiles = learnedGrinderProfiles,
            onResetGrinderLearning = { viewModel.resetGrinderLearning(it) },
            userGrinders = userGrinders,
            onSaveGrinderWithWheel = { name, step, wheel -> viewModel.setPreferredGrinderWithWheel(name, step, wheel) },
            onSaveGrinderSpec = { name, step, wheel, lines, minG, maxG, dir ->
                viewModel.setPreferredGrinderWithWheel(name, step, wheel, lines, minG, maxG, dir)
            },
            onSaveGrinderFullSpec = { name, step, wheel, lines, minG, maxG, dir, gType, gUpgrade, zeroOffset ->
                viewModel.setPreferredGrinderWithWheel(
                    name, step, wheel, lines, minG, maxG, dir, gType, gUpgrade, zeroOffset
                )
            },
            onDeleteUserGrinder = { viewModel.deleteUserGrinder(it) },
            onDismiss = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            }
        )
    }

    if (isStopwatchOpen) {
        val userGrindersForStopwatch by viewModel.userGrinders.collectAsStateWithLifecycle()
        val scaleState by viewModel.scaleState.collectAsStateWithLifecycle()
        val scaleAutomationState by viewModel.scaleAutomationState.collectAsStateWithLifecycle()
        val activeGrinderKey = com.example.data.espresso.GrindTimeLearner.resolveGrinderKey(
            stopwatchState.activeGrinder,
            equipmentState.preferredGrinder
        )
        val activeGrinderSpec = userGrindersForStopwatch.firstOrNull { it.grinderKey == activeGrinderKey }
        BrewStopwatchDialog(
            state = stopwatchState,
            allCoffees = allCoffeesList,
            onToggleRunning = { viewModel.toggleStopwatchRunning() },
            onReset = { viewModel.resetStopwatch() },
            onSelectMode = { viewModel.setStopwatchMode(it) },
            onSelectBrewType = { viewModel.setStopwatchBrewType(it) },
            onSetPourCount = { viewModel.setPourCount(it) },
            onUpdateStageSnapCount = { step, snaps -> viewModel.updatePreparedPourSnapCount(step, snaps) },
            onUpdateStageWaitSec = { step, sec -> viewModel.updatePreparedPourWaitSec(step, sec) },
            onUpdateStageWaterMl = { step, ml -> viewModel.updatePreparedPourWaterMl(step, ml) },
            onSelectActiveStage = { viewModel.selectActivePourStage(it) },
            onAdvancePourStage = { viewModel.advancePourStage() },
            onRemovePourSplit = { viewModel.removePourSplit(it) },
            onMarkFirstDrip = { viewModel.markEspressoFirstDrip() },
            onRecordEspressoShot = { viewModel.recordEspressoShot() },
            onResetEspressoShots = { viewModel.resetEspressoShots() },
            onUpdateDose = { viewModel.updateStopwatchDose(it) },
            onUpdateBrewYieldMl = { viewModel.updateStopwatchBrewActualYieldMl(it) },
            onUpdateBrewGrindSize = { viewModel.updateStopwatchBrewGrindSize(it) },
            onUpdateTargetWater = { viewModel.updateStopwatchTargetWater(it) },
            onUpdateNextPourGrams = { viewModel.updateStopwatchNextPourGrams(it) },
            onUpdateYieldGrams = { viewModel.updateStopwatchYieldGrams(it) },
            onUpdateTargetTimeSec = { viewModel.updateStopwatchTargetTimeSec(it) },
            onUpdateGrindSize = { viewModel.updateStopwatchGrindSize(it) },
            onUpdateActualYieldGrams = { viewModel.updateStopwatchActualYieldGrams(it) },
            onApplyToRecipe = { cId, rId -> viewModel.applyStopwatchToRecipe(cId, rId) },
            onApplyToRecipeWithDetails = { cId, rId, grinder, machine, temp, ppm ->
                viewModel.applyStopwatchToRecipe(
                    coffeeId = cId,
                    recipeId = rId,
                    grinder = grinder,
                    machine = machine,
                    waterTemp = temp,
                    waterPpm = ppm
                )
            },
            onSaveAsNewRecipe = { cId, grinder, machine, temp ->
                viewModel.saveStopwatchAsNewRecipe(cId, grinder, machine, temp)
            },
            onSaveAsNewRecipeWithMetadata = { cId, grinder, machine, temp, originCountry, process, matchedFromExisting ->
                viewModel.saveStopwatchAsNewRecipe(
                    coffeeId = cId,
                    grinder = grinder,
                    machine = machine,
                    waterTemp = temp,
                    originCountry = originCountry,
                    process = process,
                    matchedFromExistingPrompt = matchedFromExisting
                )
            },
            onSaveAsNewCoffeeWithRecipe = { roaster, name, country, zone, process, variety, grinder, machine, temp ->
                viewModel.saveStopwatchAsNewCoffeeWithRecipe(
                    roaster = roaster,
                    coffeeName = name,
                    originCountry = country,
                    originZone = zone,
                    process = process,
                    variety = variety,
                    grinder = grinder,
                    machine = machine,
                    waterTemp = temp
                )
            },
            isSaving = isSavingStopwatch,
            snackbarHostState = snackbarHostState,
            onDeleteEspressoShot = { shotId, shotNum -> viewModel.deleteEspressoShot(shotId, shotNum) },
            onLoadShotFromHistory = { shot -> viewModel.loadStopwatchFromShotHistory(shot) },
            onDeleteShotFromHistory = { shotId, shotNum -> viewModel.deleteEspressoShotFromHistory(shotId, shotNum) },
            onClearShotHistory = { viewModel.clearEspressoShotHistory() },
            preferredGrinder = equipmentState.preferredGrinder,
            preferredMachine = equipmentState.preferredMachine,
            rememberedGrinders = equipmentState.rememberedGrinders,
            rememberedMachines = equipmentState.rememberedMachines,
            onRemoveRememberedGrinder = { viewModel.removeRememberedGrinder(it) },
            onRemoveRememberedMachine = { viewModel.removeRememberedMachine(it) },
            onUpdateWaterTemp = { viewModel.updateStopwatchWaterTemp(it) },
            onUpdateWaterPpm = { viewModel.updateStopwatchWaterPpm(it) },
            onUpdateEspressoOrigin = { viewModel.updateStopwatchEspressoOrigin(it) },
            onUpdateEspressoVariety = { viewModel.updateStopwatchEspressoVariety(it) },
            onUpdateEspressoProcess = { viewModel.updateStopwatchEspressoProcess(it) },
            onUpdateEspressoCoffeeName = { viewModel.updateStopwatchEspressoCoffeeName(it) },
            onPickCoffeeForShot = { viewModel.pickCoffeeForShot(it) },
            learnedProfile = viewModel.getActiveLearnedProfile(stopwatchState),
            activeGrinderSpec = activeGrinderSpec,
            onApplySuggestedGrind = { viewModel.applySuggestedGrind(it) },
            onUpdateShotContext = { g, k, n -> viewModel.updateStopwatchShotContext(g, k, n) },
            onToggleDoseLocked = { viewModel.toggleStopwatchDoseLocked() },
            onEditEspressoShot = { shot -> viewModel.editEspressoShot(shot) },
            onRecordBrewShot = { viewModel.recordBrewShot() },
            onResetBrewShots = { viewModel.resetBrewShots() },
            onDeleteBrewShot = { brewId, brewNum -> viewModel.deleteBrewShot(brewId, brewNum) },
            onLoadBrewFromHistory = { brew -> viewModel.loadStopwatchFromBrewHistory(brew) },
            onDeleteBrewFromHistory = { brewId, brewNum -> viewModel.deleteBrewShot(brewId, brewNum) },
            onClearBrewHistory = { viewModel.clearBrewShotHistory() },
            scaleState = scaleState,
            scaleAutomationState = scaleAutomationState,
            isScaleBluetoothEnabled = { viewModel.isScaleBluetoothEnabled() },
            onStartScaleScan = { viewModel.startScaleScan() },
            onStopScaleScan = { viewModel.stopScaleScan() },
            onConnectScale = { addr, name -> viewModel.connectToScale(addr, name) },
            onReconnectRememberedScale = { viewModel.reconnectRememberedScale() },
            onTareScale = { viewModel.tareScale() },
            onToggleScaleAutoStart = { viewModel.toggleScaleAutoStart() },
            onToggleScaleAutoStop = { viewModel.toggleScaleAutoStop() },
            onDisconnectScale = { viewModel.disconnectScale() },
            onDismiss = onDismissStopwatch
        )
    }

    CoffeeSecondaryDialogHost(
        viewModel = viewModel,
        authViewModel = authViewModel,
        context = context,
        allCoffeesList = allCoffeesList,
        currentUser = currentUser,
        activeCloudUserId = activeCloudUserId,
        authUiState = authUiState,
        isDarkMode = isDarkMode,
        equipmentState = equipmentState,
        stopwatchState = stopwatchState,
        isCommunityRecipesOpen = isCommunityRecipesOpen,
        filteredPublicRecipes = filteredPublicRecipes,
        starredPublicRecipeIds = starredPublicRecipeIds,
        publicSearchQuery = publicSearchQuery,
        normalizationHistory = normalizationHistory,
        duplicateRecipeGroups = duplicateRecipeGroups,
        duplicateCoffeeGroups = duplicateCoffeeGroups,
        autoNoteCleanupCandidates = autoNoteCleanupCandidates,
        isNormalizationHistoryOpen = isNormalizationHistoryOpen,
        onDismissNormalizationHistory = onDismissNormalizationHistory,
        isInfoMenuOpen = isInfoMenuOpen,
        onInfoMenuOpenChange = onInfoMenuOpenChange,
        returnToInfoMenu = returnToInfoMenu,
        onReturnToInfoMenuChange = onReturnToInfoMenuChange,
        isBrewAnalysisOpen = isBrewAnalysisOpen,
        onBrewAnalysisOpenChange = onBrewAnalysisOpenChange,
        isVarietyTreeOpen = isVarietyTreeOpen,
        onVarietyTreeOpenChange = onVarietyTreeOpenChange,
        isCoffeeKnowledgeOpen = isCoffeeKnowledgeOpen,
        onCoffeeKnowledgeOpenChange = onCoffeeKnowledgeOpenChange,
        knowledgeInitialTab = knowledgeInitialTab,
        onKnowledgeInitialTabChange = onKnowledgeInitialTabChange,
        knowledgeTargetCoffee = knowledgeTargetCoffee,
        onKnowledgeTargetCoffeeChange = onKnowledgeTargetCoffeeChange,
        isEspressoCompassOpen = isEspressoCompassOpen,
        onEspressoCompassOpenChange = onEspressoCompassOpenChange,
        isBaristaChatOpen = isBaristaChatOpen,
        onDismissBaristaChat = onDismissBaristaChat,
        baristaMessages = baristaMessages,
        baristaUiState = baristaUiState,
        baristaFocusedCoffeeId = baristaFocusedCoffeeId,
        baristaUseGoogleSearch = baristaUseGoogleSearch,
        knowledgeEntries = knowledgeEntries,
        userTokenAccount = userTokenAccount,
        isScanningKnowledge = isScanningKnowledge
    )
}
