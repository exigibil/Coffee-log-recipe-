package com.example.data.lens

import com.example.data.CatalogResourceLoader
import com.example.data.CatalogResourceLoader.mapObjects
import com.example.data.CatalogResourceLoader.toStringList
import com.example.data.CatalogResourceLoader.toStringMap
import com.example.util.SearchUtils
import kotlin.math.abs
import kotlin.math.min

/**
 * Data-driven multi-language coffee bag label dictionary supporting EN, RO, IT, ES, FR, DE, PT.
 * Add support for another language simply by appending one [LanguagePack] entry to [LANGUAGE_PACKS].
 */
object LabelLanguageDictionary {

    val LANGUAGE_PACKS: List<LanguagePack> by lazy {
        CatalogResourceLoader.loadJsonArray("label_language_packs.json").mapObjects { packObj ->
            val headersObj = packObj.getJSONObject("headers")
            val headers = linkedMapOf<CanonicalField, List<String>>()
            val keys = headersObj.keys()
            while (keys.hasNext()) {
                val fieldKey = keys.next()
                headers[CanonicalField.valueOf(fieldKey)] = headersObj.getJSONArray(fieldKey).toStringList()
            }
            LanguagePack(
                code = packObj.optString("code"),
                name = packObj.optString("name"),
                headers = headers,
                processTranslations = packObj.optJSONObject("process").toStringMap(),
                roastTranslations = packObj.optJSONObject("roast").toStringMap(),
                flavorTranslations = packObj.optJSONObject("flavor").toStringMap(),
                varietyTranslations = packObj.optJSONObject("variety").toStringMap(),
                recipeUnits = packObj.optJSONObject("units").toStringMap()
            )
        }
    }

    private val headerTermToField: Map<String, CanonicalField> by lazy {
        val map = linkedMapOf<String, CanonicalField>()
        for (pack in LANGUAGE_PACKS) {
            for ((field, terms) in pack.headers) {
                for (term in terms) {
                    val norm = normalizeHeaderToken(term)
                    if (norm.isNotEmpty() && !map.containsKey(norm)) {
                        map[norm] = field
                    }
                }
            }
        }
        map
    }

    private val allHeaderTermsSorted: List<Pair<String, CanonicalField>> by lazy {
        headerTermToField.entries
            .map { it.key to it.value }
            .sortedByDescending { it.first.length }
    }

    private val processLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.processTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    private val processEntriesSorted: List<Pair<String, String>> by lazy {
        processLookup.entries.map { it.key to it.value }.sortedByDescending { it.first.length }
    }

    private val roastLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.roastTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    private val flavorLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.flavorTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    private val flavorEntriesSorted: List<Pair<String, String>> by lazy {
        flavorLookup.entries.map { it.key to it.value }.sortedByDescending { it.first.length }
    }

    private val varietyLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.varietyTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    val GENERIC_ROASTER_PHRASES: Set<String>
        get() = LabelBrandAndSpatialExtractor.GENERIC_ROASTER_PHRASES

    fun normalizeHeaderToken(raw: String): String {
        return SearchUtils.normalize(raw)
            .replace("ß", "ss")
            .replace("ä", "a")
            .replace("ö", "o")
            .replace("ü", "u")
            .replace("œ", "oe")
            .replace(Regex("""[:=\-_•·|.,;!?()\[\]]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    internal fun foldOcrConfusions(s: String): String {
        return s.replace('0', 'o')
            .replace('1', 'l')
            .replace('5', 's')
            .replace("rn", "m")
    }

    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }

    fun matchHeaderToken(rawToken: String): CanonicalField? {
        val norm = normalizeHeaderToken(rawToken)
        if (norm.isBlank()) return null

        headerTermToField[norm]?.let { return it }

        val folded = foldOcrConfusions(norm)
        for ((term, field) in allHeaderTermsSorted) {
            if (foldOcrConfusions(term) == folded) return field
        }

        if (norm.length >= 5) {
            val maxDist = if (norm.length >= 9) 2 else 1
            var bestField: CanonicalField? = null
            var bestDist = Int.MAX_VALUE
            for ((term, field) in allHeaderTermsSorted) {
                if (abs(term.length - norm.length) > maxDist) continue
                val d = levenshtein(folded, foldOcrConfusions(term))
                if (d <= maxDist && d < bestDist) {
                    bestDist = d
                    bestField = field
                }
            }
            if (bestField != null) return bestField
        }
        return null
    }

    fun matchHeaderPhrase(rawHeader: String): CanonicalField? {
        val trimmed = rawHeader.trim().trimEnd(':', '=', '-', ' ')
        if (trimmed.isBlank()) return null

        matchHeaderToken(trimmed)?.let { return it }

        if (trimmed.contains("/") || trimmed.contains("|")) {
            val parts = trimmed.split(Regex("""\s*[/|]\s*""")).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size in 2..3) {
                val resolved = parts.mapNotNull { matchHeaderToken(it) }
                if (resolved.size == parts.size) {
                    return resolved.first()
                }
            }
        }
        return null
    }

    data class HeaderSplitResult(
        val field: CanonicalField,
        val headerText: String,
        val inlineValue: String
    )

    fun matchLineAsHeader(line: String): HeaderSplitResult? {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return null

        val colonIdx = trimmed.indexOfFirst { it == ':' || it == '=' }
        if (colonIdx > 0) {
            val leftPart = trimmed.substring(0, colonIdx).trim()
            val rightPart = trimmed.substring(colonIdx + 1).trim()
            val field = matchHeaderPhrase(leftPart)
            if (field != null) {
                return HeaderSplitResult(field, leftPart, rightPart)
            }
        }

        val standaloneField = matchHeaderPhrase(trimmed)
        if (standaloneField != null) {
            return HeaderSplitResult(standaloneField, trimmed, "")
        }

        val normLower = SearchUtils.normalize(trimmed)
        for ((prefix, field) in TABLE_ROW_PREFIXES) {
            if (normLower.startsWith("$prefix ")) {
                val words = trimmed.split(Regex("""\s+"""), limit = prefix.split(" ").size + 1)
                val remainder = words.lastOrNull()?.trim().orEmpty()
                if (remainder.isNotBlank()) {
                    val headerText = words.dropLast(1).joinToString(" ")
                    return HeaderSplitResult(field, headerText, remainder)
                }
            }
        }

        return null
    }

    private val TABLE_ROW_PREFIXES: List<Pair<String, CanonicalField>> = listOf(
        "tip de prajire" to CanonicalField.ROAST_LEVEL,
        "profil de prajire" to CanonicalField.ROAST_PROFILE,
        "profil prajire" to CanonicalField.ROAST_PROFILE,
        "roasting profile" to CanonicalField.ROAST_PROFILE,
        "roast profile" to CanonicalField.ROAST_PROFILE,
        "roast level" to CanonicalField.ROAST_LEVEL,
        "data de prajire" to CanonicalField.ROAST_DATE,
        "data prajirii" to CanonicalField.ROAST_DATE,
        "roast date" to CanonicalField.ROAST_DATE,
        "roasted on" to CanonicalField.ROAST_DATE,
        "tasting notes" to CanonicalField.NOTES,
        "flavor notes" to CanonicalField.NOTES,
        "note degustare" to CanonicalField.NOTES,
        "note de degustare" to CanonicalField.NOTES,
        "metoda procesare" to CanonicalField.PROCESS,
        "origine" to CanonicalField.ORIGIN,
        "origini" to CanonicalField.ORIGIN,
        "origin" to CanonicalField.ORIGIN,
        "tara" to CanonicalField.COUNTRY,
        "regiune" to CanonicalField.REGION,
        "regiunea" to CanonicalField.REGION,
        "ferma" to CanonicalField.FARM,
        "ferme" to CanonicalField.FARM,
        "farm" to CanonicalField.FARM,
        "producator" to CanonicalField.PRODUCER,
        "producer" to CanonicalField.PRODUCER,
        "grower" to CanonicalField.PRODUCER,
        "varietatea" to CanonicalField.VARIETY,
        "varietate" to CanonicalField.VARIETY,
        "variety" to CanonicalField.VARIETY,
        "varietal" to CanonicalField.VARIETY,
        "procesare" to CanonicalField.PROCESS,
        "processing" to CanonicalField.PROCESS,
        "process" to CanonicalField.PROCESS,
        "altitudine" to CanonicalField.ALTITUDE,
        "altitude" to CanonicalField.ALTITUDE,
        "elevation" to CanonicalField.ALTITUDE
    )

    fun containsMultipleHeaderKeywords(line: String): List<CanonicalField> {
        val words = normalizeHeaderToken(line).split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val normLine = " ${words.joinToString(" ")} "
        val found = mutableListOf<CanonicalField>()
        for ((term, field) in allHeaderTermsSorted) {
            if (term.length < 4 && term != "in" && term != "lot") continue
            val regex = Regex("""\b${Regex.escape(term)}\b""")
            if (regex.containsMatchIn(normLine) && !found.contains(field)) {
                found.add(field)
            }
        }
        return found
    }

    fun translateProcess(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return ""
        processLookup[norm]?.let { return it }

        for ((key, canonical) in processEntriesSorted) {
            if (Regex("""\b${Regex.escape(key)}\b""").containsMatchIn(norm)) {
                return canonical
            }
        }
        return ""
    }

    fun translateRoast(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return ""
        roastLookup[norm]?.let { return it }
        return ""
    }

    private val roastLevelLookup: Map<String, String> = mapOf(
        "light roast" to "Light",
        "light" to "Light",
        "light medium" to "Medium-Light",
        "light-medium" to "Medium-Light",
        "medium light" to "Medium-Light",
        "medium-light" to "Medium-Light",
        "medium roast" to "Medium",
        "medium" to "Medium",
        "medium dark" to "Medium-Dark",
        "medium-dark" to "Medium-Dark",
        "dark roast" to "Dark",
        "dark" to "Dark",
        "usor" to "Light",
        "usoara" to "Light",
        "deschis" to "Light",
        "deschisa" to "Light",
        "mediu" to "Medium",
        "medie" to "Medium",
        "prajire medie" to "Medium",
        "intens" to "Dark",
        "intensa" to "Dark",
        "intunecata" to "Dark",
        "chiara" to "Light",
        "tostatura chiara" to "Light",
        "tostatura media" to "Medium",
        "tostatura scura" to "Dark",
        "scura" to "Dark",
        "medio" to "Medium",
        "oscuro" to "Dark",
        "suave" to "Light",
        "hell" to "Light",
        "mittel" to "Medium",
        "dunkel" to "Dark"
    )

    private val nonRoastSensoryRegex = Regex(
        """\b(?:aciditat[a-z]*|acidit[aey]?|acidita|acidez|saure|corp[a-z]*|body|bodied|cuerpo|corpo|dulceat[a-z]*|sweetness|balans|balance|echilibru|retrogust|aftertaste)\b"""
    )

    fun translateRoastLevel(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return ""
        if (nonRoastSensoryRegex.containsMatchIn(norm)) return ""
        roastLevelLookup[norm]?.let { return it }
        for ((k, v) in roastLevelLookup.entries.sortedByDescending { it.key.length }) {
            if (Regex("""\b${Regex.escape(k)}\b""").containsMatchIn(norm)) {
                return v
            }
        }
        return ""
    }

    fun normalizeKnownBrandOcrTypos(raw: String): String =
        LabelBrandAndSpatialExtractor.normalizeKnownBrandOcrTypos(raw)

    fun isGenericRoasterPhrase(raw: String): Boolean =
        LabelBrandAndSpatialExtractor.isGenericRoasterPhrase(raw)

    fun containsGenericRoasterPhrase(raw: String): Boolean =
        LabelBrandAndSpatialExtractor.containsGenericRoasterPhrase(raw)

    fun stripGenericRoasterSuffix(raw: String): String =
        LabelBrandAndSpatialExtractor.stripGenericRoasterSuffix(raw)

    fun titleCaseBrand(raw: String): String =
        LabelBrandAndSpatialExtractor.titleCaseBrand(raw)

    fun extractBrandAdjacentToGenericRoaster(lines: List<OcrLineBox>): String =
        LabelBrandAndSpatialExtractor.extractBrandAdjacentToGenericRoaster(lines)

    fun isPlausibleBrandCandidate(raw: String): Boolean =
        LabelBrandAndSpatialExtractor.isPlausibleBrandCandidate(raw)

    fun translateVariety(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return raw.trim()
        varietyLookup[norm]?.let { return it }
        return raw.trim()
    }

    fun translateNotesToEnglish(rawNotes: String): String {
        if (rawNotes.isBlank()) return ""

        val cleanedConjunctions = rawNotes
            .replace(Regex("""\s+(?:și|si|e|y|et|und|and)\s+""", RegexOption.IGNORE_CASE), ", ")

        val segments = cleanedConjunctions
            .split(Regex("""[,;•·|\n]+|\s+-\s+|\s*/\s*"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (segments.isEmpty()) return rawNotes.trim()

        var translatedAny = false
        val mappedSegments = segments.map { seg ->
            val normSeg = normalizeHeaderToken(seg)
            val direct = flavorLookup[normSeg]
            if (direct != null && normalizeHeaderToken(direct) != normSeg) {
                translatedAny = true
                direct
            } else if (direct != null) {
                seg
            } else {
                var replaced = seg
                for ((foreign, english) in flavorEntriesSorted) {
                    if (normalizeHeaderToken(english) == foreign) continue
                    if (Regex("""\b${Regex.escape(foreign)}\b""").containsMatchIn(normSeg)) {
                        val normRegex = Regex("""(?i)\b${Regex.escape(foreign)}\b""")
                        if (normRegex.containsMatchIn(replaced)) {
                            replaced = normRegex.replace(replaced, english)
                            translatedAny = true
                        } else if (normSeg == foreign) {
                            replaced = english
                            translatedAny = true
                        }
                    }
                }
                replaced
            }
        }

        if (!translatedAny && (rawNotes.contains("·") || rawNotes.contains("•"))) {
            return rawNotes.trim()
        }

        val joined = mappedSegments.joinToString(", ") { seg ->
            val trimmed = seg.trim()
            if (trimmed == trimmed.uppercase() && trimmed.length > 2) {
                trimmed.lowercase().replaceFirstChar { it.uppercase() }
            } else {
                trimmed
            }
        }
        return joined.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    fun containsKnownFlavorWord(line: String): Boolean {
        val norm = normalizeHeaderToken(line)
        if (norm.isBlank()) return false
        for (foreign in flavorLookup.keys) {
            if (Regex("""\b${Regex.escape(foreign)}\b""").containsMatchIn(norm)) return true
        }
        return false
    }

    fun extractFieldsFromSpatialBlocks(lines: List<OcrLineBox>): Map<CanonicalField, String> =
        LabelBrandAndSpatialExtractor.extractFieldsFromSpatialBlocks(lines)

    fun scoreRecognizedPage(page: OcrScanPage): Double =
        LabelBrandAndSpatialExtractor.scoreRecognizedPage(page, allHeaderTermsSorted, processEntriesSorted)
}
