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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CustomLabelCategory
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.ui.theme.CoffeeBackground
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
    var showLearnedRulesModal by remember { mutableStateOf(false) }
    var trainingSampleLine by remember { mutableStateOf("") }
    var correctedValue by remember { mutableStateOf("") }
    var selectedTarget by remember { mutableStateOf(CustomLabelTarget.ORIGIN_COUNTRY) }

    LaunchedEffect(trainedExamples.isEmpty()) {
        if (trainedExamples.isEmpty()) {
            showLearnedRulesModal = false
        }
    }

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
            "Trained samples: 0 (Tap to teach custom bag rules)"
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
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 1.dp)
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
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "ML Kit Bag Label Trainer",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        Text(
                            text = statsSubtitle,
                            fontSize = 9.5.sp,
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
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Tap an OCR token or type a typo (e.g. BKENYA), optionally enter the fix, pick a target field, and tap Train.",
                        fontSize = 10.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 13.sp
                    )

                    if (ocrLines.isNotEmpty()) {
                        Text(
                            text = "OCR LINES:",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ocrLines.forEachIndexed { idx, line ->
                                val selected = trainingSampleLine == line
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface)
                                        .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(6.dp))
                                        .clickable { trainingSampleLine = line }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("chip_trainer_ocr_line_$idx")
                                ) {
                                    Text(
                                        text = line,
                                        fontSize = 10.sp,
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
                            text = "OCR WORDS:",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ocrWords.forEachIndexed { idx, word ->
                                val selected = trainingSampleLine == word
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface)
                                        .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(6.dp))
                                        .clickable { trainingSampleLine = word }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("chip_trainer_ocr_word_$idx")
                                ) {
                                    Text(
                                        text = word,
                                        fontSize = 10.sp,
                                        color = if (selected) CoffeePrimary else CoffeeText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrainerCompactField(
                            label = "OCR TEXT / WORD",
                            value = trainingSampleLine,
                            onValueChange = { trainingSampleLine = it },
                            placeholder = "e.g. SL28, BKENYA",
                            fieldTestTag = "input_trainer_sample_line",
                            modifier = Modifier.weight(1f)
                        )
                        TrainerCompactField(
                            label = "SAVE AS (OPTIONAL)",
                            value = correctedValue,
                            onValueChange = { correctedValue = it },
                            placeholder = "e.g. Kenia, 38",
                            fieldTestTag = "input_trainer_corrected_value",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "BEAN & ORIGIN TARGET:",
                        fontSize = 8.5.sp,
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
                        text = "RECIPE & BREW TARGET:",
                        fontSize = 8.5.sp,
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
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp)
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
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Train ${selectedTarget.displayName}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeOnPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (trainedExamples.isNotEmpty() || modelStats.totalTrainedExamples > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (trainedExamples.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showLearnedRulesModal = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 34.dp)
                                        .testTag("btn_open_learned_rules")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ListAlt,
                                        contentDescription = null,
                                        tint = CoffeePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Learned Rules (${trainedExamples.size})",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CoffeePrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (modelStats.totalTrainedExamples > 0) {
                                TextButton(
                                    onClick = {
                                        onResetModel()
                                        Toast.makeText(context, "Custom label model reset to baseline", Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .testTag("btn_reset_custom_model")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestartAlt,
                                        contentDescription = "Reset custom model",
                                        tint = CoffeeTextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Reset", fontSize = 10.5.sp, color = CoffeeTextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLearnedRulesModal && trainedExamples.isNotEmpty()) {
        LearnedRulesModalDialog(
            trainedExamples = trainedExamples,
            onRemoveExample = onRemoveExample,
            onDismiss = { showLearnedRulesModal = false }
        )
    }
}

@Composable
private fun LearnedRulesModalDialog(
    trainedExamples: List<TrainedLabelExample>,
    onRemoveExample: (TrainedLabelExample) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_learned_rules"),
        title = {
            Text(
                text = "Learned Rules (${trainedExamples.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                trainedExamples.forEachIndexed { idx, ex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                            .border(0.5.dp, CoffeeBorder, RoundedCornerShape(7.dp))
                            .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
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
                            fontSize = 11.sp,
                            color = CoffeeText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("trained_rule_item_$idx")
                        )
                        IconButton(
                            onClick = { onRemoveExample(ex) },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("btn_remove_trained_rule_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove trained rule",
                                tint = CoffeeTextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_close_learned_rules")
            ) {
                Text("Done", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    )
}

@Composable
private fun TrainerCompactField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    fieldTestTag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .background(CoffeeSurface, RoundedCornerShape(7.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 10.5.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 11.5.sp,
                    color = CoffeeText,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(CoffeePrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(fieldTestTag)
            )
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
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        targets.forEach { target ->
            val isSelected = selectedTarget == target
            val count = modelStats.countFor(target)
            val label = if (count > 0) "${target.displayName} ($count)" else target.displayName
            Box(
                modifier = Modifier
                    .heightIn(min = 26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) CoffeePrimary else CoffeeSurface)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) CoffeePrimary else CoffeeBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectTarget(target) }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("chip_train_target_${target.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) CoffeeOnPrimary else CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
