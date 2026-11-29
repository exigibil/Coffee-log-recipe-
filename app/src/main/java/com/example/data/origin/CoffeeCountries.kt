package com.example.data.origin

import com.example.data.CatalogResourceLoader
import com.example.data.CatalogResourceLoader.mapObjects
import com.example.data.CatalogResourceLoader.toStringList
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

object CoffeeCountries {

    val COUNTRIES: List<CoffeeCountryInfo> by lazy {
        CatalogResourceLoader.loadJsonArray("countries.json").mapObjects { countryObj ->
            CoffeeCountryInfo(
                canonicalName = countryObj.optString("n"),
                aliases = countryObj.optJSONArray("a")?.toStringList().orEmpty(),
                regions = countryObj.getJSONArray("r").mapObjects { regionObj ->
                    CoffeeRegionInfo(
                        canonicalName = regionObj.optString("n"),
                        aliases = regionObj.optJSONArray("a")?.toStringList().orEmpty()
                    )
                }
            )
        }
    }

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
