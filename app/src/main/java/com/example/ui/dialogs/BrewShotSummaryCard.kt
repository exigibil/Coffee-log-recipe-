package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.BrewShotHistoryRepository
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.BrewShotRecord
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun BrewShotSummaryCard(
    brew: BrewShotRecord,
    formattedTimestamp: String,
    cardTestTag: String,
    deleteButtonTestTag: String,
    nameTag: String,
    originTag: String,
    metaTag: String,
    paramsTag: String,
    grinderTag: String,
    onCardClick: () -> Unit,
    onDelete: () -> Unit
) {
    val varietyAndProcess = listOf(brew.coffeeVariety.trim(), brew.coffeeProcess.trim())
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val targetWater = brew.targetWaterMl.trim()
    val actualYield = brew.actualYieldMl.trim()
    val effectiveYield = actualYield.ifBlank { targetWater }
    val computedRatio = brew.ratio.ifBlank {
        CoffeeMatchingUtils.formatBrewRatio(brew.doseGrams, effectiveYield).orEmpty()
    }.replace(" : ", ":")
    val formattedTemp = brew.waterTemp.trim().takeIf { it.isNotBlank() }?.let { rawTemp ->
        TempUnitHelper.formatForDisplay(rawTemp, TempDisplayUnit.CELSIUS).ifBlank { rawTemp }
    }.orEmpty()
    val totalSnaps = brew.pourStages.sumOf { (it.snaps ?: 0).coerceAtLeast(0) }
    val stageSummary = brew.pourStages.joinToString(" → ") { stg ->
        val ml = stg.waterMl.trim().ifBlank { "0" }
        val base = "${stg.label.ifBlank { "#${stg.stepNumber}" }} ${ml}ml"
        val timePart = if (stg.timeSec > 0) "(${stg.timeSec}s)" else ""
        val snapPart = if ((stg.snaps ?: 0) > 0) "·${stg.snaps}sn" else ""
        "$base$timePart$snapPart"
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Brew #${brew.brewNumber}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    softWrap = false
                )

                ShotHeaderPill(
                    text = brew.brewMethod.ifBlank { "BREW" },
                    backgroundColor = CoffeePrimary.copy(alpha = 0.22f),
                    textColor = CoffeePrimary,
                    fontWeight = FontWeight.Bold,
                    tag = "${metaTag}_method"
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (brew.coffeeName.isNotBlank()) {
                        ShotHeaderPill(
                            text = brew.coffeeName,
                            backgroundColor = CoffeePrimary.copy(alpha = 0.14f),
                            textColor = CoffeeText,
                            fontWeight = FontWeight.SemiBold,
                            tag = nameTag
                        )
                    }
                    if (brew.coffeeOrigin.isNotBlank()) {
                        ShotHeaderPill(
                            text = brew.coffeeOrigin,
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
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .semantics(mergeDescendants = true) {}
                    .testTag(paramsTag),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShotSingleParamChip(
                    label = "TIME",
                    valueText = formatStopwatchWholeSeconds(brew.totalMs),
                    valueColor = CoffeePrimary
                )

                if (brew.doseGrams.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "DOSE",
                        valueText = "${brew.doseGrams}g",
                        valueColor = CoffeeText
                    )
                }

                if (targetWater.isNotBlank() && actualYield.isNotBlank() && targetWater != actualYield) {
                    ShotPairedParamChip(
                        label = "WATER",
                        targetText = "${targetWater}ml",
                        resultText = "${actualYield}ml",
                        resultColor = CoffeePrimary
                    )
                } else if (effectiveYield.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "WATER",
                        valueText = "${effectiveYield}ml",
                        valueColor = CoffeePrimary
                    )
                }

                ShotSingleParamChip(
                    label = "POURS",
                    valueText = "${brew.pourCount}p",
                    valueColor = CoffeeText
                )

                if (brew.grindSize.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "GRIND",
                        valueText = brew.grindSize,
                        valueColor = CoffeeText
                    )
                }

                ShotSingleParamChip(
                    label = "TEMP",
                    valueText = formattedTemp.ifBlank { "—" },
                    valueColor = if (formattedTemp.isNotBlank()) CoffeeText else CoffeeTextMuted
                )

                if (brew.waterPpm.isNotBlank()) {
                    ShotSingleParamChip(
                        label = "TDS",
                        valueText = "${brew.waterPpm}ppm",
                        valueColor = CoffeeTextSecondary
                    )
                }
            }

            if (brew.grinder.isNotBlank() || computedRatio.isNotBlank() || totalSnaps > 0 || stageSummary.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .semantics(mergeDescendants = true) {}
                        .testTag(grinderTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (brew.grinder.isNotBlank()) {
                        Text(
                            text = "Grinder: ${brew.grinder}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (computedRatio.isNotBlank()) {
                        ShotCompactInlineChip(
                            label = "RATIO",
                            valueText = computedRatio,
                            valueColor = CoffeeTextSecondary
                        )
                    }
                    if (totalSnaps > 0) {
                        ShotCompactInlineChip(
                            label = "SNAPS",
                            valueText = "$totalSnaps",
                            valueColor = CoffeePrimary
                        )
                    }
                    if (stageSummary.isNotBlank()) {
                        Text(
                            text = stageSummary,
                            fontSize = 9.sp,
                            color = CoffeeTextMuted,
                            maxLines = 1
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

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(42.dp)
                .clickable(onClick = onDelete)
                .testTag(deleteButtonTestTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete brew ${brew.brewNumber}",
                tint = CoffeeDanger.copy(alpha = 0.9f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun StopwatchSessionBrewLogSection(
    brews: List<BrewShotRecord>,
    onResetBrewShots: () -> Unit,
    onDeleteBrewShot: (Long, Int) -> Unit,
    onSelectBrewForLoad: (BrewShotRecord) -> Unit = {}
) {
    if (brews.isEmpty()) return
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Spacer(modifier = Modifier.height(6.dp))
    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
    Spacer(modifier = Modifier.height(4.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("row_brew_log_header"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "SESSION BREW LOG (${brews.size}/${BrewShotHistoryRepository.MAX_BREW_HISTORY_COUNT})",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.5.sp
        )
        OutlinedButton(
            onClick = onResetBrewShots,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.55f)),
            modifier = Modifier
                .heightIn(min = 34.dp)
                .testTag("btn_stopwatch_reset_brews")
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Reset session brew log",
                tint = CoffeeDanger,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "Reset",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeDanger,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    Spacer(modifier = Modifier.height(4.dp))
    brews.forEachIndexed { idx, brew ->
        if (idx > 0) Spacer(modifier = Modifier.height(5.dp))
        BrewShotSummaryCard(
            brew = brew,
            formattedTimestamp = timeFmt.format(Date(brew.timestamp)),
            cardTestTag = "brew_session_row_${brew.brewNumber}",
            deleteButtonTestTag = "btn_delete_brew_shot_$idx",
            nameTag = "brew_session_name_${brew.brewNumber}",
            originTag = "brew_session_origin_${brew.brewNumber}",
            metaTag = "brew_session_meta_${brew.brewNumber}",
            paramsTag = "brew_session_params_${brew.brewNumber}",
            grinderTag = "brew_session_grinder_${brew.brewNumber}",
            onCardClick = { onSelectBrewForLoad(brew) },
            onDelete = { onDeleteBrewShot(brew.id, brew.brewNumber) }
        )
    }
}
