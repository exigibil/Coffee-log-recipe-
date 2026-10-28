package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.filled.Groups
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CoffeeCard
import com.example.ui.components.CoffeeTableView
import com.example.ui.components.parseHexColor
import com.example.ui.dialogs.AddCoffeeDialog
import com.example.ui.dialogs.BatchLensDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.CopyRecipeDialog
import com.example.ui.dialogs.ManageRoastersDialog
import com.example.ui.dialogs.ShareSyncDialog
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.dialogs.ExportFileViewerDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.StorageLocation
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

    val isAddCoffeeOpen by viewModel.isAddCoffeeOpen.collectAsStateWithLifecycle()
    val isManageRoastersOpen by viewModel.isManageRoastersOpen.collectAsStateWithLifecycle()
    val isLensOpen by viewModel.isLensOpen.collectAsStateWithLifecycle()
    val isBatchLensOpen by viewModel.isBatchLensOpen.collectAsStateWithLifecycle()
    val isShareSyncOpen by viewModel.isShareSyncOpen.collectAsStateWithLifecycle()
    val isExportViewerOpen by viewModel.isExportViewerOpen.collectAsStateWithLifecycle()
    val isCommunityRecipesOpen by viewModel.isCommunityRecipesOpen.collectAsStateWithLifecycle()
    val filteredPublicRecipes by viewModel.filteredPublicRecipes.collectAsStateWithLifecycle()
    val publicSearchQuery by viewModel.publicRecipeSearchQuery.collectAsStateWithLifecycle()
    val copyModalText by viewModel.copyModalText.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val sortAscending by viewModel.sortAscending.collectAsStateWithLifecycle()

    var showResetConfirm by remember { mutableStateOf(false) }
    var roasterFilterDropdownExpanded by remember { mutableStateOf(false) }
    var sortDropdownExpanded by remember { mutableStateOf(false) }

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CoffeeBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.isLensOpen.value = true },
                containerColor = CoffeePrimary,
                contentColor = CoffeeBackground,
                modifier = Modifier
                    .padding(bottom = navBarPadding)
                    .testTag("fab_lens_scanner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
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
                        Text(
                            text = "☕ Coffee Log",
                            fontSize = 22.sp,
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
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search container - full width, fitted for phone screens with clear affordance
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Search coffee, roaster, grind, notes…", color = CoffeeTextMuted, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextSecondary, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { viewModel.setSearchQuery("") },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search", tint = CoffeeTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CoffeeSurface,
                        unfocusedContainerColor = CoffeeSurface,
                        focusedBorderColor = CoffeePrimary,
                        unfocusedBorderColor = CoffeeBorder,
                        focusedTextColor = CoffeeText,
                        unfocusedTextColor = CoffeeText,
                        cursorColor = CoffeePrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Fitted Filter & View Mode Bar (designed for phone screens)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Roaster Filter Dropdown
                        Box {
                            Row(
                                modifier = Modifier
                                    .background(CoffeeSurface, RoundedCornerShape(8.dp))
                                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                    .clickable { roasterFilterDropdownExpanded = true }
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                    .testTag("filter_roaster_dropdown"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (filterRoaster == "All") "All Roasters" else filterRoaster.take(12) + if (filterRoaster.length > 12) "…" else "",
                                    fontSize = 12.sp,
                                    color = if (filterRoaster == "All") CoffeeText else CoffeePrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary, modifier = Modifier.size(16.dp))
                            }

                            DropdownMenu(
                                expanded = roasterFilterDropdownExpanded,
                                onDismissRequest = { roasterFilterDropdownExpanded = false },
                                modifier = Modifier.background(CoffeeSurface)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All roasters (${allCoffeesList.size})", color = if (filterRoaster == "All") CoffeePrimary else CoffeeText) },
                                    onClick = {
                                        viewModel.setRoasterFilter("All")
                                        roasterFilterDropdownExpanded = false
                                    }
                                )
                                roasters.forEach { r ->
                                    val count = allCoffeesList.count { it.coffee.roaster == r.name }
                                    DropdownMenuItem(
                                        text = { Text("${r.name} ($count)", color = if (filterRoaster == r.name) CoffeePrimary else CoffeeText) },
                                        onClick = {
                                            viewModel.setRoasterFilter(r.name)
                                            roasterFilterDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Sort Button & Dropdown
                        Box {
                            val isCustomSort = sortOption != CoffeeSortOption.ROASTER_DEFAULT
                            Row(
                                modifier = Modifier
                                    .background(
                                        if (isCustomSort) CoffeePrimary.copy(alpha = 0.15f) else CoffeeSurface,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (isCustomSort) CoffeePrimary else CoffeeBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { sortDropdownExpanded = true }
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                    .testTag("btn_sort"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sort,
                                    contentDescription = "Sort coffees",
                                    tint = if (isCustomSort) CoffeePrimary else CoffeeTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isCustomSort) {
                                        when (sortOption) {
                                            CoffeeSortOption.ORIGIN_COUNTRY -> "Origin"
                                            CoffeeSortOption.REGION -> "Region"
                                            CoffeeSortOption.VARIETY -> "Variety"
                                            CoffeeSortOption.PROCESS -> "Process"
                                            else -> "Sort"
                                        } + (if (sortAscending) " ↑" else " ↓")
                                    } else "Sort",
                                    fontSize = 12.sp,
                                    color = if (isCustomSort) CoffeePrimary else CoffeeText,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary, modifier = Modifier.size(16.dp))
                            }

                            DropdownMenu(
                                expanded = sortDropdownExpanded,
                                onDismissRequest = { sortDropdownExpanded = false },
                                modifier = Modifier.background(CoffeeSurface)
                            ) {
                                // Reset to Roasters option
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

                                // Sort Options: Default (Roaster), Origin Country, Region, Variety, Process
                                CoffeeSortOption.values().forEach { option ->
                                    val isSelected = sortOption == option
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = when (option) {
                                                        CoffeeSortOption.ROASTER_DEFAULT -> "Roaster (Default)"
                                                        CoffeeSortOption.ORIGIN_COUNTRY -> "Origin Country"
                                                        CoffeeSortOption.REGION -> "Region"
                                                        CoffeeSortOption.VARIETY -> "Variety"
                                                        CoffeeSortOption.PROCESS -> "Process"
                                                    },
                                                    color = if (isSelected) CoffeePrimary else CoffeeText,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                                if (isSelected && option != CoffeeSortOption.ROASTER_DEFAULT) {
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Text(
                                                        text = if (sortAscending) "A → Z ↑" else "Z → A ↓",
                                                        fontSize = 11.sp,
                                                        color = CoffeePrimary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            viewModel.setSortOption(option)
                                            sortDropdownExpanded = false
                                        },
                                        modifier = Modifier.testTag("sort_option_${option.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Community Button - directly visible near Sort button
                        Row(
                            modifier = Modifier
                                .background(CoffeeSurface, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .clickable { viewModel.isCommunityRecipesOpen.value = true }
                                .padding(horizontal = 9.dp, vertical = 9.dp)
                                .testTag("btn_community_near_sort"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = "Community Recipes",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Community",
                                fontSize = 12.sp,
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // View Toggle (Cards vs Table)
                    Row(
                        modifier = Modifier
                            .background(CoffeeSurface, RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                            .padding(2.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.setViewMode(ViewMode.CARDS) },
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    color = if (viewMode == ViewMode.CARDS) CoffeePrimary else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .testTag("toggle_cards_view")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ViewAgenda,
                                contentDescription = "Cards View",
                                tint = if (viewMode == ViewMode.CARDS) CoffeeBackground else CoffeeTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setViewMode(ViewMode.TABLE) },
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    color = if (viewMode == ViewMode.TABLE) CoffeePrimary else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .testTag("toggle_table_view")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ViewHeadline,
                                contentDescription = "Table View",
                                tint = if (viewMode == ViewMode.TABLE) CoffeeBackground else CoffeeTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Action Toolbar Buttons (Horizontal scrollable to fit any phone screen)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { viewModel.isAddCoffeeOpen.value = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_add_coffee")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeBackground)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Coffee", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { viewModel.isLensOpen.value = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_lens_scanner_toolbar")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Lens Scan", color = CoffeePrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { viewModel.isBatchLensOpen.value = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_batch_lens_toolbar")
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Batch Scan", color = CoffeePrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { viewModel.isManageRoastersOpen.value = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_manage_roasters")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeTextSecondary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Roasters", color = CoffeeText, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { sortDropdownExpanded = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sortOption != CoffeeSortOption.ROASTER_DEFAULT) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurfaceVariant
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_sort_toolbar")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sort,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (sortOption != CoffeeSortOption.ROASTER_DEFAULT) CoffeePrimary else CoffeeTextSecondary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (sortOption == CoffeeSortOption.ROASTER_DEFAULT) "Sort" else "Sort: ${sortOption.displayName}",
                            color = if (sortOption != CoffeeSortOption.ROASTER_DEFAULT) CoffeePrimary else CoffeeText,
                            fontSize = 13.sp,
                            fontWeight = if (sortOption != CoffeeSortOption.ROASTER_DEFAULT) FontWeight.Bold else FontWeight.Normal
                        )
                    }

                    Button(
                        onClick = { viewModel.isCommunityRecipesOpen.value = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_community_recipes")
                    ) {
                        Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Community", color = CoffeeText, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { viewModel.isShareSyncOpen.value = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_cloud_sync")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync & Share", color = CoffeeText, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { viewModel.isSettingsOpen.value = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_settings_toolbar")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Settings", color = CoffeeText, fontSize = 13.sp)
                    }

                    if (showResetConfirm) {
                        Button(
                            onClick = {
                                viewModel.resetToSeedData()
                                showResetConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Confirm Reset", color = Color.White, fontSize = 12.sp)
                        }
                        TextButton(onClick = { showResetConfirm = false }) {
                            Text("Cancel", color = CoffeeTextSecondary, fontSize = 12.sp)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeeTextMuted)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset Seed", color = CoffeeTextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Active Sort Indicator Bar with 1-tap Reset
            if (sortOption != CoffeeSortOption.ROASTER_DEFAULT) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("active_sort_bar"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { viewModel.toggleSortAscending() }
                    ) {
                        Icon(
                            imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = "Toggle sort direction",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sorted by: ${sortOption.displayName} (${if (sortAscending) "A → Z" else "Z → A"})",
                            fontSize = 12.sp,
                            color = CoffeeText,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { viewModel.resetSort() }
                            .padding(4.dp)
                            .testTag("btn_reset_sort")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset Sort",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reset to Roasters",
                            fontSize = 12.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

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
                // Group items based on active sort option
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
                        if (groupKey != lastGroupKey) {
                            val roasterName = if (sortOption == CoffeeSortOption.ROASTER_DEFAULT) item.coffee.roaster else null
                            list.add(CardListItem.Header(title = groupKey, roaster = roasterName))
                            lastGroupKey = groupKey
                        }
                        list.add(CardListItem.Item(item))
                    }
                    list
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBarPadding + 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = groupedList,
                        key = {
                            when (it) {
                                is CardListItem.Header -> "header_${it.title}"
                                is CardListItem.Item -> "coffee_${it.coffeeWithRecipes.coffee.id}"
                            }
                        }
                    ) { listItem ->
                        when (listItem) {
                            is CardListItem.Header -> {
                                val roasterObj = listItem.roaster?.let { rName -> roasters.find { it.name == rName } }
                                val chipColor = parseHexColor(roasterObj?.chipHex, default = CoffeePrimary.copy(alpha = 0.2f))
                                val textColor = parseHexColor(roasterObj?.textHex, default = CoffeeText)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(chipColor, shape = RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val icon = when (sortOption) {
                                            CoffeeSortOption.ROASTER_DEFAULT -> null
                                            CoffeeSortOption.ORIGIN_COUNTRY -> Icons.Default.Public
                                            CoffeeSortOption.REGION -> Icons.Default.Place
                                            CoffeeSortOption.VARIETY -> Icons.Default.Spa
                                            CoffeeSortOption.PROCESS -> Icons.Default.Science
                                        }
                                        if (icon != null) {
                                            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = listItem.title.uppercase(),
                                            color = textColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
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
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Table View
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, bottom = navBarPadding + 80.dp)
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
                        }
                    )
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
            onConfirm = { roaster, name, country, zone, farm, process, variety, notes ->
                viewModel.addCoffee(roaster, name, country, zone, farm, process, variety, notes)
            },
            onAddNewRoaster = { newName ->
                viewModel.addRoaster(newName)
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

    if (copyModalText != null) {
        CopyRecipeDialog(
            recipeText = copyModalText!!,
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
            onDismiss = { viewModel.isExportViewerOpen.value = false }
        )
    }

    if (isLensOpen) {
        CoffeeLensDialog(
            allCoffees = allCoffeesList,
            onDismiss = { viewModel.isLensOpen.value = false },
            onOpenBatchScan = {
                viewModel.isLensOpen.value = false
                viewModel.isBatchLensOpen.value = true
            },
            onSaveNew = { result ->
                viewModel.addCoffeeFromLens(result)
            },
            onUpdateExisting = { coffeeId, result ->
                viewModel.updateCoffeeFromLens(coffeeId, result)
            }
        )
    }

    if (isBatchLensOpen) {
        BatchLensDialog(
            onDismiss = { viewModel.isBatchLensOpen.value = false },
            onConfirmImport = { items ->
                viewModel.batchImportCoffees(items)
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
            onOpenExportImport = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
                viewModel.isShareSyncOpen.value = true
            },
            onDismiss = {
                viewModel.isSettingsOpen.value = false
                viewModel.isStorageSettingsOpen.value = false
            }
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
            onDismiss = { viewModel.isCommunityRecipesOpen.value = false }
        )
    }
}
