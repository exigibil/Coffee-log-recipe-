package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.RoasterEntity
import com.example.ui.auth.StorageLocation
import com.example.ui.components.parseHexColor
import com.example.ui.dialogs.formatStopwatchWholeSeconds
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning

@Composable
internal fun CoffeeAppHeaderBar(
    searchQuery: String,
    syncStatus: SyncStatus,
    syncCheckState: SyncCheckState,
    storageLocation: StorageLocation,
    pendingChangesCount: Int,
    stopwatchState: BrewStopwatchState,
    onSearchQueryChange: (String) -> Unit,
    onOpenBaristaChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenAddCoffee: () -> Unit,
    onOpenStopwatch: () -> Unit,
    onOpenInfoMenu: () -> Unit,
    onOpenBrewAnalysis: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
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
                    color = CoffeeText,
                    maxLines = 1
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onOpenBaristaChat,
                    shape = RoundedCornerShape(999.dp),
                    color = CoffeePrimary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .testTag("btn_barista_chat")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_barista),
                            contentDescription = stringResource(id = R.string.barista_chat_cd),
                            tint = CoffeePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                val indicatorColor = when {
                    syncCheckState is SyncCheckState.AttentionNeeded && storageLocation == StorageLocation.FIREBASE -> CoffeeWarning
                    syncStatus == SyncStatus.SYNCED -> CoffeeSuccess
                    syncStatus == SyncStatus.PENDING_CHANGES -> CoffeeWarning
                    syncStatus == SyncStatus.SYNCING -> CoffeePrimary
                    else -> CoffeeTextMuted
                }
                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(999.dp),
                    color = CoffeeSurface,
                    border = BorderStroke(1.dp, CoffeeBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_settings")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(indicatorColor)
                        )
                        Text(
                            text = when (syncStatus) {
                                SyncStatus.SYNCED -> "Settings"
                                SyncStatus.PENDING_CHANGES -> if (pendingChangesCount > 0) "Settings ($pendingChangesCount)" else "Settings"
                                SyncStatus.SYNCING -> "Syncing…"
                                SyncStatus.OFFLINE -> "Settings"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeText
                        )
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings & Sync Status",
                            modifier = Modifier.size(16.dp),
                            tint = CoffeePrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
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
                                onClick = { onSearchQueryChange("") },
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

            Surface(
                onClick = onOpenCommunity,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("btn_community_near_search"),
                shape = RoundedCornerShape(10.dp),
                color = CoffeeSurface,
                border = BorderStroke(1.dp, CoffeeBorder)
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

        val navScrollState = rememberScrollState()
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = CoffeeSurfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, CoffeeBorder)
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
                        Button(
                            onClick = onOpenAddCoffee,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_add_coffee")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeOnPrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        val timerActive = stopwatchState.isRunning || stopwatchState.elapsedMs > 0L
                        Button(
                            onClick = onOpenStopwatch,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerActive) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (timerActive) CoffeePrimary else CoffeeBorder
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("btn_brew_stopwatch")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Brew Stopwatch",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (timerActive) formatStopwatchWholeSeconds(stopwatchState.elapsedMs) else "Timer",
                                color = if (timerActive) CoffeePrimary else CoffeeText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = onOpenInfoMenu,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurface),
                            border = BorderStroke(1.dp, CoffeeBorder),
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

                        Button(
                            onClick = onOpenBrewAnalysis,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurface),
                            border = BorderStroke(1.dp, CoffeeBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("btn_brew_analysis")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = "Brew Analysis Scatter Plot",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Analysis", color = CoffeeText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }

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
}

@Composable
internal fun CoffeeFilterAndSortBar(
    filterRoaster: String,
    sortOption: CoffeeSortOption,
    sortAscending: Boolean,
    viewMode: ViewMode,
    isDarkMode: Boolean,
    filteredCount: Int,
    totalCount: Int,
    searchQuery: String,
    onOpenRoasterFilter: () -> Unit,
    onOpenManageRoasters: () -> Unit,
    onSetSortOption: (CoffeeSortOption) -> Unit,
    onToggleSortAscending: () -> Unit,
    onResetSort: () -> Unit,
    onSetViewMode: (ViewMode) -> Unit
) {
    var sortDropdownExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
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
                    .weight(1f, fill = false)
                    .clickable { onOpenRoasterFilter() }
                    .padding(start = 7.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                    .testTag("filter_roaster_dropdown"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Tune,
                    contentDescription = null,
                    tint = if (filterRoaster == "All") CoffeeTextSecondary else CoffeePrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (filterRoaster == "All") "Roasters" else filterRoaster,
                    fontSize = 11.sp,
                    color = if (filterRoaster == "All") CoffeeText else CoffeePrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 88.dp)
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary, modifier = Modifier.size(15.dp))
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(CoffeeBorder)
            )

            IconButton(
                onClick = onOpenManageRoasters,
                modifier = Modifier
                    .size(30.dp)
                    .testTag("btn_manage_roasters")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add or Manage Roasters",
                    tint = CoffeePrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.05f, fill = true))

        Box {
            val currentTheme = getSortOptionTheme(sortOption, isDarkMode = isDarkMode)
            Row(
                modifier = Modifier
                    .background(currentTheme.backgroundColor, RoundedCornerShape(8.dp))
                    .border(1.dp, currentTheme.borderColor, RoundedCornerShape(8.dp))
                    .clickable { sortDropdownExpanded = true }
                    .padding(horizontal = 7.dp, vertical = 6.dp)
                    .testTag("btn_sort"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (sortOption == CoffeeSortOption.ROASTER_DEFAULT) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_roaster_oven),
                        contentDescription = "Sort coffees",
                        tint = currentTheme.textColor,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Icon(
                        imageVector = sortCriterionIcon(sortOption),
                        contentDescription = "Sort coffees",
                        tint = currentTheme.textColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when (sortOption) {
                        CoffeeSortOption.ROASTER_DEFAULT -> "Roaster"
                        CoffeeSortOption.ORIGIN_COUNTRY -> "Origin"
                        CoffeeSortOption.REGION -> "Region"
                        CoffeeSortOption.VARIETY -> "Variety"
                        CoffeeSortOption.PROCESS -> "Process"
                    },
                    fontSize = 11.sp,
                    color = currentTheme.textColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = currentTheme.textColor.copy(alpha = 0.8f),
                    modifier = Modifier.size(15.dp)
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
                        onResetSort()
                        sortDropdownExpanded = false
                    },
                    modifier = Modifier.testTag("sort_option_reset")
                )

                HorizontalDivider(color = CoffeeBorder)

                CoffeeSortOption.entries.forEach { option ->
                    val isSelected = sortOption == option
                    val optTheme = getSortOptionTheme(option, isDarkMode = isDarkMode)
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
                                            Icon(sortCriterionIcon(option), contentDescription = null, tint = optTheme.textColor, modifier = Modifier.size(14.dp))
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
                            if (isSelected) onToggleSortAscending() else onSetSortOption(option)
                            sortDropdownExpanded = false
                        },
                        modifier = Modifier.testTag("sort_option_${option.name.lowercase()}")
                    )
                }
            }
        }

        val activeTheme = getSortOptionTheme(sortOption, isDarkMode = isDarkMode)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .background(activeTheme.backgroundColor, RoundedCornerShape(8.dp))
                    .border(1.dp, activeTheme.borderColor, RoundedCornerShape(8.dp))
                    .clickable { onToggleSortAscending() }
                    .padding(horizontal = 7.dp, vertical = 6.dp)
                    .testTag("active_sort_bar"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = "Toggle sort direction",
                    tint = activeTheme.textColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (sortAscending) "A→Z" else "Z→A",
                    fontSize = 11.sp,
                    color = activeTheme.textColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (sortOption != CoffeeSortOption.ROASTER_DEFAULT || !sortAscending) {
                Spacer(modifier = Modifier.width(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { onResetSort() }
                        .padding(2.dp)
                        .testTag("btn_reset_sort")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Reset Sort",
                        tint = activeTheme.borderColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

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
                    onSetViewMode(if (isTable) ViewMode.CARDS else ViewMode.TABLE)
                }
                .padding(horizontal = 7.dp, vertical = 6.dp)
                .testTag(if (isTable) "toggle_cards_view" else "toggle_table_view"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isTable) Icons.Default.ViewAgenda else Icons.Default.ViewHeadline,
                contentDescription = if (isTable) "Switch to Cards View" else "Switch to Table View",
                tint = if (isTable) CoffeePrimary else CoffeeTextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = if (isTable) "Cards" else "Table",
                fontSize = 11.sp,
                color = if (isTable) CoffeePrimary else CoffeeText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .testTag("coffee_sum_row"),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isFiltered = filterRoaster != "All" || searchQuery.isNotBlank()
        val sumLabel = if (isFiltered) {
            "$filteredCount of $totalCount ${if (totalCount == 1) "coffee" else "coffees"}"
        } else {
            "$filteredCount ${if (filteredCount == 1) "coffee" else "coffees"} in database"
        }
        Text(
            text = sumLabel,
            fontSize = 12.sp,
            color = CoffeeTextMuted,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.testTag("text_database_coffee_sum")
        )
    }
}

internal fun sortCriterionIcon(sortOption: CoffeeSortOption) = when (sortOption) {
    CoffeeSortOption.ORIGIN_COUNTRY -> Icons.Default.Public
    CoffeeSortOption.REGION -> Icons.Default.Place
    CoffeeSortOption.VARIETY -> Icons.Default.Spa
    CoffeeSortOption.PROCESS -> Icons.Default.Science
    CoffeeSortOption.ROASTER_DEFAULT -> Icons.Default.Sort
}

data class SortOptionTheme(
    val backgroundColor: Color,
    val borderColor: Color,
    val textColor: Color,
    val label: String
)

fun getSortOptionTheme(
    option: CoffeeSortOption,
    roasterObj: RoasterEntity? = null,
    isDarkMode: Boolean = true
): SortOptionTheme {
    return when (option) {
        CoffeeSortOption.ROASTER_DEFAULT -> {
            if (isDarkMode || roasterObj != null) {
                val chip = parseHexColor(
                    roasterObj?.chipHex,
                    default = if (isDarkMode) Color(0xFFD4A373).copy(alpha = 0.25f) else Color(0xFFEEE2D3)
                )
                val text = parseHexColor(
                    roasterObj?.textHex,
                    default = if (isDarkMode) Color(0xFFFFD180) else Color(0xFF6B3E07)
                )
                SortOptionTheme(
                    backgroundColor = chip,
                    borderColor = text.copy(alpha = 0.5f),
                    textColor = text,
                    label = "Roasters"
                )
            } else {
                SortOptionTheme(
                    backgroundColor = Color(0xFFF3E4D2),
                    borderColor = Color(0xFFB3742C),
                    textColor = Color(0xFF6E3C05),
                    label = "Roasters"
                )
            }
        }
        CoffeeSortOption.ORIGIN_COUNTRY -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF003844).copy(alpha = 0.85f),
                borderColor = Color(0xFF00A896),
                textColor = Color(0xFF02C39A),
                label = "Origin Country"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFDDF3F0),
                borderColor = Color(0xFF0F766E),
                textColor = Color(0xFF0B524C),
                label = "Origin Country"
            )
        }
        CoffeeSortOption.REGION -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF2E1065).copy(alpha = 0.85f),
                borderColor = Color(0xFF8338EC),
                textColor = Color(0xFFD8B4FE),
                label = "Region"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFEDE4FA),
                borderColor = Color(0xFF7C3AED),
                textColor = Color(0xFF4C1D95),
                label = "Region"
            )
        }
        CoffeeSortOption.VARIETY -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF132A13).copy(alpha = 0.85f),
                borderColor = Color(0xFF2D6A4F),
                textColor = Color(0xFF74C69D),
                label = "Variety"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFE0F2E9),
                borderColor = Color(0xFF2D6A4F),
                textColor = Color(0xFF1B4332),
                label = "Variety"
            )
        }
        CoffeeSortOption.PROCESS -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF3F000F).copy(alpha = 0.85f),
                borderColor = Color(0xFFE63946),
                textColor = Color(0xFFFF758F),
                label = "Process"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFFBE4E8),
                borderColor = Color(0xFFBE123C),
                textColor = Color(0xFF881337),
                label = "Process"
            )
        }
    }
}
