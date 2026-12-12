package com.example.ui.dialogs

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.scale.BleScalePermissions
import com.example.data.scale.DiscoveredScale
import com.example.data.scale.ScaleConnectionState
import com.example.ui.components.ConfigureEdgeToEdgeDialogWindow
import com.example.ui.components.rememberDialogSafeAreaPadding
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun ScalePickerDialog(
    scaleState: ScaleConnectionState,
    isBluetoothEnabled: Boolean,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectScale: (address: String, name: String) -> Unit,
    onReconnectRemembered: () -> Unit,
    onDisconnectScale: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasPermissions by remember { mutableStateOf(BleScalePermissions.hasAllPermissions(context)) }
    val bleSupported = remember { BleScalePermissions.hasBleHardware(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = results.values.all { it } || BleScalePermissions.hasAllPermissions(context)
        if (hasPermissions && isBluetoothEnabled) {
            onStartScan()
        }
    }

    LaunchedEffect(hasPermissions, isBluetoothEnabled) {
        if (bleSupported && hasPermissions && isBluetoothEnabled && scaleState is ScaleConnectionState.Disconnected) {
            onStartScan()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onStopScan()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        val activityWindow = (context as? Activity)?.window
        ConfigureEdgeToEdgeDialogWindow(dialogWindow)
        val safeAreaPadding = rememberDialogSafeAreaPadding(
            dialogView = dialogView,
            activityWindow = activityWindow
        )
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(safeAreaPadding)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(0.92f)
                        .heightIn(max = 720.dp)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .testTag("dialog_scale_picker"),
                    shape = RoundedCornerShape(16.dp),
                    color = CoffeeSurface,
                    border = BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Bluetooth Coffee Scales",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Text(
                                text = "Acaia, Decent, Timemore, Felicita, Bookoo & BLE",
                                fontSize = 10.sp,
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
                            .testTag("btn_close_scale_picker")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Scale Picker", tint = CoffeeTextSecondary)
                    }
                }

                if (!bleSupported) {
                    Text(
                        text = "Bluetooth Low Energy is not supported on this device.",
                        fontSize = 12.sp,
                        color = CoffeeDanger
                    )
                } else if (!hasPermissions) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
                        border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Nearby Bluetooth access is needed to find and pair your coffee scale. Location tracking is never used on Android 12+.",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary
                            )
                            Button(
                                onClick = { permissionLauncher.launch(BleScalePermissions.requiredPermissions()) },
                                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_grant_ble_permissions")
                            ) {
                                Text("Allow Bluetooth Scales", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (!isBluetoothEnabled) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
                        border = BorderStroke(1.dp, CoffeeBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Bluetooth is currently turned off. Enable Bluetooth to connect your scale.",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary
                            )
                            OutlinedButton(
                                onClick = {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                    } catch (_: Throwable) {
                                    }
                                },
                                border = BorderStroke(1.dp, CoffeePrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_open_bluetooth_settings")
                            ) {
                                Text("Open Bluetooth Settings", color = CoffeePrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                val rememberedName = when (scaleState) {
                    is ScaleConnectionState.Disconnected -> scaleState.rememberedName
                    is ScaleConnectionState.Scanning -> scaleState.rememberedName
                    else -> null
                }
                val rememberedAddress = when (scaleState) {
                    is ScaleConnectionState.Disconnected -> scaleState.rememberedAddress
                    is ScaleConnectionState.Scanning -> scaleState.rememberedAddress
                    else -> null
                }
                if (rememberedAddress != null && scaleState !is ScaleConnectionState.Connected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CoffeeBackground)
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable {
                                onReconnectRemembered()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("btn_reconnect_remembered_scale"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Last Paired: ${rememberedName ?: rememberedAddress}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Text("Tap to reconnect quickly", fontSize = 10.sp, color = CoffeePrimary)
                        }
                        Icon(Icons.Default.BluetoothConnected, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(18.dp))
                    }
                }

                if (scaleState is ScaleConnectionState.Connected) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
                        border = BorderStroke(1.dp, CoffeeSuccess),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Connected: ${scaleState.deviceName}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CoffeeText)
                                Text(scaleState.protocol.displayName, fontSize = 11.sp, color = CoffeeSuccess)
                            }
                            OutlinedButton(
                                onClick = onDisconnectScale,
                                border = BorderStroke(1.dp, CoffeeDanger),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Disconnect", fontSize = 11.sp, color = CoffeeDanger)
                            }
                        }
                    }
                }

                val devices = (scaleState as? ScaleConnectionState.Scanning)?.devices.orEmpty()
                val isScanning = scaleState is ScaleConnectionState.Scanning

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Nearby Scales", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CoffeeTextSecondary)
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = CoffeePrimary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (!hasPermissions) permissionLauncher.launch(BleScalePermissions.requiredPermissions())
                            else if (isScanning) onStopScan()
                            else onStartScan()
                        },
                        border = BorderStroke(1.dp, CoffeeBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_scale_rescan")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isScanning) "Stop" else "Scan", fontSize = 11.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                    }
                }

                if (devices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeBackground, RoundedCornerShape(10.dp))
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Scale, contentDescription = null, tint = CoffeeTextMuted, modifier = Modifier.size(24.dp))
                            Text(
                                text = if (isScanning) "Searching for nearby BLE coffee scales…" else "Wake your scale and tap Scan to pair.",
                                fontSize = 12.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(devices, key = { it.address }) { device ->
                            DiscoveredScaleRow(
                                device = device,
                                onConnect = {
                                    onConnectScale(device.address, device.name)
                                    onDismiss()
                                }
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

@Composable
private fun DiscoveredScaleRow(
    device: DiscoveredScale,
    onConnect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CoffeeBackground)
            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
            .clickable { onConnect() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("row_discovered_scale_${device.address}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    device.protocolHint?.displayName,
                    "${device.rssi} dBm"
                ).joinToString(" · "),
                fontSize = 11.sp,
                color = CoffeeTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text("Connect", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CoffeePrimary)
    }
}
