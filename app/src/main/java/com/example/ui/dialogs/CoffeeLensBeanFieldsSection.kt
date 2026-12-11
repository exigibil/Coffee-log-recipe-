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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.CountryDropdownField
import com.example.ui.components.LocalCoffeeProcessActions
import com.example.ui.components.ProcessSelectorField
import com.example.ui.components.RegionDropdownField
import com.example.ui.components.resolveOriginCountryChange
import com.example.ui.components.resolveOriginRegionChange
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun LensDetectedFieldsHeader(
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
internal fun LensRoasterAndNameRow(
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
        CompactLabeledField(
            label = "ROASTER",
            value = parsedResult.roaster,
            onValueChange = { v -> onUpdateParsed { it.copy(roaster = v) } },
            placeholder = "e.g. Guido",
            fieldTestTag = "input_lens_roaster",
            modifier = Modifier.weight(1f)
        )
        CompactLabeledField(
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
internal fun LensOriginAndAltitudeRow(
    parsedResult: ParsedLensResult,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)?,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null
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
                        val (finalCountry, nextZone) = resolveOriginCountryChange(newCountry, cur.originZone)
                        val full = if (finalCountry.isNotBlank() && nextZone.isNotBlank()) {
                            "$finalCountry · $nextZone"
                        } else {
                            finalCountry.ifBlank { nextZone }
                        }
                        cur.copy(
                            originCountry = finalCountry,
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
                        val (finalCountry, finalZone) = resolveOriginRegionChange(cur.originCountry, rawZone)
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
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "input_lens_origin_zone",
                placeholder = "Region",
                onCustomRegionAdded = onCustomRegionAdded,
                onCustomRegionDeleted = onCustomRegionDeleted,
                compact = true
            )
        }
        CompactLabeledField(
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
internal fun LensBeanDetailsSection(
    context: Context,
    parsedResult: ParsedLensResult,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactLabeledField(
            label = "FARM / ESTATE",
            value = parsedResult.farm,
            onValueChange = { v -> onUpdateParsed { it.copy(farm = v) } },
            placeholder = "e.g. Finca El Paraiso",
            fieldTestTag = "input_lens_farm",
            modifier = Modifier.weight(1.3f)
        )
        CompactLabeledField(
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
        ProcessSelectorField(
            value = parsedResult.process,
            onValueChange = { v -> onUpdateParsed { it.copy(process = v) } },
            label = "PROCESS",
            placeholder = "Washed / Natural",
            fieldTestTag = "input_lens_process",
            minHeight = 34.dp,
            modifier = Modifier.weight(1f)
        )
        CompactLabeledField(
            label = "VARIETY",
            value = parsedResult.variety,
            onValueChange = { v -> onUpdateParsed { it.copy(variety = v) } },
            placeholder = "e.g. Geisha, SL28",
            fieldTestTag = "input_lens_variety",
            modifier = Modifier.weight(1f)
        )
    }

    val liveProcesses by LocalCoffeeProcessActions.current.processesFlow.collectAsState()
    val processSuggestions = remember(parsedResult.process, liveProcesses) {
        val q = parsedResult.process.trim()
        if (q.isBlank()) emptyList()
        else liveProcesses
            .map { it.canonicalName }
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
internal fun LensDigitalPassportBanner(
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
