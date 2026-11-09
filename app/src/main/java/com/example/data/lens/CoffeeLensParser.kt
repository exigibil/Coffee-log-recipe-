package com.example.data.lens

import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.SearchUtils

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
    val roast: String = "Espresso"
)

object CoffeeLensParser {

    private data class ExtractedRecipe(
        val dose: String = "",
        val grind: String = "",
        val yield: String = "",
        val time: String = ""
    )

    private val KNOWN_ROASTERS = listOf(
        "Morra Origini", "Morra", "Dropshoot", "Guido", "Mabo", "MaiMu", "MaiMu Coffee Roasters",
        "Corretto", "Manhattan", "Nomonym", "Sloane", "Pressco", "Olivo Coffee Culture", "Arusha", "Suno",
        "Kintsu", "Maison du caffee", "Meron", "Merom", "Bob Coffee Lab", "Origo", "Orygyns", "Yume",
        "Claro", "HotSpot", "Mad Goat", "Bandit", "Artisan", "Kafune", "Dabov", "The Barn", "Tim Wendelboe",
        "La Cabra", "Square Mile", "April", "Onyx", "Sey", "Dak", "Friedhats", "Drop Coffee",
        "Fuglen", "Colonna", "Coffee Collective", "Five Elephant", "Bonanza", "Hasbean", "Coffee Island",
        "Barshaker", "Cozy Coffee", "Kuma", "Spiller", "Mocambo", "Tchibo", "Julius Meinl", "Illy",
        "Lavazza", "Starbucks", "Nespresso", "Bazzara", "Pellini", "Kaffa", "Unlabeled"
    )

    // Compound & multi-word processes listed first so they are never truncated to single words
    private val KNOWN_PROCESSES = listOf(
        "Thermal Fermentation", "Extended Fermentation", "Thermal Shock", "Super Natural",
        "Natural Anaerobic", "Anaerobic Natural", "Washed Anaerobic", "Anaerobic Washed",
        "Double Fermentation", "Lactic Fermentation", "Koji Fermentation", "Cold Fermentation",
        "Carbonic Maceration", "Honey Anaerobic", "Anaerobic Honey", "Heirloom Natural",
        "Double Washed", "Triple Washed", "Fully Washed", "White Honey", "Yellow Honey",
        "Red Honey", "Black Honey", "Natural Maceration",
        "Washed", "Natural", "Honey", "Anaerobic", "Dry", "Experimental"
    )

    // Comprehensive coffee flavor wheel sensory vocabulary (English & Romanian)
    private val SENSORY_FLAVOR_WORDS = listOf(
        // Fruits
        "papaya", "passion fruit", "passionfruit", "grapefruit", "mango", "pineapple", "ananas",
        "blackberry", "blackberries", "blueberry", "blueberries", "afine", "raspberry", "raspberries", "zmeura",
        "strawberry", "strawberries", "capsuni", "cherry", "cherries", "cirese", "sour cherry", "visine",
        "peach", "peaches", "piersica", "piersici", "apricot", "caisa", "caise", "plum", "prune",
        "apple", "mar", "mere", "green apple", "red apple", "pear", "para", "pere",
        "orange", "portocala", "portocale", "blood orange", "lemon", "lamaie", "citrus", "citrice",
        "mandarin", "mandarine", "tangerine", "clementine", "bergamot", "bergamota",
        "grape", "struguri", "red grape", "white grape", "melon", "pepene", "watermelon", "cantaloupe",
        "blackcurrant", "redcurrant", "currant", "coacaze", "fig", "smochine", "date", "dates", "curmale",
        "pomegranate", "rodie", "kiwi", "banana", "guava", "lychee", "coconut", "cocos", "cranberry", "rhubarb",
        // Candies / Sweets / Confectionery
        "candy", "candies", "caramel", "toffee", "brown sugar", "molasses", "melasa", "honey", "miere",
        "milk chocolate", "dark chocolate", "ciocolata", "chocolate", "cacao", "cacao nibs", "cocoa",
        "fudge", "praline", "praline", "marshmallow", "nougat", "nuga", "marzipan", "butterscotch",
        "vanilla", "vanilie", "cotton candy", "panela", "syrup", "sirop", "maple syrup", "cane sugar",
        // Plants / Florals / Herbs / Aromatics
        "jasmine", "iasomie", "floral", "florale", "flori", "flowers", "white flowers", "blossom",
        "lavender", "levanțica", "rose", "trandafir", "chamomile", "musetel", "hibiscus", "violet", "violete",
        "tea", "ceai", "black tea", "green tea", "earl grey", "mint", "menta", "peppermint", "eucalyptus",
        "basil", "busuioc", "lemongrass", "rosemary", "rozmarin", "thyme", "cimbru", "aromatic", "herbal",
        "pine", "cedar", "tobacco", "tutun", "hops", "coriander",
        // Spices & Nuts
        "cardamom", "cinnamon", "scortisoara", "clove", "cuisoare", "nutmeg", "nucsoara", "anise", "anason",
        "star anise", "ginger", "ghimbir", "almond", "migdale", "hazelnut", "alune", "walnut", "nuci",
        "pecan", "cashew", "nutty", "pistachio", "fistic"
    )

    fun normalizeMultilingualText(text: String): String {
        var result = text
            .replace(Regex("""(?<=\d)\s*[,.']\s*(?=\d)"""), ".")
            .replace(Regex("""(?i)(?<=\d)\s*(?:soe|soc|seg|scc|so)\b"""), " sec")
            .replace(Regex("""(?i)(?<=\d)\s*(?:me|ne|nl|md)\b"""), " ml")

        // Normalize 3-digit handwriting dose without dot (e.g. 182 / -> 18.2 /)
        result = result.replace(Regex("""\b(1[4-9]\d|2[0-3]\d)\s*(?=[/|\\:–\-])""")) { match ->
            val v = match.groupValues[1]
            "${v.substring(0, 2)}.${v.substring(2)}"
        }

        // Multilingual translations for label parameters (Romanian, Spanish, French, German, Italian)
        val translations = listOf(
            Regex("""(?iU)\b(?:rețetă|reteta|retete|rutctie|receta|recette|rezept|ricetta)\b""") to "recipe",
            Regex("""(?iU)\b(?:extracție|extractie|extracie|extracción|extraccion|extraktion|estrazione)\b""") to "extraction",
            Regex("""(?iU)\b(?:măcinătură|macinatura|măcinare|macinare|molienda|mouture|mahlung|mahlgrad)\b""") to "grind",
            Regex("""(?iU)\b(?:timp|secunde|durata|durată|tiempo|segundos|temps|secondes|zeit|sekunden|tempo|secondi)\b""") to "time",
            Regex("""(?iU)\b(?:doză|doza|dosis|dosi)\b""") to "dose",
            Regex("""(?iU)\b(?:cantitate|lichid|rezultat|rendimiento|rendement|ertrag)\b""") to "yield",
            Regex("""(?iU)\b(?:temperatură|temperatura|température|temperatur)\b""") to "temperature",
            Regex("""(?iU)\b(?:spălată|spalata|spălat|spalat|lavado|lavada|lavé|lave|lavée|gewaschen|lavato)\b""") to "Washed",
            Regex("""(?iU)\b(?:naturală|naturala|naturale|naturel|naturelle|natürlich|naturlich)\b""") to "Natural",
            Regex("""(?iU)\b(?:anaerobică|anaerobica|anaeróbico|anaerobico|anaérobie|anaerobie)\b""") to "Anaerobic",
            Regex("""(?iU)\b(?:fermentație termică|fermentatie termica|fermentación térmica|fermentacion termica)\b""") to "Thermal Fermentation",
            Regex("""(?iU)\b(?:șoc termic|soc termic)\b""") to "Thermal Shock",
            Regex("""(?iU)\b(?:țară de origine|tara de origine|país de origen|pais de origen|pays d'origine|herkunftsland|ursprung|paese d'origine)\b""") to "country of origin",
            Regex("""(?iU)\b(?:origine|origen|herkunft)\b""") to "origin",
            Regex("""(?iU)\b(?:regiune|zonă|zona|región|region|région|gebiet|regione)\b""") to "region",
            Regex("""(?iU)\b(?:producător|producator|cultivator|cultivatori|productor|cultivador|agricultores|producteur|cultivateur|erzeuger|produzent|kaffeebauer|produttore|coltivatore)\b""") to "producer",
            Regex("""(?iU)\b(?:fermă|ferma|ferme|bauernhof|fattoria)\b""") to "farm",
            Regex("""(?iU)\b(?:varietate|varietal|variedad|variété|variete|variétal|varietat|varietät|sorte|varietà|varieta)\b""") to "variety",
            Regex("""(?iU)\b(?:altitudine|înălțime|inaltime|altitud|altura|hauteur|höhe|hohe|anbauhöhe|anbauhohe|altezza)\b""") to "altitude",
            Regex("""(?iU)\b(?:tasting notes|arome|gust|sabores|perfil de sabor|saveurs|profil aromatique|geschmack|aromen|sapori|aromi)\b""") to "notes"
        )

        for ((pattern, replacement) in translations) {
            result = result.replace(pattern, replacement)
        }

        return result
    }

    /**
     * Parses single OCR text into a ParsedLensResult.
     */
    fun parse(
        text: String,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList()
    ): ParsedLensResult {
        if (text.isBlank()) return ParsedLensResult()

        val normalizedText = normalizeMultilingualText(text)
        val lines = normalizedText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fullText = normalizedText.replace("\n", " ")

        // 1. Roaster detection
        var detectedRoaster = ""
        val allRoasterCandidates = (knownRoasters + KNOWN_ROASTERS).distinct().filter { it.isNotBlank() && it != "Unlabeled" }

        // 1a. Explicit signature checks for known specialty roasters
        val lowerFull = fullText.lowercase()
        val morraRegex = Regex("""(?i)\bmorra(?:\s*origin[i8l1]?)?\b""")
        if (morraRegex.containsMatchIn(fullText) ||
            lowerFull.contains("cafeo.ro") ||
            lowerFull.contains("cafeo direct") ||
            lowerFull.contains("celebrating good taste")
        ) {
            detectedRoaster = "Morra Origini"
        } else if (lowerFull.contains("maimu") || lowerFull.contains("mai mu")) {
            detectedRoaster = "MaiMu"
        } else if (lowerFull.contains("meron") || lowerFull.contains("merom")) {
            detectedRoaster = allRoasterCandidates.find { it.equals("Meron", ignoreCase = true) } ?: "Meron"
        } else if (lowerFull.contains("guido") ||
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

        // 1b. Check all other roaster candidates
        if (detectedRoaster.isEmpty()) {
            for (r in allRoasterCandidates) {
                if (fullText.contains(r, ignoreCase = true)) {
                    detectedRoaster = r
                    break
                }
            }
        }

        // 1c. Explicit roaster line prefix check (e.g. "Roaster: Mabo", "Prajitorie: Guido", "Prajit de: Claro", "Roasted by: Origo")
        if (detectedRoaster.isEmpty()) {
            val explicitRoaster = lines.firstOrNull { it.contains(Regex("""(?i)^(?:roaster|roastery|prajitorie|prăjitorie|prajit\s+de|prăjit\s+de|roasted\s+by|brand)(?:\s*/\s*(?:prajitorie|prăjitorie|roaster))?\s*[:=-]""")) }
            if (explicitRoaster != null) {
                detectedRoaster = explicitRoaster.replace(Regex("""(?i)^(?:roaster|roastery|prajitorie|prăjitorie|prajit\s+de|prăjit\s+de|roasted\s+by|brand)(?:\s*/\s*(?:prajitorie|prăjitorie|roaster))?\s*[:=-]\s*"""), "").trim()
            } else {
                // Check if top lines match a known roaster candidate directly
                val earlyMatch = lines.take(3).firstOrNull { line ->
                    val cl = line.trim()
                    allRoasterCandidates.any { it.equals(cl, ignoreCase = true) }
                }
                if (earlyMatch != null) {
                    detectedRoaster = allRoasterCandidates.first { it.equals(earlyMatch.trim(), ignoreCase = true) }
                } else {
                    val candidateLine = lines.firstOrNull { line ->
                        val lower = line.lowercase()
                        (lower.contains("roasters") || lower.contains("roastery") || lower.contains("roaster") ||
                         lower.contains("coffee co") || lower.contains("specialty coffee") || lower.contains("coffee lab")) &&
                        !lower.contains("notes") && !lower.contains("dose") && !lower.contains("yield") &&
                        !lower.contains("grind") && !lower.contains("time")
                    }
                    if (candidateLine != null) {
                        val lower = candidateLine.lowercase().trim()
                        val isGenericPhrase = lower == "coffee roasters" || lower == "roasters" || lower == "coffee roaster" ||
                            lower == "specialty coffee roasters" || lower == "coffee roastery" || lower == "roastery" || lower == "coffee lab"
                        if (isGenericPhrase) {
                            val idx = lines.indexOf(candidateLine)
                            if (idx > 0) {
                                val prevLine = lines[idx - 1].trim()
                                val prevLower = prevLine.lowercase()
                                if (prevLine.length in 2..30 &&
                                    !prevLower.contains("coffee") && !prevLower.contains("origin") &&
                                    !prevLower.contains("notes") && !prevLower.contains("filter") && !prevLower.contains("espresso")
                                ) {
                                    detectedRoaster = prevLine
                                }
                            }
                        } else {
                            detectedRoaster = candidateLine.trim()
                        }
                    }
                }
            }
        }

        if (detectedRoaster.equals("coffee roasters", ignoreCase = true) ||
            detectedRoaster.equals("roasters", ignoreCase = true) ||
            detectedRoaster.equals("roastery", ignoreCase = true) ||
            detectedRoaster.equals("coffee lab", ignoreCase = true)) {
            detectedRoaster = ""
        }

        // 2. Process detection (Check headers and compound processes first to avoid truncating "Double Washed" or "Natural Anaerobic")
        var detectedProcess = ""

        // 2a. Check explicit process header line first (e.g. "Procesare: Natural", "Process: Double Washed")
        for (i in lines.indices) {
            val l = lines[i].lowercase()
            val isProcessHeader = l == "processing" || l == "process" || l == "procesare" ||
                l.contains("process / procesare") || l.contains("processing / procesare") ||
                l.startsWith("processing:") || l.startsWith("process:") || l.startsWith("procesare:")

            if (isProcessHeader) {
                val hasOtherHeaders = l.contains("region") || l.contains("regiune") || l.contains("variet") || l.contains("altitud")
                val afterColon = if (!hasOtherHeaders) {
                    lines[i].replace(Regex("""(?i)^(?:process(?:ing)?|procesare)(?:\s*/\s*procesare)?\s*[:=-]\s*"""), "").trim()
                } else ""

                val candidateVal = if (afterColon.isNotBlank() &&
                    !afterColon.equals("processing", ignoreCase = true) &&
                    !afterColon.equals("process", ignoreCase = true) &&
                    !afterColon.equals("procesare", ignoreCase = true)
                ) {
                    afterColon
                } else if (i + 1 < lines.size) {
                    lines[i + 1].trim()
                } else ""

                if (candidateVal.isNotBlank()) {
                    // Match against known processes prioritizing multi-word
                    val matchedProcess = KNOWN_PROCESSES.firstOrNull { candidateVal.contains(it, ignoreCase = true) }
                    if (matchedProcess != null) {
                        detectedProcess = matchedProcess
                        break
                    }
                }
            }
        }

        // 2b. If not detected via header, search text for known processes (longest compound first)
        if (detectedProcess.isEmpty()) {
            for (p in KNOWN_PROCESSES) {
                val pattern = Regex("""(?i)\b${Regex.escape(p)}\b""")
                if (pattern.containsMatchIn(fullText)) {
                    detectedProcess = p
                    break
                }
            }
        }

        // 3. Variety detection
        val extractedVarieties = CoffeeVarietyManager.scanAndExtractVarieties(fullText)
        val filteredVarieties = extractedVarieties.filter { v ->
            if (v.equals("Colombia", ignoreCase = true)) {
                fullText.contains(Regex("""(?i)\b(?:variety|variet\w*)\s*[:=-]?\s*colombia\b"""))
            } else true
        }
        var detectedVariety = if (filteredVarieties.isNotEmpty()) {
            filteredVarieties.joinToString(", ")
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

        // 4. Origin Country & Region detection (Integrated with CoffeeCountries database)
        var detectedCountry = ""
        var detectedRegion = ""

        // 4a. Check explicit Origin header lines: "Origine: Sidamo, Ethiopia", "Origin: Ethiopia, Sidamo"
        val originHeaderRegex = Regex("""(?i)^(?:origine|origin|tara de origine|country of origin)(?:\s*/\s*(?:origine|origin))?\s*[:=-]?\s*(.*)""")
        for (i in lines.indices) {
            val line = lines[i].trim()
            val match = originHeaderRegex.find(line)
            if (match != null) {
                var value = match.groupValues[1].trim()
                if (value.isBlank() && i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    if (!nextLine.contains(":") && !nextLine.lowercase().startsWith("altitudine")) {
                        value = nextLine
                    }
                }

                if (value.isNotBlank()) {
                    // Check if value has comma, dash, or bullet: e.g. "Sidamo, Ethiopia" or "Ethiopia, Sidamo"
                    val parts = value.split(Regex("""[,·\-]""")).map { it.trim() }.filter { it.isNotEmpty() }
                    if (parts.size >= 2) {
                        val c0 = CoffeeCountries.findCountry(parts[0])
                        val c1 = CoffeeCountries.findCountry(parts[1])
                        if (c1 != null) {
                            detectedCountry = c1.canonicalName
                            detectedRegion = parts[0]
                            break
                        } else if (c0 != null) {
                            detectedCountry = c0.canonicalName
                            detectedRegion = parts[1]
                            break
                        }
                    } else if (parts.size == 1) {
                        val c = CoffeeCountries.findCountry(parts[0])
                        if (c != null) {
                            detectedCountry = c.canonicalName
                        } else {
                            detectedRegion = parts[0]
                        }
                    }
                }
            }
        }

        fun isTableHeaderKeyword(s: String): Boolean {
            val l = s.lowercase().trim()
            return l.startsWith("processing") || l.startsWith("procesare") || l.startsWith("process") ||
                l.startsWith("varietal") || l.startsWith("varietate") || l.startsWith("variety") ||
                l.startsWith("altitud") || l.startsWith("altitude") || l.startsWith("grower") ||
                l.startsWith("cultivator") || l.startsWith("producer") || l.startsWith("producator") ||
                l.startsWith("farm") || l.startsWith("ferma") || l.startsWith("roast") || l.startsWith("profil") ||
                l.contains(Regex("""\b(?:processing|procesare|process)\b"""))
        }

        // 4b. Explicit Region header line: "Region: Sidamo", "Regiune: West Valley", "Zone / Zona: Guji"
        if (detectedRegion.isBlank() || isTableHeaderKeyword(detectedRegion)) {
            val regionHeaderPrefixRegex = Regex("""(?i)^(?:region|zone|county|regiune|zona)(?:\s*/\s*(?:regiune|region|zona|county))?\s*[:=-]?\s*(.*)""")
            for (i in lines.indices) {
                val line = lines[i].trim()
                val match = regionHeaderPrefixRegex.find(line)
                if (match != null) {
                    var value = match.groupValues[1].trim()
                    // Strip any trailing table column headers that were scanned on the same line
                    // e.g. "PROCESSING / PROCESARE" or "VARIETAL / VARIETATE"
                    value = value.replace(Regex("""(?i)\b(?:processing|procesare|process|variet\w*|altitud\w*|grower|cultivator|roast\w*|profil\w*).*"""), "").trim().trim('/', '-', ':', '·').trim()

                    if (value.isBlank() && i + 1 < lines.size) {
                        val nextLine = lines[i + 1].trim()
                        if (!nextLine.contains(":") && !nextLine.lowercase().startsWith("altitud")) {
                            // On multi-column tables, next line might be: "Sidama, Aroresa Washed" or "Sidama, Aroresa"
                            val candidate = nextLine.replace(Regex("""(?i)\b(?:washed|natural|honey|anaerobic|double washed|fully washed|thermal|milenio|geisha|bourbon|heirloom|\d{3,}\s*m\b).*"""), "").trim().trim(',', '-', '/', '·').trim()
                            if (candidate.isNotBlank() && !isTableHeaderKeyword(candidate)) {
                                value = candidate
                            } else if (!isTableHeaderKeyword(nextLine)) {
                                value = nextLine
                            }
                        }
                    }
                    if (value.isNotBlank() && !isTableHeaderKeyword(value)) {
                        detectedRegion = com.example.util.CoffeeDataScanner.cleanZoneWord(value)
                        break
                    }
                }
            }
        }

        // 4c. Match country first if still not detected to provide proper scope for regions
        if (detectedCountry.isBlank()) {
            val matchedC = CoffeeCountries.matchCountryInText(fullText)
            if (matchedC != null) {
                detectedCountry = matchedC.first.canonicalName
            }
        }

        // 4d. Match famous regions against our CoffeeCountries database with country scope
        if (detectedRegion.isBlank() || isTableHeaderKeyword(detectedRegion)) {
            val matchedReg = CoffeeCountries.matchRegionInText(fullText, detectedCountry.ifBlank { null })
            if (matchedReg != null) {
                detectedRegion = com.example.util.CoffeeDataScanner.cleanZoneWord(matchedReg.first)
                if (detectedCountry.isBlank()) {
                    detectedCountry = matchedReg.second.canonicalName
                }
            }
        }

        // Ensure Zone keyword is stripped from any detected region and reject invalid table headers
        detectedRegion = com.example.util.CoffeeDataScanner.cleanZoneWord(detectedRegion)
        if (isTableHeaderKeyword(detectedRegion)) {
            detectedRegion = ""
        }

        // 4e. Farm / Estate / Producer / Grower detection
        var detectedFarm = ""
        val farmHeaders = listOf(
            "farm", "farmer", "ferma", "fermier", "estate", "fazenda", "hacienda",
            "producer", "producator", "finca", "grower", "cultivator", "ferme", "bauernhof",
            "washing station", "statie de spalare", "statie de procesare", "beneficio",
            "cooperative", "cooperativa", "micromill", "wet mill"
        )

        for (i in lines.indices) {
            val line = lines[i].trim()
            val lower = line.lowercase()

            val prefixMatch = Regex("""(?i)^(?:grower|cultivator|farm|farmer|ferma|fermier|estate|producer|producator|finca|fazenda|hacienda|beneficio|washing\s+station|statie\s+de\s+(?:spalare|procesare)|micromill|wet\s+mill|mill|co-?operative|cooperativa|co-?op)(?:\s*/\s*(?:cultivator|grower|estate|producer|producator|ferma|farm|farmer|fermier))?\s*[:=-]?\s*(.+)""").find(line)
            if (prefixMatch != null) {
                val value = prefixMatch.groupValues[1].trim()
                if (value.isNotBlank() && !farmHeaders.any { it.equals(value, ignoreCase = true) }) {
                    detectedFarm = value
                    break
                }
            }

            val cleanedHeader = line.replace(Regex("""[:=-]"""), "").trim().lowercase()
            val matchesFarmHeader = farmHeaders.any { cleanedHeader == it } ||
                cleanedHeader == "grower / cultivator" || cleanedHeader == "cultivator / grower" ||
                cleanedHeader == "farm / estate" || cleanedHeader == "farm / producer" ||
                cleanedHeader == "producer / farm" || cleanedHeader == "ferma / producator" ||
                cleanedHeader == "farm / ferma" || cleanedHeader == "farmer / fermier" ||
                cleanedHeader == "producer / producator"

            if (matchesFarmHeader) {
                if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    val nextLower = nextLine.lowercase()
                    if (nextLine.isNotBlank() &&
                        !farmHeaders.contains(nextLower) &&
                        !nextLower.contains("variet") &&
                        !nextLower.contains("region") &&
                        !nextLower.contains("regiune") &&
                        !nextLower.contains("processing") &&
                        !nextLower.contains("procesare") &&
                        !nextLower.contains("altitude") &&
                        !nextLower.contains("altitudine") &&
                        !nextLower.contains("roast") &&
                        !nextLower.contains("profil")
                    ) {
                        detectedFarm = nextLine
                        break
                    }
                }
            }

            val isLatinFarmOrEstate = lower.startsWith("finca ") || lower.startsWith("hacienda ") ||
                lower.startsWith("fazenda ") || lower.startsWith("sitio ") || lower.startsWith("sítio ") ||
                lower.startsWith("las ") || lower.startsWith("los ") || lower.startsWith("el ") ||
                lower.startsWith("la ") || lower.startsWith("san ") || lower.startsWith("santa ") ||
                lower.startsWith("monte ") || lower.startsWith("villa ") || lower.startsWith("rancho ") ||
                lower.startsWith("smallholder ") || lower.startsWith("beneficio ") || lower.contains("cooperative") ||
                lower.contains("co-operative") || lower.contains("cooperativa") || lower.contains("washing station") ||
                lower.contains("wet mill") || lower.contains("micromill") || (lower.contains(" estate") && !lower.contains("real estate"))

            if (isLatinFarmOrEstate &&
                !lower.contains("roaster") && !lower.contains("roastery") &&
                !lower.contains("notes") && !lower.contains("dose") && !lower.contains("yield") &&
                !lower.contains("grind") && !lower.contains("time")
            ) {
                detectedFarm = line.replace(Regex("""(?i)^(?:farm|farmer|ferma|fermier|estate|producer|producator|grower|cultivator|finca|beneficio|washing\s+station)\s*[:=-]?\s*"""), "").trim()
                break
            }
        }

        if (farmHeaders.any { detectedFarm.equals(it, ignoreCase = true) } ||
            detectedFarm.equals("grower / cultivator", ignoreCase = true) ||
            detectedFarm.equals("cultivator", ignoreCase = true)) {
            detectedFarm = ""
        }

        val detectedOrigin = if (detectedCountry.isNotBlank() && detectedRegion.isNotBlank()) {
            "$detectedCountry · $detectedRegion"
        } else if (detectedCountry.isNotBlank() && detectedFarm.isNotBlank()) {
            "$detectedCountry · $detectedFarm"
        } else detectedCountry.ifBlank { detectedRegion.ifBlank { detectedFarm } }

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

        // 6a. Try handwritten or slash-delimited 4-tuple recipe first
        val hwRecipe = extractHandwrittenOrSlashRecipe(fullText)
        if (hwRecipe != null) {
            detectedDose = hwRecipe.dose
            detectedGrind = hwRecipe.grind
            detectedYield = hwRecipe.yield
            detectedTime = hwRecipe.time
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
        if (hwRecipe == null) {
            // Strip roast dates, net weights, altitudes, barcodes before looking for orphan numbers
            val textWithoutNoise = fullText
                .replace(Regex("""\b\d{2}\.\d{2}\.\d{4}\b"""), " ") // dates
                .replace(Regex("""\b\d{3,4}\s*m\b"""), " ") // altitudes
                .replace(Regex("""\b(?:250|500|1000)\s*g\b"""), " ") // package size
                .replace(Regex("""\b\d{6,}\b"""), " ") // barcodes

            val numberRegex = Regex("""(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)(?![\d.])""")
            val foundNumbers = numberRegex.findAll(textWithoutNoise).mapNotNull {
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
        }

        // 6d. Water temperature detection (e.g. 93°C, 92°C, 94C, temp: 93°C)
        var detectedWaterTemp = ""
        val tempRegex = Regex("""(?i)(?:water\s*temp(?:erature)?|temperatura|temp)\s*[:=]?\s*(\d{2}(?:\.\d)?)\s*(?:°\s*C|°|C\b)?""")
        val tempMatch = tempRegex.find(fullText)
        if (tempMatch != null) {
            val v = tempMatch.groupValues[1].toDoubleOrNull()
            if (v != null && v in 80.0..100.0) {
                detectedWaterTemp = "${tempMatch.groupValues[1]}°C"
            }
        }
        if (detectedWaterTemp.isEmpty()) {
            val standaloneTemp = Regex("""(?<![\d.])(8[5-9]|9[0-9]|100)\s*(?:°\s*C|°C|°)\b""").find(fullText)
            if (standaloneTemp != null) {
                val num = standaloneTemp.groupValues[1]
                detectedWaterTemp = "$num°C"
            }
        }

        // 6e. Passport / roaster website link
        var detectedPassportUrl = ""
        val urlRegex = Regex("""(?i)\b(https?://[^\s]+|(?:www\.)?[a-zA-Z0-9-]+\.(?:ro|com|coffee|org)/[^\s]*)""")
        val urlMatch = urlRegex.find(fullText)
        if (urlMatch != null) {
            val raw = urlMatch.groupValues[1]
            detectedPassportUrl = if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) raw else "https://$raw"
        }

        // 7. Tasting notes extraction (Covering English and Romanian)
        var detectedNotes = ""

        // Check A: Bullet-separated flavor line (e.g. "PAPAYA • PASSION FRUIT • GRAPEFRUIT")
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
            // Check B: Explicit "notes:" / "note:" prefix line (e.g. "Note: citrice și ananas")
            val notesPrefixLine = lines.firstOrNull {
                it.contains(Regex("""(?i)^(?:tasting\s+notes?|notes?|note|tastes?|arome?|gust)\s*[:=-]"""))
            }
            if (notesPrefixLine != null) {
                val extracted = notesPrefixLine.replace(Regex("""(?i)^(?:tasting\s+notes?|notes?|note|tastes?|arome?|gust)\s*[:=-]\s*"""), "").trim()
                // Replace Romanian "și" with comma for standard formatting
                detectedNotes = extracted
                    .replace(Regex("""\s+și\s+""", RegexOption.IGNORE_CASE), ", ")
                    .replace(Regex("""\s+and\s+""", RegexOption.IGNORE_CASE), ", ")
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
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

            // Disallow recipe slash lines like "sidamo 18.2/4.3/40ml/" or numbers with slashes
            val isRecipeSlashLine = cleaned.contains(Regex("""\d+(?:\.\d+)?\s*/""")) ||
                cleaned.contains(Regex("""/\s*\d+""")) ||
                cleaned.contains(Regex("""\d+\s*(?:sec|seconds|s\b|g\b|ml\b)"""))

            // Disallow packaging details, technical info, dates, and weights
            val isTechnicalOrPackaging = l.contains("1000g") || l.contains("250g") || l.contains("500g") ||
                l.contains("1000 g") || l.contains("250 g") || l.contains("500 g") ||
                l.contains("1000ge") || l.contains("cantitate") || l.contains("netă") || l.contains("neta") ||
                l.contains("cafeo") || l.contains("dorobantilor") || l.contains("timisoara") ||
                l.contains("telefon") || l.contains("prajita") || l.contains("prăjită") ||
                l.contains("ambalat") || l.contains("distribuita") || l.contains("distribuită") ||
                l.contains("termen") || l.contains("valabilitate") || l.contains("data") ||
                cleaned.matches(Regex(""".*\d{2}\.\d{2}\.\d{4}.*""")) || // roast dates like 18.09.2026
                cleaned.matches(Regex(""".*\d{3,}\s*m\b.*""")) || // altitude like 1700 m
                cleaned.matches(Regex(""".*\d{6,}.*""")) // barcode like 427614 000013

            cleaned.length in 3..55 &&
            !isRecipeSlashLine &&
            !isTechnicalOrPackaging &&
            !l.startsWith("origine") && !l.startsWith("origin") &&
            !l.contains("origine:") && !l.contains("origin:") &&
            (detectedRoaster.isEmpty() || !cleaned.equals(detectedRoaster, ignoreCase = true)) &&
            !allRoasterCandidates.any { cleaned.contains(it, ignoreCase = true) } &&
            !l.contains("maimu") && !l.contains("mai mu") &&
            !isTableHeaderKeyword(cleaned) &&
            !l.contains("roasters") && !l.contains("roastery") &&
            !l.contains("roasting profile") && !l.contains("profil prajire") && !l.contains("tip de prajire") && !l.contains("tip de prăjire") &&
            !l.equals("omni") && !l.equals("espresso") && !l.equals("filter") && !l.contains("medium roast") &&
            !l.contains("region") && !l.contains("regiune") && !l.contains("processing") && !l.contains("procesare") &&
            !l.contains("varietal") && !l.contains("varietate") && !l.contains("altitude") && !l.contains("altitudine") &&
            !l.contains("thermal fermentation") && !l.contains("extended fermentation") &&
            !l.contains("thermal shock") && !l.contains("double fermentation") &&
            !l.contains("finca") && !l.contains("farm") && !l.contains("grower") && !l.contains("cultivator") &&
            !l.contains("note") && !l.contains("notes") && !l.contains("tasting") && !l.contains("arome") && !l.contains("gust") &&
            !l.contains("grinder") &&
            !l.contains("dose") && !l.contains("yield") &&
            !l.contains("grind") && !l.contains("time") &&
            !l.contains("recomandam") &&
            !l.equals(detectedCountry, ignoreCase = true) &&
            CoffeeCountries.findCountry(cleaned) == null &&
            !l.equals(detectedRegion, ignoreCase = true) &&
            !l.equals(detectedFarm, ignoreCase = true) &&
            !l.equals(detectedNotes, ignoreCase = true) &&
            !(detectedNotes.isNotBlank() && l.contains(detectedNotes.lowercase()))
        }

        if (candidateNameLines.isNotEmpty()) {
            val first = candidateNameLines[0]
            val firstWords = first.split(" ")
            if (candidateNameLines.size > 1 &&
                firstWords.size <= 2 &&
                !first.lowercase().contains("bourbon") &&
                !first.lowercase().contains("geisha") &&
                !first.lowercase().contains("gesha") &&
                !first.lowercase().contains("caturra") &&
                !first.lowercase().contains("catuai") &&
                candidateNameLines[1].split(" ").size <= 2 &&
                !candidateNameLines[1].lowercase().contains("thermal") &&
                !candidateNameLines[1].lowercase().contains("fermentation") &&
                (candidateNameLines[1].lowercase().contains("bourbon") ||
                 candidateNameLines[1].lowercase().contains("geisha") ||
                 candidateNameLines[1].lowercase().contains("gesha") ||
                 candidateNameLines[1].lowercase().contains("caturra") ||
                 candidateNameLines[1].lowercase().contains("catuai"))
            ) {
                detectedName = "$first ${candidateNameLines[1]}"
            } else {
                detectedName = first
            }
        }

        // CRITICAL RULE: If coffee doesn't have a distinct marketing name, fallback to Region or Country
        if (detectedName.isBlank() || detectedName.equals(detectedCountry, ignoreCase = true)) {
            detectedName = detectedRegion.ifBlank { detectedCountry }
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

        var finalAltitude = com.example.util.CoffeeDataScanner.extractAltitude(fullText).first

        // Fallback 1: Scan individual lines containing altitude/altitudine/altura keywords
        if (finalAltitude.isBlank()) {
            val altLine = lines.firstOrNull { it.contains(Regex("""(?i)\b(?:altitud\w*|altura|elev\w*|inaltime|înălțime)\b""")) }
            if (altLine != null) {
                finalAltitude = com.example.util.CoffeeDataScanner.extractAltitude(altLine).first
            }
        }

        // Fallback 2: Cross-check with World Atlas Database by Region and Country
        if (finalAltitude.isBlank()) {
            if (detectedRegion.isNotBlank()) {
                val matchedOrigin = com.example.data.atlas.WorldAtlasOfCoffeeRepository.ORIGINS.firstOrNull { origin ->
                    origin.regions.any { reg ->
                        reg.name.contains(detectedRegion, ignoreCase = true) ||
                        detectedRegion.contains(reg.name, ignoreCase = true)
                    }
                }
                if (matchedOrigin != null) {
                    val matchedReg = matchedOrigin.regions.firstOrNull { reg ->
                        reg.name.contains(detectedRegion, ignoreCase = true) ||
                        detectedRegion.contains(reg.name, ignoreCase = true)
                    }
                    if (matchedReg != null && matchedReg.altitude.isNotBlank()) {
                        finalAltitude = matchedReg.altitude
                    }
                    if (detectedCountry.isBlank()) {
                        detectedCountry = matchedOrigin.country
                    }
                }
            }

            if (finalAltitude.isBlank() && detectedCountry.isNotBlank()) {
                val matchedOrigin = com.example.data.atlas.WorldAtlasOfCoffeeRepository.ORIGINS.firstOrNull {
                    it.country.equals(detectedCountry, ignoreCase = true)
                }
                if (matchedOrigin != null && matchedOrigin.typicalAltitude.isNotBlank()) {
                    finalAltitude = matchedOrigin.typicalAltitude
                }
            }
        }

        // Fallback 3: Cross-check existing coffees / seed database for altitude
        if (finalAltitude.isBlank()) {
            val match = existingCoffees.firstOrNull { cwr ->
                (detectedRegion.isNotBlank() && cwr.coffee.originZone.contains(detectedRegion, ignoreCase = true) && cwr.coffee.altitude.isNotBlank()) ||
                (detectedFarm.isNotBlank() && cwr.coffee.farm.contains(detectedFarm, ignoreCase = true) && cwr.coffee.altitude.isNotBlank())
            }
            if (match != null) {
                finalAltitude = match.coffee.altitude
            }
        }

        // If variety is still blank, cross-reference detectedCountry with WorldAtlasOfCoffeeRepository
        if (detectedVariety.isBlank() && detectedCountry.isNotBlank()) {
            val matchedOrigin = com.example.data.atlas.WorldAtlasOfCoffeeRepository.ORIGINS.firstOrNull {
                it.country.equals(detectedCountry, ignoreCase = true)
            }
            if (matchedOrigin != null) {
                for (v in matchedOrigin.commonVarieties) {
                    if (fullText.contains(Regex("""(?i)\b${Regex.escape(v)}\b"""))) {
                        detectedVariety = v
                        break
                    }
                }
            }
        }

        // Update origin with the clean country and region
        val finalOrigin = if (detectedCountry.isNotBlank() && detectedRegion.isNotBlank()) {
            "$detectedCountry · $detectedRegion"
        } else if (detectedCountry.isNotBlank() && detectedFarm.isNotBlank()) {
            "$detectedCountry · $detectedFarm"
        } else detectedCountry.ifBlank { detectedRegion.ifBlank { detectedFarm } }

        return ParsedLensResult(
            rawText = text,
            roaster = detectedRoaster,
            name = detectedName,
            originCountry = detectedCountry,
            originZone = detectedRegion,
            farm = detectedFarm,
            altitude = finalAltitude,
            origin = finalOrigin,
            process = detectedProcess,
            variety = detectedVariety,
            notes = detectedNotes,
            dose = detectedDose,
            yieldMl = detectedYield,
            time = detectedTime,
            grindSetting = detectedGrind,
            waterTemp = detectedWaterTemp,
            passportUrl = detectedPassportUrl,
            grinder = "",
            grinderType = grinderType,
            grinderUpgrade = grinderUpgrade,
            machine = "",
            roast = "Espresso"
        )
    }

    private fun extractHandwrittenOrSlashRecipe(fullText: String): ExtractedRecipe? {
        // Step 1: Normalize decimal points, handwriting typos, and units
        var normalized = fullText
            .replace(Regex("""(?<=\d)\s*[,.']\s*(?=\d)"""), ".")
            .replace(Regex("""(?i)(?<=\d)\s*(?:soe|soc|seg|scc|so)\b"""), " sec")
            .replace(Regex("""(?i)(?<=\d)\s*(?:me|ne|nl|md)\b"""), " ml")

        // Normalize 3-digit handwriting dose without dot (e.g. 182 / -> 18.2 /)
        normalized = normalized.replace(Regex("""\b(1[4-9]\d|2[0-3]\d)\s*(?=[/|\\:–\-])""")) { match ->
            val v = match.groupValues[1]
            "${v.substring(0, 2)}.${v.substring(2)}"
        }

        // Step 2: Comprehensive regex patterns for 4-tuple espresso recipes (Dose / Grind / Yield / Time)
        val regexPatterns = listOf(
            // With intervening background words (e.g. 18.2 / 6.8 / EXPLORE / 40ml / 30 sec)
            Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,2}(?:\.\d{1,2})?)\s*(?:[/|\\:–\-](?:\s*[A-Za-z0-9]{2,12}\s*)?[/|\\:–\-]|[/|\\:–\-]?\s*[A-Za-z0-9]{2,12}\s*[/|\\:–\-]|[/|\\:–\-])\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s*[/|\\:–\-]?\s*(\d{1,3})\s*(?:sec|soe|s)?"""),
            // Standard 4-tuple with slashes, dashes, colons or pipes: 18.2/3/40/32 or 18.2 / 3 / 40 / 32
            Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s*[/|\\:–\-]\s*(\d{1,3})\s*(?:sec|soe|s)?"""),
            // 4-tuple with trailing space before time: 18.2/3/40 32
            Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s+(\d{1,3})\s*(?:sec|soe|s)?"""),
            // 4-tuple space separated following recipe or extraction: recipe: 18.2 3 40 32
            Regex("""(?i)(?:recipe|extraction|reteta|receta|recette|rezept|rutctie)[:=|\s]+(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-\s]\s*(\d{1,2}(?:\.\d{1,2})?)\s*[/|\\:–\-\s]\s*(\d{1,3}(?:\.\d{1,2})?)\s*[/|\\:–\-\s]\s*(\d{1,3})""")
        )

        for (p in regexPatterns) {
            val m = p.find(normalized)
            if (m != null) {
                val d = m.groupValues[1].toDoubleOrNull()
                val g = m.groupValues[2].toDoubleOrNull()
                val y = m.groupValues[3].toDoubleOrNull()
                val t = m.groupValues[4].toDoubleOrNull()

                if (d != null && d in 14.0..24.0 &&
                    g != null && g in 0.1..19.0 &&
                    y != null && y in 25.0..65.0 &&
                    t != null && t in 18.0..55.0
                ) {
                    return ExtractedRecipe(
                        dose = m.groupValues[1],
                        grind = m.groupValues[2],
                        yield = m.groupValues[3],
                        time = m.groupValues[4]
                    )
                }
            }
        }

        // Step 3: Proximity token scanner using lookaround
        val numMatches = Regex("""(?<![\d.])(\d{1,2}(?:\.\d{1,2})?|\d{3})(?![\d.])""").findAll(normalized).toList()
        for (i in 0 until numMatches.size - 3) {
            val m1 = numMatches[i]
            val m2 = numMatches[i + 1]
            val m3 = numMatches[i + 2]
            val m4 = numMatches[i + 3]

            val spanStart = m1.range.first
            val spanEnd = m4.range.last
            if (spanEnd - spanStart <= 120) {
                val d = m1.value.toDoubleOrNull()
                val g = m2.value.toDoubleOrNull()
                val y = m3.value.toDoubleOrNull()
                val t = m4.value.toDoubleOrNull()

                if (d != null && d in 14.0..24.0 &&
                    g != null && g in 0.1..19.0 &&
                    y != null && y in 25.0..65.0 &&
                    t != null && t in 18.0..55.0
                ) {
                    val spanText = normalized.substring(spanStart, spanEnd).lowercase()
                    if (spanText.contains("/") || spanText.contains("\\") || spanText.contains("|") ||
                        spanText.contains(":") || spanText.contains("-") ||
                        spanText.contains("ml") || spanText.contains("sec") || spanText.contains("soe") ||
                        spanText.contains("s") || spanText.contains("g")
                    ) {
                        return ExtractedRecipe(
                            dose = m1.value,
                            grind = m2.value,
                            yield = m3.value,
                            time = m4.value
                        )
                    }
                }
            }
        }

        // Step 4: 3-tuple espresso recipes (Dose / Yield / Time, e.g. 18 / 36 / 28 or 18.2 / 40 / 30)
        val threeTupleRegex = Regex("""(?i)(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*(?:g)?\s*[/|\\:–\-]\s*(\d{1,3}(?:\.\d{1,2})?)\s*(?:ml|g)?\s*[/|\\:–\-]\s*(\d{1,3})\s*(?:sec|soe|s)?""")
        val threeMatch = threeTupleRegex.find(normalized)
        if (threeMatch != null) {
            val d = threeMatch.groupValues[1].toDoubleOrNull()
            val y = threeMatch.groupValues[2].toDoubleOrNull()
            val t = threeMatch.groupValues[3].toDoubleOrNull()
            if (d != null && d in 14.0..24.0 &&
                y != null && y in 25.0..65.0 &&
                t != null && t in 18.0..55.0
            ) {
                return ExtractedRecipe(
                    dose = threeMatch.groupValues[1],
                    grind = "",
                    yield = threeMatch.groupValues[2],
                    time = threeMatch.groupValues[3]
                )
            }
        }

        return null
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

        val normalizedText = text
            .replace(Regex("""(?<=\d)\s*[,.']\s*(?=\d)"""), ".")
            .replace(Regex("""(?i)(?<=\d)\s*(?:soe|soc|seg|scc|so)\b"""), " sec")
            .replace(Regex("""(?i)(?<=\d)\s*(?:me|ne|nl|md)\b"""), " ml")
        val lines = normalizedText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val labelSplitIndices = mutableListOf<Int>()
        val allRoasters = (knownRoasters + KNOWN_ROASTERS).distinct().filter { it.isNotBlank() && it != "Unlabeled" }

        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase()

            val isRoasterStart = allRoasters.any { line.equals(it, ignoreCase = true) }
            val isCountryStart = CoffeeCountries.findCountry(line) != null
            val isRegionHeader = lower.startsWith("region / regiune") || lower.startsWith("region:")

            if ((isRoasterStart || isCountryStart || isRegionHeader) && i > 0) {
                val lastSplit = labelSplitIndices.lastOrNull() ?: 0
                if (i - lastSplit >= 4) {
                    labelSplitIndices.add(i)
                }
            }
        }

        if (labelSplitIndices.isEmpty()) {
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
