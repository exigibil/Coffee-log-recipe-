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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.RoasterChip
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.SearchUtils

@Composable
fun ManageRoastersDialog(
    roasters: List<RoasterEntity>,
    coffees: List<CoffeeWithRecipes>,
    onAddRoaster: (String) -> Unit,
    onRenameRoaster: (oldName: String, newName: String) -> Unit,
    onDeleteRoaster: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newRoasterName by remember { mutableStateOf("") }
    var renamingRoaster by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var roasterSearch by remember { mutableStateOf("") }
    var confirmDeleteRoaster by remember { mutableStateOf<String?>(null) }

    val filteredRoasters = remember(roasters, roasterSearch) {
        if (roasterSearch.isBlank()) roasters
        else roasters.filter { SearchUtils.matches(it.name, roasterSearch) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Text(
                text = "Manage Roasters",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Tap a roaster name to rename it — all coffees using it will update. Renaming to an existing roaster merges the two. Deleting moves its coffees to \"Unlabeled\".",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // FIXED SEARCH BAR ON TOP
                OutlinedTextField(
                    value = roasterSearch,
                    onValueChange = { roasterSearch = it },
                    placeholder = {
                        Text(
                            text = "Filter roasters list…",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(androidx.compose.material.icons.Icons.Default.Close, contentDescription = null, tint = CoffeeTextSecondary, modifier = Modifier.size(0.dp)) // spacer placeholder
                    },
                    trailingIcon = {
                        if (roasterSearch.isNotBlank()) {
                            IconButton(onClick = { roasterSearch = "" }, modifier = Modifier.size(20.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = CoffeeTextSecondary, modifier = Modifier.size(14.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("manage_roasters_search_bar"),
                    colors = coffeeTextFieldColors()
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    items(filteredRoasters, key = { it.name }) { roaster ->
                        val count = coffees.count { it.coffee.roaster == roaster.name }
                        val isRenaming = renamingRoaster == roaster.name

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isRenaming) {
                                OutlinedTextField(
                                    value = renameInput,
                                    onValueChange = { renameInput = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    colors = coffeeTextFieldColors()
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        if (renameInput.isNotBlank() && renameInput.trim() != roaster.name) {
                                            onRenameRoaster(roaster.name, renameInput.trim())
                                        }
                                        renamingRoaster = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                                ) {
                                    Text("Save", color = CoffeeBackground, fontSize = 12.sp)
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            renamingRoaster = roaster.name
                                            renameInput = roaster.name
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RoasterChip(roasterName = roaster.name, roaster = roaster)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "$count coffee${if (count == 1) "" else "s"}",
                                        fontSize = 12.sp,
                                        color = CoffeeTextMuted
                                    )
                                }

                                if (roaster.name != "Unlabeled") {
                                    if (confirmDeleteRoaster == roaster.name) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Button(
                                                onClick = {
                                                    confirmDeleteRoaster = null
                                                    onDeleteRoaster(roaster.name)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger)
                                            ) {
                                                Text("Confirm", fontSize = 11.sp, color = CoffeeText)
                                            }
                                            TextButton(onClick = { confirmDeleteRoaster = null }) {
                                                Text("Cancel", fontSize = 11.sp, color = CoffeeTextSecondary)
                                            }
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { confirmDeleteRoaster = roaster.name },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Delete roaster",
                                                tint = CoffeeDanger.copy(alpha = 0.8f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Add New Roaster Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newRoasterName,
                        onValueChange = { newRoasterName = it },
                        placeholder = { Text("New roaster name", color = CoffeeTextMuted) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_new_roaster_name"),
                        singleLine = true,
                        colors = coffeeTextFieldColors()
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val trimmed = newRoasterName.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddRoaster(trimmed)
                                newRoasterName = ""
                            }
                        },
                        modifier = Modifier.testTag("btn_add_roaster_confirm"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                    ) {
                        Text("Add", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeeBackground)
            ) {
                Text("Done", color = CoffeeText)
            }
        }
    )
}
