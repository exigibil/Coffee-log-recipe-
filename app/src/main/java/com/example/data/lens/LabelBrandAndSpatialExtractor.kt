package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal object LabelBrandAndSpatialExtractor {

    val GENERIC_ROASTER_PHRASES: Set<String> = setOf(
        "coffee roasters",
        "coffee rosters",
        "specialty coffee roasters",
        "specialty coffee rosters",
        "speciality coffee roasters",
        "speciality coffee rosters",
        "coffee roaster",
        "coffee roster",
        "coffeeroasters",
        "coffeerosters",
        "coffe roasters",
        "coffe rosters",
        "roasters",
        "rosters",
        "roaster",
        "roster",
        "roastery",
        "coffee roastery",
        "specialty coffee",
        "speciality coffee",
        "coffee co",
        "coffee company",
        "torrefazione",
        "roesterei",
        "rosterei",
        "tostaduria",
        "torrefaction",
        "prajitorie",
        "prajitorie de cafea"
    )

    private val GENERIC_ROASTER_CORE_WORDS = listOf(
        "roasters", "roaster", "roastery", "rosters", "roster",
        "prajitorie", "torrefazione", "roesterei", "rosterei", "tostaduria"
    )

    private val GENERIC_MODIFIER_WORDS = setOf(
        "coffee", "cafe", "caffe", "specialty", "speciality",
        "artisan", "craft", "micro", "local", "fresh", "co", "company", "de", "the"
    )

    private val KNOWN_BRAND_OCR_TYPOS: Map<String, String> = mapOf(
        "evoquc" to "Evoque",
        "evogue" to "Evoque",
        "evoqe" to "Evoque",
        "evoqve" to "Evoque",
        "cvogue" to "Evoque",
        "cvoque" to "Evoque"
    )

    private val NON_ROASTER_FUZZY_EXCLUSIONS = setOf(
        "roast", "roasts", "roasted", "roasting", "tostato", "tostado", "torrefie", "gerostet"
    )

    fun normalizeKnownBrandOcrTypos(raw: String): String {
        val norm = LabelLanguageDictionary.normalizeHeaderToken(raw)
        if (norm.isBlank()) return raw.trim()
        return KNOWN_BRAND_OCR_TYPOS[norm] ?: raw.trim()
    }

    private fun normalizeGenericRoasterText(raw: String): String {
        return LabelLanguageDictionary.normalizeHeaderToken(raw)
            .replace(Regex("""\bcof\s+fee\b"""), "coffee")
            .replace(Regex("""\bco\s+ffee\b"""), "coffee")
            .replace(Regex("""\bcoff\s+ee\b"""), "coffee")
            .replace(Regex("""\broas\s+ters\b"""), "roasters")
            .replace(Regex("""\bros\s+ters\b"""), "rosters")
            .replace(Regex("""\broast\s+ers\b"""), "roasters")
            .replace(Regex("""\broast\s+er\b"""), "roaster")
            .replace(Regex("""\bros\s+ter\b"""), "roster")
            .replace(Regex("""\broast\s+ery\b"""), "roastery")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun isFuzzyRoasterCoreWord(token: String): Boolean {
        if (token.length < 5) return false
        if (NON_ROASTER_FUZZY_EXCLUSIONS.contains(token)) return false
        val folded = LabelLanguageDictionary.foldOcrConfusions(token)
        if (NON_ROASTER_FUZZY_EXCLUSIONS.contains(folded)) return false
        return GENERIC_ROASTER_CORE_WORDS.any { core ->
            val maxDist = if (core.length >= 7) 2 else 1
            abs(folded.length - core.length) <= maxDist &&
                LabelLanguageDictionary.levenshtein(folded, core) <= maxDist
        }
    }

    fun isGenericRoasterPhrase(raw: String): Boolean {
        val norm = normalizeGenericRoasterText(raw)
        if (norm.isBlank()) return false
        if (GENERIC_ROASTER_PHRASES.contains(norm)) return true
        val collapsed = norm.replace(" ", "")
        if (GENERIC_ROASTER_PHRASES.any { it.replace(" ", "") == collapsed }) return true
        val words = norm.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return false
        return words.any { isFuzzyRoasterCoreWord(it) } &&
            words.all { isFuzzyRoasterCoreWord(it) || GENERIC_MODIFIER_WORDS.contains(it) }
    }

    fun containsGenericRoasterPhrase(raw: String): Boolean {
        val norm = normalizeGenericRoasterText(raw)
        if (norm.isBlank()) return false
        if (isGenericRoasterPhrase(raw)) return true
        if (GENERIC_ROASTER_PHRASES.any { phrase ->
                Regex("""\b${Regex.escape(phrase)}\b""").containsMatchIn(norm)
            }
        ) {
            return true
        }
        val collapsed = norm.replace(" ", "")
        if (collapsed.contains("coffeeroasters") || collapsed.contains("coffeerosters") ||
            collapsed.contains("coffeeroastery")
        ) {
            return true
        }
        val words = norm.split(" ").filter { it.isNotBlank() }
        return words.any { isFuzzyRoasterCoreWord(it) }
    }

    fun stripGenericRoasterSuffix(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (isGenericRoasterPhrase(trimmed)) return ""
        var current = trimmed
            .replace(Regex("""(?i)\bcof\s+fee\b"""), "Coffee")
            .replace(Regex("""(?i)\bco\s+ffee\b"""), "Coffee")
            .replace(Regex("""(?i)\bcoff\s+ee\b"""), "Coffee")
            .replace(Regex("""(?i)\broas\s+ters\b"""), "Roasters")
            .replace(Regex("""(?i)\bros\s+ters\b"""), "Rosters")
        for (phrase in GENERIC_ROASTER_PHRASES.sortedByDescending { it.length }) {
            val suffixRegex = Regex("""(?i)\s+${Regex.escape(phrase)}\.?$""")
            val prefixRegex = Regex("""(?i)^${Regex.escape(phrase)}\s+""")
            current = current.replace(suffixRegex, "").replace(prefixRegex, "").trim()
        }
        val tokens = current.split(Regex("""\s+""")).filter { it.isNotBlank() }.toMutableList()
        while (tokens.size >= 2 && (isFuzzyRoasterCoreWord(LabelLanguageDictionary.normalizeHeaderToken(tokens.last())) ||
                (GENERIC_MODIFIER_WORDS.contains(LabelLanguageDictionary.normalizeHeaderToken(tokens.last())) &&
                    isFuzzyRoasterCoreWord(LabelLanguageDictionary.normalizeHeaderToken(tokens.getOrNull(tokens.size - 2).orEmpty()))))
        ) {
            tokens.removeAt(tokens.lastIndex)
        }
        if (tokens.isNotEmpty() && isFuzzyRoasterCoreWord(LabelLanguageDictionary.normalizeHeaderToken(tokens.last()))) {
            tokens.removeAt(tokens.lastIndex)
        }
        return tokens.joinToString(" ").trim()
    }

    fun titleCaseBrand(raw: String): String {
        val corrected = normalizeKnownBrandOcrTypos(raw)
        if (KNOWN_BRAND_OCR_TYPOS.containsKey(LabelLanguageDictionary.normalizeHeaderToken(raw))) {
            return corrected
        }
        return corrected.trim()
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.length <= 2 && word.all { it.isUpperCase() }) word
                else word.lowercase().replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase() else c.toString() }
            }
    }

    fun extractBrandAdjacentToGenericRoaster(lines: List<OcrLineBox>): String {
        if (lines.isEmpty()) return ""

        val genericBoxes = lines.filter { box ->
            val hdrField = LabelLanguageDictionary.matchLineAsHeader(box.text)?.field
            (hdrField == null || hdrField == CanonicalField.ROASTER) &&
                containsGenericRoasterPhrase(box.text)
        }
        if (genericBoxes.isEmpty()) return ""

        for (gBox in genericBoxes) {
            val stripped = stripGenericRoasterSuffix(gBox.text)
            if (isPlausibleBrandCandidate(stripped)) {
                return titleCaseBrand(stripped)
            }
        }

        var bestCandidate = ""
        var bestDistance = Float.MAX_VALUE

        for (gBox in genericBoxes) {
            val refScale = max(gBox.width, gBox.height).toFloat().coerceAtLeast(24f)
            val maxReach = refScale * 2.4f

            for (cand in lines) {
                if (cand === gBox) continue
                val text = cand.text.trim()
                if (!isPlausibleBrandCandidate(text)) continue

                val dx = max(0, max(cand.left - gBox.right, gBox.left - cand.right)).toFloat()
                val dy = max(0, max(cand.top - gBox.bottom, gBox.top - cand.bottom)).toFloat()
                val edgeDist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (edgeDist > maxReach) continue

                val angleDiff = abs(cand.angle - gBox.angle).let { diff ->
                    val mod = diff % 360f
                    if (mod > 180f) 360f - mod else mod
                }
                val sameAxisOrientation = (cand.height > cand.width) == (gBox.height > gBox.width)
                val orientationPenalty = when {
                    angleDiff <= 20f || sameAxisOrientation -> 0f
                    else -> refScale * 0.65f
                }

                val weightedScore = edgeDist + orientationPenalty
                if (weightedScore < bestDistance) {
                    bestDistance = weightedScore
                    bestCandidate = text
                }
            }
        }

        return if (bestCandidate.isNotBlank()) titleCaseBrand(bestCandidate) else ""
    }

    fun isPlausibleBrandCandidate(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length !in 2..32) return false
        if (isGenericRoasterPhrase(trimmed)) return false
        val norm = LabelLanguageDictionary.normalizeHeaderToken(trimmed)
        if (norm.isBlank()) return false
        if (norm.contains("http") || norm.contains("www.") || norm.contains("@")) return false
        if (norm.contains("100 arabica") || norm == "arabica" || norm == "explore") return false
        if (norm.contains("scor sca") || norm.startsWith("sca ")) return false
        if (LabelLanguageDictionary.matchHeaderPhrase(trimmed) != null ||
            LabelLanguageDictionary.matchLineAsHeader(trimmed) != null
        ) return false
        if (CoffeeCountries.findCountry(trimmed) != null) return false
        if (LabelLanguageDictionary.translateProcess(trimmed).isNotBlank()) return false
        if (LabelLanguageDictionary.translateRoast(trimmed).isNotBlank()) return false
        if (LabelLanguageDictionary.translateRoastLevel(trimmed).isNotBlank()) return false
        if (LabelLanguageDictionary.containsKnownFlavorWord(trimmed)) return false
        val letters = trimmed.count { it.isLetter() }
        val digits = trimmed.count { it.isDigit() }
        if (letters < 2 || digits > letters) return false
        val words = norm.split(" ").filter { it.isNotBlank() }
        if (words.size > 4) return false
        return true
    }

    fun extractFieldsFromSpatialBlocks(lines: List<OcrLineBox>): Map<CanonicalField, String> {
        if (lines.isEmpty()) return emptyMap()

        val expandedLines = mutableListOf<OcrLineBox>()
        for (box in lines) {
            val cleaned = box.text.trim()
            if (cleaned.isNotEmpty()) {
                expandedLines.add(box.copy(text = cleaned))
            }
        }

        val sorted = expandedLines.sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })

        data class DetectedHeader(
            val index: Int,
            val box: OcrLineBox,
            val field: CanonicalField,
            val inlineValue: String
        )

        val headers = mutableListOf<DetectedHeader>()
        val headerIndices = mutableSetOf<Int>()

        for (idx in sorted.indices) {
            val box = sorted[idx]
            val split = LabelLanguageDictionary.matchLineAsHeader(box.text)
            if (split != null) {
                headers.add(DetectedHeader(idx, box, split.field, split.inlineValue))
                headerIndices.add(idx)
            }
        }

        val extracted = linkedMapOf<CanonicalField, String>()
        val usedValueIndices = mutableSetOf<Int>()

        for (h in headers) {
            if (h.inlineValue.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(h.inlineValue) == null) {
                extracted.putIfAbsent(h.field, h.inlineValue)
                usedValueIndices.add(h.index)
            }
        }

        for (h in headers) {
            if (extracted.containsKey(h.field)) continue

            val hb = h.box
            val rowToleranceY = max(hb.height * 0.75f, 18f)

            val besideCandidates = sorted.withIndex().filter { (idx, cand) ->
                idx != h.index &&
                    !headerIndices.contains(idx) &&
                    !usedValueIndices.contains(idx) &&
                    abs(cand.centerY - hb.centerY) <= rowToleranceY &&
                    cand.left >= hb.right - 8 &&
                    headers.none { other ->
                        other.index != h.index &&
                            abs(other.box.centerY - hb.centerY) <= rowToleranceY &&
                            other.box.left > hb.right &&
                            other.box.left < cand.left
                    }
            }.sortedBy { (_, cand) -> cand.left - hb.right }

            val xPadding = max(hb.width * 0.45f, 36f)
            val colLeft = hb.left - xPadding
            val colRight = hb.right + xPadding

            val nextHeaderTopInCol = headers
                .filter { other ->
                    other.index != h.index &&
                        other.box.top > hb.top + hb.height * 0.4f &&
                        min(other.box.right, colRight.toInt()) > max(other.box.left, colLeft.toInt())
                }
                .minOfOrNull { it.box.top } ?: Int.MAX_VALUE

            val belowCandidates = sorted.withIndex().filter { (idx, cand) ->
                idx != h.index &&
                    !headerIndices.contains(idx) &&
                    !usedValueIndices.contains(idx) &&
                    cand.top >= hb.top + (hb.height * 0.35f) &&
                    cand.top < nextHeaderTopInCol &&
                    cand.top <= hb.bottom + max(hb.height * 3.8f, 130f) &&
                    cand.right >= colLeft &&
                    cand.left <= colRight
            }.sortedBy { (_, cand) ->
                val dy = (cand.top - hb.bottom).coerceAtLeast(0).toFloat()
                val dx = abs(cand.centerX - hb.centerX)
                dy + dx * 0.35f
            }

            val bestBeside = besideCandidates.firstOrNull()
            val bestBelow = belowCandidates.firstOrNull()

            val chosen = when {
                bestBeside != null && bestBelow != null -> {
                    val besideGap = bestBeside.value.left - hb.right
                    val belowGap = (bestBelow.value.top - hb.bottom).coerceAtLeast(0)
                    if (besideGap <= max(hb.height * 3.0f, 80f) && besideGap <= belowGap * 1.5f) {
                        bestBeside
                    } else {
                        bestBelow
                    }
                }
                bestBelow != null -> bestBelow
                bestBeside != null -> bestBeside
                else -> null
            }

            if (chosen != null) {
                extracted[h.field] = chosen.value.text.trim()
                usedValueIndices.add(chosen.index)
            }
        }

        return extracted
    }

    fun scoreRecognizedPage(
        page: OcrScanPage,
        allHeaderTermsSorted: List<Pair<String, CanonicalField>>,
        processEntriesSorted: List<Pair<String, String>>
    ): Double {
        if (page.text.isBlank()) return -1000.0

        var score = 0.0

        if (page.lines.isNotEmpty()) {
            var horizontalLines = 0
            var verticalLines = 0
            var avgAbsAngle = 0.0
            for (line in page.lines) {
                if (line.text.length >= 3) {
                    if (line.width >= line.height) horizontalLines++ else verticalLines++
                    avgAbsAngle += abs(line.angle)
                }
            }
            val counted = horizontalLines + verticalLines
            if (counted > 0) {
                score += (horizontalLines - verticalLines) * 18.0
                val meanAngle = avgAbsAngle / counted
                if (meanAngle <= 15.0) score += 20.0
                else if (meanAngle >= 35.0) score -= 40.0
            }
            val spatialFields = extractFieldsFromSpatialBlocks(page.lines)
            score += spatialFields.size * 22.0
        }

        val norm = LabelLanguageDictionary.normalizeHeaderToken(page.text)
        val tokens = norm.split(" ").filter { it.length >= 2 }
        score += tokens.size.coerceAtMost(80) * 0.6

        for ((term, _) in allHeaderTermsSorted) {
            if (term.length >= 4 && Regex("""\b${Regex.escape(term)}\b""").containsMatchIn(norm)) {
                score += 8.0
            }
        }

        if (CoffeeCountries.matchCountryInText(page.text) != null) score += 20.0
        if (CoffeeCountries.matchRegionInText(page.text) != null) score += 16.0

        for ((proc, _) in processEntriesSorted) {
            if (proc.length >= 5 && Regex("""\b${Regex.escape(proc)}\b""").containsMatchIn(norm)) {
                score += 10.0
                break
            }
        }

        if (Regex("""\d{2}[.,]\d\s*[/⁄\-|]\s*\d""").containsMatchIn(page.text) ||
            Regex("""(?i)\b\d{2}\s*(?:ml|sec|s)\b""").containsMatchIn(page.text) ||
            Regex("""\b1[7-9](?:[.,]\d)?\b.*\b(?:3[5-9]|40)\b""").containsMatchIn(page.text.replace("\n", " "))
        ) {
            score += 14.0
        }

        return score
    }
}
