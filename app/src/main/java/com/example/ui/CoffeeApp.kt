package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.auth.AuthViewModel
import com.example.ui.components.CoffeeActionSnackbarVisuals
import com.example.ui.components.CoffeeMultiActionSnackbarHost
import com.example.ui.dialogs.KnowledgeTab
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeLogTheme
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed class CardListItem {
    data class Header(val title: String, val roaster: String? = null) : CardListItem()
    data class Item(val coffeeWithRecipes: CoffeeWithRecipes) : CardListItem()
}

@Composable
fun CoffeeApp(
    viewModel: CoffeeViewModel,
    authViewModel: AuthViewModel? = null,
    modifier: Modifier = Modifier
) {
    val coffees by viewModel.filteredCoffees.collectAsStateWithLifecycle()
    val allCoffeesList by viewModel.allCoffees.collectAsStateWithLifecycle()
    val roasters by viewModel.allRoasters.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filterRoaster by viewModel.selectedRoasterFilter.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val storageLocation by viewModel.storageLocation.collectAsStateWithLifecycle()
    val isStorageSettingsOpen by viewModel.isStorageSettingsOpen.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isAutoSyncEnabled by viewModel.isAutoSyncEnabled.collectAsStateWithLifecycle()
    val lastSyncTime by viewModel.lastSyncTime.collectAsStateWithLifecycle()
    val pendingChangesCount by viewModel.pendingChangesCount.collectAsStateWithLifecycle()
    val syncFeedbackMessage by viewModel.syncFeedbackMessage.collectAsStateWithLifecycle()
    val syncCheckState by viewModel.syncCheckState.collectAsStateWithLifecycle()
    val currentUser = authViewModel?.currentUser?.collectAsStateWithLifecycle()?.value
    val activeCloudUserId by viewModel.currentUserId.collectAsStateWithLifecycle()

    val isAddCoffeeOpen by viewModel.isAddCoffeeOpen.collectAsStateWithLifecycle()
    val isManageRoastersOpen by viewModel.isManageRoastersOpen.collectAsStateWithLifecycle()
    val isLensOpen by viewModel.isLensOpen.collectAsStateWithLifecycle()
    val isShareSyncOpen by viewModel.isShareSyncOpen.collectAsStateWithLifecycle()
    val isExportViewerOpen by viewModel.isExportViewerOpen.collectAsStateWithLifecycle()
    val isCommunityRecipesOpen by viewModel.isCommunityRecipesOpen.collectAsStateWithLifecycle()
    val filteredPublicRecipes by viewModel.filteredPublicRecipes.collectAsStateWithLifecycle()
    val starredPublicRecipeIds by viewModel.starredPublicRecipeIds.collectAsStateWithLifecycle()
    val publicSearchQuery by viewModel.publicRecipeSearchQuery.collectAsStateWithLifecycle()
    val copyModalText by viewModel.copyModalText.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val sortAscending by viewModel.sortAscending.collectAsStateWithLifecycle()
    val normalizationHistory by viewModel.normalizationHistory.collectAsStateWithLifecycle()
    val duplicateRecipeGroups by viewModel.duplicateRecipeGroupsToConfirm.collectAsStateWithLifecycle()
    val duplicateCoffeeGroups by viewModel.duplicateCoffeeGroupsToConfirm.collectAsStateWithLifecycle()
    val mergeDuplicatesStatus by viewModel.mergeDuplicatesStatus.collectAsStateWithLifecycle()
    val autoNoteCleanupCandidates by viewModel.autoNoteCleanupToConfirm.collectAsStateWithLifecycle()
    val isSavingStopwatch by viewModel.isSavingStopwatch.collectAsStateWithLifecycle()
    val startupWarning by viewModel.startupWarning.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val stopwatchState by viewModel.stopwatchState.collectAsStateWithLifecycle()
    val equipmentState by viewModel.equipmentState.collectAsStateWithLifecycle()
    val learnedGrinderProfiles by viewModel.learnedGrinderProfiles.collectAsStateWithLifecycle()

    var isRoasterFilterDialogOpen by remember { mutableStateOf(false) }
    var isNormalizationHistoryOpen by remember { mutableStateOf(false) }
    var isEspressoCompassOpen by remember { mutableStateOf(false) }
    var isCoffeeKnowledgeOpen by remember { mutableStateOf(false) }
    var isVarietyTreeOpen by remember { mutableStateOf(false) }
    var isBrewAnalysisOpen by remember { mutableStateOf(false) }
    var isBaristaChatOpen by remember { mutableStateOf(false) }
    var isStopwatchOpen by remember { mutableStateOf(false) }
    val baristaMessages by viewModel.baristaMessages.collectAsStateWithLifecycle()
    val baristaUiState by viewModel.baristaUiState.collectAsStateWithLifecycle()
    val baristaFocusedCoffeeId by viewModel.baristaFocusedCoffeeId.collectAsStateWithLifecycle()
    val baristaUseGoogleSearch by viewModel.baristaUseGoogleSearch.collectAsStateWithLifecycle()
    val knowledgeEntries by viewModel.knowledgeRoomList.collectAsStateWithLifecycle()
    val userTokenAccount by viewModel.userTokenAccount.collectAsStateWithLifecycle()
    val isScanningKnowledge by viewModel.isScanningKnowledge.collectAsStateWithLifecycle()
    val authUiState = authViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val context = LocalContext.current

    LaunchedEffect(currentUser?.email, currentUser?.uid, currentUser?.displayName) {
        viewModel.setActiveAgentUser(
            email = currentUser?.email,
            uid = currentUser?.uid,
            displayName = currentUser?.displayName
        )
    }
    var knowledgeInitialTab by remember { mutableStateOf(KnowledgeTab.ORIGINS) }
    var knowledgeTargetCoffee by remember { mutableStateOf<CoffeeWithRecipes?>(null) }
    var isInfoMenuOpen by remember { mutableStateOf(false) }
    var returnToInfoMenu by remember { mutableStateOf(false) }
    var exportInitialFormat by remember { mutableStateOf("CSV") }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val localCardsListState = rememberLazyListState()
    val groupedList = remember(coffees, sortOption) {
        val list = mutableListOf<CardListItem>()
        var lastGroupKey: String? = null
        coffees.forEach { item ->
            val groupKey = when (sortOption) {
                CoffeeSortOption.ROASTER_DEFAULT -> item.coffee.roaster
                CoffeeSortOption.ORIGIN_COUNTRY -> item.coffee.originCountry.ifBlank { "Unknown Origin" }
                CoffeeSortOption.REGION -> item.coffee.region.ifBlank { "Unknown Region" }
                CoffeeSortOption.VARIETY -> item.coffee.variety.ifBlank { "Unknown Variety" }
                CoffeeSortOption.PROCESS -> item.coffee.process.ifBlank { "Unknown Process" }
            }
            if (lastGroupKey == null || !groupKey.equals(lastGroupKey, ignoreCase = true)) {
                val roasterName = if (sortOption == CoffeeSortOption.ROASTER_DEFAULT) item.coffee.roaster else null
                list.add(CardListItem.Header(title = groupKey, roaster = roasterName))
                lastGroupKey = groupKey
            }
            list.add(CardListItem.Item(item))
        }
        list
    }
    val latestGroupedList by rememberUpdatedState(groupedList)

    LaunchedEffect(viewModel) {
        viewModel.stopwatchFeedback.collect { fb ->
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                when (fb) {
                    is StopwatchSaveFeedback.AddedRecipeToExistingCoffee -> {
                        snackbarHostState.showSnackbar(
                            CoffeeActionSnackbarVisuals(
                                message = fb.message,
                                undoLabel = "Undo",
                                onUndo = { viewModel.undoAddedStopwatchRecipe(fb.addedRecipeId, fb.coffeeBefore) },
                                openLabel = "Open",
                                onOpen = { viewModel.openCoffeeFromSnackbar(fb.coffeeId) }
                            )
                        )
                    }
                    is StopwatchSaveFeedback.InfoMessage -> {
                        snackbarHostState.showSnackbar(
                            CoffeeActionSnackbarVisuals(
                                message = fb.message,
                                openLabel = if (fb.coffeeId != null) "Open" else null,
                                onOpen = fb.coffeeId?.let { cid -> { viewModel.openCoffeeFromSnackbar(cid) } }
                            )
                        )
                    }
                    is StopwatchSaveFeedback.ShotDeleted -> {
                        snackbarHostState.showSnackbar(
                            CoffeeActionSnackbarVisuals(
                                message = fb.message,
                                undoLabel = "Undo",
                                onUndo = {
                                    viewModel.undoDeleteEspressoShot(
                                        shot = fb.shot,
                                        restoreToSessionLog = fb.restoreToSessionLog
                                    )
                                }
                            )
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.openCoffeeRequest.collect { coffeeId ->
            isStopwatchOpen = false
            delay(120)
            val idx = latestGroupedList.indexOfFirst {
                it is CardListItem.Item && it.coffeeWithRecipes.coffee.id == coffeeId
            }
            if (idx >= 0) {
                localCardsListState.animateScrollToItem(idx)
            }
        }
    }

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    CoffeeLogTheme(darkTheme = isDarkMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = CoffeeBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                if (!isStopwatchOpen) {
                    CoffeeMultiActionSnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                    )
                }
            },
            floatingActionButtonPosition = FabPosition.End,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { viewModel.isLensOpen.value = true },
                    containerColor = CoffeePrimary,
                    contentColor = CoffeeOnPrimary,
                    modifier = Modifier
                        .padding(end = 12.dp, bottom = navBarPadding.coerceAtLeast(8.dp) + 8.dp)
                        .testTag("fab_lens_scanner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = "Lens Scan")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lens Scan", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusBarPadding)
            ) {
                CoffeeAppHeaderBar(
                    searchQuery = searchQuery,
                    syncStatus = syncStatus,
                    syncCheckState = syncCheckState,
                    storageLocation = storageLocation,
                    pendingChangesCount = pendingChangesCount,
                    stopwatchState = stopwatchState,
                    onSearchQueryChange = { viewModel.setSearchQuery(it) },
                    onOpenBaristaChat = { isBaristaChatOpen = true },
                    onOpenSettings = {
                        viewModel.isSettingsOpen.value = true
                        viewModel.checkSyncHealth()
                    },
                    onOpenCommunity = { viewModel.isCommunityRecipesOpen.value = true },
                    onOpenAddCoffee = { viewModel.isAddCoffeeOpen.value = true },
                    onOpenStopwatch = { isStopwatchOpen = true },
                    onOpenInfoMenu = { isInfoMenuOpen = true },
                    onOpenBrewAnalysis = {
                        returnToInfoMenu = false
                        isBrewAnalysisOpen = true
                    }
                )

                CoffeeFilterAndSortBar(
                    filterRoaster = filterRoaster,
                    sortOption = sortOption,
                    sortAscending = sortAscending,
                    viewMode = viewMode,
                    isDarkMode = isDarkMode,
                    filteredCount = coffees.size,
                    totalCount = allCoffeesList.size,
                    searchQuery = searchQuery,
                    onOpenRoasterFilter = {
                        viewModel.refreshRoasters()
                        isRoasterFilterDialogOpen = true
                    },
                    onOpenManageRoasters = {
                        viewModel.refreshRoasters()
                        viewModel.isManageRoastersOpen.value = true
                    },
                    onSetSortOption = { viewModel.setSortOption(it) },
                    onToggleSortAscending = { viewModel.toggleSortAscending() },
                    onResetSort = { viewModel.resetSort() },
                    onSetViewMode = { viewModel.setViewMode(it) }
                )

                Spacer(modifier = Modifier.height(4.dp))

                if (!startupWarning.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .background(CoffeeDanger.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeeDanger.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("startup_warning_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = startupWarning ?: "",
                            color = CoffeeText,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.dismissStartupWarning() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss warning",
                                tint = CoffeeTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                when {
                    coffees.isEmpty() -> CoffeeEmptyState(
                        isDatabaseEmpty = allCoffeesList.isEmpty(),
                        onAddCoffee = { viewModel.isAddCoffeeOpen.value = true },
                        onClearFilters = {
                            viewModel.setSearchQuery("")
                            viewModel.setRoasterFilter("All")
                        }
                    )
                    viewMode == ViewMode.CARDS -> CoffeeCardsListContent(
                        listState = localCardsListState,
                        groupedList = groupedList,
                        roasters = roasters,
                        sortOption = sortOption,
                        sortAscending = sortAscending,
                        filterRoaster = filterRoaster,
                        isDarkMode = isDarkMode,
                        navBarPadding = navBarPadding,
                        equipmentState = equipmentState,
                        onUpdateCoffeeField = { id, field, value -> viewModel.updateCoffeeField(id, field, value) },
                        onUpdateRecipeField = { cId, rId, field, value -> viewModel.updateRecipeField(cId, rId, field, value) },
                        onAddRecipe = { viewModel.addRecipe(it) },
                        onDeleteRecipe = { cId, rId -> viewModel.deleteRecipe(cId, rId) },
                        onDeleteCoffee = { viewModel.deleteCoffee(it) },
                        onCopyCoffee = { coffee, recipe -> viewModel.openCopyModal(coffee, recipe) },
                        onOpenKnowledge = { targetCoffee ->
                            returnToInfoMenu = false
                            knowledgeTargetCoffee = targetCoffee
                            knowledgeInitialTab = KnowledgeTab.ORIGINS
                            isCoffeeKnowledgeOpen = true
                        },
                        onUpdateCoffeeOrigin = { id, country, zone -> viewModel.updateCoffeeOrigin(id, country, zone) },
                        onCustomRegionAdded = { country, region -> viewModel.addCustomRegion(country, region) },
                        onAddBrewRecipe = { viewModel.addBrewRecipe(it) },
                        onUpdateBrewPourStages = { cId, rId, stages -> viewModel.updateBrewPourStages(cId, rId, stages) },
                        onRemoveRememberedGrinder = { viewModel.removeRememberedGrinder(it) },
                        onRemoveRememberedMachine = { viewModel.removeRememberedMachine(it) }
                    )
                    else -> CoffeeTableListContent(
                        coffees = coffees,
                        roasters = roasters,
                        navBarPadding = navBarPadding,
                        onUpdateCoffeeField = { id, field, value -> viewModel.updateCoffeeField(id, field, value) },
                        onUpdateRecipeField = { cId, rId, field, value -> viewModel.updateRecipeField(cId, rId, field, value) },
                        onAddRecipe = { viewModel.addRecipe(it) },
                        onDeleteRecipe = { cId, rId -> viewModel.deleteRecipe(cId, rId) },
                        onCopyCoffee = { coffee, recipe -> viewModel.openCopyModal(coffee, recipe) },
                        onUpdateCoffeeOrigin = { id, country, zone -> viewModel.updateCoffeeOrigin(id, country, zone) },
                        onCustomRegionAdded = { country, region -> viewModel.addCustomRegion(country, region) },
                        onOpenCsvExport = {
                            exportInitialFormat = "CSV"
                            viewModel.isExportViewerOpen.value = true
                        }
                    )
                }
            }
        }

        CoffeeDialogHost(
            viewModel = viewModel,
            authViewModel = authViewModel,
            context = context,
            allCoffeesList = allCoffeesList,
            roasters = roasters,
            filterRoaster = filterRoaster,
            storageLocation = storageLocation,
            currentUser = currentUser,
            activeCloudUserId = activeCloudUserId,
            authUiState = authUiState,
            syncStatus = syncStatus,
            isAutoSyncEnabled = isAutoSyncEnabled,
            lastSyncTime = lastSyncTime,
            pendingChangesCount = pendingChangesCount,
            syncFeedbackMessage = syncFeedbackMessage,
            syncCheckState = syncCheckState,
            isDarkMode = isDarkMode,
            equipmentState = equipmentState,
            learnedGrinderProfiles = learnedGrinderProfiles,
            stopwatchState = stopwatchState,
            isSavingStopwatch = isSavingStopwatch,
            snackbarHostState = snackbarHostState,
            isAddCoffeeOpen = isAddCoffeeOpen,
            isManageRoastersOpen = isManageRoastersOpen,
            isLensOpen = isLensOpen,
            isShareSyncOpen = isShareSyncOpen,
            isExportViewerOpen = isExportViewerOpen,
            exportInitialFormat = exportInitialFormat,
            isCommunityRecipesOpen = isCommunityRecipesOpen,
            filteredPublicRecipes = filteredPublicRecipes,
            starredPublicRecipeIds = starredPublicRecipeIds,
            publicSearchQuery = publicSearchQuery,
            copyModalText = copyModalText,
            normalizationHistory = normalizationHistory,
            duplicateRecipeGroups = duplicateRecipeGroups,
            duplicateCoffeeGroups = duplicateCoffeeGroups,
            mergeDuplicatesStatus = mergeDuplicatesStatus,
            autoNoteCleanupCandidates = autoNoteCleanupCandidates,
            isSettingsOpen = isSettingsOpen,
            isStorageSettingsOpen = isStorageSettingsOpen,
            isRoasterFilterDialogOpen = isRoasterFilterDialogOpen,
            onDismissRoasterFilter = { isRoasterFilterDialogOpen = false },
            isNormalizationHistoryOpen = isNormalizationHistoryOpen,
            onDismissNormalizationHistory = { isNormalizationHistoryOpen = false },
            isInfoMenuOpen = isInfoMenuOpen,
            onInfoMenuOpenChange = { isInfoMenuOpen = it },
            returnToInfoMenu = returnToInfoMenu,
            onReturnToInfoMenuChange = { returnToInfoMenu = it },
            isBrewAnalysisOpen = isBrewAnalysisOpen,
            onBrewAnalysisOpenChange = { isBrewAnalysisOpen = it },
            isVarietyTreeOpen = isVarietyTreeOpen,
            onVarietyTreeOpenChange = { isVarietyTreeOpen = it },
            isCoffeeKnowledgeOpen = isCoffeeKnowledgeOpen,
            onCoffeeKnowledgeOpenChange = { isCoffeeKnowledgeOpen = it },
            knowledgeInitialTab = knowledgeInitialTab,
            onKnowledgeInitialTabChange = { knowledgeInitialTab = it },
            knowledgeTargetCoffee = knowledgeTargetCoffee,
            onKnowledgeTargetCoffeeChange = { knowledgeTargetCoffee = it },
            isEspressoCompassOpen = isEspressoCompassOpen,
            onEspressoCompassOpenChange = { isEspressoCompassOpen = it },
            isStopwatchOpen = isStopwatchOpen,
            onDismissStopwatch = { isStopwatchOpen = false },
            isBaristaChatOpen = isBaristaChatOpen,
            onDismissBaristaChat = { isBaristaChatOpen = false },
            baristaMessages = baristaMessages,
            baristaUiState = baristaUiState,
            baristaFocusedCoffeeId = baristaFocusedCoffeeId,
            baristaUseGoogleSearch = baristaUseGoogleSearch,
            knowledgeEntries = knowledgeEntries,
            userTokenAccount = userTokenAccount,
            isScanningKnowledge = isScanningKnowledge
        )
        }
    }
}
