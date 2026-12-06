package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

@Entity(tableName = "user_grinders")
data class UserGrinderEntity(
    @PrimaryKey val grinderKey: String,
    val name: String,
    val stepSize: Double = DEFAULT_STEP_SIZE,
    val totalWheelSteps: Int = DEFAULT_WHEEL_STEPS,
    val updatedAt: Long = System.currentTimeMillis(),
    val linesBetweenWholeNumbers: Int = DEFAULT_LINES_BETWEEN_WHOLE,
    val minGrind: Double = DEFAULT_MIN_GRIND,
    val maxGrind: Double = DEFAULT_MAX_GRIND,
    val directionOverride: String = DIRECTION_AUTO,
    val grinderType: String = GRINDER_TYPE_ORIGINAL,
    val grinderUpgrade: String = "",
    val zeroPointOffset: Double = 0.0
) {
    val subStepsBetweenWholeNumbers: Int
        get() = linesBetweenWholeNumbers.coerceAtLeast(0)

    val numbersPerTurn: Int
        get() = totalWheelSteps

    val clicksPerTurn: Int
        get() = computeClicksPerTurn(totalWheelSteps, stepSize)

    val isBurrUpgraded: Boolean
        get() = grinderType.equals(GRINDER_TYPE_UPGRADE, ignoreCase = true) ||
            grinderType.equals(GRINDER_TYPE_OTHER, ignoreCase = true)

    val effectiveZeroPointOffset: Double
        get() = if (isBurrUpgraded && zeroPointOffset.isFinite()) zeroPointOffset else 0.0

    val effectiveMinGrind: Double
        get() = if (effectiveZeroPointOffset > minGrind) effectiveZeroPointOffset else minGrind

    companion object {
        const val DEFAULT_STEP_SIZE = 0.25
        const val DEFAULT_WHEEL_STEPS = 20
        const val DEFAULT_LINES_BETWEEN_WHOLE = 3
        const val DEFAULT_MIN_GRIND = 0.0
        const val DEFAULT_MAX_GRIND = 30.0
        const val MIN_ZERO_OFFSET = -50.0
        const val MAX_ZERO_OFFSET = 50.0
        const val MIGNON_SPECIALITA_KEY = "mignon specialita"
        const val MIGNON_SPECIALITA_NAME = "Mignon Specialita"
        const val DIRECTION_AUTO = ""
        const val DIRECTION_HIGHER_COARSER = "higher_coarser"
        const val DIRECTION_HIGHER_FINER = "higher_finer"
        const val GRINDER_TYPE_ORIGINAL = "Original"
        const val GRINDER_TYPE_UPGRADE = "Upgrade"
        const val GRINDER_TYPE_OTHER = "Other"

        fun normalizeGrinderType(raw: String): String = when {
            raw.trim().equals(GRINDER_TYPE_UPGRADE, ignoreCase = true) -> GRINDER_TYPE_UPGRADE
            raw.trim().equals(GRINDER_TYPE_OTHER, ignoreCase = true) -> GRINDER_TYPE_OTHER
            else -> GRINDER_TYPE_ORIGINAL
        }

        fun clampZeroOffset(value: Double): Double {
            if (!value.isFinite()) return 0.0
            return value.coerceIn(MIN_ZERO_OFFSET, MAX_ZERO_OFFSET)
        }

        fun roundToSubSteps(stepSize: Double): Int {
            if (stepSize <= 0.0 || stepSize >= 1.0 || !stepSize.isFinite()) return 0
            return (1.0 / stepSize).roundToInt().minus(1).coerceAtLeast(0)
        }

        fun stepSizeFromLines(linesBetweenWhole: Int): Double {
            val safeLines = linesBetweenWhole.coerceAtLeast(0)
            return BigDecimal.valueOf(1.0 / (safeLines + 1.0))
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toDouble()
        }

        fun computeClicksPerTurn(numbersPerTurn: Int, stepSize: Double): Int {
            val safeTurn = numbersPerTurn.coerceAtLeast(1)
            val safeStep = if (stepSize > 0.0 && stepSize.isFinite()) stepSize else DEFAULT_STEP_SIZE
            return (safeTurn / safeStep).roundToInt().coerceAtLeast(safeTurn)
        }

        fun mignonSpecialitaDefault(nowMs: Long = System.currentTimeMillis()): UserGrinderEntity =
            UserGrinderEntity(
                grinderKey = MIGNON_SPECIALITA_KEY,
                name = MIGNON_SPECIALITA_NAME,
                stepSize = DEFAULT_STEP_SIZE,
                totalWheelSteps = DEFAULT_WHEEL_STEPS,
                updatedAt = nowMs,
                linesBetweenWholeNumbers = DEFAULT_LINES_BETWEEN_WHOLE,
                minGrind = DEFAULT_MIN_GRIND,
                maxGrind = DEFAULT_MAX_GRIND,
                directionOverride = DIRECTION_HIGHER_COARSER
            )
    }
}
