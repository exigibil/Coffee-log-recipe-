package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.SearchUtils
import kotlin.math.abs

internal object CoffeeLensRoasterExtractor {

    val KNOWN_ROASTERS = listOf(
        "Morra Origini", "Morra", "Dropshoot", "Guido", "Mabo", "MaiMu",
        "Corretto", "Manhattan", "Nomonym", "Sloane", "Olivo Coffee Culture", "Pressco",
        "Arusha", "Suno", "Kintsu", "Maison du caffee", "Meron", "Merom", "Evoque"
    )

    private val GENERIC_DOMAIN_HOSTS = setOf(
        "google", "instagram", "facebook", "fb", "youtube", "youtu", "tiktok", "twitter",
        "x", "linktr", "bit", "qrco", "qr", "tinyurl", "cafeo"
    )

    private fun matchKnownRoaster(candidate: String, allRoasterCandidates: List<String>): String {
        val normCand = SearchUtils.normalize(candidate)
        if (normCand.isBlank()) return ""
        return allRoasterCandidates.firstOrNull {
            SearchUtils.normalize(it) == normCand
        } ?: ""
    }

    private fun finalizeRoasterCandidate(raw: String, allRoasterCandidates: List<String>): String {
        val stripped = LabelLanguageDictionary.stripGenericRoasterSuffix(raw)
        if (stripped.isBlank() || LabelLanguageDictionary.isGenericRoasterPhrase(stripped)) return ""
        val known = matchKnownRoaster(stripped, allRoasterCandidates)
        if (known.isNotBlank()) return known
        return LabelLanguageDictionary.titleCaseBrand(stripped)
    }

    fun detectRoaster(
        fullText: String,
        lines: List<String>,
        pageLines: List<OcrLineBox>,
        spatialFields: Map<CanonicalField, String>,
        allRoasterCandidates: List<String>
    ): String {
        val normFull = SearchUtils.normalize(fullText)
        val domainBrand = extractRoasterFromDomain(fullText)

        fun reconcileWithDomain(cand: String): String {
            if (cand.isBlank()) return ""
            val typoFixed = LabelLanguageDictionary.normalizeKnownBrandOcrTypos(cand)
            if (domainBrand.isNotBlank()) {
                val nCand = SearchUtils.normalize(typoFixed)
                val nDom = SearchUtils.normalize(domainBrand)
                if (nCand != nDom && abs(nCand.length - nDom.length) <= 2 &&
                    CoffeeLensTextAndRulesHelper.editDistance(nCand, nDom) <= 2
                ) {
                    return matchKnownRoaster(domainBrand, allRoasterCandidates).ifBlank { domainBrand }
                }
            }
            return typoFixed
        }

        spatialFields[CanonicalField.ROASTER]?.trim()?.let { r ->
            if (r.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(r) == null) {
                val finalized = reconcileWithDomain(finalizeRoasterCandidate(r, allRoasterCandidates))
                if (finalized.isNotBlank()) return finalized
            }
        }

        for (i in lines.indices) {
            val header = LabelLanguageDictionary.matchLineAsHeader(lines[i])
            if (header?.field == CanonicalField.ROASTER) {
                val value = header.inlineValue.ifBlank { lines.getOrNull(i + 1)?.trim().orEmpty() }
                if (value.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(value) == null) {
                    val finalized = reconcileWithDomain(finalizeRoasterCandidate(value, allRoasterCandidates))
                    if (finalized.isNotBlank()) return finalized
                }
            }
        }

        val spatialBrand = LabelLanguageDictionary.extractBrandAdjacentToGenericRoaster(pageLines)
        if (spatialBrand.isNotBlank()) {
            val finalized = reconcileWithDomain(finalizeRoasterCandidate(spatialBrand, allRoasterCandidates))
            if (finalized.isNotBlank()) return finalized
        }

        val morraRegex = Regex("""(?i)\bmorra(?:\s*origin[i8l1]?)?\b""")
        if (morraRegex.containsMatchIn(fullText) ||
            CoffeeLensTextAndRulesHelper.containsWord(fullText, "cafeo.ro") ||
            CoffeeLensTextAndRulesHelper.containsWord(fullText, "cafeo direct") ||
            fullText.contains("celebrating good taste", ignoreCase = true)
        ) {
            return "Morra Origini"
        }
        if (CoffeeLensTextAndRulesHelper.containsWord(fullText, "maimu") ||
            CoffeeLensTextAndRulesHelper.containsWord(fullText, "mai mu")
        ) {
            return "MaiMu"
        }
        if (CoffeeLensTextAndRulesHelper.containsWord(fullText, "meron") ||
            CoffeeLensTextAndRulesHelper.containsWord(fullText, "merom")
        ) {
            return allRoasterCandidates.find { it.equals("Meron", ignoreCase = true) } ?: "Meron"
        }
        if (CoffeeLensTextAndRulesHelper.containsWord(fullText, "guido") ||
            (normFull.contains("recomandam folosirea in primele doua luni de la prajire") &&
                allRoasterCandidates.any { it.equals("Guido", ignoreCase = true) })
        ) {
            return allRoasterCandidates.find { it.equals("Guido", ignoreCase = true) } ?: "Guido"
        }
        if (CoffeeLensTextAndRulesHelper.containsWord(fullText, "first drop") ||
            CoffeeLensTextAndRulesHelper.containsWord(fullText, "dropshoot")
        ) {
            return allRoasterCandidates.find { it.equals("Dropshoot", ignoreCase = true) } ?: "Dropshoot"
        }
        if (CoffeeLensTextAndRulesHelper.containsWord(fullText, "mabo") ||
            CoffeeLensTextAndRulesHelper.containsWord(fullText, "bogdan georgescu")
        ) {
            return allRoasterCandidates.find { it.equals("Mabo", ignoreCase = true) } ?: "Mabo"
        }

        val nonAttributeLines = lines.filter { line ->
            val hdr = LabelLanguageDictionary.matchLineAsHeader(line)
            hdr == null || hdr.field == CanonicalField.ROASTER
        }
        val roasterEligibleNorm = SearchUtils.normalize(nonAttributeLines.joinToString(" "))
        for (candidate in allRoasterCandidates.sortedByDescending { it.length }) {
            val normCandidate = SearchUtils.normalize(candidate)
            if (normCandidate.length >= 2 && !LabelLanguageDictionary.isGenericRoasterPhrase(candidate)) {
                val pattern = Regex("""\b${Regex.escape(normCandidate)}\b""")
                val isVarietyOrPlaceCollision =
                    CoffeeCountries.findCountry(candidate) != null ||
                        CoffeeCountries.matchRegionInText(candidate) != null ||
                        CoffeeVarietyManager.standardizeVariety(candidate, null)
                            .equals(candidate, ignoreCase = true)
                val matchedOnDedicatedOrRoasterLine = if (isVarietyOrPlaceCollision) {
                    nonAttributeLines.any { line ->
                        val normLine = SearchUtils.normalize(line)
                        normLine == normCandidate ||
                            (pattern.containsMatchIn(normLine) &&
                                LabelLanguageDictionary.containsGenericRoasterPhrase(line))
                    }
                } else {
                    pattern.containsMatchIn(roasterEligibleNorm)
                }
                if (matchedOnDedicatedOrRoasterLine) {
                    return candidate
                }
            }
        }

        for (idx in lines.indices) {
            val line = lines[idx]
            val norm = LabelLanguageDictionary.normalizeHeaderToken(line)
            val containsGeneric = LabelLanguageDictionary.containsGenericRoasterPhrase(line)
            if (!containsGeneric) continue
            if (norm.contains("100 arabica")) continue

            val inlineBrand = LabelLanguageDictionary.stripGenericRoasterSuffix(line)
            if (LabelLanguageDictionary.isPlausibleBrandCandidate(inlineBrand)) {
                val finalized = reconcileWithDomain(finalizeRoasterCandidate(inlineBrand, allRoasterCandidates))
                if (finalized.isNotBlank()) return finalized
            }

            if (LabelLanguageDictionary.isGenericRoasterPhrase(line)) {
                val prev = lines.getOrNull(idx - 1)?.trim().orEmpty()
                if (LabelLanguageDictionary.isPlausibleBrandCandidate(prev)) {
                    val finalized = reconcileWithDomain(finalizeRoasterCandidate(prev, allRoasterCandidates))
                    if (finalized.isNotBlank()) return finalized
                }
                val next = lines.getOrNull(idx + 1)?.trim().orEmpty()
                if (LabelLanguageDictionary.isPlausibleBrandCandidate(next)) {
                    val finalized = reconcileWithDomain(finalizeRoasterCandidate(next, allRoasterCandidates))
                    if (finalized.isNotBlank()) return finalized
                }
            }
        }

        if (domainBrand.isNotBlank()) {
            val finalized = finalizeRoasterCandidate(domainBrand, allRoasterCandidates)
            if (finalized.isNotBlank()) return finalized
        }

        return ""
    }

    private fun extractRoasterFromDomain(fullText: String): String {
        val domainRegex = Regex("""(?i)\b(?:https?://)?(?:www\.)?([a-z0-9-]{2,28})\.(?:coffee|ro|com|co\.uk|eu|org|io|net|de|fr|it|es)\b""")
        for (m in domainRegex.findAll(fullText)) {
            val sld = m.groupValues[1].lowercase()
            if (GENERIC_DOMAIN_HOSTS.contains(sld)) continue
            val clean = sld.replace("-", " ").trim()
            if (LabelLanguageDictionary.isPlausibleBrandCandidate(clean)) {
                return LabelLanguageDictionary.titleCaseBrand(clean)
            }
        }
        return ""
    }

    fun verifyGeminiRoasterAgainstRawText(
        geminiRoaster: String,
        ocrRoaster: String,
        rawText: String
    ): String {
        val candidate = geminiRoaster.trim()
        if (candidate.isBlank()) return ""
        if (ocrRoaster.isNotBlank()) {
            return candidate
        }
        if (rawText.isBlank()) return candidate

        val normCandidate = SearchUtils.normalize(candidate)
        if (normCandidate.isBlank()) return ""
        val normRaw = SearchUtils.normalize(rawText)

        val domainBrand = extractRoasterFromDomain(rawText)
        if (domainBrand.isNotBlank()) {
            val nDom = SearchUtils.normalize(domainBrand)
            if (nDom == normCandidate || CoffeeLensTextAndRulesHelper.editDistance(nDom, normCandidate) <= 2) {
                return candidate
            }
        }
        if (candidate.equals("Morra Origini", ignoreCase = true) &&
            (normRaw.contains("cafeo") || normRaw.contains("morra"))
        ) {
            return candidate
        }

        val candidateTokens = normCandidate.split(" ").filter { it.length >= 3 }
        if (candidateTokens.isEmpty()) return ""
        val rawTokens = normRaw.split(" ").filter { it.length >= 3 }

        val supportedByRawText = candidateTokens.all { tok ->
            if (Regex("""\b${Regex.escape(tok)}\b""").containsMatchIn(normRaw)) {
                true
            } else if (tok.length >= 5) {
                rawTokens.any { rt ->
                    abs(rt.length - tok.length) <= 1 &&
                        rt.take(2) == tok.take(2) &&
                        CoffeeLensTextAndRulesHelper.editDistance(rt, tok) <= 1
                }
            } else {
                false
            }
        }
        return if (supportedByRawText) candidate else ""
    }
}
