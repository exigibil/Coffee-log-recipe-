package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.SearchUtils
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun VarietySelectorDialog(
    initialVariety: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    CoffeeVarietyManager.init(context)

    var availableVarieties by remember {
        mutableStateOf(CoffeeVarietyManager.getAllVarieties(context))
    }

    // Split initial text into individual varieties
    val selectedVarieties = remember {
        val initialList = initialVariety.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        mutableStateListOf<String>().apply { addAll(initialList) }
    }

    var searchQuery by remember { mutableStateOf("") }
    var newVarietyInput by remember { mutableStateOf("") }
    var showAddCustomInput by remember { mutableStateOf(false) }

    val filteredVarieties = remember(availableVarieties, searchQuery) {
        if (searchQuery.isBlank()) {
            availableVarieties
        } else {
            availableVarieties.filter { SearchUtils.matches(it, searchQuery) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Spa,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Select Coffee Varieties",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text(
                    text = "Select one or more varieties (separated by comma), or add a custom variety to store in the app.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Selected Varieties Chips
                if (selectedVarieties.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        selectedVarieties.forEach { v ->
                            Box(
                                modifier = Modifier
                                    .background(CoffeePrimary.copy(alpha = 0.15f), RoundedCornerShape(999.dp))
                                    .border(1.dp, CoffeePrimary.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = v,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CoffeePrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove $v",
                                        tint = CoffeePrimary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { selectedVarieties.remove(v) }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Search box
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search variety (e.g. Geisha, Bourbon…)",
                            color = CoffeeTextMuted,
                            fontSize = 11.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextMuted, modifier = Modifier.size(16.dp))
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = CoffeeTextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_variety_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CoffeeBackground,
                        unfocusedContainerColor = CoffeeBackground,
                        focusedBorderColor = CoffeePrimary,
                        unfocusedBorderColor = CoffeeBorder,
                        focusedTextColor = CoffeeText,
                        unfocusedTextColor = CoffeeText
                    ),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Custom variety entry
                if (showAddCustomInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newVarietyInput,
                            onValueChange = { newVarietyInput = it },
                            placeholder = { Text("New variety name", color = CoffeeTextMuted, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_custom_variety"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CoffeeBackground,
                                unfocusedContainerColor = CoffeeBackground,
                                focusedBorderColor = CoffeePrimary,
                                unfocusedBorderColor = CoffeeBorder,
                                focusedTextColor = CoffeeText,
                                unfocusedTextColor = CoffeeText
                            ),
                            shape = RoundedCornerShape(8.dp)
                        )
                        Button(
                            onClick = {
                                val trimmed = newVarietyInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    val saved = CoffeeVarietyManager.addCustomVariety(context, trimmed)
                                    availableVarieties = CoffeeVarietyManager.getAllVarieties(context)
                                    if (!selectedVarieties.contains(saved)) {
                                        selectedVarieties.add(saved)
                                    }
                                    newVarietyInput = ""
                                    showAddCustomInput = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_save_custom_variety")
                        ) {
                            Text("Save", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showAddCustomInput = true }
                            .padding(vertical = 4.dp)
                            .testTag("btn_add_custom_variety_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add custom variety (saves to app)",
                            fontSize = 12.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Varieties List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .background(CoffeeBackground, RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                ) {
                    if (filteredVarieties.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No varieties found. Add it using the option above!",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted
                                )
                            }
                        }
                    } else {
                        items(filteredVarieties, key = { it }) { varietyName ->
                            val isChecked = selectedVarieties.any { it.equals(varietyName, ignoreCase = true) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isChecked) {
                                            selectedVarieties.removeAll { it.equals(varietyName, ignoreCase = true) }
                                        } else {
                                            selectedVarieties.add(varietyName)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (!selectedVarieties.contains(varietyName)) {
                                                selectedVarieties.add(varietyName)
                                            }
                                        } else {
                                            selectedVarieties.removeAll { it.equals(varietyName, ignoreCase = true) }
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = CoffeePrimary,
                                        uncheckedColor = CoffeeTextMuted,
                                        checkmarkColor = CoffeeBackground
                                    ),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = varietyName,
                                    fontSize = 13.sp,
                                    color = if (isChecked) CoffeePrimary else CoffeeText,
                                    fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = selectedVarieties.joinToString(", ")
                    onConfirm(result)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("btn_confirm_varieties")
            ) {
                Text("Done", color = CoffeeBackground, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}
