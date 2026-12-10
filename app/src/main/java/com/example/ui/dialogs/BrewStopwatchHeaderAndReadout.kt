package com.example.ui.dialogs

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.scale.ScaleConnectionState
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.StopwatchBrewType
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.util.Locale

@Composable
internal fun StopwatchDialogHeader(
    state: BrewStopwatchState,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CoffeePrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Brew & Extraction Stopwatch",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (state.isRunning) {
                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("badge_stopwatch_screen_on")
                        ) {
                            Text(
                                text = "Screen awake",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeePrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Text(
                    text = if (!state.brewType.isEspresso)
                        "${state.brewType.displayName} · ${state.pourCount} prepared pour${if (state.pourCount > 1) "s" else ""} · Target ${state.targetWaterSumMl} ml"
                    else
                        "Espresso KPI targets, timer & dial-in guide",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_stopwatch")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close Stopwatch",
                tint = CoffeeTextSecondary
            )
        }
    }
}

@Composable
internal fun StopwatchModeAndTypeBar(
    state: BrewStopwatchState,
    onSelectMode: (BrewStopwatchMode) -> Unit,
    onSelectBrewType: (StopwatchBrewType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BrewStopwatchMode.entries.forEach { modeOption ->
                val selected = state.mode == modeOption
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) CoffeePrimary else Color.Transparent)
                        .clickable { onSelectMode(modeOption) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag(
                            if (modeOption == BrewStopwatchMode.POUR_OVER) "tab_stopwatch_pourover"
                            else "tab_stopwatch_espresso"
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (modeOption == BrewStopwatchMode.POUR_OVER) Icons.Default.WaterDrop else Icons.Default.LocalCafe,
                        contentDescription = null,
                        tint = if (selected) CoffeeOnPrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (modeOption == BrewStopwatchMode.POUR_OVER) "Brew" else "Espresso",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) CoffeeOnPrimary else CoffeeText,
                        maxLines = 1
                    )
                }
            }
        }

        if (state.mode == BrewStopwatchMode.POUR_OVER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StopwatchBrewType.entries.filter { !it.isEspresso }.forEach { type ->
                    val isSelected = state.brewType == type
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurface)
                            .border(
                                1.dp,
                                if (isSelected) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectBrewType(type) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("chip_brew_type_${type.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = type.displayName,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) CoffeePrimary else CoffeeTextSecondary,
                            softWrap = false,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StopwatchDigitalReadoutCard(
    state: BrewStopwatchState,
    scaleState: ScaleConnectionState = ScaleConnectionState.Disconnected(),
    onOpenScalePicker: () -> Unit = {},
    onToggleRunning: () -> Unit,
    onAdvancePourStage: () -> Unit,
    onMarkFirstDrip: () -> Unit,
    onReset: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (state.isRunning) CoffeePrimary else CoffeeBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            StopwatchScaleCornerButton(
                scaleState = scaleState,
                onClick = onOpenScalePicker,
                modifier = Modifier.align(Alignment.TopStart)
            )
            IconButton(
                onClick = onReset,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .testTag("btn_stopwatch_reset")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset stopwatch",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!state.brewType.isEspresso) {
                    val activeStage = state.preparedPours.getOrNull(state.activePourIndex)
                    val nextPourStage = state.waitNextPourIndex?.let { state.preparedPours.getOrNull(it) }
                    val completedMl = state.preparedPours.filter { it.isCompleted }.sumOf {
                        it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt() ?: 0
                    }
                    if (state.isWaitingBetweenPours) {
                        val nextLabel = nextPourStage?.label ?: "Next Pour"
                        Text(
                            text = "WAITING BEFORE ${nextLabel.uppercase(Locale.US)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeWarning,
                            letterSpacing = 0.7.sp,
                            modifier = Modifier.padding(horizontal = 40.dp)
                        )
                        Text(
                            text = formatStopwatchTenths(state.waitRemainingMs),
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CoffeeWarning,
                            modifier = Modifier.testTag("text_wait_countdown_readout")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .background(CoffeeWarning.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeWarning.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Total Brew ${formatStopwatchTenths(state.elapsedMs)} · Wait ${formatStopwatchWholeSeconds(state.waitTargetMs)} → $nextLabel",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeWarning,
                                modifier = Modifier.testTag("text_stopwatch_time")
                            )
                        }
                    } else {
                        Text(
                            text = "TOTAL BREW TIME (SUM OF POURS)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.7.sp,
                            modifier = Modifier.padding(horizontal = 40.dp)
                        )
                        Text(
                            text = formatStopwatchTenths(state.elapsedMs),
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (state.isRunning) CoffeePrimary else CoffeeText,
                            modifier = Modifier.testTag("text_stopwatch_time")
                        )
                        if (activeStage != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .background(CoffeePrimary.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                    .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Active ${activeStage.label} (${activeStage.targetWaterMl.ifBlank { "0" }}ml): ${formatStopwatchTenths(activeStage.elapsedMs)} · Target ${state.targetWaterSumMl}ml (Done ${completedMl}ml)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoffeePrimary,
                                    modifier = Modifier.testTag("text_active_stage_readout")
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = formatStopwatchTenths(state.elapsedMs),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (state.isRunning) CoffeePrimary else CoffeeText,
                        modifier = Modifier
                            .padding(horizontal = 40.dp)
                            .testTag("text_stopwatch_time")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val totalSec = (state.elapsedMs / 1000L).toInt()
                    val preMs = state.espressoFirstDripMs
                    val sub = if (preMs != null) {
                        val flowMs = (state.elapsedMs - preMs).coerceAtLeast(0L)
                        "Pre-infusion: ${formatStopwatchSecondsDecimal(preMs)} · Flow: ${formatStopwatchSecondsDecimal(flowMs)}"
                    } else {
                        "Total: ${totalSec}s · Target: ${state.espressoTargetTimeSec.ifBlank { "28" }}s · Tap First Drip on drop #1"
                    }
                    Text(
                        text = sub,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isRunning) CoffeeDanger else CoffeePrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_stopwatch_start_pause")
                    ) {
                        Icon(
                            imageVector = if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (state.isRunning) Color.White else CoffeeOnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.isRunning) "Pause" else if (state.elapsedMs > 0L) "Resume" else "Start",
                            color = if (state.isRunning) Color.White else CoffeeOnPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (!state.brewType.isEspresso) {
                        val isLastStage = !state.isWaitingBetweenPours && state.activePourIndex >= state.preparedPours.lastIndex
                        val currentLabel = state.preparedPours.getOrNull(state.activePourIndex)?.label ?: "Pour"
                        val nextLabel = if (state.isWaitingBetweenPours) {
                            state.waitNextPourIndex?.let { state.preparedPours.getOrNull(it)?.label }
                        } else {
                            state.preparedPours.getOrNull(state.activePourIndex + 1)?.label
                        }
                        val btnLabel = when {
                            state.isWaitingBetweenPours -> "Skip Wait → ${nextLabel ?: "Next"}"
                            isLastStage -> "Finish $currentLabel"
                            else -> "Next: $nextLabel"
                        }
                        Button(
                            onClick = onAdvancePourStage,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = BorderStroke(1.dp, if (state.isWaitingBetweenPours) CoffeeWarning else CoffeePrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("btn_stopwatch_next_pour")
                        ) {
                            Icon(
                                imageVector = if (isLastStage) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = if (state.isWaitingBetweenPours) CoffeeWarning else CoffeePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = btnLabel,
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Button(
                            onClick = onMarkFirstDrip,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = BorderStroke(1.dp, CoffeePrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("btn_stopwatch_first_drip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (state.espressoFirstDripMs == null) "First Drip" else "Mark Drip",
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
