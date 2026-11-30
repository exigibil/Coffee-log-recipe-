package com.example.data.lens

import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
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
    WATER_TEMP("Water Temp", CustomLabelCategory.RECIPE)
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
        CustomLabelTarget.ELEVATION -> elevationExamplesCount
        else -> 0
    }
}

internal object CustomLabelFeatureExtractor {

    val DATE_SLASH_DOT_DASH_REGEX = Regex(
        """(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:(?:19|20)?\d{2})(?![\d./-])"""
    )
    val DATE_ISO_REGEX = Regex(
        """(?<![\d./-])(?:19|20)\d{2}[./-](?:0?[1-9]|1[0-2])[./-](?:0?[1-9]|[12]\d|3[01])(?![\d./-])"""
    )
    val DATE_MONTH_NAME_REGEX = Regex(
        """(?i)\b(?:\d{1,2}\s+)?(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|okt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?(?:\s+\d{1,2},?)?\s*(?:\d{2,4})?\b"""
    )
    val MONTH_YEAR_REGEX = Regex(
        """(?i)\b(?:(?:0?[1-9]|1[0-2])[./-](?:20\d{2}|\d{2})|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi)[a-z]*\.?\s+20\d{2})\b"""
    )
    val ROAST_DATE_KEYWORD_REGEX = Regex(
        """(?i)\b(?:roast(?:ed|ing)?\s*(?:date|on)?|data\s*(?:de\s*)?prajiri[i]?|prajit[ae]?\s*la|data\s*di\s*tostatura|tostato\s*il|fecha\s*de\s*tueste|tostado\s*el|date\s*de\s*torrefaction|torrefie\s*le|rostdatum|roestdatum|gerostet\s*am|data\s*da\s*torra|torrado\s*em|best\s*before|lot\s*date|batch\s*date|pkg\s*date)\b"""
    )

    val ALTITUDE_UNIT_REGEX = Regex(
        """(?i)\b(?:m\.?\s*a\.?\s*s\.?\s*l\.?|msnm|m\.?\s*s\.?\s*l\.?\s*m\.?|a\.?\s*s\.?\s*l\.?|masl|meters?|metri|m)\b"""
    )
    val FEET_UNIT_REGEX = Regex("""(?i)\b(?:ft|feet)\b""")
    val ALTITUDE_NUMBER_RANGE_REGEX = Regex("""\b(?:[7-9]\d{2}|[12]\d{3}|3000)\b""")
    val ALTITUDE_KEYWORD_REGEX = Regex(
        """(?i)\b(?:altitud(?:e|ine|in)?|elev(?:ation|acion|azione|atione)?|grown\s*at|height|altura|hohe|altitude)\b"""
    )

    val ORIGIN_COUNTRY_KEYWORD_REGEX = Regex(
        """(?i)\b(?:origin(?:e|a)?|country|tara|pais|pays|paese|herkunft|provenienza|procedencia)\b"""
    )
    val REGION_KEYWORD_REGEX = Regex(
        """(?i)\b(?:region(?:e|ea)?|zona|zone|area|subregion|district|department|departamento|microregion|terroir)\b"""
    )
    val VARIETY_KEYWORD_REGEX = Regex(
        """(?i)\b(?:variet(?:y|ate|al|atea)|variedad|cultivar|sorte|soi|cepage)\b"""
    )
    val PROCESS_KEYWORD_REGEX = Regex(
        """(?i)\b(?:process(?:ing)?|procesare|proceso|processo|traitement|aufbereitung|metodo|method)\b"""
    )
    val ROASTER_KEYWORD_REGEX = Regex(
        """(?i)\b(?:roaster|roastery|prajitor(?:ie)?|tostador|torrefacteur|roesterei)\b"""
    )
    val FARM_KEYWORD_REGEX = Regex(
        """(?i)\b(?:farm|finca|estate|fazenda|producer|producator|ferma|washing\s*station|statie|station|lot)\b"""
    )
    val ROAST_LEVEL_KEYWORD_REGEX = Regex(
        """(?i)\b(?:roast\s*level|nivel\s*prajire|prajire|tueste|torrefaction|rostgrad|agtron)\b"""
    )
    val NOTES_KEYWORD_REGEX = Regex(
        """(?i)\b(?:notes?|tasting|flavo(?:u)?rs?|arome|gust|cupping|profil)\b"""
    )
    val DOSE_KEYWORD_REGEX = Regex(
        """(?i)\b(?:dose|doza|dosis|dosi|kaffeemehl|in)\b"""
    )
    val YIELD_KEYWORD_REGEX = Regex(
        """(?i)\b(?:yield|out|lichid|cantitate|rendimiento|rendement|ertrag|resa|ratio|weight)\b"""
    )
    val TIME_KEYWORD_REGEX = Regex(
        """(?i)\b(?:time|timp|durata|tiempo|temps|zeit|tempo|shot\s*time|extract(?:ion)?)\b"""
    )
    val GRIND_KEYWORD_REGEX = Regex(
        """(?i)\b(?:grind(?:ing)?(?:\s*size|\s*setting)?|macinatura|macinare|molienda|mouture|mahlgrad|moagem|clicks?|setting)\b"""
    )
    val WATER_TEMP_KEYWORD_REGEX = Regex(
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

    fun baselineWeightsFor(target: CustomLabelTarget): Map<String, Double> = when (target) {
        CustomLabelTarget.ORIGIN_COUNTRY -> BASELINE_ORIGIN_COUNTRY_WEIGHTS
        CustomLabelTarget.REGION -> BASELINE_REGION_WEIGHTS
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

    fun extractFeatures(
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

        if (DATE_SLASH_DOT_DASH_REGEX.containsMatchIn(trimmed)) feats["struct:date_numeric"] = 1.0
        if (DATE_ISO_REGEX.containsMatchIn(trimmed)) feats["struct:date_iso"] = 1.0
        if (DATE_MONTH_NAME_REGEX.containsMatchIn(trimmed)) feats["struct:date_month_name"] = 1.0
        if (MONTH_YEAR_REGEX.containsMatchIn(trimmed)) feats["struct:month_year"] = 1.0
        if (ROAST_DATE_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:roast_date"] = 1.0

        if (ALTITUDE_UNIT_REGEX.containsMatchIn(trimmed)) feats["struct:elev_unit"] = 1.0
        if (FEET_UNIT_REGEX.containsMatchIn(trimmed)) feats["struct:feet_unit"] = 1.0
        if (ALTITUDE_NUMBER_RANGE_REGEX.containsMatchIn(trimmed)) feats["struct:elev_num"] = 1.0
        if (ALTITUDE_KEYWORD_REGEX.containsMatchIn(combinedNorm)) feats["kw:elevation"] = 1.0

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

    fun stripLabelHeaderPrefix(text: String): String {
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

    fun extractFirstNumberString(text: String): String {
        val match = Regex("""(\d+(?:[.,]\d+)?)""").find(text) ?: return ""
        return match.groupValues[1].replace(',', '.')
    }

    fun levenshtein(a: String, b: String): Int {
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

    fun extractElevationValue(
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
            val bareNum = Regex("""\b([7-9]\d{2}|[12]\d{3}|3000)\b""").findAll(lineOnly)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toList()
            if (bareNum.size >= 2 && bareNum[1] >= bareNum[0]) {
                return "${bareNum[0]}–${bareNum[1]}m"
            } else if (bareNum.size == 1 && (bareNum[0] in 700..2019 || bareNum[0] in 2035..3000)) {
                return "${bareNum[0]}m"
            }
        }
        return ""
    }
}
