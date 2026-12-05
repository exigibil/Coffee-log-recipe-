package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.sortedUnlabeledFirst
import com.example.ui.components.CompactInputBox
import com.example.ui.components.RoasterChip
import com.example.ui.components.SearchableSelectorDropdownMenu
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun AddCoffeeRoasterAndNameRow(
    roasters: List<RoasterEntity>,
    selectedRoaster: String,
    onSelectRoaster: (String) -> Unit,
    roasterDropdownExpanded: Boolean,
    onRoasterDropdownExpandedChange: (Boolean) -> Unit,
    showNewRoasterInput: Boolean,
    onShowNewRoasterInputChange: (Boolean) -> Unit,
    newRoasterName: String,
    onNewRoasterNameChange: (String) -> Unit,
    onAddNewRoaster: (String) -> Unit,
    coffeeName: String,
    onCoffeeNameChange: (String) -> Unit,
    nameError: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ROASTER",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                AddCoffeeRoasterPickerTrigger(
                    roasters = roasters,
                    selectedRoaster = selectedRoaster,
                    onSelectRoaster = onSelectRoaster,
                    roasterDropdownExpanded = roasterDropdownExpanded,
                    onRoasterDropdownExpandedChange = onRoasterDropdownExpandedChange,
                    onShowNewRoasterInputChange = onShowNewRoasterInputChange,
                    onNewRoasterNameChange = onNewRoasterNameChange
                )
            }

            Column(modifier = Modifier.weight(1.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COFFEE NAME *",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (nameError) CoffeePrimary else CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (nameError) {
                        Text(
                            text = "Required",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                CompactInputBox(
                    value = coffeeName,
                    onValueChange = onCoffeeNameChange,
                    placeholder = "e.g. Kenya Kagumo",
                    fieldTestTag = "input_coffee_name",
                    minHeight = 34.dp
                )
            }
        }

        if (showNewRoasterInput) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactInputBox(
                    value = newRoasterName,
                    onValueChange = onNewRoasterNameChange,
                    placeholder = "New roaster name…",
                    fieldTestTag = "input_add_coffee_new_roaster",
                    minHeight = 34.dp,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val trimmed = newRoasterName.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddNewRoaster(trimmed)
                            onSelectRoaster(trimmed)
                            onNewRoasterNameChange("")
                            onShowNewRoasterInputChange(false)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("btn_confirm_add_coffee_new_roaster")
                ) {
                    Text("Add", color = CoffeeBackground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = { onShowNewRoasterInputChange(false) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel new roaster",
                        tint = CoffeeTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddCoffeeRoasterPickerTrigger(
    roasters: List<RoasterEntity>,
    selectedRoaster: String,
    onSelectRoaster: (String) -> Unit,
    roasterDropdownExpanded: Boolean,
    onRoasterDropdownExpandedChange: (Boolean) -> Unit,
    onShowNewRoasterInputChange: (Boolean) -> Unit,
    onNewRoasterNameChange: (String) -> Unit
) {
    var roasterSearchQuery by remember { mutableStateOf("") }

    val sortedRoasters = remember(roasters) {
        val base = roasters.sortedUnlabeledFirst()
        if (base.any { it.name.trim().equals("Unlabeled", ignoreCase = true) }) {
            base
        } else {
            listOf(
                RoasterEntity(
                    name = "Unlabeled",
                    bgHex = "#2A2A2A",
                    textHex = "#E0E0E0",
                    chipHex = "#3A3A3A",
                    orderIndex = 0
                )
            ) + base
        }
    }

    val filteredRoasters = remember(sortedRoasters, roasterSearchQuery) {
        val q = roasterSearchQuery.trim()
        if (q.isEmpty()) sortedRoasters
        else sortedRoasters.filter { it.name.contains(q, ignoreCase = true) }
    }

    val selectedEntity = remember(sortedRoasters, selectedRoaster) {
        sortedRoasters.firstOrNull { it.name.equals(selectedRoaster, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .background(color = CoffeeBackground, shape = RoundedCornerShape(8.dp))
                .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(8.dp))
                .clickable {
                    roasterSearchQuery = ""
                    onRoasterDropdownExpandedChange(true)
                }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("add_coffee_roaster_select"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoasterChip(
                roasterName = selectedRoaster.ifBlank { "Unlabeled" },
                roaster = selectedEntity,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                compact = true
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select Roaster",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        SearchableSelectorDropdownMenu(
            expanded = roasterDropdownExpanded,
            onDismissRequest = {
                onRoasterDropdownExpandedChange(false)
                roasterSearchQuery = ""
            },
            items = filteredRoasters,
            searchQuery = roasterSearchQuery,
            onSearchQueryChange = { roasterSearchQuery = it },
            isItemSelected = { it.name.equals(selectedRoaster, ignoreCase = true) },
            itemTitle = { it.name },
            onSelectItem = { r ->
                onSelectRoaster(r.name)
                onRoasterDropdownExpandedChange(false)
                onShowNewRoasterInputChange(false)
                roasterSearchQuery = ""
            },
            emptyText = "No matching roaster",
            searchPlaceholder = "Search roaster...",
            searchInputTestTag = "input_add_coffee_roaster_search",
            listTestTag = "add_coffee_roaster_dropdown_list",
            menuModifier = Modifier.width(210.dp),
            listMaxHeight = 164.dp,
            showSearchBar = true,
            searchBarModifier = Modifier.testTag("add_coffee_roaster_search_bar"),
            clearSearchTestTag = "btn_clear_add_coffee_roaster_search",
            itemTestTag = { "add_coffee_roaster_option_${it.name}" },
            footerContent = {
                val queryTrimmed = roasterSearchQuery.trim()
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (queryTrimmed.isNotEmpty() && filteredRoasters.none { it.name.equals(queryTrimmed, ignoreCase = true) }) {
                                    "Add \"$queryTrimmed\""
                                } else {
                                    "Add new roaster…"
                                },
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    onClick = {
                        if (queryTrimmed.isNotEmpty() && filteredRoasters.none { it.name.equals(queryTrimmed, ignoreCase = true) }) {
                            onNewRoasterNameChange(queryTrimmed)
                        }
                        onRoasterDropdownExpandedChange(false)
                        roasterSearchQuery = ""
                        onShowNewRoasterInputChange(true)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("btn_add_coffee_new_roaster")
                )
            }
        )
    }
}
