package com.example.data.lens

import android.content.Context
import android.content.SharedPreferences
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.roundToInt

enum class CustomLabelTarget(val displayName: String) {
    ROAST_DATE("Roast Date"),
    ELEVATION("Elevation")
}

data class TrainedLabelExample(
    val target: CustomLabelTarget,
    val rawLine: String,
    val neighborHeader: String = "",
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
    val learnedFeatureCount: Int
)

/**
 * On-device trainable bag label classifier built on top of ML Kit TextRecognition
 * spatial line outputs (`OcrLineBox` + `OcrScanPage`).
 *
 * Extracts structural, lexical, and ML Kit bounding-box features and maintains an online
 * logistic / perceptron weight vector for `ROAST_DATE` and `ELEVATION` that improves locally
 * as the user confirms or teaches new label patterns from camera inputs.
 */
class CoffeeLabelCustomModel private constructor(
    private val prefs: SharedPreferences? = null
) {

    private val lock = Any()
    private val examples = mutableListOf<TrainedLabelExample>()
    private val roastDateDeltaWeights = mutableMapOf<String, Double>()
    private val elevationDeltaWeights = mutableMapOf<String, Double>()

    init {
        loadFromPrefs()
    }

    fun getStats(): CustomModelStats = synchronized(lock) {
        CustomModelStats(
            roastDateExamplesCount = examples.count { it.target == CustomLabelTarget.ROAST_DATE },
            elevationExamplesCount = examples.count { it.target == CustomLabelTarget.ELEVATION },
            totalTrainedExamples = examples.size,
            learnedFeatureCount = (roastDateDeltaWeights.keys + elevationDeltaWeights.keys).size
        )
    }

    fun getTrainedExamples(): List<TrainedLabelExample> = synchronized(lock) {
        examples.toList()
    }

    /**
     * Trains the on-device classifier on a labeled line from an ML Kit camera/photo scan.
     * Re-runs fast epochs of regularized online logistic updates so newly learned bag headers
     * and formats take effect immediately for subsequent camera frames.
     */
    fun trainExample(
        target: CustomLabelTarget,
        rawLine: String,
        neighborHeader: String = "",
        lineBox: OcrLineBox? = null,
        pageHeight: Int = 0
    ): CustomModelStats = synchronized(lock) {
        val cleanLine = rawLine.trim()
        val cleanHeader = neighborHeader.trim()
        if (cleanLine.isBlank() && cleanHeader.isBlank()) {
            return getStats()
        }

        val combinedSample = listOf(cleanHeader, cleanLine).filter { it.isNotBlank() }.joinToString(" ")
        val candidate = TrainedLabelExample(
            target = target,
            rawLine = combinedSample,
            neighborHeader = cleanHeader,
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

    fun resetTraining(): CustomModelStats = synchronized(lock) {
        examples.clear()
        roastDateDeltaWeights.clear()
        elevationDeltaWeights.clear()
        prefs?.edit()?.clear()?.apply()
        getStats()
    }

    fun predictRoastDate(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)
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

        val rawLines = page.text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, line ->
                val prev = if (idx > 0) page.text.lines().map { it.trim() }.filter { it.isNotEmpty() }.getOrNull(idx - 1).orEmpty() else ""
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

    private fun scoreProbability(target: CustomLabelTarget, feats: Map<String, Double>): Float {
        val base = when (target) {
            CustomLabelTarget.ROAST_DATE -> BASELINE_ROAST_DATE_WEIGHTS
            CustomLabelTarget.ELEVATION -> BASELINE_ELEVATION_WEIGHTS
        }
        val delta = when (target) {
            CustomLabelTarget.ROAST_DATE -> roastDateDeltaWeights
            CustomLabelTarget.ELEVATION -> elevationDeltaWeights
        }
        var z = 0.0
        for ((k, v) in feats) {
            z += ((base[k] ?: 0.0) + (delta[k] ?: 0.0)) * v
        }
        val safeZ = z.coerceIn(-12.0, 12.0)
        return (1.0 / (1.0 + exp(-safeZ))).toFloat()
    }

    private fun hasLearnedFeatureHit(target: CustomLabelTarget, feats: Map<String, Double>): Boolean {
        val delta = if (target == CustomLabelTarget.ROAST_DATE) roastDateDeltaWeights else elevationDeltaWeights
        return feats.keys.any { k -> k != "bias" && (delta[k] ?: 0.0) > 0.25 }
    }

    private fun retrainDeltaWeightsLocked(lastBox: OcrLineBox? = null, lastPageHeight: Int = 0) {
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

                // Positive update for ex.target, gentle negative margin update for the competing target
                for (t in CustomLabelTarget.entries) {
                    val y = if (t == ex.target) 1.0 else 0.0
                    val pred = scoreProbability(t, feats).toDouble()
                    val err = y - pred
                    val deltaMap = if (t == CustomLabelTarget.ROAST_DATE) roastDateDeltaWeights else elevationDeltaWeights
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
            obj.put("trainedAtMs", ex.trainedAtMs)
            exArr.put(obj)
        }
        val rdObj = JSONObject()
        roastDateDeltaWeights.forEach { (k, v) -> rdObj.put(k, v) }
        val elObj = JSONObject()
        elevationDeltaWeights.forEach { (k, v) -> elObj.put(k, v) }

        editor.putString(KEY_EXAMPLES, exArr.toString())
        editor.putString(KEY_ROAST_DATE_WEIGHTS, rdObj.toString())
        editor.putString(KEY_ELEVATION_WEIGHTS, elObj.toString())
        editor.apply()
    }

    private fun loadFromPrefs() {
        synchronized(lock) {
            val p = prefs ?: return
        examples.clear()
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
                    val ts = obj.optLong("trainedAtMs", 0L)
                    if (line.isNotBlank()) {
                        examples.add(TrainedLabelExample(target, line, hdr, ts))
                    }
                }
            } catch (_: Throwable) {}
        }

        p.getString(KEY_ROAST_DATE_WEIGHTS, null)?.let { raw ->
            try {
                val obj = JSONObject(raw)
                obj.keys().forEach { k ->
                    roastDateDeltaWeights[k] = obj.optDouble(k, 0.0)
                }
            } catch (_: Throwable) {}
        }
            p.getString(KEY_ELEVATION_WEIGHTS, null)?.let { raw ->
                try {
                    val obj = JSONObject(raw)
                    obj.keys().forEach { k ->
                        elevationDeltaWeights[k] = obj.optDouble(k, 0.0)
                    }
                } catch (_: Throwable) {}
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "mlkit_coffee_label_custom_model"
        private const val KEY_EXAMPLES = "trained_examples_v1"
        private const val KEY_ROAST_DATE_WEIGHTS = "roast_date_weights_v1"
        private const val KEY_ELEVATION_WEIGHTS = "elevation_weights_v1"
        private const val MAX_STORED_EXAMPLES = 60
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

        private fun isLikelyRecipeSlashOrRatio(line: String): Boolean {
            val slashes = Regex("""\d+(?:\.\d+)?\s*/\s*\d+(?:\.\d+)?\s*/\s*\d+(?:\.\d+)?(?:\s*/\s*\d+(?:\.\d+)?)?""")
            return slashes.containsMatchIn(line)
        }

        internal fun extractRoastDateValue(line: String, allowLooseMonthYear: Boolean): String {
            val cleaned = line.trim()
            if (cleaned.isBlank()) return ""

            DATE_ISO_REGEX.find(cleaned)?.let { return it.value }
            DATE_SLASH_DOT_DASH_REGEX.find(cleaned)?.let { return it.value }

            // Full day + month + year or Month day, year
            val fullMonthDate = Regex(
                """(?i)\b(?:\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|okt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?\s*\d{2,4}|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?\s+\d{1,2},?\s+\d{2,4})\b"""
            ).find(cleaned)
            if (fullMonthDate != null) return fullMonthDate.value.trim()

            if (allowLooseMonthYear) {
                MONTH_YEAR_REGEX.find(cleaned)?.let { return it.value.trim() }
                // Month + Day (when model has high confidence / trained)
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

            // Handle feet (e.g., 5800 ft -> ~1768m)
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
                    // Avoid mistaking modern calendar years 2020..2034 unless header says elevation
                    return "${bareNum[0]}m"
                }
            }
            return ""
        }
    }
}
