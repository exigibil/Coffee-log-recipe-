package com.example.ui.dialogs

import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.ui.components.CompactInputBox
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.ROAST_PROFILE_OPTIONS
import com.example.ui.components.SavedEquipmentPairRow
import com.example.ui.components.TempUnitTogglePill
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper

@Composable
internal fun LensDetectedFieldsSection(
    context: Context,
    rawText: String,
    isAnySideLoaded: Boolean,
    parsedResult: ParsedLensResult,
    knownRoasterNames: List<String>,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit,
    onClearAllFields: () -> Unit,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)?,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null,
    onSwapAmbiguousRecipeOrder: () -> Unit,
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {},
    customModelStats: CustomModelStats = CustomModelStats(0, 0, 0, 0),
    trainedExamples: List<TrainedLabelExample> = emptyList(),
    onTrainCustomLabelModel: (CustomLabelTarget, String, String) -> Unit = { _, _, _ -> },
    onRemoveCustomLabelExample: (TrainedLabelExample) -> Unit = {},
    onResetCustomLabelModel: () -> Unit = {}
) {
    LensDetectedFieldsHeader(
        showClear = rawText.isNotBlank() || parsedResult.hasAnyDetectedData(),
        onClearAllFields = onClearAllFields
    )
    Spacer(modifier = Modifier.height(5.dp))

    LensRoasterAndNameRow(
        rawText = rawText,
        isAnySideLoaded = isAnySideLoaded,
        parsedResult = parsedResult,
        knownRoasterNames = knownRoasterNames,
        onUpdateParsed = onUpdateParsed
    )
    Spacer(modifier = Modifier.height(5.dp))

    LensOriginAndAltitudeRow(
        parsedResult = parsedResult,
        onUpdateParsed = onUpdateParsed,
        onCustomRegionAdded = onCustomRegionAdded,
        onCustomRegionDeleted = onCustomRegionDeleted
    )
    Spacer(modifier = Modifier.height(5.dp))

    LensBeanDetailsSection(
        context = context,
        parsedResult = parsedResult,
        onUpdateParsed = onUpdateParsed
    )
    Spacer(modifier = Modifier.height(6.dp))

    LensCustomModelTrainerCard(
        rawText = rawText,
        detectedOriginCountry = parsedResult.originCountry,
        detectedRegion = parsedResult.originZone,
        detectedElevation = parsedResult.altitude,
        parsedResult = parsedResult,
        modelStats = customModelStats,
        trainedExamples = trainedExamples,
        onTrainExample = onTrainCustomLabelModel,
        onRemoveExample = onRemoveCustomLabelExample,
        onResetModel = onResetCustomLabelModel
    )
    Spacer(modifier = Modifier.height(6.dp))

    if (parsedResult.passportUrl.isNotBlank()) {
        LensDigitalPassportBanner(
            context = context,
            passportUrl = parsedResult.passportUrl
        )
        Spacer(modifier = Modifier.height(6.dp))
    }

    LensRecipeNumbersSection(
        parsedResult = parsedResult,
        onUpdateParsed = onUpdateParsed,
        onSwapAmbiguousRecipeOrder = onSwapAmbiguousRecipeOrder,
        rememberedGrinders = rememberedGrinders,
        rememberedMachines = rememberedMachines,
        preferredGrinder = preferredGrinder,
        preferredMachine = preferredMachine,
        onRemoveRememberedGrinder = onRemoveRememberedGrinder,
        onRemoveRememberedMachine = onRemoveRememberedMachine
    )
}

@Composable
private fun LensRecipeNumbersSection(
    parsedResult: ParsedLensResult,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit,
    onSwapAmbiguousRecipeOrder: () -> Unit,
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    @Suppress("UNUSED_PARAMETER") onRemoveRememberedGrinder: (String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRemoveRememberedMachine: (String) -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "EXTRACTED RECIPE NUMBERS",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary
        )
        if (parsedResult.recipeAppliedOrder.isNotBlank()) {
            Text(
                text = parsedResult.recipeAppliedOrder,
                fontSize = 9.sp,
                color = CoffeeTextMuted
            )
        }
    }

    if (parsedResult.recipeNeedsCheck || parsedResult.recipeAlternatives.size > 1) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFE5A93C).copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFFE5A93C).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .testTag("badge_recipe_check"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Check order",
                    tint = Color(0xFFE5A93C),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "check: ambiguous 4-number order",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE5A93C)
                )
            }
            if (parsedResult.recipeAlternatives.size > 1) {
                Row(
                    modifier = Modifier
                        .background(CoffeePrimary, RoundedCornerShape(6.dp))
                        .clickable { onSwapAmbiguousRecipeOrder() }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("btn_swap_recipe_order"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap 4-number order",
                        tint = CoffeeBackground,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Swap",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeBackground
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(4.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactLabeledField(
            label = "DOSE (17–20g)",
            value = parsedResult.dose,
            onValueChange = { v -> onUpdateParsed { it.copy(dose = v) } },
            placeholder = "18",
            fieldTestTag = "input_lens_dose",
            modifier = Modifier.weight(1f)
        )
        CompactLabeledField(
            label = "YIELD (35–40ml)",
            value = parsedResult.yieldMl,
            onValueChange = { v -> onUpdateParsed { it.copy(yieldMl = v) } },
            placeholder = "36",
            fieldTestTag = "input_lens_yield",
            modifier = Modifier.weight(1f)
        )
        CompactLabeledField(
            label = "TIME (22–40s)",
            value = parsedResult.time,
            onValueChange = { v -> onUpdateParsed { it.copy(time = v) } },
            placeholder = "28",
            fieldTestTag = "input_lens_time",
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(5.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactLabeledField(
            label = "GRIND (0.1–30.0)",
            value = parsedResult.grindSetting,
            onValueChange = { v -> onUpdateParsed { it.copy(grindSetting = v) } },
            placeholder = "e.g. 12",
            fieldTestTag = "input_lens_grind",
            modifier = Modifier.weight(1f)
        )
        CompactLabeledField(
            label = "GRINDER TYPE",
            value = parsedResult.grinderType,
            onValueChange = { v -> onUpdateParsed { it.copy(grinderType = v) } },
            placeholder = "Original",
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(5.dp))

    LensWaterTempAndRoastRow(
        waterTempCelsius = parsedResult.waterTemp,
        onWaterTempCelsiusChanged = { stored -> onUpdateParsed { it.copy(waterTemp = stored) } },
        roastProfile = parsedResult.roast,
        onRoastProfileChanged = { newRoast -> onUpdateParsed { it.copy(roast = newRoast) } }
    )

    Spacer(modifier = Modifier.height(5.dp))

    SavedEquipmentPairRow(
        grinder = parsedResult.grinder,
        machine = parsedResult.machine,
        rememberedGrinders = rememberedGrinders,
        rememberedMachines = rememberedMachines,
        preferredGrinder = preferredGrinder,
        preferredMachine = preferredMachine,
        onGrinderChange = { v -> onUpdateParsed { it.copy(grinder = v) } },
        onMachineChange = { v -> onUpdateParsed { it.copy(machine = v) } },
        grinderFieldTag = "input_lens_grinder",
        machineFieldTag = "input_lens_machine",
        tagPrefix = "lens"
    )

    if (parsedResult.grinderType == "Upgrade") {
        Spacer(modifier = Modifier.height(5.dp))
        CompactLabeledField(
            label = "UPGRADE DETAIL",
            value = parsedResult.grinderUpgrade,
            onValueChange = { v -> onUpdateParsed { it.copy(grinderUpgrade = v) } },
            placeholder = "e.g. SSP Burrs"
        )
    }

    Spacer(modifier = Modifier.height(5.dp))

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("TASTING NOTES", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = CoffeeTextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        CompactInputBox(
            value = parsedResult.notes,
            onValueChange = { v -> onUpdateParsed { it.copy(notes = v) } },
            placeholder = "e.g. Jasmine, bergamot, honey",
            fieldTestTag = "input_lens_notes",
            singleLine = false,
            maxLines = 3,
            minHeight = 42.dp
        )
    }
}

@Composable
private fun LensWaterTempAndRoastRow(
    waterTempCelsius: String,
    onWaterTempCelsiusChanged: (String) -> Unit,
    roastProfile: String,
    onRoastProfileChanged: (String) -> Unit
) {
    var lensTempUnit by remember { mutableStateOf(TempDisplayUnit.CELSIUS) }
    var waterTempDraft by remember(waterTempCelsius, lensTempUnit) {
        mutableStateOf(TempUnitHelper.formatEditableValue(waterTempCelsius, lensTempUnit))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                minHeight = 28.dp,
                modifier = Modifier.width(if (lensTempUnit == TempDisplayUnit.KELVIN) 68.dp else 52.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ROAST PROFILE",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
