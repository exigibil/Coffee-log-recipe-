package com.example.data.lens

import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
import kotlin.math.abs
import kotlin.math.min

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
    val roast: String = ""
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
        val time: String = ""
    )

    private val KNOWN_ROASTERS = listOf(
        "Morra Origini", "Morra", "Dropshoot", "Guido", "Mabo", "MaiMu", "MaiMu Coffee Roasters",
        "Corretto", "Manhattan", "Nomonym", "Sloane", "Pressco", "Olivo Coffee Culture", "Arusha", "Suno",
        "Kintsu", "Maison du caffee", "Meron", "Merom", "Unlabeled"
    )

    // Sensory flavor vocabulary across English + common multilingual roots for line detection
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
        "red berry", "dark berry", "berry", "berries", "stone fruit", "tropical",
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
        "explore", "single origin", "specialty coffee", "filter roast", "espresso roast",
        "whole bean", "boabe", "100% arabica", "arabica", "coffee roasters", "roasters",
        "roastery", "coffee roastery", "net weight", "greutate neta", "cantitate neta",
        "roasting profile", "profil prajire", "profil de prajire", "tasting notes",
        "filter", "espresso", "omni", "medium roast", "light roast", "dark roast"
    )

    /**
     * Normalizes ONLY unambiguous decimal commas/apostrophes inside a single number (never across spaces
     * like `"18.2, 40"`), protects 4-digit altitude separators, and fixes common OCR unit typos.
     * Does NOT mutate label headers (such as `"Varietal / Varietate"`) so header matching stays intact.
     */
    fun normalizeMultilingualText(text: String): String {
        var result = text
            // Protect 4-digit altitude thousand separators (e.g. 1,700-1,850m or 1.800 m -> 1700-1850m)
            .replace(Regex("""(?i)\b([1-3])[.,](\d{3})(?=\s*(?:m\b|masl\b|meters\b|m\.a\.s\.l\.?\b|[-–—/]\s*[1-3]))"""), "$1$2")
            // Convert comma/apostrophe ONLY when tightly flanked by digits with NO whitespace (Bug 7b fix)
            .replace(Regex("""(?<=\d)[,'](?=\d)"""), ".")
            .replace(Regex("""(?i)(?<=\d)\s*(?:soe|soc|seg|scc|so)\b"""), " sec")
            .replace(Regex("""(?i)(?<=\d)\s*(?:me|ne|nl|md)\b"""), " ml")

        // Normalize 3-digit handwriting dose missing a decimal point (e.g. "182 /" -> "18.2 /")
        result = result.replace(Regex("""\b(1[7-9]\d|200)\s*(?=[/|\\:–\-])""")) { match ->
            val v = match.groupValues[1]
            "${v.substring(0, 2)}.${v.substring(2)}"
        }
        return result
    }

    /**
     * Spatial + multi-page entry point used by Photo Upload and Live CameraX OCR.
     * Merges extracted fields across up to 2 sides without wiping layout information.
     */
    fun parsePages(
        pages: List<OcrScanPage>,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList()
    ): ParsedLensResult {
        val validPages = pages.filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        if (validPages.isEmpty()) return ParsedLensResult()
        if (validPages.size == 1) {
            return parseSinglePageInternal(validPages[0], knownRoasters, existingCoffees)
        }

        val combinedText = validPages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        val individualResults = validPages.map { parseSinglePageInternal(it, knownRoasters, emptyList()) }
        val combinedResult = parse(combinedText, knownRoasters, emptyList())

        var merged = individualResults.first()
        for (indiv in individualResults.drop(1)) {
            val rawCountry = merged.originCountry.ifBlank { indiv.originCountry }.ifBlank { combinedResult.originCountry }
            val rawZone = pickBetterRegion(merged.originZone, indiv.originZone, combinedResult.originZone)
            val (nextCountry, nextZone) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawZone)
            val nextFarm = merged.farm.ifBlank { indiv.farm }.ifBlank { combinedResult.farm }
            val nextOrigin = buildOriginString(nextCountry, nextZone, nextFarm, merged.origin.ifBlank { indiv.origin })

            val nextName = pickBetterName(merged.name, indiv.name, combinedResult.name, nextCountry, nextZone)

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
                waterTemp = merged.waterTemp.ifBlank { indiv.waterTemp }.ifBlank { combinedResult.waterTemp },
                passportUrl = normalizeValidHttpUrl(merged.passportUrl.ifBlank { indiv.passportUrl }.ifBlank { combinedResult.passportUrl }),
                grinderType = if (merged.grinderType != "Original") merged.grinderType else if (indiv.grinderType != "Original") indiv.grinderType else combinedResult.grinderType,
                grinderUpgrade = merged.grinderUpgrade.ifBlank { indiv.grinderUpgrade }.ifBlank { combinedResult.grinderUpgrade },
                roast = merged.roast.ifBlank { indiv.roast }.ifBlank { combinedResult.roast }
            )
        }

        // Apply remaining combined fields cleanly and re-validate country/region consistency
        val (finalCountry, finalZone) = CoffeeCountries.resolveCountryAndRegion(
            merged.originCountry.ifBlank { combinedResult.originCountry },
            pickBetterRegion(merged.originZone, combinedResult.originZone, "")
        )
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
            roast = merged.roast.ifBlank { combinedResult.roast }
        )

        return applyExistingLibraryAutocomplete(preLib, combinedText, existingCoffees)
    }

    /**
     * Text-only entry point (also used when user edits Raw Label Text manually or in unit tests).
     */
    fun parse(
        text: String,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList()
    ): ParsedLensResult {
        if (text.isBlank()) return ParsedLensResult()
        val page = OcrScanPage(text = text)
        return parseSinglePageInternal(page, knownRoasters, existingCoffees)
    }

    fun parseMultipleSides(
        texts: List<String>,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList()
    ): ParsedLensResult {
        val pages = texts.map { it.trim() }.filter { it.isNotEmpty() }.map { OcrScanPage(text = it) }
        return parsePages(pages, knownRoasters, existingCoffees)
    }

    /**
     * Merges Gemini Vision output with offline spatial OCR output.
     * - Prefers Gemini Vision for handwritten recipe numbers, visual roast profile circles, and clean names/notes.
     * - Enforces strict numeric ranges and zero-guessing roaster policy (never invents roaster if neither saw a printed name).
     * - Falls back cleanly to offline OCR values for any field Gemini Vision left blank.
     */
    fun mergeGeminiAndOcr(
        gemini: ParsedLensResult,
        ocr: ParsedLensResult,
        rawText: String,
        barcodeUrl: String = ""
    ): ParsedLensResult {
        val rawCountry = gemini.originCountry.ifBlank { ocr.originCountry }
        val rawZone = pickBetterRegion(gemini.originZone, ocr.originZone, "")
        val (country, zone) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawZone)
        val farm = gemini.farm.ifBlank { ocr.farm }
        val roaster = gemini.roaster.ifBlank { ocr.roaster }
        val name = cleanNameAgainstRegion(
            gemini.name.ifBlank { ocr.name },
            zone,
            country,
            rawText.ifBlank { ocr.rawText }
        )
        val validPassport = normalizeValidHttpUrl(
            barcodeUrl.ifBlank { ocr.passportUrl }.ifBlank { gemini.passportUrl }
        )

        return ParsedLensResult(
            rawText = rawText.ifBlank { ocr.rawText },
            roaster = roaster,
            name = name,
            originCountry = country,
            originZone = zone,
            farm = farm,
            altitude = gemini.altitude.ifBlank { ocr.altitude },
            origin = buildOriginString(country, zone, farm, ""),
            process = gemini.process.ifBlank { ocr.process },
            variety = gemini.variety.ifBlank { ocr.variety },
            notes = gemini.notes.ifBlank { ocr.notes },
            dose = gemini.dose.ifBlank { ocr.dose },
            yieldMl = gemini.yieldMl.ifBlank { ocr.yieldMl },
            time = gemini.time.ifBlank { ocr.time },
            grindSetting = gemini.grindSetting.ifBlank { ocr.grindSetting },
            waterTemp = gemini.waterTemp.ifBlank { ocr.waterTemp },
            passportUrl = validPassport,
            grinder = ocr.grinder,
            grinderType = ocr.grinderType,
            grinderUpgrade = ocr.grinderUpgrade,
            machine = ocr.machine,
            roast = gemini.roast.ifBlank { ocr.roast }
        )
    }

    private fun parseSinglePageInternal(
        page: OcrScanPage,
        knownRoasters: List<String>,
        existingCoffees: List<CoffeeWithRecipes>
    ): ParsedLensResult {
        val text = page.text
        if (text.isBlank()) {
            return if (page.barcodeUrl.isNotBlank()) ParsedLensResult(passportUrl = page.barcodeUrl) else ParsedLensResult()
        }

        val normalizedText = normalizeMultilingualText(text)
        val lines = normalizedText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fullText = normalizedText.replace("\n", " ")

        // Layout-aware spatial field map when ML Kit bounding boxes are provided
        val spatialFields = if (page.lines.isNotEmpty()) {
            val normalizedBoxes = page.lines.map { box ->
                box.copy(text = normalizeMultilingualText(box.text))
            }
            LabelLanguageDictionary.extractFieldsFromSpatialBlocks(normalizedBoxes)
        } else {
            emptyMap()
        }

        val allRoasterCandidates = (knownRoasters + KNOWN_ROASTERS)
            .distinct()
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }

        // 1. Roaster detection (Word-boundary ONLY; NEVER guess from logo)
        val detectedRoaster = detectRoaster(
            fullText = fullText,
            lines = lines,
            spatialFields = spatialFields,
            allRoasterCandidates = allRoasterCandidates
        )

        // 2. Process detection (Bug 7a fix: ONLY from Process/Procesare/etc. header or exact standalone process line)
        val detectedProcess = detectProcess(
            lines = lines,
            spatialFields = spatialFields
        )

        // 3. Variety detection
        val detectedVariety = detectVariety(
            fullText = fullText,
            lines = lines,
            spatialFields = spatialFields
        )

        // 4. Country, Region & Origin detection (strict country-scoped Atlas matching; zero raw-text leakage or contradiction)
        val (detectedCountry, detectedRegion) = detectOriginCountryAndRegion(
            fullText = fullText,
            lines = lines,
            spatialFields = spatialFields
        )

        // 4e. Producer / Farm detection across 7 languages + spatial blocks
        val detectedFarm = detectProducerOrFarm(
            lines = lines,
            spatialFields = spatialFields
        )

        // 5. Altitude detection (spatial field first, then fullText — strictly from label, never from Atlas)
        val spatialAltitude = spatialFields[CanonicalField.ALTITUDE].orEmpty()
        val detectedAltitude = if (spatialAltitude.isNotBlank()) {
            CoffeeDataScanner.extractAltitude(normalizeMultilingualText(spatialAltitude)).first
                .ifBlank { CoffeeDataScanner.extractAltitude(fullText).first }
        } else {
            CoffeeDataScanner.extractAltitude(fullText).first
        }

        // 6. Grinder Upgrade detection
        var grinderType = "Original"
        var grinderUpgrade = ""
        if (containsWord(fullText, "upgrade") || containsWord(fullText, "ssp") ||
            containsWord(fullText, "with sita") || containsWord(fullText, "burrs")
        ) {
            grinderType = "Upgrade"
            grinderUpgrade = when {
                containsWord(fullText, "ssp") -> "SSP Burrs"
                containsWord(fullText, "sita") -> "With sita"
                else -> "Upgraded"
            }
        }

        // 7. Roast Profile detection (Bug 7g: filled circle / marked option / explicit profile ONLY; "" if unmarked)
        val detectedRoast = detectRoastProfile(lines, fullText, spatialFields)

        // 8. Recipe numeric extraction with strict ranges (Dose 17–20g, Yield 35–40ml, Time 22–40s, Grind 0.1–30.0)
        val recipe = extractStrictRecipeNumbers(fullText, spatialFields)

        // 9. Water temperature detection
        val detectedWaterTemp = detectWaterTemp(fullText, spatialFields)

        // 10. Passport / QR / website URL (full URL preserved, http/https only)
        val detectedPassportUrl = normalizeValidHttpUrl(page.barcodeUrl)
            .ifBlank { detectPassportUrl(fullText) }

        // 11. Tasting notes extraction & multi-language English translation
        val detectedNotes = detectAndTranslateNotes(lines, spatialFields)

        // 12. Coffee name extraction
        val rawDetectedName = detectCoffeeName(
            lines = lines,
            spatialFields = spatialFields,
            detectedRoaster = detectedRoaster,
            allRoasterCandidates = allRoasterCandidates,
            detectedCountry = detectedCountry,
            detectedRegion = detectedRegion,
            detectedFarm = detectedFarm,
            detectedNotes = detectedNotes,
            detectedProcess = detectedProcess,
            detectedVariety = detectedVariety
        )

        val cleanedName = cleanNameAgainstRegion(rawDetectedName, detectedRegion, detectedCountry, fullText)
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
            dose = recipe.dose,
            yieldMl = recipe.yield,
            time = recipe.time,
            grindSetting = recipe.grind,
            waterTemp = detectedWaterTemp,
            passportUrl = detectedPassportUrl,
            grinder = "",
            grinderType = grinderType,
            grinderUpgrade = grinderUpgrade,
            machine = "",
            roast = detectedRoast
        )

        return applyExistingLibraryAutocomplete(baseResult, fullText, existingCoffees)
    }

    private fun containsWord(text: String, word: String): Boolean {
        return Regex("""(?i)\b${Regex.escape(word)}\b""").containsMatchIn(text)
    }

    private fun detectRoaster(
        fullText: String,
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>,
        allRoasterCandidates: List<String>
    ): String {
        val normFull = SearchUtils.normalize(fullText)

        // Spatial ROASTER header first
        spatialFields[CanonicalField.ROASTER]?.trim()?.let { r ->
            if (r.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(r) == null) {
                return r
            }
        }

        // Known specialty roasters with strict word boundaries (never bare substring contains)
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

        // Word-boundary match for all user & catalog roasters (Bug 7f fix)
        for (candidate in allRoasterCandidates.sortedByDescending { it.length }) {
            val normCandidate = SearchUtils.normalize(candidate)
            if (normCandidate.length >= 2) {
                val pattern = Regex("""\b${Regex.escape(normCandidate)}\b""")
                if (pattern.containsMatchIn(normFull) || containsWord(fullText, candidate)) {
                    return candidate
                }
            }
        }

        // Explicit Roaster header line (in any supported language)
        for (i in lines.indices) {
            val header = LabelLanguageDictionary.matchLineAsHeader(lines[i])
            if (header?.field == CanonicalField.ROASTER) {
                val value = header.inlineValue.ifBlank { lines.getOrNull(i + 1)?.trim().orEmpty() }
                if (value.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(value) == null) {
                    return value
                }
            }
        }

        // Generic line containing "roasters" / "roastery" / "specialty coffee"
        val roasterLine = lines.firstOrNull { line ->
            val lower = line.lowercase()
            (containsWord(lower, "roasters") || containsWord(lower, "roastery") ||
                containsWord(lower, "specialty coffee") || containsWord(lower, "roaster") ||
                containsWord(lower, "torrefazione") || containsWord(lower, "roesterei")) &&
                !lower.contains("100% arabica") &&
                CoffeeCountries.findCountry(line) == null &&
                LabelLanguageDictionary.translateProcess(line).isBlank() &&
                LabelLanguageDictionary.matchLineAsHeader(line) == null
        }
        if (roasterLine != null) {
            val lower = roasterLine.lowercase().trim()
            val isGeneric = lower == "coffee roasters" || lower == "roasters" || lower == "coffee roaster" ||
                lower == "roaster" || lower == "specialty coffee" ||
                lower == "specialty coffee roasters" || lower == "coffee roastery" || lower == "roastery"
            if (isGeneric) {
                val idx = lines.indexOf(roasterLine)
                if (idx > 0) {
                    val prev = lines[idx - 1].trim()
                    val prevLower = prev.lowercase()
                    if (prev.length in 2..30 &&
                        !prevLower.contains("coffee") && !prevLower.contains("origin") &&
                        !prevLower.contains("notes") && !prevLower.contains("filter") && !prevLower.contains("espresso")
                    ) {
                        return prev
                    }
                }
            } else {
                return roasterLine.trim()
            }
        }

        // Never guess if no roaster is found (e.g., monogram logo only)
        return ""
    }

    /**
     * Strict process extraction (Bug 7a fix):
     * Accepts ONLY values from Process headers (spatial or line-based) or exact standalone process lines.
     * Never pulls "honey", "natural", or "dry" out of tasting notes or free text!
     */
    private fun detectProcess(
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): String {
        // 1. Spatial block bound directly to PROCESS header
        spatialFields[CanonicalField.PROCESS]?.let { raw ->
            val translated = LabelLanguageDictionary.translateProcess(raw)
            if (translated.isNotBlank()) return translated
        }

        // 2. Explicit Process header line in any supported language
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

            // Merged multi-column header row on flattened text: e.g. "REGION / REGIUNE PROCESSING / PROCESARE"
            val multiHeaders = LabelLanguageDictionary.containsMultipleHeaderKeywords(line)
            if (multiHeaders.size >= 2 && multiHeaders.contains(CanonicalField.PROCESS) && i + 1 < lines.size) {
                val nextLine = lines[i + 1].trim()
                val translated = LabelLanguageDictionary.translateProcess(nextLine)
                if (translated.isNotBlank()) return translated
            }
        }

        // 3. Exact standalone line matching a canonical/multilingual process
        for (line in lines) {
            val trimmed = line.trim().trim('•', '·', '-', ':', ' ')
            if (trimmed.isBlank()) continue
            // Ensure entire standalone line IS just the process term (not a tasting note like "Honey, Peach")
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
        // 1. Spatial VARIETY header first
        spatialFields[CanonicalField.VARIETY]?.let { raw ->
            val cleaned = cleanAgainstTrailingHeaders(raw)
            if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                val translated = LabelLanguageDictionary.translateVariety(cleaned)
                val std = CoffeeVarietyManager.standardizeVariety(translated, null)
                if (std.isNotBlank()) return std
                return translated
            }
        }

        // 2. Explicit Variety header lines
        for (i in lines.indices) {
            val header = LabelLanguageDictionary.matchLineAsHeader(lines[i])
            if (header?.field == CanonicalField.VARIETY) {
                val rawVal = if (header.inlineValue.isNotBlank()) header.inlineValue else lines.getOrNull(i + 1).orEmpty()
                val cleaned = cleanAgainstTrailingHeaders(rawVal)
                if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                    val translated = LabelLanguageDictionary.translateVariety(cleaned)
                    val std = CoffeeVarietyManager.standardizeVariety(translated, null)
                    return std.ifBlank { translated }
                }
            }
        }

        // 3. Known coffee cultivars in text (keeping strict guard against "Colombia" country confusion)
        val extracted = CoffeeVarietyManager.scanAndExtractVarieties(fullText).filter { v ->
            if (v.equals("Colombia", ignoreCase = true)) {
                fullText.contains(Regex("""(?i)\b(?:variety|varietal\w*|variet\w*|varied\w*|sorte)\s*[:=-]?\s*colombia\b"""))
            } else {
                true
            }
        }
        if (extracted.isNotEmpty()) {
            return CoffeeVarietyManager.standardizeVariety(extracted.joinToString(", "), null)
                .ifBlank { extracted.joinToString(", ") }
        }

        // 4. Multilingual variety translations (e.g. "variedades nativas" -> "Heirloom")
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

    private fun detectOriginCountryAndRegion(
        fullText: String,
        lines: List<String>,
        spatialFields: Map<CanonicalField, String>
    ): Pair<String, String> {
        var detectedCountry = ""
        var detectedRegion = ""

        fun parseOriginCompositeValue(rawValue: String) {
            val parts = rawValue
                .split(Regex("""[,·|]"""))
                .map { cleanAgainstTrailingHeaders(it).trim() }
                .filter { it.isNotEmpty() && !CoffeeDataScanner.isMetersOrAltitude(it) }

            if (parts.isEmpty()) return

            val countryIdx = parts.indexOfFirst { CoffeeCountries.findCountry(it) != null }
            if (countryIdx >= 0) {
                val c = CoffeeCountries.findCountry(parts[countryIdx])!!
                if (detectedCountry.isBlank()) detectedCountry = c.canonicalName
                val regionParts = parts.filterIndexed { idx, _ -> idx != countryIdx }
                if (regionParts.isNotEmpty() && detectedRegion.isBlank()) {
                    detectedRegion = regionParts.joinToString(", ")
                }
            } else if (detectedRegion.isBlank()) {
                detectedRegion = parts.joinToString(", ")
            }
        }

        // 1. Check spatial COUNTRY / ORIGIN / REGION first
        spatialFields[CanonicalField.COUNTRY]?.let { raw ->
            CoffeeCountries.findCountry(raw)?.let { detectedCountry = it.canonicalName }
        }
        spatialFields[CanonicalField.ORIGIN]?.let { raw ->
            parseOriginCompositeValue(raw)
        }
        spatialFields[CanonicalField.REGION]?.let { raw ->
            val cleaned = cleanAgainstTrailingHeaders(raw)
            if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                val parts = cleaned.split(Regex("""[,·|]""")).map { it.trim() }.filter { it.isNotEmpty() }
                val countryIdx = parts.indexOfFirst { CoffeeCountries.findCountry(it) != null }
                if (countryIdx >= 0) {
                    val c = CoffeeCountries.findCountry(parts[countryIdx])!!
                    if (detectedCountry.isBlank()) detectedCountry = c.canonicalName
                    val reg = parts.filterIndexed { idx, _ -> idx != countryIdx }.joinToString(", ")
                    if (reg.isNotBlank()) detectedRegion = reg
                } else {
                    detectedRegion = cleaned
                }
            }
        }

        // 2. Line-by-line Origin / Country / Region headers (word-boundary safe: never matches "Origins Collection")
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
                        if (valStr.isNotBlank()) parseOriginCompositeValue(valStr)
                    }
                    CanonicalField.REGION -> {
                        if (detectedRegion.isBlank()) {
                            var valStr = header.inlineValue
                            if (valStr.isBlank() && i + 1 < lines.size) {
                                val next = lines[i + 1].trim()
                                if (LabelLanguageDictionary.matchLineAsHeader(next) == null) {
                                    valStr = next
                                }
                            }
                            val cleaned = stripInlineProcessVarietyAltitude(cleanAgainstTrailingHeaders(valStr))
                            if (cleaned.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(cleaned) == null) {
                                detectedRegion = cleaned
                            }
                        }
                    }
                    else -> Unit
                }
            } else {
                // Merged multi-column header row on flattened text: e.g. "REGION / REGIUNE PROCESSING / PROCESARE"
                val multi = LabelLanguageDictionary.containsMultipleHeaderKeywords(line)
                if (multi.contains(CanonicalField.REGION) && detectedRegion.isBlank() && i + 1 < lines.size) {
                    val next = lines[i + 1].trim()
                    if (LabelLanguageDictionary.matchLineAsHeader(next) == null) {
                        val candidate = stripInlineProcessVarietyAltitude(cleanAgainstTrailingHeaders(next))
                        if (candidate.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(candidate) == null) {
                            detectedRegion = candidate
                        }
                    }
                }
            }
        }

        // 3. Fallback country detection anywhere in text
        if (detectedCountry.isBlank()) {
            CoffeeCountries.matchCountryInText(fullText)?.let {
                detectedCountry = it.first.canonicalName
            }
        }

        // 4. Fallback region detection from known coffee regions DB (scoped to detectedCountry when present)
        if (detectedRegion.isBlank()) {
            CoffeeCountries.matchRegionInText(fullText, detectedCountry.ifBlank { null })?.let { (region, country) ->
                detectedRegion = region
                if (detectedCountry.isBlank()) {
                    detectedCountry = country.canonicalName
                }
            }
        }

        val cleanedRawRegion = cleanRegionValue(detectedRegion)
        // Resolve strictly against CoffeeCountries Atlas:
        // - stores ONLY canonical region name belonging to country
        // - fixes any cross-country contradiction (e.g. Colombia + Sidamo -> Ethiopia / Sidama)
        // - leaves region empty ("") if there is no confident match (never copies raw label text)
        return CoffeeCountries.resolveCountryAndRegion(detectedCountry, cleanedRawRegion)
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

            // Explicit estate / grower phrasing on a standalone line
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
     * Roast circle / active roast profile detection (Bug 7g fix):
     * Detects filled dot ●, (●), [x], ✓, "(filled circle)" or explicit single roast profile header values.
     * Leaves blank ("") if unmarked (e.g. "Filter / Espresso / OMNI" with no active circle).
     */
    private fun detectRoastProfile(
        lines: List<String>,
        fullText: String,
        spatialFields: Map<CanonicalField, String>
    ): String {
        // Explicit spatial field
        spatialFields[CanonicalField.ROAST_PROFILE]?.let { raw ->
            val explicit = parseSingleMarkedRoast(raw)
            if (explicit.isNotBlank()) return explicit
        }

        // Check individual lines for filled indicator symbols or explicit single value after header
        for (i in lines.indices) {
            val line = lines[i]
            val markedOnLine = detectMarkedRoastInText(line)
            if (markedOnLine.isNotBlank()) return markedOnLine

            val header = LabelLanguageDictionary.matchLineAsHeader(line)
            if (header?.field == CanonicalField.ROAST_PROFILE) {
                val inlineOrNext = header.inlineValue.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                val markedNext = detectMarkedRoastInText(inlineOrNext)
                if (markedNext.isNotBlank()) return markedNext

                val single = parseSingleMarkedRoast(inlineOrNext)
                if (single.isNotBlank()) return single
            }
        }

        // Check fullText for filled circle hints (e.g. "Filter / Espresso (filled circle) / OMNI")
        return detectMarkedRoastInText(fullText)
    }

    private fun detectMarkedRoastInText(text: String): String {
        val patterns = listOf(
            "Filter" to listOf(
                Regex("""(?i)[●◉✔✓☑■]\s*(?:filter|filtru|filtro|filtre)\b"""),
                Regex("""(?i)\b(?:filter|filtru|filtro|filtre)\s*[●◉✔✓☑■]"""),
                Regex("""(?i)\[\s*[x✓✔]\s*\]\s*(?:filter|filtru|filtro|filtre)\b"""),
                Regex("""(?i)\b(?:filter|filtru|filtro|filtre)\s*\(\s*(?:●|filled(?:\s+circle)?|selected|active|x)\s*\)"""),
                Regex("""(?i)\(\s*(?:●|filled(?:\s+circle)?)\s*\)\s*(?:filter|filtru|filtro|filtre)\b""")
            ),
            "Espresso" to listOf(
                Regex("""(?i)[●◉✔✓☑■]\s*espresso\b"""),
                Regex("""(?i)\bespresso\s*[●◉✔✓☑■]"""),
                Regex("""(?i)\[\s*[x✓✔]\s*\]\s*espresso\b"""),
                Regex("""(?i)\bespresso\s*\(\s*(?:●|filled(?:\s+circle)?|selected|active|x)\s*\)"""),
                Regex("""(?i)\(\s*(?:●|filled(?:\s+circle)?)\s*\)\s*espresso\b""")
            ),
            "Omni" to listOf(
                Regex("""(?i)[●◉✔✓☑■]\s*omni(?:\s*roast)?\b"""),
                Regex("""(?i)\bomni(?:\s*roast)?\s*[●◉✔✓☑■]"""),
                Regex("""(?i)\[\s*[x✓✔]\s*\]\s*omni(?:\s*roast)?\b"""),
                Regex("""(?i)\bomni(?:\s*roast)?\s*\(\s*(?:●|filled(?:\s+circle)?|selected|active|x)\s*\)"""),
                Regex("""(?i)\(\s*(?:●|filled(?:\s+circle)?)\s*\)\s*omni(?:\s*roast)?\b""")
            )
        )
        for ((canonical, regexList) in patterns) {
            if (regexList.any { it.containsMatchIn(text) }) {
                return canonical
            }
        }
        return ""
    }

    private fun parseSingleMarkedRoast(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        // If multiple profiles listed on the same line without markers (e.g. "Filter / Espresso / OMNI"), do NOT guess
        val norm = LabelLanguageDictionary.normalizeHeaderToken(trimmed)
        val hasFilter = Regex("""\b(?:filter|filtru|filtro|filtre|filterkaffee|coado)\b""").containsMatchIn(norm)
        val hasEspresso = Regex("""\bespresso\b""").containsMatchIn(norm)
        val hasOmni = Regex("""\bomni\b""").containsMatchIn(norm)
        val count = listOf(hasFilter, hasEspresso, hasOmni).count { it }
        if (count != 1) return ""
        return when {
            hasFilter -> "Filter"
            hasEspresso -> "Espresso"
            hasOmni -> "Omni"
            else -> ""
        }
    }

    private fun extractStrictRecipeNumbers(
        fullText: String,
        spatialFields: Map<CanonicalField, String>
    ): ExtractedRecipe {
        var dose = ""
        var yield = ""
        var time = ""
        var grind = ""

        // 1. Spatial single-parameter fields if explicitly labeled
        spatialFields[CanonicalField.DOSE]?.let { dose = extractFirstValidInRange(it, MIN_DOSE, MAX_DOSE) }
        spatialFields[CanonicalField.YIELD]?.let { yield = extractFirstValidInRange(it, MIN_YIELD, MAX_YIELD) }
        spatialFields[CanonicalField.TIME]?.let { time = extractFirstValidInRange(it, MIN_TIME, MAX_TIME) }
        spatialFields[CanonicalField.GRIND]?.let { grind = extractFirstValidInRange(it, MIN_GRIND, MAX_GRIND) }

        // 2. Strip packaging net weights, altitudes, dates, barcodes BEFORE tuple/labeled matching
        val cleanRecipeText = stripNonRecipeNumericNoise(fullText)

        // 3. Try handwritten or slash-delimited 4-tuple / 3-tuple recipe
        val hw = extractHandwrittenOrSlashRecipe(cleanRecipeText)
        if (hw != null) {
            if (dose.isBlank()) dose = hw.dose
            if (grind.isBlank()) grind = hw.grind
            if (yield.isBlank()) yield = hw.yield
            if (time.isBlank()) time = hw.time
        }

        // 4. Explicit labeled recipe patterns across all supported languages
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

        // 5. Fallback proximity numbers ONLY for truly unlabeled tokens when a recipe cue is present
        // Strip all explicitly labeled or unit-tagged tokens first so an out-of-range "Grind: 35" never leaks into "Yield"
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
                cleanRecipeText.contains("/")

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

        return ExtractedRecipe(dose = dose, grind = grind, yield = yield, time = time)
    }

    private fun stripNonRecipeNumericNoise(text: String): String {
        return text
            // Only strip real calendar dates (4-digit year or dot-delimited dd.mm.yy) so brew tuples like "18/36/28" are never removed
            .replace(Regex("""\b(?:0?[1-9]|[12]\d|3[01])[./-](?:0?[1-9]|1[0-2])[./-](?:19|20)\d{2}\b"""), " ")
            .replace(Regex("""\b(?:0?[1-9]|[12]\d|3[01])\.(?:0?[1-9]|1[0-2])\.\d{2}\b"""), " ")
            .replace(Regex("""(?i)\b\d{3,4}\s*[-–—]\s*\d{3,4}\s*(?:m|masl|meters)\b"""), " ") // altitude ranges
            .replace(Regex("""(?i)\b\d{3,4}\s*(?:m|masl|meters)\b"""), " ") // single altitudes
            .replace(Regex("""(?i)\b(?:100|150|200|227|250|340|400|500|750|1000)\s*g(?:e)?\b"""), " ") // bag net weight (never dose)
            .replace(Regex("""(?i)\b\d+(?:\.\d+)?\s*kg\b"""), " ") // 1 kg bag weight
            .replace(Regex("""(?i)(?:water\s*temp\w*|temperatura\w*|temp)\s*[:=]?\s*\d{2,3}(?:\.\d)?\s*°?\s*c?\b"""), " ")
            .replace(Regex("""(?<![\d.])(?:8[0-9]|9[0-9]|100)\s*°\s*c?\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\b\d{6,}\b"""), " ") // barcodes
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

    private fun extractHandwrittenOrSlashRecipe(normalized: String): ExtractedRecipe? {
        fun tryExtract4Tuple(v1Str: String, v2Str: String, v3Str: String, v4Str: String): ExtractedRecipe? {
            val d1 = v1Str.toDoubleOrNull() ?: return null
            val d2 = v2Str.toDoubleOrNull() ?: return null
            val d3 = v3Str.toDoubleOrNull() ?: return null
            val d4 = v4Str.toDoubleOrNull() ?: return null

            fun isD(v: Double) = v in MIN_DOSE..MAX_DOSE
            fun isY(v: Double) = v in MIN_YIELD..MAX_YIELD
            fun isT(v: Double) = v in MIN_TIME..MAX_TIME
            fun isG(v: Double) = v in MIN_GRIND..MAX_GRIND

            // Order B: Dose / Yield / Time / Grind
            if (isD(d1) && isY(d2) && isT(d3) && isG(d4)) {
                return ExtractedRecipe(dose = v1Str, yield = v2Str, time = v3Str, grind = v4Str)
            }
            // Order A: Dose / Grind / Yield / Time (e.g. 18.2 / 6.8 / 40ml / 30 sec)
            if (isD(d1) && isG(d2) && isY(d3) && isT(d4)) {
                return ExtractedRecipe(dose = v1Str, grind = v2Str, yield = v3Str, time = v4Str)
            }
            // Order C: Dose / Yield / Grind / Time
            if (isD(d1) && isY(d2) && isG(d3) && isT(d4)) {
                return ExtractedRecipe(dose = v1Str, yield = v2Str, grind = v3Str, time = v4Str)
            }
            // Order D: Dose / Time / Yield / Grind
            if (isD(d1) && isT(d2) && isY(d3) && isG(d4)) {
                return ExtractedRecipe(dose = v1Str, time = v2Str, yield = v3Str, grind = v4Str)
            }
            return null
        }

        fun tryExtract3Tuple(v1Str: String, v2Str: String, v3Str: String): ExtractedRecipe? {
            val d1 = v1Str.toDoubleOrNull() ?: return null
            val d2 = v2Str.toDoubleOrNull() ?: return null
            val d3 = v3Str.toDoubleOrNull() ?: return null

            fun isD(v: Double) = v in MIN_DOSE..MAX_DOSE
            fun isY(v: Double) = v in MIN_YIELD..MAX_YIELD
            fun isT(v: Double) = v in MIN_TIME..MAX_TIME
            fun isG(v: Double) = v in MIN_GRIND..MAX_GRIND

            if (isD(d1) && isY(d2) && isT(d3)) {
                return ExtractedRecipe(dose = v1Str, yield = v2Str, time = v3Str, grind = "")
            }
            if (isD(d1) && isG(d2) && isY(d3) && !isY(d2)) {
                return ExtractedRecipe(dose = v1Str, grind = v2Str, yield = v3Str, time = "")
            }
            if (isD(d1) && isG(d2) && isT(d3) && !isY(d3)) {
                return ExtractedRecipe(dose = v1Str, grind = v2Str, time = v3Str, yield = "")
            }
            return null
        }

        val regexPatterns = listOf(
            // Intervening printed word like EXPLORE between numbers: "18.2 / 6.8 / EXPLORE / 40ml / 30 sec"
            Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,2}(?:\.\d{1,2})?)\s*(?:[/|\\:–\-](?:\s*[A-Za-z0-9]{2,14}\s*)?[/|\\:–\-]|[/|\\:–\-]?\s*[A-Za-z0-9]{2,14}\s*[/|\\:–\-]|[/|\\:–\-])\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s*[/|\\:–\-]?\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:sec|soe|s)?"""),
            // Standard 4-tuple: 18.2 / 6.8 / 40ml / 30 sec
            Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:sec|soe|s)?"""),
            // 4-tuple with trailing space
            Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s+(\d{1,3}(?:\.\d{1,2})?)\s*(?:sec|soe|s)?"""),
            // Header + space separated
            Regex("""(?i)(?:recipe|extraction|reteta|rețetă|receta|recette|rezept|ricetta|rutctie)[:=|\s]+(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-\s]\s*(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-\s]\s*(\d{1,3}(?:\.\d{1,2})?)\s*[/|\\:–\-\s]\s*(\d{1,3}(?:\.\d{1,2})?)""")
        )

        for (p in regexPatterns) {
            for (m in p.findAll(normalized)) {
                val candidate = tryExtract4Tuple(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
                if (candidate != null) return candidate
            }
        }

        // Proximity 4-number scan across multi-line/overlapping OCR fragments
        val numMatches = Regex("""(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)(?![\d.])""").findAll(normalized).toList()
        for (i in 0 until numMatches.size - 3) {
            val m1 = numMatches[i]
            val m2 = numMatches[i + 1]
            val m3 = numMatches[i + 2]
            val m4 = numMatches[i + 3]

            val spanStart = m1.range.first
            val spanEnd = m4.range.last
            if (spanEnd - spanStart <= 120) {
                val candidate = tryExtract4Tuple(m1.value, m2.value, m3.value, m4.value)
                if (candidate != null) {
                    val spanText = normalized.substring(spanStart, spanEnd).lowercase()
                    if (spanText.contains("/") || spanText.contains("\\") || spanText.contains("|") ||
                        spanText.contains(":") || spanText.contains("ml") || spanText.contains("sec")
                    ) {
                        return candidate
                    }
                }
            }
        }

        val threeTupleRegex = Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:sec|soe|s)?""")
        val threeMatch = threeTupleRegex.find(normalized)
        if (threeMatch != null) {
            val candidate = tryExtract3Tuple(threeMatch.groupValues[1], threeMatch.groupValues[2], threeMatch.groupValues[3])
            if (candidate != null) return candidate
        }
        return null
    }

    private fun detectWaterTemp(
        fullText: String,
        spatialFields: Map<CanonicalField, String>
    ): String {
        spatialFields[CanonicalField.WATER_TEMP]?.let { raw ->
            val m = Regex("""(\d{2}(?:\.\d)?)""").find(raw)
            val v = m?.groupValues?.get(1)?.toDoubleOrNull()
            if (v != null && v in 80.0..100.0) return "${m.groupValues[1]}°C"
        }
        val tempRegex = Regex("""(?i)(?:water\s*temp(?:erature)?|temperatura\s*(?:apei|acqua|del\s*agua)?|wassertemperatur|temp)\s*[:=]?\s*(\d{2}(?:\.\d)?)\s*(?:°\s*C|°|C\b)?""")
        val tempMatch = tempRegex.find(fullText)
        if (tempMatch != null) {
            val v = tempMatch.groupValues[1].toDoubleOrNull()
            if (v != null && v in 80.0..100.0) return "${tempMatch.groupValues[1]}°C"
        }
        val standaloneTemp = Regex("""(?<![\d.])(8[5-9]|9[0-9]|100)\s*(?:°\s*C|°C|°)\b""").find(fullText)
        if (standaloneTemp != null) {
            return "${standaloneTemp.groupValues[1]}°C"
        }
        return ""
    }

    fun normalizeValidHttpUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('.', ',', ';', ')', '>', '"', '\'')
        if (trimmed.isBlank()) return ""
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> "http://" + trimmed.substring(7)
            trimmed.startsWith("www.", ignoreCase = true) -> "https://$trimmed"
            trimmed.contains("://") -> return "" // Reject non-http/https schemes like ftp://, javascript:, file://, mailto:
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
        val urlRegex = Regex("""(?i)\b(https?://[^\s<>"{}|\\^`\[\]]+|www\.[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)+(?:/[^\s<>"{}|\\^`\[\]]*)?|[a-zA-Z0-9-]+\.(?:ro|com|coffee|org|io|net|eu|co|uk|de|fr|it|es)/[^\s<>"{}|\\^`\[\]]*)""")
        val urlMatch = urlRegex.find(fullText) ?: return ""
        val raw = urlMatch.groupValues[1].trimEnd('.', ',', ';', ')', '>', '"', '\'')
        val candidate = if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            raw
        } else {
            "https://$raw"
        }
        return normalizeValidHttpUrl(candidate)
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

        // Check A: Bullet or dash separated flavor line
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

        // Check B: Explicit Notes header line in any supported language
        for (i in lines.indices) {
            val header = LabelLanguageDictionary.matchLineAsHeader(lines[i])
            if (header?.field == CanonicalField.NOTES) {
                val valStr = if (header.inlineValue.isNotBlank()) header.inlineValue else lines.getOrNull(i + 1).orEmpty()
                if (valStr.isNotBlank() && LabelLanguageDictionary.matchHeaderPhrase(valStr) == null) {
                    return LabelLanguageDictionary.translateNotesToEnglish(valStr)
                }
            }
        }

        // Check C: Line containing >= 2 sensory flavor words
        val multiFlavorLine = lines.firstOrNull { line ->
            val lower = SearchUtils.normalize(line)
            val matches = SENSORY_FLAVOR_WORDS.count { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
            matches >= 2 && !lower.contains("recomandam") && !lower.contains("valabilitate") &&
                LabelLanguageDictionary.matchLineAsHeader(line) == null
        }
        if (multiFlavorLine != null) {
            return LabelLanguageDictionary.translateNotesToEnglish(multiFlavorLine)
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
        detectedVariety: String
    ): String {
        spatialFields[CanonicalField.NAME]?.let { n ->
            if (n.isNotBlank() && !isExcludedAsName(n, detectedRoaster, allRoasterCandidates)) {
                return n
            }
        }

        val normNotes = SearchUtils.normalize(detectedNotes)
        val candidates = lines.filter { line ->
            val cleaned = line.trim()
            val norm = SearchUtils.normalize(cleaned)

            val isRecipeSlash = cleaned.contains(Regex("""\d+(?:\.\d+)?\s*/""")) ||
                cleaned.contains(Regex("""/\s*\d+""")) ||
                cleaned.contains(Regex("""\d+\s*(?:sec|seconds|s\b|g\b|ml\b)"""))

            val isTechOrPackage = norm.contains("1000g") || norm.contains("250g") || norm.contains("500g") ||
                norm.contains("1000 g") || norm.contains("250 g") || norm.contains("500 g") ||
                norm.contains("1000ge") || norm.contains("1 kg") || norm.contains("cantitate") ||
                norm.contains("cafeo") || norm.contains("dorobantilor") || norm.contains("timisoara") ||
                norm.contains("telefon") || norm.contains("prajita") || norm.contains("ambalat") ||
                norm.contains("distribuita") || norm.contains("termen") || norm.contains("valabilitate") ||
                norm.contains("recomandam") || norm.contains("roasted by") ||
                cleaned.matches(Regex(""".*\d{2}\.\d{2}\.\d{4}.*""")) ||
                cleaned.matches(Regex(""".*\d{3,}\s*m\b.*""")) ||
                cleaned.matches(Regex(""".*\d{6,}.*"""))

            val isProcessLine = detectedProcess.isNotBlank() && norm == SearchUtils.normalize(detectedProcess)
            val isVarietyLine = detectedVariety.isNotBlank() && norm == SearchUtils.normalize(detectedVariety)
            val isExactProcessWord = LabelLanguageDictionary.translateProcess(cleaned).isNotBlank() &&
                norm.split(" ").size <= 2

            cleaned.length in 3..55 &&
                !isRecipeSlash &&
                !isTechOrPackage &&
                !isProcessLine &&
                !isVarietyLine &&
                !isExactProcessWord &&
                LabelLanguageDictionary.matchLineAsHeader(cleaned) == null &&
                LabelLanguageDictionary.containsMultipleHeaderKeywords(cleaned).isEmpty() &&
                !isExcludedAsName(cleaned, detectedRoaster, allRoasterCandidates) &&
                !norm.equals(SearchUtils.normalize(detectedCountry), ignoreCase = true) &&
                CoffeeCountries.findCountry(cleaned) == null &&
                !norm.equals(SearchUtils.normalize(detectedRegion), ignoreCase = true) &&
                !norm.equals(SearchUtils.normalize(detectedFarm), ignoreCase = true) &&
                !norm.equals(normNotes, ignoreCase = true) &&
                !(normNotes.isNotBlank() && norm.contains(normNotes)) &&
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

        // Only fallback to region if it's genuinely printed on the label; never invent from thin air
        return detectedRegion
    }

    private fun isExcludedAsName(
        text: String,
        detectedRoaster: String,
        allRoasterCandidates: List<String>
    ): Boolean {
        val norm = LabelLanguageDictionary.normalizeHeaderToken(text)
        if (NON_NAME_EXCLUSION_PHRASES.contains(norm)) return true
        if (detectedRoaster.isNotBlank() && SearchUtils.normalize(detectedRoaster) == norm) return true
        if (allRoasterCandidates.any { it.length >= 3 && Regex("""\b${Regex.escape(SearchUtils.normalize(it))}\b""").containsMatchIn(norm) }) {
            return true
        }
        return false
    }

    private fun containsMultipleSensoryNotes(line: String): Boolean {
        val lower = SearchUtils.normalize(line)
        val count = SENSORY_FLAVOR_WORDS.count { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
        return count >= 2
    }

    private fun cleanAgainstTrailingHeaders(raw: String): String {
        var s = raw.trim()
        // Remove any appended header term if merged horizontally (e.g. "Sidama, Aroresa PROCESSING")
        val cutRegex = Regex("""(?i)\b(?:processing|procesare|process|lavorazione|proceso|traitement|aufbereitung|variet(?:y|al|ate|a|ad|e)|altitud(?:e|ine|)|grower|cultivator|roast(?:ing)?\s+profile|profil\w*)\b.*""")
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

    /**
     * If OCR read a minor typo of a region name as the standalone coffee name (e.g. "AROROESA" -> "Aroresa"
     * when "Aroresa" is in region / known Ethiopia regions), normalize cleanly without altering valid uppercase names like "ARORESA".
     */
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
        if (first.isBlank() ||
            first.equals(country, ignoreCase = true) ||
            first.equals(zone, ignoreCase = true)
        ) {
            return second.ifBlank { combined }.ifBlank { first }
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
            val c = cwr.coffee
            val cNameNorm = SearchUtils.normalize(c.name)
            cNameNorm.length >= 5 &&
                Regex("""\b${Regex.escape(cNameNorm)}\b""").containsMatchIn(normFull) &&
                (result.originCountry.isBlank() || c.displayCountry.equals(result.originCountry, ignoreCase = true))
        } ?: return result

        val c = matchedExisting.coffee
        val finalRoaster = when {
            result.roaster.isBlank() && c.roaster.isNotBlank() && !c.roaster.equals("Unlabeled", ignoreCase = true) -> c.roaster
            result.roaster.equals(c.roaster, ignoreCase = true) -> c.roaster
            else -> result.roaster
        }
        val finalName = if (result.name.isBlank() || SearchUtils.normalize(c.name).contains(SearchUtils.normalize(result.name))) {
            c.name
        } else result.name
        val finalCountry = result.originCountry.ifBlank { c.displayCountry }
        val finalZone = result.originZone.ifBlank { c.displayZone }
        val finalFarm = result.farm.ifBlank { c.farm }
        val finalAltitude = result.altitude.ifBlank { if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude }
        val finalProcess = result.process.ifBlank { c.process }
        val finalVariety = result.variety.ifBlank { c.variety }
        val finalNotes = result.notes.ifBlank { c.notes }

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
            notes = finalNotes
        )
    }
}
