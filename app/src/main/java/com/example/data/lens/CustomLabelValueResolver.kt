package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.SearchUtils
import com.example.util.TempUnitHelper
import kotlin.math.abs

internal data class LineCandidate(
    val text: String,
    val neighborHeader: String,
    val box: OcrLineBox?
)

internal object CustomLabelValueResolver {

    fun findBestDirectMatch(
        examples: List<TrainedLabelExample>,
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
                            abs(tok.length - normPattern.length) <= 1 &&
                                CustomLabelFeatureExtractor.levenshtein(tok, normPattern) <= 1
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

    fun resolveOriginCountryOutput(preferredText: String, scannedLine: String): String {
        val raw = preferredText.trim()
        if (raw.isNotBlank()) {
            CoffeeCountries.findCountry(raw)?.let { return it.canonicalName }
            CoffeeCountries.matchCountryInText(raw)?.let { return it.first.canonicalName }
            val stripped = CustomLabelFeatureExtractor.stripLabelHeaderPrefix(raw)
            if (stripped.isNotBlank()) {
                CoffeeCountries.findCountry(stripped)?.let { return it.canonicalName }
                return CoffeeCountries.cleanTitleCasePlace(stripped).ifBlank { stripped }
            }
        }
        val fromLine = CustomLabelFeatureExtractor.stripLabelHeaderPrefix(scannedLine)
        CoffeeCountries.findCountry(fromLine)?.let { return it.canonicalName }
        CoffeeCountries.matchCountryInText(fromLine)?.let { return it.first.canonicalName }
        return CoffeeCountries.cleanTitleCasePlace(fromLine).ifBlank { fromLine }
    }

    fun resolveRegionOutput(preferredText: String, scannedLine: String): String {
        val raw = preferredText.trim()
        if (raw.isNotBlank()) {
            val stripped = CustomLabelFeatureExtractor.stripLabelHeaderPrefix(raw)
            if (stripped.isNotBlank()) {
                return CoffeeCountries.cleanTitleCasePlace(stripped).ifBlank { stripped }
            }
        }
        val fromLine = CustomLabelFeatureExtractor.stripLabelHeaderPrefix(scannedLine)
        return CoffeeCountries.cleanTitleCasePlace(fromLine).ifBlank { fromLine }
    }

    fun resolveGenericFieldOutput(
        target: CustomLabelTarget,
        explicitCorrection: String,
        trainedRawLine: String,
        scannedLine: String
    ): String {
        val correction = explicitCorrection.trim()
        if (correction.isNotBlank()) {
            return formatTargetValue(target, correction, preserveLiteralWhenFreeform = true)
        }
        val candidateSource = CustomLabelFeatureExtractor.stripLabelHeaderPrefix(scannedLine).ifBlank {
            CustomLabelFeatureExtractor.stripLabelHeaderPrefix(trainedRawLine)
        }.ifBlank { scannedLine.trim() }
        if (candidateSource.isBlank()) return ""

        val trainedCleaned = CustomLabelFeatureExtractor.stripLabelHeaderPrefix(trainedRawLine)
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
        val trimmed = CustomLabelFeatureExtractor.stripLabelHeaderPrefix(raw).ifBlank { raw.trim() }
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
                CustomLabelFeatureExtractor.extractFirstNumberString(trimmed).ifBlank { trimmed }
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
            CustomLabelTarget.ELEVATION ->
                CustomLabelFeatureExtractor.extractElevationValue(raw, trimmed, allowHeaderlessWithModel = true)
                    .ifBlank { trimmed }
        }
    }
}
