package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindTimeLearner
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.EspressoShotRecord
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import kotlin.math.abs

@Composable
internal fun EspressoShotSummaryCard(
    shot: EspressoShotRecord,
    formattedTimestamp: String,
    cardTestTag: String,
    editButtonTestTag: String,
    deleteButtonTestTag: String,
    nameTag: String,
    originTag: String,
    metaTag: String,
    paramsTag: String,
    grinderTag: String,
    excludedTag: String? = null,
    onCardClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val varietyAndProcess = listOf(shot.coffeeVariety.trim(), shot.coffeeProcess.trim())
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val actualYield = shot.yieldGrams.trim().ifBlank { shot.targetYieldGrams.trim() }
    val targetYield = shot.targetYieldGrams.trim()
    val actualTime = formatStopwatchSecondsDecimal(shot.totalMs)
    val targetTime = shot.targetTimeSec.trim()
    val computedRatio = shot.ratio.ifBlank {
        CoffeeMatchingUtils.formatBrewRatio(shot.doseGrams, actualYield).orEmpty()
    }.replace(" : ", ":")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
            .border(1.dp, CoffeeBorder.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            .clickable(onClick = onCardClick)
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Row 1: Shot #N + coffee name, origin, variety/process + time + excluded
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shot #${shot.shotNumber}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    softWrap = false
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (shot.coffeeName.isNotBlank()) {
                        ShotHeaderPill(
                            text = shot.coffeeName,
                            backgroundColor = CoffeePrimary.copy(alpha = 0.14f),
                            textColor = CoffeeText,
                            fontWeight = FontWeight.SemiBold,
                            tag = nameTag
                        )
                    }
                    if (shot.coffeeOrigin.isNotBlank()) {
                        ShotHeaderPill(
                            text = shot.coffeeOrigin,
                            backgroundColor = CoffeePrimary.copy(alpha = 0.18f),
                            textColor = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            tag = originTag
                        )
                    }
                    if (varietyAndProcess.isNotBlank()) {
                        ShotHeaderPill(
                            text = varietyAndProcess,
                            backgroundColor = CoffeePrimary.copy(alpha = 0.09f),
                            textColor = CoffeeTextSecondary,
                            fontWeight = FontWeight.Medium,
                            tag = metaTag
                        )
                    }
                }

                Text(
                    text = formattedTimestamp,
                    fontSize = 9.5.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    softWrap = false
                )

                if (shot.excludedFromLearning) {
                    val badgeMod = if (excludedTag != null) {
                        Modifier.testTag(excludedTag)
                    } else {
                        Modifier
                    }
                    Box(
                        modifier = badgeMod
                            .background(CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Excluded",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeTextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Row 2: Single-row grouped Extraction Params (Target vs Result for Yield ml & Time s)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .semantics(mergeDescendants = true) {}
                    .testTag(paramsTag),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (targetYield.isNotBlank() || actualYield.isNotBlank()) {
                    val targetNum = GrindTimeLearner.parseNumber(targetYield)
                    val actualNum = GrindTimeLearner.parseNumber(actualYield)
                    val yieldOnTarget = targetNum != null && actualNum != null && abs(actualNum - targetNum) <= 1.5
                    val resultColor = if (yieldOnTarget) CoffeeSuccess else CoffeePrimary
                    if (targetYield.isNotBlank() && actualYield.isNotBlank()) {
                        ShotPairedParamChip(
                            label = "YIELD",
                            targetText = targetYield,
                            resultText = "${actualYield}ml",
                            resultColor = resultColor
                        )
                    } else {
                        val onlyYield = actualYield.ifBlank { targetYield }
                        ShotSingleParamChip(
                            label = "YIELD",
                            valueText = "${onlyYield}ml",
                            valueColor = CoffeePrimary
                        )
                    }
                }

                val targetTimeNum = GrindTimeLearner.parseNumber(targetTime)
                val actualTimeSec = shot.totalMs / 1000.0
                val timeOnTarget = targetTimeNum != null && abs(actualTimeSec - targetTimeNum) <= 2.0
                val timeResultColor = if (timeOnTarget) CoffeeSuccess else CoffeePrimary
                if (targetTime.isNotBlank()) {
                    ShotPairedParamChip(
                        label = "TIME",
                        targetText = "${targetTime}s",
                        resultText = actualTime,
                        resultColor = timeResultColor
                    )
                } else {
                    ShotSingleParamChip(
                        label = "TIME",
                        valueText = actualTime,
                        valueColor = CoffeePrimary
                    )
                }

                if (shot.doseGrams.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "DOSE",
                        valueText = "${shot.doseGrams}g",
                        valueColor = CoffeeText
                    )
                }

                if (shot.grindSize.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "GRIND",
                        valueText = shot.grindSize,
                        valueColor = CoffeeText
                    )
                }

                if (computedRatio.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "RATIO",
                        valueText = computedRatio,
                        valueColor = CoffeeTextSecondary
                    )
                }

                shot.firstDripMs?.let { preMs ->
                    ShotSingleParamChip(
                        label = "PRE",
                        valueText = formatStopwatchSecondsDecimal(preMs),
                        valueColor = CoffeeTextSecondary
                    )
                }

                if (shot.waterPpm.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "TDS",
                        valueText = "${shot.waterPpm}ppm",
                        valueColor = CoffeeTextSecondary
                    )
                }
            }

            // Row 3: Grinder name directly under extraction params
            if (shot.grinder.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag(grinderTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Grinder:",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = shot.grinder,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(CoffeeBorder.copy(alpha = 0.65f))
        )

        // Right-side vertical action column: 50% Edit (top), 50% Delete (bottom)
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(48.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable(onClick = onEdit)
                    .testTag(editButtonTestTag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit shot ${shot.shotNumber}",
                    tint = CoffeePrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            HorizontalDivider(thickness = 1.dp, color = CoffeeBorder.copy(alpha = 0.65f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable(onClick = onDelete)
                    .testTag(deleteButtonTestTag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete shot ${shot.shotNumber}",
                    tint = CoffeeDanger.copy(alpha = 0.9f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ShotHeaderPill(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    fontWeight: FontWeight,
    tag: String
) {
    Box(
        modifier = Modifier
            .background(backgroundColor, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .semantics(mergeDescendants = true) {}
            .testTag(tag)
    ) {
        Text(
            text = text,
            fontSize = 9.5.sp,
            fontWeight = fontWeight,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShotPairedParamChip(
    label: String,
    targetText: String,
    resultText: String,
    resultColor: Color
) {
    Column(
        modifier = Modifier
            .background(CoffeeSurface.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            fontSize = 7.5.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            softWrap = false
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = targetText,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = CoffeeTextMuted,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "→",
                fontSize = 9.sp,
                lineHeight = 12.sp,
                color = CoffeeTextMuted,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = resultText,
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = resultColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ShotSingleParamChip(
    label: String,
    valueText: String,
    valueColor: Color
) {
    Column(
        modifier = Modifier
            .background(CoffeeSurface.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            fontSize = 7.5.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = valueText,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
