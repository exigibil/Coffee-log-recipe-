package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.example.data.origin.CoffeeCountries
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun RegionDropdownField(
    selectedCountry: String,
    selectedRegion: String,
    onRegionSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "dropdown_origin_zone",
    placeholder: String = "Select region",
    onRequireCountryFirst: (() -> Unit)? = null,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null,
    compact: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    var showCustomRegionDialog by remember { mutableStateOf(false) }
    var customRegionText by remember(selectedRegion) { mutableStateOf(selectedRegion) }
    var customRegionVersion by remember { mutableStateOf(0) }
    val customRegionsMap by CoffeeCountries.customRegionsFlow.collectAsState()

    val regionInfos = remember(selectedCountry, expanded, customRegionVersion, customRegionsMap) {
        CoffeeCountries.regionsForCountry(selectedCountry)
    }
    val hasCountry = selectedCountry.isNotBlank()

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 34.dp else 48.dp)
                .background(
                    if (hasCountry) CoffeeBackground else CoffeeBackground.copy(alpha = 0.5f),
                    RoundedCornerShape(8.dp)
                )
                .border(
                    1.dp,
                    if (selectedRegion.isNotBlank()) CoffeePrimary.copy(alpha = 0.6f) else CoffeeBorder,
                    RoundedCornerShape(8.dp)
                )
                .clickable {
                    if (hasCountry) {
                        expanded = true
                    } else {
                        onRequireCountryFirst?.invoke()
                        expanded = true
                    }
                }
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 6.dp else 8.dp)
                .testTag(testTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    selectedRegion.isNotBlank() -> selectedRegion
                    !hasCountry -> "Country first"
                    else -> placeholder
                },
                color = when {
                    selectedRegion.isNotBlank() -> CoffeeText
                    !hasCountry -> CoffeeTextMuted.copy(alpha = 0.8f)
                    else -> CoffeeTextMuted
                },
                fontSize = if (compact) 11.5.sp else 12.sp,
                fontWeight = if (selectedRegion.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select region",
                tint = if (hasCountry) CoffeeTextSecondary else CoffeeTextMuted,
                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(CoffeeSurfaceVariant)
                .heightIn(max = 320.dp)
        ) {
            if (!hasCountry) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Choose a country first",
                            color = CoffeePrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    },
                    onClick = { expanded = false }
                )
            } else {
                if (selectedRegion.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("Clear region", color = CoffeeTextMuted, fontSize = 12.sp) },
                        onClick = {
                            expanded = false
                            onRegionSelected("")
                        }
                    )
                    HorizontalDivider(color = CoffeeBorder)
                }

                if (regionInfos.isEmpty()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "No Atlas regions listed for $selectedCountry",
                                color = CoffeeTextMuted,
                                fontSize = 11.sp
                            )
                        },
                        enabled = false,
                        onClick = {}
                    )
                } else {
                    regionInfos.forEach { info ->
                        val isSelected = info.canonicalName.equals(selectedRegion, ignoreCase = true)
                        val regionSlug = info.canonicalName.lowercase().replace(" ", "_")
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = info.canonicalName,
                                            color = if (isSelected) CoffeePrimary else CoffeeText,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                        if (info.isCustom) {
                                            Box(
                                                modifier = Modifier
                                                    .background(CoffeePrimary.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                                    .border(0.5.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = "Custom",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CoffeePrimary
                                                )
                                            }
                                        }
                                    }
                                    if (info.aliases.isNotEmpty()) {
                                        Text(
                                            text = info.aliases.take(3).joinToString(", "),
                                            color = CoffeeTextMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            trailingIcon = if (info.isCustom) {
                                {
                                    IconButton(
                                        onClick = {
                                            val canonicalCountry = CoffeeCountries.findCountry(selectedCountry)?.canonicalName
                                                ?: selectedCountry
                                            val removed = CoffeeCountries.unregisterCustomRegion(
                                                canonicalCountry,
                                                info.canonicalName
                                            )
                                            customRegionVersion++
                                            if (selectedRegion.equals(info.canonicalName, ignoreCase = true)) {
                                                onRegionSelected("")
                                            }
                                            onCustomRegionDeleted?.invoke(
                                                removed?.first ?: canonicalCountry,
                                                removed?.second ?: info.canonicalName
                                            )
                                        },
                                        modifier = Modifier.testTag("btn_delete_region_$regionSlug")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete region ${info.canonicalName}",
                                            tint = CoffeeDanger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else null,
                            onClick = {
                                expanded = false
                                onRegionSelected(info.canonicalName)
                            },
                            modifier = Modifier.testTag("region_option_$regionSlug")
                        )
                    }
                }

                HorizontalDivider(color = CoffeeBorder)
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Type custom region…", color = CoffeePrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    },
                    onClick = {
                        expanded = false
                        customRegionText = selectedRegion
                        showCustomRegionDialog = true
                    },
                    modifier = Modifier.testTag("region_option_custom")
                )
            }
        }
    }

    if (showCustomRegionDialog) {
        AlertDialog(
            onDismissRequest = { showCustomRegionDialog = false },
            containerColor = CoffeeSurface,
            title = {
                Text(
                    text = if (selectedCountry.isNotBlank()) "Custom Region in $selectedCountry" else "Custom Region",
                    color = CoffeeText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = customRegionText,
                        onValueChange = { customRegionText = it },
                        placeholder = { Text("Enter region name", color = CoffeeTextMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_custom_region"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CoffeePrimary,
                            unfocusedBorderColor = CoffeeBorder,
                            focusedTextColor = CoffeeText,
                            unfocusedTextColor = CoffeeText,
                            cursorColor = CoffeePrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tip: Atlas aliases (e.g. Sidamo → Sidama) normalize automatically.",
                        color = CoffeeTextMuted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCustomRegionDialog = false
                        val trimmed = customRegionText.trim()
                        if (trimmed.isBlank()) {
                            onRegionSelected("")
                        } else if (selectedCountry.isNotBlank()) {
                            val existingMatch = CoffeeCountries.resolveCanonicalRegionForCountry(selectedCountry, trimmed)
                            if (existingMatch.isNotBlank()) {
                                onRegionSelected(existingMatch)
                            } else {
                                val registered = CoffeeCountries.registerCustomRegion(selectedCountry, trimmed)
                                val finalName = registered?.second ?: CoffeeCountries.cleanTitleCasePlace(trimmed)
                                if (registered != null) {
                                    customRegionVersion++
                                    onCustomRegionAdded?.invoke(registered.first, registered.second)
                                }
                                onRegionSelected(finalName)
                            }
                        } else {
                            onRegionSelected(CoffeeCountries.cleanTitleCasePlace(trimmed))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    modifier = Modifier.testTag("btn_confirm_custom_region")
                ) {
                    Text("Save", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomRegionDialog = false }) {
                    Text("Cancel", color = CoffeeTextSecondary)
                }
            }
        )
    }
}
