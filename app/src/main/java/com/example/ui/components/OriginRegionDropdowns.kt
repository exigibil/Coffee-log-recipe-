package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import com.example.data.origin.CoffeeCountries
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.SearchUtils

@Composable
fun CountryDropdownField(
    selectedCountry: String,
    onCountrySelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "dropdown_origin_country",
    placeholder: String = "Select country",
    compact: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    var countrySearchQuery by remember { mutableStateOf("") }
    var showCustomCountryDialog by remember { mutableStateOf(false) }
    var customCountryText by remember(selectedCountry) { mutableStateOf(selectedCountry) }

    val sortedCountries = remember {
        CoffeeCountries.COUNTRIES.sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER) { it.canonicalName }
        )
    }

    val filteredCountries = remember(sortedCountries, countrySearchQuery) {
        val q = countrySearchQuery.trim()
        if (q.isEmpty()) {
            sortedCountries
        } else {
            sortedCountries.filter { country ->
                SearchUtils.matches(country.canonicalName, q) ||
                    country.aliases.any { alias -> SearchUtils.matches(alias, q) }
            }
        }
    }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 34.dp else 48.dp)
                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                .border(1.dp, if (selectedCountry.isNotBlank()) CoffeePrimary.copy(alpha = 0.6f) else CoffeeBorder, RoundedCornerShape(8.dp))
                .clickable {
                    countrySearchQuery = ""
                    expanded = true
                }
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 6.dp else 8.dp)
                .testTag(testTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedCountry.ifBlank { placeholder },
                color = if (selectedCountry.isNotBlank()) CoffeeText else CoffeeTextMuted,
                fontSize = if (compact) 11.5.sp else 12.sp,
                fontWeight = if (selectedCountry.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select country",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
            )
        }

        SearchableSelectorDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                countrySearchQuery = ""
            },
            items = filteredCountries,
            searchQuery = countrySearchQuery,
            onSearchQueryChange = { countrySearchQuery = it },
            isItemSelected = { it.canonicalName.equals(selectedCountry, ignoreCase = true) },
            itemTitle = { it.canonicalName },
            onSelectItem = { countryInfo ->
                expanded = false
                countrySearchQuery = ""
                onCountrySelected(countryInfo.canonicalName)
            },
            emptyText = "No matching country",
            searchPlaceholder = "Search country...",
            searchInputTestTag = "input_origin_country_search",
            listTestTag = "country_dropdown_list",
            menuModifier = Modifier.width(220.dp),
            listMaxHeight = 200.dp,
            showSearchBar = true,
            searchBarModifier = Modifier.testTag("country_search_bar"),
            clearSearchTestTag = "btn_clear_country_search",
            itemTestTag = { "country_option_${it.canonicalName.lowercase().replace(" ", "_")}" },
            headerContent = if (selectedCountry.isNotBlank()) {
                {
                    DropdownMenuItem(
                        text = { Text("Clear country", color = CoffeeTextMuted, fontSize = 11.5.sp) },
                        onClick = {
                            expanded = false
                            countrySearchQuery = ""
                            onCountrySelected("")
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .testTag("country_option_clear")
                    )
                    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
                }
            } else null,
            footerContent = {
                val queryTrimmed = countrySearchQuery.trim()
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Custom country…", color = CoffeePrimary, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                        }
                    },
                    onClick = {
                        expanded = false
                        customCountryText = selectedCountry.ifBlank { queryTrimmed }
                        countrySearchQuery = ""
                        showCustomCountryDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("country_option_custom")
                )
            }
        )
    }

    if (showCustomCountryDialog) {
        SingleFieldInputDialog(
            title = "Custom Country",
            value = customCountryText,
            onValueChange = { customCountryText = it },
            placeholder = "Enter country name",
            confirmLabel = "Apply",
            onConfirm = {
                showCustomCountryDialog = false
                val trimmed = customCountryText.trim()
                val canonical = CoffeeCountries.findCountry(trimmed)?.canonicalName ?: trimmed
                onCountrySelected(canonical)
            },
            onDismiss = { showCustomCountryDialog = false },
            inputTestTag = "input_custom_country"
        )
    }
}

@Composable
fun CountryRegionEditorDialog(
    initialCountry: String,
    initialRegion: String,
    onDismiss: () -> Unit,
    onConfirm: (country: String, region: String) -> Unit,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null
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
                    testTag = "dialog_region_dropdown",
                    onCustomRegionAdded = onCustomRegionAdded,
                    onCustomRegionDeleted = onCustomRegionDeleted
                )
                if (country.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tip: Open the region list to add a custom place or delete a wrong custom region.",
                        fontSize = 10.sp,
                        color = CoffeeTextMuted
                    )
                }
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
