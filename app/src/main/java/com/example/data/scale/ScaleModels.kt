package com.example.data.scale

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.UUID

enum class ScaleProtocol(val displayName: String) {
    ACAIA("Acaia"),
    DECENT("Decent"),
    TIMEMORE("Timemore"),
    FELICITA("Felicita"),
    BOOKOO("Bookoo"),
    STANDARD_WSS("BLE Weight Scale")
}

data class DiscoveredScale(
    val address: String,
    val name: String,
    val rssi: Int,
    val protocolHint: ScaleProtocol?
)

data class ScaleTelemetry(
    val weightGrams: Double,
    val isStable: Boolean = false,
    val batteryPercent: Int? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val flowRateGramsPerSec: Double = 0.0
)

data class ScaleAutomationSettings(
    val autoStartOnFlow: Boolean = false,
    val autoStopOnTargetYield: Boolean = false
)

sealed class ScaleConnectionState {
    data class Disconnected(
        val rememberedName: String? = null,
        val rememberedAddress: String? = null,
        val errorMessage: String? = null
    ) : ScaleConnectionState()

    data class Scanning(
        val devices: List<DiscoveredScale> = emptyList(),
        val rememberedName: String? = null,
        val rememberedAddress: String? = null
    ) : ScaleConnectionState()

    data class Connecting(
        val deviceName: String,
        val address: String
    ) : ScaleConnectionState()

    data class Connected(
        val deviceName: String,
        val address: String,
        val protocol: ScaleProtocol,
        val telemetry: ScaleTelemetry = ScaleTelemetry(0.0)
    ) : ScaleConnectionState()
}

data class DiscoveredGattService(
    val uuid: UUID,
    val characteristicUuids: List<UUID>
)

object BleScalePermissions {
    fun requiredPermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> {
        return if (sdkInt >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasAllPermissions(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        return requiredPermissions(sdkInt).all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasBleHardware(context: Context): Boolean {
        return context.packageManager?.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) == true
    }
}
