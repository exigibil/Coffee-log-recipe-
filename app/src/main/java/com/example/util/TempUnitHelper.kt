package com.example.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TempDisplayUnit(val label: String) {
    CELSIUS("°C"),
    KELVIN("K")
}

object TempUnitHelper {

    fun parseNumericCelsius(raw: String): Double? {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return null
        val match = Regex("""(-?\d+(?:[.,]\d+)?)""").find(cleaned) ?: return null
        val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val lower = cleaned.lowercase(Locale.ROOT)
        return when {
            lower.contains("°f") || Regex("""\d\s*f\b""").containsMatchIn(lower) -> {
                (number - 32.0) * 5.0 / 9.0
            }
            lower.endsWith("k") || Regex("""\d\s*k\b""").containsMatchIn(lower) -> {
                number - 273.15
            }
            else -> number
        }
    }

    fun formatNumberClean(value: Double): String {
        val rounded = (value * 100.0).roundToInt() / 100.0
        val whole = rounded.roundToInt()
        return if (abs(rounded - whole) < 0.005) {
            whole.toString()
        } else {
            val oneDec = (rounded * 10.0).roundToInt() / 10.0
            if (abs(rounded - oneDec) < 0.005) {
                String.format(Locale.US, "%.1f", oneDec)
            } else {
                String.format(Locale.US, "%.2f", rounded)
            }
        }
    }

    fun formatCelsiusStorage(celsius: Double): String {
        return "${formatNumberClean(celsius)}°C"
    }

    fun formatForDisplay(storedCelsius: String, unit: TempDisplayUnit): String {
        if (storedCelsius.isBlank()) return ""
        val celsius = parseNumericCelsius(storedCelsius) ?: return storedCelsius
        return when (unit) {
            TempDisplayUnit.CELSIUS -> "${formatNumberClean(celsius)}°C"
            TempDisplayUnit.KELVIN -> "${formatNumberClean(celsius + 273.15)} K"
        }
    }

    fun formatEditableValue(storedCelsius: String, unit: TempDisplayUnit): String {
        if (storedCelsius.isBlank()) return ""
        val celsius = parseNumericCelsius(storedCelsius) ?: return storedCelsius
        return when (unit) {
            TempDisplayUnit.CELSIUS -> formatNumberClean(celsius)
            TempDisplayUnit.KELVIN -> formatNumberClean(celsius + 273.15)
        }
    }

    fun parseUserInputToCelsiusStorage(input: String, currentUnit: TempDisplayUnit): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return ""
        val match = Regex("""(-?\d+(?:[.,]\d+)?)""").find(trimmed) ?: return ""
        val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return ""
        val lower = trimmed.lowercase(Locale.ROOT)
        val hasExplicitF = lower.contains("°f") || Regex("""\d\s*f\b""").containsMatchIn(lower)
        val hasExplicitK = lower.contains("kelvin") || Regex("""\d\s*k\b""").containsMatchIn(lower)
        val hasExplicitC = lower.contains("°c") || Regex("""\d\s*c\b""").containsMatchIn(lower)

        val celsius = when {
            hasExplicitF -> (number - 32.0) * 5.0 / 9.0
            hasExplicitK -> number - 273.15
            hasExplicitC -> number
            currentUnit == TempDisplayUnit.KELVIN -> number - 273.15
            else -> number
        }
        return formatCelsiusStorage(celsius)
    }

    fun parseValidatedBrewTempToCelsiusStorage(
        input: String,
        currentUnit: TempDisplayUnit = TempDisplayUnit.CELSIUS
    ): Pair<String, String?> {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return "" to null
        val validPattern = Regex("""^\s*(-?\d+(?:[.,]\d+)?)\s*(?:°\s*[CFK]|[CFK]|°|kelvin)?\s*$""", RegexOption.IGNORE_CASE)
        if (!validPattern.matches(trimmed)) {
            return "" to "Invalid water temperature '$trimmed'. Enter e.g. 93 or 93°C."
        }
        val match = Regex("""(-?\d+(?:[.,]\d+)?)""").find(trimmed)
            ?: return "" to "Invalid water temperature '$trimmed'. Enter e.g. 93 or 93°C."
        val number = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            ?: return "" to "Invalid water temperature '$trimmed'."
        val lower = trimmed.lowercase(Locale.ROOT)
        val hasExplicitF = lower.contains("°f") || Regex("""\d\s*f\b""").containsMatchIn(lower)
        val hasExplicitK = lower.contains("kelvin") || Regex("""\d\s*k\b""").containsMatchIn(lower)
        val hasExplicitC = lower.contains("°c") || Regex("""\d\s*c\b""").containsMatchIn(lower)
        val celsius = when {
            hasExplicitF -> (number - 32.0) * 5.0 / 9.0
            hasExplicitK -> number - 273.15
            hasExplicitC -> number
            currentUnit == TempDisplayUnit.KELVIN -> number - 273.15
            else -> number
        }
        if (!celsius.isFinite() || celsius < 1.0 || celsius > 105.0) {
            return "" to "Water temperature must be between 1°C and 105°C."
        }
        return formatCelsiusStorage(celsius) to null
    }

    fun parseLabelTemperatureToCelsius(
        token: String,
        hasTempHeader: Boolean
    ): String {
        val trimmed = token.trim()
        if (trimmed.isBlank()) return ""
        val numberRegex = Regex("""(?i)(\d+(?:[.,]\d+)?)\s*(?:°\s*([CFK])|([CFK])(?=\b)|\b(kelvin)\b|°)?""")
        val lowerFull = trimmed.lowercase(Locale.ROOT)

        // Pass 1: explicit temperature unit or degree symbol anywhere in the text (e.g. 93°C, 93 C, 199.4°F, 366.15 K)
        for (match in numberRegex.findAll(trimmed)) {
            val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
            val explicitUnit = (match.groupValues[2].ifBlank { match.groupValues[3] }).uppercase(Locale.ROOT)
            val isKelvinWord = match.groupValues[4].isNotBlank()
            val hasDegreeSign = match.value.contains('°')
            if (explicitUnit.isBlank() && !isKelvinWord && !hasDegreeSign) continue

            val celsius = when {
                explicitUnit == "K" || isKelvinWord -> number - 273.15
                explicitUnit == "F" -> (number - 32.0) * 5.0 / 9.0
                else -> number
            }
            if (celsius in 80.0..100.0) {
                return formatCelsiusStorage(celsius)
            }
        }

        // Pass 2: unitless number ONLY allowed when directly under an explicit temperature header (and not an SCA score)
        if (!hasTempHeader) return ""
        if (Regex("""\b(?:sca|scor|score)\b""").containsMatchIn(lowerFull)) return ""

        for (match in numberRegex.findAll(trimmed)) {
            val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
            val after = trimmed.substring(match.range.last + 1).trimStart().lowercase(Locale.ROOT)
            if (after.startsWith("g") || after.startsWith("ml") || after.startsWith("sec") ||
                after.startsWith("s ") || after.startsWith("m ") || after == "m"
            ) {
                continue
            }
            if (number in 80.0..100.0) {
                return formatCelsiusStorage(number)
            }
        }
        return ""
    }
}
