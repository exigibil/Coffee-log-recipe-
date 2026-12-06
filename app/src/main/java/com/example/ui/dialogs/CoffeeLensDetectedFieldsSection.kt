package com.example.ui.dialogs

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.ui.components.CompactInputBox
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.SavedEquipmentPairRow
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeTextMuted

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

    LensCompactMetricsRow(
        dose = parsedResult.dose,
        onDoseChange = { v -> onUpdateParsed { it.copy(dose = v) } },
        yieldMl = parsedResult.yieldMl,
        onYieldChange = { v -> onUpdateParsed { it.copy(yieldMl = v) } },
        time = parsedResult.time,
        onTimeChange = { v -> onUpdateParsed { it.copy(time = v) } },
        grindSetting = parsedResult.grindSetting,
        onGrindChange = { v -> onUpdateParsed { it.copy(grindSetting = v) } },
        waterTempCelsius = parsedResult.waterTemp,
        onWaterTempCelsiusChanged = { stored -> onUpdateParsed { it.copy(waterTemp = stored) } }
    )

    Spacer(modifier = Modifier.height(5.dp))

    LensGrinderUpgradeAndRoastRow(
        grinderUpgradeType = parsedResult.grinderType,
        onGrinderUpgradeTypeChange = { newType -> onUpdateParsed { it.copy(grinderType = newType) } },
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

    val showUpgradeDetail = parsedResult.grinderType.equals("Upgrade", ignoreCase = true) ||
        parsedResult.grinderType.equals("Other", ignoreCase = true)
    if (showUpgradeDetail) {
        val isOther = parsedResult.grinderType.equals("Other", ignoreCase = true)
        Spacer(modifier = Modifier.height(5.dp))
        CompactLabeledField(
            label = if (isOther) "UPGRADE / OTHER DETAIL" else "UPGRADE DETAIL",
            value = parsedResult.grinderUpgrade,
            onValueChange = { v -> onUpdateParsed { it.copy(grinderUpgrade = v) } },
            placeholder = if (isOther) "Describe burrs or grinder setup" else "e.g. SSP Burrs",
            fieldTestTag = "input_lens_grinder_upgrade_detail"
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

