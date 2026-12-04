package com.example.data.origin

import com.example.data.local.entity.CustomRegionEntity
import com.example.util.SearchUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal object CoffeeOriginCustomRegions {

    private val customRegionsByCountry = ConcurrentHashMap<String, List<String>>()
    private val _customRegionsFlow = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val customRegionsFlow: StateFlow<Map<String, List<String>>> = _customRegionsFlow.asStateFlow()

    fun syncCustomRegions(entities: List<CustomRegionEntity>) {
        val grouped = LinkedHashMap<String, MutableList<String>>()
        val seen = HashSet<String>()
        for (entity in entities) {
            val canonicalCountry = CoffeeCountries.findCountry(entity.countryCanonical)?.canonicalName ?: continue
            val cleanRegion = cleanTitleCasePlace(entity.regionCanonical)
            if (cleanRegion.isBlank()) continue
            val existingStatic = CoffeeCountries.COUNTRIES.firstOrNull { it.canonicalName == canonicalCountry }?.regions.orEmpty()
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

    fun customRegionsFor(canonicalCountry: String): List<String> =
        customRegionsByCountry[canonicalCountry].orEmpty()

    fun registerCustomRegion(countryName: String, rawRegionName: String): Pair<String, String>? {
        val country = CoffeeCountries.findCountry(countryName) ?: return null
        val cleaned = cleanTitleCasePlace(rawRegionName)
        if (!isValidCustomPlaceName(cleaned)) return null
        val normTarget = SearchUtils.normalize(cleaned)

        country.regions.forEach { region ->
            if (region.allNames().any { SearchUtils.normalize(it) == normTarget }) {
                return country.canonicalName to region.canonicalName
            }
        }

        val current = customRegionsByCountry[country.canonicalName].orEmpty()
        current.firstOrNull { SearchUtils.normalize(it) == normTarget }?.let { existing ->
            return country.canonicalName to existing
        }

        val updated = (current + cleaned).distinctBy { SearchUtils.normalize(it) }
        customRegionsByCountry[country.canonicalName] = updated
        _customRegionsFlow.value = customRegionsByCountry.mapValues { it.value.toList() }
        return country.canonicalName to cleaned
    }

    fun unregisterCustomRegion(countryName: String, regionName: String): Pair<String, String>? {
        val country = CoffeeCountries.findCountry(countryName) ?: return null
        val normTarget = SearchUtils.normalize(regionName)
        if (normTarget.isBlank()) return null

        val current = customRegionsByCountry[country.canonicalName].orEmpty()
        val matched = current.firstOrNull { SearchUtils.normalize(it) == normTarget } ?: return null
        val updated = current.filterNot { SearchUtils.normalize(it) == normTarget }
        if (updated.isEmpty()) {
            customRegionsByCountry.remove(country.canonicalName)
        } else {
            customRegionsByCountry[country.canonicalName] = updated
        }
        _customRegionsFlow.value = customRegionsByCountry.mapValues { it.value.toList() }
        return country.canonicalName to matched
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
        if (!Regex("""^[\p{L}][\p{L}\s'\-]{0,38}[\p{L}]$""").matches(trimmed)) return false

        val norm = SearchUtils.normalize(trimmed)
        if (norm.length !in 2..40) return false
        if (CoffeeCountries.findCountry(trimmed) != null) return false

        val words = norm.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 4) return false
        if (words.any { it in BLOCKED_CUSTOM_REGION_WORDS }) return false

        if (roasterHints.any { hint ->
                val nh = SearchUtils.normalize(hint)
                nh.isNotBlank() && (nh == norm || norm.contains(nh) || nh.contains(norm))
            }) {
            return false
        }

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
}
