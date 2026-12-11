package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@OptIn(ExperimentalLayoutApi::class)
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

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        FlowRow(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterVertically)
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
                        modifier = Modifier.widthIn(max = 104.dp)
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

            Box(modifier = Modifier.align(Alignment.CenterVertically)) {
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
        Row(
            modifier = Modifier.align(Alignment.CenterVertically),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                .align(Alignment.CenterVertically)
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
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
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
}
