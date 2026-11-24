package com.example.data.lens

import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
import com.example.util.TempUnitHelper
import kotlin.math.abs
import kotlin.math.min

data class RecipeCandidate(
    val orderLabel: String,
    val fieldsOrder: List<BrewParamField>,
    val dose: String,
    val grind: String,
    val yieldMl: String,
    val time: String
)

enum class RuleMatchStatus {
    MATCHED,
    OUT_OF_RANGE,
    MISSING
}

data class ExtractionRuleCheckItem(
    val fieldKey: String,
    val ruleLabel: String,
    val detectedValue: String,
    val status: RuleMatchStatus
)

data class ExtractionRulesVerification(
    val items: List<ExtractionRuleCheckItem>,
    val matchedCount: Int,
    val ignoredCandidates: List<String>
)

data class ParsedLensResult(
    val rawText: String = "",
    val roaster: String = "",
    val name: String = "",
    val originCountry: String = "",
    val originZone: String = "", // Represents Region
    val farm: String = "",
    val altitude: String = "",
    val origin: String = "",
    val process: String = "",
    val variety: String = "",
    val notes: String = "",
    val dose: String = "",
    val yieldMl: String = "",
    val time: String = "",
    val grindSetting: String = "",
    val waterTemp: String = "",
    val passportUrl: String = "",
    val grinder: String = "",
    val grinderType: String = "Original",
    val grinderUpgrade: String = "",
    val machine: String = "",
    val roast: String = "",
    val roastLevel: String = "",
    val roastDate: String = "",
    val recipeNeedsCheck: Boolean = false,
    val recipeAppliedOrder: String = "",
    val recipeAlternatives: List<RecipeCandidate> = emptyList()
) {
    fun hasAnyDetectedData(): Boolean {
        return roaster.isNotBlank() ||
            name.isNotBlank() ||
            originCountry.isNotBlank() ||
            originZone.isNotBlank() ||
            farm.isNotBlank() ||
            altitude.isNotBlank() ||
            process.isNotBlank() ||
            variety.isNotBlank() ||
            notes.isNotBlank() ||
            roast.isNotBlank() ||
            roastLevel.isNotBlank() ||
            roastDate.isNotBlank() ||
            dose.isNotBlank() ||
            yieldMl.isNotBlank() ||
            time.isNotBlank() ||
            grindSetting.isNotBlank() ||
            waterTemp.isNotBlank() ||
            passportUrl.isNotBlank()
    }
}

object CoffeeLensParser {

    // Strict recipe ranges
    const val MIN_DOSE = 17.0
    const val MAX_DOSE = 20.0
    const val MIN_YIELD = 35.0
    const val MAX_YIELD = 40.0
    const val MIN_TIME = 22.0
    const val MAX_TIME = 40.0
    const val MIN_GRIND = 0.1
    const val MAX_GRIND = 30.0

    private data class ExtractedRecipe(
        val dose: String = "",
        val grind: String = "",
        val yield: String = "",
        val time: String = "",
        val needsCheck: Boolean = false,
        val appliedOrder: String = "",
        val alternatives: List<RecipeCandidate> = emptyList()
    )

    private val KNOWN_ROASTERS = listOf(
        "Morra Origini", "Morra", "Dropshoot", "Guido", "Mabo", "MaiMu",
        "Corretto", "Manhattan", "Nomonym", "Sloane", "Olivo Coffee Culture", "Pressco",
        "Arusha", "Suno", "Kintsu", "Maison du caffee", "Meron", "Merom", "Evoque"
    )

    private val GENERIC_DOMAIN_HOSTS = setOf(
        "google", "instagram", "facebook", "fb", "youtube", "youtu", "tiktok", "twitter",
        "x", "linktr", "bit", "qrco", "qr", "tinyurl", "cafeo"
    )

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

    private val NON_NAME_EXCLUSION_PHRASES = setOf(
        "explore", "single origin", "cafea de specialitate", "specialty coffee", "speciality coffee",
        "filter roast", "espresso roast", "aciditate", "acidity", "perioada de odihna",
        "termen de valabilitate", "scor sca", "sca",
        "whole bean", "boabe", "boabe 250gr", "250gr", "500gr", "1000gr",
        "100 arabica", "arabica", "coffee roasters", "coffee rosters", "cof fee roasters",
        "roasters", "rosters", "roaster", "roster",
        "roastery", "coffee roastery", "coffee co", "coffee company", "net weight", "greutate neta", "cantitate neta",
        "roasting profile", "profil prajire", "profil de prajire", "tasting notes",
        "filter", "espresso", "moka", "moka pot", "ibrik", "ibric", "omni",
        "medium roast", "light roast", "dark roast", "medium", "light", "dark", "medie", "mediu",
        "roasted coffee", "cafea prajita", "cafea proaspat prajita", "freshly roasted"
    )

    /**
     * Normalizes decimal commas/apostrophes inside single numbers, protects 4-digit altitudes,
     * and fixes common OCR unit/handwriting typos ("40al" / "hoal" -> "40 ml", "30soc" -> "30 sec").
     */
    fun normalizeMultilingualText(text: String): String {
        var result = text
            // Normalize unicode fraction/fullwidth slashes commonly read in handwriting
            .replace('⁄', '/')
            .replace('／', '/')
            // Fix common serif OCR glyph confusions
            .replace(Regex("""(?i)\barab[l1]ca\b"""), "Arabica")
            // Protect 4-digit altitude thousand separators (e.g. 1,700-1,850m or 1.800 m -> 1700-1850m)
            .replace(Regex("""(?i)\b([1-3])[.,](\d{3})(?=\s*(?:m\b|masl\b|meters\b|m\.a\.s\.l\.?\b|[-–—/]\s*[1-3]))"""), "$1$2")
            // Convert comma/apostrophe/middot ONLY when tightly flanked by digits
            .replace(Regex("""(?<=\d)[,'·•](?=\d)"""), ".")
            // Normalize handwritten "40ml" OCR misreads such as "hoal", "h0al", "homl", "4oal", "4oml"
            .replace(Regex("""(?i)\b(?:[h4][o0](?:al|ml|mi|ne|nl|ul)|h0\s*ml|4[o0]\s*(?:al|ml|mi|ne|nl|ul))\b"""), "40 ml")
            .replace(Regex("""(?i)(?<=[/|\\])\s*(?:40[aeiu]l|40m[1iI!])\b"""), " 40 ml")
            // Normalize handwritten "30sec" / "20" / "30" / "40" OCR O->0 inside recipe separators
            .replace(Regex("""(?i)(?<=[/|\\:–\-;\s])3[o0]\s*(?:soe|soc|sec|s)?(?=\s*(?:$|[/|\\:–\-;\s]))"""), "30 sec")
            .replace(Regex("""(?<=^|[/|\\:–\-;\s])([234])[oO](?=\s*(?:$|[/|\\:–\-;\s]|ml\b|sec\b|s\b))"""), "$10")
            .replace(Regex("""(?i)(?<=\d)\s*(?:soe|soc|seg|scc|secunde|secondi|segundos|secondes|sekunden|seconds|sec)\b"""), " sec")
            .replace(Regex("""(?i)(?<=\d)\s*(?:al|mi|me|ne|nl|md|ml)\b"""), " ml")
            // Normalize handwritten spaced dose or leading I/l->1 before separator (e.g. "18 2 /" or "I8.2 /")
            .replace(Regex("""\b(1[7-9]|20)\s+(\d)(?=\s*[/|\\:–\-;\n])"""), "$1.$2")
            .replace(Regex("""(?<=^|[/|\\:–\-;\s])[Il]([789][.,]\d)(?=\s*(?:$|[/|\\:–\-;\s]|g\b))"""), "1$1")

        // Normalize 3-digit handwriting dose missing a decimal point (e.g. "182 /" -> "18.2 /")
        result = result.replace(Regex("""\b(1[7-9]\d|200)\s*(?=[/|\\:–\-;])""")) { match ->
            val v = match.groupValues[1]
            "${v.substring(0, 2)}.${v.substring(2)}"
        }
        return result
    }

    /**
     * Verifies scanned or handwritten label text and current [ParsedLensResult]
     * against the 4 Active Label Extraction Rules (Dose 17–20g, Yield 35–40ml,
     * Time 22–40s, Grind 0.1–30.0) and reports any ignored numeric candidates.
     */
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
            checkField("dose", "17 – 20: Grams (Dose)", parsed.dose, "g", MIN_DOSE, MAX_DOSE),
            checkField("yield", "35 – 40: Milliliters (Yield)", parsed.yieldMl, "ml", MIN_YIELD, MAX_YIELD),
            checkField("time", "22 – 40: Seconds (Brew time)", parsed.time, "s", MIN_TIME, MAX_TIME),
            checkField("grind", "0.1 – 30.0: Grind settings", parsed.grindSetting, "", MIN_GRIND, MAX_GRIND)
        )

        val matchedDoubles = listOf(parsed.dose, parsed.yieldMl, parsed.time, parsed.grindSetting)
            .mapNotNull { it.trim().replace(",", ".").toDoubleOrNull() }
            .toSet()

        val ignoredCandidates = if (rawText.isBlank()) {
            emptyList()
        } else {
            val normalized = normalizeMultilingualText(rawText)
                // Remove calendar dates and URLs before listing ignored numbers
                .replace(Regex("""https?://\S+"""), " ")
                .replace(Regex("""(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:(?:19|20)?\d{2})(?![\d./-])"""), " ")
                .replace(Regex("""(?<![\d./-])(?:19|20)\d{2}[./-](?:0?[1-9]|1[0-2])[./-](?:0?[1-9]|[12]\d|3[01])(?![\d./-])"""), " ")
            Regex("""(?i)(?<![\d.])(\d{1,4}(?:\.\d{1,2})?)\s*(g|gr|ml|sec|s|m|masl|%)?(?![\d.])""")
                .findAll(normalized)
                .mapNotNull { m ->
                    val numStr = m.groupValues[1]
                    val unitStr = m.groupValues[2]
                    val d = numStr.toDoubleOrNull() ?: return@mapNotNull null
                    if (matchedDoubles.any { kotlin.math.abs(it - d) < 0.001 }) return@mapNotNull null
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

    fun parsePages(
        pages: List<OcrScanPage>,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList(),
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        val validPages = pages.filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        if (validPages.isEmpty()) return ParsedLensResult()
        if (validPages.size == 1) {
            return parseSinglePageInternal(validPages[0], knownRoasters, existingCoffees, preferredRecipeOrder, customModel)
        }

        val combinedText = validPages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        val individualResults = validPages.map {
            parseSinglePageInternal(it, knownRoasters, emptyList(), preferredRecipeOrder, customModel)
        }
        val combinedResult = parse(combinedText, knownRoasters, emptyList(), preferredRecipeOrder, customModel)

        var merged = individualResults.first()
        for (indiv in individualResults.drop(1)) {
            val rawCountry = merged.originCountry.ifBlank { indiv.originCountry }.ifBlank { combinedResult.originCountry }
            val rawZone = pickBetterRegion(merged.originZone, indiv.originZone, combinedResult.originZone)
            val hasCustomTrainedRegion = rawZone.isNotBlank() && (indiv.originZone.isNotBlank() || merged.originZone.isNotBlank()) &&
                customModel?.getTrainedExamples()?.any { it.target == CustomLabelTarget.REGION } == true
            val (resolvedCountry, resolvedZone) = resolveCountryAndRegionAllowingCustom(
                rawCountry,
                rawZone,
                explicitOriginOrRegion = hasCustomTrainedRegion
            )
            val nextCountry = resolvedCountry.ifBlank {
                if (rawCountry.isNotBlank() && customModel?.hasCustomOriginCountryValue(rawCountry) == true) rawCountry else ""
            }
            val nextZone = resolvedZone.ifBlank {
                if (hasCustomTrainedRegion) CoffeeCountries.cleanTitleCasePlace(rawZone).ifBlank { rawZone } else ""
            }
            val nextFarm = merged.farm.ifBlank { indiv.farm }.ifBlank { combinedResult.farm }
            val nextOrigin = buildOriginString(nextCountry, nextZone, nextFarm, merged.origin.ifBlank { indiv.origin })

            val nextName = pickBetterName(merged.name, indiv.name, combinedResult.name, nextCountry, nextZone)

            val hasMergedRecipe = merged.dose.isNotBlank() || merged.yieldMl.isNotBlank() ||
                merged.time.isNotBlank() || merged.grindSetting.isNotBlank()
            val hasIndivRecipe = indiv.dose.isNotBlank() || indiv.yieldMl.isNotBlank() ||
                indiv.time.isNotBlank() || indiv.grindSetting.isNotBlank()
            val recipeFrom = when {
                hasMergedRecipe -> merged
                hasIndivRecipe -> indiv
                else -> combinedResult
            }

            merged = merged.copy(
                rawText = combinedText,
                roaster = merged.roaster.ifBlank { indiv.roaster }.ifBlank { combinedResult.roaster },
                name = cleanNameAgainstRegion(nextName, nextZone, nextCountry, combinedText),
                originCountry = nextCountry,
                originZone = nextZone,
                farm = nextFarm,
                altitude = merged.altitude.ifBlank { indiv.altitude }.ifBlank { combinedResult.altitude },
                origin = nextOrigin,
                process = merged.process.ifBlank { indiv.process }.ifBlank { combinedResult.process },
                variety = merged.variety.ifBlank { indiv.variety }.ifBlank { combinedResult.variety },
                notes = merged.notes.ifBlank { indiv.notes }.ifBlank { combinedResult.notes },
                dose = merged.dose.ifBlank { indiv.dose }.ifBlank { combinedResult.dose },
                yieldMl = merged.yieldMl.ifBlank { indiv.yieldMl }.ifBlank { combinedResult.yieldMl },
                time = merged.time.ifBlank { indiv.time }.ifBlank { combinedResult.time },
                grindSetting = merged.grindSetting.ifBlank { indiv.grindSetting }.ifBlank { combinedResult.grindSetting },
                recipeNeedsCheck = recipeFrom.recipeNeedsCheck,
                recipeAppliedOrder = recipeFrom.recipeAppliedOrder,
                recipeAlternatives = recipeFrom.recipeAlternatives,
                waterTemp = merged.waterTemp.ifBlank { indiv.waterTemp }.ifBlank { combinedResult.waterTemp },
                passportUrl = normalizeValidHttpUrl(merged.passportUrl.ifBlank { indiv.passportUrl }.ifBlank { combinedResult.passportUrl }),
                grinderType = if (merged.grinderType != "Original") merged.grinderType else if (indiv.grinderType != "Original") indiv.grinderType else combinedResult.grinderType,
                grinderUpgrade = merged.grinderUpgrade.ifBlank { indiv.grinderUpgrade }.ifBlank { combinedResult.grinderUpgrade },
                roast = merged.roast.ifBlank { indiv.roast }.ifBlank { combinedResult.roast },
                roastLevel = merged.roastLevel.ifBlank { indiv.roastLevel }.ifBlank { combinedResult.roastLevel },
                roastDate = merged.roastDate.ifBlank { indiv.roastDate }.ifBlank { combinedResult.roastDate }
            )
        }

        val mergedRawCountry = merged.originCountry.ifBlank { combinedResult.originCountry }
        val mergedRawZone = pickBetterRegion(merged.originZone, combinedResult.originZone, "")
        val hasCustomTrainedFinalRegion = mergedRawZone.isNotBlank() &&
            customModel?.getTrainedExamples()?.any { it.target == CustomLabelTarget.REGION } == true
        val (resolvedFinalCountry, resolvedFinalZone) = resolveCountryAndRegionAllowingCustom(
            mergedRawCountry,
            mergedRawZone,
            explicitOriginOrRegion = hasCustomTrainedFinalRegion
        )
        val finalCountry = resolvedFinalCountry.ifBlank {
            if (mergedRawCountry.isNotBlank() && customModel?.hasCustomOriginCountryValue(mergedRawCountry) == true) mergedRawCountry else ""
        }
        val finalZone = resolvedFinalZone.ifBlank {
            if (hasCustomTrainedFinalRegion) CoffeeCountries.cleanTitleCasePlace(mergedRawZone).ifBlank { mergedRawZone } else ""
        }
        val finalFarm = merged.farm.ifBlank { combinedResult.farm }
        val finalName = cleanNameAgainstRegion(
            merged.name.ifBlank { combinedResult.name },
            finalZone,
            finalCountry,
            combinedText
        )

        val preLib = merged.copy(
            rawText = combinedText,
            roaster = merged.roaster.ifBlank { combinedResult.roaster },
            name = finalName,
            originCountry = finalCountry,
            originZone = finalZone,
            farm = finalFarm,
            altitude = merged.altitude.ifBlank { combinedResult.altitude },
            origin = buildOriginString(finalCountry, finalZone, finalFarm, merged.origin.ifBlank { combinedResult.origin }),
            process = merged.process.ifBlank { combinedResult.process },
            variety = merged.variety.ifBlank { combinedResult.variety },
            notes = merged.notes.ifBlank { combinedResult.notes },
            dose = merged.dose.ifBlank { combinedResult.dose },
            yieldMl = merged.yieldMl.ifBlank { combinedResult.yieldMl },
            time = merged.time.ifBlank { combinedResult.time },
            grindSetting = merged.grindSetting.ifBlank { combinedResult.grindSetting },
            waterTemp = merged.waterTemp.ifBlank { combinedResult.waterTemp },
            passportUrl = normalizeValidHttpUrl(merged.passportUrl.ifBlank { combinedResult.passportUrl }),
            roast = merged.roast.ifBlank { combinedResult.roast },
            roastLevel = merged.roastLevel.ifBlank { combinedResult.roastLevel },
            roastDate = merged.roastDate.ifBlank { combinedResult.roastDate }
        )

        return applyExistingLibraryAutocomplete(preLib, combinedText, existingCoffees)
    }

    fun parse(
        text: String,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList(),
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        if (text.isBlank()) return ParsedLensResult()
        val page = OcrScanPage(text = text)
        return parseSinglePageInternal(page, knownRoasters, existingCoffees, preferredRecipeOrder, customModel)
    }

    fun parseMultipleSides(
        texts: List<String>,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList(),
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        val pages = texts.map { it.trim() }.filter { it.isNotEmpty() }.map { OcrScanPage(text = it) }
        return parsePages(pages, knownRoasters, existingCoffees, preferredRecipeOrder, customModel)
    }

    fun mergeGeminiAndOcr(
        gemini: ParsedLensResult,
        ocr: ParsedLensResult,
        rawText: String,
        barcodeUrl: String = "",
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER
    ): ParsedLensResult {
        val rawCountry = gemini.originCountry.ifBlank { ocr.originCountry }
        val rawZone = pickBetterRegion(gemini.originZone, ocr.originZone, "")
        // Never allow Gemini to register an unprinted invented subregion (like "Gisagara Dahwe") as custom
        val (atlasCountry, resolvedZone) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawZone)
        val resolvedCountry = atlasCountry.ifBlank {
            if (gemini.originCountry.isBlank() && ocr.originCountry.isNotBlank()) ocr.originCountry else ""
        }
        val finalZone = if (resolvedZone.isNotBlank()) {
            resolvedZone
        } else {
            // Keep OCR/custom-trained zone if rawText contains it cleanly or it came from OCR model
            val ocrZone = ocr.originZone
            if (ocrZone.isNotBlank() && (rawText.contains(ocrZone, ignoreCase = true) || gemini.originZone.isBlank()) &&
                CoffeeCountries.isValidCustomPlaceName(ocrZone)
            ) {
                ocrZone
            } else {
                ""
            }
        }
        val farm = gemini.farm.ifBlank { ocr.farm }
        val sanitizedGeminiRoaster = if (LabelLanguageDictionary.isGenericRoasterPhrase(gemini.roaster)) {
            ""
        } else {
            LabelLanguageDictionary.stripGenericRoasterSuffix(gemini.roaster)
        }
        val verifiedGeminiRoaster = verifyGeminiRoasterAgainstRawText(
            geminiRoaster = sanitizedGeminiRoaster,
            ocrRoaster = ocr.roaster,
            rawText = rawText
        )
        val roaster = verifiedGeminiRoaster.ifBlank { ocr.roaster }

        fun isInvalidCoffeeName(cand: String): Boolean {
            val trimmed = cand.trim()
            if (trimmed.isBlank()) return true
            if (isRecipeMashupOrExploreJunk(trimmed)) return true
            if (!Regex("""\p{L}{2,}""").containsMatchIn(trimmed)) return true
            if (Regex("""\b\d+(?:[.,]\d+)?\b""").findAll(trimmed).count() >= 3) return true
            val normCand = SearchUtils.normalize(trimmed)
            if (normCand == "100 arabica" || normCand == "arabica") return true
            if (normCand.contains("scor sca") || normCand.startsWith("sca ")) return true
            if (LabelLanguageDictionary.containsGenericRoasterPhrase(trimmed)) return true
            if (roaster.isNotBlank() && SearchUtils.normalize(roaster) == normCand) return true
            return false
        }
        val rawBestName = when {
            !isInvalidCoffeeName(gemini.name) -> gemini.name
            !isInvalidCoffeeName(ocr.name) -> ocr.name
            finalZone.isNotBlank() -> finalZone
            else -> resolvedCountry
        }
        val candidateName = cleanNameAgainstRegion(
            rawBestName,
            finalZone,
            resolvedCountry,
            rawText.ifBlank { ocr.rawText }
        )
        val validPassport = normalizeValidHttpUrl(
            barcodeUrl.ifBlank { ocr.passportUrl }.ifBlank { gemini.passportUrl }
        )
        val validTemp = TempUnitHelper.parseLabelTemperatureToCelsius(gemini.waterTemp, hasTempHeader = gemini.waterTemp.isNotBlank())
            .ifBlank { ocr.waterTemp }
        val validRoast = gemini.roast.takeIf {
            it in listOf("Espresso", "Filter", "Moka pot", "Ibrik", "Omni")
        }.orEmpty().ifBlank { ocr.roast }
        val validRoastLevel = gemini.roastLevel.ifBlank { ocr.roastLevel }

        val geminiCompleteRecipe = gemini.dose.isNotBlank() && gemini.yieldMl.isNotBlank() &&
            gemini.time.isNotBlank() && gemini.grindSetting.isNotBlank()

        var finalDose = gemini.dose.ifBlank { ocr.dose }
        var finalYield = gemini.yieldMl.ifBlank { ocr.yieldMl }
        var finalTime = gemini.time.ifBlank { ocr.time }
        var finalGrind = gemini.grindSetting.ifBlank { ocr.grindSetting }

        val needsFallbackHw = finalDose.isBlank() || finalYield.isBlank() ||
            finalTime.isBlank() || finalGrind.isBlank()
        val fallbackHandwritten = if (needsFallbackHw && rawText.isNotBlank()) {
            val cleanForRecipe = stripNonRecipeNumericNoise(normalizeMultilingualText(rawText))
            extractHandwrittenOrSlashRecipe(cleanForRecipe, preferredRecipeOrder)
        } else null

        if (finalDose.isBlank()) finalDose = fallbackHandwritten?.dose.orEmpty()
        if (finalYield.isBlank()) finalYield = fallbackHandwritten?.yield.orEmpty()
        if (finalTime.isBlank()) finalTime = fallbackHandwritten?.time.orEmpty()
        if (finalGrind.isBlank()) finalGrind = fallbackHandwritten?.grind.orEmpty()

        val preserveOcrCheck = !geminiCompleteRecipe && (ocr.recipeNeedsCheck || fallbackHandwritten?.needsCheck == true)

        return ParsedLensResult(
            rawText = rawText.ifBlank { ocr.rawText },
            roaster = roaster,
            name = candidateName,
            originCountry = resolvedCountry,
            originZone = finalZone,
            farm = farm,
            altitude = gemini.altitude.ifBlank { ocr.altitude },
            origin = buildOriginString(resolvedCountry, finalZone, farm, ""),
            process = gemini.process.ifBlank { ocr.process },
            variety = gemini.variety.ifBlank { ocr.variety },
            notes = gemini.notes.ifBlank { ocr.notes },
            dose = finalDose,
            yieldMl = finalYield,
            time = finalTime,
            grindSetting = finalGrind,
            waterTemp = validTemp,
            passportUrl = validPassport,
            grinder = ocr.grinder,
            grinderType = ocr.grinderType,
            grinderUpgrade = ocr.grinderUpgrade,
            machine = ocr.machine,
            roast = validRoast,
            roastLevel = validRoastLevel,
            roastDate = gemini.roastDate.ifBlank { ocr.roastDate },
            recipeNeedsCheck = preserveOcrCheck,
            recipeAppliedOrder = if (preserveOcrCheck) ocr.recipeAppliedOrder.ifBlank { fallbackHandwritten?.appliedOrder.orEmpty() } else "",
            recipeAlternatives = if (preserveOcrCheck) ocr.recipeAlternatives.ifEmpty { fallbackHandwritten?.alternatives.orEmpty() } else emptyList()
        )
    }

    private fun parseSinglePageInternal(
        page: OcrScanPage,
        knownRoasters: List<String>,
        existingCoffees: List<CoffeeWithRecipes>,
        preferredRecipeOrder: List<BrewParamField>,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        val text = page.text
        if (text.isBlank()) {
            return if (page.barcodeUrl.isNotBlank()) ParsedLensResult(passportUrl = page.barcodeUrl) else ParsedLensResult()
        }

        val normalizedText = normalizeMultilingualText(text)
        val lines = normalizedText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fullText = normalizedText.replace("\n", " ")

        val spatialFields = if (page.lines.isNotEmpty()) {
            val normalizedBoxes = page.lines.map { box ->
                box.copy(text = normalizeMultilingualText(box.text))
            }
            LabelLanguageDictionary.extractFieldsFromSpatialBlocks(normalizedBoxes)
        } else {
            emptyMap()
        }

        // Completely ignore roast date lines/phrases during Lens scan parsing
        val filteredLines = lines.filterNot { isRoastDateLine(it) }
        val effectiveLines = if (filteredLines.isNotEmpty()) filteredLines else lines
        val filteredFullText = effectiveLines.joinToString(" ")

        val allRoasterCandidates = (knownRoasters + KNOWN_ROASTERS)
            .distinct()
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }

        val activeModel = customModel ?: CoffeeLabelCustomModel.createInMemoryForTest()

        val ruleRoaster = detectRoaster(
            fullText = filteredFullText,
            lines = effectiveLines,
            pageLines = page.lines,
            spatialFields = spatialFields,
            allRoasterCandidates = allRoasterCandidates
        )
        val modelRoasterPrediction = activeModel.predictField(CustomLabelTarget.ROASTER, page)
        val detectedRoaster = if (modelRoasterPrediction != null &&
            (ruleRoaster.isBlank() || modelRoasterPrediction.matchedByCustomTraining)
        ) {
            modelRoasterPrediction.extractedValue
        } else {
            ruleRoaster
        }

        val ruleProcess = detectProcess(lines = effectiveLines, spatialFields = spatialFields)
        val modelProcessPrediction = activeModel.predictField(CustomLabelTarget.PROCESS, page)
        val detectedProcess = if (modelProcessPrediction != null &&
            (ruleProcess.isBlank() || modelProcessPrediction.matchedByCustomTraining)
        ) {
            modelProcessPrediction.extractedValue
        } else {
            ruleProcess
        }

        val ruleVariety = detectVariety(
            fullText = filteredFullText,
            lines = effectiveLines,
            spatialFields = spatialFields
        )
        val modelVarietyPrediction = activeModel.predictField(CustomLabelTarget.VARIETY, page)
        val detectedVariety = if (modelVarietyPrediction != null &&
            (ruleVariety.isBlank() || modelVarietyPrediction.matchedByCustomTraining)
        ) {
            modelVarietyPrediction.extractedValue
        } else {
            ruleVariety
        }

        val originResult = detectOriginCountryAndRegion(
            fullText = filteredFullText,
            lines = effectiveLines,
            spatialFields = spatialFields,
            detectedRoaster = detectedRoaster,
            detectedProcess = detectedProcess,
            detectedVariety = detectedVariety
        )
        val modelCountryPrediction = activeModel.predictOriginCountry(page)
        val modelRegionPrediction = activeModel.predictRegion(page)

        var detectedCountry = if (modelCountryPrediction != null &&
            (originResult.country.isBlank() || modelCountryPrediction.matchedByCustomTraining)
        ) {
            modelCountryPrediction.extractedValue
        } else {
            originResult.country
        }
        var detectedRegion = if (modelRegionPrediction != null &&
            (originResult.region.isBlank() || modelRegionPrediction.matchedByCustomTraining)
        ) {
            modelRegionPrediction.extractedValue
        } else {
            originResult.region
        }
        if (detectedCountry.isBlank() && detectedRegion.isNotBlank()) {
            CoffeeCountries.findCountryAndRegionAcrossAtlas(detectedRegion)?.let { (cInfo, canonReg) ->
                detectedCountry = cInfo.canonicalName
                detectedRegion = canonReg
            }
        }
        if (detectedCountry.isNotBlank() && detectedRegion.isNotBlank()) {
            val canon = CoffeeCountries.resolveCanonicalRegionForCountry(detectedCountry, detectedRegion)
            if (canon.isNotBlank() &&
                (modelRegionPrediction?.matchedByCustomTraining != true ||
                    SearchUtils.normalize(canon) == SearchUtils.normalize(detectedRegion))
            ) {
                detectedRegion = canon
            } else if (modelRegionPrediction != null && modelRegionPrediction.matchedByCustomTraining) {
                CoffeeCountries.registerCustomRegion(detectedCountry, detectedRegion)?.second?.let {
                    detectedRegion = it
                }
            }
        }

        val ruleFarm = detectProducerOrFarm(
            lines = effectiveLines,
            spatialFields = spatialFields
        )
        val modelFarmPrediction = activeModel.predictField(CustomLabelTarget.FARM, page)
        val detectedFarm = if (modelFarmPrediction != null &&
            (ruleFarm.isBlank() || modelFarmPrediction.matchedByCustomTraining)
        ) {
            modelFarmPrediction.extractedValue
        } else {
            ruleFarm
        }

        // Never autofill altitude from Atlas; extract from label + custom ML Kit model
        val spatialAltitude = spatialFields[CanonicalField.ALTITUDE].orEmpty()
        val ruleAltitude = if (spatialAltitude.isNotBlank()) {
            CoffeeDataScanner.extractAltitude(normalizeMultilingualText(spatialAltitude)).first
                .ifBlank { CoffeeDataScanner.extractAltitude(filteredFullText).first }
        } else {
            CoffeeDataScanner.extractAltitude(filteredFullText).first
        }
        val modelElevationPrediction = activeModel.predictElevation(page)
        val detectedAltitude = ruleAltitude.ifBlank {
            modelElevationPrediction?.extractedValue.orEmpty()
        }

        val detectedRoastDate = extractRoastDate(
            lines = lines,
            spatialFields = spatialFields,
            page = page,
            customModel = activeModel
        )

        var grinderType = "Original"
        var grinderUpgrade = ""
        if (containsWord(filteredFullText, "upgrade") || containsWord(filteredFullText, "ssp") ||
            containsWord(filteredFullText, "with sita") || containsWord(filteredFullText, "burrs")
        ) {
            grinderType = "Upgrade"
            grinderUpgrade = when {
                containsWord(filteredFullText, "ssp") -> "SSP Burrs"
                containsWord(filteredFullText, "sita") -> "With sita"
                else -> "Upgraded"
            }
        }

        val detectedRoast = detectRoastProfile(effectiveLines, filteredFullText, spatialFields)
        val ruleRoastLevel = detectRoastLevel(effectiveLines, spatialFields)
        val modelRoastLevelPrediction = activeModel.predictField(CustomLabelTarget.ROAST_LEVEL, page)
        val detectedRoastLevel = if (modelRoastLevelPrediction != null &&
            (ruleRoastLevel.isBlank() || modelRoastLevelPrediction.matchedByCustomTraining)
        ) {
            modelRoastLevelPrediction.extractedValue
        } else {
            ruleRoastLevel
        }

        val recipe = extractStrictRecipeNumbers(filteredFullText, spatialFields, preferredRecipeOrder)
        val modelDosePrediction = activeModel.predictField(CustomLabelTarget.DOSE, page)
        val modelYieldPrediction = activeModel.predictField(CustomLabelTarget.YIELD, page)
        val modelTimePrediction = activeModel.predictField(CustomLabelTarget.TIME, page)
        val modelGrindPrediction = activeModel.predictField(CustomLabelTarget.GRIND_SETTING, page)

        val finalDose = if (modelDosePrediction != null && (recipe.dose.isBlank() || modelDosePrediction.matchedByCustomTraining)) {
            modelDosePrediction.extractedValue
        } else recipe.dose
        val finalYield = if (modelYieldPrediction != null && (recipe.yield.isBlank() || modelYieldPrediction.matchedByCustomTraining)) {
            modelYieldPrediction.extractedValue
        } else recipe.yield
        val finalTime = if (modelTimePrediction != null && (recipe.time.isBlank() || modelTimePrediction.matchedByCustomTraining)) {
            modelTimePrediction.extractedValue
        } else recipe.time
        val finalGrind = if (modelGrindPrediction != null && (recipe.grind.isBlank() || modelGrindPrediction.matchedByCustomTraining)) {
            modelGrindPrediction.extractedValue
        } else recipe.grind

        val ruleWaterTemp = detectWaterTemp(filteredFullText, spatialFields)
        val modelWaterTempPrediction = activeModel.predictField(CustomLabelTarget.WATER_TEMP, page)
        val detectedWaterTemp = if (modelWaterTempPrediction != null &&
            (ruleWaterTemp.isBlank() || modelWaterTempPrediction.matchedByCustomTraining)
        ) {
            modelWaterTempPrediction.extractedValue
        } else {
            ruleWaterTemp
        }

        // Strict QR passport URL or explicit http/www url
        val detectedPassportUrl = normalizeValidHttpUrl(page.barcodeUrl)
            .ifBlank { detectPassportUrl(filteredFullText) }

        val ruleNotes = detectAndTranslateNotes(effectiveLines, spatialFields)
        val modelNotesPrediction = activeModel.predictField(CustomLabelTarget.NOTES, page)
        val detectedNotes = if (modelNotesPrediction != null &&
            (ruleNotes.isBlank() || modelNotesPrediction.matchedByCustomTraining)
        ) {
            modelNotesPrediction.extractedValue
        } else {
            ruleNotes
        }

        val rawDetectedName = detectCoffeeName(
            lines = effectiveLines,
            spatialFields = spatialFields,
            detectedRoaster = detectedRoaster,
            allRoasterCandidates = allRoasterCandidates,
            detectedCountry = detectedCountry,
            detectedRegion = detectedRegion,
            detectedFarm = detectedFarm,
            detectedNotes = detectedNotes,
            detectedProcess = detectedProcess,
            detectedVariety = detectedVariety,
            printedOriginFallback = originResult.translatedOriginFallback
        )
        val modelNamePrediction = activeModel.predictField(CustomLabelTarget.COFFEE_NAME, page)
        val cleanedName = if (modelNamePrediction != null &&
            (rawDetectedName.isBlank() || modelNamePrediction.matchedByCustomTraining)
        ) {
            modelNamePrediction.extractedValue
        } else {
            cleanNameAgainstRegion(rawDetectedName, detectedRegion, detectedCountry, filteredFullText)
        }
        val detectedOrigin = buildOriginString(detectedCountry, detectedRegion, detectedFarm, "")

        val baseResult = ParsedLensResult(
            rawText = text,
            roaster = detectedRoaster,
            name = cleanedName,
            originCountry = detectedCountry,
            originZone = detectedRegion,
            farm = detectedFarm,
            altitude = detectedAltitude,
            origin = detectedOrigin,
            process = detectedProcess,
            variety = detectedVariety,
            notes = detectedNotes,
            dose = finalDose,
            yieldMl = finalYield,
            time = finalTime,
            grindSetting = finalGrind,
            waterTemp = detectedWaterTemp,
            passportUrl = detectedPassportUrl,
            grinder = "",
            grinderType = grinderType,
            grinderUpgrade = grinderUpgrade,
            machine = "",
            roast = detectedRoast,
            roastLevel = detectedRoastLevel,
            roastDate = detectedRoastDate,
            recipeNeedsCheck = recipe.needsCheck,
            recipeAppliedOrder = recipe.appliedOrder,
            recipeAlternatives = recipe.alternatives
        )

        return applyExistingLibraryAutocomplete(baseResult, fullText, existingCoffees)
    }

    private fun containsWord(text: String, word: String): Boolean {
        return Regex("""(?i)\b${Regex.escape(word)}\b""").containsMatchIn(text)
    }

    private fun matchKnownRoaster(candidate: String, allRoasterCandidates: List<String>): String {
        val normCand = SearchUtils.normalize(candidate)
        if (normCand.isBlank()) return ""
        return allRoasterCandidates.firstOrNull {
            SearchUtils.normalize(it) == normCand
        } ?: ""
    }

    private fun finalizeRoasterCandidate(raw: String, allRoasterCandidates: List<String>): String {
        val stripped = LabelLanguageDictionary.stripGenericRoasterSuffix(raw)
        if (stripped.isBlank() || LabelLanguageDictionary.isGenericRoasterPhrase(stripped)) return ""
        val known = matchKnownRoaster(stripped, allRoasterCandidates)
        if (known.isNotBlank()) return known
        return LabelLanguageDictionary.titleCaseBrand(stripped)
    }

    private fun detectRoaster(
        fullText: String,
        lines: List<String>,
        pageLines: List<OcrLineBox>,
        spatialFields: Map<CanonicalField, String>,
        allRoasterCandidates: List<String>
    ): String {
        val normFull = SearchUtils.normalize(fullText)
        val domainBrand = extractRoasterFromDomain(fullText)

        fun reconcileWithDomain(cand: String): String {
            if (cand.isBlank()) return ""
            val typoFixed = LabelLanguageDictionary.normalizeKnownBrandOcrTypos(cand)
            if (domainBrand.isNotBlank()) {
                val nCand = SearchUtils.normalize(typoFixed)
                val nDom = SearchUtils.normalize(domainBrand)
                if (nCand != nDom && kotlin.math.abs(nCand.length - nDom.length) <= 2 && editDistance(nCand, nDom) <= 2) {
                    return matchKnownRoaster(domainBrand, allRoasterCandidates).ifBlank { domainBrand }
                }
            }
            return typoFixed
        }

        // 1. Spatial ROASTER header first (never returning a generic phrase)
        spatialFields[CanonicalField.ROASTER]?.trim()?.let { r ->
            if (r.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(r) == null) {
                val finalized = reconcileWithDomain(finalizeRoasterCandidate(r, allRoasterCandidates))
                if (finalized.isNotBlank()) return finalized
            }
        }

        // 2. Explicit Roaster header line (in any supported language)
        for (i in lines.indices) {
            val header = LabelLanguageDictionary.matchLineAsHeader(lines[i])
            if (header?.field == CanonicalField.ROASTER) {
                val value = header.inlineValue.ifBlank { lines.getOrNull(i + 1)?.trim().orEmpty() }
                if (value.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(value) == null) {
                    val finalized = reconcileWithDomain(finalizeRoasterCandidate(value, allRoasterCandidates))
                    if (finalized.isNotBlank()) return finalized
                }
            }
        }

        // 3. ML Kit spatial bounding-box brand adjacent to generic roaster phrases (handles 90° rotated text)
        val spatialBrand = LabelLanguageDictionary.extractBrandAdjacentToGenericRoaster(pageLines)
        if (spatialBrand.isNotBlank()) {
            val finalized = reconcileWithDomain(finalizeRoasterCandidate(spatialBrand, allRoasterCandidates))
            if (finalized.isNotBlank()) return finalized
        }

        // 4. Known specialty roasters with strict word boundaries
        val morraRegex = Regex("""(?i)\bmorra(?:\s*origin[i8l1]?)?\b""")
        if (morraRegex.containsMatchIn(fullText) ||
            containsWord(fullText, "cafeo.ro") ||
            containsWord(fullText, "cafeo direct") ||
            fullText.contains("celebrating good taste", ignoreCase = true)
        ) {
            return "Morra Origini"
        }
        if (containsWord(fullText, "maimu") || containsWord(fullText, "mai mu")) {
            return "MaiMu"
        }
        if (containsWord(fullText, "meron") || containsWord(fullText, "merom")) {
            return allRoasterCandidates.find { it.equals("Meron", ignoreCase = true) } ?: "Meron"
        }
        if (containsWord(fullText, "guido") ||
            (normFull.contains("recomandam folosirea in primele doua luni de la prajire") &&
                allRoasterCandidates.any { it.equals("Guido", ignoreCase = true) })
        ) {
            return allRoasterCandidates.find { it.equals("Guido", ignoreCase = true) } ?: "Guido"
        }
        if (containsWord(fullText, "first drop") || containsWord(fullText, "dropshoot")) {
            return allRoasterCandidates.find { it.equals("Dropshoot", ignoreCase = true) } ?: "Dropshoot"
        }
        if (containsWord(fullText, "mabo") || containsWord(fullText, "bogdan georgescu")) {
            return allRoasterCandidates.find { it.equals("Mabo", ignoreCase = true) } ?: "Mabo"
        }

        // Known user/catalog roasters (skipping generic terms and attribute lines like Variety/Origin/Region)
        val nonAttributeLines = lines.filter { line ->
            val hdr = LabelLanguageDictionary.matchLineAsHeader(line)
            hdr == null || hdr.field == CanonicalField.ROASTER
        }
        val roasterEligibleNorm = SearchUtils.normalize(nonAttributeLines.joinToString(" "))
        for (candidate in allRoasterCandidates.sortedByDescending { it.length }) {
            val normCandidate = SearchUtils.normalize(candidate)
            if (normCandidate.length >= 2 && !LabelLanguageDictionary.isGenericRoasterPhrase(candidate)) {
                val pattern = Regex("""\b${Regex.escape(normCandidate)}\b""")
                val isVarietyOrPlaceCollision =
                    CoffeeCountries.findCountry(candidate) != null ||
                        CoffeeCountries.matchRegionInText(candidate) != null ||
                        CoffeeVarietyManager.standardizeVariety(candidate, null)
                            .equals(candidate, ignoreCase = true)
                val matchedOnDedicatedOrRoasterLine = if (isVarietyOrPlaceCollision) {
                    nonAttributeLines.any { line ->
                        val normLine = SearchUtils.normalize(line)
                        normLine == normCandidate ||
                            (pattern.containsMatchIn(normLine) &&
                                LabelLanguageDictionary.containsGenericRoasterPhrase(line))
                    }
                } else {
                    pattern.containsMatchIn(roasterEligibleNorm)
                }
                if (matchedOnDedicatedOrRoasterLine) {
                    return candidate
                }
            }
        }

        // 5. Text-line brand adjacent to generic roaster phrases ("evoque COFFEE ROASTERS" -> "Evoque")
        for (idx in lines.indices) {
            val line = lines[idx]
            val norm = LabelLanguageDictionary.normalizeHeaderToken(line)
            val containsGeneric = LabelLanguageDictionary.containsGenericRoasterPhrase(line)
            if (!containsGeneric) continue
            if (norm.contains("100 arabica")) continue

            val inlineBrand = LabelLanguageDictionary.stripGenericRoasterSuffix(line)
            if (LabelLanguageDictionary.isPlausibleBrandCandidate(inlineBrand)) {
                val finalized = reconcileWithDomain(finalizeRoasterCandidate(inlineBrand, allRoasterCandidates))
                if (finalized.isNotBlank()) return finalized
            }

            // Adjacent lines (above or below) when the line itself is generic ("COFFEE ROASTERS" / "COF FEE ROASTERS")
            if (LabelLanguageDictionary.isGenericRoasterPhrase(line)) {
                val prev = lines.getOrNull(idx - 1)?.trim().orEmpty()
                if (LabelLanguageDictionary.isPlausibleBrandCandidate(prev)) {
                    val finalized = reconcileWithDomain(finalizeRoasterCandidate(prev, allRoasterCandidates))
                    if (finalized.isNotBlank()) return finalized
                }
                val next = lines.getOrNull(idx + 1)?.trim().orEmpty()
                if (LabelLanguageDictionary.isPlausibleBrandCandidate(next)) {
                    val finalized = reconcileWithDomain(finalizeRoasterCandidate(next, allRoasterCandidates))
                    if (finalized.isNotBlank()) return finalized
                }
            }
        }

        // 6. Second signal: website domain (e.g. www.evoque.coffee -> Evoque)
        if (domainBrand.isNotBlank()) {
            val finalized = finalizeRoasterCandidate(domainBrand, allRoasterCandidates)
            if (finalized.isNotBlank()) return finalized
        }

        return ""
    }

    private fun extractRoasterFromDomain(fullText: String): String {
        val domainRegex = Regex("""(?i)\b(?:https?://)?(?:www\.)?([a-z0-9-]{2,28})\.(?:coffee|ro|com|co\.uk|eu|org|io|net|de|fr|it|es)\b""")
        for (m in domainRegex.findAll(fullText)) {
            val sld = m.groupValues[1].lowercase()
            if (GENERIC_DOMAIN_HOSTS.contains(sld)) continue
            val clean = sld.replace("-", " ").trim()
            if (LabelLanguageDictionary.isPlausibleBrandCandidate(clean)) {
                return LabelLanguageDictionary.titleCaseBrand(clean)
            }
        }
        return ""
    }

    private fun detectProcess(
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

    private fun detectVariety(
        fullText: String,
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        fun cleanAndStandardize(raw: String): String {
            val cleaned = cleanAgainstTrailingHeaders(raw)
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

    private data class OriginDetectionResult(
        val country: String,
        val region: String,
        val translatedOriginFallback: String
    )

    private fun resolveCountryAndRegionAllowingCustom(
        rawCountry: String,
        rawRegion: String,
        explicitOriginOrRegion: Boolean,
        detectedRoaster: String = "",
        detectedProcess: String = "",
        detectedVariety: String = ""
    ): Pair<String, String> {
        val (canonicalCountry, canonicalZone) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawRegion)
        if (canonicalZone.isNotBlank()) {
            return canonicalCountry to canonicalZone
        }
        if (!explicitOriginOrRegion || canonicalCountry.isBlank() || rawRegion.isBlank()) {
            return canonicalCountry to ""
        }
        // Only register as custom if the candidate is a clean valid place name (never a roaster/process/variety/note/stopword)
        val cleaned = CoffeeCountries.cleanTitleCasePlace(rawRegion)
        if (cleaned.isBlank()) return canonicalCountry to ""

        val normCleaned = SearchUtils.normalize(cleaned)
        if (detectedRoaster.isNotBlank() && SearchUtils.normalize(detectedRoaster) == normCleaned) {
            return canonicalCountry to ""
        }
        if (detectedProcess.isNotBlank() && SearchUtils.normalize(detectedProcess) == normCleaned) {
            return canonicalCountry to ""
        }
        if (detectedVariety.isNotBlank() && SearchUtils.normalize(detectedVariety) == normCleaned) {
            return canonicalCountry to ""
        }
        if (LabelLanguageDictionary.matchHeaderPhrase(cleaned) != null ||
            LabelLanguageDictionary.translateProcess(cleaned).isNotBlank() ||
            LabelLanguageDictionary.translateRoast(cleaned).isNotBlank() ||
            LabelLanguageDictionary.translateRoastLevel(cleaned).isNotBlank() ||
            LabelLanguageDictionary.containsKnownFlavorWord(cleaned)
        ) {
            return canonicalCountry to ""
        }

        val registered = CoffeeCountries.registerCustomRegion(canonicalCountry, cleaned)
        return canonicalCountry to (registered?.second ?: "")
    }

    private fun detectOriginCountryAndRegion(
        fullText: String,
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>,
        detectedRoaster: String,
        detectedProcess: String,
        detectedVariety: String
    ): OriginDetectionResult {
        var detectedCountry = ""
        var detectedRegion = ""
        var explicitOriginLineRaw = ""
        var headlineOriginRaw = ""
        var hadExplicitOriginOrRegion = false

        fun extractSpaceSeparatedOrigin(rawValue: String) {
            // Handles e.g. "Rwanda Gisagara" or "Origine: Rwanda Gisagara"
            val trimmed = cleanAgainstTrailingHeaders(rawValue).trim()
            if (trimmed.isBlank()) return
            val matchedCountry = CoffeeCountries.matchCountryInText(trimmed)
            if (matchedCountry != null) {
                val (cInfo, aliasMatched) = matchedCountry
                if (detectedCountry.isBlank()) detectedCountry = cInfo.canonicalName
                val remainder = trimmed
                    .replace(Regex("""(?i)\b${Regex.escape(aliasMatched)}\b"""), " ")
                    .replace(Regex("""^[\s,·|/-]+|[\s,·|/-]+$"""), "")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                if (remainder.isNotBlank() &&
                    !CoffeeDataScanner.isMetersOrAltitude(remainder) &&
                    LabelLanguageDictionary.matchHeaderPhrase(remainder) == null &&
                    detectedRegion.isBlank()
                ) {
                    detectedRegion = remainder
                    hadExplicitOriginOrRegion = true
                }
            }
        }

        fun parseOriginCompositeValue(rawValue: String, isExplicitHeader: Boolean) {
            val parts = rawValue
                .split(Regex("""[,·|]"""))
                .map { cleanAgainstTrailingHeaders(it).trim() }
                .filter { it.isNotEmpty() && !CoffeeDataScanner.isMetersOrAltitude(it) }

            if (parts.isEmpty()) return
            if (isExplicitHeader) hadExplicitOriginOrRegion = true

            if (parts.size == 1 && CoffeeCountries.findCountry(parts[0]) == null) {
                // Single string like "Rwanda Gisagara" without comma
                extractSpaceSeparatedOrigin(parts[0])
                if (detectedRegion.isBlank() && CoffeeCountries.findCountry(parts[0]) == null) {
                    detectedRegion = parts[0]
                }
                return
            }

            val countryIdx = parts.indexOfFirst { CoffeeCountries.findCountry(it) != null }
            if (countryIdx >= 0) {
                val c = CoffeeCountries.findCountry(parts[countryIdx]) ?: return
                if (detectedCountry.isBlank()) detectedCountry = c.canonicalName
                val regionParts = parts.filterIndexed { idx, _ -> idx != countryIdx }
                if (regionParts.isNotEmpty() && detectedRegion.isBlank()) {
                    // Preserve compound regions when valid ("Sidamo, Bombe" or "Sidama, Aroresa"),
                    // otherwise pick clean Atlas or single place part without adjoining junk
                    detectedRegion = regionParts.joinToString(", ")
                }
            } else {
                // Check if first token starts with a country name (e.g. "Rwanda Gisagara")
                extractSpaceSeparatedOrigin(rawValue)
                if (detectedRegion.isBlank()) {
                    detectedRegion = parts.joinToString(", ")
                }
            }
        }

        // 1. Spatial headers first
        spatialFields[CanonicalField.COUNTRY]?.let { raw ->
            CoffeeCountries.findCountry(raw)?.let { detectedCountry = it.canonicalName }
        }
        spatialFields[CanonicalField.ORIGIN]?.let { raw ->
            explicitOriginLineRaw = raw
            parseOriginCompositeValue(raw, isExplicitHeader = true)
        }
        spatialFields[CanonicalField.REGION]?.let { raw ->
            val cleaned = cleanAgainstTrailingHeaders(raw)
            if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                hadExplicitOriginOrRegion = true
                parseOriginCompositeValue(cleaned, isExplicitHeader = true)
            }
        }

        // 2. Line-by-line explicit Origin / Country / Region headers
        for (i in lines.indices) {
            val line = lines[i]
            val header = LabelLanguageDictionary.matchLineAsHeader(line)
            if (header != null) {
                when (header.field) {
                    CanonicalField.COUNTRY -> {
                        val valStr = header.inlineValue.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                        CoffeeCountries.findCountry(valStr)?.let {
                            if (detectedCountry.isBlank()) detectedCountry = it.canonicalName
                        }
                    }
                    CanonicalField.ORIGIN -> {
                        val valStr = header.inlineValue.ifBlank {
                            val next = lines.getOrNull(i + 1).orEmpty()
                            if (LabelLanguageDictionary.matchLineAsHeader(next) == null) next else ""
                        }
                        if (valStr.isNotBlank()) {
                            if (explicitOriginLineRaw.isBlank()) explicitOriginLineRaw = valStr
                            parseOriginCompositeValue(valStr, isExplicitHeader = true)
                        }
                    }
                    CanonicalField.REGION -> {
                        var valStr = header.inlineValue
                        if (valStr.isBlank() && i + 1 < lines.size) {
                            val next = lines[i + 1].trim()
                            if (LabelLanguageDictionary.matchLineAsHeader(next) == null) {
                                valStr = next
                            }
                        }
                        val cleaned = stripInlineProcessVarietyAltitude(cleanAgainstTrailingHeaders(valStr))
                        if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                            hadExplicitOriginOrRegion = true
                            if (detectedRegion.isBlank()) detectedRegion = cleaned
                        }
                    }
                    else -> Unit
                }
            } else {
                val multi = LabelLanguageDictionary.containsMultipleHeaderKeywords(line)
                if (multi.contains(CanonicalField.REGION) && detectedRegion.isBlank() && i + 1 < lines.size) {
                    val next = lines[i + 1].trim()
                    if (LabelLanguageDictionary.matchLineAsHeader(next) == null) {
                        val candidate = stripInlineProcessVarietyAltitude(cleanAgainstTrailingHeaders(next))
                        if (candidate.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(candidate) == null) {
                            hadExplicitOriginOrRegion = true
                            detectedRegion = candidate
                        }
                    }
                }
            }
        }

        // Check for standalone origin headlines like "Etiopia, Sidamo, Bombe" or "Rwanda Gisagara"
        for (line in lines) {
            if (LabelLanguageDictionary.matchLineAsHeader(line) != null) continue
            val m = CoffeeCountries.matchCountryInText(line)
            if (m != null) {
                val (cInfo, alias) = m
                if (detectedCountry.isBlank()) detectedCountry = cInfo.canonicalName
                val remainder = line
                    .replace(Regex("""(?i)\b${Regex.escape(alias)}\b"""), " ")
                    .replace(Regex("""[\s,·|/-]+"""), " ")
                    .trim()
                val remainderWords = remainder.split(" ").filter { it.isNotBlank() }
                if (headlineOriginRaw.isBlank() &&
                    remainderWords.isNotEmpty() &&
                    remainderWords.size <= 3 &&
                    !line.contains(Regex("""\d""")) &&
                    (detectedRoaster.isBlank() || !line.contains(detectedRoaster, ignoreCase = true)) &&
                    LabelLanguageDictionary.translateProcess(remainder).isBlank() &&
                    !LabelLanguageDictionary.containsKnownFlavorWord(remainder)
                ) {
                    headlineOriginRaw = line.trim()
                    if (detectedRegion.isBlank() && CoffeeCountries.isValidCustomPlaceName(remainder)) {
                        detectedRegion = remainder
                        hadExplicitOriginOrRegion = true
                    }
                }
            }
        }

        if (detectedCountry.isBlank()) {
            CoffeeCountries.matchCountryInText(fullText)?.let {
                detectedCountry = it.first.canonicalName
            }
        }

        if (detectedRegion.isBlank()) {
            CoffeeCountries.matchRegionInText(fullText, detectedCountry.ifBlank { null })?.let { (region, country) ->
                detectedRegion = region
                if (detectedCountry.isBlank()) {
                    detectedCountry = country.canonicalName
                }
            }
        }

        // Also capture region+subregion headlines when explicit country token wasn't on the same line (e.g. "Sidamo, Bombe")
        if (headlineOriginRaw.isBlank() && detectedCountry.isNotBlank()) {
            for (line in lines) {
                if (LabelLanguageDictionary.matchLineAsHeader(line) != null) continue
                val rm = CoffeeCountries.matchRegionInText(line, detectedCountry)
                if (rm != null &&
                    !line.contains(Regex("""\d""")) &&
                    (detectedRoaster.isBlank() || !line.contains(detectedRoaster, ignoreCase = true)) &&
                    LabelLanguageDictionary.translateProcess(line).isBlank() &&
                    !LabelLanguageDictionary.containsKnownFlavorWord(line)
                ) {
                    val tokens = line.split(Regex("""[,·|/\s]+""")).filter { it.isNotBlank() }
                    if (tokens.size in 1..3 && isPlainOriginLine(line, detectedCountry, detectedRegion)) {
                        headlineOriginRaw = line.trim()
                        break
                    }
                }
            }
        }

        val cleanedRawRegion = cleanRegionValue(detectedRegion)
        val (finalCountry, finalZone) = resolveCountryAndRegionAllowingCustom(
            rawCountry = detectedCountry,
            rawRegion = cleanedRawRegion,
            explicitOriginOrRegion = hadExplicitOriginOrRegion,
            detectedRoaster = detectedRoaster,
            detectedProcess = detectedProcess,
            detectedVariety = detectedVariety
        )

        val originSourceForName = explicitOriginLineRaw.ifBlank { headlineOriginRaw }
        val translatedOriginFallback = buildTranslatedOriginName(
            rawOriginText = originSourceForName,
            canonicalCountry = finalCountry,
            canonicalRegion = finalZone
        )

        return OriginDetectionResult(
            country = finalCountry,
            region = finalZone,
            translatedOriginFallback = translatedOriginFallback
        )
    }

    /**
     * Translates a printed origin phrase to clean English without inventing words:
     * e.g. "Etiopia, Sidamo, Bombe" -> "Ethiopia Sidamo Bombe"
     *      "Rwanda Gisagara" -> "Rwanda Gisagara"
     */
    private fun buildTranslatedOriginName(
        rawOriginText: String,
        canonicalCountry: String,
        canonicalRegion: String
    ): String {
        if (rawOriginText.isNotBlank()) {
            val tokens = rawOriginText
                .split(Regex("""[,·|/\s]+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() && !CoffeeDataScanner.isMetersOrAltitude(it) }
            if (tokens.isNotEmpty()) {
                val countryIdx = tokens.indexOfFirst { CoffeeCountries.findCountry(it) != null }
                val countryEnglish = if (countryIdx >= 0) {
                    CoffeeCountries.findCountry(tokens[countryIdx])?.canonicalName ?: canonicalCountry
                } else {
                    canonicalCountry
                }
                val otherTokens = tokens
                    .filterIndexed { idx, _ -> idx != countryIdx }
                    .map { CoffeeCountries.cleanTitleCasePlace(it) }
                    .filter { it.isNotBlank() }

                val joined = buildList {
                    if (countryEnglish.isNotBlank()) add(countryEnglish)
                    addAll(otherTokens)
                }.joinToString(" ")
                if (joined.isNotBlank()) return joined
            }
        }
        return when {
            canonicalRegion.isNotBlank() -> canonicalRegion
            canonicalCountry.isNotBlank() -> canonicalCountry
            else -> ""
        }
    }

    private fun detectProducerOrFarm(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        val rawSpatial = spatialFields[CanonicalField.PRODUCER].orEmpty()
            .ifBlank { spatialFields[CanonicalField.FARM].orEmpty() }
        if (rawSpatial.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(rawSpatial) == null) {
            return cleanAgainstTrailingHeaders(rawSpatial)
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
                val cleaned = cleanAgainstTrailingHeaders(valStr)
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

    /**
     * Roast Profile selector: Espresso, Filter, Moka pot, Ibrik, Omni, or "".
     * - Multiple unmarked options ("Filter / Espresso / OMNI") stay "".
     * - Marked option (●, (filled circle), ✓, [x]) wins.
     * - Single standalone option ("ESPRESSO") selects "Espresso".
     * - Never puts "Medium Roast" / "Light Roast" / "Dark Roast" here (goes to roastLevel).
     */
    private fun detectRoastProfile(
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

        // Standalone single printed roast profile line (e.g. "ESPRESSO" on bag)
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
        // Pass 1: Prefix markers immediately before the roast option (e.g., "O Filter ● Espresso O OMNI", "[x] Filter")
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

        // Pass 1b: Bullet/asterisk marker when another option on the same text clearly uses an unfilled circle ("O Filter • Espresso O OMNI")
        val hasUnfilledRadioOption = Regex("""(?i)(?:^|[\s/|])[o○◯☐]\s*(?:filter|filtru|filtro|filtre|filterkaffee|coado|espresso|moka|ibrik|omni)\b""").containsMatchIn(text)
        if (hasUnfilledRadioOption) {
            val bulletMatches = patterns.mapNotNull { (canonical, token) ->
                if (Regex("""(?i)[•\*]\s*$token\b""").containsMatchIn(text)) canonical else null
            }.distinct()
            if (bulletMatches.size == 1) {
                return bulletMatches.first()
            }
        }

        // Pass 2: Explicit suffix markers (e.g., "Espresso (filled circle)", "Espresso [x]", or trailing "Filter ●" not preceding another option)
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

    private fun detectRoastLevel(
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

    private fun extractStrictRecipeNumbers(
        fullText: String,
        spatialFields: Map<CanonicalField, String>,
        preferredRecipeOrder: List<BrewParamField>
    ): ExtractedRecipe {
        var dose = ""
        var yield = ""
        var time = ""
        var grind = ""

        spatialFields[CanonicalField.DOSE]?.let { dose = extractFirstValidInRange(it, MIN_DOSE, MAX_DOSE) }
        spatialFields[CanonicalField.YIELD]?.let { yield = extractFirstValidInRange(it, MIN_YIELD, MAX_YIELD) }
        spatialFields[CanonicalField.TIME]?.let { time = extractFirstValidInRange(it, MIN_TIME, MAX_TIME) }
        spatialFields[CanonicalField.GRIND]?.let { grind = extractFirstValidInRange(it, MIN_GRIND, MAX_GRIND) }

        val cleanRecipeText = stripNonRecipeNumericNoise(fullText)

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

        if (dose.isEmpty()) dose = extractMatching(dosePattern, MIN_DOSE, MAX_DOSE)
        if (yield.isEmpty()) yield = extractMatching(yieldPattern, MIN_YIELD, MAX_YIELD)
        if (time.isEmpty()) time = extractMatching(timePattern, MIN_TIME, MAX_TIME)
        if (grind.isEmpty()) grind = extractMatching(grindPattern, MIN_GRIND, MAX_GRIND)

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
                containsWord(cleanRecipeText, "brew") ||
                containsWord(cleanRecipeText, "recipe") ||
                containsWord(cleanRecipeText, "reteta") || containsWord(cleanRecipeText, "receta") ||
                containsWord(cleanRecipeText, "recette") || containsWord(cleanRecipeText, "rezept") ||
                containsWord(cleanRecipeText, "ricetta") ||
                Regex("""\d\s*/\s*\d""").containsMatchIn(cleanRecipeText)

            if (hasRecipeCue && foundNumbers.isNotEmpty()) {
                fun fmt(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

                if (dose.isEmpty()) {
                    foundNumbers.firstOrNull { it in MIN_DOSE..MAX_DOSE && !usedValues.contains(it) }?.let {
                        dose = fmt(it); usedValues.add(it)
                    }
                }
                if (yield.isEmpty()) {
                    foundNumbers.firstOrNull { it in MIN_YIELD..MAX_YIELD && !usedValues.contains(it) }?.let {
                        yield = fmt(it); usedValues.add(it)
                    }
                }
                if (time.isEmpty()) {
                    foundNumbers.firstOrNull { it in MIN_TIME..MAX_TIME && !usedValues.contains(it) }?.let {
                        time = fmt(it); usedValues.add(it)
                    }
                }
                if (grind.isEmpty()) {
                    foundNumbers.firstOrNull { it in MIN_GRIND..MAX_GRIND && !usedValues.contains(it) }?.let {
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

    private fun isRoastDateLine(line: String): Boolean {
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

    private fun extractRoastDate(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>,
        page: OcrScanPage,
        customModel: CoffeeLabelCustomModel
    ): String {
        spatialFields[CanonicalField.ROAST_DATE]?.trim()?.let { sp ->
            val extracted = CoffeeLabelCustomModel.extractRoastDateValue(sp, allowLooseMonthYear = true)
            if (extracted.isNotBlank()) return extracted
            if (sp.isNotBlank() && sp.length <= 28) return sp
        }

        for (i in lines.indices) {
            val line = lines[i]
            val hdr = LabelLanguageDictionary.matchLineAsHeader(line)
            if (hdr?.field == CanonicalField.ROAST_DATE) {
                val candidate = hdr.inlineValue.ifBlank { lines.getOrNull(i + 1)?.trim().orEmpty() }
                val extracted = CoffeeLabelCustomModel.extractRoastDateValue(candidate, allowLooseMonthYear = true)
                if (extracted.isNotBlank()) return extracted
                if (candidate.isNotBlank() && candidate.length <= 28 && candidate.any { it.isDigit() }) {
                    return candidate
                }
            } else if (isRoastDateLine(line)) {
                val extracted = CoffeeLabelCustomModel.extractRoastDateValue(line, allowLooseMonthYear = true)
                if (extracted.isNotBlank()) return extracted
            }
        }

        return customModel.predictRoastDate(page)?.extractedValue.orEmpty()
    }

    private fun stripNonRecipeNumericNoise(text: String): String {
        return text
            // Calendar dates (4-digit & 2-digit year with ., /, or -, plus ISO yyyy-mm-dd and localized month names with O/0 OCR tolerance)
            .replace(Regex("""(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:19|20)\d{2}(?![\d./-])"""), " ")
            .replace(Regex("""(?<![\d./-])(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-]\d{2}(?![\d./-])"""), " ")
            .replace(Regex("""(?<![\d./-])(?:19|20)\d{2}[./-](?:0?[1-9]|1[0-2])[./-](?:0?[1-9]|[12]\d|3[01])(?![\d./-])"""), " ")
            .replace(Regex("""(?i)\b\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|[o0]ct|n[o0]v|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|[o0]kt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?\s*\d{2,4}\b"""), " ")
            .replace(Regex("""(?i)\b(?:jan|feb|mar|apr|may|jun|jul|aug|sep|[o0]ct|n[o0]v|dec)[a-z]*\.?\s+\d{1,2},?\s+\d{2,4}\b"""), " ")
            // Shelf life / rest periods / date headers ("12 luni", "3 zile", "Termen de valabilitate: 12 luni")
            .replace(Regex("""(?i)\b\d{1,3}\s*(?:luni|lune|months?|zile|days?|ani|years?|ore|hours?)\b"""), " ")
            .replace(Regex("""(?i)\b(?:termen\s+de\s+valabilitate|perioada\s+de\s+odihna(?:\s+de\s+la\s+data\s+prajirii)?|data\s+prajirii)\b"""), " ")
            // Printed background marketing words that overlap handwritten slash recipes (e.g. "EXPLORE" / "éxPLORE")
            .replace(Regex("""(?i)\b[eéèê]xplore\b"""), " ")
            // SCA / cupping score (e.g. "Scor SCA 86")
            .replace(Regex("""(?i)\b(?:scor(?:e)?\s*sca|sca(?:\s*scor(?:e)?)?|cupping\s*scor(?:e)?|punctaj)\s*[:=]?\s*\d{2,3}(?:\.\d+)?\b"""), " ")
            // 100% Arabica
            .replace(Regex("""(?i)\b100\s*%\s*arabica\b"""), " ")
            // Altitudes
            .replace(Regex("""(?i)\b\d{3,4}\s*[-–—]\s*\d{3,4}\s*(?:m|masl|meters)\b"""), " ")
            .replace(Regex("""(?i)\b\d{3,4}\s*(?:m|masl|meters)\b"""), " ")
            // Packaging net weights & bag counts (never dose: "BOABE/250GR", "250 gr", "1 kg")
            .replace(Regex("""(?i)\b(?:boabe\s*/\s*)?(?:100|150|200|227|250|340|400|500|750|1000)\s*(?:g(?:e)?|gr)\b"""), " ")
            .replace(Regex("""(?i)\b\d+(?:\.\d+)?\s*(?:gr|kg)\b"""), " ")
            // Explicit water temperatures (never dose/time/yield)
            .replace(Regex("""(?i)(?:water\s*temp\w*|temperatura\w*|temp)\s*[:=]?\s*\d{2,3}(?:\.\d{1,2})?\s*(?:°?\s*[CKF])?\b"""), " ")
            .replace(Regex("""(?i)(?<![\d.])\d{2,3}(?:\.\d{1,2})?\s*(?:°\s*[CF]|°|K\b)"""), " ")
            // Barcodes (6+ digits)
            .replace(Regex("""\b\d{6,}\b"""), " ")
    }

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
            BrewParamField.DOSE -> value in MIN_DOSE..MAX_DOSE
            BrewParamField.GRIND -> value in MIN_GRIND..MAX_GRIND
            BrewParamField.YIELD -> value in MIN_YIELD..MAX_YIELD
            BrewParamField.TIME -> value in MIN_TIME..MAX_TIME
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

    /**
     * 4-Number Solver (Any Order):
     * 1) Attached units (`g` -> Dose, `ml` -> Yield, `s`/`sec` -> Time) pin tokens unconditionally.
     * 2) Strict ranges (Dose 17–20, Yield 35–40, Time 22–40, Grind 0.1–30.0) filter all 24 permutations.
     * 3) Ambiguities (>1 valid permutation) tie-break using [preferredRecipeOrder] and flag [needsCheck] = true
     *    with ready-to-cycle [alternatives] for the 1-tap swap UI.
     */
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

        // Priority 3 tie-break: match user's last confirmed order (or default Dose, Grind, Yield, Time)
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

    private fun extractHandwrittenOrSlashRecipe(
        normalized: String,
        preferredRecipeOrder: List<BrewParamField>
    ): ExtractedRecipe? {
        val tok = """(\d{1,3}(?:\.\d{1,2})?)\s*(g|gr|ml|sec|s)?"""
        val sep = """\s*(?:[/|\\:–\-;,]+|\b[lI!]\b)\s*"""

        val regexPatterns = listOf(
            // Intervening printed word like EXPLORE between numbers
            Regex("""(?i)(?<![\d.])$tok$sep$tok\s*(?:[/|\\:–\-;](?:\s*[A-Za-z]{2,14}\s*)?[/|\\:–\-;]|[/|\\:–\-;]?\s*[A-Za-z]{2,14}\s*[/|\\:–\-;]|[/|\\:–\-;])\s*$tok\s*(?:[/|\\:–\-;]|\s+)$tok(?![\d.])"""),
            // Standard 4-tuple: e.g. "18.2/7/30/40 ml" or "40 ml / 18.2 g / 28 sec / 6" or "18.2, 7, 30, 40"
            Regex("""(?i)(?<![\d.])$tok$sep$tok$sep$tok$sep$tok(?![\d.])"""),
            // 4-tuple with space before 4th token
            Regex("""(?i)(?<![\d.])$tok$sep$tok$sep$tok\s+$tok(?![\d.])"""),
            // Space/newline-separated 4-tuple inside tight span (common when handwritten '/' is dropped by OCR)
            Regex("""(?i)(?<![\d.])$tok\s+$tok\s+$tok\s+$tok(?![\d.])"""),
            // Header + delimiters or spaces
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

        // Proximity 4-number scan across multi-line/overlapping OCR fragments preserving optional units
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
                // Also allow pure whitespace/newline-grouped handwritten blocks (<= 55 chars, no long words)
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

        // 3-tuple fallback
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
                val isD = { v: Double -> v in MIN_DOSE..MAX_DOSE }
                val isY = { v: Double -> v in MIN_YIELD..MAX_YIELD }
                val isT = { v: Double -> v in MIN_TIME..MAX_TIME }
                val isG = { v: Double -> v in MIN_GRIND..MAX_GRIND }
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

    /**
     * Temperature parser (C / K / F normalized to 80–100 °C).
     * Requires explicit unit or temperature header so "Scor SCA 86" NEVER triggers temperature.
     */
    private fun detectWaterTemp(
        fullText: String,
        spatialFields: Map<CanonicalField, String>
    ): String {
        spatialFields[CanonicalField.WATER_TEMP]?.let { raw ->
            val parsed = TempUnitHelper.parseLabelTemperatureToCelsius(raw, hasTempHeader = true)
            if (parsed.isNotBlank()) return parsed
        }
        return TempUnitHelper.parseLabelTemperatureToCelsius(fullText, hasTempHeader = false)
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
            val uri = java.net.URI(withScheme)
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

    private fun detectPassportUrl(fullText: String): String {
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

    private fun detectAndTranslateNotes(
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

        // Stacked single-line flavor notes (e.g. FRUCTE TROPICALE / CĂPȘUNI / BERGAMOTĂ)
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

    private fun detectCoffeeName(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>,
        detectedRoaster: String,
        allRoasterCandidates: List<String>,
        detectedCountry: String,
        detectedRegion: String,
        detectedFarm: String,
        detectedNotes: String,
        detectedProcess: String,
        detectedVariety: String,
        printedOriginFallback: String
    ): String {
        spatialFields[CanonicalField.NAME]?.let { n ->
            if (n.isNotBlank() &&
                !isExcludedAsName(n, detectedRoaster, allRoasterCandidates, detectedCountry, detectedRegion)
            ) {
                return n
            }
        }

        val normNotes = SearchUtils.normalize(detectedNotes)
        val candidates = lines.filter { line ->
            val cleaned = line.trim()
            val norm = SearchUtils.normalize(cleaned)

            val standaloneNumberCount = Regex("""\b\d+(?:[.,]\d+)?\b""").findAll(cleaned).count()
            val isRecipeSlash = cleaned.contains(Regex("""\d+(?:\.\d+)?\s*/""")) ||
                cleaned.contains(Regex("""/\s*\d+""")) ||
                (cleaned.contains('/') && cleaned.contains(Regex("""\d"""))) ||
                cleaned.contains(Regex("""\d+\s*(?:sec|seconds|s\b|g\b|ml\b)""")) ||
                standaloneNumberCount >= 3 ||
                isRecipeMashupOrExploreJunk(cleaned) ||
                cleaned.matches(Regex("""^[\d\s.,/|\-–:;lI!]+$"""))

            val isTechOrPackage = norm.contains("1000g") || norm.contains("250g") || norm.contains("500g") ||
                norm.contains("1000 g") || norm.contains("250 g") || norm.contains("500 g") ||
                norm.contains("250gr") || norm.contains("500gr") || norm.contains("1000gr") ||
                norm.contains("1000ge") || norm.contains("1 kg") || norm.contains("cantitate") ||
                norm.contains("boabe") || norm.contains("whole bean") ||
                norm.contains("single origin") || norm.contains("cafea de specialitate") ||
                norm.contains("aciditate") || norm.contains("acidity") ||
                norm.contains("luni") || norm.contains("zile") || norm.contains("odihna") ||
                norm.contains("cafeo") || norm.contains("dorobantilor") || norm.contains("timisoara") ||
                norm.contains("telefon") || norm.contains("prajita") || norm.contains("prajirii") ||
                norm.contains("roast date") || norm.contains("roasted") ||
                norm.contains("ambalat") ||
                norm.contains("distribuita") || norm.contains("termen") || norm.contains("valabilitate") ||
                norm.contains("recomandam") || norm.contains("roasted by") ||
                norm.contains("www.") || norm.contains("http") ||
                norm.contains("scor sca") || norm.startsWith("sca ") ||
                norm.contains("arabica") ||
                cleaned.matches(Regex(""".*\d{1,2}[./-]\d{1,2}[./-]\d{2,4}.*""")) ||
                cleaned.matches(Regex(""".*\d{4}[./-]\d{1,2}[./-]\d{1,2}.*""")) ||
                cleaned.matches(Regex(""".*\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|[o0]ct|n[o0]v|dec|ian|mai|iun|iul|noi|ene|abr|ago|dic|fev|avr|juin|juil|aout|dez|[o0]kt|marz|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)[a-z]*\.?\s+\d{2,4}.*""", RegexOption.IGNORE_CASE)) ||
                cleaned.matches(Regex(""".*\d{3,}\s*m\b.*""")) ||
                cleaned.matches(Regex(""".*\d{6,}.*"""))

            val isProcessLine = detectedProcess.isNotBlank() && norm == SearchUtils.normalize(detectedProcess)
            val isVarietyLine = detectedVariety.isNotBlank() && norm == SearchUtils.normalize(detectedVariety)
            val isExactProcessWord = LabelLanguageDictionary.translateProcess(cleaned).isNotBlank() &&
                norm.split(" ").size <= 2
            val isCompositeOriginProcess = (detectedRegion.isNotBlank() || detectedCountry.isNotBlank()) &&
                LabelLanguageDictionary.translateProcess(cleaned.split(Regex("""[\s,·/|]+""")).lastOrNull().orEmpty()).isNotBlank() &&
                ((detectedRegion.isNotBlank() && norm.contains(SearchUtils.normalize(detectedRegion))) ||
                    (detectedCountry.isNotBlank() && norm.contains(SearchUtils.normalize(detectedCountry))))
            val isExactRoastOrLevelWord = LabelLanguageDictionary.translateRoast(cleaned).isNotBlank() ||
                LabelLanguageDictionary.translateRoastLevel(cleaned).isNotBlank()

            cleaned.length in 3..55 &&
                !isRecipeSlash &&
                !isTechOrPackage &&
                !isProcessLine &&
                !isVarietyLine &&
                !isExactProcessWord &&
                !isCompositeOriginProcess &&
                !isExactRoastOrLevelWord &&
                LabelLanguageDictionary.matchLineAsHeader(cleaned) == null &&
                LabelLanguageDictionary.containsMultipleHeaderKeywords(cleaned).isEmpty() &&
                !isExcludedAsName(cleaned, detectedRoaster, allRoasterCandidates, detectedCountry, detectedRegion) &&
                CoffeeCountries.findCountry(cleaned) == null &&
                !norm.equals(SearchUtils.normalize(detectedFarm), ignoreCase = true) &&
                !norm.equals(normNotes, ignoreCase = true) &&
                !(normNotes.isNotBlank() && norm.contains(normNotes)) &&
                !(normNotes.isNotBlank() && SearchUtils.normalize(LabelLanguageDictionary.translateNotesToEnglish(cleaned)).let { eng ->
                    eng.length >= 3 && normNotes.contains(eng)
                }) &&
                !containsMultipleSensoryNotes(cleaned)
        }

        if (candidates.isNotEmpty()) {
            val first = candidates[0]
            val firstWords = first.split(" ")
            if (candidates.size > 1 &&
                firstWords.size <= 2 &&
                !first.lowercase().contains("bourbon") &&
                !first.lowercase().contains("geisha") &&
                !first.lowercase().contains("gesha") &&
                candidates[1].split(" ").size <= 2 &&
                (candidates[1].lowercase().contains("bourbon") ||
                    candidates[1].lowercase().contains("geisha") ||
                    candidates[1].lowercase().contains("gesha") ||
                    candidates[1].lowercase().contains("caturra") ||
                    candidates[1].lowercase().contains("catuai"))
            ) {
                return "$first ${candidates[1]}"
            }
            return first
        }

        // Coffee Name Fallback: use printed origin/region fallback, never invent.
        return printedOriginFallback.ifBlank { detectedRegion }
    }

    private fun verifyGeminiRoasterAgainstRawText(
        geminiRoaster: String,
        ocrRoaster: String,
        rawText: String
    ): String {
        val candidate = geminiRoaster.trim()
        if (candidate.isBlank()) return ""
        if (ocrRoaster.isNotBlank()) {
            return candidate
        }
        if (rawText.isBlank()) return candidate

        val normCandidate = SearchUtils.normalize(candidate)
        if (normCandidate.isBlank()) return ""
        val normRaw = SearchUtils.normalize(rawText)

        // Allow domain-derived roasters (e.g. www.evoque.coffee, www.cafeo.ro -> Morra Origini)
        val domainBrand = extractRoasterFromDomain(rawText)
        if (domainBrand.isNotBlank()) {
            val nDom = SearchUtils.normalize(domainBrand)
            if (nDom == normCandidate || editDistance(nDom, normCandidate) <= 2) {
                return candidate
            }
        }
        if (candidate.equals("Morra Origini", ignoreCase = true) &&
            (normRaw.contains("cafeo") || normRaw.contains("morra"))
        ) {
            return candidate
        }

        val candidateTokens = normCandidate.split(" ").filter { it.length >= 3 }
        if (candidateTokens.isEmpty()) return ""
        val rawTokens = normRaw.split(" ").filter { it.length >= 3 }

        val supportedByRawText = candidateTokens.all { tok ->
            if (Regex("""\b${Regex.escape(tok)}\b""").containsMatchIn(normRaw)) {
                true
            } else if (tok.length >= 5) {
                rawTokens.any { rt ->
                    kotlin.math.abs(rt.length - tok.length) <= 1 &&
                        rt.take(2) == tok.take(2) &&
                        editDistance(rt, tok) <= 1
                }
            } else {
                false
            }
        }
        return if (supportedByRawText) candidate else ""
    }

    private fun isRecipeMashupOrExploreJunk(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return false
        val norm = SearchUtils.normalize(trimmed)
        val tokens = norm.split(" ").filter { it.isNotBlank() }
        if (tokens.contains("explore") && (trimmed.contains('/') || trimmed.contains(Regex("""\d""")) || tokens.size <= 2)) {
            return true
        }
        if (norm == "explore") return true
        if (trimmed.contains('/') && trimmed.contains(Regex("""\d"""))) return true
        if (Regex("""\d+\p{L}+|\p{L}+\d+""").findAll(trimmed).count() >= 2) return true
        return false
    }

    private fun isExcludedAsName(
        text: String,
        detectedRoaster: String,
        allRoasterCandidates: List<String>,
        detectedCountry: String,
        detectedRegion: String
    ): Boolean {
        if (isRecipeMashupOrExploreJunk(text)) return true
        val norm = LabelLanguageDictionary.normalizeHeaderToken(text)
        val nonUnitWords = Regex("""\p{L}{2,}""").findAll(text)
            .map { it.value.lowercase() }
            .filterNot { it in setOf("ml", "gr", "sec", "min", "deg", "kg") }
            .toList()
        if (nonUnitWords.isEmpty()) return true
        if (Regex("""\b\d+(?:[.,]\d+)?\b""").findAll(text).count() >= 3 && nonUnitWords.size <= 1) return true
        if (NON_NAME_EXCLUSION_PHRASES.contains(norm)) return true
        if (LabelLanguageDictionary.containsGenericRoasterPhrase(text)) return true
        if (norm.contains("100 arabica") || norm == "arabica") return true
        if (norm.contains("scor sca") || norm.startsWith("sca ")) return true
        if (norm.contains("www.") || norm.contains("http") ||
            Regex("""[a-z0-9-]+\.(?:coffee|ro|com|co\.uk|eu|org|io|net)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
        ) {
            return true
        }
        if (detectedRoaster.isNotBlank()) {
            val normRoaster = SearchUtils.normalize(detectedRoaster)
            val normTypoFixed = SearchUtils.normalize(LabelLanguageDictionary.normalizeKnownBrandOcrTypos(text))
            if (normRoaster == norm || normRoaster == normTypoFixed) return true
            if (normRoaster.length >= 4 && !norm.contains(" ") &&
                kotlin.math.abs(norm.length - normRoaster.length) <= 1 &&
                editDistance(norm, normRoaster) <= 2
            ) {
                return true
            }
        }
        if (allRoasterCandidates.any {
                !LabelLanguageDictionary.isGenericRoasterPhrase(it) &&
                    it.length >= 3 &&
                    Regex("""\b${Regex.escape(SearchUtils.normalize(it))}\b""").containsMatchIn(norm)
            }
        ) {
            return true
        }
        if (isPlainOriginLine(text, detectedCountry, detectedRegion)) return true
        return false
    }

    /**
     * Checks if a line consists solely of recognized country + region/alias tokens
     * (e.g. "Etiopia, Sidamo, Bombe", "Sidamo, Ethiopia", "Rwanda Gisagara", "SIDAMO").
     */
    private fun isPlainOriginLine(
        text: String,
        detectedCountry: String,
        detectedRegion: String
    ): Boolean {
        val tokens = text.split(Regex("""[,·|/\s]+"""))
            .map { SearchUtils.normalize(it) }
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false

        // A single-token line that does NOT equal the detected canonical region or a canonical region name
        // (e.g. "ARORESA" when region is "Sidama") is the lot/coffee name, not a plain origin line.
        if (tokens.size == 1) {
            val tok = tokens[0]
            if (CoffeeCountries.findCountry(tok) != null) return true
            if (detectedRegion.isNotBlank() && SearchUtils.normalize(detectedRegion) == tok) return true
            if (detectedCountry.isNotBlank()) {
                val regions = CoffeeCountries.regionsForCountry(detectedCountry)
                val matchesCanonical = regions.any { SearchUtils.normalize(it.canonicalName) == tok }
                if (matchesCanonical) return true
                // Allow primary spelling equivalents of the detected region itself (e.g. Sidamo for Sidama)
                val activeReg = regions.firstOrNull { SearchUtils.normalize(it.canonicalName) == SearchUtils.normalize(detectedRegion) }
                if (activeReg != null && activeReg.aliases.any { SearchUtils.normalize(it) == tok && editDistance(tok, SearchUtils.normalize(activeReg.canonicalName)) <= 2 }) {
                    return true
                }
            }
            return false
        }

        val regionTokens = buildSet {
            if (detectedRegion.isNotBlank()) {
                add(SearchUtils.normalize(detectedRegion))
                detectedRegion.split(Regex("""[,·|/\s]+""")).forEach { add(SearchUtils.normalize(it)) }
            }
            if (detectedCountry.isNotBlank()) {
                CoffeeCountries.regionsForCountry(detectedCountry).forEach { info ->
                    info.allNames().forEach { name ->
                        add(SearchUtils.normalize(name))
                        name.split(" ").forEach { add(SearchUtils.normalize(it)) }
                    }
                }
            }
        }.filter { it.isNotBlank() }.toSet()

        return tokens.all { tok ->
            CoffeeCountries.findCountry(tok) != null || regionTokens.contains(tok)
        }
    }

    private fun containsMultipleSensoryNotes(line: String): Boolean {
        val lower = SearchUtils.normalize(line)
        val count = SENSORY_FLAVOR_WORDS.count { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
        return count >= 2
    }

    private fun cleanAgainstTrailingHeaders(raw: String): String {
        var s = raw.trim()
        val cutRegex = Regex("""(?i)\b(?:processing|procesare|process|lavorazione|proceso|traitement|aufbereitung|variet(?:y|al|ate|a|ad|e)|altitud(?:e|ine|)|grower|cultivator|roast(?:ing)?\s+profile|roast\s+level|roast\s+date|data\s+prajirii|profil\w*)\b.*""")
        s = s.replace(cutRegex, "")
        return s.trim().trim('/', '-', ':', '·', ',').trim()
    }

    private fun stripInlineProcessVarietyAltitude(raw: String): String {
        val cutRegex = Regex("""(?i)\b(?:washed|natural|honey|anaerobic|double\s+washed|fully\s+washed|thermal\w*|geisha|bourbon|heirloom|caturra|milenio|\d{3,4}\s*m\b).*""")
        return raw.replace(cutRegex, "").trim().trim(',', '-', '/', '·').trim()
    }

    private fun cleanRegionValue(region: String): String {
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

    private fun cleanNameAgainstRegion(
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

    private fun editDistance(a: String, b: String): Int {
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

    private fun pickBetterRegion(primary: String, secondary: String, fallback: String): String {
        return primary.ifBlank { secondary }.ifBlank { fallback }
    }

    private fun pickBetterName(
        first: String,
        second: String,
        combined: String,
        country: String,
        zone: String
    ): String {
        val isFirstGenericOrigin = first.isBlank() ||
            first.equals(country, ignoreCase = true) ||
            first.equals(zone, ignoreCase = true) ||
            isPlainOriginLine(first, country, zone)
        if (isFirstGenericOrigin) {
            if (second.isNotBlank() && !isPlainOriginLine(second, country, zone)) return second
            if (combined.isNotBlank()) return combined
            return first.ifBlank { second }
        }
        return first
    }

    private fun buildOriginString(country: String, region: String, farm: String, existing: String): String {
        return when {
            country.isNotBlank() && region.isNotBlank() -> "$country · $region"
            country.isNotBlank() && farm.isNotBlank() -> "$country · $farm"
            else -> country.ifBlank { region }.ifBlank { farm }.ifBlank { existing }
        }
    }

    private fun applyExistingLibraryAutocomplete(
        result: ParsedLensResult,
        fullText: String,
        existingCoffees: List<CoffeeWithRecipes>
    ): ParsedLensResult {
        if (existingCoffees.isEmpty()) return result
        val normFull = SearchUtils.normalize(fullText)
        val normRoaster = SearchUtils.normalize(result.roaster)
        val normName = SearchUtils.normalize(result.name)

        val matchedExisting = existingCoffees.firstOrNull { cwr ->
            val c = cwr.coffee
            val cRoasterNorm = SearchUtils.normalize(c.roaster)
            val cNameNorm = SearchUtils.normalize(c.name)
            val roasterOk = normRoaster.isNotBlank() && cRoasterNorm == normRoaster
            val nameOk = cNameNorm.length >= 3 && (
                (normName.isNotBlank() && (cNameNorm.contains(normName) || normName.contains(cNameNorm))) ||
                    Regex("""\b${Regex.escape(cNameNorm)}\b""").containsMatchIn(normFull)
                )
            roasterOk && nameOk
        } ?: existingCoffees.firstOrNull { cwr ->
            if (normRoaster.isNotBlank()) return@firstOrNull false
            val c = cwr.coffee
            val cNameNorm = SearchUtils.normalize(c.name)
            cNameNorm.length >= 5 &&
                Regex("""\b${Regex.escape(cNameNorm)}\b""").containsMatchIn(normFull) &&
                (result.originCountry.isBlank() || c.displayCountry.equals(result.originCountry, ignoreCase = true))
        } ?: return result

        val c = matchedExisting.coffee
        // Never autofill roaster when no roaster name was printed/detected on the scanned bag
        val finalRoaster = if (result.roaster.isBlank()) {
            ""
        } else if (result.roaster.equals(c.roaster, ignoreCase = true)) {
            c.roaster
        } else {
            result.roaster
        }
        val finalName = if (result.name.isBlank() || SearchUtils.normalize(c.name).contains(SearchUtils.normalize(result.name))) {
            c.name
        } else result.name
        val finalCountry = result.originCountry.ifBlank { c.displayCountry }
        val finalZone = if (result.originZone.isNotBlank()) {
            val isResultStaticAtlas = finalCountry.isNotBlank() &&
                CoffeeCountries.resolveCanonicalRegionForCountry(finalCountry, result.originZone).isNotBlank()
            if (!isResultStaticAtlas && c.displayZone.isNotBlank()) c.displayZone else result.originZone
        } else {
            c.displayZone
        }
        val finalFarm = result.farm.ifBlank { c.farm }
        val finalAltitude = result.altitude.ifBlank { if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude }
        val finalProcess = result.process.ifBlank { c.process }
        val finalVariety = result.variety.ifBlank { c.variety }
        val finalNotes = result.notes.ifBlank { c.notes }
        val finalRoastLevel = result.roastLevel.ifBlank { c.roastLevel }

        return result.copy(
            roaster = finalRoaster,
            name = finalName,
            originCountry = finalCountry,
            originZone = finalZone,
            farm = finalFarm,
            altitude = finalAltitude,
            origin = buildOriginString(finalCountry, finalZone, finalFarm, result.origin),
            process = finalProcess,
            variety = finalVariety,
            notes = finalNotes,
            roastLevel = finalRoastLevel
        )
    }
}
