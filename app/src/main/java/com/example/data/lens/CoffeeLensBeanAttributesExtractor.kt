package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.SearchUtils

internal object CoffeeLensBeanAttributesExtractor {

    private val SENSORY_FLAVOR_WORDS = listOf(
        "papaya", "passion fruit", "passionfruit", "maracuya", "maracuja", "fructul pasiunii", "frutto della passione",
        "grapefruit", "grepfrut", "pomelo", "pompelmo", "pamplemousse", "toronja",
        "mango", "pineapple", "ananas", "pina", "abacaxi",
        "blackberry", "blackberries", "blueberry", "blueberries", "afine", "mirtilli", "mirtilo", "myrtille", "heidelbeere", "arandano",
        "raspberry", "raspberries", "zmeura", "lampone", "frambuesa", "framboise", "himbeere", "framboesa",
        "strawberry", "strawberries", "capsuni", "fragola", "fresa", "fraise", "erdbeere", "morango",
        "cherry", "cherries", "cirese", "sour cherry", "visine", "ciliegia", "cereza", "cerise", "kirsche",
        "peach", "peaches", "white peach", "piersica", "piersici", "pesca", "durazno", "melocoton", "peche", "pfirsich", "pessego",
        "apricot", "caisa", "caise", "albicocca", "albaricoque", "abricot", "aprikose", "damasco",
        "nectarine", "plum", "prune", "apple", "mar", "mere", "mela", "manzana", "pomme", "apfel", "maca",
        "pear", "para", "pere", "pera", "poire", "birne",
        "orange", "portocala", "portocale", "arancia", "naranja", "laranja", "blood orange",
        "lemon", "lamaie", "limone", "limon", "citron", "zitrone", "lime",
        "citrus", "citrice", "agrumi", "agrumes", "citricos", "zitrus",
        "mandarin", "mandarine", "tangerine", "clementine", "bergamot", "bergamota", "bergamotto",
        "grape", "struguri", "melon", "pepene", "watermelon", "cantaloupe", "honeydew",
        "blackcurrant", "redcurrant", "currant", "coacaze", "fig", "smochine", "date", "dates", "curmale",
        "pomegranate", "rodie", "melograno", "granada", "grenade", "granatapfel", "grenadine",
        "kiwi", "banana", "guava", "lychee", "coconut", "cocos", "cranberry", "rhubarb",
        "red berry", "dark berry", "berry", "berries", "stone fruit", "tropical", "tropical fruits", "tropical fruit",
        "candy", "candies", "caramel", "caramelo", "karamell", "toffee", "brown sugar", "molasses", "melasa",
        "honey", "miere", "miele", "miel", "honig", "honeycomb",
        "milk chocolate", "dark chocolate", "ciocolata", "cioccolato", "chocolat", "schokolade", "chocolate",
        "cacao", "cocoa", "fudge", "praline", "marshmallow", "nougat", "nuga", "marzipan", "butterscotch",
        "vanilla", "vanilie", "vainilla", "vaniglia", "vanille", "baunilha", "cotton candy", "panela", "syrup", "sirop", "cane sugar",
        "jasmine", "iasomie", "gelsomino", "jazmin", "jasmin", "floral", "florale", "floreale", "flori", "flowers", "blossom",
        "lavender", "levantica", "rose", "trandafir", "chamomile", "musetel", "hibiscus", "violet", "violete",
        "tea", "ceai", "black tea", "green tea", "earl grey", "mint", "menta", "lemongrass", "rosemary", "thyme",
        "tobacco", "tutun", "cardamom", "cinnamon", "scortisoara", "cannella", "canela", "zimt", "clove", "cuisoare", "nutmeg", "anise", "ginger", "ghimbir",
        "almond", "migdale", "mandorla", "almendra", "amande", "mandel", "amendoa",
        "hazelnut", "alune", "nocciola", "avellana", "noisette", "haselnuss", "avela",
        "walnut", "nuci", "pecan", "cashew", "nutty", "pistachio", "fistic"
    )

    fun detectProcess(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        spatialFields[CanonicalField.PROCESS]?.let { raw ->
            val translated = LabelLanguageDictionary.translateProcess(raw)
            if (translated.isNotBlank()) return translated
        }

        for (i in lines.indices) {
            val line = lines[i]
            val header = LabelLanguageDictionary.matchLineAsHeader(line)
            if (header?.field == CanonicalField.PROCESS) {
                val candidate = if (header.inlineValue.isNotBlank()) {
                    header.inlineValue
                } else {
                    lines.getOrNull(i + 1)?.trim().orEmpty()
                }
                if (candidate.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(candidate) == null) {
                    val translated = LabelLanguageDictionary.translateProcess(candidate)
                    if (translated.isNotBlank()) return translated
                }
            }

            val multiHeaders = LabelLanguageDictionary.containsMultipleHeaderKeywords(line)
            if (multiHeaders.size >= 2 && multiHeaders.contains(CanonicalField.PROCESS) && i + 1 < lines.size) {
                val nextLine = lines[i + 1].trim()
                val translated = LabelLanguageDictionary.translateProcess(nextLine)
                if (translated.isNotBlank()) return translated
            }
        }

        for (line in lines) {
            val trimmed = line.trim().trim('•', '·', '-', ':', ' ')
            if (trimmed.isBlank()) continue
            val words = LabelLanguageDictionary.normalizeHeaderToken(trimmed).split(" ").filter { it.isNotBlank() }
            if (words.size in 1..3) {
                val normLine = words.joinToString(" ")
                val exactMatch = LabelLanguageDictionary.LANGUAGE_PACKS.any { pack ->
                    pack.processTranslations.keys.any { LabelLanguageDictionary.normalizeHeaderToken(it) == normLine }
                }
                if (exactMatch) {
                    val translated = LabelLanguageDictionary.translateProcess(trimmed)
                    if (translated.isNotBlank()) return translated
                }
            }
        }

        return ""
    }

    fun detectVariety(
        fullText: String,
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        fun cleanAndStandardize(raw: String): String {
            val cleaned = CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(raw)
                .replace(Regex("""(?i)\barab[l1]ca\b"""), "Arabica")
            if (cleaned.isBlank() || LabelLanguageDictionary.matchHeaderPhrase(cleaned) != null) return ""
            val strippedSpecies = cleaned
                .replace(Regex("""(?i)\b(?:100\s*%\s*)?(?:arabica|robusta)\b[,;·/\s-]*"""), "")
                .replace(Regex("""[,;·/\s-]+$"""), "")
                .trim()
            if (strippedSpecies.isBlank()) return ""
            val translated = LabelLanguageDictionary.translateVariety(strippedSpecies)
            val std = CoffeeVarietyManager.standardizeVariety(translated, null)
            return std.ifBlank { translated }
        }

        spatialFields[CanonicalField.VARIETY]?.let { raw ->
            val res = cleanAndStandardize(raw)
            if (res.isNotBlank()) return res
        }

        for (i in lines.indices) {
            val header = LabelLanguageDictionary.matchLineAsHeader(lines[i])
            if (header?.field == CanonicalField.VARIETY) {
                val rawVal = if (header.inlineValue.isNotBlank()) header.inlineValue else lines.getOrNull(i + 1).orEmpty()
                val res = cleanAndStandardize(rawVal)
                if (res.isNotBlank()) return res
            }
        }

        val extracted = CoffeeVarietyManager.scanAndExtractVarieties(fullText).filter { v ->
            when {
                v.equals("Colombia", ignoreCase = true) ->
                    fullText.contains(Regex("""(?i)\b(?:variety|varietal\w*|variet\w*|varied\w*|sorte)\s*[:=-]?\s*colombia\b"""))
                v.equals("Arusha", ignoreCase = true) ->
                    fullText.contains(Regex("""(?i)\b(?:variety|varietal\w*|variet\w*|varied\w*|sorte|cultivar)\s*[:=-]?\s*arusha\b"""))
                else -> true
            }
        }
        if (extracted.isNotEmpty()) {
            return CoffeeVarietyManager.standardizeVariety(extracted.joinToString(", "), null)
                .ifBlank { extracted.joinToString(", ") }
        }

        val normFull = SearchUtils.normalize(fullText)
        for (pack in LabelLanguageDictionary.LANGUAGE_PACKS) {
            for ((term, canonical) in pack.varietyTranslations) {
                if (Regex("""\b${Regex.escape(term)}\b""").containsMatchIn(normFull)) {
                    return canonical
                }
            }
        }

        return ""
    }

    fun detectProducerOrFarm(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        val rawSpatial = spatialFields[CanonicalField.PRODUCER].orEmpty()
            .ifBlank { spatialFields[CanonicalField.FARM].orEmpty() }
        if (rawSpatial.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(rawSpatial) == null) {
            return CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(rawSpatial)
        }

        for (i in lines.indices) {
            val line = lines[i]
            val header = LabelLanguageDictionary.matchLineAsHeader(line)
            if (header?.field == CanonicalField.PRODUCER || header?.field == CanonicalField.FARM) {
                val valStr = if (header.inlineValue.isNotBlank()) {
                    header.inlineValue
                } else {
                    val next = lines.getOrNull(i + 1).orEmpty().trim()
                    if (LabelLanguageDictionary.matchLineAsHeader(next) == null &&
                        LabelLanguageDictionary.containsMultipleHeaderKeywords(next).isEmpty()
                    ) next else ""
                }
                val cleaned = CoffeeLensTextAndRulesHelper.cleanAgainstTrailingHeaders(valStr)
                if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                    return cleaned
                }
            }

            val lower = line.lowercase()
            val isEstateLine = lower.startsWith("finca ") || lower.startsWith("hacienda ") ||
                lower.startsWith("fazenda ") || lower.startsWith("sitio ") || lower.startsWith("sítio ") ||
                lower.startsWith("smallholder ") || lower.contains("cooperative") || lower.contains("co-operative") ||
                lower.contains("washing station") || (lower.contains(" estate") && !lower.contains("real estate")) ||
                (lower.startsWith("las ") && !lower.contains("roast")) || lower.startsWith("la ") || lower.startsWith("el ")
            if (isEstateLine &&
                !lower.contains("roaster") && !lower.contains("notes") &&
                !lower.contains("dose") && !lower.contains("yield") &&
                LabelLanguageDictionary.translateProcess(line).isBlank() &&
                CoffeeCountries.findCountry(line) == null
            ) {
                return line.trim()
            }
        }
        return ""
    }

    fun detectRoastProfile(
        lines: List<String>,
        fullText: String,
        spatialFields: Map<CanonicalField, String>
    ): String {
        spatialFields[CanonicalField.ROAST_PROFILE]?.let { raw ->
            val marked = detectMarkedRoastInText(raw)
            if (marked.isNotBlank()) return marked
            val explicit = parseSingleMarkedRoast(raw)
            if (explicit.isNotBlank()) return explicit
        }

        for (i in lines.indices) {
            val line = lines[i]
            val markedOnLine = detectMarkedRoastInText(line)
            if (markedOnLine.isNotBlank()) return markedOnLine

            val header = LabelLanguageDictionary.matchLineAsHeader(line)
            if (header?.field == CanonicalField.ROAST_PROFILE || header?.field == CanonicalField.PROCESS) {
                val inlineOrNext = header.inlineValue.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                val markedNext = detectMarkedRoastInText(inlineOrNext)
                if (markedNext.isNotBlank()) return markedNext

                if (LabelLanguageDictionary.translateProcess(inlineOrNext).isBlank()) {
                    val single = parseSingleMarkedRoast(inlineOrNext)
                    if (single.isNotBlank()) return single
                }
            }
        }

        val markedFull = detectMarkedRoastInText(fullText)
        if (markedFull.isNotBlank()) return markedFull

        val profileLines = lines.mapNotNull { line ->
            val t = line.trim().trim('•', '·', '-', ':', ' ')
            val tr = LabelLanguageDictionary.translateRoast(t)
            if (tr.isNotBlank()) tr else null
        }.distinct()
        if (profileLines.size == 1) {
            return profileLines[0]
        }

        return ""
    }

    private fun detectMarkedRoastInText(text: String): String {
        val patterns = listOf(
            "Filter" to """(?:filter|filtru|filtro|filtre|filterkaffee|coado)""",
            "Espresso" to """(?:espresso)""",
            "Moka pot" to """(?:moka\s*pot|mokapot|moka)""",
            "Ibrik" to """(?:ibrik|ibric|cezve|turkish(?:\s*coffee)?)""",
            "Omni" to """(?:omni(?:\s*roast)?)"""
        )
        val prefixMatches = patterns.mapNotNull { (canonical, token) ->
            val prefixRegexes = listOf(
                Regex("""(?i)[●◉⦿✔✓☑■]\s*$token\b"""),
                Regex("""(?i)\[\s*[x✓✔●]\s*\]\s*$token\b"""),
                Regex("""(?i)\(\s*(?:●|filled(?:\s+circle)?|selected|active|x)\s*\)\s*$token\b""")
            )
            if (prefixRegexes.any { it.containsMatchIn(text) }) canonical else null
        }.distinct()
        if (prefixMatches.size == 1) {
            return prefixMatches.first()
        }

        val hasUnfilledRadioOption = Regex("""(?i)(?:^|[\s/|])[o○◯☐]\s*(?:filter|filtru|filtro|filtre|filterkaffee|coado|espresso|moka|ibrik|omni)\b""").containsMatchIn(text)
        if (hasUnfilledRadioOption) {
            val bulletMatches = patterns.mapNotNull { (canonical, token) ->
                if (Regex("""(?i)[•\*]\s*$token\b""").containsMatchIn(text)) canonical else null
            }.distinct()
            if (bulletMatches.size == 1) {
                return bulletMatches.first()
            }
        }

        val allTokensUnion = patterns.joinToString("|") { it.second }
        val suffixMatches = patterns.mapNotNull { (canonical, token) ->
            val suffixRegexes = listOf(
                Regex("""(?i)\b$token\s*\(\s*(?:●|filled(?:\s+circle)?|selected|active|x)\s*\)"""),
                Regex("""(?i)\b$token\s*\[\s*[x✓✔●]\s*\]"""),
                Regex("""(?i)(?<![o○◯☐]\s)\b$token\s*[●◉⦿✔✓☑■](?!\s*(?:$allTokensUnion)\b)""")
            )
            if (suffixRegexes.any { it.containsMatchIn(text) }) canonical else null
        }.distinct()
        if (suffixMatches.size == 1) {
            return suffixMatches.first()
        }
        return ""
    }

    private fun parseSingleMarkedRoast(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val norm = LabelLanguageDictionary.normalizeHeaderToken(trimmed)
        val hasFilter = Regex("""\b(?:filter|filtru|filtro|filtre|filterkaffee|coado)\b""").containsMatchIn(norm)
        val hasEspresso = Regex("""\bespresso\b""").containsMatchIn(norm)
        val hasMoka = Regex("""\b(?:moka\s*pot|mokapot|moka)\b""").containsMatchIn(norm)
        val hasIbrik = Regex("""\b(?:ibrik|ibric|cezve|turkish)\b""").containsMatchIn(norm)
        val hasOmni = Regex("""\bomni\b""").containsMatchIn(norm)
        val count = listOf(hasFilter, hasEspresso, hasMoka, hasIbrik, hasOmni).count { it }
        if (count != 1) return ""
        return when {
            hasFilter -> "Filter"
            hasEspresso -> "Espresso"
            hasMoka -> "Moka pot"
            hasIbrik -> "Ibrik"
            hasOmni -> "Omni"
            else -> ""
        }
    }

    fun detectRoastLevel(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        val nonRoastAttributeRegex = Regex("""\b(?:aciditat[a-z]*|acidit[aey]?|acidita|acidez|saure|corp[a-z]*|body|bodied|cuerpo|corpo|dulceat[a-z]*|sweetness|balans|balance|echilibru|retrogust|aftertaste)\b""")
        spatialFields[CanonicalField.ROAST_LEVEL]?.let { raw ->
            if (!nonRoastAttributeRegex.containsMatchIn(SearchUtils.normalize(raw))) {
                val translated = LabelLanguageDictionary.translateRoastLevel(raw)
                if (translated.isNotBlank()) return translated
            }
        }
        var prevWasNonRoastAttribute = false
        for (i in lines.indices) {
            val line = lines[i]
            val normLine = SearchUtils.normalize(line)
            if (nonRoastAttributeRegex.containsMatchIn(normLine)) {
                prevWasNonRoastAttribute = true
                continue
            }
            val header = LabelLanguageDictionary.matchLineAsHeader(line)
            if (header?.field == CanonicalField.ROAST_LEVEL) {
                val candidate = header.inlineValue.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                val translated = LabelLanguageDictionary.translateRoastLevel(candidate)
                if (translated.isNotBlank()) return translated
            }
            if (!prevWasNonRoastAttribute && header == null) {
                val direct = LabelLanguageDictionary.translateRoastLevel(line)
                if (direct.isNotBlank() && line.split(" ").size <= 5) {
                    return direct
                }
            }
            prevWasNonRoastAttribute = false
        }
        return ""
    }

    fun detectAndTranslateNotes(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        spatialFields[CanonicalField.NOTES]?.let { raw ->
            if (raw.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(raw) == null) {
                return LabelLanguageDictionary.translateNotesToEnglish(raw)
            }
        }

        val bulletLine = lines.firstOrNull { line ->
            val lower = SearchUtils.normalize(line)
            val hasSep = line.contains("•") || line.contains("·") || line.contains(" - ") ||
                line.contains(" | ") || line.contains(" / ") || line.contains("●")
            val hasFlavor = SENSORY_FLAVOR_WORDS.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) } ||
                LabelLanguageDictionary.containsKnownFlavorWord(line)
            val isNotTech = LabelLanguageDictionary.matchLineAsHeader(line) == null &&
                !lower.contains("dose") && !lower.contains("yield") &&
                !lower.contains("grind") && !lower.contains("recomandam") && !lower.contains("valabilitate")
            hasSep && hasFlavor && isNotTech
        }
        if (bulletLine != null) {
            return LabelLanguageDictionary.translateNotesToEnglish(bulletLine.trim())
        }

        for (i in lines.indices) {
            val header = LabelLanguageDictionary.matchLineAsHeader(lines[i])
            if (header?.field == CanonicalField.NOTES) {
                val valStr = if (header.inlineValue.isNotBlank()) header.inlineValue else lines.getOrNull(i + 1).orEmpty()
                if (valStr.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(valStr) == null) {
                    return LabelLanguageDictionary.translateNotesToEnglish(valStr)
                }
            }
        }

        val multiFlavorLine = lines.firstOrNull { line ->
            val lower = SearchUtils.normalize(line)
            val matches = SENSORY_FLAVOR_WORDS.count { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
            matches >= 2 && !lower.contains("recomandam") && !lower.contains("valabilitate") &&
                LabelLanguageDictionary.matchLineAsHeader(line) == null
        }
        if (multiFlavorLine != null) {
            return LabelLanguageDictionary.translateNotesToEnglish(multiFlavorLine)
        }

        val stackedFlavorLines = lines.filter { line ->
            val trimmed = line.trim()
            val lower = SearchUtils.normalize(trimmed)
            val wordCount = lower.split(" ").filter { it.isNotBlank() }.size
            wordCount in 1..3 &&
                !trimmed.contains(Regex("""\d""")) &&
                LabelLanguageDictionary.matchLineAsHeader(trimmed) == null &&
                LabelLanguageDictionary.translateProcess(trimmed).isBlank() &&
                LabelLanguageDictionary.translateRoast(trimmed).isBlank() &&
                !lower.contains("cafea") && !lower.contains("procesat") &&
                (SENSORY_FLAVOR_WORDS.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) } ||
                    LabelLanguageDictionary.containsKnownFlavorWord(trimmed))
        }
        if (stackedFlavorLines.size >= 2) {
            return LabelLanguageDictionary.translateNotesToEnglish(stackedFlavorLines.joinToString(", "))
        }

        return ""
    }

    fun containsMultipleSensoryNotes(line: String): Boolean {
        val lower = SearchUtils.normalize(line)
        val count = SENSORY_FLAVOR_WORDS.count { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
        return count >= 2
    }
}
