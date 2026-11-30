package com.example.data.lens

import android.content.Context
import android.content.SharedPreferences
import com.example.util.SearchUtils
import java.util.EnumMap
import kotlin.math.exp

/**
 * On-device trainable bag label classifier & OCR alias mapper built on top of ML Kit
 * TextRecognition spatial line outputs (`OcrLineBox` + `OcrScanPage`).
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
        CustomLabelTarget.ELEVATION -> predictElevation(page)
        else -> predictGenericField(target, page)
    }

    fun predictOriginCountry(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)

        val directHit = CustomLabelValueResolver.findBestDirectMatch(examples, CustomLabelTarget.ORIGIN_COUNTRY, candidates)
        if (directHit != null) {
            val (cand, ex, score) = directHit
            val value = CustomLabelValueResolver.resolveOriginCountryOutput(
                ex.correctedValue.ifBlank { ex.rawLine },
                cand.text
            )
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
                val extracted = CustomLabelValueResolver.resolveOriginCountryOutput("", cand.text)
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

        val directHit = CustomLabelValueResolver.findBestDirectMatch(examples, CustomLabelTarget.REGION, candidates)
        if (directHit != null) {
            val (cand, ex, score) = directHit
            val value = CustomLabelValueResolver.resolveRegionOutput(
                ex.correctedValue.ifBlank { ex.rawLine },
                cand.text
            )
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
                val extracted = CustomLabelValueResolver.resolveRegionOutput("", cand.text)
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

    fun predictElevation(page: OcrScanPage): CustomLabelPrediction? = synchronized(lock) {
        val candidates = buildLineCandidates(page)

        val directWithFix = CustomLabelValueResolver.findBestDirectMatch(examples, CustomLabelTarget.ELEVATION, candidates)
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

        val directHit = CustomLabelValueResolver.findBestDirectMatch(examples, target, candidates)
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

    internal fun resolveGenericFieldOutput(
        target: CustomLabelTarget,
        explicitCorrection: String,
        trainedRawLine: String,
        scannedLine: String
    ): String = CustomLabelValueResolver.resolveGenericFieldOutput(
        target = target,
        explicitCorrection = explicitCorrection,
        trainedRawLine = trainedRawLine,
        scannedLine = scannedLine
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
    ): Map<String, Double> = CustomLabelFeatureExtractor.extractFeatures(line, neighborHeader, box, pageHeight)

    private fun deltaMapFor(target: CustomLabelTarget): MutableMap<String, Double> {
        return deltaWeightsByTarget.getOrPut(target) { mutableMapOf() }
    }

    private fun scoreProbability(target: CustomLabelTarget, feats: Map<String, Double>): Float {
        val base = CustomLabelFeatureExtractor.baselineWeightsFor(target)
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

    private fun saveToPrefsLocked() =
        CustomLabelPrefsStore.saveToPrefs(prefs, examples, deltaWeightsByTarget)

    private fun loadFromPrefs() {
        synchronized(lock) {
            CustomLabelPrefsStore.loadFromPrefs(prefs, examples, deltaWeightsByTarget)
        }
    }

    companion object {
        private const val MAX_STORED_EXAMPLES = 80
        private const val ORIGIN_REGION_CONFIDENCE_THRESHOLD = 0.56f
        private const val ELEVATION_CONFIDENCE_THRESHOLD = 0.56f
        private const val GENERAL_FIELD_CONFIDENCE_THRESHOLD = 0.56f

        @Volatile
        private var appInstance: CoffeeLabelCustomModel? = null

        fun getInstance(context: Context): CoffeeLabelCustomModel {
            return appInstance ?: synchronized(this) {
                appInstance ?: CoffeeLabelCustomModel(
                    context.applicationContext.getSharedPreferences(CustomLabelPrefsStore.PREFS_NAME, Context.MODE_PRIVATE)
                ).also { appInstance = it }
            }
        }

        fun createInMemoryForTest(): CoffeeLabelCustomModel = CoffeeLabelCustomModel(prefs = null)

        internal fun extractElevationValue(
            combinedWithHeader: String,
            lineOnly: String,
            allowHeaderlessWithModel: Boolean
        ): String = CustomLabelFeatureExtractor.extractElevationValue(
            combinedWithHeader = combinedWithHeader,
            lineOnly = lineOnly,
            allowHeaderlessWithModel = allowHeaderlessWithModel
        )
    }
}
