package com.example.ui.dialogs

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CustomLabelCategory
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun LensCustomModelTrainerCard(
    rawText: String,
    detectedOriginCountry: String = "",
    detectedRegion: String = "",
    detectedElevation: String = "",
    parsedResult: ParsedLensResult = ParsedLensResult(),
    modelStats: CustomModelStats,
    trainedExamples: List<TrainedLabelExample> = emptyList(),
    onTrainExample: (target: CustomLabelTarget, sampleLine: String, correctedValue: String) -> Unit,
    onRemoveExample: (TrainedLabelExample) -> Unit = {},
    onResetModel: () -> Unit
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var trainingSampleLine by remember { mutableStateOf("") }
    var correctedValue by remember { mutableStateOf("") }
    var selectedTarget by remember { mutableStateOf(CustomLabelTarget.ORIGIN_COUNTRY) }

    val beanTargets = remember {
        CustomLabelTarget.entries.filter { it.isUiTrainable && it.category == CustomLabelCategory.BEAN }
    }
    val recipeTargets = remember {
        CustomLabelTarget.entries.filter { it.isUiTrainable && it.category == CustomLabelCategory.RECIPE }
    }

    val ocrLines = remember(rawText) {
        rawText.lines()
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .take(12)
    }

    val ocrWords = remember(rawText) {
        rawText.split(Regex("""[\s,·|/;()\[\]]+"""))
            .map { it.trim().trim('.', ':', '-', '–') }
            .filter { token ->
                token.length >= 2 &&
                    token.any { it.isLetterOrDigit() } &&
                    ocrLines.none { it.equals(token, ignoreCase = false) }
            }
            .distinct()
            .take(16)
    }

    LaunchedEffect(rawText) {
        if (trainingSampleLine.isBlank() && ocrLines.isNotEmpty()) {
            trainingSampleLine = ocrLines.firstOrNull { line ->
                line.any { it.isLetterOrDigit() }
            } ?: ocrLines.first()
        }
    }

    val statsSubtitle = remember(modelStats) {
        if (modelStats.totalTrainedExamples == 0) {
            "Trained samples: 0 (Tap a line or word below to train)"
        } else {
            val activeParts = CustomLabelTarget.entries
                .filter { it.isUiTrainable }
                .mapNotNull { t ->
                    val c = modelStats.countFor(t)
                    if (c > 0) "${t.displayName} $c" else null
                }
            if (activeParts.isNotEmpty()) {
                "Trained samples: ${modelStats.totalTrainedExamples} (${activeParts.joinToString(" · ")})"
            } else {
                "Trained samples: ${modelStats.totalTrainedExamples}"
            }
        }
    }

    fun fallbackDetectedFor(target: CustomLabelTarget): String = when (target) {
        CustomLabelTarget.ORIGIN_COUNTRY -> parsedResult.originCountry.ifBlank { detectedOriginCountry }
        CustomLabelTarget.REGION -> parsedResult.originZone.ifBlank { detectedRegion }
        CustomLabelTarget.ELEVATION -> parsedResult.altitude.ifBlank { detectedElevation }
        CustomLabelTarget.VARIETY -> parsedResult.variety
        CustomLabelTarget.PROCESS -> parsedResult.process
        CustomLabelTarget.ROASTER -> parsedResult.roaster
        CustomLabelTarget.COFFEE_NAME -> parsedResult.name
        CustomLabelTarget.FARM -> parsedResult.farm
        CustomLabelTarget.ROAST_LEVEL -> parsedResult.roastLevel
        CustomLabelTarget.NOTES -> parsedResult.notes
        CustomLabelTarget.DOSE -> parsedResult.dose
        CustomLabelTarget.YIELD -> parsedResult.yieldMl
        CustomLabelTarget.TIME -> parsedResult.time
        CustomLabelTarget.GRIND_SETTING -> parsedResult.grindSetting
        CustomLabelTarget.WATER_TEMP -> parsedResult.waterTemp
        CustomLabelTarget.ROAST_DATE -> parsedResult.roastDate
    }.trim()

    val fallbackCandidate = fallbackDetectedFor(selectedTarget)
    val canTrainSelected = trainingSampleLine.isNotBlank() || fallbackCandidate.isNotBlank()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_lens_custom_model_trainer"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp)
                    .testTag("btn_toggle_model_trainer"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ModelTraining,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "ML Kit Bag Label Trainer",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        Text(
                            text = statsSubtitle,
                            fontSize = 10.sp,
                            color = CoffeeTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse trainer" else "Expand trainer",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "How it works: tap a scanned line/word (or type a typo like BKENYA), optionally type the corrected value, pick any Bean or Recipe field below, then tap Train.",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 15.sp
                    )

                    if (ocrLines.isNotEmpty()) {
                        Text(
                            text = "TAP AN OCR LINE TO TRAIN:",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ocrLines.forEachIndexed { idx, line ->
                                val selected = trainingSampleLine == line
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface)
                                        .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                                        .clickable { trainingSampleLine = line }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .testTag("chip_trainer_ocr_line_$idx")
                                ) {
                                    Text(
                                        text = line,
                                        fontSize = 11.sp,
                                        color = if (selected) CoffeePrimary else CoffeeText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (ocrWords.isNotEmpty()) {
                        Text(
                            text = "OR TAP A SINGLE WORD:",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ocrWords.forEachIndexed { idx, word ->
                                val selected = trainingSampleLine == word
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface)
                                        .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                                        .clickable { trainingSampleLine = word }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("chip_trainer_ocr_word_$idx")
                                ) {
                                    Text(
                                        text = word,
                                        fontSize = 11.sp,
                                        color = if (selected) CoffeePrimary else CoffeeText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = trainingSampleLine,
                        onValueChange = { trainingSampleLine = it },
                        label = { Text("Scanned OCR text / word", fontSize = 11.sp) },
                        placeholder = { Text("e.g. SL28, BKENYA, 38ml, or 12.5", color = CoffeeTextMuted, fontSize = 11.sp) },
                        singleLine = true,
                        colors = coffeeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_trainer_sample_line")
                    )

                    OutlinedTextField(
                        value = correctedValue,
                        onValueChange = { correctedValue = it },
                        label = { Text("Save as / fix typo (optional)", fontSize = 11.sp) },
                        placeholder = { Text("e.g. Kenia, SL28 & SL34, or 38", color = CoffeeTextMuted, fontSize = 11.sp) },
                        singleLine = true,
                        colors = coffeeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_trainer_corrected_value")
                    )

                    Text(
                        text = "ASSIGN TO FIELD (BEAN & ORIGIN):",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted
                    )
                    TrainerTargetChipRow(
                        targets = beanTargets,
                        selectedTarget = selectedTarget,
                        modelStats = modelStats,
                        onSelectTarget = { selectedTarget = it }
                    )

                    Text(
                        text = "ASSIGN TO FIELD (RECIPE & BREW):",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted
                    )
                    TrainerTargetChipRow(
                        targets = recipeTargets,
                        selectedTarget = selectedTarget,
                        modelStats = modelStats,
                        onSelectTarget = { selectedTarget = it }
                    )

                    Button(
                        onClick = {
                            val candidate = trainingSampleLine.trim().ifBlank { fallbackCandidate }
                            if (candidate.isNotBlank()) {
                                onTrainExample(selectedTarget, candidate, correctedValue.trim())
                                correctedValue = ""
                                Toast.makeText(context, "Trained ${selectedTarget.displayName} ✓", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = canTrainSelected,
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_train_selected_field")
                    ) {
                        Icon(
                            imageVector = if (selectedTarget.category == CustomLabelCategory.BEAN) {
                                Icons.Default.LocalCafe
                            } else {
                                Icons.Default.Tune
                            },
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Train ${selectedTarget.displayName}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeOnPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (trainedExamples.isNotEmpty()) {
                        Text(
                            text = "LEARNED RULES (${trainedExamples.size}):",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            trainedExamples.forEachIndexed { idx, ex ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CoffeeSurface, RoundedCornerShape(6.dp))
                                        .border(0.5.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                                        .padding(start = 8.dp, end = 2.dp, top = 3.dp, bottom = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val ruleLabel = buildString {
                                        append("${ex.target.displayName}: \"${ex.rawLine}\"")
                                        if (ex.correctedValue.isNotBlank()) {
                                            append(" → \"${ex.correctedValue}\"")
                                        }
                                    }
                                    Text(
                                        text = ruleLabel,
                                        fontSize = 10.sp,
                                        color = CoffeeText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("trained_rule_item_$idx")
                                    )
                                    IconButton(
                                        onClick = { onRemoveExample(ex) },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("btn_remove_trained_rule_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove trained rule",
                                            tint = CoffeeTextMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (modelStats.totalTrainedExamples > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    onResetModel()
                                    Toast.makeText(context, "Custom label model reset to baseline", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("btn_reset_custom_model")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = "Reset custom model",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset Trained Weights", fontSize = 11.sp, color = CoffeeTextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainerTargetChipRow(
    targets: List<CustomLabelTarget>,
    selectedTarget: CustomLabelTarget,
    modelStats: CustomModelStats,
    onSelectTarget: (CustomLabelTarget) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        targets.forEach { target ->
            val isSelected = selectedTarget == target
            val count = modelStats.countFor(target)
            val label = if (count > 0) "${target.displayName} ($count)" else target.displayName
            Box(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) CoffeePrimary else CoffeeSurface)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) CoffeePrimary else CoffeeBorder,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelectTarget(target) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("chip_train_target_${target.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) CoffeeOnPrimary else CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
