package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
import java.net.URI
import kotlin.math.abs
import kotlin.math.min

internal object CoffeeLensTextAndRulesHelper {

    fun containsWord(text: String, word: String): Boolean {
        return Regex("""(?i)\b${Regex.escape(word)}\b""").containsMatchIn(text)
    }

    fun editDistance(a: String, b: String): Int {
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

    fun normalizeMultilingualText(text: String): String {
        var result = text
            .replace('⁄', '/')
            .replace('／', '/')
            .replace(Regex("""(?i)\barab[l1]ca\b"""), "Arabica")
            .replace(Regex("""(?i)\b([1-3])[.,](\d{3})(?=\s*(?:m\b|masl\b|meters\b|m\.a\.s\.l\.?\b|[-–—/]\s*[1-3]))"""), "$1$2")
            .replace(Regex("""(?<=\d)[,'·•](?=\d)"""), ".")
            .replace(Regex("""(?i)\b(?:[h4][o0](?:al|ml|mi|ne|nl|ul)|h0\s*ml|4[o0]\s*(?:al|ml|mi|ne|nl|ul))\b"""), "40 ml")
            .replace(Regex("""(?i)(?<=[/|\\])\s*(?:40[aeiu]l|40m[1iI!])\b"""), " 40 ml")
            .replace(Regex("""(?i)(?<=[/|\\:–\-;\s])3[o0]\s*(?:soe|soc|sec|s)?(?=\s*(?:$|[/|\\:–\-;\s]))"""), "30 sec")
            .replace(Regex("""(?<=^|[/|\\:–\-;\s])([234])[oO](?=\s*(?:$|[/|\\:–\-;\s]|ml\b|sec\b|s\b))"""), "$10")
            .replace(Regex("""(?i)(?<=\d)\s*(?:soe|soc|seg|scc|secunde|secondi|segundos|secondes|sekunden|seconds|sec)\b"""), " sec")
            .replace(Regex("""(?i)(?<=\d)\s*(?:al|mi|me|ne|nl|md|ml)\b"""), " ml")
            .replace(Regex("""\b(1[7-9]|20)\s+(\d)(?=\s*[/|\\:–\-;\n])"""), "$1.$2")
            .replace(Regex("""(?<=^|[/|\\:–\-;\s])[Il]([789][.,]\d)(?=\s*(?:$|[/|\\:–\-;\s]|g\b))"""), "1$1")

        result = result.replace(Regex("""\b(1[7-9]\d|200)\s*(?=[/|\\:–\-;])""")) { match ->
            val v = match.groupValues[1]
            "${v.substring(0, 2)}.${v.substring(2)}"
        }
        return result
    }

    fun verifyActiveExtractionRules(
        rawText: String,
        parsed: ParsedLensResult
    ): ExtractionRulesVerification {
        fun checkField(
            fieldKey: String,
            ruleLabel: String,
            rawVal: String,
            unitSuffix: String,
            minVal: Double,
            maxVal: Double
        ): ExtractionRuleCheckItem {
            val cleaned = rawVal.trim().replace(",", ".")
            val numericStr = Regex("""(\d+(?:\.\d+)?)""").find(cleaned)?.groupValues?.get(1).orEmpty()
            val num = numericStr.toDoubleOrNull()
            return when {
                cleaned.isBlank() || num == null -> ExtractionRuleCheckItem(
                    fieldKey = fieldKey,
                    ruleLabel = ruleLabel,
                    detectedValue = "",
                    status = RuleMatchStatus.MISSING
                )
                num in minVal..maxVal -> ExtractionRuleCheckItem(
                    fieldKey = fieldKey,
                    ruleLabel = ruleLabel,
                    detectedValue = "$numericStr$unitSuffix",
                    status = RuleMatchStatus.MATCHED
                )
                else -> ExtractionRuleCheckItem(
                    fieldKey = fieldKey,
                    ruleLabel = ruleLabel,
                    detectedValue = "$numericStr$unitSuffix",
                    status = RuleMatchStatus.OUT_OF_RANGE
                )
            }
        }

        val items = listOf(
            checkField("dose", "17 – 20: Grams (Dose)", parsed.dose, "g", CoffeeLensParser.MIN_DOSE, CoffeeLensParser.MAX_DOSE),
            checkField("yield", "35 – 40: Milliliters (Yield)", parsed.yieldMl, "ml", CoffeeLensParser.MIN_YIELD, CoffeeLensParser.MAX_YIELD),
            checkField("time", "22 – 40: Seconds (Brew time)", parsed.time, "s", CoffeeLensParser.MIN_TIME, CoffeeLensParser.MAX_TIME),
            checkField("grind", "0.1 – 30.0: Grind settings", parsed.grindSetting, "", CoffeeLensParser.MIN_GRIND, CoffeeLensParser.MAX_GRIND)
        )

        val matchedDoubles = listOf(parsed.dose, parsed.yieldMl, parsed.time, parsed.grindSetting)
            .mapNotNull { it.trim().replace(",", ".").toDoubleOrNull() }
            .toSet()

        val ignoredCandidates = if (rawText.isBlank()) {
            emptyList()
        } else {
            val normalized = normalizeMultilingualText(rawText)
                .replace(Regex("""https?://\S+"""), " ")
                .replace(Regex("""(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:(?:19|20)?\d{2})(?![\d./-])"""), " ")
                .replace(Regex("""(?<![\d./-])(?:19|20)\d{2}[./-](?:0?[1-9]|1[0-2])[./-](?:0?[1-9]|[12]\d|3[01])(?![\d./-])"""), " ")
            Regex("""(?i)(?<![\d.])(\d{1,4}(?:\.\d{1,2})?)\s*(g|gr|ml|sec|s|m|masl|%)?(?![\d.])""")
                .findAll(normalized)
                .mapNotNull { m ->
                    val numStr = m.groupValues[1]
                    val unitStr = m.groupValues[2]
                    val d = numStr.toDoubleOrNull() ?: return@mapNotNull null
                    if (matchedDoubles.any { abs(it - d) < 0.001 }) return@mapNotNull null
                    "$numStr$unitStr".trim()
                }
                .distinct()
                .take(6)
                .toList()
        }

        return ExtractionRulesVerification(
            items = items,
            matchedCount = items.count { it.status == RuleMatchStatus.MATCHED },
            ignoredCandidates = ignoredCandidates
        )
    }

    fun isRoastDateLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        val header = LabelLanguageDictionary.matchLineAsHeader(trimmed)
        if (header?.field == CanonicalField.ROAST_DATE) return true

        val dateOnlyPattern1 = Regex("""(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:(?:19|20)?\d{2})(?![\d./-])""")
        val dateOnlyPattern2 = Regex("""(?<![\d./-])(?:19|20)\d{2}[./-](?:0?[1-9]|1[0-2])[./-](?:0?[1-9]|[12]\d|3[01])(?![\d./-])""")
        val dateMonthPattern1 = Regex("""(?i)\b\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|okt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?\s*\d{2,4}\b""")
        val dateMonthPattern2 = Regex("""(?i)\b(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?\s+\d{1,2},?\s+\d{2,4}\b""")

        val hasDate = dateOnlyPattern1.containsMatchIn(trimmed) ||
            dateOnlyPattern2.containsMatchIn(trimmed) ||
            dateMonthPattern1.containsMatchIn(trimmed) ||
            dateMonthPattern2.containsMatchIn(trimmed)

        val norm = SearchUtils.normalize(trimmed)
        val hasRoastDateKeyword = Regex("""\b(?:roast(?:ed|ing)?\s*(?:date|on)|data\s*(?:de\s*)?prajiri[i]?|prajit[ae]?\s*la|data\s*di\s*tostatura|tostato\s*il|fecha\s*de\s*tueste|tostado\s*el|date\s*de\s*torrefaction|torrefie\s*le|rostdatum|roestdatum|gerostet\s*am|data\s*da\s*torra|torrado\s*em|best\s*before|lot\s*date)\b""").containsMatchIn(norm)

        if (hasRoastDateKeyword && (hasDate || trimmed.length <= 45)) {
            return true
        }

        val strippedDateOnly = trimmed
            .replace(dateOnlyPattern1, "")
            .replace(dateOnlyPattern2, "")
            .replace(dateMonthPattern1, "")
            .replace(dateMonthPattern2, "")
            .replace(Regex("""[\s:=-]+"""), "")
        return strippedDateOnly.isEmpty()
    }

    fun stripNonRecipeNumericNoise(text: String): String {
        return text
            .replace(Regex("""(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:19|20)\d{2}(?![\d./-])"""), " ")
            .replace(Regex("""(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-]\d{2}(?![\d./-])"""), " ")
            .replace(Regex("""(?<![\d./-])(?:19|20)\d{2}[./-](?:0?[1-9]|1[0-2])[./-](?:0?[1-9]|[12]\d|3[01])(?![\d./-])"""), " ")
            .replace(Regex("""(?i)\b\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|[o0]ct|n[o0]v|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|[o0]kt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?\s*\d{2,4}\b"""), " ")
            .replace(Regex("""(?i)\b(?:jan|feb|mar|apr|may|jun|jul|aug|sep|[o0]ct|n[o0]v|dec)[a-z]*\.?\s+\d{1,2},?\s+\d{2,4}\b"""), " ")
            .replace(Regex("""(?i)\b\d{1,3}\s*(?:luni|lune|months?|zile|days?|ani|years?|ore|hours?)\b"""), " ")
            .replace(Regex("""(?i)\b(?:termen\s+de\s+valabilitate|perioada\s+de\s+odihna(?:\s+de\s+la\s+data\s+prajirii)?|data\s+prajirii)\b"""), " ")
            .replace(Regex("""(?i)\b[eéèê]xplore\b"""), " ")
            .replace(Regex("""(?i)\b(?:scor(?:e)?\s*sca|sca(?:\s*scor(?:e)?)?|cupping\s*scor(?:e)?|punctaj)\s*[:=]?\s*\d{2,3}(?:\.\d+)?\b"""), " ")
            .replace(Regex("""(?i)\b100\s*%\s*arabica\b"""), " ")
            .replace(Regex("""(?i)\b\d{3,4}\s*[-–—]\s*\d{3,4}\s*(?:m|masl|meters)\b"""), " ")
            .replace(Regex("""(?i)\b\d{3,4}\s*(?:m|masl|meters)\b"""), " ")
            .replace(Regex("""(?i)\b(?:boabe\s*/\s*)?(?:100|150|200|227|250|340|400|500|750|1000)\s*(?:g(?:e)?|gr)\b"""), " ")
            .replace(Regex("""(?i)\b\d+(?:\.\d+)?\s*(?:gr|kg)\b"""), " ")
            .replace(Regex("""(?i)(?:water\s*temp\w*|temperatura\w*|temp)\s*[:=]?\s*\d{2,3}(?:\.\d{1,2})?\s*(?:°?\s*[CKF])?\b"""), " ")
            .replace(Regex("""(?i)(?<![\d.])\d{2,3}(?:\.\d{1,2})?\s*(?:°\s*[CF]|°|K\b)"""), " ")
            .replace(Regex("""\b\d{6,}\b"""), " ")
    }

    fun normalizeValidHttpUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('.', ',', ';', ')', '>', '"', '\'')
        if (trimmed.isBlank()) return ""
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> "http://" + trimmed.substring(7)
            trimmed.startsWith("www.", ignoreCase = true) -> "https://$trimmed"
            trimmed.contains("://") -> return ""
            else -> return ""
        }
        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase() ?: return ""
            val host = uri.host?.trim().orEmpty()
            if ((scheme == "http" || scheme == "https") && host.contains('.')) {
                withScheme
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun detectPassportUrl(fullText: String): String {
        val urlRegex = Regex("""(?i)\b(https?://[^\s<>"{}|\\^`\[\]]+|[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)+/[^\s<>"{}|\\^`\[\]]+)""")
        for (urlMatch in urlRegex.findAll(fullText)) {
            val raw = urlMatch.groupValues[1].trimEnd('.', ',', ';', ')', '>', '"', '\'')
            val candidate = if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                raw
            } else {
                "https://$raw"
            }
            val normalized = normalizeValidHttpUrl(candidate)
            if (normalized.isNotBlank()) return normalized
        }
        return ""
    }

    fun cleanAgainstTrailingHeaders(raw: String): String {
        val s = raw.trim()
        val cutRegex = Regex("""(?i)\b(?:processing|procesare|process|lavorazione|proceso|traitement|aufbereitung|variet(?:y|al|ate|a|ad|e)|altitud(?:e|ine|)|grower|cultivator|roast(?:ing)?\s+profile|roast\s+level|roast\s+date|data\s+prajirii|profil\w*)\b.*""")
        return s.replace(cutRegex, "").trim().trim('/', '-', ':', '·', ',').trim()
    }

    fun stripInlineProcessVarietyAltitude(raw: String): String {
        val cutRegex = Regex("""(?i)\b(?:washed|natural|honey|anaerobic|double\s+washed|fully\s+washed|thermal\w*|geisha|bourbon|heirloom|caturra|milenio|\d{3,4}\s*m\b).*""")
        return raw.replace(cutRegex, "").trim().trim(',', '-', '/', '·').trim()
    }

    fun cleanRegionValue(region: String): String {
        if (region.isBlank()) return ""
        val cleaned = CoffeeDataScanner.cleanZoneWord(region)
        if (LabelLanguageDictionary.matchHeaderPhrase(cleaned) != null) return ""
        if (LabelLanguageDictionary.containsMultipleHeaderKeywords(cleaned).isNotEmpty()) return ""
        val hasLetters = cleaned.any { it.isLetter() }
        if (hasLetters && cleaned == cleaned.uppercase() && cleaned.length > 3) {
            return cleaned.split(" ").joinToString(" ") { word ->
                if (word.length <= 2) word else word.lowercase().replaceFirstChar { it.titlecase() }
            }
        }
        return cleaned
    }

    fun cleanNameAgainstRegion(
        name: String,
        region: String,
        country: String = "",
        contextText: String = ""
    ): String {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return ""
        val normName = SearchUtils.normalize(trimmed)
        val regTokens = buildList {
            if (region.isNotBlank()) {
                addAll(region.split(Regex("""[,·/|]""")).map { it.trim() }.filter { it.length >= 4 })
            }
            if (country.isNotBlank() && contextText.isNotBlank()) {
                CoffeeCountries.regionsForCountry(country).forEach { regInfo ->
                    regInfo.allNames().filter { it.length >= 4 }.forEach { alias ->
                        if (containsWord(contextText, alias)) {
                            add(alias)
                        }
                    }
                }
            }
        }.distinct()
        for (rt in regTokens) {
            val normRt = SearchUtils.normalize(rt)
            if (normName != normRt && abs(normName.length - normRt.length) <= 2) {
                if (editDistance(normName, normRt) <= 2) {
                    return rt
                }
            }
        }
        return trimmed
    }
}
