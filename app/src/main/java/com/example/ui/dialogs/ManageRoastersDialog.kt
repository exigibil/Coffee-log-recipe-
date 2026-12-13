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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.sortedUnlabeledFirst
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.components.CoffeeSearchBar
import com.example.ui.components.RoasterChip
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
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
        val sorted = roasters.sortedUnlabeledFirst()
        if (roasterSearch.isBlank()) sorted
        else sorted.filter { SearchUtils.matches(it.name, roasterSearch) }
    }

    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = Modifier.testTag("dialog_manage_roasters"),
        title = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("row_manage_roasters_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Manage Roasters",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeeBackground),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("btn_manage_roasters_done")
                ) {
                    Text("Done", color = CoffeeText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Tap a roaster to rename or merge. Deleting moves its coffees to \"Unlabeled\".",
                    fontSize = 11.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 14.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                CoffeeSearchBar(
                    query = roasterSearch,
                    onQueryChange = { roasterSearch = it },
                    placeholder = "Filter roasters list…",
                    inputTestTag = "manage_roasters_search_bar",
                    containerColor = CoffeeSurfaceVariant,
                    height = 40.dp,
                    centeredPlaceholder = true,
                    placeholderFontSize = 12.sp,
                    clearContentDescription = "Clear"
                )

                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filteredRoasters, key = { it.name }) { roaster ->
                        val count = coffees.count { it.coffee.roaster == roaster.name }
                        val isRenaming = renamingRoaster == roaster.name

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isRenaming) {
                                CompactRoasterInput(
                                    value = renameInput,
                                    onValueChange = { renameInput = it },
                                    placeholder = "Roaster name",
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        if (renameInput.isNotBlank() && renameInput.trim() != roaster.name) {
                                            onRenameRoaster(roaster.name, renameInput.trim())
                                        }
                                        renamingRoaster = null
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                                ) {
                                    Text("Save", color = CoffeeBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "$count coffee${if (count == 1) "" else "s"}",
                                        fontSize = 11.sp,
                                        color = CoffeeTextMuted,
                                        maxLines = 1
                                    )
                                }

                                if (roaster.name != "Unlabeled") {
                                    if (confirmDeleteRoaster == roaster.name) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Button(
                                                onClick = {
                                                    confirmDeleteRoaster = null
                                                    onDeleteRoaster(roaster.name)
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.heightIn(min = 32.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger)
                                            ) {
                                                Text("Confirm", fontSize = 11.sp, color = CoffeeText)
                                            }
                                            TextButton(
                                                onClick = { confirmDeleteRoaster = null },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                modifier = Modifier.heightIn(min = 32.dp)
                                            ) {
                                                Text("Cancel", fontSize = 11.sp, color = CoffeeTextSecondary)
                                            }
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { confirmDeleteRoaster = roaster.name },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Delete roaster",
                                                tint = CoffeeDanger.copy(alpha = 0.8f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactRoasterInput(
                        value = newRoasterName,
                        onValueChange = { newRoasterName = it },
                        placeholder = "New roaster name",
                        modifier = Modifier.weight(1f),
                        inputTestTag = "input_new_roaster_name"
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
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("btn_add_roaster_confirm"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                    ) {
                        Text("Add", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    )
}

@Composable
private fun CompactRoasterInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null
) {
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = CoffeeTextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = CoffeeText, fontSize = 13.sp),
            cursorBrush = SolidColor(CoffeePrimary),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
        )
    }
}
