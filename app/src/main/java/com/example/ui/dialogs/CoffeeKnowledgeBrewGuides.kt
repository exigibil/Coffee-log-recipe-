package com.example.ui.dialogs

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CatalogResourceLoader
import com.example.data.CatalogResourceLoader.mapObjects
import com.example.data.CatalogResourceLoader.toStringList
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.WaterPpmInputSection
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.WaterPpmHelper

const val SNAP_MANUAL_URL: String = "https://oddlyspecific.coffee/qr-manual"

data class BrewGuidePreset(
    val methodName: String,
    val brewMethod: String,
    val dose: String,
    val targetWaterMl: String,
    val yieldMl: String,
    val timeSec: Int,
    val grindSetting: String,
    val waterTemp: String,
    val waterPpm: String = "",
    val notes: String = "",
    val stages: List<BrewPourStageRecord>
)

data class BrewRatioItem(
    val name: String,
    val ratio: String,
    val desc: String
)

data class BrewRecipeGuide(
    val method: String,
    val badge: String,
    val iconEmoji: String,
    val ratio: String,
    val dose: String,
    val water: String,
    val time: String,
    val temp: String,
    val grindSize: String,
    val targetYield: String,
    val steps: List<String>,
    val proTips: String,
    val intro: String = "",
    val sourceName: String = "",
    val manualUrl: String = "",
    val preset: BrewGuidePreset? = null,
    val ratioGuide: List<BrewRatioItem> = emptyList(),
    val goldenRules: List<String> = emptyList(),
    val useSnapLogo: Boolean = false
)

fun isAllowedManualHttpUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") return false
    return !uri.host.isNullOrBlank()
}

private val cachedBrewGuides: List<BrewRecipeGuide> by lazy {
    CatalogResourceLoader.loadJsonArray("brew_guides.json").mapObjects { g ->
        val pObj = g.optJSONObject("preset")
        val preset = if (pObj != null) {
            BrewGuidePreset(
                methodName = pObj.optString("methodName"),
                brewMethod = pObj.optString("brewMethod"),
                dose = pObj.optString("dose"),
                targetWaterMl = pObj.optString("targetWaterMl"),
                yieldMl = pObj.optString("yieldMl"),
                timeSec = pObj.optInt("timeSec"),
                grindSetting = pObj.optString("grindSetting"),
                waterTemp = pObj.optString("waterTemp"),
                waterPpm = pObj.optString("waterPpm"),
                notes = pObj.optString("notes"),
                stages = pObj.optJSONArray("stages")?.mapObjects { st ->
                    BrewPourStageRecord(
                        stepNumber = st.optInt("stepNumber"),
                        label = st.optString("label"),
                        waterMl = st.optString("waterMl"),
                        timeSec = st.optInt("timeSec"),
                        snaps = if (st.isNull("snaps")) null else st.optInt("snaps")
                    )
                }.orEmpty()
            )
        } else null

        BrewRecipeGuide(
            method = g.optString("method"),
            badge = g.optString("badge"),
            iconEmoji = g.optString("iconEmoji"),
            ratio = g.optString("ratio"),
            dose = g.optString("dose"),
            water = g.optString("water"),
            time = g.optString("time"),
            temp = g.optString("temp"),
            grindSize = g.optString("grindSize"),
            targetYield = g.optString("targetYield"),
            steps = g.optJSONArray("steps")?.toStringList().orEmpty(),
            proTips = g.optString("proTips"),
            intro = g.optString("intro"),
            sourceName = g.optString("sourceName"),
            manualUrl = g.optString("manualUrl"),
            preset = preset,
            ratioGuide = g.optJSONArray("ratioGuide")?.mapObjects { r ->
                BrewRatioItem(
                    name = r.optString("name"),
                    ratio = r.optString("ratio"),
                    desc = r.optString("desc")
                )
            }.orEmpty(),
            goldenRules = g.optJSONArray("goldenRules")?.toStringList().orEmpty(),
            useSnapLogo = g.optBoolean("useSnapLogo", false)
        )
    }
}

fun buildDefaultBrewGuides(): List<BrewRecipeGuide> = cachedBrewGuides

@Composable
internal fun BrewGuideCard(
    guide: BrewRecipeGuide,
    index: Int,
    onUsePreset: (BrewGuidePreset) -> Unit
) {
    val context = LocalContext.current

    fun openSafeUrl(rawUrl: String) {
        if (!isAllowedManualHttpUrl(rawUrl)) {
            Toast.makeText(context, "Only http/https manual links are allowed", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl.trim()))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open manual link", Toast.LENGTH_SHORT).show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brew_guide_card_$index"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (guide.useSnapLogo) {
                        Snap029LogoBadge(
                            width = 36.dp,
                            height = 26.dp,
                            numberFontSize = 10.sp,
                            modifier = Modifier.testTag("snap_029_badge_card")
                        )
                    } else {
                        Text(text = guide.iconEmoji, fontSize = 20.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = guide.method,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CoffeeText
                    )
                }

                Box(
                    modifier = Modifier
                        .background(CoffeePrimary.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = guide.badge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }

            if (guide.intro.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = guide.intro,
                    fontSize = 11.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            BrewGuideParamsBox(guide = guide)

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Step-by-Step Procedure:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            guide.steps.forEachIndexed { idx, step ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .background(CoffeeSurfaceVariant, CircleShape)
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = step,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                    .border(1.dp, CoffeePrimary.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .padding(8.dp)
            ) {
                Text(
                    text = "💡 Pro Tip: ${guide.proTips}",
                    fontSize = 11.sp,
                    color = CoffeePrimary,
                    lineHeight = 15.sp
                )
            }

            if (guide.sourceName.isNotBlank() || guide.manualUrl.isNotBlank() || guide.preset != null) {
                Spacer(modifier = Modifier.height(10.dp))
                BrewGuideFooterActions(
                    guide = guide,
                    index = index,
                    onOpenManual = { openSafeUrl(guide.manualUrl) },
                    onUsePreset = { guide.preset?.let(onUsePreset) }
                )
            }
        }
    }
}

@Composable
private fun BrewGuideParamsBox(guide: BrewRecipeGuide) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        GuideParamRow(label = "⚖️ Brew Ratio", value = guide.ratio, isBold = true)
        GuideParamRow(label = "☕ Coffee Dose", value = guide.dose)
        GuideParamRow(label = "💧 Brew Water", value = guide.water)
        GuideParamRow(label = "⏱️ Brew Time", value = guide.time)
        GuideParamRow(label = "🌡️ Temperature", value = guide.temp)
        GuideParamRow(label = "⚙️ Grind Size", value = guide.grindSize)
        GuideParamRow(label = "🎯 Target Output", value = guide.targetYield)
    }
}

@Composable
private fun GuideParamRow(label: String, value: String, isBold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 11.sp, color = CoffeeTextMuted)
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
            color = if (isBold) CoffeePrimary else CoffeeText
        )
    }
}

@Composable
private fun BrewGuideFooterActions(
    guide: BrewRecipeGuide,
    index: Int,
    onOpenManual: () -> Unit,
    onUsePreset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (guide.sourceName.isNotBlank()) {
            Text(
                text = "Source: ${guide.sourceName}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText
            )
        }
        if (guide.manualUrl.isNotBlank()) {
            Text(
                text = guide.manualUrl,
                fontSize = 11.sp,
                color = CoffeePrimary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clickable(enabled = isAllowedManualHttpUrl(guide.manualUrl), onClick = onOpenManual)
                    .padding(vertical = 2.dp)
                    .testTag("link_brew_guide_manual_$index")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (guide.manualUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = onOpenManual,
                    enabled = isAllowedManualHttpUrl(guide.manualUrl),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_brew_manual_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInBrowser,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Open manual",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1
                    )
                }
            }
            if (guide.preset != null) {
                Button(
                    onClick = onUsePreset,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_use_brew_guide_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Use this recipe",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeOnPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun UseBrewGuideRecipeDialog(
    preset: BrewGuidePreset,
    allCoffees: List<CoffeeWithRecipes>,
    initialCoffeeId: String? = null,
    preferredGrinder: String = "",
    onDismiss: () -> Unit,
    onConfirmSave: (
        targetCoffeeId: String?,
        newCoffeeName: String,
        newCoffeeRoaster: String,
        filledPreset: BrewGuidePreset,
        grinder: String
    ) -> Unit
) {
    var selectedCoffee by remember(allCoffees, initialCoffeeId) {
        mutableStateOf(
            allCoffees.find { it.coffee.id == initialCoffeeId } ?: allCoffees.firstOrNull()
        )
    }
    var useNewCoffee by remember(allCoffees) { mutableStateOf(allCoffees.isEmpty()) }
    var coffeeMenuExpanded by remember { mutableStateOf(false) }

    var newCoffeeName by remember { mutableStateOf("") }
    var newCoffeeRoaster by remember { mutableStateOf("") }
    var grinder by remember(preferredGrinder) { mutableStateOf(preferredGrinder) }
    var dose by remember(preset) { mutableStateOf(preset.dose) }
    var targetWaterMl by remember(preset) { mutableStateOf(preset.targetWaterMl) }
    var yieldMl by remember(preset) { mutableStateOf(preset.yieldMl) }
    var grindSetting by remember(preset) { mutableStateOf(preset.grindSetting) }
    var waterTemp by remember(preset) { mutableStateOf(preset.waterTemp) }
    var waterPpm by remember(preset) { mutableStateOf(preset.waterPpm) }
    var notes by remember(preset) { mutableStateOf(preset.notes) }

    val canSave = if (useNewCoffee) newCoffeeName.isNotBlank() else selectedCoffee != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_use_brew_guide_recipe"),
        title = {
            Text(
                text = "New ${preset.brewMethod} Brew Recipe",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (allCoffees.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GuideTargetToggleChip(
                            label = "Existing Coffee",
                            selected = !useNewCoffee,
                            onClick = { useNewCoffee = false },
                            modifier = Modifier.weight(1f)
                        )
                        GuideTargetToggleChip(
                            label = "New Coffee",
                            selected = useNewCoffee,
                            onClick = { useNewCoffee = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!useNewCoffee && allCoffees.isNotEmpty()) {
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .clickable { coffeeMenuExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("dropdown_brew_guide_coffee"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedCoffee?.let { "${it.coffee.roaster} – ${it.coffee.name}" }
                                    ?: "Choose coffee…",
                                fontSize = 12.sp,
                                color = CoffeeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary)
                        }
                        DropdownMenu(
                            expanded = coffeeMenuExpanded,
                            onDismissRequest = { coffeeMenuExpanded = false },
                            modifier = Modifier.background(CoffeeSurfaceVariant)
                        ) {
                            allCoffees.take(30).forEach { cwr ->
                                DropdownMenuItem(
                                    text = { Text("${cwr.coffee.roaster} – ${cwr.coffee.name}", fontSize = 12.sp, color = CoffeeText) },
                                    onClick = {
                                        selectedCoffee = cwr
                                        coffeeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    GuideFormField("Coffee Name *", newCoffeeName, { newCoffeeName = it }, "input_guide_new_coffee_name")
                    GuideFormField("Roaster", newCoffeeRoaster, { newCoffeeRoaster = it }, "input_guide_new_coffee_roaster")
                }

                GuideFormField("Grinder", grinder, { grinder = it }, "input_guide_grinder")

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideFormField("Dose (g)", dose, { dose = it }, "input_guide_dose", Modifier.weight(1f))
                    GuideFormField("Water (ml)", targetWaterMl, { targetWaterMl = it }, "input_guide_water", Modifier.weight(1f))
                    GuideFormField("Yield (ml)", yieldMl, { yieldMl = it }, "input_guide_yield", Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideFormField("Grind", grindSetting, { grindSetting = it }, "input_guide_grind", Modifier.weight(1f))
                    GuideFormField("Temp (°C)", waterTemp, { waterTemp = it }, "input_guide_temp", Modifier.weight(1f))
                }

                WaterPpmInputSection(
                    waterPpm = waterPpm,
                    isEspresso = false,
                    onValueChange = { waterPpm = it },
                    fieldTestTag = "input_guide_water_ppm",
                    hintTestTag = "hint_guide_water_ppm",
                    infoTestTag = "info_guide_water_ppm"
                )

                GuideFormField("Notes", notes, { notes = it }, "input_guide_notes")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updatedPreset = preset.copy(
                        dose = dose.trim(),
                        targetWaterMl = targetWaterMl.trim(),
                        yieldMl = yieldMl.trim(),
                        grindSetting = grindSetting.trim(),
                        waterTemp = waterTemp.trim(),
                        waterPpm = WaterPpmHelper.normalizeForStorage(waterPpm),
                        notes = notes.trim().take(200)
                    )
                    onConfirmSave(
                        if (useNewCoffee) null else selectedCoffee?.coffee?.id,
                        newCoffeeName.trim(),
                        newCoffeeRoaster.trim(),
                        updatedPreset,
                        grinder.trim()
                    )
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_use_brew_guide")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = CoffeeOnPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Save Recipe", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
private fun GuideTargetToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .background(
                color = if (selected) CoffeePrimary.copy(alpha = 0.18f) else CoffeeSurfaceVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) CoffeePrimary else CoffeeTextSecondary
        )
    }
}

@Composable
private fun GuideFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(text = label, fontSize = 10.sp, color = CoffeeTextMuted, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(2.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag)
        )
    }
}

private data class BrewMethodTabMeta(
    val label: String,
    val tag: String
)

private val brewMethodTabs = listOf(
    BrewMethodTabMeta(label = "Espresso", tag = "brew_method_tab_espresso"),
    BrewMethodTabMeta(label = "V60", tag = "brew_method_tab_v60"),
    BrewMethodTabMeta(label = "Snap", tag = "brew_method_tab_snap"),
    BrewMethodTabMeta(label = "AeroPress", tag = "brew_method_tab_aeropress"),
    BrewMethodTabMeta(label = "Cold Brew", tag = "brew_method_tab_cold_brew"),
    BrewMethodTabMeta(label = "French Press", tag = "brew_method_tab_french_press")
)

@Composable
fun BrewScienceGuidesContent(
    onUsePreset: (BrewGuidePreset) -> Unit
) {
    val brewGuides = remember { buildDefaultBrewGuides() }
    var selectedGuideIndex by remember { mutableIntStateOf(0) }
    val safeIndex = selectedGuideIndex.coerceIn(0, brewGuides.lastIndex.coerceAtLeast(0))

    Column(modifier = Modifier.fillMaxSize()) {
        BrewMethodTabsBar(
            guides = brewGuides,
            selectedIndex = safeIndex,
            onSelectIndex = { selectedGuideIndex = it }
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("knowledge_brew_guides_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeGuide = brewGuides[safeIndex]

            item(key = "guide_$safeIndex") {
                BrewGuideCard(
                    guide = activeGuide,
                    index = safeIndex,
                    onUsePreset = onUsePreset
                )
            }

            if (activeGuide.ratioGuide.isNotEmpty() || activeGuide.goldenRules.isNotEmpty()) {
                item(key = "ratios_rules_$safeIndex") {
                    RecipeRatiosAndGoldenRulesSection(
                        guide = activeGuide,
                        index = safeIndex
                    )
                }
            }

            item(key = "extraction_science") {
                ExtractionScienceOverviewCard()
            }
        }
    }
}

@Composable
private fun RecipeRatiosAndGoldenRulesSection(
    guide: BrewRecipeGuide,
    index: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (guide.ratioGuide.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_recipe_brew_ratios_$index"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "☕ Standard Brew Ratios",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    guide.ratioGuide.forEachIndexed { idx, item ->
                        if (idx > 0) Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = item.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CoffeeText)
                                Text(text = item.desc, fontSize = 10.sp, color = CoffeeTextMuted)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.ratio,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = CoffeePrimary
                            )
                        }
                    }
                }
            }
        }

        if (guide.goldenRules.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_recipe_golden_rules_$index"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🎛️ Dial-in Golden Rules",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    guide.goldenRules.forEach { rule ->
                        Text(
                            text = "• $rule",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrewMethodTabsBar(
    guides: List<BrewRecipeGuide>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brew_method_tab_bar"),
        shape = RoundedCornerShape(10.dp),
        color = CoffeeSurface,
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            brewMethodTabs.chunked(3).forEachIndexed { rowIndex, rowTabs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rowTabs.forEachIndexed { colIndex, tab ->
                        val tabIndex = rowIndex * 3 + colIndex
                        val isSelected = selectedIndex == tabIndex
                        val guide = guides.getOrNull(tabIndex)
                        val emoji = guide?.iconEmoji.orEmpty()
                        val useSnapLogo = guide?.useSnapLogo == true
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) CoffeePrimary.copy(alpha = 0.18f) else CoffeeSurfaceVariant.copy(alpha = 0.55f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) CoffeePrimary.copy(alpha = 0.7f) else CoffeeBorder.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectIndex(tabIndex) }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag(tab.tag),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (useSnapLogo) {
                                    Snap029LogoBadge(
                                        width = 26.dp,
                                        height = 19.dp,
                                        numberFontSize = 7.5.sp,
                                        modifier = Modifier.testTag("snap_029_badge_tab")
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                } else if (emoji.isNotEmpty()) {
                                    Text(text = emoji, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CoffeePrimary else CoffeeTextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractionScienceOverviewCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "🔬 The Science of Coffee Extraction",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Only ~30% of a coffee bean can dissolve in water (the other ~70% is woody fiber). Extraction % is how much of the grounds dissolved into your cup — aim for 18%–22% for sweetness before harsh bitterness comes out.",
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExtractionPill(
                    title = "<18% Under-extracted",
                    desc = "Pulled too little flavor — sour, salty, thin.\nFix: Grind finer or brew longer.",
                    color = Color(0xFFEF5350),
                    modifier = Modifier.weight(1f)
                )
                ExtractionPill(
                    title = "18%–22% Sweet Spot",
                    desc = "Balanced extraction — sweet fruit, smooth body.\nTarget: Keep grind & time here.",
                    color = CoffeePrimary,
                    modifier = Modifier.weight(1f)
                )
                ExtractionPill(
                    title = ">22% Over-extracted",
                    desc = "Pulled too much — bitter, dry, woody finish.\nFix: Grind coarser or brew shorter.",
                    color = Color(0xFFAB47BC),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "💧 Water Guide: Aim for 120–150 ppm total minerals (TDS) — 50–70 ppm hardness (minerals that pull out flavor & sweetness) and 40–50 ppm alkalinity (buffers sharp sourness).",
                fontSize = 10.5.sp,
                color = CoffeeTextMuted,
                lineHeight = 14.5.sp
            )
        }
    }
}

@Composable
private fun ExtractionPill(
    title: String,
    desc: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .padding(6.dp)
    ) {
        Text(text = title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = desc, fontSize = 9.sp, color = CoffeeTextSecondary, lineHeight = 12.sp)
    }
}

@Composable
private fun Snap029LogoBadge(
    width: Dp,
    height: Dp,
    numberFontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val stripeColors = remember {
        listOf(
            Color(0xFF4A1822), // Burgundy (outermost)
            Color(0xFFC2282B), // Crimson red
            Color(0xFFE0641B), // Burnt orange
            Color(0xFFF0B41C)  // Golden yellow (innermost)
        )
    }
    val innerBandPadding = height * 0.32f
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFF3EFE6))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .semantics { contentDescription = "SNAP 029 logo" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeWidth = size.minDimension * 0.08f
            val baseRadius = size.minDimension * 0.34f
            stripeColors.forEachIndexed { idx, color ->
                val offset = (idx + 0.5f) * stripeWidth
                val cornerR = (baseRadius - offset).coerceAtLeast(stripeWidth * 0.5f)
                val path = Path().apply {
                    moveTo(offset, -1f)
                    lineTo(offset, size.height - offset - cornerR)
                    quadraticTo(offset, size.height - offset, offset + cornerR, size.height - offset)
                    lineTo(size.width + 1f, size.height - offset)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = stripeWidth + 0.5f, cap = StrokeCap.Butt)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = innerBandPadding, bottom = innerBandPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "029",
                fontSize = numberFontSize,
                lineHeight = numberFontSize,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1F1A18),
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

