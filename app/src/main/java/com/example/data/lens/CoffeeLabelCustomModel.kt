package com.example.data.lens

import android.content.Context
import android.content.SharedPreferences
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
import com.example.util.TempUnitHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.EnumMap
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt

enum class CustomLabelCategory(val displayName: String) {
    BEAN("Bean & Origin"),
    RECIPE("Recipe & Brew")
}

enum class CustomLabelTarget(
    val displayName: String,
    val category: CustomLabelCategory,
    val isUiTrainable: Boolean = true
) {
    ORIGIN_COUNTRY("Origin Country", CustomLabelCategory.BEAN),
    REGION("Region", CustomLabelCategory.BEAN),
    ELEVATION("Elevation", CustomLabelCategory.BEAN),
    VARIETY("Variety", CustomLabelCategory.BEAN),
    PROCESS("Process", CustomLabelCategory.BEAN),
    ROASTER("Roaster", CustomLabelCategory.BEAN),
    COFFEE_NAME("Coffee Name", CustomLabelCategory.BEAN),
    FARM("Farm / Producer", CustomLabelCategory.BEAN),
    ROAST_LEVEL("Roast Level", CustomLabelCategory.BEAN),
    NOTES("Tasting Notes", CustomLabelCategory.BEAN),
    DOSE("Dose (g)", CustomLabelCategory.RECIPE),
    YIELD("Yield (ml/g)", CustomLabelCategory.RECIPE),
    TIME("Time (s)", CustomLabelCategory.RECIPE),
    GRIND_SETTING("Grind Size", CustomLabelCategory.RECIPE),
    WATER_TEMP("Water Temp", CustomLabelCategory.RECIPE),
    ROAST_DATE("Roast Date", CustomLabelCategory.BEAN, isUiTrainable = false)
}

data class TrainedLabelExample(
    val target: CustomLabelTarget,
    val rawLine: String,
    val neighborHeader: String = "",
    val correctedValue: String = "",
    val trainedAtMs: Long = System.currentTimeMillis()
)

data class CustomLabelPrediction(
    val target: CustomLabelTarget,
    val rawLine: String,
    val extractedValue: String,
    val confidence: Float,
    val matchedByCustomTraining: Boolean
)

data class CustomModelStats(
    val roastDateExamplesCount: Int,
    val elevationExamplesCount: Int,
    val totalTrainedExamples: Int,
    val learnedFeatureCount: Int,
    val originCountryExamplesCount: Int = 0,
    val regionExamplesCount: Int = 0,
    val countsByTarget: Map<CustomLabelTarget, Int> = emptyMap()
) {
    fun countFor(target: CustomLabelTarget): Int = countsByTarget[target] ?: when (target) {
        CustomLabelTarget.ORIGIN_COUNTRY -> originCountryExamplesCount
        CustomLabelTarget.REGION -> regionExamplesCount
        CustomLabelTarget.ROAST_DATE -> roastDateExamplesCount
        CustomLabelTarget.ELEVATION -> elevationExamplesCount
        else -> 0
    }
}

/**
 * On-device trainable bag label classifier & OCR alias mapper built on top of ML Kit
 * TextRecognition spatial line outputs (`OcrLineBox` + `OcrScanPage`).
 *
 * Supports:
 * 1) Online logistic/perceptron weights over lexical, structural, and bounding-box features
 *    across all Bean & Recipe fields (Origin Country, Region, Elevation, Variety, Process,
 *    Roaster, Coffee Name, Farm, Roast Level, Tasting Notes, Dose, Yield, Time, Grind Size, Water Temp).
 * 2) Exact & OCR-typo-tolerant user mapping rules (e.g. "BKENYA" -> "Kenia"/"Kenya" as Origin Country,
 *    or "SL28" -> "SL28 & SL34" as Variety) so user corrections immediately teach the scanner.
 */
class CoffeeLabelCustomModel private constructor(
    private val prefs: SharedPreferences? = null
) {

    private val lock = Any()
    private val examples = mutableListOf<TrainedLabelExample>()
    private val deltaWeightsByTarget = EnumMap<CustomLabelTarget, MutableMap<String, Double>>(CustomLabelTarget::class.java).apply {
        CustomLabelTarget.entries.forEach { put(it, mutableMapOf()) }
    }

    init {
        loadFromPrefs()
    }

    fun getStats(): CustomModelStats = synchronized(lock) {
        val counts = EnumMap<CustomLabelTarget, Int>(CustomLabelTarget::class.java)
        for (t in CustomLabelTarget.entries) {
            counts[t] = examples.count { it.target == t }
        }
        val allKeys = mutableSetOf<String>()
        deltaWeightsByTarget.values.forEach { allKeys.addAll(it.keys) }
        CustomModelStats(
            roastDateExamplesCount = counts[CustomLabelTarget.ROAST_DATE] ?: 0,
            elevationExamplesCount = counts[CustomLabelTarget.ELEVATION] ?: 0,
            totalTrainedExamples = examples.size,
            learnedFeatureCount = allKeys.size,
            originCountryExamplesCount = counts[CustomLabelTarget.ORIGIN_COUNTRY] ?: 0,
            regionExamplesCount = counts[CustomLabelTarget.REGION] ?: 0,
            countsByTarget = counts.toMap()
        )
    }

    fun getTrainedExamples(): List<TrainedLabelExample> = synchronized(lock) {
        examples.toList()
    }

    fun hasCustomOriginCountryValue(country: String): Boolean = synchronized(lock) {
        val normTarget = SearchUtils.normalize(country)
        if (normTarget.isBlank()) return false
        examples.any { ex ->
            ex.target == CustomLabelTarget.ORIGIN_COUNTRY &&
                (SearchUtils.normalize(ex.correctedValue) == normTarget ||
                    SearchUtils.normalize(ex.rawLine) == normTarget)
        }
    }

    /**
     * Trains the on-device classifier (and optional OCR typo/value mapping) on a labeled word or line
     * from an ML Kit camera/photo scan. Takes effect immediately for subsequent frames and parses.
     */
    fun trainExample(
        target: CustomLabelTarget,
        rawLine: String,
        neighborHeader: String = "",
        lineBox: OcrLineBox? = null,
        pageHeight: Int = 0,
        correctedValue: String = ""
    ): CustomModelStats = synchronized(lock) {
        val cleanLine = rawLine.trim()
        val cleanHeader = neighborHeader.trim()
        val cleanCorrection = correctedValue.trim()
        if (cleanLine.isBlank() && cleanHeader.isBlank()) {
            return getStats()
        }

        val combinedSample = listOf(cleanHeader, cleanLine).filter { it.isNotBlank() }.joinToString(" ")
        val candidate = TrainedLabelExample(
            target = target,
            rawLine = combinedSample,
            neighborHeader = cleanHeader,
            correctedValue = cleanCorrection,
            trainedAtMs = System.currentTimeMillis()
        )
        examples.removeAll {
            it.target == target && it.rawLine.equals(candidate.rawLine, ignoreCase = true)
        }
        examples.add(candidate)
        if (examples.size > MAX_STORED_EXAMPLES) {
            examples.removeAt(0)
        }

        retrainDeltaWeightsLocked(lastBox = lineBox, lastPageHeight = pageHeight)
        saveToPrefsLocked()
        getStats()
    }

    fun removeExample(example: TrainedLabelExample): CustomModelStats = synchronized(lock) {
        examples.removeAll {
            it.target == example.target &&
                it.rawLine.equals(example.rawLine, ignoreCase = true) &&
                it.correctedValue.equals(example.correctedValue, ignoreCase = true)
        }
        retrainDeltaWeightsLocked()
        saveToPrefsLocked()
        getStats()
    }

    fun resetTraining(): CustomModelStats = synchronized(lock) {
        examples.clear()
        deltaWeightsByTarget.values.forEach { it.clear() }
        prefs?.edit()?.clear()?.apply()
        getStats()
    }

    fun predictField(target: CustomLabelTarget, page: OcrScanPage): CustomLabelPrediction? = when (target) {
        CustomLabelTarget.ORIGIN_COUNTRY -> predictOriginCountry(page)
        CustomLabelTarget.REGION -> predictRegion(page)
        CustomLabelTarget.ROAST_DATE -> predictRoastDate(page)
        CustomLabelTarget.ELEVATION -> predictElevation(page)
        else -> predictGenericField(target, page)
    }

    fun predictOriginCountry(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)

        val directHit = findBestDirectMatch(CustomLabelTarget.ORIGIN_COUNTRY, candidates)
        if (directHit != null) {
            val (cand, ex, score) = directHit
            val value = resolveOriginCountryOutput(ex.correctedValue.ifBlank { ex.rawLine }, cand.text)
            if (value.isNotBlank()) {
                return CustomLabelPrediction(
                    target = CustomLabelTarget.ORIGIN_COUNTRY,
                    rawLine = cand.text,
                    extractedValue = value,
                    confidence = score,
                    matchedByCustomTraining = true
                )
            }
        }

        if (examples.none { it.target == CustomLabelTarget.ORIGIN_COUNTRY }) return null
        var best: CustomLabelPrediction? = null
        var bestScore = Float.MIN_VALUE
        for (cand in candidates) {
            val feats = extractFeatures(cand.text, cand.neighborHeader, cand.box, page.height)
            if (!hasLearnedFeatureHit(CustomLabelTarget.ORIGIN_COUNTRY, feats)) continue
            val prob = scoreProbability(CustomLabelTarget.ORIGIN_COUNTRY, feats)
            if (prob >= ORIGIN_REGION_CONFIDENCE_THRESHOLD && prob > bestScore) {
                val extracted = resolveOriginCountryOutput("", cand.text)
                if (extracted.isNotBlank()) {
                    bestScore = prob
                    best = CustomLabelPrediction(
                        target = CustomLabelTarget.ORIGIN_COUNTRY,
                        rawLine = cand.text,
                        extractedValue = extracted,
                        confidence = prob,
                        matchedByCustomTraining = true
                    )
                }
            }
        }
        best
    }

    fun predictRegion(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)

        val directHit = findBestDirectMatch(CustomLabelTarget.REGION, candidates)
        if (directHit != null) {
            val (cand, ex, score) = directHit
            val value = resolveRegionOutput(ex.correctedValue.ifBlank { ex.rawLine }, cand.text)
            if (value.isNotBlank()) {
                return CustomLabelPrediction(
                    target = CustomLabelTarget.REGION,
                    rawLine = cand.text,
                    extractedValue = value,
                    confidence = score,
                    matchedByCustomTraining = true
                )
            }
        }

        if (examples.none { it.target == CustomLabelTarget.REGION }) return null
        var best: CustomLabelPrediction? = null
        var bestScore = Float.MIN_VALUE
        for (cand in candidates) {
            val feats = extractFeatures(cand.text, cand.neighborHeader, cand.box, page.height)
            if (!hasLearnedFeatureHit(CustomLabelTarget.REGION, feats)) continue
            val prob = scoreProbability(CustomLabelTarget.REGION, feats)
            if (prob >= ORIGIN_REGION_CONFIDENCE_THRESHOLD && prob > bestScore) {
                val extracted = resolveRegionOutput("", cand.text)
                if (extracted.isNotBlank()) {
                    bestScore = prob
                    best = CustomLabelPrediction(
                        target = CustomLabelTarget.REGION,
                        rawLine = cand.text,
                        extractedValue = extracted,
                        confidence = prob,
                        matchedByCustomTraining = true
                    )
                }
            }
        }
        best
    }

    fun predictRoastDate(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)

        val directWithFix = findBestDirectMatch(CustomLabelTarget.ROAST_DATE, candidates)
        if (directWithFix != null && directWithFix.second.correctedValue.isNotBlank()) {
            return CustomLabelPrediction(
                target = CustomLabelTarget.ROAST_DATE,
                rawLine = directWithFix.first.text,
                extractedValue = directWithFix.second.correctedValue.trim(),
                confidence = directWithFix.third,
                matchedByCustomTraining = true
            )
        }

        var best: CustomLabelPrediction? = null
        var bestScore = Float.MIN_VALUE

        for (cand in candidates) {
            if (isLikelyRecipeSlashOrRatio(cand.text)) continue
            val feats = extractFeatures(cand.text, cand.neighborHeader, cand.box, page.height)
            val prob = scoreProbability(CustomLabelTarget.ROAST_DATE, feats)
            val extracted = extractRoastDateValue(cand.text, prob >= 0.58f)
            if (extracted.isNotBlank() && prob >= ROAST_DATE_CONFIDENCE_THRESHOLD) {
                if (prob > bestScore) {
                    bestScore = prob
                    best = CustomLabelPrediction(
                        target = CustomLabelTarget.ROAST_DATE,
                        rawLine = cand.text,
                        extractedValue = extracted,
                        confidence = prob,
                        matchedByCustomTraining = hasLearnedFeatureHit(CustomLabelTarget.ROAST_DATE, feats)
                    )
                }
            }
        }
        best
    }

    fun predictElevation(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)

        val directWithFix = findBestDirectMatch(CustomLabelTarget.ELEVATION, candidates)
        if (directWithFix != null && directWithFix.second.correctedValue.isNotBlank()) {
            return CustomLabelPrediction(
                target = CustomLabelTarget.ELEVATION,
                rawLine = directWithFix.first.text,
                extractedValue = directWithFix.second.correctedValue.trim(),
                confidence = directWithFix.third,
                matchedByCustomTraining = true
            )
        }

        var best: CustomLabelPrediction? = null
        var bestScore = Float.MIN_VALUE

        for (cand in candidates) {
            val combinedText = if (cand.neighborHeader.isNotBlank()) "${cand.neighborHeader}: ${cand.text}" else cand.text
            val feats = extractFeatures(cand.text, cand.neighborHeader, cand.box, page.height)
            val prob = scoreProbability(CustomLabelTarget.ELEVATION, feats)
            val extracted = extractElevationValue(combinedText, cand.text, allowHeaderlessWithModel = prob >= 0.65f)
            if (extracted.isNotBlank() && prob >= ELEVATION_CONFIDENCE_THRESHOLD) {
                if (prob > bestScore) {
                    bestScore = prob
                    best = CustomLabelPrediction(
                        target = CustomLabelTarget.ELEVATION,
                        rawLine = cand.text,
                        extractedValue = extracted,
                        confidence = prob,
                        matchedByCustomTraining = hasLearnedFeatureHit(CustomLabelTarget.ELEVATION, feats)
                    )
                }
            }
        }
        best
    }

    private fun predictGenericField(
        target: CustomLabelTarget,
        page: OcrScanPage
    ): CustomLabelPrediction? = synchronized(lock) {
        if (examples.none { it.target == target }) return null
        val candidates = buildLineCandidates(page)

        // 1. Direct / word-boundary / OCR-typo match against user-trained examples
        val directHit = findBestDirectMatch(target, candidates)
        if (directHit != null) {
            val (cand, ex, score) = directHit
            val value = resolveGenericFieldOutput(
                target = target,
                explicitCorrection = ex.correctedValue,
                trainedRawLine = ex.rawLine,
                scannedLine = cand.text
            )
            if (value.isNotBlank()) {
                return CustomLabelPrediction(
                    target = target,
                    rawLine = cand.text,
                    extractedValue = value,
                    confidence = score,
                    matchedByCustomTraining = true
                )
            }
        }

        // 2. Generalization via learned lexical / structural / spatial feature weights
        var best: CustomLabelPrediction? = null
        var bestScore = Float.MIN_VALUE
        for (cand in candidates) {
            val feats = extractFeatures(cand.text, cand.neighborHeader, cand.box, page.height)
            if (!hasLearnedFeatureHit(target, feats)) continue
            val prob = scoreProbability(target, feats)
            if (prob >= GENERAL_FIELD_CONFIDENCE_THRESHOLD && prob > bestScore) {
                val extracted = resolveGenericFieldOutput(
                    target = target,
                    explicitCorrection = "",
                    trainedRawLine = "",
                    scannedLine = cand.text
                )
                if (extracted.isNotBlank()) {
                    bestScore = prob
                    best = CustomLabelPrediction(
                        target = target,
                        rawLine = cand.text,
                        extractedValue = extracted,
                        confidence = prob,
                        matchedByCustomTraining = true
                    )
                }
            }
        }
        best
    }

    private data class LineCandidate(
        val text: String,
        val neighborHeader: String,
        val box: OcrLineBox?
    )

    private fun findBestDirectMatch(
        target: CustomLabelTarget,
        candidates: List<LineCandidate>
    ): Triple<LineCandidate, TrainedLabelExample, Float>? {
        val targetExamples = examples.filter { it.target == target }
        if (targetExamples.isEmpty()) return null

        var best: Triple<LineCandidate, TrainedLabelExample, Float>? = null
        for (ex in targetExamples) {
            val normPattern = SearchUtils.normalize(ex.rawLine).trim()
            if (normPattern.isEmpty()) continue
            val isSingleToken = !normPattern.contains(' ')
            val boundaryRegex = Regex("""(?<![a-z0-9])${Regex.escape(normPattern)}(?![a-z0-9])""")

            for (cand in candidates) {
                val normCand = SearchUtils.normalize(cand.text).trim()
                if (normCand.isBlank()) continue

                val score = when {
                    normCand == normPattern -> 0.99f
                    normPattern.length >= 3 && boundaryRegex.containsMatchIn(normCand) -> 0.95f
                    isSingleToken && normPattern.length >= 2 &&
                        cand.text.trim().split(Regex("""[\s,·|/;()\[\]:]+""")).any { tok ->
                            SearchUtils.normalize(tok) == normPattern
                        } -> 0.94f
                    isSingleToken && normPattern.length >= 5 -> {
                        val tokens = normCand.split(Regex("""[^a-z0-9]+""")).filter { it.length >= 4 }
                        val fuzzyHit = tokens.any { tok ->
                            kotlin.math.abs(tok.length - normPattern.length) <= 1 &&
                                levenshtein(tok, normPattern) <= 1
                        }
                        if (fuzzyHit) 0.89f else 0f
                    }
                    else -> 0f
                }

                if (score > 0f) {
                    val bonus = if (ex.correctedValue.isNotBlank()) 0.005f else 0f
                    val total = score + bonus
                    if (best == null || total > best.third) {
                        best = Triple(cand, ex, score)
                    }
                }
            }
        }
        return best
    }

    private fun resolveOriginCountryOutput(preferredText: String, scannedLine: String): String {
        val raw = preferredText.trim()
        if (raw.isNotBlank()) {
            CoffeeCountries.findCountry(raw)?.let { return it.canonicalName }
            CoffeeCountries.matchCountryInText(raw)?.let { return it.first.canonicalName }
            val stripped = stripLabelHeaderPrefix(raw)
            if (stripped.isNotBlank()) {
                CoffeeCountries.findCountry(stripped)?.let { return it.canonicalName }
                return CoffeeCountries.cleanTitleCasePlace(stripped).ifBlank { stripped }
            }
        }
        val fromLine = stripLabelHeaderPrefix(scannedLine)
        CoffeeCountries.findCountry(fromLine)?.let { return it.canonicalName }
        CoffeeCountries.matchCountryInText(fromLine)?.let { return it.first.canonicalName }
        return CoffeeCountries.cleanTitleCasePlace(fromLine).ifBlank { fromLine }
    }

    private fun resolveRegionOutput(preferredText: String, scannedLine: String): String {
        val raw = preferredText.trim()
        if (raw.isNotBlank()) {
            val stripped = stripLabelHeaderPrefix(raw)
            if (stripped.isNotBlank()) {
                return CoffeeCountries.cleanTitleCasePlace(stripped).ifBlank { stripped }
            }
        }
        val fromLine = stripLabelHeaderPrefix(scannedLine)
        return CoffeeCountries.cleanTitleCasePlace(fromLine).ifBlank { fromLine }
    }

    internal fun resolveGenericFieldOutput(
        target: CustomLabelTarget,
        explicitCorrection: String,
        trainedRawLine: String,
        scannedLine: String
    ): String {
        val correction = explicitCorrection.trim()
        if (correction.isNotBlank()) {
            return formatTargetValue(target, correction, preserveLiteralWhenFreeform = true)
        }
        val candidateSource = stripLabelHeaderPrefix(scannedLine).ifBlank {
            stripLabelHeaderPrefix(trainedRawLine)
        }.ifBlank { scannedLine.trim() }
        if (candidateSource.isBlank()) return ""

        // If user trained a short isolated token inside a noisy line, extract clean token/value
        val trainedCleaned = stripLabelHeaderPrefix(trainedRawLine)
        val isShortTrainedToken = trainedCleaned.isNotBlank() &&
            !trainedCleaned.contains(' ') &&
            scannedLine.length > trainedCleaned.length + 6 &&
            Regex("""(?i)(?<![a-z0-9])${Regex.escape(trainedCleaned)}(?![a-z0-9])""").containsMatchIn(scannedLine)
        val effectiveSource = if (isShortTrainedToken) trainedCleaned else candidateSource

        return formatTargetValue(target, effectiveSource, preserveLiteralWhenFreeform = false)
    }

    private fun formatTargetValue(
        target: CustomLabelTarget,
        raw: String,
        preserveLiteralWhenFreeform: Boolean
    ): String {
        val trimmed = stripLabelHeaderPrefix(raw).ifBlank { raw.trim() }
        if (trimmed.isBlank()) return ""
        return when (target) {
            CustomLabelTarget.VARIETY -> {
                if (preserveLiteralWhenFreeform) trimmed
                else {
                    val translated = LabelLanguageDictionary.translateVariety(trimmed)
                    CoffeeVarietyManager.standardizeVariety(translated, null).ifBlank { translated }
                }
            }
            CustomLabelTarget.PROCESS -> {
                if (preserveLiteralWhenFreeform) trimmed
                else LabelLanguageDictionary.translateProcess(trimmed).ifBlank { trimmed }
            }
            CustomLabelTarget.DOSE,
            CustomLabelTarget.YIELD,
            CustomLabelTarget.TIME,
            CustomLabelTarget.GRIND_SETTING -> {
                extractFirstNumberString(trimmed).ifBlank { trimmed }
            }
            CustomLabelTarget.WATER_TEMP -> {
                val parsedC = TempUnitHelper.parseLabelTemperatureToCelsius(trimmed, hasTempHeader = true)
                if (parsedC.isNotBlank()) parsedC else trimmed
            }
            CustomLabelTarget.ROASTER,
            CustomLabelTarget.COFFEE_NAME,
            CustomLabelTarget.FARM,
            CustomLabelTarget.ROAST_LEVEL,
            CustomLabelTarget.NOTES -> trimmed
            CustomLabelTarget.ORIGIN_COUNTRY -> resolveOriginCountryOutput(trimmed, raw)
            CustomLabelTarget.REGION -> resolveRegionOutput(trimmed, raw)
            CustomLabelTarget.ELEVATION -> extractElevationValue(raw, trimmed, allowHeaderlessWithModel = true).ifBlank { trimmed }
            CustomLabelTarget.ROAST_DATE -> extractRoastDateValue(raw, allowLooseMonthYear = true).ifBlank { trimmed }
        }
    }

    private fun buildLineCandidates(page: OcrScanPage): List<LineCandidate> {
        val fromBoxes = if (page.lines.isNotEmpty()) {
            page.lines.sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
                .mapIndexed { idx, box ->
                    val prevText = if (idx > 0) page.lines.getOrNull(idx - 1)?.text.orEmpty() else ""
                    LineCandidate(box.text.trim(), prevText, box)
                }
        } else {
            emptyList()
        }

        val cleanLines = page.text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val rawLines = cleanLines.mapIndexed { idx, line ->
            val prev = if (idx > 0) cleanLines.getOrNull(idx - 1).orEmpty() else ""
            LineCandidate(line, prev, null)
        }

        return (fromBoxes + rawLines).distinctBy { it.text + "|" + it.neighborHeader }
    }

    internal fun extractFeatures(
        line: String,
        neighborHeader: String = "",
        box: OcrLineBox? = null,
        pageHeight: Int = 0
    ): Map<String, Double> {
        val feats = mutableMapOf<String, Double>()
        feats["bias"] = 1.0

        val norm = SearchUtils.normalize(line)
        val normNeighbor = SearchUtils.normalize(neighborHeader)
        val trimmed = line.trim()
        val combinedNorm = "$normNeighbor $norm"

        val tokens = norm.split(Regex("""[^a-z0-9]+""")).filter { it.length >= 2 }
        tokens.forEach { tok ->
            feats["tok:$tok"] = (feats["tok:$tok"] ?: 0.0) + 1.0
            if (tok.length >= 4) {
                feats["pref:${tok.take(4)}"] = 1.0
            }
        }
        if (normNeighbor.isNotBlank()) {
            val prevTokens = normNeighbor.split(Regex("""[^a-z0-9]+""")).filter { it.length >= 2 }
            prevTokens.forEach { tok ->
                feats["prev:$tok"] = 1.0
            }
        }

        // Date structural features
        if (DATE_SLASH_DOT_DASH_REGEX.containsMatchIn(trimmed)) feats["struct:date_numeric"] = 1.0
        if (DATE_ISO_REGEX.containsMatchIn(trimmed)) feats["struct:date_iso"] = 1.0
        if (DATE_MONTH_NAME_REGEX.containsMatchIn(trimmed)) feats["struct:date_month_name"] = 1.0
        if (MONTH_YEAR_REGEX.containsMatchIn(trimmed)) feats["struct:month_year"] = 1.0
        if (ROAST_DATE_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:roast_date"] = 1.0

        // Elevation structural features
        if (ALTITUDE_UNIT_REGEX.containsMatchIn(trimmed)) feats["struct:elev_unit"] = 1.0
        if (FEET_UNIT_REGEX.containsMatchIn(trimmed)) feats["struct:feet_unit"] = 1.0
        if (ALTITUDE_NUMBER_RANGE_REGEX.containsMatchIn(trimmed)) feats["struct:elev_num"] = 1.0
        if (ALTITUDE_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:elevation"] = 1.0

        // Origin & Bean & Recipe keyword features
        if (ORIGIN_COUNTRY_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:origin_country"] = 1.0
        if (REGION_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:region"] = 1.0
        if (VARIETY_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:variety"] = 1.0
        if (PROCESS_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:process"] = 1.0
        if (ROASTER_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:roaster"] = 1.0
        if (FARM_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:farm"] = 1.0
        if (ROAST_LEVEL_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:roast_level"] = 1.0
        if (NOTES_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:notes"] = 1.0
        if (DOSE_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:dose"] = 1.0
        if (YIELD_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:yield"] = 1.0
        if (TIME_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:time"] = 1.0
        if (GRIND_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:grind"] = 1.0
        if (WATER_TEMP_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:water_temp"] = 1.0

        // Numeric structural hints for recipe fields
        if (Regex("""\b\d+(?:[.,]\d+)?\s*(?:g|gr|grams?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
            feats["struct:unit_grams"] = 1.0
        }
        if (Regex("""\b\d+(?:[.,]\d+)?\s*ml\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
            feats["struct:unit_ml"] = 1.0
        }
        if (Regex("""\b\d+(?:[.,]\d+)?\s*(?:s|sec|seconds?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
            feats["struct:unit_sec"] = 1.0
        }
        if (Regex("""\d+(?:[.,]\d+)?\s*(?:°\s*[CFK]|celsius|kelvin)\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
            feats["struct:unit_temp"] = 1.0
        }

        // Spatial ML Kit bounding box features
        if (box != null && pageHeight > 0) {
            val relY = (box.centerY / pageHeight.toFloat()).coerceIn(0f, 1f)
            when {
                relY < 0.33f -> feats["pos:top"] = 1.0
                relY < 0.67f -> feats["pos:mid"] = 1.0
                else -> feats["pos:bottom"] = 1.0
            }
        }

        return feats
    }

    private fun deltaMapFor(target: CustomLabelTarget): MutableMap<String, Double> {
        return deltaWeightsByTarget.getOrPut(target) { mutableMapOf() }
    }

    private fun baselineWeightsFor(target: CustomLabelTarget): Map<String, Double> = when (target) {
        CustomLabelTarget.ORIGIN_COUNTRY -> BASELINE_ORIGIN_COUNTRY_WEIGHTS
        CustomLabelTarget.REGION -> BASELINE_REGION_WEIGHTS
        CustomLabelTarget.ROAST_DATE -> BASELINE_ROAST_DATE_WEIGHTS
        CustomLabelTarget.ELEVATION -> BASELINE_ELEVATION_WEIGHTS
        CustomLabelTarget.VARIETY -> BASELINE_VARIETY_WEIGHTS
        CustomLabelTarget.PROCESS -> BASELINE_PROCESS_WEIGHTS
        CustomLabelTarget.FARM -> BASELINE_FARM_WEIGHTS
        CustomLabelTarget.NOTES -> BASELINE_NOTES_WEIGHTS
        CustomLabelTarget.DOSE -> BASELINE_DOSE_WEIGHTS
        CustomLabelTarget.YIELD -> BASELINE_YIELD_WEIGHTS
        CustomLabelTarget.TIME -> BASELINE_TIME_WEIGHTS
        CustomLabelTarget.GRIND_SETTING -> BASELINE_GRIND_WEIGHTS
        CustomLabelTarget.WATER_TEMP -> BASELINE_WATER_TEMP_WEIGHTS
        else -> BASELINE_GENERIC_WEIGHTS
    }

    private fun scoreProbability(target: CustomLabelTarget, feats: Map<String, Double>): Float {
        val base = baselineWeightsFor(target)
        val delta = deltaMapFor(target)
        var z = 0.0
        for ((k, v) in feats) {
            z += ((base[k] ?: 0.0) + (delta[k] ?: 0.0)) * v
        }
        val safeZ = z.coerceIn(-12.0, 12.0)
        return (1.0 / (1.0 + exp(-safeZ))).toFloat()
    }

    private fun hasLearnedFeatureHit(target: CustomLabelTarget, feats: Map<String, Double>): Boolean {
        val delta = deltaMapFor(target)
        return feats.keys.any { k -> k != "bias" && (delta[k] ?: 0.0) > 0.25 }
    }

    private fun retrainDeltaWeightsLocked(lastBox: OcrLineBox? = null, lastPageHeight: Int = 0) {
        deltaWeightsByTarget.values.forEach { it.clear() }
        if (examples.isEmpty()) return

        val lr = 0.55
        val reg = 0.02
        val epochs = 6

        repeat(epochs) {
            for ((idx, ex) in examples.withIndex()) {
                val boxArg = if (idx == examples.lastIndex) lastBox else null
                val heightArg = if (idx == examples.lastIndex) lastPageHeight else 0
                val feats = extractFeatures(ex.rawLine, ex.neighborHeader, boxArg, heightArg)

                for (t in CustomLabelTarget.entries) {
                    val y = if (t == ex.target) 1.0 else 0.0
                    val pred = scoreProbability(t, feats).toDouble()
                    val err = y - pred
                    val deltaMap = deltaMapFor(t)
                    for ((fKey, fVal) in feats) {
                        if (fKey == "bias") continue
                        val prevW = deltaMap[fKey] ?: 0.0
                        val nextW = ((prevW + lr * err * fVal) * (1.0 - reg)).coerceIn(-6.0, 6.0)
                        deltaMap[fKey] = nextW
                    }
                }
            }
        }
    }

    private fun saveToPrefsLocked() {
        val editor = prefs?.edit() ?: return
        val exArr = JSONArray()
        examples.forEach { ex ->
            val obj = JSONObject()
            obj.put("target", ex.target.name)
            obj.put("rawLine", ex.rawLine)
            obj.put("neighborHeader", ex.neighborHeader)
            obj.put("correctedValue", ex.correctedValue)
            obj.put("trainedAtMs", ex.trainedAtMs)
            exArr.put(obj)
        }
        val allWeightsObj = JSONObject()
        for ((target, weights) in deltaWeightsByTarget) {
            if (weights.isNotEmpty()) {
                val wObj = JSONObject().apply { weights.forEach { (k, v) -> put(k, v) } }
                allWeightsObj.put(target.name, wObj)
            }
        }

        editor.putString(KEY_EXAMPLES, exArr.toString())
        editor.putString(KEY_ALL_TARGET_WEIGHTS, allWeightsObj.toString())
        // Keep legacy per-target keys synchronized for smooth upgrades
        editor.putString(KEY_ORIGIN_COUNTRY_WEIGHTS, JSONObject(deltaMapFor(CustomLabelTarget.ORIGIN_COUNTRY)).toString())
        editor.putString(KEY_REGION_WEIGHTS, JSONObject(deltaMapFor(CustomLabelTarget.REGION)).toString())
        editor.putString(KEY_ROAST_DATE_WEIGHTS, JSONObject(deltaMapFor(CustomLabelTarget.ROAST_DATE)).toString())
        editor.putString(KEY_ELEVATION_WEIGHTS, JSONObject(deltaMapFor(CustomLabelTarget.ELEVATION)).toString())
        editor.apply()
    }

    private fun loadFromPrefs() {
        synchronized(lock) {
            val p = prefs ?: return
            examples.clear()
            deltaWeightsByTarget.values.forEach { it.clear() }

            p.getString(KEY_EXAMPLES, null)?.let { raw ->
                try {
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val targetName = obj.optString("target", "")
                        val target = CustomLabelTarget.entries.firstOrNull { it.name == targetName } ?: continue
                        val line = obj.optString("rawLine", "")
                        val hdr = obj.optString("neighborHeader", "")
                        val corr = obj.optString("correctedValue", "")
                        val ts = obj.optLong("trainedAtMs", 0L)
                        if (line.isNotBlank()) {
                            examples.add(TrainedLabelExample(target, line, hdr, corr, ts))
                        }
                    }
                } catch (_: Throwable) {}
            }

            val loadedAll = p.getString(KEY_ALL_TARGET_WEIGHTS, null)?.let { raw ->
                try {
                    val root = JSONObject(raw)
                    root.keys().forEach { targetName ->
                        val target = CustomLabelTarget.entries.firstOrNull { it.name == targetName } ?: return@forEach
                        val wObj = root.optJSONObject(targetName) ?: return@forEach
                        val dest = deltaMapFor(target)
                        wObj.keys().forEach { k -> dest[k] = wObj.optDouble(k, 0.0) }
                    }
                    true
                } catch (_: Throwable) {
                    false
                }
            } ?: false

            if (!loadedAll) {
                loadWeightMap(p, KEY_ORIGIN_COUNTRY_WEIGHTS, deltaMapFor(CustomLabelTarget.ORIGIN_COUNTRY))
                loadWeightMap(p, KEY_REGION_WEIGHTS, deltaMapFor(CustomLabelTarget.REGION))
                loadWeightMap(p, KEY_ROAST_DATE_WEIGHTS, deltaMapFor(CustomLabelTarget.ROAST_DATE))
                loadWeightMap(p, KEY_ELEVATION_WEIGHTS, deltaMapFor(CustomLabelTarget.ELEVATION))
            }
        }
    }

    private fun loadWeightMap(p: SharedPreferences, key: String, dest: MutableMap<String, Double>) {
        p.getString(key, null)?.let { raw ->
            try {
                val obj = JSONObject(raw)
                obj.keys().forEach { k -> dest[k] = obj.optDouble(k, 0.0) }
            } catch (_: Throwable) {}
        }
    }

    companion object {
        private const val PREFS_NAME = "mlkit_coffee_label_custom_model"
        private const val KEY_EXAMPLES = "trained_examples_v1"
        private const val KEY_ALL_TARGET_WEIGHTS = "all_target_weights_v2"
        private const val KEY_ORIGIN_COUNTRY_WEIGHTS = "origin_country_weights_v1"
        private const val KEY_REGION_WEIGHTS = "region_weights_v1"
        private const val KEY_ROAST_DATE_WEIGHTS = "roast_date_weights_v1"
        private const val KEY_ELEVATION_WEIGHTS = "elevation_weights_v1"
        private const val MAX_STORED_EXAMPLES = 80
        private const val ORIGIN_REGION_CONFIDENCE_THRESHOLD = 0.56f
        private const val ROAST_DATE_CONFIDENCE_THRESHOLD = 0.56f
        private const val ELEVATION_CONFIDENCE_THRESHOLD = 0.56f
        private const val GENERAL_FIELD_CONFIDENCE_THRESHOLD = 0.56f

        @Volatile
        private var appInstance: CoffeeLabelCustomModel? = null

        fun getInstance(context: Context): CoffeeLabelCustomModel {
            return appInstance ?: synchronized(this) {
                appInstance ?: CoffeeLabelCustomModel(
                    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ).also { appInstance = it }
            }
        }

        fun createInMemoryForTest(): CoffeeLabelCustomModel = CoffeeLabelCustomModel(prefs = null)

        internal val DATE_SLASH_DOT_DASH_REGEX = Regex(
            """(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:(?:19|20)?\d{2})(?![\d./-])"""
        )
        internal val DATE_ISO_REGEX = Regex(
            """(?<![\d./-])(?:19|20)\d{2}[./-](?:0?[1-9]|1[0-2])[./-](?:0?[1-9]|[12]\d|3[01])(?![\d./-])"""
        )
        internal val DATE_MONTH_NAME_REGEX = Regex(
            """(?i)\b(?:\d{1,2}\s+)?(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|okt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?(?:\s+\d{1,2},?)?\s*(?:\d{2,4})?\b"""
        )
        internal val MONTH_YEAR_REGEX = Regex(
            """(?i)\b(?:(?:0?[1-9]|1[0-2])[./-](?:20\d{2}|\d{2})|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi)[a-z]*\.?\s+20\d{2})\b"""
        )
        internal val ROAST_DATE_KEYWORD_REGEX = Regex(
            """(?i)\b(?:roast(?:ed|ing)?\s*(?:date|on)?|data\s*(?:de\s*)?prajiri[i]?|prajit[ae]?\s*la|data\s*di\s*tostatura|tostato\s*il|fecha\s*de\s*tueste|tostado\s*el|date\s*de\s*torrefaction|torrefie\s*le|rostdatum|roestdatum|gerostet\s*am|data\s*da\s*torra|torrado\s*em|best\s*before|lot\s*date|batch\s*date|pkg\s*date)\b"""
        )

        internal val ALTITUDE_UNIT_REGEX = Regex(
            """(?i)\b(?:m\.?\s*a\.?\s*s\.?\s*l\.?|msnm|m\.?\s*s\.?\s*l\.?\s*m\.?|a\.?\s*s\.?\s*l\.?|masl|meters?|metri|m)\b"""
        )
        internal val FEET_UNIT_REGEX = Regex("""(?i)\b(?:ft|feet)\b""")
        internal val ALTITUDE_NUMBER_RANGE_REGEX = Regex("""\b(?:[7-9]\d{2}|[12]\d{3}|3000)\b""")
        internal val ALTITUDE_KEYWORD_REGEX = Regex(
            """(?i)\b(?:altitud(?:e|ine|in)?|elev(?:ation|acion|azione|atione)?|grown\s*at|height|altura|hohe|altitude)\b"""
        )

        internal val ORIGIN_COUNTRY_KEYWORD_REGEX = Regex(
            """(?i)\b(?:origin(?:e|a)?|country|tara|pais|pays|paese|herkunft|provenienza|procedencia)\b"""
        )
        internal val REGION_KEYWORD_REGEX = Regex(
            """(?i)\b(?:region(?:e|ea)?|zona|zone|area|subregion|district|department|departamento|microregion|terroir)\b"""
        )
        internal val VARIETY_KEYWORD_REGEX = Regex(
            """(?i)\b(?:variet(?:y|ate|al|atea)|variedad|cultivar|sorte|soi|cepage)\b"""
        )
        internal val PROCESS_KEYWORD_REGEX = Regex(
            """(?i)\b(?:process(?:ing)?|procesare|proceso|processo|traitement|aufbereitung|metodo|method)\b"""
        )
        internal val ROASTER_KEYWORD_REGEX = Regex(
            """(?i)\b(?:roaster|roastery|prajitor(?:ie)?|tostador|torrefacteur|roesterei)\b"""
        )
        internal val FARM_KEYWORD_REGEX = Regex(
            """(?i)\b(?:farm|finca|estate|fazenda|producer|producator|ferma|washing\s*station|statie|station|lot)\b"""
        )
        internal val ROAST_LEVEL_KEYWORD_REGEX = Regex(
            """(?i)\b(?:roast\s*level|nivel\s*prajire|prajire|tueste|torrefaction|rostgrad|agtron)\b"""
        )
        internal val NOTES_KEYWORD_REGEX = Regex(
            """(?i)\b(?:notes?|tasting|flavo(?:u)?rs?|arome|gust|cupping|profil)\b"""
        )
        internal val DOSE_KEYWORD_REGEX = Regex(
            """(?i)\b(?:dose|doza|dosis|dosi|kaffeemehl|in)\b"""
        )
        internal val YIELD_KEYWORD_REGEX = Regex(
            """(?i)\b(?:yield|out|lichid|cantitate|rendimiento|rendement|ertrag|resa|ratio|weight)\b"""
        )
        internal val TIME_KEYWORD_REGEX = Regex(
            """(?i)\b(?:time|timp|durata|tiempo|temps|zeit|tempo|shot\s*time|extract(?:ion)?)\b"""
        )
        internal val GRIND_KEYWORD_REGEX = Regex(
            """(?i)\b(?:grind(?:ing)?(?:\s*size|\s*setting)?|macinatura|macinare|molienda|mouture|mahlgrad|moagem|clicks?|setting)\b"""
        )
        internal val WATER_TEMP_KEYWORD_REGEX = Regex(
            """(?i)\b(?:water\s*temp(?:erature)?|temp(?:eratur[ae]?)?|temperatura|brew\s*temp)\b"""
        )

        private val BASELINE_ORIGIN_COUNTRY_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:origin_country" to 1.8,
            "kw:roast_date" to -1.5,
            "kw:elevation" to -1.5
        )

        private val BASELINE_REGION_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:region" to 1.8,
            "kw:roast_date" to -1.5,
            "kw:elevation" to -1.5
        )

        private val BASELINE_ROAST_DATE_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.1,
            "kw:roast_date" to 2.2,
            "struct:date_numeric" to 2.6,
            "struct:date_iso" to 2.7,
            "struct:date_month_name" to 2.1,
            "struct:month_year" to 1.4,
            "kw:elevation" to -1.5,
            "struct:elev_unit" to -1.2
        )

        private val BASELINE_ELEVATION_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:elevation" to 2.3,
            "struct:elev_unit" to 2.1,
            "struct:feet_unit" to 1.8,
            "struct:elev_num" to 1.4,
            "kw:roast_date" to -1.5,
            "struct:date_numeric" to -1.8
        )

        private val BASELINE_VARIETY_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:variety" to 1.8
        )

        private val BASELINE_PROCESS_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:process" to 1.8
        )

        private val BASELINE_FARM_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:farm" to 1.8
        )

        private val BASELINE_NOTES_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:notes" to 1.8
        )

        private val BASELINE_DOSE_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:dose" to 1.8,
            "struct:unit_grams" to 1.2
        )

        private val BASELINE_YIELD_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:yield" to 1.8,
            "struct:unit_ml" to 1.2
        )

        private val BASELINE_TIME_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:time" to 1.8,
            "struct:unit_sec" to 1.2
        )

        private val BASELINE_GRIND_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:grind" to 1.8
        )

        private val BASELINE_WATER_TEMP_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2,
            "kw:water_temp" to 1.8,
            "struct:unit_temp" to 1.4
        )

        private val BASELINE_GENERIC_WEIGHTS: Map<String, Double> = mapOf(
            "bias" to -2.2
        )

        private fun stripLabelHeaderPrefix(text: String): String {
            val trimmed = text.trim()
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx in 1..28) {
                val afterColon = trimmed.substring(colonIdx + 1).trim()
                if (afterColon.isNotBlank()) return afterColon
            }
            return trimmed
                .replace(
                    Regex(
                        """(?i)^(?:origin(?:e|a)?|country|tara|pais|pays|paese|herkunft|region(?:e|ea)?|zona|zone|area|variet(?:y|ate|al|atea)|variedad|cultivar|sorte|soi|process(?:ing)?|procesare|proceso|processo|roaster|prajitor(?:ie)?|farm|finca|estate|producer|producator|roast\s*level|notes?|tasting|dose|doza|yield|out|lichid|time|timp|grind(?:\s*size|\s*setting)?|macinatura|macinare|molienda|mouture|mahlgrad|setting|clicks?|water\s*temp(?:erature)?|temp(?:eratura)?)\b[\s:\-–=]*"""
                    ),
                    ""
                )
                .trim()
        }

        private fun extractFirstNumberString(text: String): String {
            val match = Regex("""(\d+(?:[.,]\d+)?)""").find(text) ?: return ""
            return match.groupValues[1].replace(',', '.')
        }

        private fun levenshtein(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            val prev = IntArray(b.length + 1) { it }
            val curr = IntArray(b.length + 1)
            for (i in a.indices) {
                curr[0] = i + 1
                for (j in b.indices) {
                    val cost = if (a[i] == b[j]) 0 else 1
                    curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
                }
                curr.copyInto(prev)
            }
            return prev[b.length]
        }

        private fun isLikelyRecipeSlashOrRatio(line: String): Boolean {
            val slashes = Regex("""\d+(?:\.\d+)?\s*/\s*\d+(?:\.\d+)?\s*/\s*\d+(?:\.\d+)?(?:\s*/\s*\d+(?:\.\d+)?)?""")
            return slashes.containsMatchIn(line)
        }

        internal fun extractRoastDateValue(line: String, allowLooseMonthYear: Boolean): String {
            val cleaned = line.trim()
            if (cleaned.isBlank()) return ""

            DATE_ISO_REGEX.find(cleaned)?.let { return it.value }
            DATE_SLASH_DOT_DASH_REGEX.find(cleaned)?.let { return it.value }

            val fullMonthDate = Regex(
                """(?i)\b(?:\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|okt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?\s*\d{2,4}|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?\s+\d{1,2},?\s+\d{2,4})\b"""
            ).find(cleaned)
            if (fullMonthDate != null) return fullMonthDate.value.trim()

            if (allowLooseMonthYear) {
                MONTH_YEAR_REGEX.find(cleaned)?.let { return it.value.trim() }
                Regex("""(?i)\b(?:\d{1,2}\s+)?(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi)[a-z]*\.?(?:\s+\d{1,4})?\b""")
                    .find(cleaned)?.let { m ->
                        if (m.value.any { it.isDigit() }) return m.value.trim()
                    }
            }
            return ""
        }

        internal fun extractElevationValue(
            combinedWithHeader: String,
            lineOnly: String,
            allowHeaderlessWithModel: Boolean
        ): String {
            val scannerRes = CoffeeDataScanner.extractAltitude(combinedWithHeader).first
            if (scannerRes.isNotBlank()) return scannerRes

            val feetMatch = Regex("""(?i)\b(\d[\d,.]{2,5})\s*(?:ft|feet)\b""").find(combinedWithHeader)
            if (feetMatch != null) {
                val digits = feetMatch.groupValues[1].replace(",", "").replace(".", "").toDoubleOrNull()
                if (digits != null && digits in 2200.0..10500.0) {
                    return "${(digits * 0.3048).roundToInt()}m"
                }
            }

            if (allowHeaderlessWithModel) {
                val bareNum = Regex("""\b([7-9]\d{2}|[12]\d{3}|3000)\b""").findAll(lineOnly).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
                if (bareNum.size >= 2 && bareNum[1] >= bareNum[0]) {
                    return "${bareNum[0]}–${bareNum[1]}m"
                } else if (bareNum.size == 1 && (bareNum[0] in 700..2019 || bareNum[0] in 2035..3000)) {
                    return "${bareNum[0]}m"
                }
            }
            return ""
        }
    }
}
