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
import androidx.compose.ui.text.style.TextAlign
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
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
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
    val formattedTemp = shot.waterTemp.trim().takeIf { it.isNotBlank() }?.let { rawTemp ->
        TempUnitHelper.formatForDisplay(rawTemp, TempDisplayUnit.CELSIUS).ifBlank { rawTemp }
    }.orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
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
                .padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.5.dp)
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

            // Row 2: Single-row Extraction Params (Yield, Time, Dose, Grind, Temp, optional TDS)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .semantics(mergeDescendants = true) {}
                    .testTag(paramsTag),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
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

                ShotSingleParamChip(
                    label = "TEMP",
                    valueText = formattedTemp.ifBlank { "—" },
                    valueColor = if (formattedTemp.isNotBlank()) CoffeeText else CoffeeTextMuted
                )

                if (shot.waterPpm.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "TDS",
                        valueText = "${shot.waterPpm}ppm",
                        valueColor = CoffeeTextSecondary
                    )
                }
            }

            // Row 3: Grinder name + Ratio + Pre on the same row directly under extraction params
            if (shot.grinder.isNotBlank() || computedRatio.isNotBlank() || shot.firstDripMs != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .semantics(mergeDescendants = true) {}
                        .testTag(grinderTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (shot.grinder.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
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

                    if (computedRatio.isNotBlank()) {
                        ShotCompactInlineChip(
                            label = "RATIO",
                            valueText = computedRatio,
                            valueColor = CoffeeTextSecondary
                        )
                    }

                    shot.firstDripMs?.let { preMs ->
                        ShotCompactInlineChip(
                            label = "PRE",
                            valueText = formatStopwatchSecondsDecimal(preMs),
                            valueColor = CoffeeTextSecondary
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(CoffeeBorder.copy(alpha = 0.65f))
        )

        // Right-side vertical action column: 50% Edit (top), 50% Delete (bottom), compact width so param rows fit cleanly
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(38.dp)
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
                    modifier = Modifier.size(15.dp)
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
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

