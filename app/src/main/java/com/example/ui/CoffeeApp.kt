package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.theme.CoffeeOnPrimary
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.ui.components.FastScroller
import com.example.ui.components.lazyListScrollbar
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CoffeeCard
import com.example.ui.components.CoffeeTableView
import com.example.ui.components.parseHexColor
import com.example.ui.dialogs.AddCoffeeDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.CopyRecipeDialog
import com.example.ui.dialogs.ManageRoastersDialog
import com.example.ui.dialogs.ShareSyncDialog
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.dialogs.EspressoCompassDialog
import com.example.ui.dialogs.CoffeeKnowledgeDialog
import com.example.ui.dialogs.InfoMenuDialog
import com.example.ui.dialogs.ExportFileViewerDialog
import com.example.ui.dialogs.NormalizationHistoryDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.RoasterFilterDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.StorageSettingsDialog
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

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
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val storageLocation by viewModel.storageLocation.collectAsStateWithLifecycle()
    val isStorageSettingsOpen by viewModel.isStorageSettingsOpen.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isAutoSyncEnabled by viewModel.isAutoSyncEnabled.collectAsStateWithLifecycle()
    val lastSyncTime by viewModel.lastSyncTime.collectAsStateWithLifecycle()
    val pendingChangesCount by viewModel.pendingChangesCount.collectAsStateWithLifecycle()
    val syncFeedbackMessage by viewModel.syncFeedbackMessage.collectAsStateWithLifecycle()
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
    val startupWarning by viewModel.startupWarning.collectAsStateWithLifecycle()

    var isRoasterFilterDialogOpen by remember { mutableStateOf(false) }
    var isNormalizationHistoryOpen by remember { mutableStateOf(false) }
    var sortDropdownExpanded by remember { mutableStateOf(false) }
    var isEspressoCompassOpen by remember { mutableStateOf(false) }
    var isCoffeeKnowledgeOpen by remember { mutableStateOf(false) }
    var knowledgeInitialTab by remember { mutableStateOf(com.example.ui.dialogs.KnowledgeTab.ORIGINS) }
    var knowledgeTargetCoffee by remember { mutableStateOf<CoffeeWithRecipes?>(null) }
    var isInfoMenuOpen by remember { mutableStateOf(false) }
    var exportInitialFormat by remember { mutableStateOf("CSV") }

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CoffeeBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButtonPosition = androidx.compose.material3.FabPosition.End,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.isLensOpen.value = true },
                containerColor = CoffeePrimary,
                contentColor = CoffeeBackground,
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusBarPadding)
        ) {
            // Header Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeBackground)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Title and Save Status Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.coffee_logo),
                            contentDescription = "Coffee Log Logo",
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Coffee Log",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (saveState == "saved") CoffeeSuccess else CoffeeSurfaceVariant,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = saveState,
                                fontSize = 11.sp,
                                color = if (saveState == "saved") Color(0xFFE8F7EC) else CoffeeTextMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Sync Indicator & Storage Badges
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Visual Sync Status Indicator Badge
                        Box(
                            modifier = Modifier
                                .background(
                                    color = when (syncStatus) {
                                        SyncStatus.SYNCED -> CoffeeSuccess.copy(alpha = 0.15f)
                                        SyncStatus.PENDING_CHANGES -> Color(0xFFE5A93C).copy(alpha = 0.2f)
                                        SyncStatus.SYNCING -> CoffeePrimary.copy(alpha = 0.15f)
                                        SyncStatus.OFFLINE -> CoffeeSurfaceVariant
                                    },
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .border(
                                    1.dp,
                                    when (syncStatus) {
                                        SyncStatus.SYNCED -> CoffeeSuccess.copy(alpha = 0.5f)
                                        SyncStatus.PENDING_CHANGES -> Color(0xFFE5A93C).copy(alpha = 0.6f)
                                        SyncStatus.SYNCING -> CoffeePrimary.copy(alpha = 0.5f)
                                        SyncStatus.OFFLINE -> CoffeeBorder
                                    },
                                    RoundedCornerShape(999.dp)
                                )
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { viewModel.isSettingsOpen.value = true }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .testTag("sync_status_badge")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when (syncStatus) {
                                        SyncStatus.SYNCED -> Icons.Default.CloudDone
                                        SyncStatus.PENDING_CHANGES -> Icons.Default.CloudQueue
                                        SyncStatus.SYNCING -> Icons.Default.CloudSync
                                        SyncStatus.OFFLINE -> Icons.Default.CloudOff
                                    },
                                    contentDescription = "Sync Status",
                                    modifier = Modifier.size(13.dp),
                                    tint = when (syncStatus) {
                                        SyncStatus.SYNCED -> CoffeeSuccess
                                        SyncStatus.PENDING_CHANGES -> Color(0xFFE5A93C)
                                        SyncStatus.SYNCING -> CoffeePrimary
                                        SyncStatus.OFFLINE -> CoffeeTextMuted
                                    }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when (syncStatus) {
                                        SyncStatus.SYNCED -> "Synced"
                                        SyncStatus.PENDING_CHANGES -> if (pendingChangesCount > 0) "$pendingChangesCount Offline" else "Pending"
                                        SyncStatus.SYNCING -> "Syncing…"
                                        SyncStatus.OFFLINE -> "Offline"
                                    },
                                    fontSize = 11.sp,
                                    color = when (syncStatus) {
                                        SyncStatus.SYNCED -> CoffeeSuccess
                                        SyncStatus.PENDING_CHANGES -> Color(0xFFE5A93C)
                                        SyncStatus.SYNCING -> CoffeePrimary
                                        SyncStatus.OFFLINE -> CoffeeTextMuted
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Storage Location Indicator Badge (Clickable to switch or view account)
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (storageLocation == StorageLocation.FIREBASE)
                                        CoffeeSuccess.copy(alpha = 0.15f)
                                    else CoffeeSurfaceVariant,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .border(
                                    1.dp,
                                    if (storageLocation == StorageLocation.FIREBASE)
                                        CoffeeSuccess.copy(alpha = 0.5f)
                                    else CoffeeBorder,
                                    RoundedCornerShape(999.dp)
                                )
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { viewModel.isSettingsOpen.value = true }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .testTag("storage_mode_badge")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (storageLocation == StorageLocation.FIREBASE) "☁️ Cloud" else "📱 Local",
                                    fontSize = 11.sp,
                                    color = if (storageLocation == StorageLocation.FIREBASE) CoffeeSuccess else CoffeePrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    modifier = Modifier.size(12.dp),
                                    tint = if (storageLocation == StorageLocation.FIREBASE) CoffeeSuccess else CoffeePrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search container & Community Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 13.sp,
                            color = CoffeeText,
                            textAlign = TextAlign.Start
                        ),
                        cursorBrush = SolidColor(CoffeePrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("search_input"),
                        decorationBox = { innerTextField ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(CoffeeSurface, RoundedCornerShape(10.dp))
                                    .border(1.dp, if (searchQuery.isNotBlank()) CoffeePrimary else CoffeeBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = if (searchQuery.isNotBlank()) CoffeePrimary else CoffeeTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search coffee, roasters, notes…",
                                            color = CoffeeTextMuted,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    }
                                    innerTextField()
                                }
                                if (searchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = { viewModel.setSearchQuery("") },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear search",
                                            tint = CoffeeTextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )

                    // Community Button placed immediately to the right of the Search Bar
                    Surface(
                        onClick = { viewModel.isCommunityRecipesOpen.value = true },
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("btn_community_near_search"),
                        shape = RoundedCornerShape(10.dp),
                        color = CoffeeSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = "Community Recipes",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Community",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Primary Action Carousel Bar (Distinct Carousel container with edge fade & pagination track)
                val navScrollState = rememberScrollState()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = CoffeeSurfaceVariant.copy(alpha = 0.65f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(navScrollState)
                                    .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 1. Add Coffee (Primary action)
                                Button(
                                    onClick = { viewModel.isAddCoffeeOpen.value = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("btn_add_coffee")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeBackground)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                // 2. Roaster Filter & Manage compound control near Sort
                                Row(
                                    modifier = Modifier
                                        .background(
                                            if (filterRoaster != "All") CoffeePrimary.copy(alpha = 0.15f) else CoffeeSurface,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            1.dp,
                                            if (filterRoaster != "All") CoffeePrimary else CoffeeBorder,
                                            RoundedCornerShape(8.dp)
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clickable {
                                                viewModel.refreshRoasters()
                                                isRoasterFilterDialogOpen = true
                                            }
                                            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                            .testTag("filter_roaster_dropdown"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = null, tint = if (filterRoaster == "All") CoffeeTextSecondary else CoffeePrimary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (filterRoaster == "All") "Roasters" else filterRoaster.take(10) + if (filterRoaster.length > 10) "…" else "",
                                            fontSize = 12.sp,
                                            color = if (filterRoaster == "All") CoffeeText else CoffeePrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary, modifier = Modifier.size(16.dp))
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(18.dp)
                                            .background(CoffeeBorder)
                                    )

                                    IconButton(
                                        onClick = {
                                            viewModel.refreshRoasters()
                                            viewModel.isManageRoastersOpen.value = true
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("btn_manage_roasters")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add or Manage Roasters",
                                            tint = CoffeePrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                // 3. Info Button (Opens Info Menu with Espresso Taste Compass)
                                Button(
                                    onClick = { isInfoMenuOpen = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurface),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("btn_info_compass")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Explore,
                                        contentDescription = "The Espresso Compass & Info Menu",
                                        tint = CoffeePrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Info", color = CoffeeText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }

                                // 4. View Mode Toggle (Cards ⇄ Table unified toggle button)
                                val isTable = viewMode == ViewMode.TABLE
                                Row(
                                    modifier = Modifier
                                        .background(
                                            if (isTable) CoffeePrimary.copy(alpha = 0.15f) else CoffeeSurface,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            1.dp,
                                            if (isTable) CoffeePrimary else CoffeeBorder,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            val nextMode = if (isTable) ViewMode.CARDS else ViewMode.TABLE
                                            viewModel.setViewMode(nextMode)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 9.dp)
                                        .testTag(if (isTable) "toggle_cards_view" else "toggle_table_view"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isTable) Icons.Default.ViewAgenda else Icons.Default.ViewHeadline,
                                        contentDescription = if (isTable) "Switch to Cards View" else "Switch to Table View",
                                        tint = if (isTable) CoffeePrimary else CoffeeTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isTable) "Cards" else "Table",
                                        fontSize = 12.sp,
                                        color = if (isTable) CoffeePrimary else CoffeeText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Left Carousel Fade
                            if (navScrollState.value > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(18.dp)
                                        .height(44.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(CoffeeSurfaceVariant, Color.Transparent)
                                            )
                                        )
                                )
                            }

                            // Right Carousel Fade
                            if (navScrollState.canScrollForward) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(22.dp)
                                        .height(44.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(Color.Transparent, CoffeeSurfaceVariant)
                                            )
                                        )
                                )
                            }
                        }

                        // Carousel Progress Pill Indicator
                        if (navScrollState.maxValue > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(bottom = 4.dp)
                                    .width(42.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(CoffeeBorder.copy(alpha = 0.6f))
                            ) {
                                val scrollFraction = (navScrollState.value.toFloat() / navScrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(18.dp)
                                        .offset(x = (scrollFraction * 24.dp.value).dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(CoffeePrimary)
                                )
                            }
                        }
                    }
                }
            }

            // Fixed Sort & Filter Summary Bar (Fixed above scrolling list and roaster name bars)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Count & Quick Reset/Direction indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = "${coffees.size} ${if (coffees.size == 1) "coffee" else "coffees"}",
                        fontSize = 12.sp,
                        color = CoffeeTextMuted,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    val activeTheme = getSortOptionTheme(sortOption)
                    Row(
                        modifier = Modifier
                            .background(activeTheme.backgroundColor, RoundedCornerShape(6.dp))
                            .border(1.dp, activeTheme.borderColor, RoundedCornerShape(6.dp))
                            .clickable { viewModel.toggleSortAscending() }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("active_sort_bar"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = "Toggle sort direction",
                            tint = activeTheme.textColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${sortOption.displayName} (${if (sortAscending) "A→Z" else "Z→A"})",
                            fontSize = 11.sp,
                            color = activeTheme.textColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (sortOption != CoffeeSortOption.ROASTER_DEFAULT || !sortAscending) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { viewModel.resetSort() }
                                .padding(2.dp)
                                .testTag("btn_reset_sort")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Reset Sort",
                                tint = activeTheme.borderColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Right: Fixed Sort Button with Dropdown
                Box {
                    val isCustomSort = sortOption != CoffeeSortOption.ROASTER_DEFAULT
                    val currentTheme = getSortOptionTheme(sortOption)
                    Row(
                        modifier = Modifier
                            .background(
                                currentTheme.backgroundColor,
                                RoundedCornerShape(8.dp)
                            )
                            .border(
                                1.dp,
                                currentTheme.borderColor,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { sortDropdownExpanded = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("btn_sort"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (sortOption == CoffeeSortOption.ROASTER_DEFAULT) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_roaster_oven),
                                contentDescription = "Sort coffees",
                                tint = currentTheme.textColor,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            val optionIcon = when (sortOption) {
                                CoffeeSortOption.ORIGIN_COUNTRY -> Icons.Default.Public
                                CoffeeSortOption.REGION -> Icons.Default.Place
                                CoffeeSortOption.VARIETY -> Icons.Default.Spa
                                CoffeeSortOption.PROCESS -> Icons.Default.Science
                                else -> Icons.Default.Sort
                            }
                            Icon(
                                imageVector = optionIcon,
                                contentDescription = "Sort coffees",
                                tint = currentTheme.textColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isCustomSort) {
                                when (sortOption) {
                                    CoffeeSortOption.ORIGIN_COUNTRY -> "Origin"
                                    CoffeeSortOption.REGION -> "Region"
                                    CoffeeSortOption.VARIETY -> "Variety"
                                    CoffeeSortOption.PROCESS -> "Process"
                                    else -> "Sort"
                                } + (if (sortAscending) " ↑" else " ↓")
                            } else "Roasters ${if (sortAscending) "↑ (A→Z)" else "↓ (Z→A)"}",
                            fontSize = 12.sp,
                            color = currentTheme.textColor,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = currentTheme.textColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = sortDropdownExpanded,
                        onDismissRequest = { sortDropdownExpanded = false },
                        modifier = Modifier.background(CoffeeSurface)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Reset to Roasters Sort", color = CoffeePrimary, fontWeight = FontWeight.Bold)
                                }
                            },
                            onClick = {
                                viewModel.resetSort()
                                sortDropdownExpanded = false
                            },
                            modifier = Modifier.testTag("sort_option_reset")
                        )

                        HorizontalDivider(color = CoffeeBorder)

                        CoffeeSortOption.values().forEach { option ->
                            val isSelected = sortOption == option
                            val optTheme = getSortOptionTheme(option)
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .background(optTheme.backgroundColor, RoundedCornerShape(6.dp))
                                                    .border(1.dp, optTheme.borderColor, RoundedCornerShape(6.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (option == CoffeeSortOption.ROASTER_DEFAULT) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_roaster_oven),
                                                        contentDescription = null,
                                                        tint = optTheme.textColor,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                } else {
                                                    val itemIcon = when (option) {
                                                        CoffeeSortOption.ORIGIN_COUNTRY -> Icons.Default.Public
                                                        CoffeeSortOption.REGION -> Icons.Default.Place
                                                        CoffeeSortOption.VARIETY -> Icons.Default.Spa
                                                        CoffeeSortOption.PROCESS -> Icons.Default.Science
                                                        else -> Icons.Default.Sort
                                                    }
                                                    Icon(itemIcon, contentDescription = null, tint = optTheme.textColor, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = when (option) {
                                                    CoffeeSortOption.ROASTER_DEFAULT -> "Roaster (Default)"
                                                    CoffeeSortOption.ORIGIN_COUNTRY -> "Origin Country"
                                                    CoffeeSortOption.REGION -> "Region"
                                                    CoffeeSortOption.VARIETY -> "Variety"
                                                    CoffeeSortOption.PROCESS -> "Process"
                                                },
                                                color = if (isSelected) optTheme.textColor else CoffeeText,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                        if (isSelected) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = if (sortAscending) "A → Z ↑" else "Z → A ↓",
                                                fontSize = 11.sp,
                                                color = optTheme.textColor,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    if (isSelected) {
                                        viewModel.toggleSortAscending()
                                    } else {
                                        viewModel.setSortOption(option)
                                    }
                                    sortDropdownExpanded = false
                                },
                                modifier = Modifier.testTag("sort_option_${option.name.lowercase()}")
                            )
                        }
                    }
                }
            }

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

            // Main List Area
            if (coffees.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No coffees match that search.",
                            color = CoffeeTextMuted,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                viewModel.setSearchQuery("")
                                viewModel.setRoasterFilter("All")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                        ) {
                            Text("Clear filter & search", color = CoffeePrimary)
                        }
                    }
                }
            } else if (viewMode == ViewMode.CARDS) {
                // Group items based on active sort option (case-insensitive to match sort order)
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

                val localCardsListState = rememberLazyListState()

                // Ensure the list scroll stays at the very top whenever sort option, direction, or roaster filter changes
                LaunchedEffect(sortOption, sortAscending, filterRoaster) {
                    localCardsListState.scrollToItem(0)
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = localCardsListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 22.dp, bottom = navBarPadding + 80.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    items(
                        count = groupedList.size,
                        key = { index ->
                            when (val item = groupedList[index]) {
                                is CardListItem.Header -> "header_${index}_${item.title}"
                                is CardListItem.Item -> "coffee_${item.coffeeWithRecipes.coffee.id}"
                            }
                        }
                    ) { index ->
                        val listItem = groupedList[index]
                        when (listItem) {
                            is CardListItem.Header -> {
                                val roasterObj = listItem.roaster?.let { rName -> roasters.find { it.name == rName } }
                                val sortTheme = getSortOptionTheme(sortOption, roasterObj)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(sortTheme.backgroundColor, shape = RoundedCornerShape(8.dp))
                                        .border(1.dp, sortTheme.borderColor, shape = RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (sortOption == CoffeeSortOption.ROASTER_DEFAULT) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_roaster_oven),
                                                contentDescription = "Roaster",
                                                tint = sortTheme.textColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        } else {
                                            val icon = when (sortOption) {
                                                CoffeeSortOption.ORIGIN_COUNTRY -> Icons.Default.Public
                                                CoffeeSortOption.REGION -> Icons.Default.Place
                                                CoffeeSortOption.VARIETY -> Icons.Default.Spa
                                                CoffeeSortOption.PROCESS -> Icons.Default.Science
                                                CoffeeSortOption.ROASTER_DEFAULT -> null
                                            }
                                            if (icon != null) {
                                                Icon(icon, contentDescription = null, tint = sortTheme.textColor, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                        }
                                        Text(
                                            text = listItem.title.uppercase(),
                                            color = sortTheme.textColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            is CardListItem.Item -> {
                                val cwr = listItem.coffeeWithRecipes
                                val roasterObj = roasters.find { it.name == cwr.coffee.roaster }
                                CoffeeCard(
                                    coffeeWithRecipes = cwr,
                                    roasterEntity = roasterObj,
                                    allRoasters = roasters,
                                    onUpdateCoffeeField = { id, field, value ->
                                        viewModel.updateCoffeeField(id, field, value)
                                    },
                                    onUpdateRecipeField = { cId, rId, field, value ->
                                        viewModel.updateRecipeField(cId, rId, field, value)
                                    },
                                    onAddRecipe = { cId ->
                                        viewModel.addRecipe(cId)
                                    },
                                    onDeleteRecipe = { cId, rId ->
                                        viewModel.deleteRecipe(cId, rId)
                                    },
                                    onDeleteCoffee = { cId ->
                                        viewModel.deleteCoffee(cId)
                                    },
                                    onCopyCoffee = { coffee, recipe ->
                                        viewModel.openCopyModal(coffee, recipe)
                                    },
                                    onOpenKnowledge = { targetCoffee ->
                                        knowledgeTargetCoffee = targetCoffee
                                        knowledgeInitialTab = com.example.ui.dialogs.KnowledgeTab.ORIGINS
                                        isCoffeeKnowledgeOpen = true
                                    },
                                    onUpdateCoffeeOrigin = { id, country, zone ->
                                        viewModel.updateCoffeeOrigin(id, country, zone)
                                    },
                                    onCustomRegionAdded = { country, region ->
                                        viewModel.addCustomRegion(country, region)
                                    }
                                )
                            }
                        }
                    }
                }

                FastScroller(
                        state = localCardsListState,
                        itemCount = groupedList.size,
                        getSectionTitle = { index ->
                            if (index in groupedList.indices) {
                                when (val listItem = groupedList[index]) {
                                    is CardListItem.Header -> listItem.title
                                    is CardListItem.Item -> when (sortOption) {
                                        CoffeeSortOption.ROASTER_DEFAULT -> listItem.coffeeWithRecipes.coffee.roaster
                                        CoffeeSortOption.ORIGIN_COUNTRY -> listItem.coffeeWithRecipes.coffee.originCountry.ifBlank { "Unknown Origin" }
                                        CoffeeSortOption.REGION -> listItem.coffeeWithRecipes.coffee.region.ifBlank { "Unknown Region" }
                                        CoffeeSortOption.VARIETY -> listItem.coffeeWithRecipes.coffee.variety.ifBlank { "Unknown Variety" }
                                        CoffeeSortOption.PROCESS -> listItem.coffeeWithRecipes.coffee.process.ifBlank { "Unknown Process" }
                                    }
                                }
                            } else ""
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxHeight()
                            .padding(bottom = navBarPadding + 80.dp)
                    )
                }
            } else {
                // Table View with external Excel / CSV export button
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, bottom = navBarPadding + 80.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        CoffeeTableView(
                            coffees = coffees,
                            roasters = roasters,
                            onUpdateCoffeeField = { id, field, value ->
                                viewModel.updateCoffeeField(id, field, value)
                            },
                            onUpdateRecipeField = { cId, rId, field, value ->
                                viewModel.updateRecipeField(cId, rId, field, value)
                            },
                            onAddRecipe = { cId ->
                                viewModel.addRecipe(cId)
                            },
                            onDeleteRecipe = { cId, rId ->
                                viewModel.deleteRecipe(cId, rId)
                            },
                            onCopyCoffee = { coffee, recipe ->
                                viewModel.openCopyModal(coffee, recipe)
                            },
                            onUpdateCoffeeOrigin = { id, country, zone ->
                                viewModel.updateCoffeeOrigin(id, country, zone)
                            },
                            onCustomRegionAdded = { country, region ->
                                viewModel.addCustomRegion(country, region)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Compact Export Button for Excel / CSV in the bottom-left corner
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                exportInitialFormat = "CSV"
                                viewModel.isExportViewerOpen.value = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("btn_export_excel_csv")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = CoffeeOnPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Export Excel / CSV",
                                color = CoffeeOnPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Dialogs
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
            onDismiss = { viewModel.isShareSyncOpen.value = false },
            onDataUpdated = {
                // Flow automatically updates UI
            }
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
            onDismiss = { isRoasterFilterDialogOpen = false }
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
            onSaveNew = { result ->
                viewModel.addCoffeeFromLens(result)
            },
            onUpdateExisting = { coffeeId, result ->
                viewModel.updateCoffeeFromLens(coffeeId, result)
            },
            viewModel = viewModel,
            onCustomRegionAdded = { country, region ->
                viewModel.addCustomRegion(country, region)
            }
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
            onToggleAutoSync = { viewModel.toggleAutoSync(it) },
            onTriggerFullSync = { viewModel.triggerFullDatabaseSync() },
            onSwitchStorageRequested = {
                authViewModel?.resetStorageChoice()
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            },
            onSignOutRequested = {
                authViewModel?.signOut()
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            },
            onOpenShareSync = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
                viewModel.isShareSyncOpen.value = true
            },
            onOpenExportImport = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
                viewModel.isExportViewerOpen.value = true
            },
            onOpenNormalizationHistory = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
                isNormalizationHistoryOpen = true
            },
            onResetDatabase = {
                viewModel.resetToSeedData()
            },
            onDismiss = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            }
        )
    }

    if (isNormalizationHistoryOpen) {
        NormalizationHistoryDialog(
            history = normalizationHistory,
            onRevertItem = { viewModel.revertNormalization(it) },
            onRevertAll = { viewModel.revertAllNormalizations() },
            onDismiss = { isNormalizationHistoryOpen = false }
        )
    }

    if (isCommunityRecipesOpen) {
        CommunityRecipesDialog(
            publicRecipes = filteredPublicRecipes,
            searchQuery = publicSearchQuery,
            onSearchQueryChange = { viewModel.setPublicRecipeSearchQuery(it) },
            onImportRecipe = { recipe ->
                viewModel.importCommunityRecipe(recipe)
            },
            starredRecipeIds = starredPublicRecipeIds,
            onToggleStar = { recipe ->
                viewModel.toggleStarPublicRecipe(recipe)
            },
            currentUserId = activeCloudUserId ?: currentUser?.uid,
            onDeleteRecipe = { recipe ->
                viewModel.deletePublicCommunityRecipe(recipe)
            },
            onDismiss = { viewModel.isCommunityRecipesOpen.value = false }
        )
    }

    if (duplicateRecipeGroups.isNotEmpty()) {
        val totalDuplicateCount = duplicateRecipeGroups.sumOf { it.duplicates.size }
        androidx.compose.material3.AlertDialog(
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
            onDismiss = { isInfoMenuOpen = false },
            onOpenCoffeeKnowledge = {
                isInfoMenuOpen = false
                knowledgeTargetCoffee = null
                knowledgeInitialTab = com.example.ui.dialogs.KnowledgeTab.ORIGINS
                isCoffeeKnowledgeOpen = true
            },
            onOpenEspressoCompass = {
                isInfoMenuOpen = false
                isEspressoCompassOpen = true
            }
        )
    }

    if (isCoffeeKnowledgeOpen) {
        CoffeeKnowledgeDialog(
            initialTab = knowledgeInitialTab,
            targetCoffee = knowledgeTargetCoffee,
            onDismiss = {
                isCoffeeKnowledgeOpen = false
                knowledgeTargetCoffee = null
            }
        )
    }

    if (isEspressoCompassOpen) {
        EspressoCompassDialog(
            onDismiss = { isEspressoCompassOpen = false }
        )
    }
}

data class SortOptionTheme(
    val backgroundColor: Color,
    val borderColor: Color,
    val textColor: Color,
    val label: String
)

fun getSortOptionTheme(
    option: CoffeeSortOption,
    roasterObj: RoasterEntity? = null
): SortOptionTheme {
    return when (option) {
        CoffeeSortOption.ROASTER_DEFAULT -> {
            val chip = parseHexColor(roasterObj?.chipHex, default = Color(0xFFD4A373).copy(alpha = 0.25f))
            val text = parseHexColor(roasterObj?.textHex, default = Color(0xFFFFD180))
            SortOptionTheme(
                backgroundColor = chip,
                borderColor = text.copy(alpha = 0.5f),
                textColor = text,
                label = "Roasters"
            )
        }
        CoffeeSortOption.ORIGIN_COUNTRY -> SortOptionTheme(
            backgroundColor = Color(0xFF003844).copy(alpha = 0.85f),
            borderColor = Color(0xFF00A896),
            textColor = Color(0xFF02C39A),
            label = "Origin Country"
        )
        CoffeeSortOption.REGION -> SortOptionTheme(
            backgroundColor = Color(0xFF2E1065).copy(alpha = 0.85f),
            borderColor = Color(0xFF8338EC),
            textColor = Color(0xFFD8B4FE),
            label = "Region"
        )
        CoffeeSortOption.VARIETY -> SortOptionTheme(
            backgroundColor = Color(0xFF132A13).copy(alpha = 0.85f),
            borderColor = Color(0xFF2D6A4F),
            textColor = Color(0xFF74C69D),
            label = "Variety"
        )
        CoffeeSortOption.PROCESS -> SortOptionTheme(
            backgroundColor = Color(0xFF3F000F).copy(alpha = 0.85f),
            borderColor = Color(0xFFE63946),
            textColor = Color(0xFFFF758F),
            label = "Process"
        )
    }
}

