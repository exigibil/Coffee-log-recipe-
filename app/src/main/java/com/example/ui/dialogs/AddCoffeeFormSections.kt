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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.ui.components.CountryDropdownField
import com.example.ui.components.RegionDropdownField
import com.example.ui.components.resolveOriginCountryChange
import com.example.ui.components.resolveOriginRegionChange
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun AddCoffeeRoasterSection(
    roasters: List<RoasterEntity>,
    selectedRoaster: String,
    onSelectRoaster: (String) -> Unit,
    roasterDropdownExpanded: Boolean,
    onRoasterDropdownExpandedChange: (Boolean) -> Unit,
    showNewRoasterInput: Boolean,
    onShowNewRoasterInputChange: (Boolean) -> Unit,
    newRoasterName: String,
    onNewRoasterNameChange: (String) -> Unit,
    onAddNewRoaster: (String) -> Unit
) {
    Text(
        text = "ROASTER",
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp
    )
    Spacer(modifier = Modifier.height(4.dp))

    if (showNewRoasterInput) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newRoasterName,
                onValueChange = onNewRoasterNameChange,
                placeholder = { Text("Roaster name", color = CoffeeTextMuted) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                colors = coffeeTextFieldColors()
            )
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = {
                    val trimmed = newRoasterName.trim()
                    if (trimmed.isNotEmpty()) {
                        onAddNewRoaster(trimmed)
                        onSelectRoaster(trimmed)
                        onShowNewRoasterInputChange(false)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
            ) {
                Text("Add", color = CoffeeBackground)
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = CoffeeBackground, shape = RoundedCornerShape(8.dp))
                    .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(8.dp))
                    .clickable { onRoasterDropdownExpandedChange(true) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = selectedRoaster, color = CoffeeText, fontSize = 14.sp)
                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary)
            }

            DropdownMenu(
                expanded = roasterDropdownExpanded,
                onDismissRequest = { onRoasterDropdownExpandedChange(false) },
                modifier = Modifier
                    .background(CoffeeSurface)
                    .heightIn(max = 300.dp)
            ) {
                roasters.forEach { r ->
                    DropdownMenuItem(
                        text = { Text(r.name, color = CoffeeText) },
                        onClick = {
                            onSelectRoaster(r.name)
                            onRoasterDropdownExpandedChange(false)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("+ Add new roaster…", color = CoffeePrimary, fontWeight = FontWeight.Bold) },
                    onClick = {
                        onRoasterDropdownExpandedChange(false)
                        onShowNewRoasterInputChange(true)
                    }
                )
            }
        }
    }
}

@Composable
internal fun AddCoffeeOriginRow(
    originCountry: String,
    originZone: String,
    altitude: String,
    onOriginChange: (country: String, zone: String) -> Unit,
    onAltitudeChange: (String) -> Unit,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)?,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "COUNTRY",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            CountryDropdownField(
                selectedCountry = originCountry,
                onCountrySelected = { newCountry ->
                    val (finalCountry, nextZone) = resolveOriginCountryChange(newCountry, originZone)
                    onOriginChange(finalCountry, nextZone)
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "input_origin_country",
                placeholder = "Country"
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "REGION",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            RegionDropdownField(
                selectedCountry = originCountry,
                selectedRegion = originZone,
                onRegionSelected = { newZone ->
                    val (finalCountry, nextZone) = resolveOriginRegionChange(originCountry, newZone)
                    onOriginChange(finalCountry, nextZone)
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "input_origin_zone",
                placeholder = "Region",
                onCustomRegionAdded = onCustomRegionAdded,
                onCustomRegionDeleted = onCustomRegionDeleted
            )
        }
        Column(modifier = Modifier.weight(0.9f)) {
            Text(
                text = "ALTITUDE",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = altitude,
                onValueChange = onAltitudeChange,
                placeholder = { Text("1800m", color = CoffeeTextMuted, fontSize = 11.sp) },
                modifier = Modifier.fillMaxWidth().testTag("input_origin_altitude"),
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                colors = coffeeTextFieldColors()
            )
        }
    }
}

@Composable
internal fun AddCoffeeProcessVarietyRow(
    process: String,
    onProcessChange: (String) -> Unit,
    variety: String,
    onVarietyChange: (String) -> Unit,
    onOpenVarietySelector: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "PROCESS",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = process,
                onValueChange = onProcessChange,
                placeholder = { Text("Washed", color = CoffeeTextMuted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = coffeeTextFieldColors()
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VARIETY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "Select",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    modifier = Modifier
                        .clickable { onOpenVarietySelector() }
                        .testTag("btn_open_variety_picker")
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = variety,
                onValueChange = onVarietyChange,
                placeholder = { Text("e.g. Caturra, Catuai", color = CoffeeTextMuted) },
                trailingIcon = {
                    IconButton(
                        onClick = onOpenVarietySelector,
                        modifier = Modifier.size(24.dp).testTag("btn_select_variety_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Varieties",
                            tint = CoffeePrimary
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("input_coffee_variety"),
                singleLine = true,
                colors = coffeeTextFieldColors()
            )
        }
    }
}
