package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.origin.CoffeeCountries
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun CountryDropdownField(
    selectedCountry: String,
    onCountrySelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "dropdown_origin_country",
    placeholder: String = "Select country"
) {
    var expanded by remember { mutableStateOf(false) }
    var showCustomCountryDialog by remember { mutableStateOf(false) }
    var customCountryText by remember(selectedCountry) { mutableStateOf(selectedCountry) }

    val countries = remember { CoffeeCountries.COUNTRIES.map { it.canonicalName } }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                .border(1.dp, if (selectedCountry.isNotBlank()) CoffeePrimary.copy(alpha = 0.6f) else CoffeeBorder, RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag(testTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedCountry.ifBlank { placeholder },
                color = if (selectedCountry.isNotBlank()) CoffeeText else CoffeeTextMuted,
                fontSize = 12.sp,
                fontWeight = if (selectedCountry.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select country",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(CoffeeSurfaceVariant)
                .heightIn(max = 320.dp)
        ) {
            if (selectedCountry.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("Clear country", color = CoffeeTextMuted, fontSize = 12.sp) },
                    onClick = {
                        expanded = false
                        onCountrySelected("")
                    }
                )
                HorizontalDivider(color = CoffeeBorder)
            }
            countries.forEach { countryName ->
                val isSelected = countryName.equals(selectedCountry, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = countryName,
                            color = if (isSelected) CoffeePrimary else CoffeeText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onCountrySelected(countryName)
                    },
                    modifier = Modifier.testTag("country_option_${countryName.lowercase().replace(" ", "_")}")
                )
            }
            HorizontalDivider(color = CoffeeBorder)
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Custom country…", color = CoffeePrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                onClick = {
                    expanded = false
                    customCountryText = selectedCountry
                    showCustomCountryDialog = true
                },
                modifier = Modifier.testTag("country_option_custom")
            )
        }
    }

    if (showCustomCountryDialog) {
        AlertDialog(
            onDismissRequest = { showCustomCountryDialog = false },
            containerColor = CoffeeSurface,
            title = {
                Text("Custom Country", color = CoffeeText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = customCountryText,
                    onValueChange = { customCountryText = it },
                    placeholder = { Text("Enter country name", color = CoffeeTextMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_country"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoffeePrimary,
                        unfocusedBorderColor = CoffeeBorder,
                        focusedTextColor = CoffeeText,
                        unfocusedTextColor = CoffeeText,
                        cursorColor = CoffeePrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCustomCountryDialog = false
                        val trimmed = customCountryText.trim()
                        val canonical = CoffeeCountries.findCountry(trimmed)?.canonicalName ?: trimmed
                        onCountrySelected(canonical)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                ) {
                    Text("Apply", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomCountryDialog = false }) {
                    Text("Cancel", color = CoffeeTextSecondary)
                }
            }
        )
    }
}

@Composable
fun RegionDropdownField(
    selectedCountry: String,
    selectedRegion: String,
    onRegionSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "dropdown_origin_zone",
    placeholder: String = "Select region",
    onRequireCountryFirst: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var showCustomRegionDialog by remember { mutableStateOf(false) }
    var customRegionText by remember(selectedRegion) { mutableStateOf(selectedRegion) }

    val regionInfos = remember(selectedCountry) {
        CoffeeCountries.regionsForCountry(selectedCountry)
    }
    val hasCountry = selectedCountry.isNotBlank()

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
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
                .padding(horizontal = 10.dp, vertical = 8.dp)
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
                fontSize = 12.sp,
                fontWeight = if (selectedRegion.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select region",
                tint = if (hasCountry) CoffeeTextSecondary else CoffeeTextMuted,
                modifier = Modifier.size(18.dp)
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
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = info.canonicalName,
                                        color = if (isSelected) CoffeePrimary else CoffeeText,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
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
                            onClick = {
                                expanded = false
                                onRegionSelected(info.canonicalName)
                            },
                            modifier = Modifier.testTag("region_option_${info.canonicalName.lowercase().replace(" ", "_")}")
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
                        val resolved = if (selectedCountry.isNotBlank()) {
                            CoffeeCountries.resolveCanonicalRegionForCountry(selectedCountry, trimmed)
                                .ifBlank { trimmed }
                        } else trimmed
                        onRegionSelected(resolved)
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

@Composable
fun CountryRegionEditorDialog(
    initialCountry: String,
    initialRegion: String,
    onDismiss: () -> Unit,
    onConfirm: (country: String, region: String) -> Unit
) {
    var country by remember { mutableStateOf(initialCountry) }
    var region by remember { mutableStateOf(initialRegion) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Text(
                text = "Edit Country & Region",
                color = CoffeeText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "COUNTRY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                CountryDropdownField(
                    selectedCountry = country,
                    onCountrySelected = { newCountry ->
                        country = newCountry
                        if (newCountry.isBlank()) {
                            region = ""
                        } else if (region.isNotBlank()) {
                            val matchingCanonical = CoffeeCountries.resolveCanonicalRegionForCountry(newCountry, region)
                            region = if (matchingCanonical.isNotBlank()) {
                                matchingCanonical
                            } else {
                                // Switching to a different country clears incompatible previous region
                                ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "dialog_country_dropdown"
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (country.isNotBlank()) "REGION IN ${country.uppercase()}" else "REGION (CHOOSE COUNTRY FIRST)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                RegionDropdownField(
                    selectedCountry = country,
                    selectedRegion = region,
                    onRegionSelected = { newRegion ->
                        region = newRegion
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "dialog_region_dropdown"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(country.trim(), region.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_save_country_region")
            ) {
                Text("Save", color = CoffeeBackground, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, CoffeeBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary)
            ) {
                Text("Cancel")
            }
        }
    )
}
