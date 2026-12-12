package com.example.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.CompactInputBox
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.CountryDropdownField
import com.example.ui.components.FieldSelectButton
import com.example.ui.components.ProcessSelectorField
import com.example.ui.components.RegionDropdownField
import com.example.ui.components.resolveOriginCountryChange
import com.example.ui.components.resolveOriginRegionChange
import com.example.ui.theme.CoffeeTextMuted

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
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            CountryDropdownField(
                selectedCountry = originCountry,
                onCountrySelected = { newCountry ->
                    val (finalCountry, nextZone) = resolveOriginCountryChange(newCountry, originZone)
                    onOriginChange(finalCountry, nextZone)
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "input_origin_country",
                placeholder = "Country",
                compact = true
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "REGION",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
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
                onCustomRegionDeleted = onCustomRegionDeleted,
                compact = true
            )
        }
        CompactLabeledField(
            label = "ALTITUDE",
            value = altitude,
            onValueChange = onAltitudeChange,
            placeholder = "1800m",
            fieldTestTag = "input_origin_altitude",
            modifier = Modifier.weight(0.85f),
            minHeight = 32.dp
        )
    }
}

@Composable
internal fun AddCoffeeFarmAndRoastRow(
    farm: String,
    onFarmChange: (String) -> Unit,
    roastLevel: String,
    onRoastLevelChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactLabeledField(
            label = "FARM / ESTATE",
            value = farm,
            onValueChange = onFarmChange,
            placeholder = "e.g. Finca El Paraiso",
            fieldTestTag = "input_coffee_farm",
            modifier = Modifier.weight(1.35f),
            minHeight = 32.dp
        )
        CompactLabeledField(
            label = "ROAST LEVEL",
            value = roastLevel,
            onValueChange = onRoastLevelChange,
            placeholder = "Light / Med",
            fieldTestTag = "input_roast_level",
            modifier = Modifier.weight(0.85f),
            minHeight = 32.dp
        )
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
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ProcessSelectorField(
            value = process,
            onValueChange = onProcessChange,
            label = "PROCESS",
            placeholder = "Washed / Natural",
            fieldTestTag = "input_coffee_process",
            modifier = Modifier.weight(1f),
            minHeight = 32.dp
        )

        Column(modifier = Modifier.weight(1.15f)) {
            Text(
                text = "VARIETY",
                fontSize = 9.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
            Spacer(modifier = Modifier.height(2.dp))
            CompactInputBox(
                value = variety,
                onValueChange = onVarietyChange,
                placeholder = "e.g. Caturra, SL28",
                fieldTestTag = "input_coffee_variety",
                minHeight = 32.dp,
                trailingContent = {
                    FieldSelectButton(
                        onClick = onOpenVarietySelector,
                        contentDescription = "Select Varieties",
                        testTag = "btn_open_variety_picker"
                    )
                }
            )
        }
    }
}
