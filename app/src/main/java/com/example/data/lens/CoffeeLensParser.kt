package com.example.data.lens

import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.seed.SeedData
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
        "Anaerobic Natural", "Heirloom Natural", "Washed", "Natural", "Honey", "Anaerobic", "Dry"
    )

    private val KNOWN_ORIGINS = listOf(
        "Kenya", "Costa Rica", "Ethiopia", "Colombia", "Columbia", "Peru", "Guatemala",
        "Burundi", "Panama", "El Salvador", "Indonesia", "Tanzania", "Mexico", "Honduras",
        "Rwanda", "Uganda", "Papua New Guinea", "Brazil"
    )

    fun parse(
        text: String,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList()
    ): ParsedLensResult {
        if (text.isBlank()) return ParsedLensResult()

        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fullText = text.replace("\n", " ")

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

        // 1b. Check Romanian specialty coffee packaging signatures (e.g. Guido, Dropshoot)
        if (detectedRoaster.isEmpty()) {
            if (fullText.contains("primele doua luni de la prajire", ignoreCase = true) ||
                fullText.contains("perioada de maturare", ignoreCase = true) ||
                fullText.contains("termen de valabilitate: 6 luni", ignoreCase = true) ||
                fullText.contains("termen de valabilitate", ignoreCase = true) ||
                fullText.contains("guido", ignoreCase = true)
            ) {
                detectedRoaster = allRoasterCandidates.find { it.equals("Guido", ignoreCase = true) } ?: "Guido"
            } else if (fullText.contains("First Drop", ignoreCase = true)) {
                detectedRoaster = allRoasterCandidates.find { it.equals("Dropshoot", ignoreCase = true) } ?: "Dropshoot"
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
                if (l == "processing" || l == "process" || l.startsWith("processing:") || l.startsWith("process:")) {
                    val afterColon = lines[i].replace(Regex("""(?i)^process(?:ing)?\s*[:=-]\s*"""), "").trim()
                    if (afterColon.isNotBlank() && !afterColon.equals("processing", ignoreCase = true)) {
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
                if (l == "varietal" || l == "variety" || l.startsWith("varietal:") || l.startsWith("variety:")) {
                    val afterColon = lines[i].replace(Regex("""(?i)^variet(?:y|al)\s*[:=-]\s*"""), "").trim()
                    if (afterColon.isNotBlank() && !afterColon.equals("varietal", ignoreCase = true)) {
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

        // Table header or explicit line for Region (e.g. "REGION\nPijao" or "Region: Pijao")
        val regionHeaders = listOf("region", "zone", "county", "regiune", "zona")
        for (i in lines.indices) {
            val line = lines[i].trim()
            val l = line.lowercase()

            val prefixMatch = Regex("""(?i)^(?:region|zone|county|regiune|zona)\s*[:=-]\s*(.+)""").find(line)
            if (prefixMatch != null) {
                val value = prefixMatch.groupValues[1].trim()
                if (value.isNotBlank() && !regionHeaders.any { it.equals(value, ignoreCase = true) }) {
                    detectedRegion = value
                    break
                }
            }

            val cleanedHeader = line.replace(Regex("""[:=-]"""), "").trim().lowercase()
            if (regionHeaders.any { cleanedHeader == it }) {
                if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    val nextLower = nextLine.lowercase()
                    if (nextLine.isNotBlank() &&
                        !regionHeaders.contains(nextLower) &&
                        !nextLower.contains("processing") &&
                        !nextLower.contains("varietal") &&
                        !nextLower.contains("farm") &&
                        !nextLower.contains("altitude") &&
                        !nextLower.contains("roasting")
                    ) {
                        detectedRegion = nextLine
                        break
                    }
                }
            }
        }

        val detectedOrigin = if (detectedCountry.isNotBlank() && detectedRegion.isNotBlank()) {
            "$detectedCountry · $detectedRegion"
        } else detectedCountry.ifBlank { detectedRegion }

        // 4b. Farm / Estate / Producer detection
        var detectedFarm = ""
        val farmHeaders = listOf("farm", "estate", "fazenda", "hacienda", "producer", "finca", "grower", "ferma")

        for (i in lines.indices) {
            val line = lines[i].trim()
            val lower = line.lowercase()

            // Check A: Prefix match (e.g. "FARM: Finca Las Marias")
            val prefixMatch = Regex("""(?i)^(?:farm|estate|producer|finca|grower|ferma|hacienda|fazenda)\s*[:=-]\s*(.+)""").find(line)
            if (prefixMatch != null) {
                val value = prefixMatch.groupValues[1].trim()
                if (value.isNotBlank() && !farmHeaders.any { it.equals(value, ignoreCase = true) }) {
                    detectedFarm = value
                    break
                }
            }

            // Check B: Table header on its own line (e.g. "FARM\nFinca Las Marias")
            val cleanedHeader = line.replace(Regex("""[:=-]"""), "").trim().lowercase()
            if (farmHeaders.any { cleanedHeader == it || cleanedHeader == "$it / estate" || cleanedHeader == "$it / producer" }) {
                if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    val nextLower = nextLine.lowercase()
                    if (nextLine.isNotBlank() &&
                        !farmHeaders.contains(nextLower) &&
                        !nextLower.contains("varietal") &&
                        !nextLower.contains("region") &&
                        !nextLower.contains("processing") &&
                        !nextLower.contains("altitude") &&
                        !nextLower.contains("roasting")
                    ) {
                        detectedFarm = nextLine
                        break
                    }
                }
            }

            // Check C: Direct farm line with prefix word (e.g. "Finca Las Marias", "Hacienda La Esmeralda")
            if ((lower.startsWith("finca ") || lower.startsWith("hacienda ") || lower.startsWith("fazenda ") ||
                (lower.contains(" estate") && !lower.contains("real estate"))) &&
                !lower.contains("roasters") && !lower.contains("roastery") &&
                !lower.contains("notes") && !lower.contains("dose") && !lower.contains("yield")
            ) {
                detectedFarm = line.replace(Regex("""(?i)^(?:farm|estate|producer|grower)\s*[:=-]?\s*"""), "").trim()
                break
            }
        }

        // Sanity check: never output generic header words as farm name
        if (farmHeaders.any { detectedFarm.equals(it, ignoreCase = true) }) {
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

        // 6. Numerical extraction per user specification:
        // - Dose (grams): between 16 and 20
        // - Yield (ml): between 30 and 45
        // - Grind setting: between 0.1 and 19
        // - Time (seconds): between 23 and 40
        val numberRegex = Regex("""(\d+(?:\.\d+)?)""")
        val foundNumbers = numberRegex.findAll(fullText).mapNotNull {
            it.value.toDoubleOrNull()
        }.toList()

        var detectedDose = ""
        var detectedYield = ""
        var detectedTime = ""
        var detectedGrind = ""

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

        detectedDose = extractMatchingNumber(dosePattern, 16.0, 20.0)
        detectedYield = extractMatchingNumber(yieldPattern, 30.0, 45.0)
        detectedTime = extractMatchingNumber(timePattern, 23.0, 40.0)
        detectedGrind = extractMatchingNumber(grindPattern, 0.1, 19.0)

        val usedValues = mutableSetOf<String>()
        if (detectedDose.isNotEmpty()) usedValues.add(detectedDose)
        if (detectedYield.isNotEmpty()) usedValues.add(detectedYield)
        if (detectedTime.isNotEmpty()) usedValues.add(detectedTime)
        if (detectedGrind.isNotEmpty()) usedValues.add(detectedGrind)

        if (detectedDose.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { it in 16.0..20.0 }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedDose = str
                usedValues.add(str)
            }
        }

        if (detectedYield.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { it in 30.0..45.0 }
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
                num in 0.1..19.0 && !usedValues.contains(str)
            }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedGrind = str
                usedValues.add(str)
            }
        }

        // 7. Tasting notes extraction (Support bullet points: "GRAPEFRUIT · RASPBERRY · CINNAMON")
        var detectedNotes = ""
        val bulletNotesLine = lines.firstOrNull { line ->
            (line.contains("·") || line.contains("•") || line.contains(" - ") || line.contains(" / ")) &&
            !line.contains("dose", ignoreCase = true) && !line.contains("yield", ignoreCase = true) &&
            !line.contains("grind", ignoreCase = true) && !line.contains("time", ignoreCase = true) &&
            !line.contains("roast", ignoreCase = true) && !line.contains("recomandam", ignoreCase = true) &&
            !line.contains("valabilitate", ignoreCase = true) &&
            (line.lowercase().contains("grapefruit") || line.lowercase().contains("raspberry") ||
             line.lowercase().contains("cinnamon") || line.lowercase().contains("cherry") ||
             line.lowercase().contains("currant") || line.lowercase().contains("vanilla") ||
             line.lowercase().contains("caramel") || line.lowercase().contains("orange") ||
             line.lowercase().contains("mandarin") || line.lowercase().contains("almond") ||
             line.lowercase().contains("strawberry") || line.lowercase().contains("floral") ||
             line.lowercase().contains("chocolate") || line.lowercase().contains("peach"))
        }

        if (bulletNotesLine != null) {
            detectedNotes = bulletNotesLine.trim()
        } else {
            val notesLine = lines.firstOrNull {
                it.contains("notes", ignoreCase = true) ||
                it.contains("blackberry", ignoreCase = true) ||
                it.contains("jasmine", ignoreCase = true) ||
                it.contains("chocolate", ignoreCase = true) ||
                it.contains("peach", ignoreCase = true) ||
                it.contains("caramel", ignoreCase = true) ||
                it.contains("grapefruit", ignoreCase = true) ||
                it.contains("raspberry", ignoreCase = true)
            }
            if (notesLine != null) {
                detectedNotes = notesLine.replace(Regex("""(?i)^notes\s*[:=-]\s*"""), "").trim()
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
            !l.contains("roasting profile") &&
            !l.equals("omni") && !l.equals("espresso") && !l.equals("filter") &&
            !l.contains("region") && !l.contains("processing") &&
            !l.contains("varietal") && !l.contains("altitude") &&
            !l.contains("finca") && !l.contains("farm") &&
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
}
