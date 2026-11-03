package com.example.util

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.extractCountry
import com.example.data.local.entity.extractZone

object CoffeeDataScanner {

    // Regex to match altitude range or single value between 700 and 3000 meters / masl
    // e.g., "1600–1800m", "1600 - 1800 m", "1600–1800 masl", "1750m", "2200 masl", "1500 meters"
    private val ALTITUDE_PATTERN = Regex(
        """(?i)(?:^|[\s,·(])(?:altitud[e]?\s*[:=-]?\s*|elev(?:ation)?\s*[:=-]?\s*)?(\b\d{3,4})\s*(?:m|masl|meters)?\s*(?:[-–—/]|to)\s*(\b\d{3,4})\s*(?:m\b|masl\b|meters\b|m\.a\.s\.l\b|\b)|(?i)(?:^|[\s,·(])(?:altitud[e]?\s*[:=-]?\s*|elev(?:ation)?\s*[:=-]?\s*)(\b\d{3,4})\s*(?:m\b|masl\b|meters\b|m\.a\.s\.l\b)"""
    )

    // Regex for labeled farm / producer / grower / washing station in notes or origin
    private val LABELED_FARM_PATTERN = Regex(
        """(?i)(?:^|[\s,;·])(?:farm\s*/\s*grower|farmer|farm|estate|grower|producer|producator|finca|hacienda|fazenda|washing\s+station|processing\s+station|micromill|beneficio|co-?operative)\s*[:=-]\s*([^.,;\n\r]+(?:Co-?operative|Wet Mill|Micromill|Mill|Estate|Farm|Group)?[^.,;\n\r]*)""",
        RegexOption.MULTILINE
    )

    // Regex for standalone Finca/Hacienda/Fazenda/Estate names
    private val STANDALONE_FARM_PATTERN = Regex(
        """(?i)\b((?:Finca|Hacienda|Fazenda|Estate)\s+[A-Z][a-zA-Z0-9\s'-]+?)(?=[,.;·]|\s+(?:variety|process|notes|altitude)|\$)"""
    )

    fun extractAltitude(text: String): Pair<String, String> {
        if (text.isBlank()) return "" to text

        val match = ALTITUDE_PATTERN.find(text) ?: return "" to text
        val g1 = match.groups[1]?.value
        val g2 = match.groups[2]?.value
        val g3 = match.groups[3]?.value

        var altResult = ""
        if (!g1.isNullOrBlank() && !g2.isNullOrBlank()) {
            val v1 = g1.toIntOrNull() ?: 0
            val v2 = g2.toIntOrNull() ?: 0
            if (v1 in 700..3000 || v2 in 700..3000) {
                altResult = "${v1}–${v2}m"
            }
        } else if (!g3.isNullOrBlank()) {
            val v3 = g3.toIntOrNull() ?: 0
            if (v3 in 700..3000) {
                altResult = "${v3}m"
            }
        }

        if (altResult.isBlank()) return "" to text

        // Clean out matched altitude substring from source text
        var cleaned = text.removeRange(match.range).trim()
        cleaned = cleanPunctuation(cleaned)
        return altResult to cleaned
    }

    fun extractFarm(text: String): Pair<String, String> {
        if (text.isBlank()) return "" to text

        // 1. Try labeled farm pattern
        val labeledMatch = LABELED_FARM_PATTERN.find(text)
        if (labeledMatch != null) {
            val farmName = labeledMatch.groupValues[1].trim()
            if (farmName.isNotBlank() && farmName.length > 2) {
                var cleaned = text.removeRange(labeledMatch.range).trim()
                cleaned = cleanPunctuation(cleaned)
                return farmName to cleaned
            }
        }

        // 2. Try standalone farm pattern
        val standaloneMatch = STANDALONE_FARM_PATTERN.find(text)
        if (standaloneMatch != null) {
            val farmName = standaloneMatch.groupValues[1].trim()
            if (farmName.isNotBlank()) {
                var cleaned = text.removeRange(standaloneMatch.range).trim()
                cleaned = cleanPunctuation(cleaned)
                return farmName to cleaned
            }
        }

        return "" to text
    }

    private fun cleanPunctuation(s: String): String {
        return s.replace(Regex("""^[,\s·\.\-]+"""), "")
            .replace(Regex("""[,\s·\.\-]+$"""), "")
            .replace(Regex("""\s*,\s*,\s*"""), ", ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Scans an existing CoffeeEntity.
     * Moves any found altitude (700m - 3000m) into the `altitude` field and cleans the source field.
     * Moves any found farm/farmer into the `farm` field (if empty) and cleans the source field.
     */
    fun scanAndNormalize(coffee: CoffeeEntity): CoffeeEntity {
        var currentAltitude = coffee.altitude.trim()
        var currentFarm = coffee.farm.trim()
        var currentOrigin = coffee.origin.trim()
        var currentCountry = coffee.originCountry.trim()
        var currentZone = coffee.originZone.trim()
        var currentNotes = coffee.notes.trim()
        var currentName = coffee.name.trim()

        // 1. Altitude Scan across fields if altitude is empty
        if (currentAltitude.isBlank()) {
            // Check originZone first
            val (altFromZone, cleanedZone) = extractAltitude(currentZone)
            if (altFromZone.isNotBlank()) {
                currentAltitude = altFromZone
                currentZone = cleanedZone
            }

            // Check origin
            if (currentAltitude.isBlank()) {
                val (altFromOrigin, cleanedOrigin) = extractAltitude(currentOrigin)
                if (altFromOrigin.isNotBlank()) {
                    currentAltitude = altFromOrigin
                    currentOrigin = cleanedOrigin
                }
            } else {
                // If already found in zone, remove from origin too
                val (_, cleanedOrigin) = extractAltitude(currentOrigin)
                currentOrigin = cleanedOrigin
            }

            // Check notes
            if (currentAltitude.isBlank()) {
                val (altFromNotes, cleanedNotes) = extractAltitude(currentNotes)
                if (altFromNotes.isNotBlank()) {
                    currentAltitude = altFromNotes
                    currentNotes = cleanedNotes
                }
            } else {
                val (_, cleanedNotes) = extractAltitude(currentNotes)
                currentNotes = cleanedNotes
            }

            // Check name
            if (currentAltitude.isBlank()) {
                val (altFromName, cleanedName) = extractAltitude(currentName)
                if (altFromName.isNotBlank()) {
                    currentAltitude = altFromName
                    currentName = cleanedName
                }
            }
        } else {
            // Even if altitude was present, clean any leftover duplicate altitude mentions from origin & zone
            val (_, cleanedZone) = extractAltitude(currentZone)
            currentZone = cleanedZone
            val (_, cleanedOrigin) = extractAltitude(currentOrigin)
            currentOrigin = cleanedOrigin
        }

        // 2. Farm Scan across fields if farm is empty
        if (currentFarm.isBlank()) {
            // Check notes for "Farmer: ...", "Farm: ...", "Grower: ...", etc.
            val (farmFromNotes, cleanedNotes) = extractFarm(currentNotes)
            if (farmFromNotes.isNotBlank()) {
                currentFarm = farmFromNotes
                currentNotes = cleanedNotes
            }

            // Check originZone
            if (currentFarm.isBlank()) {
                val (farmFromZone, cleanedZone) = extractFarm(currentZone)
                if (farmFromZone.isNotBlank()) {
                    currentFarm = farmFromZone
                    currentZone = cleanedZone
                }
            }

            // Check origin
            if (currentFarm.isBlank()) {
                val (farmFromOrigin, cleanedOrigin) = extractFarm(currentOrigin)
                if (farmFromOrigin.isNotBlank()) {
                    currentFarm = farmFromOrigin
                    currentOrigin = cleanedOrigin
                }
            }
        }

        // Recompute display country & zone if needed
        val finalCountry = if (currentCountry.isNotBlank()) currentCountry else extractCountry(currentOrigin)
        var finalZone = if (currentZone.isNotBlank()) currentZone else extractZone(currentOrigin)
        
        // Clean finalZone from remaining commas/whitespace
        finalZone = cleanPunctuation(finalZone)

        // Ensure origin is clean
        val finalOrigin = when {
            finalCountry.isNotBlank() && finalZone.isNotBlank() -> "$finalCountry · $finalZone"
            finalCountry.isNotBlank() -> finalCountry
            finalZone.isNotBlank() -> finalZone
            else -> cleanPunctuation(currentOrigin)
        }

        return coffee.copy(
            name = currentName,
            originCountry = finalCountry,
            originZone = finalZone,
            farm = currentFarm,
            altitude = currentAltitude,
            origin = finalOrigin,
            notes = currentNotes
        )
    }
}
