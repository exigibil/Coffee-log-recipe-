package com.example.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatUiState
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.auth.AuthUiState
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.AddCoffeeDialog
import com.example.ui.dialogs.BaristaChatDialog
import com.example.ui.dialogs.BrewAnalysisDialog
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.CleanAutoNotesDialog
import com.example.ui.dialogs.CoffeeKnowledgeDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.CoffeeVarietyTreeDialog
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.dialogs.CopyRecipeDialog
import com.example.ui.dialogs.DuplicateCoffeesCleanupDialog
import com.example.ui.dialogs.EspressoCompassDialog
import com.example.ui.dialogs.ExportFileViewerDialog
import com.example.ui.dialogs.InfoMenuDialog
import com.example.ui.dialogs.KnowledgeTab
import com.example.ui.dialogs.ManageRoastersDialog
import com.example.ui.dialogs.NormalizationHistoryDialog
import com.example.ui.dialogs.RoasterFilterDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.ShareSyncDialog
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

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
            onCustomRegionAdded = { country, region -> viewModel.addCustomRegion(country, region) }
        )
    }

    if (isSettingsOpen || isStorageSettingsOpen) {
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
            onDismiss = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            }
        )
    }

    if (duplicateCoffeeGroups.isNotEmpty()) {
        DuplicateCoffeesCleanupDialog(
            groups = duplicateCoffeeGroups,
            onConfirmMerge = { viewModel.confirmMergeDuplicateCoffees() },
            onDismiss = { viewModel.dismissDuplicateCoffeeCleanup() }
        )
    }

    if (autoNoteCleanupCandidates.isNotEmpty()) {
        CleanAutoNotesDialog(
            candidates = autoNoteCleanupCandidates,
            onConfirmClean = { viewModel.confirmCleanAutoGeneratedShotNotes() },
            onDismiss = { viewModel.dismissAutoNotesCleanup() }
        )
    }

    if (isNormalizationHistoryOpen) {
        NormalizationHistoryDialog(
            history = normalizationHistory,
            onRevertItem = { viewModel.revertNormalization(it) },
            onRevertAll = { viewModel.revertAllNormalizations() },
            onDismiss = onDismissNormalizationHistory
        )
    }

    if (isCommunityRecipesOpen) {
        CommunityRecipesDialog(
            publicRecipes = filteredPublicRecipes,
            searchQuery = publicSearchQuery,
            onSearchQueryChange = { viewModel.setPublicRecipeSearchQuery(it) },
            onImportRecipe = { recipe -> viewModel.importCommunityRecipe(recipe) },
            starredRecipeIds = starredPublicRecipeIds,
            onToggleStar = { recipe -> viewModel.toggleStarPublicRecipe(recipe) },
            currentUserId = activeCloudUserId ?: currentUser?.uid,
            onDeleteRecipe = { recipe -> viewModel.deletePublicCommunityRecipe(recipe) },
            onDismiss = { viewModel.isCommunityRecipesOpen.value = false }
        )
    }

    if (duplicateRecipeGroups.isNotEmpty()) {
        val totalDuplicateCount = duplicateRecipeGroups.sumOf { it.duplicates.size }
        AlertDialog(
            onDismissRequest = { viewModel.dismissDuplicateCleanup() },
            containerColor = CoffeeSurface,
            title = {
                Text(
                    text = "Duplicate Recipes Found",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Found $totalDuplicateCount duplicate recipe(s) with identical grinder, machine, and brew parameters:",
                        fontSize = 12.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    duplicateRecipeGroups.take(5).forEach { grp ->
                        val k = grp.keeper
                        val summary = listOfNotNull(
                            k.grinder.takeIf { it.isNotBlank() },
                            k.machine.takeIf { it.isNotBlank() },
                            if (k.dose.isNotBlank() || k.yieldMl.isNotBlank()) "${k.dose}g / ${k.yieldMl}ml" else null
                        ).joinToString(" · ")
                        Text(
                            text = "• ${grp.roaster} – ${grp.coffeeName} (+${grp.duplicates.size} duplicate${if (grp.duplicates.size > 1) "s" else ""}: $summary)",
                            fontSize = 11.sp,
                            color = CoffeeText,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    if (duplicateRecipeGroups.size > 5) {
                        Text(
                            text = "…and ${duplicateRecipeGroups.size - 5} more coffee(s)",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Remove duplicate copies and keep one recipe per parameter set?",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeePrimary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmDeleteDuplicateRecipes() },
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    modifier = Modifier.testTag("btn_confirm_remove_duplicate_recipes")
                ) {
                    Text("Remove Duplicates", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissDuplicateCleanup() },
                    modifier = Modifier.testTag("btn_dismiss_duplicate_cleanup")
                ) {
                    Text("Keep All", color = CoffeeTextSecondary)
                }
            }
        )
    }

    if (isInfoMenuOpen) {
        InfoMenuDialog(
            onDismiss = {
                onInfoMenuOpenChange(false)
                onReturnToInfoMenuChange(false)
            },
            onOpenCoffeeKnowledge = {
                onInfoMenuOpenChange(false)
                onReturnToInfoMenuChange(true)
                onKnowledgeTargetCoffeeChange(null)
                onKnowledgeInitialTabChange(KnowledgeTab.ORIGINS)
                onCoffeeKnowledgeOpenChange(true)
            },
            onOpenEspressoCompass = {
                onInfoMenuOpenChange(false)
                onReturnToInfoMenuChange(true)
                onEspressoCompassOpenChange(true)
            },
            onOpenVarietyTree = {
                onInfoMenuOpenChange(false)
                onReturnToInfoMenuChange(true)
                onVarietyTreeOpenChange(true)
            },
            onOpenBrewAnalysis = {
                onInfoMenuOpenChange(false)
                onReturnToInfoMenuChange(true)
                onBrewAnalysisOpenChange(true)
            }
        )
    }

    if (isBrewAnalysisOpen) {
        BrewAnalysisDialog(
            allCoffees = allCoffeesList,
            onBackToInfo = if (returnToInfoMenu) {
                {
                    onBrewAnalysisOpenChange(false)
                    onReturnToInfoMenuChange(false)
                    onInfoMenuOpenChange(true)
                }
            } else null,
            onDismiss = {
                onBrewAnalysisOpenChange(false)
                onReturnToInfoMenuChange(false)
            }
        )
    }

    if (isVarietyTreeOpen) {
        CoffeeVarietyTreeDialog(
            isDarkMode = isDarkMode,
            onBackToInfo = if (returnToInfoMenu) {
                {
                    onVarietyTreeOpenChange(false)
                    onReturnToInfoMenuChange(false)
                    onInfoMenuOpenChange(true)
                }
            } else null,
            onDismiss = {
                onVarietyTreeOpenChange(false)
                onReturnToInfoMenuChange(false)
            }
        )
    }

    if (isCoffeeKnowledgeOpen) {
        CoffeeKnowledgeDialog(
            initialTab = knowledgeInitialTab,
            targetCoffee = knowledgeTargetCoffee,
            onBackToInfo = if (returnToInfoMenu) {
                {
                    onCoffeeKnowledgeOpenChange(false)
                    onKnowledgeTargetCoffeeChange(null)
                    onReturnToInfoMenuChange(false)
                    onInfoMenuOpenChange(true)
                }
            } else null,
            onDismiss = {
                onCoffeeKnowledgeOpenChange(false)
                onKnowledgeTargetCoffeeChange(null)
                onReturnToInfoMenuChange(false)
            }
        )
    }

    if (isEspressoCompassOpen) {
        EspressoCompassDialog(
            allCoffees = allCoffeesList,
            preferredGrinder = equipmentState.preferredGrinder,
            onUseBrewGuidePreset = { targetId, newName, newRoaster, preset, grinder ->
                viewModel.createBrewRecipeFromPreset(
                    targetCoffeeId = targetId,
                    newCoffeeName = newName,
                    newCoffeeRoaster = newRoaster,
                    preset = preset,
                    grinder = grinder
                )
            },
            onBackToInfo = if (returnToInfoMenu) {
                {
                    onEspressoCompassOpenChange(false)
                    onReturnToInfoMenuChange(false)
                    onInfoMenuOpenChange(true)
                }
            } else null,
            onDismiss = {
                onEspressoCompassOpenChange(false)
                onReturnToInfoMenuChange(false)
            }
        )
    }

    if (isStopwatchOpen) {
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
            onUpdateTargetWater = { viewModel.updateStopwatchTargetWater(it) },
            onUpdateNextPourGrams = { viewModel.updateStopwatchNextPourGrams(it) },
            onUpdateYieldGrams = { viewModel.updateStopwatchYieldGrams(it) },
            onUpdateTargetTimeSec = { viewModel.updateStopwatchTargetTimeSec(it) },
            onUpdateGrindSize = { viewModel.updateStopwatchGrindSize(it) },
            onUpdateActualYieldGrams = { viewModel.updateStopwatchActualYieldGrams(it) },
            onApplyToRecipe = { cId, rId -> viewModel.applyStopwatchToRecipe(cId, rId) },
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
            onUpdateWaterPpm = { viewModel.updateStopwatchWaterPpm(it) },
            onUpdateEspressoOrigin = { viewModel.updateStopwatchEspressoOrigin(it) },
            learnedProfile = viewModel.getActiveLearnedProfile(stopwatchState),
            onApplySuggestedGrind = { viewModel.applySuggestedGrind(it) },
            onUpdateShotContext = { g, k, n -> viewModel.updateStopwatchShotContext(g, k, n) },
            onToggleDoseLocked = { viewModel.toggleStopwatchDoseLocked() },
            onEditEspressoShot = { shot -> viewModel.editEspressoShot(shot) },
            onDismiss = onDismissStopwatch
        )
    }

    if (isBaristaChatOpen) {
        BaristaChatDialog(
            messages = baristaMessages,
            uiState = baristaUiState,
            allCoffees = allCoffeesList,
            focusedCoffeeId = baristaFocusedCoffeeId,
            equipment = equipmentState,
            stopwatch = stopwatchState,
            signedInUserEmail = currentUser?.email,
            isSigningIn = authUiState is AuthUiState.Loading,
            authErrorMessage = (authUiState as? AuthUiState.Error)?.message,
            knowledgeEntries = knowledgeEntries,
            tokenAccount = userTokenAccount,
            isScanningKnowledge = isScanningKnowledge,
            useGoogleSearch = baristaUseGoogleSearch,
            onToggleGoogleSearch = { viewModel.setBaristaUseGoogleSearch(it) },
            onSignInWithGoogle = { authViewModel?.signInWithGoogle(context) },
            onScanAppKnowledge = { viewModel.scanAppKnowledgeNow() },
            onAddLearnedNote = { title, content -> viewModel.addCustomLearnedNote(title, content) },
            onDeleteKnowledgeEntry = { id -> viewModel.deleteKnowledgeEntry(id) },
            onSelectFocusedCoffee = { viewModel.setBaristaFocusedCoffee(it) },
            onSendMessage = { prompt, bitmap -> viewModel.sendBaristaMessage(prompt, bitmap) },
            onRetryLast = { viewModel.retryLastBaristaMessage() },
            onClearChat = { viewModel.clearBaristaChat() },
            onDismiss = onDismissBaristaChat
        )
    }
}
