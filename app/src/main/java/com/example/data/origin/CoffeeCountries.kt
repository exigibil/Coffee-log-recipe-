package com.example.data.origin

import com.example.data.local.entity.CustomRegionEntity
import com.example.util.SearchUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

data class CoffeeRegionInfo(
    val canonicalName: String,
    val aliases: List<String> = emptyList(),
    val isCustom: Boolean = false
) {
    fun allNames(): List<String> = (listOf(canonicalName) + aliases).distinct()
}

data class CoffeeCountryInfo(
    val canonicalName: String,
    val aliases: List<String>,
    val regions: List<CoffeeRegionInfo>
) {
    val famousRegions: List<String>
        get() = regions.map { it.canonicalName }
}

private fun reg(canonicalName: String, vararg aliases: String): CoffeeRegionInfo {
    return CoffeeRegionInfo(canonicalName = canonicalName, aliases = aliases.toList())
}

object CoffeeCountries {

    val COUNTRIES = listOf(
        // Africa
        CoffeeCountryInfo(
            canonicalName = "Ethiopia",
            aliases = listOf("Etiopia", "Aethiopia", "Éthiopie", "Ethiopie", "Äthiopien", "Athiopien", "Etiopía"),
            regions = listOf(
                reg("Sidama", "Sidamo", "Bensa", "Bombe", "Aroresa", "Arbegona", "Chire", "Dale"),
                reg("Yirgacheffe", "Yirgachefe", "Yirgachef", "Gedeb", "Kochere", "Idido", "Wenago", "Chelbessa", "Halo Beriti"),
                reg("Guji", "Uraga", "Hambela", "Adola", "Kercha", "Shakiso", "Bule Hora"),
                reg("Limu", "Limmu"),
                reg("Jimma", "Jima", "Djimmah", "Gera", "Agaro", "Gomma"),
                reg("Ghimbi", "Gimbi", "Nekemte", "Lekempti", "Lekemti", "Wollega", "Wellega"),
                reg("Harrar", "Harar", "Hararge"),
                reg("Kaffa", "Kafa", "Bonga"),
                reg("Bench Maji", "Maji"),
                reg("Illubabor", "Ilubabor"),
                reg("Oromia")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Kenya",
            aliases = listOf("Kenia"),
            regions = listOf(
                reg("Nyeri", "Karatina", "Othaya"),
                reg("Kirinyaga"),
                reg("Kiambu", "Thika"),
                reg("Embu"),
                reg("Murang'a", "Muranga"),
                reg("Machakos"),
                reg("Meru"),
                reg("Bungoma"),
                reg("Nakuru"),
                reg("Kisii"),
                reg("Kericho"),
                reg("Mt. Kenya", "Mount Kenya")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Rwanda",
            aliases = listOf("Ruanda", "Ruwanda"),
            regions = listOf(
                reg("Huye"),
                reg("Nyamagabe"),
                reg("Gicumbi"),
                reg("Rutsiro"),
                reg("Karongi"),
                reg("Nyamasheke"),
                reg("Gisenyi", "Rubavu"),
                reg("Kigali"),
                reg("Cyangugu", "Rusizi")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Burundi",
            aliases = emptyList(),
            regions = listOf(
                reg("Kayanza"),
                reg("Ngozi"),
                reg("Muyinga"),
                reg("Gitega"),
                reg("Kirundo"),
                reg("Bubanza", "Musigati"),
                reg("Muramvya")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Uganda",
            aliases = listOf("Ouganda"),
            regions = listOf(
                reg("Mt. Elgon", "Mount Elgon", "Bugisu"),
                reg("Mbale"),
                reg("Rwenzori", "Kasese"),
                reg("Nebbi"),
                reg("Kapchorwa")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Tanzania",
            aliases = listOf("Tanzanie", "Tansania", "Tanzânia"),
            regions = listOf(
                reg("Kilimanjaro", "Moshi"),
                reg("Mbeya", "Songwe", "Mbozi"),
                reg("Tarime", "Mara"),
                reg("Arusha", "Karatu", "Ngorongoro"),
                reg("Kagera", "Bukoba"),
                reg("Ruvuma", "Mbinga")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "DR Congo",
            aliases = listOf("Democratic Republic of the Congo", "Congo", "Republica Democrata Congo", "RDC"),
            regions = listOf(
                reg("Kivu", "Lake Kivu"),
                reg("North Kivu", "Nord-Kivu"),
                reg("South Kivu", "Sud-Kivu"),
                reg("Ituri")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Yemen",
            aliases = listOf("Iemen", "Jemen", "Yémen", "Iémen"),
            regions = listOf(
                reg("Haraaz", "Haraz"),
                reg("Bani Mattar", "Mattari", "Bani Matar"),
                reg("Bani Ismail"),
                reg("San'a", "Sanaa", "Sana'a"),
                reg("Hirazi"),
                reg("Raymah")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Madagascar",
            aliases = emptyList(),
            regions = listOf(
                reg("Sambirano"),
                reg("Vatovavy-Fitovinany")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Cameroon",
            aliases = listOf("Camerun", "Cameroun"),
            regions = listOf(
                reg("Boyo"),
                reg("Bamenda"),
                reg("Santa")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Ivory Coast",
            aliases = listOf("Côte d'Ivoire", "Cote d'Ivoire", "Coasta de Fildes"),
            regions = listOf(
                reg("Man"),
                reg("Divo"),
                reg("Abengourou")
            )
        ),

        // Central America & Caribbean
        CoffeeCountryInfo(
            canonicalName = "Costa Rica",
            aliases = emptyList(),
            regions = listOf(
                reg("Tarrazú", "Tarrazu", "Los Santos"),
                reg("Zarcero"),
                reg("Naranjo"),
                reg("Central Valley", "Valle Central", "Sabanilla", "Alajuela", "Poás", "Poas"),
                reg("West Valley", "Valle Occidental", "Palmares", "Grecia"),
                reg("Brunca", "Chirripó", "Chirripo", "Perez Zeledon"),
                reg("Tres Ríos", "Tres Rios"),
                reg("Orosi"),
                reg("Turrialba"),
                reg("Guanacaste")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Guatemala",
            aliases = listOf("Guatimala"),
            regions = listOf(
                reg("Antigua"),
                reg("Huehuetenango", "Huehue"),
                reg("Cobán", "Coban"),
                reg("Atitlán", "Atitlan", "Lake Atitlan"),
                reg("Fraijanes"),
                reg("San Marcos"),
                reg("Acatenango"),
                reg("Oriente", "New Oriente")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Panama",
            aliases = listOf("Panamá"),
            regions = listOf(
                reg("Boquete"),
                reg("Volcán", "Volcan"),
                reg("Renacimiento"),
                reg("Chiriquí", "Chiriqui")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Honduras",
            aliases = emptyList(),
            regions = listOf(
                reg("Marcala", "La Paz"),
                reg("Copán", "Copan"),
                reg("Montecillos"),
                reg("Comayagua"),
                reg("Agalta"),
                reg("El Paraíso", "El Paraiso"),
                reg("Opalaca")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "El Salvador",
            aliases = listOf("Salvador"),
            regions = listOf(
                reg("Santa Ana", "Ilamatepec"),
                reg("Apaneca-Ilamatepec", "Apaneca"),
                reg("Alotepec-Metapan"),
                reg("El Bálsamo", "El Balsamo"),
                reg("Tecapa-Chinameca"),
                reg("Cacahuatique"),
                reg("Chalatenango")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Nicaragua",
            aliases = emptyList(),
            regions = listOf(
                reg("Matagalpa"),
                reg("Jinotega"),
                reg("Nueva Segovia", "Dipilto", "Jalapa"),
                reg("Madriz"),
                reg("Estelí", "Esteli")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Mexico",
            aliases = listOf("Mexic", "México"),
            regions = listOf(
                reg("Chiapas", "Soconusco"),
                reg("Oaxaca", "Pluma Hidalgo"),
                reg("Veracruz", "Coatepec"),
                reg("Puebla"),
                reg("Guerrero"),
                reg("Jalisco")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Jamaica",
            aliases = emptyList(),
            regions = listOf(
                reg("Blue Mountain", "Mavis Bank", "Clydesdale")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Dominican Republic",
            aliases = listOf("Republica Dominicana", "República Dominicana"),
            regions = listOf(
                reg("Barahona"),
                reg("Cibao"),
                reg("Valdesia"),
                reg("Jarabacoa")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Cuba",
            aliases = emptyList(),
            regions = listOf(
                reg("Sierra Maestra"),
                reg("Escambray")
            )
        ),

        // South America
        CoffeeCountryInfo(
            canonicalName = "Colombia",
            aliases = listOf("Columbia", "Colombiu", "Columbiu", "Colombie", "Colômbia", "Kolumbien"),
            regions = listOf(
                reg("Huila", "Pitalito", "Acevedo", "San Agustín", "San Agustin", "Garzon", "Gigante"),
                reg("Nariño", "Narino", "Buesaco", "La Union"),
                reg("Cauca", "El Tambo", "Inza", "Popayan"),
                reg("Tolima", "Planadas", "Rovira"),
                reg("Antioquia", "Urrao", "Jardin", "Fredonia"),
                reg("Quindío", "Quindio", "Armenia", "Calarca"),
                reg("Pijao"),
                reg("Santander"),
                reg("Caldas"),
                reg("Risaralda"),
                reg("Sierra Nevada", "Santa Marta"),
                reg("Valle del Cauca"),
                reg("Cundinamarca"),
                reg("Boyacá", "Boyaca")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Brazil",
            aliases = listOf("Brasil", "Brazilia", "Brasilia", "Brésil", "Bresil", "Brasilien"),
            regions = listOf(
                reg("Cerrado Mineiro", "Cerrado"),
                reg("Sul de Minas"),
                reg("Mogiana"),
                reg("Alta Mogiana"),
                reg("Espírito Santo", "Espirito Santo", "Montanhas do Espirito Santo"),
                reg("Matas de Minas"),
                reg("Bahia"),
                reg("Chapada Diamantina"),
                reg("Paraná", "Parana")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Peru",
            aliases = listOf("Perú"),
            regions = listOf(
                reg("Cajamarca", "San Ignacio", "Chirinos", "Jaen"),
                reg("Cusco", "Quillabamba"),
                reg("Junín", "Junin", "Chanchamayo", "Villa Rica"),
                reg("San Martín", "San Martin"),
                reg("Amazonas", "Rodriguez de Mendoza"),
                reg("Puno"),
                reg("Pasco")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Bolivia",
            aliases = emptyList(),
            regions = listOf(
                reg("Caranavi"),
                reg("Yungas"),
                reg("La Paz"),
                reg("Inquisivi")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Ecuador",
            aliases = emptyList(),
            regions = listOf(
                reg("Loja"),
                reg("Pichincha"),
                reg("Galápagos", "Galapagos"),
                reg("Zamora Chinchipe"),
                reg("Manabí", "Manabi"),
                reg("Carchi"),
                reg("Imbabura")
            )
        ),

        // Asia & Oceania
        CoffeeCountryInfo(
            canonicalName = "Indonesia",
            aliases = listOf("Indonezia"),
            regions = listOf(
                reg("Sumatra"),
                reg("Aceh", "Gayo", "Gayo Highlands"),
                reg("Mandheling"),
                reg("Lintong"),
                reg("Java"),
                reg("Sulawesi"),
                reg("Toraja", "Tana Toraja"),
                reg("Bali", "Kintamani"),
                reg("Flores", "Bajawa"),
                reg("Papua", "Wamena")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Papua New Guinea",
            aliases = listOf("Papua Noua Guinee", "PNG"),
            regions = listOf(
                reg("Wahgi Valley", "Jikawa"),
                reg("Eastern Highlands", "Goroka"),
                reg("Western Highlands"),
                reg("Simbu", "Chimbu")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Vietnam",
            aliases = listOf("Viet Nam"),
            regions = listOf(
                reg("Da Lat", "Dalat"),
                reg("Dak Lak"),
                reg("Lam Dong"),
                reg("Central Highlands"),
                reg("Cau Dat"),
                reg("Son La")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "India",
            aliases = emptyList(),
            regions = listOf(
                reg("Chikmagalur", "Baba Budan", "Bababudangiri"),
                reg("Coorg", "Kodagu"),
                reg("Malabar"),
                reg("Wayanad"),
                reg("Araku Valley"),
                reg("Nilgiris")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Thailand",
            aliases = listOf("Thailanda"),
            regions = listOf(
                reg("Chiang Mai"),
                reg("Chiang Rai"),
                reg("Doi Chang", "Doi Chaang")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Myanmar",
            aliases = listOf("Burma", "Birmania"),
            regions = listOf(
                reg("Ywangan"),
                reg("Shan State"),
                reg("Mandalay", "Pyin Oo Lwin")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Philippines",
            aliases = listOf("Filipine"),
            regions = listOf(
                reg("Benguet"),
                reg("Sagada"),
                reg("Davao"),
                reg("Mt. Apo", "Mount Apo", "Matutum")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "China",
            aliases = listOf("China (Yunnan)"),
            regions = listOf(
                reg("Yunnan"),
                reg("Pu'er", "Puer"),
                reg("Baoshan"),
                reg("Lincang"),
                reg("Dehong")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "East Timor",
            aliases = listOf("Timor-Leste", "Timor"),
            regions = listOf(
                reg("Ermera"),
                reg("Maubisse"),
                reg("Ainaro")
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "United States",
            aliases = listOf("Hawaii", "USA"),
            regions = listOf(
                reg("Kona"),
                reg("Ka'u", "Kau"),
                reg("Maui"),
                reg("Puna")
            )
        )
    )

    /**
     * Finds country info matching the given name or alias (accent- and case-insensitive).
     */
    fun findCountry(text: String): CoffeeCountryInfo? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        val target = SearchUtils.normalize(trimmed)
        if (target.isBlank()) return null
        return COUNTRIES.firstOrNull { country ->
            SearchUtils.normalize(country.canonicalName) == target ||
                country.aliases.any { SearchUtils.normalize(it) == target }
        }
    }

    private val customRegionsByCountry = ConcurrentHashMap<String, List<String>>()
    private val _customRegionsFlow = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val customRegionsFlow: StateFlow<Map<String, List<String>>> = _customRegionsFlow.asStateFlow()

    fun syncCustomRegions(entities: List<CustomRegionEntity>) {
        val grouped = LinkedHashMap<String, MutableList<String>>()
        val seen = HashSet<String>()
        for (entity in entities) {
            val canonicalCountry = findCountry(entity.countryCanonical)?.canonicalName ?: continue
            val cleanRegion = cleanTitleCasePlace(entity.regionCanonical)
            if (cleanRegion.isBlank()) continue
            // Never duplicate an existing static region or alias
            val existingStatic = COUNTRIES.firstOrNull { it.canonicalName == canonicalCountry }?.regions.orEmpty()
            if (existingStatic.any { r -> r.allNames().any { SearchUtils.normalize(it) == SearchUtils.normalize(cleanRegion) } }) {
                continue
            }
            val dedupKey = "${SearchUtils.normalize(canonicalCountry)}|${SearchUtils.normalize(cleanRegion)}"
            if (seen.add(dedupKey)) {
                grouped.getOrPut(canonicalCountry) { mutableListOf() }.add(cleanRegion)
            }
        }
        customRegionsByCountry.clear()
        grouped.forEach { (k, v) -> customRegionsByCountry[k] = v.toList() }
        _customRegionsFlow.value = grouped.mapValues { it.value.toList() }
    }

    fun clearCustomRegions() {
        customRegionsByCountry.clear()
        _customRegionsFlow.value = emptyMap()
    }

    fun registerCustomRegion(countryName: String, rawRegionName: String): Pair<String, String>? {
        val country = findCountry(countryName) ?: return null
        val cleaned = cleanTitleCasePlace(rawRegionName)
        if (!isValidCustomPlaceName(cleaned)) return null
        val normTarget = SearchUtils.normalize(cleaned)

        // Check static regions & aliases first (accent/case insensitive)
        country.regions.forEach { region ->
            if (region.allNames().any { SearchUtils.normalize(it) == normTarget }) {
                return country.canonicalName to region.canonicalName
            }
        }

        // Check custom regions already registered for this country
        val current = customRegionsByCountry[country.canonicalName].orEmpty()
        current.firstOrNull { SearchUtils.normalize(it) == normTarget }?.let { existing ->
            return country.canonicalName to existing
        }

        val updated = (current + cleaned).distinctBy { SearchUtils.normalize(it) }
        customRegionsByCountry[country.canonicalName] = updated
        _customRegionsFlow.value = customRegionsByCountry.mapValues { it.value.toList() }
        return country.canonicalName to cleaned
    }

    fun cleanTitleCasePlace(raw: String): String {
        val trimmed = raw.trim().replace(Regex("""\s+"""), " ")
        if (trimmed.isBlank()) return ""
        return trimmed.split(" ").joinToString(" ") { word ->
            word.split("-").joinToString("-") { part ->
                val lower = part.lowercase(Locale.ROOT)
                lower.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
            }
        }
    }

    private val BLOCKED_CUSTOM_REGION_WORDS = setOf(
        "region", "regiune", "zone", "zona", "origin", "origine", "origen", "country", "tara",
        "herkunft", "process", "procesare", "processing", "variety", "varietate", "varietal",
        "altitude", "altitudine", "farm", "ferma", "finca", "grower", "producer", "producator",
        "roaster", "prajitor", "roast", "prajire", "notes", "note", "tasting", "arome",
        "coffee", "cafea", "roasters", "roastery", "specialty", "arabica", "robusta", "sca",
        "scor", "score", "washed", "natural", "naturala", "spalata", "honey", "anaerobic",
        "fermented", "espresso", "filter", "filtru", "omni", "moka", "ibrik", "ibric",
        "medium", "light", "dark", "medie", "single", "lot", "micro", "microlot",
        "unknown", "random", "text", "none", "null", "n/a", "other", "explore",
        "cantitate", "neta", "data", "prajirii", "distribuita", "srl", "direct", "org",
        "www", "http", "https", "gram", "grams",
        "aa", "ab", "pb", "shb", "shg", "g1", "g2", "supremo", "excelso", "peaberry",
        "factory", "cooperative", "station"
    )

    fun isValidCustomPlaceName(
        candidate: String,
        roasterHints: List<String> = emptyList()
    ): Boolean {
        val trimmed = candidate.trim().replace(Regex("""\s+"""), " ")
        if (trimmed.length !in 2..40) return false
        // Letters, spaces, hyphens, apostrophes only (no digits or punctuation symbols)
        if (!Regex("""^[\p{L}][\p{L}\s'\-]{0,38}[\p{L}]$""").matches(trimmed)) return false

        val norm = SearchUtils.normalize(trimmed)
        if (norm.length !in 2..40) return false

        // Must not be a known country
        if (findCountry(trimmed) != null) return false

        val words = norm.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 4) return false

        // Reject if any word is a blocked label/process/generic word
        if (words.any { it in BLOCKED_CUSTOM_REGION_WORDS }) return false

        // Reject if matching a known roaster hint
        if (roasterHints.any { hint ->
                val nh = SearchUtils.normalize(hint)
                nh.isNotBlank() && (nh == norm || norm.contains(nh) || nh.contains(norm))
            }) {
            return false
        }

        // Reject common flavor notes / non-place descriptors
        val flavorKeywords = setOf(
            "strawberry", "strawberries", "capsuni", "bergamot", "bergamota", "mango",
            "peach", "piersica", "pineapple", "ananas", "citrus", "citrice", "chocolate",
            "ciocolata", "caramel", "jasmine", "iasomie", "berry", "berries", "fructe",
            "tropical", "tropicale", "blueberry", "afine", "cherry", "cirese", "apple",
            "mar", "vanilla", "vanilie", "hazelnut", "alune", "almond", "migdale",
            "grapefruit", "papaya", "passion", "lemon", "orange", "plum", "prune", "honey"
        )
        if (words.any { it in flavorKeywords }) return false

        return true
    }

    /**
     * Returns canonical region definitions for the given country (static Atlas + synced custom regions).
     */
    fun regionsForCountry(countryName: String): List<CoffeeRegionInfo> {
        val country = findCountry(countryName) ?: return emptyList()
        val customs = customRegionsByCountry[country.canonicalName].orEmpty()
        val existingNorms = country.regions
            .flatMap { it.allNames() }
            .map { SearchUtils.normalize(it) }
            .toSet()
        val customInfos = customs
            .filter { SearchUtils.normalize(it) !in existingNorms }
            .distinctBy { SearchUtils.normalize(it) }
            .map { CoffeeRegionInfo(canonicalName = it, isCustom = true) }
        return country.regions + customInfos
    }

    /**
     * Looks through text to find any mentioned country (case- and accent-insensitive).
     */
    fun matchCountryInText(fullText: String): Pair<CoffeeCountryInfo, String>? {
        val normText = SearchUtils.normalize(fullText)
        for (country in COUNTRIES) {
            val allNames = listOf(country.canonicalName) + country.aliases
            for (name in allNames) {
                val regex = Regex("""(?i)\b${Regex.escape(name)}\b""")
                if (regex.containsMatchIn(fullText)) {
                    return country to name
                }
                val normName = SearchUtils.normalize(name)
                if (normName.isNotBlank() && Regex("""\b${Regex.escape(normName)}\b""").containsMatchIn(normText)) {
                    return country to name
                }
            }
        }
        return null
    }

    /**
     * Looks for a known region in text (case- and accent-insensitive), strictly scoped to [countryScope] when provided.
     * Always returns the CANONICAL region name paired with its country.
     */
    fun matchRegionInText(fullText: String, countryScope: String? = null): Pair<String, CoffeeCountryInfo>? {
        if (!countryScope.isNullOrBlank()) {
            val targetCountry = findCountry(countryScope) ?: return null
            val canonical = resolveCanonicalRegionForCountry(targetCountry.canonicalName, fullText)
            return if (canonical.isNotBlank()) canonical to targetCountry else null
        }

        val normText = SearchUtils.normalize(fullText)
        for (country in COUNTRIES) {
            for (region in country.regions) {
                for (candidate in region.allNames()) {
                    val normCand = SearchUtils.normalize(candidate)
                    if (normCand.length >= 3 && Regex("""\b${Regex.escape(normCand)}\b""").containsMatchIn(normText)) {
                        return region.canonicalName to country
                    }
                }
            }
        }
        return null
    }

    /**
     * Matches [rawRegionText] ONLY against [countryName]'s canonical regions & aliases,
     * accent-insensitively and tolerant of minor OCR errors.
     *
     * Returns the CANONICAL region name, or "" if there is no confident match.
     * Never returns arbitrary raw label text.
     */
    fun resolveCanonicalRegionForCountry(countryName: String, rawRegionText: String): String {
        val country = findCountry(countryName) ?: return ""
        val regions = regionsForCountry(country.canonicalName)
        val raw = rawRegionText.trim()
        if (raw.isBlank()) return ""

        val normFull = SearchUtils.normalize(raw)
        if (normFull.isBlank()) return ""

        // Split into ordered segments (e.g. "Sidama, Aroresa" -> ["sidama", "aroresa"]; "Huila, Pitalito" -> ["huila", "pitalito"])
        val segments = raw.split(Regex("""[,·|/\-\n\r();]+"""))
            .map { SearchUtils.normalize(it) }
            .filter { it.isNotBlank() }

        // Pass 1: Exact / alias segment match (in segment order so primary region wins)
        for (seg in segments) {
            // Check canonical match first in this segment
            for (region in regions) {
                if (SearchUtils.normalize(region.canonicalName) == seg) {
                    return region.canonicalName
                }
            }
            for (region in regions) {
                if (region.aliases.any { SearchUtils.normalize(it) == seg }) {
                    return region.canonicalName
                }
            }
        }

        // Pass 2: Word-boundary match across full normalized string or segments (handles e.g. "Pitalito Region")
        for (seg in segments) {
            for (region in regions) {
                val candCanon = SearchUtils.normalize(region.canonicalName)
                if (candCanon.length >= 3 && Regex("""\b${Regex.escape(candCanon)}\b""").containsMatchIn(seg)) {
                    return region.canonicalName
                }
            }
            for (region in regions) {
                for (alias in region.aliases) {
                    val candAlias = SearchUtils.normalize(alias)
                    if (candAlias.length >= 3 && Regex("""\b${Regex.escape(candAlias)}\b""").containsMatchIn(seg)) {
                        return region.canonicalName
                    }
                }
            }
        }

        // Full-text word-boundary check (in case multi-word text had separators stripped oddly)
        for (region in regions) {
            for (cand in region.allNames()) {
                val normCand = SearchUtils.normalize(cand)
                if (normCand.length >= 3 && Regex("""\b${Regex.escape(normCand)}\b""").containsMatchIn(normFull)) {
                    return region.canonicalName
                }
            }
        }

        // Pass 3: Fuzzy / OCR-typo tolerant match ONLY within this country's regions & aliases
        val wordTokens = buildList {
            addAll(segments)
            val words = normFull.split(Regex("""\s+""")).filter { it.length >= 4 }
            addAll(words)
            for (i in 0 until words.size - 1) {
                add("${words[i]} ${words[i + 1]}")
            }
        }.distinct()

        var bestCanonical = ""
        var bestDist = Int.MAX_VALUE
        var bestIsCanonical = false
        var bestLen = 0
        var ambiguousTie = false

        for (token in wordTokens) {
            if (token.length < 4) continue
            for (region in regions) {
                val names = region.allNames()
                for ((idx, candRaw) in names.withIndex()) {
                    val cand = SearchUtils.normalize(candRaw)
                    if (cand.length < 4) continue
                    val maxAllowed = maxAllowedEditDistance(cand, token)
                    if (maxAllowed <= 0) continue
                    val dist = levenshtein(token, cand)
                    if (dist <= maxAllowed) {
                        val isCanon = (idx == 0)
                        if (dist < bestDist ||
                            (dist == bestDist && isCanon && !bestIsCanonical) ||
                            (dist == bestDist && isCanon == bestIsCanonical && cand.length > bestLen)
                        ) {
                            bestCanonical = region.canonicalName
                            bestDist = dist
                            bestIsCanonical = isCanon
                            bestLen = cand.length
                            ambiguousTie = false
                        } else if (dist == bestDist &&
                            bestCanonical.isNotEmpty() &&
                            region.canonicalName != bestCanonical
                        ) {
                            ambiguousTie = true
                        }
                    }
                }
            }
        }

        return if (!ambiguousTie) bestCanonical else ""
    }

    /**
     * Checks if [rawRegionText] unambiguously matches a canonical region (or alias) of any country in the Atlas.
     */
    fun findCountryAndRegionAcrossAtlas(rawRegionText: String): Pair<CoffeeCountryInfo, String>? {
        val raw = rawRegionText.trim()
        if (raw.isBlank()) return null

        val normFull = SearchUtils.normalize(raw)
        if (normFull.isBlank()) return null

        val segments = raw.split(Regex("""[,·|/\-\n\r();]+"""))
            .map { SearchUtils.normalize(it) }
            .filter { it.isNotBlank() }

        // Exact segment match across Atlas (only accept if unique country matches)
        for (seg in segments) {
            val matches = mutableListOf<Pair<CoffeeCountryInfo, String>>()
            for (country in COUNTRIES) {
                for (region in country.regions) {
                    if (region.allNames().any { SearchUtils.normalize(it) == seg }) {
                        matches.add(country to region.canonicalName)
                        break
                    }
                }
            }
            if (matches.size == 1) return matches[0]
            val distinctCountries = matches.map { it.first.canonicalName }.distinct()
            if (distinctCountries.size == 1 && matches.isNotEmpty()) return matches[0]
        }

        // Word-boundary match across Atlas
        val wbMatches = mutableListOf<Pair<CoffeeCountryInfo, String>>()
        for (country in COUNTRIES) {
            for (region in country.regions) {
                val hit = region.allNames().any { cand ->
                    val nc = SearchUtils.normalize(cand)
                    nc.length >= 4 && Regex("""\b${Regex.escape(nc)}\b""").containsMatchIn(normFull)
                }
                if (hit) {
                    wbMatches.add(country to region.canonicalName)
                    break
                }
            }
        }
        val wbCountries = wbMatches.map { it.first.canonicalName }.distinct()
        if (wbCountries.size == 1 && wbMatches.isNotEmpty()) return wbMatches[0]

        // Fuzzy fallback across Atlas (only if single country matches cleanly with dist <= 1)
        val fuzzyMatches = mutableListOf<Pair<CoffeeCountryInfo, String>>()
        for (country in COUNTRIES) {
            val reg = resolveCanonicalRegionForCountry(country.canonicalName, raw)
            if (reg.isNotBlank()) {
                fuzzyMatches.add(country to reg)
            }
        }
        val fuzzyCountries = fuzzyMatches.map { it.first.canonicalName }.distinct()
        if (fuzzyCountries.size == 1 && fuzzyMatches.isNotEmpty()) return fuzzyMatches[0]

        return null
    }

    /**
     * Validates and resolves a (country, region) pair together so there is NEVER a cross-country contradiction:
     * - Normalizes country using Atlas aliases (returns "" if not recognized as empty or invalid? preserves canonical Atlas country).
     * - Resolves region strictly against the detected country's regions & aliases and stores ONLY the CANONICAL region name.
     * - If the region unambiguously belongs to a DIFFERENT country (e.g. country="Colombia", region="Sidamo"),
     *   fixes the country from the region -> ("Ethiopia", "Sidama") rather than keeping a contradiction.
     * - If there is no confident match for the region, returns "" for region. Never copies arbitrary raw label text.
     */
    fun resolveCountryAndRegion(detectedCountry: String, rawRegionText: String): Pair<String, String> {
        val canonicalCountry = findCountry(detectedCountry)?.canonicalName ?: ""
        val trimmedRegion = rawRegionText.trim()

        if (canonicalCountry.isNotBlank()) {
            if (trimmedRegion.isBlank()) {
                return canonicalCountry to ""
            }
            val matchedInCountry = resolveCanonicalRegionForCountry(canonicalCountry, trimmedRegion)
            if (matchedInCountry.isNotBlank()) {
                return canonicalCountry to matchedInCountry
            }
            // Region did NOT match detectedCountry — check if it unambiguously belongs to another country
            val otherMatch = findCountryAndRegionAcrossAtlas(trimmedRegion)
            if (otherMatch != null && !otherMatch.first.canonicalName.equals(canonicalCountry, ignoreCase = true)) {
                return otherMatch.first.canonicalName to otherMatch.second
            }
            // Unmatched raw text must NOT be copied into region
            return canonicalCountry to ""
        }

        // Country unknown/blank: attempt unambiguous country + canonical region lookup from region text
        if (trimmedRegion.isNotBlank()) {
            val fromAtlas = findCountryAndRegionAcrossAtlas(trimmedRegion)
            if (fromAtlas != null) {
                return fromAtlas.first.canonicalName to fromAtlas.second
            }
        }

        return "" to ""
    }

    private fun maxAllowedEditDistance(canonical: String, candidate: String): Int {
        val len = min(canonical.length, candidate.length)
        return when {
            len < 4 -> 0
            len <= 5 -> if (canonical[0] == candidate[0]) 1 else 0
            len <= 8 -> if (canonical[0] == candidate[0]) 2 else 1
            else -> if (canonical[0] == candidate[0]) 2 else 1
        }
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(
                    min(curr[j] + 1, prev[j + 1] + 1),
                    prev[j] + cost
                )
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
