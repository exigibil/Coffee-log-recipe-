package com.example.util

import java.util.Locale

enum class BrewTimeDisplayUnit(val label: String) {
    SECONDS("s"),
    MINUTES("m")
}

object BrewTimeHelper {
    fun parseTimeToSeconds(raw: String): Int? {
        val trimmed = raw.trim().lowercase(Locale.US)
        if (trimmed.isBlank()) return null

        val colonMatch = Regex("^(\\d+):(\\d{1,2})$").matchEntire(trimmed)
        if (colonMatch != null) {
            val mins = colonMatch.groupValues[1].toIntOrNull() ?: return null
            val secs = colonMatch.groupValues[2].toIntOrNull() ?: return null
            return (mins * 60 + secs).coerceAtLeast(0)
        }

        val minSecMatch = Regex("^(\\d+)\\s*m(?:in)?\\s*(\\d{1,2})?\\s*s?$").matchEntire(trimmed)
        if (minSecMatch != null) {
            val mins = minSecMatch.groupValues[1].toIntOrNull() ?: return null
            val secs = minSecMatch.groupValues[2].toIntOrNull() ?: 0
            return (mins * 60 + secs).coerceAtLeast(0)
        }

        val secOnlyMatch = Regex("^(\\d+)\\s*(?:s|sec|secs)?$").matchEntire(trimmed)
        if (secOnlyMatch != null) {
            return secOnlyMatch.groupValues[1].toIntOrNull()?.coerceAtLeast(0)
        }

        return trimmed.filter { it.isDigit() }.toIntOrNull()?.coerceAtLeast(0)
    }

    fun formatTotalTime(
        composedTimeSec: Int,
        fallbackTimeText: String,
        unit: BrewTimeDisplayUnit
    ): String {
        val effectiveSec = if (composedTimeSec > 0) {
            composedTimeSec
        } else {
            parseTimeToSeconds(fallbackTimeText) ?: 0
        }
        return when (unit) {
            BrewTimeDisplayUnit.SECONDS -> {
                if (effectiveSec > 0) "${effectiveSec}s" else fallbackTimeText.ifBlank { "0s" }
            }
            BrewTimeDisplayUnit.MINUTES -> {
                if (effectiveSec > 0 || fallbackTimeText.isBlank() || parseTimeToSeconds(fallbackTimeText) != null) {
                    val mins = effectiveSec / 60
                    val secs = effectiveSec % 60
                    String.format(Locale.US, "%d:%02d", mins, secs)
                } else {
                    fallbackTimeText
                }
            }
        }
    }
}
