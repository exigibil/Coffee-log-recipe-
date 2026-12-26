package com.example.ui.dialogs

import android.view.Gravity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.local.entity.EspressoExtractionCodec
import com.example.data.local.entity.EspressoExtractionStage
import com.example.data.local.entity.RecipeEntity
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeDangerContainer
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun EspressoExtractionStagesDialog(
    recipe: RecipeEntity,
    onSave: (encodedJson: String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasExistingStages = remember(recipe.pourStagesJson) {
        EspressoExtractionCodec.isEspressoStagesJson(recipe.pourStagesJson)
    }
    var stages by remember(recipe.id, recipe.pourStagesJson) {
        val initial = EspressoExtractionCodec.decodeStages(recipe.pourStagesJson)
            .ifEmpty { EspressoExtractionCodec.defaultStages() }
        mutableStateOf(
            initial.map { stage ->
                EditableEspressoStage(
                    step = stage.step,
                    timeText = if (stage.timeSec > 0) stage.timeSec.toString() else "",
                    barText = EspressoExtractionCodec.formatBar(stage.bar)
                )
            }.reindexed()
        )
    }

    val infusionCount = stages.count { it.step > 0 }
    val parsedPairs = stages.map { row ->
        Triple(
            row,
            EspressoExtractionCodec.parseTimeSec(row.timeText),
            EspressoExtractionCodec.parseBar(row.barText)
        )
    }
    val hasBarError = parsedPairs.any { it.third == null }
    val hasTimeError = parsedPairs.any { it.second == null }
    val hasValidationError = hasBarError || hasTimeError
    val totalSec = parsedPairs.sumOf { it.second ?: 0 }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setGravity(Gravity.CENTER)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 520.dp)
                    .wrapContentHeight()
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    }
                    .testTag("dialog_espresso_extraction_stages"),
                shape = RoundedCornerShape(16.dp),
                color = CoffeeSurface,
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                CompositionLocalProvider(
                    LocalTextStyle provides LocalTextStyle.current.copy(
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        EspressoStagesHeader(
                            totalSec = totalSec,
                            onDismiss = onDismiss
                        )

                        Spacer(modifier = Modifier.height(5.dp))
                        HorizontalDivider(color = CoffeeBorder)
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "STAGE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeTextMuted,
                                letterSpacing = 0.4.sp,
                                modifier = Modifier.weight(1.35f)
                            )
                            Text(
                                text = "TIME (S)",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeTextMuted,
                                letterSpacing = 0.4.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.85f)
                            )
                            Text(
                                text = "BAR (1–9)",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeTextMuted,
                                letterSpacing = 0.4.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.85f)
                            )
                            Spacer(modifier = Modifier.width(28.dp))
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            parsedPairs.forEach { (stage, parsedTime, parsedBar) ->
                                EspressoStageCompactRow(
                                    stage = stage,
                                    isTimeInvalid = parsedTime == null,
                                    isBarInvalid = parsedBar == null,
                                    canRemove = stage.step > 1,
                                    onTimeChange = { value ->
                                        stages = stages.map {
                                            if (it.step == stage.step) it.copy(timeText = value) else it
                                        }
                                    },
                                    onBarChange = { value ->
                                        stages = stages.map {
                                            if (it.step == stage.step) it.copy(barText = value) else it
                                        }
                                    },
                                    onRemove = {
                                        stages = stages.filterNot { it.step == stage.step }.reindexed()
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(7.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (infusionCount < EspressoExtractionCodec.MAX_INFUSION_STAGES) {
                                OutlinedButton(
                                    onClick = {
                                        val nextStep = infusionCount + 1
                                        stages = (stages + EditableEspressoStage(
                                            step = nextStep,
                                            timeText = "",
                                            barText = EspressoExtractionCodec.formatBar(
                                                EspressoExtractionCodec.DEFAULT_INFUSION_BAR
                                            )
                                        )).reindexed()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 32.dp)
                                        .testTag("btn_add_espresso_infusion"),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.7f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeePrimary)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Add Infusion (${infusionCount + 1}/${EspressoExtractionCodec.MAX_INFUSION_STAGES})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Text(
                                    text = "Max 5 infusions",
                                    fontSize = 10.5.sp,
                                    color = CoffeeTextMuted,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Text(
                                text = "Shared as text only",
                                fontSize = 10.sp,
                                color = CoffeeTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (hasValidationError) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val errorMsg = when {
                                hasBarError && hasTimeError -> "Bar must be 1–9 · Time must be 0–600s"
                                hasBarError -> "Bar must be between 1 and 9"
                                else -> "Time must be between 0 and 600s"
                            }
                            Text(
                                text = errorMsg,
                                color = CoffeeDanger,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CoffeeDangerContainer, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("text_espresso_stages_error")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasExistingStages) {
                                TextButton(
                                    onClick = onClear,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .testTag("btn_clear_espresso_stages")
                                ) {
                                    Text(
                                        text = "Clear",
                                        color = CoffeeDanger,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .testTag("btn_cancel_espresso_stages")
                                ) {
                                    Text(
                                        text = "Cancel",
                                        color = CoffeeTextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                                Button(
                                    onClick = {
                                        val encodedStages = parsedPairs.mapNotNull { (row, timeSec, bar) ->
                                            if (timeSec == null || bar == null) return@mapNotNull null
                                            EspressoExtractionStage(
                                                step = row.step,
                                                label = EspressoExtractionCodec.stageLabelForStep(row.step),
                                                timeSec = timeSec,
                                                bar = bar
                                            )
                                        }
                                        if (encodedStages.size == stages.size) {
                                            onSave(EspressoExtractionCodec.encodeStages(encodedStages))
                                        }
                                    },
                                    enabled = !hasValidationError,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CoffeePrimary,
                                        contentColor = CoffeeOnPrimary
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .testTag("btn_save_espresso_stages")
                                ) {
                                    Text(
                                        text = "Save",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
