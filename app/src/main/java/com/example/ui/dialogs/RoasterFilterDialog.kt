package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.SearchUtils
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.RoasterChip
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun RoasterFilterDialog(
    selectedRoaster: String,
    allRoasters: List<RoasterEntity>,
    allCoffees: List<CoffeeWithRecipes>,
    onSelectRoaster: (String) -> Unit,
    onOpenManageRoasters: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    // Combine all roasters from database entity records and existing coffees
    val combinedRoasterNames = remember(allRoasters, allCoffees) {
        val entityNames = allRoasters.map { it.name.trim() }
        val coffeeRoasterNames = allCoffees.map { it.coffee.roaster.trim() }.filter { it.isNotBlank() }
        val combined = (entityNames + coffeeRoasterNames).distinct()
        val unlabeled = combined.filter { it.equals("Unlabeled", ignoreCase = true) }
        val others = combined.filter { !it.equals("Unlabeled", ignoreCase = true) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
        unlabeled + others
    }

    val filteredRoasterNames = remember(combinedRoasterNames, searchQuery) {
        if (searchQuery.isBlank()) combinedRoasterNames
        else combinedRoasterNames.filter { SearchUtils.matches(it, searchQuery) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filter by Roaster",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = CoffeeTextSecondary)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // FIXED ON TOP: Search bar is completely outside the LazyColumn scroll container
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search roasters…",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextSecondary, modifier = Modifier.size(16.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(20.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = CoffeeTextSecondary, modifier = Modifier.size(14.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("roaster_filter_search_input"),
                    textStyle = TextStyle(fontSize = 13.sp, color = CoffeeText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoffeePrimary,
                        unfocusedBorderColor = CoffeeBorder,
                        focusedContainerColor = CoffeeBackground,
                        unfocusedContainerColor = CoffeeBackground,
                        cursorColor = CoffeePrimary
                    ),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Action Bar: Manage Roasters Button & Quick Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenManageRoasters()
                        },
                        modifier = Modifier.testTag("btn_open_manage_from_filter")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ Manage / Add Roasters", color = CoffeePrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    if (selectedRoaster != "All") {
                        TextButton(
                            onClick = {
                                onSelectRoaster("All")
                                onDismiss()
                            }
                        ) {
                            Text("Show All", color = CoffeePrimary, fontSize = 12.sp)
                        }
                    }
                }

                HorizontalDivider(color = CoffeeBorder, modifier = Modifier.padding(vertical = 4.dp))

                // Scrollable List of All Roasters
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .testTag("roaster_filter_list")
                ) {
                    // Option: All Roasters
                    if (searchQuery.isBlank() || SearchUtils.matches("all roasters", searchQuery)) {
                        item(key = "all_roasters_option") {
                            val isSelected = selectedRoaster == "All"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(
                                        if (isSelected) CoffeePrimary.copy(alpha = 0.15f) else CoffeeSurfaceVariant,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) CoffeePrimary else CoffeeBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onSelectRoaster("All")
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("roaster_filter_item_all"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "All Roasters",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) CoffeePrimary else CoffeeText,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "(${allCoffees.size})",
                                        fontSize = 12.sp,
                                        color = CoffeeTextMuted
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = CoffeePrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Roaster items
                    items(filteredRoasterNames, key = { it }) { rName ->
                        val count = allCoffees.count { it.coffee.roaster == rName }
                        val isSelected = selectedRoaster == rName
                        val matchingEntity = allRoasters.find { it.name.equals(rName, ignoreCase = true) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .background(
                                    if (isSelected) CoffeePrimary.copy(alpha = 0.15f) else CoffeeSurfaceVariant,
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) CoffeePrimary else CoffeeBorder,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    onSelectRoaster(rName)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("roaster_filter_item_$rName"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                RoasterChip(roasterName = rName, roaster = matchingEntity)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$count coffee${if (count == 1) "" else "s"}",
                                    fontSize = 11.sp,
                                    color = CoffeeTextMuted
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = CoffeePrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (filteredRoasterNames.isEmpty() && searchQuery.isNotBlank()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No roaster matches \"$searchQuery\"",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeeBackground)
            ) {
                Text("Close", color = CoffeeText)
            }
        }
    )
}
