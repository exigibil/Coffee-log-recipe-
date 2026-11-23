package com.example.util

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.extractCountry
import com.example.data.local.entity.extractZone

object CoffeeDataScanner {

    // Regex for altitude ranges (e.g. 1600–1800m, 2000-2200m, 1700–1950 masl, 1,750–1,950 msnm)
    private val ALT_RANGE_REGEX = Regex(
        """(?i)(?:altitud[ei]?n?\s*[:=-]?\s*|elev(?:ation|acion|azione)?\s*[:=-]?\s*|altura\s*[:=-]?\s*)?~?\s*(\b[7-9]\d{2}|[12][.,]?\d{3}|3000)\s*(?:m\.?\s*a\.?\s*s\.?\s*l\.?\b|m\.?\s*s\.?\s*n\.?\s*m\.?\b|m\.?\s*s\.?\s*l\.?\s*m\.?\b|m\b|masl\b|meters\b|metri\b|asl\b)?\s*(?:[-–—/]|to)\s*~?\s*(\b[7-9]\d{2}|[12][.,]?\d{3}|3000)\s*(?:m\.?\s*a\.?\s*s\.?\s*l\.?\b|m\.?\s*s\.?\s*n\.?\s*m\.?\b|m\.?\s*s\.?\s*l\.?\s*m\.?\b|m\b|masl\b|meters\b|metri\b|asl\b|\b)"""
    )

    // Regex for single altitude values (e.g. 2200m, 2050m, 1750 masl, 1850 msnm, 1,900 m asl)
    private val ALT_SINGLE_REGEX = Regex(
        """(?i)(?:altitud[ei]?n?\s*[:=-]?\s*|elev(?:ation|acion|azione)?\s*[:=-]?\s*|altura\s*[:=-]?\s*)?~?\s*(\b[7-9]\d{2}|[12][.,]?\d{3}|3000)\s*(?:m\.?\s*a\.?\s*s\.?\s*l\.?\b|m\.?\s*s\.?\s*n\.?\s*m\.?\b|m\.?\s*s\.?\s*l\.?\s*m\.?\b|m\b|masl\b|meters\b|metri\b|asl\b)"""
    )

    // Explicit header followed by a bare elevation range/number when OCR drops trailing "m" (e.g. "Elevation: 1850")
    private val ALT_HEADER_ONLY_REGEX = Regex(
        """(?i)(?:altitud[ei]?n?|elev(?:ation|acion|azione)?|altura|grown\s*at)\s*[:=-]\s*~?\s*([7-9]\d{2}|[12][.,]?\d{3}|3000)(?:\s*(?:[-–—/]|to)\s*~?\s*([7-9]\d{2}|[12][.,]?\d{3}|3000))?"""
    )

    // Regex for annotations often tagged inside origin/meters strings
    private val LINE_NOTE_PATTERN = Regex(
        """(?i)\s*\((?:Foundation line|Single Origin|Discovery line|Vision line|Vision,\s*200g|Vision|past feature lot)\)"""
    )

    // Regex for labeled farm / producer / grower / washing station
    private val LABELED_FARM_PATTERN = Regex(
        """(?i)(?:^|[\s,;·])(?:farm\s*/\s*grower|farmer|farm|estate|grower|producer|producator|finca|hacienda|fazenda|washing\s+station|processing\s+station|micromill|wet\s+mill|beneficio|co-?operative)\s*[:=-]\s*([^.,;\n\r]+(?:Co-?operative|Wet Mill|Micromill|Mill|Estate|Farm|Group)?[^.,;\n\r]*)""",
        RegexOption.MULTILINE
    )

    // Regex for standalone Finca/Hacienda/Fazenda/Estate names
    private val STANDALONE_FARM_PATTERN = Regex(
        """(?i)\b((?:Finca|Hacienda|Fazenda|Estate)\s+[A-Za-z0-9\s'-]+?)(?=[,.;·]|\s+(?:variety|process|notes|altitude)|\$)"""
    )

    // Regex for Washing station prefix
    private val WASHING_STATION_PATTERN = Regex(
        """(?i)\b((?:Washing\s+Station|Wet\s+Mill|Processing\s+Station)\s*[:=-]?\s*[A-Za-z0-9\s'-]+?)(?=[,.;·]|\s+(?:variety|process|notes|altitude)|\$)"""
    )

    fun cleanLineNotes(text: String): String {
        return text.replace(LINE_NOTE_PATTERN, "").trim()
    }

    fun cleanPunctuation(s: String): String {
        return s.replace(Regex("""^[,\s·\.\-~]+"""), "")
            .replace(Regex("""[,\s·\.\-~]+$"""), "")
            .replace(Regex("""\s*,\s*,\s*"""), ", ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Removes the redundant word "zone" or "zona" from region/zone names while preserving village/sub-region names.
     * E.g. "Guji Zone" -> "Guji"
     *      "Jimma Zone" -> "Jimma"
     *      "Oromia, Guji Zone" -> "Oromia, Guji"
     *      "Guji Adola" -> "Guji Adola" (Adola is a village/woreda in Guji and is preserved)
     */
    fun cleanZoneWord(text: String): String {
        if (text.isBlank()) return ""
        val withoutZone = text.replace(Regex("""(?i)\b(?:zone|zona)\b"""), "")
        return cleanPunctuation(withoutZone)
    }

    /**
     * Checks if a string consists entirely of altitude/meters (e.g. "2200m", "2050m", "1700m (Foundation line)")
     */
    fun isMetersOrAltitude(text: String): Boolean {
        val trimmed = cleanLineNotes(text).trim()
        if (trimmed.isBlank()) return true
        val altCleaned = trimmed.replace(Regex("""^[,\s·\.\-~]+"""), "").replace(Regex("""[,\s·\.\-~]+$"""), "").trim()
        return altCleaned.matches(Regex("""(?i)^~?\s*\d{3,4}\s*(?:m\b|masl\b|meters\b|m\.a\.s\.l\.?\b)?\s*(?:[-–—/]|to)?\s*~?\s*\d{0,4}\s*(?:m\b|masl\b|meters\b|m\.a\.s\.l\.?\b)?$"""))
    }

    /**
     * Extracts altitude from text and returns Pair(altitude, cleanedText)
     */
    fun extractAltitude(text: String): Pair<String, String> {
        if (text.isBlank()) return "" to text
        fun parseAltInt(raw: String?): Int = raw?.replace(",", "")?.replace(".", "")?.toIntOrNull() ?: 0

        // 1. Try range match first
        val rangeMatch = ALT_RANGE_REGEX.find(text)
        if (rangeMatch != null) {
            val v1 = parseAltInt(rangeMatch.groups[1]?.value)
            val v2 = parseAltInt(rangeMatch.groups[2]?.value)
            if (v1 in 700..3000 || v2 in 700..3000) {
                val alt = "${v1}–${v2}m"
                val cleaned = cleanPunctuation(cleanLineNotes(text.removeRange(rangeMatch.range)))
                return alt to cleaned
            }
        }

        // 2. Try single value match
        val singleMatch = ALT_SINGLE_REGEX.find(text)
        if (singleMatch != null) {
            val v = parseAltInt(singleMatch.groups[1]?.value)
            if (v in 700..3000) {
                val alt = "${v}m"
                val cleaned = cleanPunctuation(cleanLineNotes(text.removeRange(singleMatch.range)))
                return alt to cleaned
            }
        }

        // 3. Try explicit Elevation/Altitude header + number (when OCR omits 'm')
        val headerMatch = ALT_HEADER_ONLY_REGEX.find(text)
        if (headerMatch != null) {
            val v1 = parseAltInt(headerMatch.groups[1]?.value)
            val v2 = parseAltInt(headerMatch.groups[2]?.value)
            if (v1 in 700..3000 && v2 in 700..3000) {
                val alt = "${v1}–${v2}m"
                val cleaned = cleanPunctuation(cleanLineNotes(text.removeRange(headerMatch.range)))
                return alt to cleaned
            } else if (v1 in 700..3000) {
                val alt = "${v1}m"
                val cleaned = cleanPunctuation(cleanLineNotes(text.removeRange(headerMatch.range)))
                return alt to cleaned
            }
        }

        return "" to cleanPunctuation(cleanLineNotes(text))
    }

    /**
     * Cleans altitude numbers and meter mentions out of a text string.
     */
    fun cleanAltitudeFromText(text: String): String {
        if (isMetersOrAltitude(text)) return ""
        val (alt, remaining) = extractAltitude(text)
        return if (alt.isNotBlank()) cleanPunctuation(cleanLineNotes(remaining)) else cleanPunctuation(cleanLineNotes(text))
    }

    /**
     * Extracts farm/producer/washing station name from text.
     */
    fun extractFarm(text: String): Pair<String, String> {
        if (text.isBlank()) return "" to text

        val labeledMatch = LABELED_FARM_PATTERN.find(text)
        if (labeledMatch != null) {
            val farmName = labeledMatch.groupValues[1].trim()
            if (farmName.isNotBlank() && farmName.length > 2) {
                val cleaned = cleanPunctuation(text.removeRange(labeledMatch.range))
                return cleanPunctuation(farmName) to cleaned
            }
        }

        val standaloneRegex = Regex("""(?i)\b((?:Finca|Hacienda|Fazenda|Estate|Washing\s+Station|Wet\s+Mill)\s*[:=-]?\s*[^,;·\n\r]+)""")
        val standaloneMatch = standaloneRegex.find(text)
        if (standaloneMatch != null) {
            val farmName = standaloneMatch.groupValues[1].trim()
            if (farmName.isNotBlank() && farmName.length > 2) {
                val cleaned = cleanPunctuation(text.removeRange(standaloneMatch.range))
                return cleanPunctuation(farmName) to cleaned
            }
        }

        return "" to text
    }

    /**
     * Derives a region name from the coffee name when region has no data.
     * E.g. "Etiopia Bogalech" -> "Bogalech"
     *      "Etiopia Idido" -> "Idido"
     *      "Etiopia Kafa" -> "Kafa"
     *      "Guatemala, Finca Las Brisas" -> "Finca Las Brisas"
     *      "Finca Las Barias" -> "Finca Las Barias"
     */
    fun deriveRegionFromName(name: String, country: String): String {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return ""

        val countryPrefixes = listOf(
            country,
            "Ethiopia", "Etiopia",
            "Colombia", "Columbia",
            "Guatemala",
            "Costa Rica",
            "Kenya",
            "Panama",
            "Peru",
            "Brazil", "Brasil",
            "El Salvador",
            "Honduras",
            "Rwanda",
            "Burundi",
            "Uganda",
            "Indonesia",
            "Tanzania",
            "Mexico",
            "Ecuador"
        ).filter { it.isNotBlank() }

        var cleaned = trimmed
        for (prefix in countryPrefixes) {
            val pRegex = Regex("""(?i)^\s*${Regex.escape(prefix)}[\s,·:\-]+""")
            if (pRegex.containsMatchIn(cleaned)) {
                cleaned = cleaned.replace(pRegex, "").trim()
                break
            }
        }

        cleaned = cleanPunctuation(cleanLineNotes(cleaned))
        return if (cleaned.isNotBlank() && !isMetersOrAltitude(cleaned)) cleaned else trimmed
    }

    /**
     * Scans an existing CoffeeEntity:
     * 1. Moves any found altitude (700m - 3000m) into the `altitude` field and cleans the source fields.
     * 2. Moves any found farm/farmer into the `farm` field (if empty) and cleans the source fields.
     * 3. If region has no data or was only meters, populates region with coffee name.
     */
    fun scanAndNormalize(
        coffee: CoffeeEntity,
        deriveRegionFallback: Boolean = true
    ): CoffeeEntity {
        var currentAltitude = coffee.altitude.trim()
        var currentFarm = coffee.farm.trim()
        var currentOrigin = coffee.origin.trim()
        var currentCountry = coffee.originCountry.trim()
        var currentZone = coffee.originZone.trim()
        var currentNotes = coffee.notes.trim()
        var currentName = coffee.name.trim()

        if (currentCountry.isBlank()) {
            currentCountry = extractCountry(currentOrigin)
        }

        // 1. Check if currentZone is just meters / altitude
        if (isMetersOrAltitude(currentZone)) {
            val (alt, _) = extractAltitude(currentZone)
            if (alt.isNotBlank() && currentAltitude.isBlank()) {
                currentAltitude = alt
            }
            currentZone = ""
        }

        // 2. Altitude Scan across fields if empty
        if (currentAltitude.isBlank()) {
            val (altZone, cleanedZone) = extractAltitude(currentZone)
            if (altZone.isNotBlank()) {
                currentAltitude = altZone
                currentZone = if (isMetersOrAltitude(cleanedZone)) "" else cleanedZone
            }

            if (currentAltitude.isBlank()) {
                val (altOrigin, cleanedOrigin) = extractAltitude(currentOrigin)
                if (altOrigin.isNotBlank()) {
                    currentAltitude = altOrigin
                    currentOrigin = cleanedOrigin
                }
            }

            if (currentAltitude.isBlank()) {
                val (altNotes, cleanedNotes) = extractAltitude(currentNotes)
                if (altNotes.isNotBlank()) {
                    currentAltitude = altNotes
                    currentNotes = cleanedNotes
                }
            }

            if (currentAltitude.isBlank()) {
                val (altName, cleanedName) = extractAltitude(currentName)
                if (altName.isNotBlank()) {
                    currentAltitude = altName
                    currentName = cleanedName
                }
            }
        }

        // Clean any leftover meters from currentZone & currentOrigin
        if (currentAltitude.isNotBlank()) {
            val (_, cleanedZone) = extractAltitude(currentZone)
            currentZone = if (isMetersOrAltitude(cleanedZone)) "" else cleanedZone
            val (_, cleanedOrigin) = extractAltitude(currentOrigin)
            currentOrigin = cleanedOrigin
        }

        // 3. Farm Scan across fields if empty
        if (currentFarm.isBlank()) {
            val (farmNotes, cleanedNotes) = extractFarm(currentNotes)
            if (farmNotes.isNotBlank()) {
                currentFarm = farmNotes
                currentNotes = cleanedNotes
            }

            if (currentFarm.isBlank()) {
                val (farmZone, _) = extractFarm(currentZone)
                if (farmZone.isNotBlank()) {
                    currentFarm = farmZone
                }
            }

            if (currentFarm.isBlank()) {
                val (farmOrigin, _) = extractFarm(currentOrigin)
                if (farmOrigin.isNotBlank()) {
                    currentFarm = farmOrigin
                }
            }

            if (currentFarm.isBlank()) {
                val (farmName, _) = extractFarm(currentName)
                if (farmName.isNotBlank()) {
                    currentFarm = farmName
                }
            }
        }

        // 4. Region (Zone) Resolution
        // If currentZone is blank or was meters or equals country:
        var finalZone = cleanPunctuation(cleanLineNotes(currentZone))
        if (finalZone.isBlank() || isMetersOrAltitude(finalZone) || finalZone.equals(currentCountry, ignoreCase = true)) {
            val extracted = extractZone(currentOrigin)
            val cleanedExtracted = cleanPunctuation(cleanLineNotes(extracted))
            if (cleanedExtracted.isNotBlank() && !isMetersOrAltitude(cleanedExtracted) && !cleanedExtracted.equals(currentCountry, ignoreCase = true)) {
                finalZone = cleanedExtracted
            } else if (deriveRegionFallback) {
                // Only derive from name when explicitly requested by legacy normalization
                finalZone = deriveRegionFromName(currentName, currentCountry)
            } else {
                finalZone = ""
            }
        }

        // 5. Ensure country is set
        val finalCountry = if (currentCountry.isNotBlank()) currentCountry else extractCountry(currentOrigin)
        finalZone = cleanZoneWord(finalZone)

        // 6. Build clean origin
        val finalOrigin = cleanZoneWord(when {
            finalCountry.isNotBlank() && finalZone.isNotBlank() -> "$finalCountry · $finalZone"
            finalCountry.isNotBlank() -> finalCountry
            finalZone.isNotBlank() -> finalZone
            else -> cleanPunctuation(cleanLineNotes(currentOrigin))
        })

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
