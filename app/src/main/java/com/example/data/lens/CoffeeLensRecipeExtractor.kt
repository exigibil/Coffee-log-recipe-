package com.example.data.lens

import com.example.util.TempUnitHelper

internal object CoffeeLensRecipeExtractor {

    private data class RecipeToken(
        val numStr: String,
        val value: Double,
        val unit: BrewParamField?
    )

    private fun parseRecipeTokenUnit(rawUnit: String): BrewParamField? {
        return when (rawUnit.lowercase().trim()) {
            "g", "gr" -> BrewParamField.DOSE
            "ml" -> BrewParamField.YIELD
            "s", "sec" -> BrewParamField.TIME
            else -> null
        }
    }

    private fun isValidForField(value: Double, field: BrewParamField): Boolean {
        return when (field) {
            BrewParamField.DOSE -> value in CoffeeLensParser.MIN_DOSE..CoffeeLensParser.MAX_DOSE
            BrewParamField.GRIND -> value in CoffeeLensParser.MIN_GRIND..CoffeeLensParser.MAX_GRIND
            BrewParamField.YIELD -> value in CoffeeLensParser.MIN_YIELD..CoffeeLensParser.MAX_YIELD
            BrewParamField.TIME -> value in CoffeeLensParser.MIN_TIME..CoffeeLensParser.MAX_TIME
        }
    }

    private fun allFourFieldPermutations(): List<List<BrewParamField>> {
        val fields = BrewParamField.entries
        val result = mutableListOf<List<BrewParamField>>()
        for (a in fields) {
            for (b in fields) {
                if (b == a) continue
                for (c in fields) {
                    if (c == a || c == b) continue
                    for (d in fields) {
                        if (d == a || d == b || d == c) continue
                        result.add(listOf(a, b, c, d))
                    }
                }
            }
        }
        return result
    }

    private val ALL_PERMS by lazy { allFourFieldPermutations() }

    private fun validateInRange(raw: String, minVal: Double, maxVal: Double): String {
        val cleaned = raw.trim().replace(",", ".")
        val d = cleaned.toDoubleOrNull() ?: return ""
        if (d < minVal || d > maxVal) return ""
        return if (d % 1.0 == 0.0 && !cleaned.contains('.')) d.toInt().toString() else cleaned
    }

    private fun extractFirstValidInRange(text: String, minVal: Double, maxVal: Double): String {
        val m = Regex("""(?<![\d.])(\d{1,3}(?:[.,]\d{1,2})?)(?![\d.])""").findAll(text)
        for (match in m) {
            val v = validateInRange(match.groupValues[1], minVal, maxVal)
            if (v.isNotBlank()) return v
        }
        return ""
    }

    fun extractStrictRecipeNumbers(
        fullText: String,
        spatialFields: Map<CanonicalField, String>,
        preferredRecipeOrder: List<BrewParamField>
    ): ExtractedRecipe {
        var dose = ""
        var yield = ""
        var time = ""
        var grind = ""

        spatialFields[CanonicalField.DOSE]?.let { dose = extractFirstValidInRange(it, CoffeeLensParser.MIN_DOSE, CoffeeLensParser.MAX_DOSE) }
        spatialFields[CanonicalField.YIELD]?.let { yield = extractFirstValidInRange(it, CoffeeLensParser.MIN_YIELD, CoffeeLensParser.MAX_YIELD) }
        spatialFields[CanonicalField.TIME]?.let { time = extractFirstValidInRange(it, CoffeeLensParser.MIN_TIME, CoffeeLensParser.MAX_TIME) }
        spatialFields[CanonicalField.GRIND]?.let { grind = extractFirstValidInRange(it, CoffeeLensParser.MIN_GRIND, CoffeeLensParser.MAX_GRIND) }

        val cleanRecipeText = CoffeeLensTextAndRulesHelper.stripNonRecipeNumericNoise(fullText)

        val hw = extractHandwrittenOrSlashRecipe(cleanRecipeText, preferredRecipeOrder)
        if (hw != null) {
            if (dose.isBlank()) dose = hw.dose
            if (grind.isBlank()) grind = hw.grind
            if (yield.isBlank()) yield = hw.yield
            if (time.isBlank()) time = hw.time
        }

        val dosePattern = Regex("""(?i)(?:dose|doza|doză|dosis|dosi|doses?|kaffeemehl|in)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:g\b|grams?|gr\b)""")
        val yieldPattern = Regex("""(?i)(?:yield|out|lichid|cantitate|rendimiento|rendement|ertrag|resa)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:ml\b)""")
        val timePattern = Regex("""(?i)(?:time|timp|durata|durată|tiempo|temps|zeit|tempo|duracion|duree)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:s\b|sec\b|seconds?|secunde|secondi|segundos|secondes|sekunden)""")
        val grindPattern = Regex("""(?i)(?:grind(?:ing)?(?:\s+setting)?|măcinătură|macinatura|macinare|molienda|mouture|mahlgrad|mahlung|macinatura|moagem|setting|click)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:grind|setting|click|clicks)""")

        fun extractMatching(pattern: Regex, minVal: Double, maxVal: Double): String {
            for (match in pattern.findAll(cleanRecipeText)) {
                val numStr = match.groups[1]?.value ?: match.groups[2]?.value ?: continue
                val valid = validateInRange(numStr, minVal, maxVal)
                if (valid.isNotBlank()) return valid
            }
            return ""
        }

        if (dose.isEmpty()) dose = extractMatching(dosePattern, CoffeeLensParser.MIN_DOSE, CoffeeLensParser.MAX_DOSE)
        if (yield.isEmpty()) yield = extractMatching(yieldPattern, CoffeeLensParser.MIN_YIELD, CoffeeLensParser.MAX_YIELD)
        if (time.isEmpty()) time = extractMatching(timePattern, CoffeeLensParser.MIN_TIME, CoffeeLensParser.MAX_TIME)
        if (grind.isEmpty()) grind = extractMatching(grindPattern, CoffeeLensParser.MIN_GRIND, CoffeeLensParser.MAX_GRIND)

        if (hw == null) {
            val unlabeledProximityText = cleanRecipeText
                .replace(Regex("""(?i)\b(?:dose|doza|doză|dosis|dosi|doses?|kaffeemehl|yield|out|lichid|cantitate|rendimiento|rendement|ertrag|resa|time|timp|durata|durată|tiempo|temps|zeit|tempo|duracion|duree|grind(?:ing)?(?:\s+setting)?|măcinătură|macinatura|macinare|molienda|mouture|mahlgrad|mahlung|moagem|setting|click)\s*[:=]?\s*\d+(?:\.\d+)?\s*(?:g|gr|grams?|ml|s|sec|seconds?|secunde|secondi|segundos|secondes|sekunden|grind|clicks?)?\b"""), " ")
                .replace(Regex("""(?i)\b\d+(?:\.\d+)?\s*(?:g|gr|grams?|ml|s|sec|seconds?|secunde|secondi|segundos|secondes|sekunden|grind|clicks?)\b"""), " ")

            val numberRegex = Regex("""(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)(?![\d.])""")
            val foundNumbers = numberRegex.findAll(unlabeledProximityText).mapNotNull {
                it.value.toDoubleOrNull()
            }.toList()

            val usedValues = mutableSetOf<Double>()
            dose.toDoubleOrNull()?.let { usedValues.add(it) }
            yield.toDoubleOrNull()?.let { usedValues.add(it) }
            time.toDoubleOrNull()?.let { usedValues.add(it) }
            grind.toDoubleOrNull()?.let { usedValues.add(it) }

            val hasRecipeCue = dose.isNotBlank() || yield.isNotBlank() ||
                time.isNotBlank() || grind.isNotBlank() ||
                CoffeeLensTextAndRulesHelper.containsWord(cleanRecipeText, "brew") ||
                CoffeeLensTextAndRulesHelper.containsWord(cleanRecipeText, "recipe") ||
                CoffeeLensTextAndRulesHelper.containsWord(cleanRecipeText, "reteta") ||
                CoffeeLensTextAndRulesHelper.containsWord(cleanRecipeText, "receta") ||
                CoffeeLensTextAndRulesHelper.containsWord(cleanRecipeText, "recette") ||
                CoffeeLensTextAndRulesHelper.containsWord(cleanRecipeText, "rezept") ||
                CoffeeLensTextAndRulesHelper.containsWord(cleanRecipeText, "ricetta") ||
                Regex("""\d\s*/\s*\d""").containsMatchIn(cleanRecipeText)

            if (hasRecipeCue && foundNumbers.isNotEmpty()) {
                fun fmt(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

                if (dose.isEmpty()) {
                    foundNumbers.firstOrNull { it in CoffeeLensParser.MIN_DOSE..CoffeeLensParser.MAX_DOSE && !usedValues.contains(it) }?.let {
                        dose = fmt(it); usedValues.add(it)
                    }
                }
                if (yield.isEmpty()) {
                    foundNumbers.firstOrNull { it in CoffeeLensParser.MIN_YIELD..CoffeeLensParser.MAX_YIELD && !usedValues.contains(it) }?.let {
                        yield = fmt(it); usedValues.add(it)
                    }
                }
                if (time.isEmpty()) {
                    foundNumbers.firstOrNull { it in CoffeeLensParser.MIN_TIME..CoffeeLensParser.MAX_TIME && !usedValues.contains(it) }?.let {
                        time = fmt(it); usedValues.add(it)
                    }
                }
                if (grind.isEmpty()) {
                    foundNumbers.firstOrNull { it in CoffeeLensParser.MIN_GRIND..CoffeeLensParser.MAX_GRIND && !usedValues.contains(it) }?.let {
                        grind = fmt(it); usedValues.add(it)
                    }
                }
            }
        }

        return ExtractedRecipe(
            dose = dose,
            grind = grind,
            yield = yield,
            time = time,
            needsCheck = hw?.needsCheck == true,
            appliedOrder = hw?.appliedOrder.orEmpty(),
            alternatives = hw?.alternatives.orEmpty()
        )
    }

    private fun solve4TupleWithPriorities(
        tokens: List<RecipeToken>,
        preferredRecipeOrder: List<BrewParamField>
    ): ExtractedRecipe? {
        if (tokens.size != 4) return null

        val validPermutations = ALL_PERMS.filter { perm ->
            tokens.indices.all { i ->
                val tok = tokens[i]
                val assignedField = perm[i]
                val unitOk = (tok.unit == null || tok.unit == assignedField)
                unitOk && isValidForField(tok.value, assignedField)
            }
        }
        if (validPermutations.isEmpty()) return null

        fun buildCandidate(perm: List<BrewParamField>): RecipeCandidate {
            var dose = ""
            var grind = ""
            var yieldMl = ""
            var time = ""
            perm.forEachIndexed { idx, field ->
                val num = tokens[idx].numStr
                when (field) {
                    BrewParamField.DOSE -> dose = num
                    BrewParamField.GRIND -> grind = num
                    BrewParamField.YIELD -> yieldMl = num
                    BrewParamField.TIME -> time = num
                }
            }
            return RecipeCandidate(
                orderLabel = perm.joinToString("/") { it.shortLabel },
                fieldsOrder = perm,
                dose = dose,
                grind = grind,
                yieldMl = yieldMl,
                time = time
            )
        }

        val sortedPerms = validPermutations.sortedByDescending { perm ->
            var score = 0
            if (perm == preferredRecipeOrder) score += 100
            for (i in 0..3) {
                if (perm[i] == preferredRecipeOrder.getOrNull(i)) score += 10
            }
            score
        }

        val candidates = sortedPerms.map { buildCandidate(it) }
            .distinctBy { listOf(it.dose, it.grind, it.yieldMl, it.time) }
        val chosen = candidates.first()

        return ExtractedRecipe(
            dose = chosen.dose,
            grind = chosen.grind,
            yield = chosen.yieldMl,
            time = chosen.time,
            needsCheck = candidates.size > 1,
            appliedOrder = chosen.orderLabel,
            alternatives = if (candidates.size > 1) candidates else emptyList()
        )
    }

    fun extractHandwrittenOrSlashRecipe(
        normalized: String,
        preferredRecipeOrder: List<BrewParamField>
    ): ExtractedRecipe? {
        val tok = """(\d{1,3}(?:\.\d{1,2})?)\s*(g|gr|ml|sec|s)?"""
        val sep = """\s*(?:[/|\\:–\-;,]+|\b[lI!]\b)\s*"""

        val regexPatterns = listOf(
            Regex("""(?i)(?<![\d.])$tok$sep$tok\s*(?:[/|\\:–\-;](?:\s*[A-Za-z]{2,14}\s*)?[/|\\:–\-;]|[/|\\:–\-;]?\s*[A-Za-z]{2,14}\s*[/|\\:–\-;]|[/|\\:–\-;])\s*$tok\s*(?:[/|\\:–\-;]|\s+)$tok(?![\d.])"""),
            Regex("""(?i)(?<![\d.])$tok$sep$tok$sep$tok$sep$tok(?![\d.])"""),
            Regex("""(?i)(?<![\d.])$tok$sep$tok$sep$tok\s+$tok(?![\d.])"""),
            Regex("""(?i)(?<![\d.])$tok\s+$tok\s+$tok\s+$tok(?![\d.])"""),
            Regex("""(?i)(?:recipe|extraction|reteta|rețetă|receta|recette|rezept|ricetta)\s*[:=|\s]+$tok(?:\s+|[/|\\:–\-;,]+)$tok(?:\s+|[/|\\:–\-;,]+)$tok(?:\s+|[/|\\:–\-;,]+)$tok(?![\d.])""")
        )

        for (p in regexPatterns) {
            for (m in p.findAll(normalized)) {
                val tokens = (0 until 4).mapNotNull { idx ->
                    val n = m.groupValues.getOrNull(idx * 2 + 1).orEmpty()
                    val u = m.groupValues.getOrNull(idx * 2 + 2).orEmpty()
                    val v = n.toDoubleOrNull() ?: return@mapNotNull null
                    RecipeToken(numStr = n, value = v, unit = parseRecipeTokenUnit(u))
                }
                if (tokens.size == 4) {
                    val solved = solve4TupleWithPriorities(tokens, preferredRecipeOrder)
                    if (solved != null) return solved
                }
            }
        }

        val unitTokenRegex = Regex("""(?i)(?<![\d.])(\d{1,3}(?:\.\d{1,2})?)\s*(g|gr|ml|sec|s)?(?![\d.])""")
        val allMatches = unitTokenRegex.findAll(normalized).toList()
        for (i in 0 until allMatches.size - 3) {
            val slice = allMatches.subList(i, i + 4)
            val spanStart = slice.first().range.first
            val spanEnd = slice.last().range.last
            if (spanEnd - spanStart <= 120) {
                val spanText = normalized.substring(spanStart, spanEnd + 1)
                val spanLower = spanText.lowercase()
                val hasExplicitSepOrUnit = spanLower.contains("/") || spanLower.contains("\\") ||
                    spanLower.contains("|") || spanLower.contains(":") ||
                    spanLower.contains("ml") || spanLower.contains("sec") ||
                    spanLower.contains(";") || spanLower.contains(",")
                val nonNumberWords = spanText.replace(Regex("""\d+(?:\.\d+)?"""), " ")
                    .split(Regex("""\s+"""))
                    .map { it.trim() }
                    .filter { it.length >= 4 && !setOf("brew", "recipe", "reteta", "espresso", "filter", "dose", "yield", "time", "grind", "gram", "grams", "secs", "clicks").contains(it.lowercase()) }
                val isTightNumericBlock = (spanEnd - spanStart) <= 55 && nonNumberWords.isEmpty()

                if (hasExplicitSepOrUnit || isTightNumericBlock) {
                    val tokens = slice.mapNotNull { m ->
                        val n = m.groupValues[1]
                        val u = m.groupValues[2]
                        val v = n.toDoubleOrNull() ?: return@mapNotNull null
                        RecipeToken(numStr = n, value = v, unit = parseRecipeTokenUnit(u))
                    }
                    if (tokens.size == 4) {
                        val solved = solve4TupleWithPriorities(tokens, preferredRecipeOrder)
                        if (solved != null) return solved
                    }
                }
            }
        }

        val threeTupleRegex = Regex("""(?i)(?<![\d.])$tok$sep$tok$sep$tok(?![\d.])""")
        for (m in threeTupleRegex.findAll(normalized)) {
            val tokens = (0 until 3).mapNotNull { idx ->
                val n = m.groupValues.getOrNull(idx * 2 + 1).orEmpty()
                val u = m.groupValues.getOrNull(idx * 2 + 2).orEmpty()
                val v = n.toDoubleOrNull() ?: return@mapNotNull null
                RecipeToken(numStr = n, value = v, unit = parseRecipeTokenUnit(u))
            }
            if (tokens.size == 3) {
                val d1 = tokens[0].value
                val d2 = tokens[1].value
                val d3 = tokens[2].value
                val isD = { v: Double -> v in CoffeeLensParser.MIN_DOSE..CoffeeLensParser.MAX_DOSE }
                val isY = { v: Double -> v in CoffeeLensParser.MIN_YIELD..CoffeeLensParser.MAX_YIELD }
                val isT = { v: Double -> v in CoffeeLensParser.MIN_TIME..CoffeeLensParser.MAX_TIME }
                val isG = { v: Double -> v in CoffeeLensParser.MIN_GRIND..CoffeeLensParser.MAX_GRIND }
                if (isD(d1) && isY(d2) && isT(d3)) {
                    return ExtractedRecipe(dose = tokens[0].numStr, yield = tokens[1].numStr, time = tokens[2].numStr)
                }
                if (isD(d1) && isG(d2) && isY(d3) && !isY(d2)) {
                    return ExtractedRecipe(dose = tokens[0].numStr, grind = tokens[1].numStr, yield = tokens[2].numStr)
                }
                if (isD(d1) && isG(d2) && isT(d3) && !isY(d3)) {
                    return ExtractedRecipe(dose = tokens[0].numStr, grind = tokens[1].numStr, time = tokens[2].numStr)
                }
            }
        }
        return null
    }

    fun detectWaterTemp(
        fullText: String,
        spatialFields: Map<CanonicalField, String>
    ): String {
        spatialFields[CanonicalField.WATER_TEMP]?.let { raw ->
            val parsed = TempUnitHelper.parseLabelTemperatureToCelsius(raw, hasTempHeader = true)
            if (parsed.isNotBlank()) return parsed
        }
        return TempUnitHelper.parseLabelTemperatureToCelsius(fullText, hasTempHeader = false)
    }
}
