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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.CompactInputBox
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.ROAST_PROFILE_OPTIONS
import com.example.ui.components.TempUnitTogglePill
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper

@Composable
internal fun LensCompactMetricsRow(
    dose: String,
    onDoseChange: (String) -> Unit,
    yieldMl: String,
    onYieldChange: (String) -> Unit,
    time: String,
    onTimeChange: (String) -> Unit,
    grindSetting: String,
    onGrindChange: (String) -> Unit,
    waterTempCelsius: String,
    onWaterTempCelsiusChanged: (String) -> Unit
) {
    var lensTempUnit by remember { mutableStateOf(TempDisplayUnit.CELSIUS) }
    var waterTempDraft by remember(waterTempCelsius, lensTempUnit) {
        mutableStateOf(TempUnitHelper.formatEditableValue(waterTempCelsius, lensTempUnit))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        CompactLabeledField(
            label = "DOSE",
            value = dose,
            onValueChange = onDoseChange,
            placeholder = "18",
            fieldTestTag = "input_lens_dose",
            labelFontSize = 8.5.sp,
            minHeight = 30.dp,
            fontSize = 11.sp,
            placeholderFontSize = 10.sp,
            horizontalPadding = 4.dp,
            verticalPadding = 5.dp,
            modifier = Modifier.weight(0.68f)
        )
        CompactLabeledField(
            label = "YIELD",
            value = yieldMl,
            onValueChange = onYieldChange,
            placeholder = "36",
            fieldTestTag = "input_lens_yield",
            labelFontSize = 8.5.sp,
            minHeight = 30.dp,
            fontSize = 11.sp,
            placeholderFontSize = 10.sp,
            horizontalPadding = 4.dp,
            verticalPadding = 5.dp,
            modifier = Modifier.weight(0.68f)
        )
        CompactLabeledField(
            label = "TIME",
            value = time,
            onValueChange = onTimeChange,
            placeholder = "28s",
            fieldTestTag = "input_lens_time",
            labelFontSize = 8.5.sp,
            minHeight = 30.dp,
            fontSize = 11.sp,
            placeholderFontSize = 10.sp,
            horizontalPadding = 4.dp,
            verticalPadding = 5.dp,
            modifier = Modifier.weight(0.68f)
        )
        CompactLabeledField(
            label = "GRIND",
            value = grindSetting,
            onValueChange = onGrindChange,
            placeholder = "12",
            fieldTestTag = "input_lens_grind",
            labelFontSize = 8.5.sp,
            minHeight = 30.dp,
            fontSize = 11.sp,
            placeholderFontSize = 10.sp,
            horizontalPadding = 4.dp,
            verticalPadding = 5.dp,
            modifier = Modifier.weight(0.68f)
        )
        Column(modifier = Modifier.weight(1.90f)) {
            Text(
                text = "TEMP",
                fontSize = 8.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TempUnitTogglePill(
                    selectedUnit = lensTempUnit,
                    onSelectUnit = { lensTempUnit = it },
                    containerTestTag = "lens_toggle_temp_unit",
                    unitTestTag = { "lens_temp_unit_${it.name.lowercase()}" }
                )
                CompactInputBox(
                    value = waterTempDraft,
                    onValueChange = { input ->
                        waterTempDraft = input
                        val celsiusStorage = TempUnitHelper.parseUserInputToCelsiusStorage(input, lensTempUnit)
                        onWaterTempCelsiusChanged(celsiusStorage)
                    },
                    placeholder = if (lensTempUnit == TempDisplayUnit.KELVIN) "366 K" else "93°C",
                    fieldTestTag = "input_lens_water_temp",
                    minHeight = 30.dp,
                    fontSize = 11.sp,
                    placeholderFontSize = 9.5.sp,
                    horizontalPadding = 4.dp,
                    verticalPadding = 5.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun LensGrinderUpgradeAndRoastRow(
    grinderUpgradeType: String,
    onGrinderUpgradeTypeChange: (String) -> Unit,
    roastProfile: String,
    onRoastProfileChanged: (String) -> Unit
) {
    var upgradeDropdownExpanded by remember { mutableStateOf(false) }
    val options = listOf("Original", "Upgrade", "Other")
    val selectedOption = options.firstOrNull { it.equals(grinderUpgradeType.trim(), ignoreCase = true) }
        ?: grinderUpgradeType.ifBlank { "Original" }
    val highlightUpgrade = selectedOption.equals("Upgrade", ignoreCase = true) ||
        selectedOption.equals("Other", ignoreCase = true)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.width(114.dp)) {
            Text(
                text = "GRINDER UPGRADE",
                fontSize = 8.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 30.dp)
                        .background(CoffeeBackground, RoundedCornerShape(8.dp))
                        .border(
                            width = 1.dp,
                            color = if (highlightUpgrade) CoffeePrimary else CoffeeBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { upgradeDropdownExpanded = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("select_lens_grinder_upgrade"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedOption,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (highlightUpgrade) CoffeePrimary else CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select Grinder Upgrade",
                        tint = CoffeeTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                DropdownMenu(
                    expanded = upgradeDropdownExpanded,
                    onDismissRequest = { upgradeDropdownExpanded = false },
                    modifier = Modifier.background(CoffeeSurfaceVariant)
                ) {
                    options.forEach { option ->
                        val isOptionSelected = selectedOption.equals(option, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    fontSize = 12.sp,
                                    fontWeight = if (isOptionSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (option == "Original") CoffeeText else CoffeePrimary
                                )
                            },
                            onClick = {
                                upgradeDropdownExpanded = false
                                onGrinderUpgradeTypeChange(option)
                            },
                            modifier = Modifier.testTag("option_lens_grinder_upgrade_${option.lowercase()}")
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ROAST PROFILE",
                fontSize = 8.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 30.dp)
                    .horizontalScroll(rememberScrollState())
                    .testTag("lens_roast_profile_row"),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ROAST_PROFILE_OPTIONS.forEach { option ->
                    val isSelected = roastProfile.equals(option, ignoreCase = true) ||
                        (option == "Moka pot / Ibrik" && (
                            roastProfile.equals("Moka pot", ignoreCase = true) ||
                                roastProfile.equals("Ibrik", ignoreCase = true)
                            ))
                    val sanitizedTag = option.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isSelected) CoffeePrimary else CoffeeBackground,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) CoffeePrimary else CoffeeBorder,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                onRoastProfileChanged(if (isSelected) "" else option)
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("chip_roast_$sanitizedTag")
                    ) {
                        Text(
                            text = option,
                            color = if (isSelected) CoffeeBackground else CoffeeTextSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
