package com.example.ui.dialogs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.model.PublicRecipe
import com.example.data.model.PublicRecipeValidator
import com.example.ui.components.CoffeeModalHeader
import com.example.ui.components.WaterPpmCardBadge
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeBrewAccent
import com.example.ui.theme.CoffeeBrewBorder
import com.example.ui.theme.CoffeeBrewSurface
import com.example.ui.theme.CoffeeBrewSurfaceVariant
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun CommunityRecipeDetailContent(
    recipe: PublicRecipe,
    isImported: Boolean,
    isStarred: Boolean,
    onImport: () -> Unit,
    onToggleStar: (() -> Unit)?,
    onBack: () -> Unit,
    onCloseAll: () -> Unit
) {
    BackHandler(onBack = onBack)

    val stages = remember(recipe.pourStagesJson) {
        BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
    }
    val isBrew = recipe.recipeType.equals(RECIPE_TYPE_BREW, ignoreCase = true) ||
        recipe.brewMethod.isNotBlank() ||
        stages.isNotEmpty()
    val yieldDisplay = remember(isBrew, recipe.yieldMl, recipe.targetWaterMl) {
        PublicRecipeValidator.formatYieldForDisplay(isBrew, recipe.yieldMl, recipe.targetWaterMl)
    }
    val outputRaw = if (isBrew) recipe.yieldMl.ifBlank { recipe.targetWaterMl } else recipe.yieldMl
    val ratioDisplay = remember(recipe.dose, outputRaw) {
        PublicRecipeValidator.formatRatio(recipe.dose, outputRaw)
    }
    val timeDisplay = remember(recipe.time) {
        PublicRecipeValidator.formatTimeForDisplay(recipe.time)
    }
    val typeLabel = if (isBrew) recipe.brewMethod.ifBlank { "Brew" } else "Espresso"
    val grinderText = remember(recipe.grinder, recipe.grinderType, recipe.grinderUpgrade) {
        buildString {
            append(recipe.grinder.ifBlank { "—" })
            if (recipe.grinderType.equals("Upgrade", ignoreCase = true) ||
                recipe.grinderType.equals("Other", ignoreCase = true)
            ) {
                append(" (${recipe.grinderType}")
                if (recipe.grinderUpgrade.isNotBlank()) append(": ${recipe.grinderUpgrade}")
                append(")")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dialog_inspect_community_recipe")
    ) {
        CoffeeModalHeader(
            title = recipe.coffeeName,
            subtitle = "${recipe.roaster} · $typeLabel",
            titleFontSize = 16.sp,
            onBack = onBack,
            backTestTag = "btn_back_inspect_recipe",
            backContentDescription = "Back to Community list",
            closeButtonSize = 48.dp,
            closeTestTag = "btn_close_inspect_recipe",
            onDismiss = onCloseAll
        )

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = CoffeeBorder)
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(CoffeeSurfaceVariant, RoundedCornerShape(999.dp))
                        .border(0.75.dp, CoffeeBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = recipe.authorName,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (recipe.roast.isNotBlank()) InspectInfoBadge(recipe.roast, isAccent = false)
                if (!ratioDisplay.isNullOrBlank()) InspectInfoBadge("Ratio $ratioDisplay", isAccent = true)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (isBrew) CoffeeBrewSurface else CoffeeBackground,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isBrew) CoffeeBrewBorder else CoffeeBorder)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "RECIPE PARAMETERS",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isBrew) CoffeeBrewAccent else CoffeePrimary,
                        letterSpacing = 0.6.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InspectMetricTile(
                            label = "Dose",
                            value = if (recipe.dose.isNotBlank()) "${recipe.dose}g" else "—",
                            modifier = Modifier.weight(1f)
                        )
                        InspectMetricTile(
                            label = if (isBrew) "Water / Yield" else "Yield",
                            value = yieldDisplay.ifBlank { "—" },
                            modifier = Modifier.weight(1f)
                        )
                        InspectMetricTile(
                            label = "Time",
                            value = timeDisplay.ifBlank { "—" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = (if (isBrew) CoffeeBrewBorder else CoffeeBorder).copy(alpha = 0.55f))
                    InspectDetailRow("Grinder", grinderText)
                    if (recipe.grindSetting.isNotBlank()) {
                        InspectDetailRow("Grind Setting", recipe.grindSetting)
                    }
                    if (recipe.machine.isNotBlank()) {
                        InspectDetailRow(if (isBrew) "Brewer" else "Machine", recipe.machine)
                    }
                    if (isBrew && recipe.targetWaterMl.isNotBlank()) {
                        InspectDetailRow("Target Water", "${recipe.targetWaterMl} ml")
                    }
                    if (recipe.waterPpm.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Water TDS", fontSize = 11.sp, color = CoffeeTextMuted)
                            WaterPpmCardBadge(
                                waterPpm = recipe.waterPpm,
                                testTag = "badge_inspect_water_ppm_${recipe.id}"
                            )
                        }
                    }
                }
            }

            if (stages.isNotEmpty()) {
                val isSnap = recipe.brewMethod.equals("Snap", ignoreCase = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoffeeBrewSurfaceVariant.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                        .border(1.dp, CoffeeBrewBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                        .testTag("inspect_pour_stages_${recipe.id}"),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "${recipe.brewMethod.ifBlank { "Brew" }} Pour Stages (${stages.size})",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeBrewAccent
                    )
                    stages.forEachIndexed { idx, st ->
                        val snapTag = if (isSnap && (st.snaps ?: 0) > 0) " · Snap ${st.snaps}" else ""
                        Text(
                            text = "#${st.stepNumber} ${st.label}: ${st.waterMl.ifBlank { "0" }}ml · ${st.timeSec}s$snapTag",
                            fontSize = 11.sp,
                            color = CoffeeText
                        )
                        if (idx < stages.lastIndex && st.waitSec > 0) {
                            Text(
                                text = "  ↳ Wait ${st.waitSec}s before ${stages[idx + 1].label}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = CoffeePrimary
                            )
                        }
                    }
                }
            }

            val hasBeanMeta = recipe.origin.isNotBlank() ||
                recipe.process.isNotBlank() ||
                recipe.variety.isNotBlank() ||
                recipe.tastingNotes.isNotBlank()
            if (hasBeanMeta) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CoffeeSurfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.75.dp, CoffeeBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "COFFEE PROFILE",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.6.sp
                        )
                        if (recipe.origin.isNotBlank()) InspectDetailRow("Origin", recipe.origin)
                        if (recipe.process.isNotBlank()) InspectDetailRow("Process", recipe.process)
                        if (recipe.variety.isNotBlank()) InspectDetailRow("Variety", recipe.variety)
                        if (recipe.tastingNotes.isNotBlank()) InspectDetailRow("Tasting Notes", recipe.tastingNotes)
                    }
                }
            }

            if (recipe.notes.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CoffeeSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.75.dp, CoffeeBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "AUTHOR NOTES",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = recipe.notes,
                            fontSize = 11.5.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = CoffeeBorder)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onToggleStar?.invoke() },
                enabled = onToggleStar != null,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 60.dp)
                    .testTag("btn_inspect_star_recipe_${recipe.id}"),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isStarred) CoffeePrimary.copy(alpha = 0.16f) else CoffeeBackground,
                    contentColor = if (isStarred) CoffeePrimary else CoffeeTextSecondary
                ),
                border = BorderStroke(1.dp, if (isStarred) CoffeePrimary else CoffeeBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = if (isStarred) Icons.Default.Star else Icons.Default.StarOutline,
                    contentDescription = if (isStarred) "Unstar recipe" else "Star recipe",
                    tint = if (isStarred) CoffeePrimary else CoffeeTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = recipe.starCount.toString(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isStarred) CoffeePrimary else CoffeeText
                )
            }

            Button(
                onClick = onImport,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_inspect_import_recipe_${recipe.id}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isImported) CoffeeSuccess else CoffeePrimary,
                    contentColor = CoffeeBackground
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = if (isImported) Icons.Default.Check else Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isImported) "Saved to My Log" else "Save to My Log",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InspectInfoBadge(text: String, isAccent: Boolean) {
    Box(
        modifier = Modifier
            .background(
                if (isAccent) CoffeePrimary.copy(alpha = 0.14f) else CoffeeBackground,
                RoundedCornerShape(999.dp)
            )
            .border(
                0.75.dp,
                if (isAccent) CoffeePrimary.copy(alpha = 0.5f) else CoffeeBorder,
                RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isAccent) CoffeePrimary else CoffeeTextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun InspectMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(CoffeeSurface, RoundedCornerShape(8.dp))
            .border(0.75.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 9.5.sp, color = CoffeeTextMuted, maxLines = 1)
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InspectDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = CoffeeTextMuted,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeeText,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
