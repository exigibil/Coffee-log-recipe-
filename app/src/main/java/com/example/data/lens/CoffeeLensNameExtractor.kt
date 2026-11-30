package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import com.example.util.SearchUtils
import kotlin.math.abs

internal object CoffeeLensNameExtractor {

    private val NON_NAME_EXCLUSION_PHRASES = setOf(
        "explore", "single origin", "cafea de specialitate", "specialty coffee", "speciality coffee",
        "filter roast", "espresso roast", "aciditate", "acidity", "perioada de odihna",
        "termen de valabilitate", "scor sca", "sca",
        "whole bean", "boabe", "boabe 250gr", "250gr", "500gr", "1000gr",
        "100 arabica", "arabica", "coffee roasters", "coffee rosters", "cof fee roasters",
        "roasters", "rosters", "roaster", "roster",
        "roastery", "coffee roastery", "coffee co", "coffee company", "net weight", "greutate neta", "cantitate neta",
        "roasting profile", "profil prajire", "profil de prajire", "tasting notes",
        "filter", "espresso", "moka", "moka pot", "ibrik", "ibric", "omni",
        "medium roast", "light roast", "dark roast", "medium", "light", "dark", "medie", "mediu",
        "roasted coffee", "cafea prajita", "cafea proaspat prajita", "freshly roasted"
    )

    fun detectCoffeeName(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>,
        detectedRoaster: String,
        allRoasterCandidates: List<String>,
        detectedCountry: String,
        detectedRegion: String,
        detectedFarm: String,
        detectedNotes: String,
        detectedProcess: String,
        detectedVariety: String,
        printedOriginFallback: String
    ): String {
        spatialFields[CanonicalField.NAME]?.let { n ->
            if (n.isNotBlank() &&
                !isExcludedAsName(n, detectedRoaster, allRoasterCandidates, detectedCountry, detectedRegion)
            ) {
                return n
            }
        }

        val normNotes = SearchUtils.normalize(detectedNotes)
        val candidates = lines.filter { line ->
            val cleaned = line.trim()
            val norm = SearchUtils.normalize(cleaned)

            val standaloneNumberCount = Regex("""\b\d+(?:[.,]\d+)?\b""").findAll(cleaned).count()
            val isRecipeSlash = cleaned.contains(Regex("""\d+(?:\.\d+)?\s*/""")) ||
                cleaned.contains(Regex("""/\s*\d+""")) ||
                (cleaned.contains('/') && cleaned.contains(Regex("""\d"""))) ||
                cleaned.contains(Regex("""\d+\s*(?:sec|seconds|s\b|g\b|ml\b)""")) ||
                standaloneNumberCount >= 3 ||
                isRecipeMashupOrExploreJunk(cleaned) ||
                cleaned.matches(Regex("""^[\d\s.,/|\-–:;lI!]+$"""))

            val isTechOrPackage = norm.contains("1000g") || norm.contains("250g") || norm.contains("500g") ||
                norm.contains("1000 g") || norm.contains("250 g") || norm.contains("500 g") ||
                norm.contains("250gr") || norm.contains("500gr") || norm.contains("1000gr") ||
                norm.contains("1000ge") || norm.contains("1 kg") || norm.contains("cantitate") ||
                norm.contains("boabe") || norm.contains("whole bean") ||
                norm.contains("single origin") || norm.contains("cafea de specialitate") ||
                norm.contains("aciditate") || norm.contains("acidity") ||
                norm.contains("luni") || norm.contains("zile") || norm.contains("odihna") ||
                norm.contains("cafeo") || norm.contains("dorobantilor") || norm.contains("timisoara") ||
                norm.contains("telefon") || norm.contains("prajita") || norm.contains("prajirii") ||
                norm.contains("roast date") || norm.contains("roasted") ||
                norm.contains("ambalat") ||
                norm.contains("distribuita") || norm.contains("termen") || norm.contains("valabilitate") ||
                norm.contains("recomandam") || norm.contains("roasted by") ||
                norm.contains("www.") || norm.contains("http") ||
                norm.contains("scor sca") || norm.startsWith("sca ") ||
                norm.contains("arabica") ||
                cleaned.matches(Regex(""".*\d{1,2}[./-]\d{1,2}[./-]\d{2,4}.*""")) ||
                cleaned.matches(Regex(""".*\d{4}[./-]\d{1,2}[./-]\d{1,2}.*""")) ||
                cleaned.matches(Regex(""".*\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|[o0]ct|n[o0]v|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|[o0]kt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?\s+\d{2,4}.*""", RegexOption.IGNORE_CASE)) ||
                cleaned.matches(Regex(""".*\d{3,}\s*m\b.*""")) ||
                cleaned.matches(Regex(""".*\d{6,}.*"""))

            val isProcessLine = detectedProcess.isNotBlank() && norm == SearchUtils.normalize(detectedProcess)
            val isVarietyLine = detectedVariety.isNotBlank() && norm == SearchUtils.normalize(detectedVariety)
            val isExactProcessWord = LabelLanguageDictionary.translateProcess(cleaned).isNotBlank() &&
                norm.split(" ").size <= 2
            val isCompositeOriginProcess = (detectedRegion.isNotBlank() || detectedCountry.isNotBlank()) &&
                LabelLanguageDictionary.translateProcess(cleaned.split(Regex("""[\s,·/|]+""")).lastOrNull().orEmpty()).isNotBlank() &&
                ((detectedRegion.isNotBlank() && norm.contains(SearchUtils.normalize(detectedRegion))) ||
                    (detectedCountry.isNotBlank() && norm.contains(SearchUtils.normalize(detectedCountry))))
            val isExactRoastOrLevelWord = LabelLanguageDictionary.translateRoast(cleaned).isNotBlank() ||
                LabelLanguageDictionary.translateRoastLevel(cleaned).isNotBlank()

            cleaned.length in 3..55 &&
                !isRecipeSlash &&
                !isTechOrPackage &&
                !isProcessLine &&
                !isVarietyLine &&
                !isExactProcessWord &&
                !isCompositeOriginProcess &&
                !isExactRoastOrLevelWord &&
                LabelLanguageDictionary.matchLineAsHeader(cleaned) == null &&
                LabelLanguageDictionary.containsMultipleHeaderKeywords(cleaned).isEmpty() &&
                !isExcludedAsName(cleaned, detectedRoaster, allRoasterCandidates, detectedCountry, detectedRegion) &&
                CoffeeCountries.findCountry(cleaned) == null &&
                !norm.equals(SearchUtils.normalize(detectedFarm), ignoreCase = true) &&
                !norm.equals(normNotes, ignoreCase = true) &&
                !(normNotes.isNotBlank() && norm.contains(normNotes)) &&
                !(normNotes.isNotBlank() && SearchUtils.normalize(LabelLanguageDictionary.translateNotesToEnglish(cleaned)).let { eng ->
                    eng.length >= 3 && normNotes.contains(eng)
                }) &&
                !CoffeeLensBeanAttributesExtractor.containsMultipleSensoryNotes(cleaned)
        }

        if (candidates.isNotEmpty()) {
            val first = candidates[0]
            val firstWords = first.split(" ")
            if (candidates.size > 1 &&
                firstWords.size <= 2 &&
                !first.lowercase().contains("bourbon") &&
                !first.lowercase().contains("geisha") &&
                !first.lowercase().contains("gesha") &&
                candidates[1].split(" ").size <= 2 &&
                (candidates[1].lowercase().contains("bourbon") ||
                    candidates[1].lowercase().contains("geisha") ||
                    candidates[1].lowercase().contains("gesha") ||
                    candidates[1].lowercase().contains("caturra") ||
                    candidates[1].lowercase().contains("catuai"))
            ) {
                return "$first ${candidates[1]}"
            }
            return first
        }

        return printedOriginFallback.ifBlank { detectedRegion }
    }

    fun isRecipeMashupOrExploreJunk(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return false
        val norm = SearchUtils.normalize(trimmed)
        val tokens = norm.split(" ").filter { it.isNotBlank() }
        if (tokens.contains("explore") && (trimmed.contains('/') || trimmed.contains(Regex("""\d""")) || tokens.size <= 2)) {
            return true
        }
        if (norm == "explore") return true
        if (trimmed.contains('/') && trimmed.contains(Regex("""\d"""))) return true
        if (Regex("""\d+\p{L}+|\p{L}+\d+""").findAll(trimmed).count() >= 2) return true
        return false
    }

    private fun isExcludedAsName(
        text: String,
        detectedRoaster: String,
        allRoasterCandidates: List<String>,
        detectedCountry: String,
        detectedRegion: String
    ): Boolean {
        if (isRecipeMashupOrExploreJunk(text)) return true
        val norm = LabelLanguageDictionary.normalizeHeaderToken(text)
        val nonUnitWords = Regex("""\p{L}{2,}""").findAll(text)
            .map { it.value.lowercase() }
            .filterNot { it in setOf("ml", "gr", "sec", "min", "deg", "kg") }
            .toList()
        if (nonUnitWords.isEmpty()) return true
        if (Regex("""\b\d+(?:[.,]\d+)?\b""").findAll(text).count() >= 3 && nonUnitWords.size <= 1) return true
        if (NON_NAME_EXCLUSION_PHRASES.contains(norm)) return true
        if (LabelLanguageDictionary.containsGenericRoasterPhrase(text)) return true
        if (norm.contains("100 arabica") || norm == "arabica") return true
        if (norm.contains("scor sca") || norm.startsWith("sca ")) return true
        if (norm.contains("www.") || norm.contains("http") ||
            Regex("""[a-z0-9-]+\.(?:coffee|ro|com|co\.uk|eu|org|io|net)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
        ) {
            return true
        }
        if (detectedRoaster.isNotBlank()) {
            val normRoaster = SearchUtils.normalize(detectedRoaster)
            val normTypoFixed = SearchUtils.normalize(LabelLanguageDictionary.normalizeKnownBrandOcrTypos(text))
            if (normRoaster == norm || normRoaster == normTypoFixed) return true
            if (normRoaster.length >= 4 && !norm.contains(" ") &&
                abs(norm.length - normRoaster.length) <= 1 &&
                CoffeeLensTextAndRulesHelper.editDistance(norm, normRoaster) <= 2
            ) {
                return true
            }
        }
        if (allRoasterCandidates.any {
                !LabelLanguageDictionary.isGenericRoasterPhrase(it) &&
                    it.length >= 3 &&
                    Regex("""\b${Regex.escape(SearchUtils.normalize(it))}\b""").containsMatchIn(norm)
            }
        ) {
            return true
        }
        if (isPlainOriginLine(text, detectedCountry, detectedRegion)) return true
        return false
    }

    fun isPlainOriginLine(
        text: String,
        detectedCountry: String,
        detectedRegion: String
    ): Boolean {
        val tokens = text.split(Regex("""[,·|/\s]+"""))
            .map { SearchUtils.normalize(it) }
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false

        if (tokens.size == 1) {
            val tok = tokens[0]
            if (CoffeeCountries.findCountry(tok) != null) return true
            if (detectedRegion.isNotBlank() && SearchUtils.normalize(detectedRegion) == tok) return true
            if (detectedCountry.isNotBlank()) {
                val regions = CoffeeCountries.regionsForCountry(detectedCountry)
                val matchesCanonical = regions.any { SearchUtils.normalize(it.canonicalName) == tok }
                if (matchesCanonical) return true
                val activeReg = regions.firstOrNull { SearchUtils.normalize(it.canonicalName) == SearchUtils.normalize(detectedRegion) }
                if (activeReg != null && activeReg.aliases.any {
                        SearchUtils.normalize(it) == tok &&
                            CoffeeLensTextAndRulesHelper.editDistance(tok, SearchUtils.normalize(activeReg.canonicalName)) <= 2
                    }
                ) {
                    return true
                }
            }
            return false
        }

        val regionTokens = buildSet {
            if (detectedRegion.isNotBlank()) {
                add(SearchUtils.normalize(detectedRegion))
                detectedRegion.split(Regex("""[,·|/\s]+""")).forEach { add(SearchUtils.normalize(it)) }
            }
            if (detectedCountry.isNotBlank()) {
                CoffeeCountries.regionsForCountry(detectedCountry).forEach { info ->
                    info.allNames().forEach { name ->
                        add(SearchUtils.normalize(name))
                        name.split(" ").forEach { add(SearchUtils.normalize(it)) }
                    }
                }
            }
        }.filter { it.isNotBlank() }.toSet()

        return tokens.all { tok ->
            CoffeeCountries.findCountry(tok) != null || regionTokens.contains(tok)
        }
    }

    fun pickBetterName(
        first: String,
        second: String,
        combined: String,
        country: String,
        zone: String
    ): String {
        val isFirstGenericOrigin = first.isBlank() ||
            first.equals(country, ignoreCase = true) ||
            first.equals(zone, ignoreCase = true) ||
            isPlainOriginLine(first, country, zone)
        if (isFirstGenericOrigin) {
            if (second.isNotBlank() && !isPlainOriginLine(second, country, zone)) return second
            if (combined.isNotBlank()) return combined
            return first.ifBlank { second }
        }
        return first
    }
}
