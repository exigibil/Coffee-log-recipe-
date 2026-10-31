package com.example.data.lens

import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.variety.CoffeeVarietyManager

data class ParsedLensResult(
    val rawText: String = "",
    val roaster: String = "",
    val name: String = "",
    val originCountry: String = "",
    val originZone: String = "", // Represents Region
    val farm: String = "",
    val origin: String = "",
    val process: String = "",
    val variety: String = "",
    val notes: String = "",
    val dose: String = "",
    val yieldMl: String = "",
    val time: String = "",
    val grindSetting: String = "",
    val grinder: String = "",
    val grinderType: String = "Original",
    val grinderUpgrade: String = "",
    val machine: String = "",
    val roast: String = "Espresso"
)

object CoffeeLensParser {

    private val KNOWN_ROASTERS = listOf(
        "Dropshoot", "Guido", "Mabo", "Corretto", "Manhattan", "Nomonym", "Sloane", "Pressco",
        "Olivo Coffee Culture", "Arusha", "Suno", "Kintsu", "Maison du caffee", "Meron", "Unlabeled"
    )

    private val KNOWN_PROCESSES = listOf(
        "Thermal Fermentation", "Extended Fermentation", "Thermal Shock", "Super Natural",
        "Anaerobic Natural", "Heirloom Natural", "Anaerobic Washed", "Double Fermentation",
        "Washed", "Natural", "Honey", "Anaerobic", "Dry", "Experimental"
    )

    private val KNOWN_ORIGINS = listOf(
        "Kenya", "Costa Rica", "Ethiopia", "Colombia", "Columbia", "Peru", "Guatemala",
        "Burundi", "Panama", "El Salvador", "Indonesia", "Tanzania", "Mexico", "Honduras",
        "Rwanda", "Uganda", "Papua New Guinea", "Brazil", "Yemen", "Ecuador"
    )

    // Comprehensive coffee flavor wheel sensory vocabulary:
    // Fruits, Candies, Plants, Aromatic plants, Florals, Herbs, Sweet/Spices
    private val SENSORY_FLAVOR_WORDS = listOf(
        // Fruits
        "papaya", "passion fruit", "passionfruit", "grapefruit", "mango", "pineapple",
        "blackberry", "blackberries", "blueberry", "blueberries", "raspberry", "raspberries",
        "strawberry", "strawberries", "cherry", "cherries", "black cherry", "sour cherry",
        "peach", "peaches", "apricot", "plum", "apple", "green apple", "red apple",
        "pear", "orange", "blood orange", "lemon", "lime", "citrus", "mandarin",
        "tangerine", "clementine", "bergamot", "grape", "red grape", "white grape",
        "melon", "watermelon", "cantaloupe", "blackcurrant", "redcurrant", "currant",
        "fig", "date", "dates", "pomegranate", "kiwi", "banana", "guava", "lychee",
        "coconut", "cranberry", "rhubarb",
        // Candies / Sweets / Confectionery
        "candy", "candies", "caramel", "toffee", "brown sugar", "molasses", "honey",
        "milk chocolate", "dark chocolate", "chocolate", "cacao", "cacao nibs", "cocoa",
        "fudge", "praline", "marshmallow", "nougat", "marzipan", "butterscotch",
        "vanilla", "cotton candy", "panela", "syrup", "maple syrup", "cane sugar",
        // Plants / Florals / Herbs / Aromatics
        "jasmine", "floral", "flowers", "white flowers", "blossom", "orange blossom",
        "lavender", "rose", "chamomile", "hibiscus", "violet", "tea", "black tea",
        "green tea", "earl grey", "mint", "peppermint", "eucalyptus", "basil",
        "lemongrass", "rosemary", "thyme", "aromatic", "herbal", "pine", "cedar",
        "tobacco", "hops", "coriander",
        // Spices & Nuts
        "cardamom", "cinnamon", "clove", "nutmeg", "anise", "star anise", "ginger",
        "almond", "hazelnut", "walnut", "pecan", "cashew", "nutty", "pistachio"
    )

    /**
     * Parses single OCR text into a ParsedLensResult.
     */
    fun parse(
        text: String,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList()
    ): ParsedLensResult {
        if (text.isBlank()) return ParsedLensResult()

        // Normalize decimal commas in numbers (e.g. "18,2" -> "18.2", "6,8" -> "6.8")
        val normalizedText = text.replace(Regex("""(?<=\d),(?=\d)"""), ".")
        val lines = normalizedText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fullText = normalizedText.replace("\n", " ")

        // 1. Roaster detection
        var detectedRoaster = ""
        val allRoasterCandidates = (knownRoasters + KNOWN_ROASTERS).distinct().filter { it.isNotBlank() && it != "Unlabeled" }

        // 1a. Explicit check against all known roasters
        for (r in allRoasterCandidates) {
            if (fullText.contains(r, ignoreCase = true)) {
                detectedRoaster = r
                break
            }
        }

        // 1b. Check Romanian specialty coffee packaging signatures (especially Guido and Dropshoot)
        if (detectedRoaster.isEmpty()) {
            val lowerFull = fullText.lowercase()
            if (lowerFull.contains("guido") ||
                lowerFull.contains("recomandam folosirea in primele") ||
                lowerFull.contains("recomandăm folosirea în primele") ||
                lowerFull.contains("primele doua luni de la prajire") ||
                lowerFull.contains("primele două luni de la prăjire") ||
                lowerFull.contains("perioada de maturare") ||
                lowerFull.contains("termen de valabilitate: 6 luni") ||
                lowerFull.contains("termen de valabilitate") ||
                lowerFull.contains("regiune / region") ||
                lowerFull.contains("region / regiune") ||
                lowerFull.contains("grower / cultivator") ||
                lowerFull.contains("profil prajire") ||
                lowerFull.contains("profil prăjire")
            ) {
                detectedRoaster = allRoasterCandidates.find { it.equals("Guido", ignoreCase = true) } ?: "Guido"
            } else if (lowerFull.contains("first drop") || lowerFull.contains("dropshoot")) {
                detectedRoaster = allRoasterCandidates.find { it.equals("Dropshoot", ignoreCase = true) } ?: "Dropshoot"
            } else if (lowerFull.contains("mabo") || lowerFull.contains("bogdan georgescu")) {
                detectedRoaster = allRoasterCandidates.find { it.equals("Mabo", ignoreCase = true) } ?: "Mabo"
            }
        }

        // 1c. Explicit roaster line prefix check (e.g. "Roaster: Mabo")
        if (detectedRoaster.isEmpty()) {
            val explicitRoaster = lines.firstOrNull { it.contains(Regex("""(?i)^roaster\s*[:=-]""")) }
            if (explicitRoaster != null) {
                detectedRoaster = explicitRoaster.replace(Regex("""(?i)^roaster\s*[:=-]\s*"""), "").trim()
            } else {
                val candidateLine = lines.firstOrNull { line ->
                    val lower = line.lowercase()
                    (lower.contains("roasters") || lower.contains("roastery") || lower.contains("roaster") ||
                     lower.contains("coffee co") || lower.contains("specialty coffee")) &&
                    !lower.contains("notes") && !lower.contains("dose") && !lower.contains("yield") &&
                    !lower.contains("grind") && !lower.contains("time")
                }
                if (candidateLine != null) {
                    detectedRoaster = candidateLine.trim()
                }
            }
        }

        // 2. Process detection (Check known keywords or table header)
        var detectedProcess = ""
        for (p in KNOWN_PROCESSES) {
            if (fullText.contains(p, ignoreCase = true)) {
                detectedProcess = p
                break
            }
        }
        if (detectedProcess.isEmpty()) {
            for (i in lines.indices) {
                val l = lines[i].lowercase()
                val isProcessHeader = l == "processing" || l == "process" || l == "procesare" ||
                    l.contains("process / procesare") || l.contains("processing / procesare") ||
                    l.startsWith("processing:") || l.startsWith("process:") || l.startsWith("procesare:")

                if (isProcessHeader) {
                    val afterColon = lines[i].replace(Regex("""(?i)^(?:process(?:ing)?|procesare)(?:\s*/\s*procesare)?\s*[:=-]\s*"""), "").trim()
                    if (afterColon.isNotBlank() && !afterColon.equals("processing", ignoreCase = true) && !afterColon.equals("process", ignoreCase = true) && !afterColon.equals("procesare", ignoreCase = true)) {
                        detectedProcess = afterColon
                        break
                    } else if (i + 1 < lines.size) {
                        detectedProcess = lines[i + 1].trim()
                        break
                    }
                }
            }
        }

        // 3. Variety detection
        val extractedVarieties = CoffeeVarietyManager.scanAndExtractVarieties(fullText)
        var detectedVariety = if (extractedVarieties.isNotEmpty()) {
            extractedVarieties.joinToString(", ")
        } else {
            ""
        }
        if (detectedVariety.isEmpty()) {
            for (i in lines.indices) {
                val l = lines[i].lowercase()
                val isVarietyHeader = l == "varietal" || l == "variety" || l == "varietate" ||
                    l.contains("varietal / varietate") || l.contains("variety / varietate") ||
                    l.startsWith("varietal:") || l.startsWith("variety:") || l.startsWith("varietate:")

                if (isVarietyHeader) {
                    val afterColon = lines[i].replace(Regex("""(?i)^(?:variet(?:y|al)|varietate)(?:\s*/\s*varietate)?\s*[:=-]\s*"""), "").trim()
                    if (afterColon.isNotBlank() && !afterColon.equals("varietal", ignoreCase = true) && !afterColon.equals("variety", ignoreCase = true)) {
                        detectedVariety = afterColon
                        break
                    } else if (i + 1 < lines.size) {
                        detectedVariety = lines[i + 1].trim()
                        break
                    }
                }
            }
        }

        // 4. Origin Country & Region detection
        var detectedCountry = ""
        var detectedRegion = ""

        for (o in KNOWN_ORIGINS) {
            val idx = fullText.indexOf(o, ignoreCase = true)
            if (idx >= 0) {
                detectedCountry = o.replace("Columbia", "Colombia", ignoreCase = true)
                val originLine = lines.firstOrNull { it.contains(o, ignoreCase = true) } ?: o
                val cleanedOrigin = originLine.replace("Columbia", "Colombia", ignoreCase = true)
                detectedRegion = com.example.data.local.entity.extractZone(cleanedOrigin)
                break
            }
        }

        // Region headers: support bilingual headers like "REGION / REGIUNE", "ZONE / ZONA", etc.
        val regionHeaderRegex = Regex("""(?i)^(?:region|zone|county|regiune|zona)(?:\s*/\s*(?:regiune|region|zona|county))?""")
        for (i in lines.indices) {
            val line = lines[i].trim()
            val prefixMatch = Regex("""(?i)^(?:region|zone|county|regiune|zona)(?:\s*/\s*(?:regiune|region|zona|county))?\s*[:=-]?\s+(.+)""").find(line)
            if (prefixMatch != null) {
                val value = prefixMatch.groupValues[1].trim()
                if (value.isNotBlank() && !regionHeaderRegex.matches(value)) {
                    detectedRegion = value
                    break
                }
            }

            val cleanedHeader = line.replace(Regex("""[:=-]"""), "").trim().lowercase()
            if (cleanedHeader == "region" || cleanedHeader == "regiune" || cleanedHeader == "region / regiune" ||
                cleanedHeader == "regiune / region" || cleanedHeader == "zone" || cleanedHeader == "zona" ||
                cleanedHeader == "county") {
                if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    val nextLower = nextLine.lowercase()
                    if (nextLine.isNotBlank() &&
                        !nextLower.contains("processing") &&
                        !nextLower.contains("procesare") &&
                        !nextLower.contains("varietal") &&
                        !nextLower.contains("varietate") &&
                        !nextLower.contains("farm") &&
                        !nextLower.contains("grower") &&
                        !nextLower.contains("cultivator") &&
                        !nextLower.contains("altitude") &&
                        !nextLower.contains("roasting") &&
                        !nextLower.contains("profil")
                    ) {
                        detectedRegion = nextLine
                        break
                    }
                }
            }
        }

        // Common region fallbacks by known coffee origins
        if (detectedRegion.isBlank()) {
            val knownSubRegions = listOf(
                "Sidama, Aroresa", "Sidama", "Aroresa", "Yirgacheffe", "Guji", "Kochere", "Bensa", "Jimma", "Limu", // Ethiopia
                "Nyeri", "Kirinyaga", "Kiambu", "Embu", "Murang'a", // Kenya
                "Huila", "Pijao", "Antioquia", "Cauca", "Tolima", "Nariño", "Quindio", "Santander", // Colombia
                "Tarrazu", "Central Valley", "West Valley", // Costa Rica
                "Boquete", "Volcan", "Renacimiento", // Panama
                "Antigua", "Huehuetenango", "Coban", "Atitlan", // Guatemala
                "Cerrado Mineiro", "Sul de Minas", "Mogiana", "Espirito Santo" // Brazil
            )
            for (sub in knownSubRegions) {
                if (fullText.contains(sub, ignoreCase = true)) {
                    detectedRegion = sub
                    break
                }
            }
        }

        val detectedOrigin = if (detectedCountry.isNotBlank() && detectedRegion.isNotBlank()) {
            "$detectedCountry · $detectedRegion"
        } else detectedCountry.ifBlank { detectedRegion }

        // 4b. Farm / Estate / Producer / Grower detection
        var detectedFarm = ""
        val farmHeaders = listOf("farm", "estate", "fazenda", "hacienda", "producer", "producator", "finca", "grower", "cultivator", "ferma")

        for (i in lines.indices) {
            val line = lines[i].trim()
            val lower = line.lowercase()

            // Check A: Prefix match (e.g. "GROWER / CULTIVATOR Smallholder Farmers" or "FARM: Finca Las Marias")
            val prefixMatch = Regex("""(?i)^(?:grower|cultivator|farm|estate|producer|producator|finca|fazenda|hacienda|ferma)(?:\s*/\s*(?:cultivator|grower|estate|producer|producator|ferma))?\s*[:=-]?\s+(.+)""").find(line)
            if (prefixMatch != null) {
                val value = prefixMatch.groupValues[1].trim()
                if (value.isNotBlank() && !farmHeaders.any { it.equals(value, ignoreCase = true) }) {
                    detectedFarm = value
                    break
                }
            }

            // Check B: Table header on its own line (e.g. "GROWER / CULTIVATOR\nSmallholder Farmers")
            val cleanedHeader = line.replace(Regex("""[:=-]"""), "").trim().lowercase()
            val matchesFarmHeader = farmHeaders.any { cleanedHeader == it } ||
                cleanedHeader == "grower / cultivator" || cleanedHeader == "cultivator / grower" ||
                cleanedHeader == "farm / estate" || cleanedHeader == "farm / producer" ||
                cleanedHeader == "producer / farm" || cleanedHeader == "ferma / producator"

            if (matchesFarmHeader) {
                if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    val nextLower = nextLine.lowercase()
                    if (nextLine.isNotBlank() &&
                        !farmHeaders.contains(nextLower) &&
                        !nextLower.contains("varietal") &&
                        !nextLower.contains("varietate") &&
                        !nextLower.contains("region") &&
                        !nextLower.contains("regiune") &&
                        !nextLower.contains("processing") &&
                        !nextLower.contains("procesare") &&
                        !nextLower.contains("altitude") &&
                        !nextLower.contains("altitudine") &&
                        !nextLower.contains("roasting") &&
                        !nextLower.contains("profil")
                    ) {
                        detectedFarm = nextLine
                        break
                    }
                }
            }

            // Check C: Direct farm line with prefix word (e.g. "Finca Las Marias", "Hacienda La Esmeralda", "Smallholder Farmers")
            if ((lower.startsWith("finca ") || lower.startsWith("hacienda ") || lower.startsWith("fazenda ") ||
                lower.startsWith("smallholder ") || lower.contains("cooperative") || lower.contains("co-operative") ||
                (lower.contains(" estate") && !lower.contains("real estate"))) &&
                !lower.contains("roasters") && !lower.contains("roastery") &&
                !lower.contains("notes") && !lower.contains("dose") && !lower.contains("yield")
            ) {
                detectedFarm = line.replace(Regex("""(?i)^(?:farm|estate|producer|grower|cultivator)\s*[:=-]?\s*"""), "").trim()
                break
            }
        }

        // Sanity check: never output generic header words as farm name
        if (farmHeaders.any { detectedFarm.equals(it, ignoreCase = true) } ||
            detectedFarm.equals("grower / cultivator", ignoreCase = true) ||
            detectedFarm.equals("cultivator", ignoreCase = true)) {
            detectedFarm = ""
        }

        // 5. Grinder Upgrade detection
        var grinderType = "Original"
        var grinderUpgrade = ""
        if (fullText.contains("upgrade", ignoreCase = true) || fullText.contains("ssp", ignoreCase = true) ||
            fullText.contains("with sita", ignoreCase = true) || fullText.contains("burrs", ignoreCase = true)
        ) {
            grinderType = "Upgrade"
            if (fullText.contains("ssp", ignoreCase = true)) {
                grinderUpgrade = "SSP Burrs"
            } else if (fullText.contains("sita", ignoreCase = true)) {
                grinderUpgrade = "With sita"
            } else {
                grinderUpgrade = "Upgraded"
            }
        }

        // 6. Recipe numerical extraction
        var detectedDose = ""
        var detectedYield = ""
        var detectedTime = ""
        var detectedGrind = ""

        // 6a. First check for handwritten slash-delimited recipe pattern:
        // e.g. "18.2 / 6.8 / 40ml / 30sec" or "18.2/6.8/40/30" or "18.2 / 6.8 / 40ml / 30s"
        val slashRecipeRegex = Regex("""(?i)(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*/\s*(\d{1,2}(?:\.\d{1,2})?)\s*/\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s*/\s*(\d{1,3})\s*(?:s|sec|seconds)?""")
        val slashMatch = slashRecipeRegex.find(fullText)
        if (slashMatch != null) {
            val d = slashMatch.groupValues[1].toDoubleOrNull()
            val g = slashMatch.groupValues[2].toDoubleOrNull()
            val y = slashMatch.groupValues[3].toDoubleOrNull()
            val t = slashMatch.groupValues[4].toDoubleOrNull()

            if (d != null && d in 14.0..24.0) detectedDose = slashMatch.groupValues[1]
            if (g != null && g in 0.1..19.0) detectedGrind = slashMatch.groupValues[2]
            if (y != null && y in 25.0..65.0) detectedYield = slashMatch.groupValues[3]
            if (t != null && t in 18.0..50.0) detectedTime = slashMatch.groupValues[4]
        }

        // 6b. Explicit labeled recipe patterns if not fully detected
        val dosePattern = Regex("""(?i)(?:dose|in)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:g|grams?)""")
        val yieldPattern = Regex("""(?i)(?:yield|out)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:ml)""")
        val timePattern = Regex("""(?i)(?:time)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:s|sec|seconds?)""")
        val grindPattern = Regex("""(?i)(?:grind(?:ing)?(?:\s+setting)?|setting|click)\s*[:=]?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:grind|setting|click)""")

        fun extractMatchingNumber(pattern: Regex, minVal: Double, maxVal: Double): String {
            for (match in pattern.findAll(fullText)) {
                val numStr = match.groups[1]?.value ?: match.groups[2]?.value
                if (numStr != null) {
                    val v = numStr.toDoubleOrNull()
                    if (v != null && v in minVal..maxVal) {
                        return numStr
                    }
                }
            }
            return ""
        }

        if (detectedDose.isEmpty()) detectedDose = extractMatchingNumber(dosePattern, 14.0, 24.0)
        if (detectedYield.isEmpty()) detectedYield = extractMatchingNumber(yieldPattern, 25.0, 65.0)
        if (detectedTime.isEmpty()) detectedTime = extractMatchingNumber(timePattern, 20.0, 45.0)
        if (detectedGrind.isEmpty()) detectedGrind = extractMatchingNumber(grindPattern, 0.1, 19.0)

        // 6c. Fallback candidate numbers if still missing
        val numberRegex = Regex("""(\d+(?:\.\d+)?)""")
        val foundNumbers = numberRegex.findAll(fullText).mapNotNull {
            it.value.toDoubleOrNull()
        }.toList()

        val usedValues = mutableSetOf<String>()
        if (detectedDose.isNotEmpty()) usedValues.add(detectedDose)
        if (detectedYield.isNotEmpty()) usedValues.add(detectedYield)
        if (detectedTime.isNotEmpty()) usedValues.add(detectedTime)
        if (detectedGrind.isNotEmpty()) usedValues.add(detectedGrind)

        if (detectedDose.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { it in 16.0..22.0 && !usedValues.contains(it.toString()) }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedDose = str
                usedValues.add(str)
            }
        }

        if (detectedYield.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { it in 30.0..50.0 && !usedValues.contains(it.toString()) }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedYield = str
                usedValues.add(str)
            }
        }

        if (detectedTime.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { num ->
                val str = if (num % 1.0 == 0.0) num.toInt().toString() else num.toString()
                num in 23.0..40.0 && !usedValues.contains(str)
            }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedTime = str
                usedValues.add(str)
            }
        }

        if (detectedGrind.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { num ->
                val str = if (num % 1.0 == 0.0) num.toInt().toString() else num.toString()
                num in 0.5..15.0 && !usedValues.contains(str)
            }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedGrind = str
                usedValues.add(str)
            }
        }

        // 7. Tasting notes extraction (Covering fruits, candies, plants, aromatic plants)
        var detectedNotes = ""

        // Check A: Bullet-separated flavor line (e.g. "PAPAYA • PASSION FRUIT • GRAPEFRUIT" or "·" or ",")
        val bulletNotesLine = lines.firstOrNull { line ->
            val lower = line.lowercase()
            val hasBullet = line.contains("•") || line.contains("·") || line.contains(" - ") ||
                line.contains(" | ") || line.contains(" / ") || line.contains("●")
            val containsSensoryWord = SENSORY_FLAVOR_WORDS.any { lower.contains(it) }
            val isNotTechnical = !lower.contains("dose") && !lower.contains("yield") &&
                !lower.contains("grind") && !lower.contains("time") && !lower.contains("roast") &&
                !lower.contains("recomandam") && !lower.contains("valabilitate") &&
                !lower.contains("altitude") && !lower.contains("varietal")

            hasBullet && containsSensoryWord && isNotTechnical
        }

        if (bulletNotesLine != null) {
            detectedNotes = bulletNotesLine.trim()
        } else {
            // Check B: Explicit "notes:" / "tastes:" prefix line
            val notesPrefixLine = lines.firstOrNull {
                it.contains(Regex("""(?i)^(?:tasting\s+notes?|notes?|tastes?|arome?|gust)\s*[:=-]"""))
            }
            if (notesPrefixLine != null) {
                detectedNotes = notesPrefixLine.replace(Regex("""(?i)^(?:tasting\s+notes?|notes?|tastes?|arome?|gust)\s*[:=-]\s*"""), "").trim()
            } else {
                // Check C: Any line containing multiple sensory flavor words
                val multiSensoryLine = lines.firstOrNull { line ->
                    val lower = line.lowercase()
                    val matchCount = SENSORY_FLAVOR_WORDS.count { lower.contains(it) }
                    matchCount >= 2 && !lower.contains("recomandam") && !lower.contains("valabilitate")
                }
                if (multiSensoryLine != null) {
                    detectedNotes = multiSensoryLine
                        .replace(Regex("""[•·●|]"""), ",")
                        .split(",")
                        .map { it.trim().trim('-', '/').trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                }
            }
        }

        // 8. Coffee name extraction
        var detectedName = ""
        val candidateNameLines = lines.filter { line ->
            val cleaned = line.trim()
            val l = cleaned.lowercase()
            cleaned.length in 3..55 &&
            (detectedRoaster.isEmpty() || !cleaned.equals(detectedRoaster, ignoreCase = true)) &&
            !allRoasterCandidates.any { cleaned.contains(it, ignoreCase = true) } &&
            !l.startsWith("1 kg") && !l.startsWith("250 g") && !l.startsWith("500 g") &&
            !l.startsWith("1kg") && !l.startsWith("250g") &&
            !l.contains("roasters") && !l.contains("roastery") &&
            !l.contains("roasting profile") && !l.contains("profil prajire") &&
            !l.equals("omni") && !l.equals("espresso") && !l.equals("filter") &&
            !l.contains("region") && !l.contains("regiune") && !l.contains("processing") && !l.contains("procesare") &&
            !l.contains("varietal") && !l.contains("varietate") && !l.contains("altitude") && !l.contains("altitudine") &&
            !l.contains("finca") && !l.contains("farm") && !l.contains("grower") && !l.contains("cultivator") &&
            !l.contains("notes") && !l.contains("grinder") &&
            !l.contains("dose") && !l.contains("yield") &&
            !l.contains("grind") && !l.contains("time") &&
            !l.contains("recomandam") && !l.contains("termen de") && !l.contains("valabilitate") &&
            !l.equals(detectedCountry, ignoreCase = true) &&
            !l.equals(detectedRegion, ignoreCase = true) &&
            !l.equals(detectedFarm, ignoreCase = true) &&
            !l.equals(detectedNotes, ignoreCase = true)
        }

        if (candidateNameLines.isNotEmpty()) {
            val first = candidateNameLines[0]
            val firstWords = first.split(" ")
            if (candidateNameLines.size > 1 &&
                firstWords.size <= 2 &&
                !first.lowercase().contains("bourbon") &&
                !first.lowercase().contains("geisha") &&
                !first.lowercase().contains("caturra") &&
                !first.lowercase().contains("catuai") &&
                (candidateNameLines[1].lowercase().contains("bourbon") ||
                 candidateNameLines[1].lowercase().contains("geisha") ||
                 candidateNameLines[1].lowercase().contains("caturra") ||
                 candidateNameLines[1].lowercase().contains("catuai"))
            ) {
                detectedName = "$first ${candidateNameLines[1]}"
            } else {
                detectedName = first
            }
        }

        // Final roaster match check against existing coffees if roaster was not explicitly identified
        if (detectedRoaster.isEmpty()) {
            val match = existingCoffees.firstOrNull { cwr ->
                (detectedFarm.isNotBlank() && cwr.coffee.farm.contains(detectedFarm, ignoreCase = true)) ||
                (detectedName.isNotBlank() && cwr.coffee.name.contains(detectedName, ignoreCase = true))
            }
            if (match != null) {
                detectedRoaster = match.coffee.roaster
            }
        }

        return ParsedLensResult(
            rawText = text,
            roaster = detectedRoaster,
            name = detectedName,
            originCountry = detectedCountry,
            originZone = detectedRegion,
            farm = detectedFarm,
            origin = detectedOrigin,
            process = detectedProcess,
            variety = detectedVariety,
            notes = detectedNotes,
            dose = detectedDose,
            yieldMl = detectedYield,
            time = detectedTime,
            grindSetting = detectedGrind,
            grinder = "",
            grinderType = grinderType,
            grinderUpgrade = grinderUpgrade,
            machine = "",
            roast = "Espresso"
        )
    }

    /**
     * Splits OCR text from a single photo containing multiple labels into distinct ParsedLensResult items.
     * Detects label boundaries by roaster occurrences, origins, or separator markers.
     */
    fun parseMultipleLabels(
        text: String,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList()
    ): List<ParsedLensResult> {
        if (text.isBlank()) return emptyList()

        val normalizedText = text.replace(Regex("""(?<=\d),(?=\d)"""), ".")
        val lines = normalizedText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        // Try to identify multiple distinct label headers in the text
        val labelSplitIndices = mutableListOf<Int>()
        val allRoasters = (knownRoasters + KNOWN_ROASTERS).distinct().filter { it.isNotBlank() && it != "Unlabeled" }

        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase()

            val isRoasterStart = allRoasters.any { line.equals(it, ignoreCase = true) }
            val isCountryStart = KNOWN_ORIGINS.any { line.equals(it, ignoreCase = true) }
            val isRegionHeader = lower.startsWith("region / regiune") || lower.startsWith("region:")

            if ((isRoasterStart || isCountryStart || isRegionHeader) && i > 0) {
                // Only consider as a split boundary if at least 4 lines have passed since the previous split
                val lastSplit = labelSplitIndices.lastOrNull() ?: 0
                if (i - lastSplit >= 4) {
                    labelSplitIndices.add(i)
                }
            }
        }

        if (labelSplitIndices.isEmpty()) {
            // Single label detected in the photo
            return listOf(parse(text, knownRoasters, existingCoffees))
        }

        val results = mutableListOf<ParsedLensResult>()
        var startIdx = 0
        for (splitIdx in labelSplitIndices) {
            val sectionLines = lines.subList(startIdx, splitIdx)
            val sectionText = sectionLines.joinToString("\n")
            val parsed = parse(sectionText, knownRoasters, existingCoffees)
            if (parsed.name.isNotBlank() || parsed.originCountry.isNotBlank() || parsed.roaster.isNotBlank()) {
                results.add(parsed)
            }
            startIdx = splitIdx
        }

        if (startIdx < lines.size) {
            val lastSection = lines.subList(startIdx, lines.size).joinToString("\n")
            val parsed = parse(lastSection, knownRoasters, existingCoffees)
            if (parsed.name.isNotBlank() || parsed.originCountry.isNotBlank() || parsed.roaster.isNotBlank()) {
                results.add(parsed)
            }
        }

        return if (results.isNotEmpty()) results else listOf(parse(text, knownRoasters, existingCoffees))
    }
}
