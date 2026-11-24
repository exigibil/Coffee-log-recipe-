package com.example.data.lens

import android.content.Context
import android.content.SharedPreferences
import com.example.data.origin.CoffeeCountries
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt

enum class CustomLabelTarget(val displayName: String) {
    ORIGIN_COUNTRY("Origin Country"),
    REGION("Region"),
    ROAST_DATE("Roast Date"),
    ELEVATION("Elevation")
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
    val regionExamplesCount: Int = 0
)

/**
 * On-device trainable bag label classifier & OCR alias mapper built on top of ML Kit
 * TextRecognition spatial line outputs (`OcrLineBox` + `OcrScanPage`).
 *
 * Supports:
 * 1) Online logistic/perceptron weights over lexical, structural, and bounding-box features
 *    for `ORIGIN_COUNTRY`, `REGION`, `ROAST_DATE`, and `ELEVATION`.
 * 2) Exact & OCR-typo-tolerant user mapping rules (e.g. "BKENYA" -> "Kenia"/"Kenya" as Origin Country)
 *    so user corrections immediately teach the scanner how to interpret future bag scans.
 */
class CoffeeLabelCustomModel private constructor(
    private val prefs: SharedPreferences? = null
) {

    private val lock = Any()
    private val examples = mutableListOf<TrainedLabelExample>()
    private val originCountryDeltaWeights = mutableMapOf<String, Double>()
    private val regionDeltaWeights = mutableMapOf<String, Double>()
    private val roastDateDeltaWeights = mutableMapOf<String, Double>()
    private val elevationDeltaWeights = mutableMapOf<String, Double>()

    init {
        loadFromPrefs()
    }

    fun getStats(): CustomModelStats = synchronized(lock) {
        val allKeys = originCountryDeltaWeights.keys +
            regionDeltaWeights.keys +
            roastDateDeltaWeights.keys +
            elevationDeltaWeights.keys
        CustomModelStats(
            roastDateExamplesCount = examples.count { it.target == CustomLabelTarget.ROAST_DATE },
            elevationExamplesCount = examples.count { it.target == CustomLabelTarget.ELEVATION },
            totalTrainedExamples = examples.size,
            learnedFeatureCount = allKeys.size,
            originCountryExamplesCount = examples.count { it.target == CustomLabelTarget.ORIGIN_COUNTRY },
            regionExamplesCount = examples.count { it.target == CustomLabelTarget.REGION }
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
        originCountryDeltaWeights.clear()
        regionDeltaWeights.clear()
        roastDateDeltaWeights.clear()
        elevationDeltaWeights.clear()
        prefs?.edit()?.clear()?.apply()
        getStats()
    }

    fun predictOriginCountry(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)

        // 1. Direct / token / OCR-typo match against user-trained Origin Country rules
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

        // 2. Learned feature weights (only activates if user trained ORIGIN_COUNTRY examples)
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

        // 1. Direct / token / OCR-typo match against user-trained Region rules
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

        // 2. Learned feature weights (only activates if user trained REGION examples)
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
            if (normPattern.length < 2) continue
            val isSingleToken = !normPattern.contains(' ')
            val boundaryRegex = Regex("""(?<![a-z0-9])${Regex.escape(normPattern)}(?![a-z0-9])""")

            for (cand in candidates) {
                val normCand = SearchUtils.normalize(cand.text).trim()
                if (normCand.isBlank()) continue

                val score = when {
                    normCand == normPattern -> 0.99f
                    normPattern.length >= 3 && boundaryRegex.containsMatchIn(normCand) -> 0.95f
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
            // Canonicalize known country aliases (e.g. "Kenia" -> "Kenya") so dropdowns & regions stay linked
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

        // Lexical tokens + prefixes (enables learning custom bag headers/formats)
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
        if (ROAST_DATE_KEYWORD_REGEX.containsMatchIn("$normNeighbor $norm")) feats["kw:roast_date"] = 1.0

        // Elevation structural features
        if (ALTITUDE_UNIT_REGEX.containsMatchIn(trimmed)) feats["struct:elev_unit"] = 1.0
        if (FEET_UNIT_REGEX.containsMatchIn(trimmed)) feats["struct:feet_unit"] = 1.0
        if (ALTITUDE_NUMBER_RANGE_REGEX.containsMatchIn(trimmed)) feats["struct:elev_num"] = 1.0
        if (ALTITUDE_KEYWORD_REGEX.containsMatchIn("$normNeighbor $norm")) feats["kw:elevation"] = 1.0

        // Origin Country & Region keyword features
        if (ORIGIN_COUNTRY_KEYWORD_REGEX.containsMatchIn("$normNeighbor $norm")) feats["kw:origin_country"] = 1.0
        if (REGION_KEYWORD_REGEX.containsMatchIn("$normNeighbor $norm")) feats["kw:region"] = 1.0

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

    private fun deltaMapFor(target: CustomLabelTarget): MutableMap<String, Double> = when (target) {
        CustomLabelTarget.ORIGIN_COUNTRY -> originCountryDeltaWeights
        CustomLabelTarget.REGION -> regionDeltaWeights
        CustomLabelTarget.ROAST_DATE -> roastDateDeltaWeights
        CustomLabelTarget.ELEVATION -> elevationDeltaWeights
    }

    private fun scoreProbability(target: CustomLabelTarget, feats: Map<String, Double>): Float {
        val base = when (target) {
            CustomLabelTarget.ORIGIN_COUNTRY -> BASELINE_ORIGIN_COUNTRY_WEIGHTS
            CustomLabelTarget.REGION -> BASELINE_REGION_WEIGHTS
            CustomLabelTarget.ROAST_DATE -> BASELINE_ROAST_DATE_WEIGHTS
            CustomLabelTarget.ELEVATION -> BASELINE_ELEVATION_WEIGHTS
        }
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
        originCountryDeltaWeights.clear()
        regionDeltaWeights.clear()
        roastDateDeltaWeights.clear()
        elevationDeltaWeights.clear()
        if (examples.isEmpty()) return

        val lr = 0.55
        val reg = 0.02
        val epochs = 6

        repeat(epochs) {
            for ((idx, ex) in examples.withIndex()) {
                val boxArg = if (idx == examples.lastIndex) lastBox else null
                val heightArg = if (idx == examples.lastIndex) lastPageHeight else 0
                val feats = extractFeatures(ex.rawLine, ex.neighborHeader, boxArg, heightArg)

                // Positive update for ex.target, gentle negative margin update for competing targets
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
        val ocObj = JSONObject().apply { originCountryDeltaWeights.forEach { (k, v) -> put(k, v) } }
        val rgObj = JSONObject().apply { regionDeltaWeights.forEach { (k, v) -> put(k, v) } }
        val rdObj = JSONObject().apply { roastDateDeltaWeights.forEach { (k, v) -> put(k, v) } }
        val elObj = JSONObject().apply { elevationDeltaWeights.forEach { (k, v) -> put(k, v) } }

        editor.putString(KEY_EXAMPLES, exArr.toString())
        editor.putString(KEY_ORIGIN_COUNTRY_WEIGHTS, ocObj.toString())
        editor.putString(KEY_REGION_WEIGHTS, rgObj.toString())
        editor.putString(KEY_ROAST_DATE_WEIGHTS, rdObj.toString())
        editor.putString(KEY_ELEVATION_WEIGHTS, elObj.toString())
        editor.apply()
    }

    private fun loadFromPrefs() {
        synchronized(lock) {
            val p = prefs ?: return
            examples.clear()
            originCountryDeltaWeights.clear()
            regionDeltaWeights.clear()
            roastDateDeltaWeights.clear()
            elevationDeltaWeights.clear()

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

            loadWeightMap(p, KEY_ORIGIN_COUNTRY_WEIGHTS, originCountryDeltaWeights)
            loadWeightMap(p, KEY_REGION_WEIGHTS, regionDeltaWeights)
            loadWeightMap(p, KEY_ROAST_DATE_WEIGHTS, roastDateDeltaWeights)
            loadWeightMap(p, KEY_ELEVATION_WEIGHTS, elevationDeltaWeights)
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
        private const val KEY_ORIGIN_COUNTRY_WEIGHTS = "origin_country_weights_v1"
        private const val KEY_REGION_WEIGHTS = "region_weights_v1"
        private const val KEY_ROAST_DATE_WEIGHTS = "roast_date_weights_v1"
        private const val KEY_ELEVATION_WEIGHTS = "elevation_weights_v1"
        private const val MAX_STORED_EXAMPLES = 60
        private const val ORIGIN_REGION_CONFIDENCE_THRESHOLD = 0.56f
        private const val ROAST_DATE_CONFIDENCE_THRESHOLD = 0.56f
        private const val ELEVATION_CONFIDENCE_THRESHOLD = 0.56f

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

        private fun stripLabelHeaderPrefix(text: String): String {
            val trimmed = text.trim()
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx in 1..28) {
                val afterColon = trimmed.substring(colonIdx + 1).trim()
                if (afterColon.isNotBlank()) return afterColon
            }
            return trimmed
                .replace(Regex("""(?i)^(?:origin(?:e|a)?|country|tara|pais|pays|paese|herkunft|region(?:e|ea)?|zona|zone|area)\b[\s:\-–]*"""), "")
                .trim()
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
