package com.example.data.lens

import com.example.data.seed.SeedData

data class ParsedLensResult(
    val rawText: String = "",
    val roaster: String = "",
    val name: String = "",
    val origin: String = "",
    val process: String = "",
    val variety: String = "",
    val notes: String = "",
    val dose: String = "",
    val yieldMl: String = "40",
    val time: String = "",
    val grindSetting: String = "",
    val grinder: String = "Mignon Specialita",
    val grinderType: String = "Original",
    val grinderUpgrade: String = "",
    val machine: String = "Lelit Anna",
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

    private val KNOWN_VARIETIES = listOf(
        "Geisha", "Gesha", "Gheisa", "Ghesa", "Red Pacamara", "Pacamara", "Caturra", "Catuai",
        "Castillo", "Bourbon", "Red Bourbon", "Heirloom", "Batian", "Ruiru 11", "SL28", "SL34",
        "Tabi", "Pache", "Kent", "Mundo Novo", "Cuscatleco", "Nyasaland", "SL14", "Ateng", "Bor Bor"
    )

    private val KNOWN_ORIGINS = listOf(
        "Kenya", "Costa Rica", "Ethiopia", "Colombia", "Columbia", "Peru", "Guatemala",
        "Burundi", "Panama", "El Salvador", "Indonesia", "Tanzania", "Mexico", "Honduras",
        "Rwanda", "Uganda", "Papua New Guinea", "Brazil"
    )

    fun parse(text: String): ParsedLensResult {
        if (text.isBlank()) return ParsedLensResult()

        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fullText = text.replace("\n", " ")

        // 1. Roaster detection
        var detectedRoaster = ""
        for (r in KNOWN_ROASTERS) {
            if (fullText.contains(r, ignoreCase = true)) {
                detectedRoaster = r
                break
            }
        }
        if (detectedRoaster.isEmpty() && fullText.contains("First Drop", ignoreCase = true)) {
            detectedRoaster = "Dropshoot"
        }

        // 2. Process detection
        var detectedProcess = ""
        for (p in KNOWN_PROCESSES) {
            if (fullText.contains(p, ignoreCase = true)) {
                detectedProcess = p
                break
            }
        }

        // 3. Variety detection
        var detectedVariety = ""
        for (v in KNOWN_VARIETIES) {
            if (fullText.contains(v, ignoreCase = true)) {
                detectedVariety = if (v.contains("gesha", ignoreCase = true) || v.contains("geisha", ignoreCase = true)) {
                    "Geisha"
                } else {
                    v
                }
                break
            }
        }

        // 4. Origin detection
        var detectedOrigin = ""
        for (o in KNOWN_ORIGINS) {
            val idx = fullText.indexOf(o, ignoreCase = true)
            if (idx >= 0) {
                val originLine = lines.firstOrNull { it.contains(o, ignoreCase = true) } ?: o
                detectedOrigin = originLine.replace("Columbia", "Colombia", ignoreCase = true)
                break
            }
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

        // Context-aware patterns supporting both prefix (dose: 18.2) and suffix (18.2g)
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

        // Range fallback for Dose (16..20)
        if (detectedDose.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { it in 16.0..20.0 }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedDose = str
                usedValues.add(str)
            }
        }

        // Range fallback for Yield (30..45)
        if (detectedYield.isEmpty()) {
            val candidate = foundNumbers.firstOrNull { it in 30.0..45.0 }
            if (candidate != null) {
                val str = if (candidate % 1.0 == 0.0) candidate.toInt().toString() else candidate.toString()
                detectedYield = str
                usedValues.add(str)
            }
        }

        // Range fallback for Time (23..40)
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

        // Range fallback for Grind Setting (0.1..19)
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

        // 7. Coffee name extraction
        var detectedName = ""
        for (line in lines) {
            val cleaned = line.trim()
            if (cleaned.length in 3..45 &&
                !KNOWN_ROASTERS.any { cleaned.contains(it, ignoreCase = true) } &&
                !cleaned.contains("Roasters", ignoreCase = true) &&
                !cleaned.contains("Roastery", ignoreCase = true) &&
                !cleaned.contains("Notes", ignoreCase = true) &&
                !cleaned.contains("Grinder", ignoreCase = true) &&
                !cleaned.contains("Origin", ignoreCase = true) &&
                !cleaned.contains("Process", ignoreCase = true) &&
                !cleaned.contains("dose", ignoreCase = true) &&
                !cleaned.contains("yield", ignoreCase = true) &&
                !cleaned.contains("grind", ignoreCase = true) &&
                !cleaned.contains("time", ignoreCase = true)
            ) {
                detectedName = cleaned
                break
            }
        }
        if (detectedName.isEmpty() && lines.isNotEmpty()) {
            detectedName = lines[0]
        }

        // 8. Tasting notes extraction
        var detectedNotes = ""
        val notesLine = lines.firstOrNull {
            it.contains("notes", ignoreCase = true) ||
            it.contains("blackberry", ignoreCase = true) ||
            it.contains("jasmine", ignoreCase = true) ||
            it.contains("chocolate", ignoreCase = true) ||
            it.contains("peach", ignoreCase = true) ||
            it.contains("caramel", ignoreCase = true)
        }
        if (notesLine != null) {
            detectedNotes = notesLine.replace(Regex("""(?i)^notes\s*[:=-]\s*"""), "")
        }

        return ParsedLensResult(
            rawText = text,
            roaster = if (detectedRoaster.isNotEmpty()) detectedRoaster else "Guido",
            name = detectedName,
            origin = detectedOrigin,
            process = detectedProcess,
            variety = detectedVariety,
            notes = detectedNotes,
            dose = detectedDose.ifEmpty { "18.2" },
            yieldMl = detectedYield.ifEmpty { "40" },
            time = detectedTime.ifEmpty { "28" },
            grindSetting = detectedGrind.ifEmpty { "1.2" },
            grinder = "Mignon Specialita",
            grinderType = grinderType,
            grinderUpgrade = grinderUpgrade,
            machine = "Lelit Anna",
            roast = "Espresso"
        )
    }
}
