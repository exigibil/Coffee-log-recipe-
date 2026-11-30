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
import androidx.compose.material.icons.automirrored.filled.ListAlt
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
    var showLearnedRulesModal by remember { mutableStateOf(false) }
    var trainingSampleLine by remember { mutableStateOf("") }
    var correctedValue by remember { mutableStateOf("") }
    var selectedTarget by remember { mutableStateOf(CustomLabelTarget.ORIGIN_COUNTRY) }

    LaunchedEffect(trainedExamples.isEmpty()) {
        if (trainedExamples.isEmpty()) showLearnedRulesModal = false
    }

    val beanTargets = remember {
        CustomLabelTarget.entries.filter { it.isUiTrainable && it.category == CustomLabelCategory.BEAN }
    }
    val recipeTargets = remember {
        CustomLabelTarget.entries.filter { it.isUiTrainable && it.category == CustomLabelCategory.RECIPE }
    }

    val ocrLines = remember(rawText) {
        rawText.lines().map { it.trim() }.filter { it.length >= 2 }.distinct().take(12)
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
            trainingSampleLine = ocrLines.firstOrNull { line -> line.any { it.isLetterOrDigit() } } ?: ocrLines.first()
        }
    }

    val statsSubtitle = remember(modelStats) {
        if (modelStats.totalTrainedExamples == 0) {
            "Trained samples: 0 (Tap to teach custom bag rules)"
        } else {
            val activeParts = CustomLabelTarget.entries
                .filter { it.isUiTrainable }
                .mapNotNull { t -> modelStats.countFor(t).takeIf { it > 0 }?.let { "${t.displayName} $it" } }
            if (activeParts.isNotEmpty()) {
                "Trained samples: ${modelStats.totalTrainedExamples} (${activeParts.joinToString(" · ")})"
            } else {
                "Trained samples: ${modelStats.totalTrainedExamples}"
            }
        }
    }

    val fallbackCandidate = when (selectedTarget) {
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
                        TrainerTokenStrip(
                            title = "OCR LINES:",
                            tokens = ocrLines,
                            selectedToken = trainingSampleLine,
                            tagPrefix = "chip_trainer_ocr_line",
                            onSelect = { trainingSampleLine = it }
                        )
                    }
                    if (ocrWords.isNotEmpty()) {
                        TrainerTokenStrip(
                            title = "OCR WORDS:",
                            tokens = ocrWords,
                            selectedToken = trainingSampleLine,
                            tagPrefix = "chip_trainer_ocr_word",
                            onSelect = { trainingSampleLine = it }
                        )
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

                    Text("BEAN & ORIGIN TARGET:", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                    TrainerTargetChipRow(
                        targets = beanTargets,
                        selectedTarget = selectedTarget,
                        modelStats = modelStats,
                        onSelectTarget = { selectedTarget = it }
                    )

                    Text("RECIPE & BREW TARGET:", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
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
private fun TrainerTokenStrip(
    title: String,
    tokens: List<String>,
    selectedToken: String,
    tagPrefix: String,
    onSelect: (String) -> Unit
) {
    Text(title, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        tokens.forEachIndexed { idx, token ->
            val selected = selectedToken == token
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface)
                    .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(6.dp))
                    .clickable { onSelect(token) }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
                    .testTag("${tagPrefix}_$idx")
            ) {
                Text(
                    text = token,
                    fontSize = 10.sp,
                    color = if (selected) CoffeePrimary else CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
