package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.origin.CoffeeCountries
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeTextMuted
import com.example.util.BrewTimeDisplayUnit
import com.example.util.TempDisplayUnit

@Composable
fun SavedEquipmentPairRow(
    grinder: String,
    machine: String,
    rememberedGrinders: List<String>,
    rememberedMachines: List<String>,
    preferredGrinder: String,
    preferredMachine: String,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit,
    grinderLabel: String = "GRINDER",
    machineLabel: String = "MACHINE",
    grinderPlaceholder: String = "e.g. DF64 Gen 2",
    machinePlaceholder: String = "e.g. Bianca V3",
    grinderFieldTag: String,
    machineFieldTag: String,
    tagPrefix: String,
    machineContentDescription: String = "Select saved machine or none",
    containerColor: Color = CoffeeBackground,
    labelFontSize: TextUnit = 9.sp,
    minHeight: Dp = 34.dp
) {
    val grinderOptions = remember(preferredGrinder, rememberedGrinders) {
        mergeEquipmentChoices(preferredGrinder, rememberedGrinders)
    }
    val machineOptions = remember(preferredMachine, rememberedMachines) {
        mergeEquipmentChoices(preferredMachine, rememberedMachines)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactLabeledField(
            label = grinderLabel,
            value = grinder,
            onValueChange = onGrinderChange,
            placeholder = grinderPlaceholder,
            fieldTestTag = grinderFieldTag,
            containerColor = containerColor,
            labelFontSize = labelFontSize,
            minHeight = minHeight,
            modifier = Modifier.weight(1f),
            trailingContent = if (grinderOptions.isNotEmpty() || grinder.isNotBlank()) {
                {
                    EquipmentDropdownBadge(
                        options = grinderOptions,
                        currentValue = grinder,
                        preferredValue = preferredGrinder,
                        onSelect = onGrinderChange,
                        buttonTestTag = "btn_pick_${tagPrefix}_grinder",
                        optionTestTagPrefix = "option_${tagPrefix}_grinder",
                        contentDescription = "Select saved grinder or none",
                        onRemove = null,
                        includeNoneOption = true
                    )
                }
            } else null
        )
        CompactLabeledField(
            label = machineLabel,
            value = machine,
            onValueChange = onMachineChange,
            placeholder = machinePlaceholder,
            fieldTestTag = machineFieldTag,
            containerColor = containerColor,
            labelFontSize = labelFontSize,
            minHeight = minHeight,
            modifier = Modifier.weight(1f),
            trailingContent = if (machineOptions.isNotEmpty() || machine.isNotBlank()) {
                {
                    EquipmentDropdownBadge(
                        options = machineOptions,
                        currentValue = machine,
                        preferredValue = preferredMachine,
                        onSelect = onMachineChange,
                        buttonTestTag = "btn_pick_${tagPrefix}_machine",
                        optionTestTagPrefix = "option_${tagPrefix}_machine",
                        contentDescription = machineContentDescription,
                        onRemove = null,
                        includeNoneOption = true
                    )
                }
            } else null
        )
    }
}

private fun mergeEquipmentChoices(preferred: String, remembered: List<String>): List<String> =
    buildList {
        val pref = preferred.trim()
        if (pref.isNotBlank()) add(pref)
        remembered.forEach { item ->
            val clean = item.trim()
            if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) {
                add(clean)
            }
        }
    }

@Composable
fun TempUnitTogglePill(
    selectedUnit: TempDisplayUnit,
    onSelectUnit: (TempDisplayUnit) -> Unit,
    containerTestTag: String,
    unitTestTag: (TempDisplayUnit) -> String
) {
    Row(
        modifier = Modifier
            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
            .border(0.5.dp, CoffeeBorder, RoundedCornerShape(6.dp))
            .padding(2.dp)
            .testTag(containerTestTag),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TempDisplayUnit.entries.forEach { unitOption ->
            val isActive = selectedUnit == unitOption
            Box(
                modifier = Modifier
                    .size(width = 24.dp, height = 22.dp)
                    .background(
                        color = if (isActive) CoffeePrimary else Color.Transparent,
                        shape = RoundedCornerShape(4.dp)
                    )
                    .clickable { onSelectUnit(unitOption) }
                    .testTag(unitTestTag(unitOption)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = unitOption.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) CoffeeBackground else CoffeeTextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun BrewTimeUnitTogglePill(
    selectedUnit: BrewTimeDisplayUnit,
    onSelectUnit: (BrewTimeDisplayUnit) -> Unit,
    containerTestTag: String,
    unitTestTag: (BrewTimeDisplayUnit) -> String
) {
    Row(
        modifier = Modifier
            .background(CoffeeSurfaceVariant, RoundedCornerShape(5.dp))
            .border(0.5.dp, CoffeeBorder, RoundedCornerShape(5.dp))
            .padding(1.5.dp)
            .testTag(containerTestTag),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrewTimeDisplayUnit.entries.forEach { unitOption ->
            val isActive = selectedUnit == unitOption
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 18.dp)
                    .background(
                        color = if (isActive) CoffeePrimary else Color.Transparent,
                        shape = RoundedCornerShape(3.dp)
                    )
                    .clickable { onSelectUnit(unitOption) }
                    .testTag(unitTestTag(unitOption)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = unitOption.label,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) CoffeeBackground else CoffeeTextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Resolves updated country/region pair with bidirectional atlas matching:
 * - Selecting a country canonicalizes any existing region inside that country.
 * - Selecting a region across the atlas automatically populates the matching country if empty or different.
 */
fun resolveOriginCountryChange(newCountry: String, currentRegion: String): Pair<String, String> {
    val nextZone = if (newCountry.isBlank()) {
        ""
    } else if (currentRegion.isNotBlank()) {
        CoffeeCountries.resolveCanonicalRegionForCountry(newCountry, currentRegion)
    } else {
        ""
    }
    return newCountry to nextZone
}

fun resolveOriginRegionChange(currentCountry: String, newZone: String): Pair<String, String> {
    if (newZone.isBlank()) return currentCountry to ""
    val inCurrent = if (currentCountry.isNotBlank()) {
        CoffeeCountries.resolveCanonicalRegionForCountry(currentCountry, newZone)
    } else ""
    val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(newZone)
    return when {
        inCurrent.isNotBlank() -> currentCountry to inCurrent
        otherMatch != null && (currentCountry.isBlank() || !otherMatch.first.canonicalName.equals(currentCountry, ignoreCase = true)) ->
            otherMatch.first.canonicalName to otherMatch.second
        else -> currentCountry to newZone
    }
}
