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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.EquipmentQuickChipsRow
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
    Spacer(modifier = Modifier.height(6.dp))

    LensRoasterAndNameRow(
        rawText = rawText,
        isAnySideLoaded = isAnySideLoaded,
        parsedResult = parsedResult,
        knownRoasterNames = knownRoasterNames,
        onUpdateParsed = onUpdateParsed
    )
    Spacer(modifier = Modifier.height(8.dp))

    LensOriginAndAltitudeRow(
        parsedResult = parsedResult,
        onUpdateParsed = onUpdateParsed,
        onCustomRegionAdded = onCustomRegionAdded
    )
    Spacer(modifier = Modifier.height(8.dp))

    LensBeanDetailsSection(
        context = context,
        parsedResult = parsedResult,
        onUpdateParsed = onUpdateParsed
    )
    Spacer(modifier = Modifier.height(8.dp))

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
    Spacer(modifier = Modifier.height(8.dp))

    if (parsedResult.passportUrl.isNotBlank()) {
        LensDigitalPassportBanner(
            context = context,
            passportUrl = parsedResult.passportUrl
        )
        Spacer(modifier = Modifier.height(8.dp))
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
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("ROASTER", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.roaster,
                onValueChange = { v -> onUpdateParsed { it.copy(roaster = v) } },
                placeholder = { Text("e.g. Guido", color = CoffeeTextMuted) },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier.testTag("input_lens_roaster")
            )
        }
        Column(modifier = Modifier.weight(1.5f)) {
            Text("NAME", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.name,
                onValueChange = { v -> onUpdateParsed { it.copy(name = v) } },
                placeholder = { Text("e.g. Coffee name", color = CoffeeTextMuted) },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier.testTag("input_lens_name")
            )
        }
    }

    if (parsedResult.roaster.isBlank() && (rawText.isNotBlank() || isAnySideLoaded || parsedResult.hasAnyDetectedData())) {
        Spacer(modifier = Modifier.height(6.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(8.dp)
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
            Text("COUNTRY", fontSize = 9.sp, color = CoffeeTextMuted)
            Spacer(modifier = Modifier.height(4.dp))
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
                placeholder = "Country"
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("REGION", fontSize = 9.sp, color = CoffeeTextMuted)
            Spacer(modifier = Modifier.height(4.dp))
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
                onCustomRegionAdded = onCustomRegionAdded
            )
        }
        Column(modifier = Modifier.weight(0.95f)) {
            Text("ELEVATION", fontSize = 9.sp, color = CoffeeTextMuted)
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = parsedResult.altitude,
                onValueChange = { v -> onUpdateParsed { it.copy(altitude = v) } },
                placeholder = { Text("1800m", color = CoffeeTextMuted, fontSize = 11.sp) },
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                colors = coffeeTextFieldColors(),
                modifier = Modifier.testTag("input_lens_altitude")
            )
        }
    }
}

@Composable
private fun LensBeanDetailsSection(
    context: Context,
    parsedResult: ParsedLensResult,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("FARM / ESTATE / PRODUCER", fontSize = 9.sp, color = CoffeeTextMuted)
        OutlinedTextField(
            value = parsedResult.farm,
            onValueChange = { v -> onUpdateParsed { it.copy(farm = v) } },
            placeholder = { Text("e.g. Finca El Paraiso, Hacienda La Esmeralda", color = CoffeeTextMuted) },
            singleLine = true,
            colors = coffeeTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_lens_farm")
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("PROCESS", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.process,
                onValueChange = { v -> onUpdateParsed { it.copy(process = v) } },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_lens_process")
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("VARIETY", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.variety,
                onValueChange = { v -> onUpdateParsed { it.copy(variety = v) } },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_lens_variety")
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("ROAST LEVEL", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.roastLevel,
                onValueChange = { v -> onUpdateParsed { it.copy(roastLevel = v) } },
                placeholder = { Text("Light / Medium / Dark", color = CoffeeTextMuted, fontSize = 11.sp) },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_lens_roast_level")
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("ROAST DATE", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.roastDate,
                onValueChange = { v -> onUpdateParsed { it.copy(roastDate = v) } },
                placeholder = { Text("e.g. 19 Oct 2026", color = CoffeeTextMuted, fontSize = 11.sp) },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_lens_roast_date")
            )
        }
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
            .padding(horizontal = 10.dp, vertical = 8.dp)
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
                    modifier = Modifier.size(20.dp)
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
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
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
                .padding(horizontal = 8.dp, vertical = 6.dp)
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
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE5A93C)
                )
            }
            if (parsedResult.recipeAlternatives.size > 1) {
                Row(
                    modifier = Modifier
                        .background(CoffeePrimary, RoundedCornerShape(6.dp))
                        .clickable { onSwapAmbiguousRecipeOrder() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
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
        Column(modifier = Modifier.weight(1f)) {
            Text("DOSE (17–20g)", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.dose,
                onValueChange = { v -> onUpdateParsed { it.copy(dose = v) } },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier.testTag("input_lens_dose")
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("YIELD (35–40ml)", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.yieldMl,
                onValueChange = { v -> onUpdateParsed { it.copy(yieldMl = v) } },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier.testTag("input_lens_yield")
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("TIME (22–40s)", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.time,
                onValueChange = { v -> onUpdateParsed { it.copy(time = v) } },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier.testTag("input_lens_time")
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("GRIND (0.1–30.0)", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.grindSetting,
                onValueChange = { v -> onUpdateParsed { it.copy(grindSetting = v) } },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_lens_grind")
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("GRINDER TYPE", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.grinderType,
                onValueChange = { v -> onUpdateParsed { it.copy(grinderType = v) } },
                singleLine = true,
                colors = coffeeTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LensWaterTempRow(
        waterTempCelsius = parsedResult.waterTemp,
        onWaterTempCelsiusChanged = { stored -> onUpdateParsed { it.copy(waterTemp = stored) } }
    )

    Spacer(modifier = Modifier.height(8.dp))

    LensEquipmentSection(
        grinder = parsedResult.grinder,
        machine = parsedResult.machine,
        rememberedGrinders = rememberedGrinders,
        rememberedMachines = rememberedMachines,
        preferredGrinder = preferredGrinder,
        preferredMachine = preferredMachine,
        onGrinderChange = { v -> onUpdateParsed { it.copy(grinder = v) } },
        onMachineChange = { v -> onUpdateParsed { it.copy(machine = v) } },
        onRemoveGrinder = onRemoveRememberedGrinder,
        onRemoveMachine = onRemoveRememberedMachine
    )

    if (parsedResult.grinderType == "Upgrade") {
        Spacer(modifier = Modifier.height(6.dp))
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("UPGRADE DETAIL", fontSize = 9.sp, color = CoffeeTextMuted)
            OutlinedTextField(
                value = parsedResult.grinderUpgrade,
                onValueChange = { v -> onUpdateParsed { it.copy(grinderUpgrade = v) } },
                placeholder = { Text("e.g. SSP Burrs", color = CoffeeTextMuted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = coffeeTextFieldColors()
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("ROAST PROFILE", fontSize = 9.sp, color = CoffeeTextMuted)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ROAST_PROFILE_OPTIONS.forEach { option ->
                val isSelected = parsedResult.roast.equals(option, ignoreCase = true) ||
                    (option == "Moka pot / Ibrik" && (
                        parsedResult.roast.equals("Moka pot", ignoreCase = true) ||
                            parsedResult.roast.equals("Ibrik", ignoreCase = true)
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
                            onUpdateParsed { it.copy(roast = if (isSelected) "" else option) }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("chip_roast_$sanitizedTag")
                ) {
                    Text(
                        text = option,
                        color = if (isSelected) CoffeeBackground else CoffeeTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("TASTING NOTES", fontSize = 9.sp, color = CoffeeTextMuted)
        OutlinedTextField(
            value = parsedResult.notes,
            onValueChange = { v -> onUpdateParsed { it.copy(notes = v) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_lens_notes"),
            minLines = 2,
            maxLines = 3,
            colors = coffeeTextFieldColors()
        )
    }
}

@Composable
private fun LensWaterTempRow(
    waterTempCelsius: String,
    onWaterTempCelsiusChanged: (String) -> Unit
) {
    var lensTempUnit by remember { mutableStateOf(TempDisplayUnit.CELSIUS) }
    var waterTempDraft by remember(waterTempCelsius, lensTempUnit) {
        mutableStateOf(TempUnitHelper.formatEditableValue(waterTempCelsius, lensTempUnit))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        Text(
            text = "WATER TEMP",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            softWrap = false
        )
        OutlinedTextField(
            value = waterTempDraft,
            onValueChange = { input ->
                waterTempDraft = input
                val celsiusStorage = TempUnitHelper.parseUserInputToCelsiusStorage(input, lensTempUnit)
                onWaterTempCelsiusChanged(celsiusStorage)
            },
            placeholder = {
                Text(
                    text = if (lensTempUnit == TempDisplayUnit.KELVIN) "e.g. 366.15 K" else "e.g. 93°C",
                    color = CoffeeTextMuted,
                    fontSize = 11.sp
                )
            },
            suffix = {
                Text(lensTempUnit.label, fontSize = 10.sp, color = CoffeeTextMuted)
            },
            singleLine = true,
            colors = coffeeTextFieldColors(),
            modifier = Modifier
                .weight(1f)
                .testTag("input_lens_water_temp")
        )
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
    onMachineChange: (String) -> Unit,
    onRemoveGrinder: (String) -> Unit = {},
    onRemoveMachine: (String) -> Unit = {}
) {
    val handleRemoveGrinder: (String) -> Unit = { removed ->
        if (grinder.trim().equals(removed, ignoreCase = true)) {
            onGrinderChange("")
        }
        onRemoveGrinder(removed)
    }
    val handleRemoveMachine: (String) -> Unit = { removed ->
        if (machine.trim().equals(removed, ignoreCase = true)) {
            onMachineChange("")
        }
        onRemoveMachine(removed)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("GRINDER", fontSize = 9.sp, color = CoffeeTextMuted)
                    EquipmentDropdownBadge(
                        options = rememberedGrinders,
                        currentValue = grinder,
                        preferredValue = preferredGrinder,
                        onSelect = onGrinderChange,
                        onRemove = handleRemoveGrinder,
                        buttonTestTag = "btn_pick_lens_grinder",
                        optionTestTagPrefix = "option_lens_grinder",
                        contentDescription = "Select saved grinder"
                    )
                }
                OutlinedTextField(
                    value = grinder,
                    onValueChange = onGrinderChange,
                    placeholder = { Text("e.g. DF64 Gen 2", color = CoffeeTextMuted, fontSize = 11.sp) },
                    singleLine = true,
                    colors = coffeeTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_lens_grinder")
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("MACHINE", fontSize = 9.sp, color = CoffeeTextMuted)
                    EquipmentDropdownBadge(
                        options = rememberedMachines,
                        currentValue = machine,
                        preferredValue = preferredMachine,
                        onSelect = onMachineChange,
                        onRemove = handleRemoveMachine,
                        buttonTestTag = "btn_pick_lens_machine",
                        optionTestTagPrefix = "option_lens_machine",
                        contentDescription = "Select saved machine"
                    )
                }
                OutlinedTextField(
                    value = machine,
                    onValueChange = onMachineChange,
                    placeholder = { Text("e.g. Bianca V3", color = CoffeeTextMuted, fontSize = 11.sp) },
                    singleLine = true,
                    colors = coffeeTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_lens_machine")
                )
            }
        }
        if (rememberedGrinders.isNotEmpty()) {
            EquipmentQuickChipsRow(
                options = rememberedGrinders,
                selectedValue = grinder,
                onSelect = onGrinderChange,
                onRemove = handleRemoveGrinder,
                chipTagPrefix = "chip_lens_grinder",
                label = "MY GRINDERS"
            )
        }
        if (rememberedMachines.isNotEmpty()) {
            EquipmentQuickChipsRow(
                options = rememberedMachines,
                selectedValue = machine,
                onSelect = onMachineChange,
                onRemove = handleRemoveMachine,
                chipTagPrefix = "chip_lens_machine",
                label = "MY MACHINES"
            )
        }
    }
}

