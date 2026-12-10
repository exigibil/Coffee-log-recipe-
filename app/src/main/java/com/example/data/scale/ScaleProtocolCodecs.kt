package com.example.data.scale

import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import kotlin.math.pow

interface ScaleProtocolAdapter {
    val protocol: ScaleProtocol
    val serviceUuid: UUID
    val notifyCharacteristicUuid: UUID
    val writeCharacteristicUuid: UUID?
    val heartbeatIntervalMs: Long get() = 0L

    fun initialCommands(): List<ByteArray> = emptyList()
    fun heartbeatCommand(): ByteArray? = null
    fun tareCommand(): ByteArray? = null
    fun parseNotification(bytes: ByteArray): ScaleTelemetry?
}

object ScaleUuids {
    val CCCD_DESCRIPTOR: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // Microchip / ISSC Transparent UART (Acaia Lunar/Pearl & Felicita)
    val UART_SERVICE: UUID = UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455")
    val UART_NOTIFY: UUID = UUID.fromString("49535343-1e4d-4bd9-ba61-23c647249616")
    val UART_WRITE: UUID = UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3")

    // Newer Acaia (Pyxis / Lunar 2021) service variant
    val ACAIA_NEW_SERVICE: UUID = UUID.fromString("00001820-0000-1000-8000-00805f9b34fb")
    val ACAIA_NEW_CHAR: UUID = UUID.fromString("00002a80-0000-1000-8000-00805f9b34fb")

    // 0xFFF0 shared service UUID (Decent & Timemore)
    val FFF0_SERVICE: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")
    val FFF1_CHAR: UUID = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb")
    val FFF2_CHAR: UUID = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb")
    val FFF4_CHAR: UUID = UUID.fromString("0000fff4-0000-1000-8000-00805f9b34fb")

    // Felicita 0xFFE0 / 0xFFE1 serial service
    val FELICITA_FFE0_SERVICE: UUID = UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb")
    val FELICITA_FFE1_CHAR: UUID = UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb")

    // Bookoo Themis custom service / chars
    val BOOKOO_SERVICE: UUID = UUID.fromString("00000ffe-0000-1000-8000-00805f9b34fb")
    val BOOKOO_NOTIFY: UUID = UUID.fromString("0000ff11-0000-1000-8000-00805f9b34fb")
    val BOOKOO_WRITE: UUID = UUID.fromString("0000ff12-0000-1000-8000-00805f9b34fb")

    // Bluetooth SIG Standard Weight Scale Service (0x181D / 0x2A9D)
    val STANDARD_WSS_SERVICE: UUID = UUID.fromString("0000181d-0000-1000-8000-00805f9b34fb")
    val STANDARD_WSS_MEASUREMENT: UUID = UUID.fromString("00002a9d-0000-1000-8000-00805f9b34fb")

    val KNOWN_SCAN_SERVICE_UUIDS: Set<UUID> = setOf(
        UART_SERVICE,
        ACAIA_NEW_SERVICE,
        FFF0_SERVICE,
        FELICITA_FFE0_SERVICE,
        BOOKOO_SERVICE,
        STANDARD_WSS_SERVICE
    )
}

class AcaiaProtocolAdapter(
    override val serviceUuid: UUID = ScaleUuids.UART_SERVICE,
    override val notifyCharacteristicUuid: UUID = ScaleUuids.UART_NOTIFY,
    override val writeCharacteristicUuid: UUID = ScaleUuids.UART_WRITE
) : ScaleProtocolAdapter {
    override val protocol: ScaleProtocol = ScaleProtocol.ACAIA
    override val heartbeatIntervalMs: Long = 2500L

    override fun initialCommands(): List<ByteArray> = listOf(
        byteArrayOf(
            0xEF.toByte(), 0xDD.toByte(), 0x0B,
            0x30, 0x31, 0x32, 0x33, 0x34, 0x35, 0x36, 0x37,
            0x38, 0x39, 0x30, 0x31, 0x32, 0x33, 0x34,
            0x9A.toByte(), 0x6D
        ),
        byteArrayOf(
            0xEF.toByte(), 0xDD.toByte(), 0x0C, 0x09, 0x00,
            0x01, 0x01, 0x02, 0x02, 0x05, 0x03, 0x04,
            0x15, 0x06
        )
    )

    override fun heartbeatCommand(): ByteArray = byteArrayOf(
        0xEF.toByte(), 0xDD.toByte(), 0x00, 0x02, 0x00, 0x02, 0x00
    )

    override fun tareCommand(): ByteArray = byteArrayOf(
        0xEF.toByte(), 0xDD.toByte(), 0x04, 0x00, 0x00, 0x00
    )

    override fun parseNotification(bytes: ByteArray): ScaleTelemetry? {
        if (bytes.size < 10) return null
        if ((bytes[0].toInt() and 0xFF) != 0xEF || (bytes[1].toInt() and 0xFF) != 0xDD) return null
        val msgType = bytes[2].toInt() and 0xFF
        // Event message (0x0C) with weight subtype (0x05) or direct packed event (0x08)
        if (msgType != 0x0C && msgType != 0x08) return null

        val eventType = bytes.getOrNull(4)?.toInt()?.and(0xFF)
        if (msgType == 0x0C && eventType == 0x05 && bytes.size >= 11) {
            return decodeWeightPayload(bytes, offset = 5)
        }
        if (msgType == 0x0C && eventType == 0x08 && bytes.size >= 12) {
            // Compound status event containing weight from index 5
            return decodeWeightPayload(bytes, offset = 5)
        }
        return null
    }

    private fun decodeWeightPayload(bytes: ByteArray, offset: Int): ScaleTelemetry? {
        if (bytes.size < offset + 6) return null
        val rawMag = ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            (bytes[offset].toInt() and 0xFF)
        val unitCode = (bytes[offset + 4].toInt() and 0xFF).coerceIn(0, 4)
        val flags = bytes[offset + 5].toInt() and 0xFF
        val isNegative = (flags and 0x02) != 0
        val isStable = (flags and 0x01) == 0
        val scaled = rawMag / 10.0.pow(unitCode)
        val grams = if (isNegative) -scaled else scaled
        return ScaleTelemetry(weightGrams = grams, isStable = isStable)
    }
}

class DecentProtocolAdapter : ScaleProtocolAdapter {
    override val protocol: ScaleProtocol = ScaleProtocol.DECENT
    override val serviceUuid: UUID = ScaleUuids.FFF0_SERVICE
    override val notifyCharacteristicUuid: UUID = ScaleUuids.FFF4_CHAR
    override val writeCharacteristicUuid: UUID = ScaleUuids.FFF1_CHAR

    override fun initialCommands(): List<ByteArray> = listOf(
        // LED ON in grams mode (0x03 0x0A 0x01 0x01 0x00 0x00 0x09)
        byteArrayOf(0x03, 0x0A, 0x01, 0x01, 0x00, 0x00, 0x09)
    )

    override fun tareCommand(): ByteArray = byteArrayOf(
        0x03, 0x0F, 0x00, 0x00, 0x00, 0x01, 0x0D
    )

    override fun parseNotification(bytes: ByteArray): ScaleTelemetry? {
        if (bytes.size < 7) return null
        if ((bytes[0].toInt() and 0xFF) != 0x03) return null
        val status = bytes[1].toInt() and 0xFF
        if (status != 0xCE && status != 0xCA) return null
        val rawSigned = (((bytes[2].toInt() and 0xFF) shl 8) or (bytes[3].toInt() and 0xFF)).toShort().toInt()
        val grams = rawSigned / 10.0
        val isStable = status == 0xCE
        return ScaleTelemetry(weightGrams = grams, isStable = isStable)
    }
}

class TimemoreProtocolAdapter : ScaleProtocolAdapter {
    override val protocol: ScaleProtocol = ScaleProtocol.TIMEMORE
    override val serviceUuid: UUID = ScaleUuids.FFF0_SERVICE
    override val notifyCharacteristicUuid: UUID = ScaleUuids.FFF1_CHAR
    override val writeCharacteristicUuid: UUID = ScaleUuids.FFF2_CHAR

    override fun tareCommand(): ByteArray = byteArrayOf(
        0xA5.toByte(), 0x5A, 0x02, 0x01, 0x00, 0x00, 0x00
    )

    override fun parseNotification(bytes: ByteArray): ScaleTelemetry? {
        if (bytes.size < 6) return null
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        // Standard Timemore A5 5A frame: weight signed 16-bit LE at [4..5] (0.1g), battery at [6] optional
        if (b0 == 0xA5 && b1 == 0x5A) {
            val rawSigned = (((bytes[5].toInt() and 0xFF) shl 8) or (bytes[4].toInt() and 0xFF)).toShort().toInt()
            val battery = bytes.getOrNull(6)?.toInt()?.and(0xFF)?.takeIf { it in 0..100 }
            val stable = bytes.getOrNull(7)?.let { (it.toInt() and 0x01) != 0 } ?: true
            return ScaleTelemetry(
                weightGrams = rawSigned / 10.0,
                isStable = stable,
                batteryPercent = battery
            )
        }
        // Alternative compact 12-byte Timemore Black Mirror notify frame (weight 0.1g at [1..2] LE)
        if (bytes.size >= 8 && b0 == 0x00 && (bytes[3].toInt() and 0xFF) in 0..100) {
            val rawSigned = (((bytes[2].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)).toShort().toInt()
            return ScaleTelemetry(
                weightGrams = rawSigned / 10.0,
                isStable = true,
                batteryPercent = bytes[3].toInt() and 0xFF
            )
        }
        return null
    }
}

class FelicitaProtocolAdapter(
    override val serviceUuid: UUID = ScaleUuids.FELICITA_FFE0_SERVICE,
    override val notifyCharacteristicUuid: UUID = ScaleUuids.FELICITA_FFE1_CHAR,
    override val writeCharacteristicUuid: UUID = ScaleUuids.FELICITA_FFE1_CHAR
) : ScaleProtocolAdapter {
    override val protocol: ScaleProtocol = ScaleProtocol.FELICITA

    override fun tareCommand(): ByteArray = "T".toByteArray(StandardCharsets.US_ASCII)

    override fun parseNotification(bytes: ByteArray): ScaleTelemetry? {
        if (bytes.isEmpty()) return null
        val text = String(bytes, StandardCharsets.US_ASCII)
        val match = WEIGHT_REGEX.find(text) ?: return null
        val rawNumber = match.groupValues[1].toDoubleOrNull() ?: return null
        val grams = if (text.contains("oz", ignoreCase = true)) rawNumber * 28.3495 else rawNumber
        val battery = BATTERY_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 0..100 }
        val isStable = !text.contains('?') && !text.contains("US", ignoreCase = true)
        return ScaleTelemetry(weightGrams = grams, isStable = isStable, batteryPercent = battery)
    }

    companion object {
        private val WEIGHT_REGEX = Regex("([+-]?\\d+(?:\\.\\d+)?)")
        private val BATTERY_REGEX = Regex("BAT[:\\s]*(\\d{1,3})", RegexOption.IGNORE_CASE)
    }
}

class BookooProtocolAdapter : ScaleProtocolAdapter {
    override val protocol: ScaleProtocol = ScaleProtocol.BOOKOO
    override val serviceUuid: UUID = ScaleUuids.BOOKOO_SERVICE
    override val notifyCharacteristicUuid: UUID = ScaleUuids.BOOKOO_NOTIFY
    override val writeCharacteristicUuid: UUID = ScaleUuids.BOOKOO_WRITE

    override fun tareCommand(): ByteArray = byteArrayOf(0x03, 0x0A, 0x01, 0x00, 0x00, 0x08)

    override fun parseNotification(bytes: ByteArray): ScaleTelemetry? {
        if (bytes.size < 10) return null
        if ((bytes[0].toInt() and 0xFF) != 0x03 || (bytes[1].toInt() and 0xFF) != 0x0B) return null
        val signByte = bytes[6].toInt() and 0xFF
        val sign = if (signByte == 0x2D || signByte == 0x01) -1.0 else 1.0
        val mag = ((bytes[7].toInt() and 0xFF) shl 16) or
            ((bytes[8].toInt() and 0xFF) shl 8) or
            (bytes[9].toInt() and 0xFF)
        val battery = bytes.getOrNull(13)?.toInt()?.and(0xFF)?.takeIf { it in 0..100 }
        val isStable = (bytes.getOrNull(5)?.toInt()?.and(0x01) ?: 1) == 1
        return ScaleTelemetry(
            weightGrams = sign * (mag / 100.0),
            isStable = isStable,
            batteryPercent = battery
        )
    }
}

class StandardWeightScaleAdapter : ScaleProtocolAdapter {
    override val protocol: ScaleProtocol = ScaleProtocol.STANDARD_WSS
    override val serviceUuid: UUID = ScaleUuids.STANDARD_WSS_SERVICE
    override val notifyCharacteristicUuid: UUID = ScaleUuids.STANDARD_WSS_MEASUREMENT
    override val writeCharacteristicUuid: UUID? = null

    override fun parseNotification(bytes: ByteArray): ScaleTelemetry? {
        if (bytes.size < 3) return null
        val flags = bytes[0].toInt() and 0xFF
        val isImperial = (flags and 0x01) != 0
        val raw = (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8)
        if (raw == 0xFFFF) return null
        val grams = if (isImperial) {
            (raw * 0.01) * 453.59237
        } else {
            (raw * 0.005) * 1000.0
        }
        return ScaleTelemetry(weightGrams = grams, isStable = true)
    }
}

object ScaleProtocolRegistry {
    private val KNOWN_NAME_PREFIXES = listOf(
        "ACAIA" to ScaleProtocol.ACAIA,
        "LUNAR" to ScaleProtocol.ACAIA,
        "PEARL" to ScaleProtocol.ACAIA,
        "PYXIS" to ScaleProtocol.ACAIA,
        "CINCO" to ScaleProtocol.ACAIA,
        "DECENT" to ScaleProtocol.DECENT,
        "HALF DECENT" to ScaleProtocol.DECENT,
        "TIMEMORE" to ScaleProtocol.TIMEMORE,
        "BLACK MIRROR" to ScaleProtocol.TIMEMORE,
        "FELICITA" to ScaleProtocol.FELICITA,
        "BOOKOO" to ScaleProtocol.BOOKOO,
        "THEMIS" to ScaleProtocol.BOOKOO
    )

    fun inferProtocolFromScan(
        deviceName: String?,
        serviceUuids: List<UUID>
    ): ScaleProtocol? {
        val upper = deviceName?.trim()?.uppercase(Locale.US).orEmpty()
        KNOWN_NAME_PREFIXES.firstOrNull { (prefix, _) -> upper.contains(prefix) }?.let { return it.second }
        return when {
            ScaleUuids.BOOKOO_SERVICE in serviceUuids -> ScaleProtocol.BOOKOO
            ScaleUuids.FELICITA_FFE0_SERVICE in serviceUuids -> ScaleProtocol.FELICITA
            ScaleUuids.ACAIA_NEW_SERVICE in serviceUuids -> ScaleProtocol.ACAIA
            ScaleUuids.UART_SERVICE in serviceUuids -> ScaleProtocol.ACAIA
            ScaleUuids.FFF0_SERVICE in serviceUuids -> if (upper.contains("TIMEMORE")) ScaleProtocol.TIMEMORE else ScaleProtocol.DECENT
            ScaleUuids.STANDARD_WSS_SERVICE in serviceUuids -> ScaleProtocol.STANDARD_WSS
            else -> null
        }
    }

    fun isLikelyCoffeeScaleScan(deviceName: String?, serviceUuids: List<UUID>): Boolean {
        if (inferProtocolFromScan(deviceName, serviceUuids) != null) return true
        val upper = deviceName?.trim()?.uppercase(Locale.US).orEmpty()
        return upper.contains("SCALE") || serviceUuids.any { it in ScaleUuids.KNOWN_SCAN_SERVICE_UUIDS }
    }

    fun matchFromDiscoveredServices(
        deviceName: String?,
        services: List<DiscoveredGattService>
    ): ScaleProtocolAdapter? {
        val upper = deviceName?.trim()?.uppercase(Locale.US).orEmpty()

        services.firstOrNull { it.uuid == ScaleUuids.BOOKOO_SERVICE }?.let { svc ->
            if (ScaleUuids.BOOKOO_NOTIFY in svc.characteristicUuids) {
                return BookooProtocolAdapter()
            }
        }
        services.firstOrNull { it.uuid == ScaleUuids.FFF0_SERVICE }?.let { svc ->
            if (ScaleUuids.FFF4_CHAR in svc.characteristicUuids && ScaleUuids.FFF1_CHAR in svc.characteristicUuids && !upper.contains("TIMEMORE")) {
                return DecentProtocolAdapter()
            }
            if (ScaleUuids.FFF1_CHAR in svc.characteristicUuids && ScaleUuids.FFF2_CHAR in svc.characteristicUuids) {
                return TimemoreProtocolAdapter()
            }
            if (ScaleUuids.FFF4_CHAR in svc.characteristicUuids) {
                return DecentProtocolAdapter()
            }
        }
        services.firstOrNull { it.uuid == ScaleUuids.FELICITA_FFE0_SERVICE }?.let { svc ->
            if (ScaleUuids.FELICITA_FFE1_CHAR in svc.characteristicUuids) {
                return FelicitaProtocolAdapter()
            }
        }
        services.firstOrNull { it.uuid == ScaleUuids.UART_SERVICE }?.let { svc ->
            if (ScaleUuids.UART_NOTIFY in svc.characteristicUuids) {
                return if (upper.contains("FELICITA")) {
                    FelicitaProtocolAdapter(
                        serviceUuid = ScaleUuids.UART_SERVICE,
                        notifyCharacteristicUuid = ScaleUuids.UART_NOTIFY,
                        writeCharacteristicUuid = ScaleUuids.UART_WRITE
                    )
                } else {
                    AcaiaProtocolAdapter()
                }
            }
        }
        services.firstOrNull { it.uuid == ScaleUuids.ACAIA_NEW_SERVICE }?.let { svc ->
            if (ScaleUuids.ACAIA_NEW_CHAR in svc.characteristicUuids) {
                return AcaiaProtocolAdapter(
                    serviceUuid = ScaleUuids.ACAIA_NEW_SERVICE,
                    notifyCharacteristicUuid = ScaleUuids.ACAIA_NEW_CHAR,
                    writeCharacteristicUuid = ScaleUuids.ACAIA_NEW_CHAR
                )
            }
        }
        services.firstOrNull { it.uuid == ScaleUuids.STANDARD_WSS_SERVICE }?.let { svc ->
            if (ScaleUuids.STANDARD_WSS_MEASUREMENT in svc.characteristicUuids) {
                return StandardWeightScaleAdapter()
            }
        }
        return null
    }
}
