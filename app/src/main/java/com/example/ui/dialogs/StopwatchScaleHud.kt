package com.example.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.scale.ScaleAutomationSettings
import com.example.data.scale.ScaleConnectionState
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning

@Composable
internal fun StopwatchScaleCornerButton(
    scaleState: ScaleConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = scaleState is ScaleConnectionState.Connected
    val isBusy = scaleState is ScaleConnectionState.Scanning || scaleState is ScaleConnectionState.Connecting
    val accentColor = when {
        isConnected -> CoffeeSuccess
        isBusy -> CoffeeWarning
        else -> CoffeePrimary
    }
    val contentDesc = when (scaleState) {
        is ScaleConnectionState.Connected -> "Bluetooth Scale connected: ${scaleState.deviceName}"
        is ScaleConnectionState.Connecting -> "Connecting Bluetooth Scale"
        is ScaleConnectionState.Scanning -> "Scanning Bluetooth Scales"
        is ScaleConnectionState.Disconnected -> "Connect Bluetooth Scale"
    }

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .testTag("btn_stopwatch_scale_connect")
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor.copy(alpha = 0.14f))
                .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isConnected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                contentDescription = contentDesc,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun StopwatchScaleSection(
    scaleState: ScaleConnectionState,
    stopwatchState: BrewStopwatchState = BrewStopwatchState(),
    automationSettings: ScaleAutomationSettings = ScaleAutomationSettings(),
    onOpenScalePicker: () -> Unit,
    onTareScale: () -> Unit,
    onToggleAutoStart: () -> Unit = {},
    onToggleAutoStop: () -> Unit = {},
    onDisconnectScale: () -> Unit
) {
    StopwatchScaleLiveHud(
        scaleState = scaleState,
        stopwatchState = stopwatchState,
        automationSettings = automationSettings,
        onOpenScalePicker = onOpenScalePicker,
        onTareScale = onTareScale,
        onToggleAutoStart = onToggleAutoStart,
        onToggleAutoStop = onToggleAutoStop,
        onDisconnectScale = onDisconnectScale
    )
}

@Composable
internal fun StopwatchScaleLiveHud(
    scaleState: ScaleConnectionState,
    stopwatchState: BrewStopwatchState = BrewStopwatchState(),
    automationSettings: ScaleAutomationSettings = ScaleAutomationSettings(),
    onOpenScalePicker: () -> Unit,
    onTareScale: () -> Unit,
    onToggleAutoStart: () -> Unit = {},
    onToggleAutoStop: () -> Unit = {},
    onDisconnectScale: () -> Unit
) {
    val showCard = scaleState is ScaleConnectionState.Connected ||
        scaleState is ScaleConnectionState.Connecting ||
        (scaleState is ScaleConnectionState.Disconnected && !scaleState.errorMessage.isNullOrBlank())

    AnimatedVisibility(visible = showCard) {
        Column(modifier = Modifier.padding(top = 8.dp)) {
            when (scaleState) {
                is ScaleConnectionState.Connected -> {
                    ScaleConnectedHudCard(
                        scaleState = scaleState,
                        stopwatchState = stopwatchState,
                        automationSettings = automationSettings,
                        onOpenScalePicker = onOpenScalePicker,
                        onTareScale = onTareScale,
                        onToggleAutoStart = onToggleAutoStart,
                        onToggleAutoStop = onToggleAutoStop,
                        onDisconnectScale = onDisconnectScale
                    )
                }

                is ScaleConnectionState.Connecting -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CoffeeWarning.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Connecting to ${scaleState.deviceName}…",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeWarning
                            )
                            OutlinedButton(
                                onClick = onDisconnectScale,
                                border = BorderStroke(1.dp, CoffeeBorder),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Cancel", fontSize = 11.sp, color = CoffeeTextSecondary)
                            }
                        }
                    }
                }

                is ScaleConnectionState.Disconnected -> {
                    val err = scaleState.errorMessage ?: return@Column
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_scale_error"),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = err,
                                fontSize = 11.sp,
                                color = CoffeeDanger,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onOpenScalePicker,
                                border = BorderStroke(1.dp, CoffeePrimary),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Scan", fontSize = 11.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                is ScaleConnectionState.Scanning -> Unit
            }
        }
    }
}
