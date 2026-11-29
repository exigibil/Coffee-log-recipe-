package com.example.ui.dialogs

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.components.CountryDropdownField
import com.example.ui.components.EquipmentDropdownBadge
import com.example.ui.components.ROAST_PROFILE_OPTIONS
import com.example.ui.components.RegionDropdownField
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
internal fun LensDetectedFieldsSection(
    context: Context,
    rawText: String,
    isAnySideLoaded: Boolean,
    parsedResult: ParsedLensResult,
    knownRoasterNames: List<String>,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit,
    onClearAllFields: () -> Unit,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)?,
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
        onCustomRegionAdded = onCustomRegionAdded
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
private fun LensDetectedFieldsHeader(
    showClear: Boolean,
    onClearAllFields: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "DETECTED COFFEE & RECIPE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary,
            letterSpacing = 0.5.sp
        )
        if (showClear) {
            Text(
                text = "Clear All",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextSecondary,
                modifier = Modifier
                    .clickable { onClearAllFields() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("btn_lens_clear_fields")
            )
        }
    }
}

@Composable
private fun LensRoasterAndNameRow(
    rawText: String,
    isAnySideLoaded: Boolean,
    parsedResult: ParsedLensResult,
    knownRoasterNames: List<String>,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LensCompactField(
            label = "ROASTER",
            value = parsedResult.roaster,
            onValueChange = { v -> onUpdateParsed { it.copy(roaster = v) } },
            placeholder = "e.g. Guido",
            fieldTestTag = "input_lens_roaster",
            modifier = Modifier.weight(1f)
        )
        LensCompactField(
            label = "NAME",
            value = parsedResult.name,
            onValueChange = { v -> onUpdateParsed { it.copy(name = v) } },
            placeholder = "e.g. Coffee name",
            fieldTestTag = "input_lens_name",
            modifier = Modifier.weight(1.45f)
        )
    }

    if (parsedResult.roaster.isBlank() && (rawText.isNotBlank() || isAnySideLoaded || parsedResult.hasAnyDetectedData())) {
        Spacer(modifier = Modifier.height(5.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("hint_roaster_not_found")
        ) {
            Text(
                text = if (knownRoasterNames.isNotEmpty()) {
                    "Roaster not found on label — pick from your roasters or type above:"
                } else {
                    "Roaster not found on label — type roaster name above"
                },
                fontSize = 10.sp,
                color = CoffeePrimary,
                fontWeight = FontWeight.SemiBold
            )
            if (knownRoasterNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    knownRoasterNames.forEach { roasterOption ->
                        SamplePresetChip(roasterOption) {
                            onUpdateParsed { it.copy(roaster = roasterOption) }
                        }
                    }
                }
            }
        }
    }

    val roasterSuggestions = remember(parsedResult.roaster, knownRoasterNames) {
        if (parsedResult.roaster.isBlank()) {
            emptyList()
        } else {
            knownRoasterNames.filter {
                it.contains(parsedResult.roaster, ignoreCase = true) && !it.equals(parsedResult.roaster, ignoreCase = false)
            }.take(4)
        }
    }
    if (roasterSuggestions.isNotEmpty()) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            roasterSuggestions.forEach { suggestion ->
                SamplePresetChip("Roaster: $suggestion") {
                    onUpdateParsed { it.copy(roaster = suggestion) }
                }
            }
        }
    }
}

@Composable
private fun LensOriginAndAltitudeRow(
    parsedResult: ParsedLensResult,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("COUNTRY", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = CoffeeTextMuted)
            Spacer(modifier = Modifier.height(2.dp))
            CountryDropdownField(
                selectedCountry = parsedResult.originCountry,
                onCountrySelected = { newCountry ->
                    onUpdateParsed { cur ->
                        val nextZone = if (newCountry.isBlank()) {
                            ""
                        } else if (cur.originZone.isNotBlank()) {
                            CoffeeCountries.resolveCanonicalRegionForCountry(newCountry, cur.originZone)
                        } else {
                            ""
                        }
                        val full = if (newCountry.isNotBlank() && nextZone.isNotBlank()) {
                            "$newCountry · $nextZone"
                        } else {
                            newCountry.ifBlank { nextZone }
                        }
                        cur.copy(
                            originCountry = newCountry,
                            originZone = nextZone,
                            origin = full
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "input_lens_origin_country",
                placeholder = "Country",
                compact = true
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("REGION", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = CoffeeTextMuted)
            Spacer(modifier = Modifier.height(2.dp))
            RegionDropdownField(
                selectedCountry = parsedResult.originCountry,
                selectedRegion = parsedResult.originZone,
                onRegionSelected = { rawZone ->
                    onUpdateParsed { cur ->
                        if (rawZone.isBlank()) {
                            cur.copy(originZone = "", origin = cur.originCountry)
                        } else {
                            val inCurrent = if (cur.originCountry.isNotBlank()) {
                                CoffeeCountries.resolveCanonicalRegionForCountry(cur.originCountry, rawZone)
                            } else ""
                            val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                            val (finalCountry, finalZone) = when {
                                inCurrent.isNotBlank() -> cur.originCountry to inCurrent
                                otherMatch != null && (cur.originCountry.isBlank() || !otherMatch.first.canonicalName.equals(cur.originCountry, ignoreCase = true)) ->
                                    otherMatch.first.canonicalName to otherMatch.second
                                else -> cur.originCountry to rawZone
                            }
                            val full = if (finalCountry.isNotBlank() && finalZone.isNotBlank()) {
                                "$finalCountry · $finalZone"
                            } else {
                                finalCountry.ifBlank { finalZone }
                            }
                            cur.copy(
                                originCountry = finalCountry,
                                originZone = finalZone,
                                origin = full
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "input_lens_origin_zone",
                placeholder = "Region",
                onCustomRegionAdded = onCustomRegionAdded,
                compact = true
            )
        }
        LensCompactField(
            label = "ELEVATION",
            value = parsedResult.altitude,
            onValueChange = { v -> onUpdateParsed { it.copy(altitude = v) } },
            placeholder = "1800m",
            fieldTestTag = "input_lens_altitude",
            modifier = Modifier.weight(0.9f)
        )
    }
}

@Composable
private fun LensBeanDetailsSection(
    context: Context,
    parsedResult: ParsedLensResult,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LensCompactField(
            label = "FARM / ESTATE",
            value = parsedResult.farm,
            onValueChange = { v -> onUpdateParsed { it.copy(farm = v) } },
            placeholder = "e.g. Finca El Paraiso",
            fieldTestTag = "input_lens_farm",
            modifier = Modifier.weight(1.3f)
        )
        LensCompactField(
            label = "ROAST LEVEL",
            value = parsedResult.roastLevel,
            onValueChange = { v -> onUpdateParsed { it.copy(roastLevel = v) } },
            placeholder = "Light / Med",
            fieldTestTag = "input_lens_roast_level",
            modifier = Modifier.weight(0.9f)
        )
    }

    Spacer(modifier = Modifier.height(5.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LensCompactField(
            label = "PROCESS",
            value = parsedResult.process,
            onValueChange = { v -> onUpdateParsed { it.copy(process = v) } },
            placeholder = "Washed / Natural",
            fieldTestTag = "input_lens_process",
            modifier = Modifier.weight(1f)
        )
        LensCompactField(
            label = "VARIETY",
            value = parsedResult.variety,
            onValueChange = { v -> onUpdateParsed { it.copy(variety = v) } },
            placeholder = "e.g. Geisha, SL28",
            fieldTestTag = "input_lens_variety",
            modifier = Modifier.weight(1f)
        )
    }

    val processSuggestions = remember(parsedResult.process) {
        val q = parsedResult.process.trim()
        if (q.isBlank()) emptyList()
        else listOf("Washed", "Natural", "Honey", "Anaerobic", "Double Washed", "Thermal Shock", "Pulped Natural")
            .filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = false) }
            .take(3)
    }
    val varietySuggestions = remember(parsedResult.variety) {
        val q = parsedResult.variety.substringAfterLast(",").trim()
        if (q.length < 2) emptyList()
        else CoffeeVarietyManager.getAllVarieties(context)
            .filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = false) }
            .take(4)
    }
    if (processSuggestions.isNotEmpty() || varietySuggestions.isNotEmpty()) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            processSuggestions.forEach { p ->
                SamplePresetChip("Process: $p") {
                    onUpdateParsed { it.copy(process = p) }
                }
            }
            varietySuggestions.forEach { v ->
                SamplePresetChip("Variety: $v") {
                    onUpdateParsed { cur ->
                        val prefix = cur.variety.substringBeforeLast(",", "").trim()
                        val updated = if (cur.variety.contains(",") && prefix.isNotBlank()) "$prefix, $v" else v
                        cur.copy(variety = updated)
                    }
                }
            }
        }
    }
}

@Composable
private fun LensDigitalPassportBanner(
    context: Context,
    passportUrl: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("card_bean_passport")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Digital Bean Passport",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Text(
                        text = passportUrl,
                        fontSize = 10.sp,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = {
                    val safeUrl = CoffeeLensParser.normalizeValidHttpUrl(passportUrl)
                    if (safeUrl.isNotBlank()) {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(context, "Cannot open passport link", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, "Invalid passport URL", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Open Link", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CoffeeBackground)
            }
        }
    }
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
        LensCompactField(
            label = "DOSE (17–20g)",
            value = parsedResult.dose,
            onValueChange = { v -> onUpdateParsed { it.copy(dose = v) } },
            placeholder = "18",
            fieldTestTag = "input_lens_dose",
            modifier = Modifier.weight(1f)
        )
        LensCompactField(
            label = "YIELD (35–40ml)",
            value = parsedResult.yieldMl,
            onValueChange = { v -> onUpdateParsed { it.copy(yieldMl = v) } },
            placeholder = "36",
            fieldTestTag = "input_lens_yield",
            modifier = Modifier.weight(1f)
        )
        LensCompactField(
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
        LensCompactField(
            label = "GRIND (0.1–30.0)",
            value = parsedResult.grindSetting,
            onValueChange = { v -> onUpdateParsed { it.copy(grindSetting = v) } },
            placeholder = "e.g. 12",
            fieldTestTag = "input_lens_grind",
            modifier = Modifier.weight(1f)
        )
        LensCompactField(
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

    LensEquipmentSection(
        grinder = parsedResult.grinder,
        machine = parsedResult.machine,
        rememberedGrinders = rememberedGrinders,
        rememberedMachines = rememberedMachines,
        preferredGrinder = preferredGrinder,
        preferredMachine = preferredMachine,
        onGrinderChange = { v -> onUpdateParsed { it.copy(grinder = v) } },
        onMachineChange = { v -> onUpdateParsed { it.copy(machine = v) } }
    )

    if (parsedResult.grinderType == "Upgrade") {
        Spacer(modifier = Modifier.height(5.dp))
        LensCompactField(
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
        LensCompactInputBox(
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
            Row(
                modifier = Modifier
                    .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                    .border(0.5.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                    .padding(2.dp)
                    .testTag("lens_toggle_temp_unit"),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TempDisplayUnit.entries.forEach { unitOption ->
                    val isActive = lensTempUnit == unitOption
                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 22.dp)
                            .background(
                                color = if (isActive) CoffeePrimary else Color.Transparent,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .clickable { lensTempUnit = unitOption }
                            .testTag("lens_temp_unit_${unitOption.name.lowercase()}"),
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
            LensCompactInputBox(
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

@Composable
private fun LensEquipmentSection(
    grinder: String,
    machine: String,
    rememberedGrinders: List<String>,
    rememberedMachines: List<String>,
    preferredGrinder: String,
    preferredMachine: String,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit
) {
    val grinderOptions = remember(preferredGrinder, rememberedGrinders) {
        buildList {
            val pref = preferredGrinder.trim()
            if (pref.isNotBlank()) add(pref)
            rememberedGrinders.forEach { item ->
                val clean = item.trim()
                if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) {
                    add(clean)
                }
            }
        }
    }
    val machineOptions = remember(preferredMachine, rememberedMachines) {
        buildList {
            val pref = preferredMachine.trim()
            if (pref.isNotBlank()) add(pref)
            rememberedMachines.forEach { item ->
                val clean = item.trim()
                if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) {
                    add(clean)
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "GRINDER",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LensCompactInputBox(
                value = grinder,
                onValueChange = onGrinderChange,
                placeholder = "e.g. DF64 Gen 2",
                fieldTestTag = "input_lens_grinder",
                trailingContent = if (grinderOptions.isNotEmpty() || grinder.isNotBlank()) {
                    {
                        EquipmentDropdownBadge(
                            options = grinderOptions,
                            currentValue = grinder,
                            preferredValue = preferredGrinder,
                            onSelect = onGrinderChange,
                            buttonTestTag = "btn_pick_lens_grinder",
                            optionTestTagPrefix = "option_lens_grinder",
                            contentDescription = "Select saved grinder or none",
                            onRemove = null,
                            includeNoneOption = true
                        )
                    }
                } else null
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "MACHINE",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LensCompactInputBox(
                value = machine,
                onValueChange = onMachineChange,
                placeholder = "e.g. Bianca V3",
                fieldTestTag = "input_lens_machine",
                trailingContent = if (machineOptions.isNotEmpty() || machine.isNotBlank()) {
                    {
                        EquipmentDropdownBadge(
                            options = machineOptions,
                            currentValue = machine,
                            preferredValue = preferredMachine,
                            onSelect = onMachineChange,
                            buttonTestTag = "btn_pick_lens_machine",
                            optionTestTagPrefix = "option_lens_machine",
                            contentDescription = "Select saved machine or none",
                            onRemove = null,
                            includeNoneOption = true
                        )
                    }
                } else null
            )
        }
    }
}

@Composable
internal fun LensCompactField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        LensCompactInputBox(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            fieldTestTag = fieldTestTag
        )
    }
}

@Composable
internal fun LensCompactInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    fieldTestTag: String? = null,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 3,
    minHeight: Dp = 34.dp,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(CoffeeBackground, RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 11.sp,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    textStyle = TextStyle(
                        fontSize = 11.5.sp,
                        color = CoffeeText,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(CoffeePrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}
