package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.scale.ScaleAutomationSettings
import com.example.data.scale.ScaleConnectionState
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.util.Locale

@Composable
internal fun ScaleConnectedHudCard(
    scaleState: ScaleConnectionState.Connected,
    stopwatchState: BrewStopwatchState,
    automationSettings: ScaleAutomationSettings,
    onOpenScalePicker: () -> Unit,
    onTareScale: () -> Unit,
    onToggleAutoStart: () -> Unit,
    onToggleAutoStop: () -> Unit,
    onDisconnectScale: () -> Unit
) {
    val isFlowing = scaleState.telemetry.flowRateGramsPerSec >= 0.15
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_stopwatch_scale_live"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeSuccess.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val scaleTelemetryBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                Column(modifier = blockModifier) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (scaleState.telemetry.isStable) CoffeeSuccess else CoffeeWarning)
                        )
                        Text(
                            text = scaleState.deviceName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = scaleState.protocol.displayName,
                            fontSize = 10.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        scaleState.telemetry.batteryPercent?.let { pct ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.BatteryFull,
                                    contentDescription = "Scale battery",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(text = "$pct%", fontSize = 10.sp, color = CoffeeTextMuted)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f g", scaleState.telemetry.weightGrams),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CoffeeText,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("text_scale_live_weight")
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f g/s", scaleState.telemetry.flowRateGramsPerSec),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isFlowing) CoffeePrimary else CoffeeTextMuted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(bottom = 3.dp)
                                .testTag("text_scale_flow_rate")
                        )
                    }
                }
            }

            val scaleActionButtons: @Composable (Boolean) -> Unit = { compact ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 2.dp)
                ) {
                    OutlinedButton(
                        onClick = onTareScale,
                        border = BorderStroke(1.dp, CoffeePrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = if (compact) 8.dp else 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeePrimary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_scale_tare")
                    ) {
                        Icon(imageVector = Icons.Default.Scale, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(if (compact) 3.dp else 4.dp))
                        Text("Tare", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    IconButton(
                        onClick = onOpenScalePicker,
                        modifier = Modifier.size(48.dp).testTag("btn_scale_switch")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BluetoothConnected,
                            contentDescription = "Switch scale",
                            tint = CoffeeSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDisconnectScale,
                        modifier = Modifier.size(48.dp).testTag("btn_scale_disconnect")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Disconnect scale",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isUltraNarrow = maxWidth < 230.dp
                val isCompact = maxWidth < 285.dp
                if (isUltraNarrow) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        scaleTelemetryBlock(Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            scaleActionButtons(false)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        scaleTelemetryBlock(Modifier.weight(1f))
                        scaleActionButtons(isCompact)
                    }
                }
            }

            if (!stopwatchState.brewType.isEspresso && stopwatchState.preparedPours.isNotEmpty()) {
                ScaleBrewStageProgressStrip(
                    stopwatchState = stopwatchState,
                    weightGrams = scaleState.telemetry.weightGrams
                )
            }

            ScaleAutomationControlsRow(
                stopwatchState = stopwatchState,
                automationSettings = automationSettings,
                onToggleAutoStart = onToggleAutoStart,
                onToggleAutoStop = onToggleAutoStop
            )
        }
    }
}

@Composable
private fun ScaleBrewStageProgressStrip(
    stopwatchState: BrewStopwatchState,
    weightGrams: Double
) {
    val stageIdx = if (stopwatchState.isWaitingBetweenPours) {
        (stopwatchState.waitFromPourIndex ?: stopwatchState.activePourIndex)
            .coerceIn(0, stopwatchState.preparedPours.lastIndex)
    } else {
        stopwatchState.activePourIndex.coerceIn(0, stopwatchState.preparedPours.lastIndex)
    }
    val activeStage = stopwatchState.preparedPours[stageIdx]
    val cumulativeTargetMl = (0..stageIdx).sumOf { idx ->
        stopwatchState.preparedPours[idx].targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
    }
    if (cumulativeTargetMl <= 0) return

    val safeWeight = weightGrams.coerceAtLeast(0.0)
    val fraction = (safeWeight / cumulativeTargetMl.toDouble()).toFloat().coerceIn(0f, 1f)
    val stageDone = safeWeight >= cumulativeTargetMl - 0.5

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurface.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${activeStage.label} · ${String.format(Locale.US, "%.1f", safeWeight)} / $cumulativeTargetMl g",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (stageDone) CoffeeSuccess else CoffeeText,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.testTag("text_scale_brew_stage_progress")
            )
            if (stopwatchState.targetWaterSumMl > 0) {
                Text(
                    text = "Total ${stopwatchState.targetWaterSumMl} ml",
                    fontSize = 10.sp,
                    color = CoffeeTextMuted
                )
            }
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = if (stageDone) CoffeeSuccess else CoffeePrimary,
            trackColor = CoffeeBorder.copy(alpha = 0.45f)
        )
    }
}

@Composable
private fun ScaleAutomationControlsRow(
    stopwatchState: BrewStopwatchState,
    automationSettings: ScaleAutomationSettings,
    onToggleAutoStart: () -> Unit,
    onToggleAutoStop: () -> Unit
) {
    val isArmed = automationSettings.autoStartOnFlow && !stopwatchState.isRunning && stopwatchState.elapsedMs == 0L
    val startAccent = when {
        isArmed -> CoffeeSuccess
        automationSettings.autoStartOnFlow -> CoffeePrimary
        else -> CoffeeTextMuted
    }
    val startText = when {
        isArmed -> "Auto-Start · Armed"
        automationSettings.autoStartOnFlow -> "Auto-Start · On"
        else -> "Auto-Start · Off"
    }

    val targetLabel = if (stopwatchState.brewType.isEspresso) {
        stopwatchState.espressoYieldGrams.trim().ifBlank { "36" }
    } else {
        stopwatchState.targetWaterSumMl.takeIf { it > 0 }?.toString()
            ?: stopwatchState.targetWaterGrams.trim().ifBlank { "250" }
    }
    val stopAccent = if (automationSettings.autoStopOnTargetYield) CoffeePrimary else CoffeeTextMuted
    val stopText = if (automationSettings.autoStopOnTargetYield) "Auto-Stop · ${targetLabel}g" else "Auto-Stop · Off"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScaleAutomationChip(
            text = startText,
            enabled = automationSettings.autoStartOnFlow,
            accentColor = startAccent,
            icon = Icons.Default.PlayArrow,
            contentDescription = "Toggle Auto-Start on flow",
            tag = "chip_scale_auto_start",
            onClick = onToggleAutoStart,
            modifier = Modifier.weight(1f)
        )
        ScaleAutomationChip(
            text = stopText,
            enabled = automationSettings.autoStopOnTargetYield,
            accentColor = stopAccent,
            icon = Icons.Default.Stop,
            contentDescription = "Toggle Auto-Stop at target yield",
            tag = "chip_scale_auto_stop",
            onClick = onToggleAutoStop,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScaleAutomationChip(
    text: String,
    enabled: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) accentColor.copy(alpha = 0.14f) else CoffeeSurface)
            .border(1.dp, if (enabled) accentColor.copy(alpha = 0.7f) else CoffeeBorder, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = accentColor,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium,
            color = if (enabled) accentColor else CoffeeTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
