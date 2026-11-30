package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils

internal object CoffeeLensOriginExtractor {

    fun resolveCountryAndRegionAllowingCustom(
        rawCountry: String,
        rawRegion: String,
        explicitOriginOrRegion: Boolean,
        detectedRoaster: String = "",
        detectedProcess: String = "",
        detectedVariety: String = ""
    ): Pair<String, String> {
        val (canonicalCountry, canonicalZone) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawRegion)
        if (canonicalZone.isNotBlank()) {
            return canonicalCountry to canonicalZone
        }
        if (!explicitOriginOrRegion || canonicalCountry.isBlank() || rawRegion.isBlank()) {
            return canonicalCountry to ""
        }
        val cleaned = CoffeeCountries.cleanTitleCasePlace(rawRegion)
        if (cleaned.isBlank()) return canonicalCountry to ""

        val normCleaned = SearchUtils.normalize(cleaned)
        if (detectedRoaster.isNotBlank() && SearchUtils.normalize(detectedRoaster) == normCleaned) {
            return canonicalCountry to ""
        }
        if (detectedProcess.isNotBlank() && SearchUtils.normalize(detectedProcess) == normCleaned) {
            return canonicalCountry to ""
        }
        if (detectedVariety.isNotBlank() && SearchUtils.normalize(detectedVariety) == normCleaned) {
            return canonicalCountry to ""
        }
        if (LabelLanguageDictionary.matchHeaderPhrase(cleaned) != null ||
            LabelLanguageDictionary.translateProcess(cleaned).isNotBlank() ||
            LabelLanguageDictionary.translateRoast(cleaned).isNotBlank() ||
            LabelLanguageDictionary.translateRoastLevel(cleaned).isNotBlank() ||
            LabelLanguageDictionary.containsKnownFlavorWord(cleaned)
        ) {
            return canonicalCountry to ""
        }

        val registered = CoffeeCountries.registerCustomRegion(canonicalCountry, cleaned)
        return canonicalCountry to (registered?.second ?: "")
    }

    fun detectOriginCountryAndRegion(
        fullText: String,
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>,
        detectedRoaster: String,
        detectedProcess: String,
        detectedVariety: String
    ): OriginDetectionResult {
        var detectedCountry = ""
        var detectedRegion = ""
        var explicitOriginLineRaw = ""
        var headlineOriginRaw = ""
        var hadExplicitOriginOrRegion = false

        fun extractSpaceSeparatedOrigin(rawValue: String) {
            val trimmed = CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(rawValue).trim()
            if (trimmed.isBlank()) return
            val matchedCountry = CoffeeCountries.matchCountryInText(trimmed)
            if (matchedCountry != null) {
                val (cInfo, aliasMatched) = matchedCountry
                if (detectedCountry.isBlank()) detectedCountry = cInfo.canonicalName
                val remainder = trimmed
                    .replace(Regex("""(?i)\b${Regex.escape(aliasMatched)}\b"""), " ")
                    .replace(Regex("""^[\s,·|/-]+|[\s,·|/-]+$"""), "")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                if (remainder.isNotBlank() &&
                    !CoffeeDataScanner.isMetersOrAltitude(remainder) &&
                    LabelLanguageDictionary.matchHeaderPhrase(remainder) == null &&
                    detectedRegion.isBlank()
                ) {
                    detectedRegion = remainder
                    hadExplicitOriginOrRegion = true
                }
            }
        }

        fun parseOriginCompositeValue(rawValue: String, isExplicitHeader: Boolean) {
            val parts = rawValue
                .split(Regex("""[,·|]"""))
                .map { CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(it).trim() }
                .filter { it.isNotEmpty() && !CoffeeDataScanner.isMetersOrAltitude(it) }

            if (parts.isEmpty()) return
            if (isExplicitHeader) hadExplicitOriginOrRegion = true

            if (parts.size == 1 && CoffeeCountries.findCountry(parts[0]) == null) {
                extractSpaceSeparatedOrigin(parts[0])
                if (detectedRegion.isBlank() && CoffeeCountries.findCountry(parts[0]) == null) {
                    detectedRegion = parts[0]
                }
                return
            }

            val countryIdx = parts.indexOfFirst { CoffeeCountries.findCountry(it) != null }
            if (countryIdx >= 0) {
                val c = CoffeeCountries.findCountry(parts[countryIdx]) ?: return
                if (detectedCountry.isBlank()) detectedCountry = c.canonicalName
                val regionParts = parts.filterIndexed { idx, _ -> idx != countryIdx }
                if (regionParts.isNotEmpty() && detectedRegion.isBlank()) {
                    detectedRegion = regionParts.joinToString(", ")
                }
            } else {
                extractSpaceSeparatedOrigin(rawValue)
                if (detectedRegion.isBlank()) {
                    detectedRegion = parts.joinToString(", ")
                }
            }
        }

        spatialFields[CanonicalField.COUNTRY]?.let { raw ->
            CoffeeCountries.findCountry(raw)?.let { detectedCountry = it.canonicalName }
        }
        spatialFields[CanonicalField.ORIGIN]?.let { raw ->
            explicitOriginLineRaw = raw
            parseOriginCompositeValue(raw, isExplicitHeader = true)
        }
        spatialFields[CanonicalField.REGION]?.let { raw ->
            val cleaned = CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(raw)
            if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                hadExplicitOriginOrRegion = true
                parseOriginCompositeValue(cleaned, isExplicitHeader = true)
            }
        }

        for (i in lines.indices) {
            val line = lines[i]
            val header = LabelLanguageDictionary.matchLineAsHeader(line)
            if (header != null) {
                when (header.field) {
                    CanonicalField.COUNTRY -> {
                        val valStr = header.inlineValue.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                        CoffeeCountries.findCountry(valStr)?.let {
                            if (detectedCountry.isBlank()) detectedCountry = it.canonicalName
                        }
                    }
                    CanonicalField.ORIGIN -> {
                        val valStr = header.inlineValue.ifBlank {
                            val next = lines.getOrNull(i + 1).orEmpty()
                            if (LabelLanguageDictionary.matchLineAsHeader(next) == null) next else ""
                        }
                        if (valStr.isNotBlank()) {
                            if (explicitOriginLineRaw.isBlank()) explicitOriginLineRaw = valStr
                            parseOriginCompositeValue(valStr, isExplicitHeader = true)
                        }
                    }
                    CanonicalField.REGION -> {
                        var valStr = header.inlineValue
                        if (valStr.isBlank() && i + 1 < lines.size) {
                            val next = lines[i + 1].trim()
                            if (LabelLanguageDictionary.matchLineAsHeader(next) == null) {
                                valStr = next
                            }
                        }
                        val cleaned = CoffeeLensTextAndRulesHelper.stripInlineProcessVarietyAltitude(
                            CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(valStr)
                        )
                        if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                            hadExplicitOriginOrRegion = true
                            if (detectedRegion.isBlank()) detectedRegion = cleaned
                        }
                    }
                    else -> Unit
                }
            } else {
                val multi = LabelLanguageDictionary.containsMultipleHeaderKeywords(line)
                if (multi.contains(CanonicalField.REGION) && detectedRegion.isBlank() && i + 1 < lines.size) {
                    val next = lines[i + 1].trim()
                    if (LabelLanguageDictionary.matchLineAsHeader(next) == null) {
                        val candidate = CoffeeLensTextAndRulesHelper.stripInlineProcessVarietyAltitude(
                            CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(next)
                        )
                        if (candidate.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(candidate) == null) {
                            hadExplicitOriginOrRegion = true
                            detectedRegion = candidate
                        }
                    }
                }
            }
        }

        for (line in lines) {
            if (LabelLanguageDictionary.matchLineAsHeader(line) != null) continue
            val m = CoffeeCountries.matchCountryInText(line)
            if (m != null) {
                val (cInfo, alias) = m
                if (detectedCountry.isBlank()) detectedCountry = cInfo.canonicalName
                val remainder = line
                    .replace(Regex("""(?i)\b${Regex.escape(alias)}\b"""), " ")
                    .replace(Regex("""[\s,·|/-]+"""), " ")
                    .trim()
                val remainderWords = remainder.split(" ").filter { it.isNotBlank() }
                if (headlineOriginRaw.isBlank() &&
                    remainderWords.isNotEmpty() &&
                    remainderWords.size <= 3 &&
                    !line.contains(Regex("""\d""")) &&
                    (detectedRoaster.isBlank() || !line.contains(detectedRoaster, ignoreCase = true)) &&
                    LabelLanguageDictionary.translateProcess(remainder).isBlank() &&
                    !LabelLanguageDictionary.containsKnownFlavorWord(remainder)
                ) {
                    headlineOriginRaw = line.trim()
                    if (detectedRegion.isBlank() && CoffeeCountries.isValidCustomPlaceName(remainder)) {
                        detectedRegion = remainder
                        hadExplicitOriginOrRegion = true
                    }
                }
            }
        }

        if (detectedCountry.isBlank()) {
            CoffeeCountries.matchCountryInText(fullText)?.let {
                detectedCountry = it.first.canonicalName
            }
        }

        if (detectedRegion.isBlank()) {
            CoffeeCountries.matchRegionInText(fullText, detectedCountry.ifBlank { null })?.let { (region, country) ->
                detectedRegion = region
                if (detectedCountry.isBlank()) {
                    detectedCountry = country.canonicalName
                }
            }
        }

        if (headlineOriginRaw.isBlank() && detectedCountry.isNotBlank()) {
            for (line in lines) {
                if (LabelLanguageDictionary.matchLineAsHeader(line) != null) continue
                val rm = CoffeeCountries.matchRegionInText(line, detectedCountry)
                if (rm != null &&
                    !line.contains(Regex("""\d""")) &&
                    (detectedRoaster.isBlank() || !line.contains(detectedRoaster, ignoreCase = true)) &&
                    LabelLanguageDictionary.translateProcess(line).isBlank() &&
                    !LabelLanguageDictionary.containsKnownFlavorWord(line)
                ) {
                    val tokens = line.split(Regex("""[,·|/\s]+""")).filter { it.isNotBlank() }
                    if (tokens.size in 1..3 && CoffeeLensNameExtractor.isPlainOriginLine(line, detectedCountry, detectedRegion)) {
                        headlineOriginRaw = line.trim()
                        break
                    }
                }
            }
        }

        val cleanedRawRegion = CoffeeLensTextAndRulesHelper.cleanRegionValue(detectedRegion)
        val (finalCountry, finalZone) = resolveCountryAndRegionAllowingCustom(
            rawCountry = detectedCountry,
            rawRegion = cleanedRawRegion,
            explicitOriginOrRegion = hadExplicitOriginOrRegion,
            detectedRoaster = detectedRoaster,
            detectedProcess = detectedProcess,
            detectedVariety = detectedVariety
        )

        val originSourceForName = explicitOriginLineRaw.ifBlank { headlineOriginRaw }
        val translatedOriginFallback = buildTranslatedOriginName(
            rawOriginText = originSourceForName,
            canonicalCountry = finalCountry,
            canonicalRegion = finalZone
        )

        return OriginDetectionResult(
            country = finalCountry,
            region = finalZone,
            translatedOriginFallback = translatedOriginFallback
        )
    }

    private fun buildTranslatedOriginName(
        rawOriginText: String,
        canonicalCountry: String,
        canonicalRegion: String
    ): String {
        if (rawOriginText.isNotBlank()) {
            val tokens = rawOriginText
                .split(Regex("""[,·|/\s]+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() && !CoffeeDataScanner.isMetersOrAltitude(it) }
            if (tokens.isNotEmpty()) {
                val countryIdx = tokens.indexOfFirst { CoffeeCountries.findCountry(it) != null }
                val countryEnglish = if (countryIdx >= 0) {
                    CoffeeCountries.findCountry(tokens[countryIdx])?.canonicalName ?: canonicalCountry
                } else {
                    canonicalCountry
                }
                val otherTokens = tokens
                    .filterIndexed { idx, _ -> idx != countryIdx }
                    .map { CoffeeCountries.cleanTitleCasePlace(it) }
                    .filter { it.isNotBlank() }

                val joined = buildList {
                    if (countryEnglish.isNotBlank()) add(countryEnglish)
                    addAll(otherTokens)
                }.joinToString(" ")
                if (joined.isNotBlank()) return joined
            }
        }
        return when {
            canonicalRegion.isNotBlank() -> canonicalRegion
            canonicalCountry.isNotBlank() -> canonicalCountry
            else -> ""
        }
    }

    fun pickBetterRegion(primary: String, secondary: String, fallback: String): String {
        return primary.ifBlank { secondary }.ifBlank { fallback }
    }

    fun buildOriginString(country: String, region: String, farm: String, existing: String): String {
        return when {
            country.isNotBlank() && region.isNotBlank() -> "$country · $region"
            country.isNotBlank() && farm.isNotBlank() -> "$country · $farm"
            else -> country.ifBlank { region }.ifBlank { farm }.ifBlank { existing }
        }
    }
}
