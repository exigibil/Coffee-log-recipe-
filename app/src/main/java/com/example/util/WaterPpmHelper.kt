package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode

object WaterPpmGuide {
    const val MIN_PPM: Double = 0.0
    const val MAX_PPM: Double = 1000.0
    const val MAX_INPUT_LENGTH: Int = 6

    const val ESPRESSO_TARGET_MIN: Double = 100.0
    const val ESPRESSO_TARGET_MAX: Double = 150.0

    const val BREW_TARGET_MIN: Double = 40.0
    const val BREW_TARGET_MAX: Double = 80.0
    const val BREW_ACCEPTABLE_MIN: Double = 50.0
    const val BREW_ACCEPTABLE_MAX: Double = 150.0

    const val SOFT_THRESHOLD: Double = 50.0
    const val HARD_THRESHOLD: Double = 200.0

    const val SCA_WINDOW_MIN: Double = 75.0
    const val SCA_WINDOW_MAX: Double = 250.0
    const val SCA_TARGET: Double = 150.0

    const val SOFT_MESSAGE: String = "Soft: may taste flat, thin or sharp"
    const val HARD_MESSAGE: String = "Hard: may taste chalky or bitter and scale machines"
    const val INFO_TEXT: String =
        "Total dissolved solids (TDS) in mg/L (ppm). It is not the same as hardness, alkalinity or pH."
}

enum class WaterPpmStatus {
    SOFT,
    GOOD,
    ACCEPTABLE,
    HARD
}

data class WaterPpmHint(
    val status: WaterPpmStatus,
    val label: String
)

object WaterPpmHelper {
    /**
     * Filters live user input to numeric text `0–1000` with at most one decimal digit and max length 6.
     * Never throws and never blocks saving.
     */
    fun sanitizeInput(raw: String): String {
        if (raw.isEmpty()) return ""
        val normalized = raw.replace(',', '.')
        val sb = StringBuilder()
        var seenDot = false
        var decimalsAfterDot = 0

        for (ch in normalized) {
            when {
                ch.isDigit() -> {
                    if (seenDot) {
                        if (decimalsAfterDot < 1) {
                            sb.append(ch)
                            decimalsAfterDot++
                        }
                    } else {
                        sb.append(ch)
                    }
                }
                ch == '.' && !seenDot -> {
                    if (sb.isEmpty()) sb.append('0')
                    sb.append('.')
                    seenDot = true
                }
            }
            if (sb.length >= WaterPpmGuide.MAX_INPUT_LENGTH) break
        }

        val candidate = sb.toString()
        if (candidate.isEmpty()) return ""

        val numeric = candidate.toDoubleOrNull()
        if (numeric != null && numeric > WaterPpmGuide.MAX_PPM) {
            return "1000"
        }
        return candidate.take(WaterPpmGuide.MAX_INPUT_LENGTH)
    }

    /**
     * Produces a canonical, rules-safe numeric string (`""` when blank or non-numeric,
     * otherwise `0..1000` with at most 1 decimal digit and max length 6) on save.
     * Never blocks saving.
     */
    fun normalizeForStorage(raw: String): String {
        val cleaned = sanitizeInput(raw).trimEnd('.')
        if (cleaned.isEmpty()) return ""
        val num = cleaned.toDoubleOrNull() ?: return ""
        val clamped = num.coerceIn(WaterPpmGuide.MIN_PPM, WaterPpmGuide.MAX_PPM)
        val rounded = BigDecimal.valueOf(clamped).setScale(1, RoundingMode.HALF_UP)
        val stripped = rounded.stripTrailingZeros()
        val formatted = if (stripped.scale() <= 0) {
            stripped.toBigInteger().toString()
        } else {
            stripped.toPlainString()
        }
        return formatted.take(WaterPpmGuide.MAX_INPUT_LENGTH)
    }

    fun formatBadgeText(raw: String): String {
        val clean = raw.trim()
        return if (clean.isEmpty()) "" else "$clean ppm"
    }

    fun baselineGuideText(isEspresso: Boolean): String = if (isEspresso) {
        "Espresso target: ${WaterPpmGuide.ESPRESSO_TARGET_MIN.toInt()}–${WaterPpmGuide.ESPRESSO_TARGET_MAX.toInt()} ppm · SCA ${WaterPpmGuide.SCA_WINDOW_MIN.toInt()}–${WaterPpmGuide.SCA_WINDOW_MAX.toInt()} (~${WaterPpmGuide.SCA_TARGET.toInt()} target)"
    } else {
        "Brew target: ${WaterPpmGuide.BREW_TARGET_MIN.toInt()}–${WaterPpmGuide.BREW_TARGET_MAX.toInt()} ppm (${WaterPpmGuide.BREW_ACCEPTABLE_MIN.toInt()}–${WaterPpmGuide.BREW_ACCEPTABLE_MAX.toInt()} acceptable) · SCA ${WaterPpmGuide.SCA_WINDOW_MIN.toInt()}–${WaterPpmGuide.SCA_WINDOW_MAX.toInt()}"
    }

    fun evaluateHint(raw: String, isEspresso: Boolean): WaterPpmHint? {
        val value = raw.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (value > WaterPpmGuide.HARD_THRESHOLD) {
            return WaterPpmHint(
                status = WaterPpmStatus.HARD,
                label = WaterPpmGuide.HARD_MESSAGE
            )
        }

        if (isEspresso) {
            return when {
                value < WaterPpmGuide.SOFT_THRESHOLD -> WaterPpmHint(
                    status = WaterPpmStatus.SOFT,
                    label = WaterPpmGuide.SOFT_MESSAGE
                )
                value < WaterPpmGuide.ESPRESSO_TARGET_MIN -> WaterPpmHint(
                    status = WaterPpmStatus.SOFT,
                    label = "Soft for espresso · target ${WaterPpmGuide.ESPRESSO_TARGET_MIN.toInt()}–${WaterPpmGuide.ESPRESSO_TARGET_MAX.toInt()} ppm (SCA ${WaterPpmGuide.SCA_WINDOW_MIN.toInt()}–${WaterPpmGuide.SCA_WINDOW_MAX.toInt()})"
                )
                value <= WaterPpmGuide.ESPRESSO_TARGET_MAX -> WaterPpmHint(
                    status = WaterPpmStatus.GOOD,
                    label = "Good · espresso target (${WaterPpmGuide.ESPRESSO_TARGET_MIN.toInt()}–${WaterPpmGuide.ESPRESSO_TARGET_MAX.toInt()} ppm · SCA ~${WaterPpmGuide.SCA_TARGET.toInt()})"
                )
                else -> WaterPpmHint(
                    status = WaterPpmStatus.ACCEPTABLE,
                    label = "Acceptable (SCA ${WaterPpmGuide.SCA_WINDOW_MIN.toInt()}–${WaterPpmGuide.SCA_WINDOW_MAX.toInt()} ppm · espresso target ${WaterPpmGuide.ESPRESSO_TARGET_MIN.toInt()}–${WaterPpmGuide.ESPRESSO_TARGET_MAX.toInt()})"
                )
            }
        } else {
            return when {
                value < WaterPpmGuide.BREW_TARGET_MIN -> WaterPpmHint(
                    status = WaterPpmStatus.SOFT,
                    label = WaterPpmGuide.SOFT_MESSAGE
                )
                value <= WaterPpmGuide.BREW_TARGET_MAX -> WaterPpmHint(
                    status = WaterPpmStatus.GOOD,
                    label = if (value < WaterPpmGuide.SOFT_THRESHOLD) {
                        "Good for brew (${WaterPpmGuide.BREW_TARGET_MIN.toInt()}–${WaterPpmGuide.BREW_TARGET_MAX.toInt()} ppm) · ${WaterPpmGuide.SOFT_MESSAGE}"
                    } else {
                        "Good · brew target (${WaterPpmGuide.BREW_TARGET_MIN.toInt()}–${WaterPpmGuide.BREW_TARGET_MAX.toInt()} ppm)"
                    }
                )
                value <= WaterPpmGuide.BREW_ACCEPTABLE_MAX -> WaterPpmHint(
                    status = WaterPpmStatus.ACCEPTABLE,
                    label = "Acceptable for brew (${WaterPpmGuide.BREW_ACCEPTABLE_MIN.toInt()}–${WaterPpmGuide.BREW_ACCEPTABLE_MAX.toInt()} ppm · SCA ${WaterPpmGuide.SCA_WINDOW_MIN.toInt()}–${WaterPpmGuide.SCA_WINDOW_MAX.toInt()})"
                )
                else -> WaterPpmHint(
                    status = WaterPpmStatus.HARD,
                    label = "Hard for brew · target ${WaterPpmGuide.BREW_TARGET_MIN.toInt()}–${WaterPpmGuide.BREW_TARGET_MAX.toInt()} ppm (SCA max ${WaterPpmGuide.SCA_WINDOW_MAX.toInt()})"
                )
            }
        }
    }
}
