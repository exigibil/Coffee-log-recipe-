package com.example.data.espresso

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor

internal object GrindZeroOffsetHelper {

    fun parseSignedNumber(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "+" || cleaned == "." || cleaned == "-." || cleaned == "+.") {
            return null
        }
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun computeFromZeroSetting(dialValue: Double, zeroPointOffset: Double): Double {
        if (!dialValue.isFinite()) return 0.0
        val safeOffset = if (zeroPointOffset.isFinite()) zeroPointOffset else 0.0
        return BigDecimal.valueOf(dialValue - safeOffset)
            .setScale(4, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toDouble()
    }

    fun formatSignedOffset(zeroPointOffset: Double): String {
        if (!zeroPointOffset.isFinite() || abs(zeroPointOffset) <= 1e-6) return "0"
        val clean = BigDecimal.valueOf(zeroPointOffset)
            .setScale(3, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        return if (zeroPointOffset > 0.0) "+$clean" else clean
    }

    fun formatZeroOffsetBadge(zeroPointOffset: Double): String {
        return "zero ${formatSignedOffset(zeroPointOffset)}"
    }

    fun formatWheelReading(
        value: Double,
        numbersPerTurn: Int = 20,
        zeroPointOffset: Double = 0.0
    ): String? {
        if (!value.isFinite()) return null
        val hasZeroOffset = zeroPointOffset.isFinite() && abs(zeroPointOffset) > 1e-6
        val dialStr = GrindTimeLearner.formatCompactDecimal(value, 3)

        val wheelPart = if (numbersPerTurn > 0 && value >= numbersPerTurn - 1e-6) {
            val turn = floor((value + 1e-9) / numbersPerTurn).toInt() + 1
            val rawWheel = (value - (turn - 1) * numbersPerTurn.toDouble()).coerceAtLeast(0.0)
            val cleanWheel = BigDecimal.valueOf(rawWheel).setScale(3, RoundingMode.HALF_UP).toDouble()
            "wheel ${GrindTimeLearner.formatCompactDecimal(cleanWheel, 3)}, turn $turn"
        } else {
            null
        }

        if (!hasZeroOffset) {
            return wheelPart?.let { "$dialStr → $it" }
        }

        val fromZero = computeFromZeroSetting(value, zeroPointOffset)
        val fromZeroPart = "${GrindTimeLearner.formatCompactDecimal(fromZero, 3)} from zero (${formatSignedOffset(zeroPointOffset)})"
        return if (wheelPart != null) {
            "$dialStr → $wheelPart · $fromZeroPart"
        } else {
            "$dialStr → $fromZeroPart"
        }
    }
}
