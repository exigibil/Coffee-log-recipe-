package com.example.data.variety

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CoffeeVarietyManager {

    val STANDARD_VARIETIES: List<String> = listOf(
        "Abyssinia AB1–AB7",
        "Anacafe 14",
        "Andungsari",
        "Aramosa",
        "Arusha",
        "Ateng",
        "Batian",
        "Bergendal",
        "Blawan Pasumah",
        "Blue Mountain",
        "Bonifieur",
        "Borbor",
        "Bourbon",
        "Castillo",
        "Catimor",
        "Catuai",
        "Caturra",
        "Centroamericano (H1)",
        "Chiroso",
        "Colombia",
        "Cuscatleco",
        "Djember",
        "Eugenioides",
        "Excelsa",
        "Gayo Dua",
        "Gayo Satu",
        "Geisha (Gesha)",
        "Heirloom",
        "Hibrido de Timor (Tim Tim)",
        "IAPAR 59",
        "IHCAFE 90",
        "Jackson",
        "Java",
        "K7",
        "Kartika",
        "Kent",
        "Komasti",
        "Kona",
        "Kopyol",
        "Laurina",
        "Lempira",
        "Liberica",
        "Limani",
        "Longberry",
        "Maracaturra",
        "Maragogype",
        "Marsellesa",
        "Mibirizi",
        "Milenio",
        "Moka (Mocha)",
        "Mundo Novo",
        "Nyasaland",
        "Obatã",
        "Onan Ganjang",
        "Orange Bourbon",
        "P88",
        "Pacamara",
        "Pacas",
        "Pache",
        "Pache Colis",
        "Parainema",
        "Pink Bourbon",
        "Purpuracea",
        "Rambung",
        "Rasuna / Lasuna",
        "Red Bourbon",
        "Robusta (C. canephora)",
        "Ruiru 11",
        "Rume Sudan",
        "S795",
        "San Isidro",
        "Sarchimor",
        "Sidikalang",
        "Sidra",
        "Sigarar Utang",
        "SL28",
        "SL34",
        "Starmaya",
        "T5296",
        "Tabi",
        "Tekisic",
        "Tupi",
        "Typica",
        "Typica Mejorado",
        "USDA 762",
        "Villa Sarchi",
        "Wush Wush",
        "Yellow Bourbon"
    )

    private const val PREFS_NAME = "coffee_variety_prefs"
    private const val KEY_CUSTOM_VARIETIES = "custom_varieties_list"

    private val _allVarietiesFlow = MutableStateFlow<List<String>>(STANDARD_VARIETIES)
    val allVarietiesFlow: StateFlow<List<String>> = _allVarietiesFlow.asStateFlow()

    @Volatile
    private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        try {
            val custom = getStoredCustomVarieties(context)
            updateCombinedFlow(custom)
        } catch (_: Throwable) {
        }
    }

    private fun getStoredCustomVarieties(context: Context): List<String> {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val set = prefs.getStringSet(KEY_CUSTOM_VARIETIES, emptySet()) ?: emptySet()
            set.toList().sorted()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun getAllVarieties(context: Context? = null): List<String> {
        if (context != null && !initialized) {
            init(context)
        }
        return _allVarietiesFlow.value
    }

    fun addCustomVariety(context: Context, newVariety: String): String {
        val trimmed = newVariety.trim()
        if (trimmed.isBlank()) return ""

        val matchedStandard = STANDARD_VARIETIES.find { it.equals(trimmed, ignoreCase = true) }
        val canonicalName = matchedStandard ?: trimmed

        if (STANDARD_VARIETIES.none { it.equals(canonicalName, ignoreCase = true) }) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val current = prefs.getStringSet(KEY_CUSTOM_VARIETIES, emptySet())?.toMutableSet() ?: mutableSetOf()
            if (current.none { it.equals(canonicalName, ignoreCase = true) }) {
                current.add(canonicalName)
                prefs.edit().putStringSet(KEY_CUSTOM_VARIETIES, current).apply()
                updateCombinedFlow(current.toList())
            }
        }
        return canonicalName
    }

    private fun updateCombinedFlow(custom: List<String>) {
        val combined = (STANDARD_VARIETIES + custom)
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        _allVarietiesFlow.value = combined
    }

    private val ALIAS_MAP = mapOf(
        "gesha" to "Geisha (Gesha)",
        "geisha" to "Geisha (Gesha)",
        "green tip geisha" to "Geisha (Gesha)",
        "moka" to "Moka (Mocha)",
        "mocha" to "Moka (Mocha)",
        "centroamericano" to "Centroamericano (H1)",
        "h1" to "Centroamericano (H1)",
        "obata" to "Obatã",
        "red pacamara" to "Pacamara",
        "red bourbon" to "Bourbon",
        "yellow bourbon" to "Bourbon",
        "pink bourbon" to "Pink Bourbon",
        "ruiru11" to "Ruiru 11",
        "ruiru 11" to "Ruiru 11",
        "sl-28" to "SL28",
        "sl 28" to "SL28",
        "sl28" to "SL28",
        "sl-34" to "SL34",
        "sl 34" to "SL34",
        "sl34" to "SL34",
        "s 795" to "S795",
        "s-795" to "S795",
        "s795" to "S795",
        "wushwush" to "Wush Wush",
        "wush wush" to "Wush Wush",
        "sigararutang" to "Sigarar Utang",
        "sigarar utang" to "Sigarar Utang",
        "mundo novo" to "Mundo Novo",
        "mundonovo" to "Mundo Novo",
        "maragogipe" to "Maragogype",
        "heirloom varieties" to "Heirloom",
        "ethiopian heirloom" to "Heirloom",
        "nyasaland" to "Nyasaland",
        "nyasaland bugisu" to "Nyasaland",
        "bugisu local" to "Nyasaland"
    )

    fun standardizeVariety(raw: String, context: Context? = null): String {
        if (raw.isBlank() || raw.trim() == "—" || raw.trim() == "-") return ""

        val tokens = raw.split(Regex("[,&+/]"))
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "—" && it != "-" }

        val resultVarieties = mutableListOf<String>()

        for (token in tokens) {
            val lower = token.lowercase()
            val alias = ALIAS_MAP[lower]
            if (alias != null) {
                if (!resultVarieties.contains(alias)) resultVarieties.add(alias)
            } else {
                val std = STANDARD_VARIETIES.find { it.equals(token, ignoreCase = true) }
                if (std != null) {
                    if (!resultVarieties.contains(std)) resultVarieties.add(std)
                } else {
                    if (lower.contains(" and ")) {
                        val subTokens = token.split(Regex("""\band\b""", RegexOption.IGNORE_CASE))
                        for (sub in subTokens) {
                            val subStd = standardizeVariety(sub, context)
                            if (subStd.isNotBlank()) {
                                subStd.split(",").map { it.trim() }.forEach {
                                    if (!resultVarieties.contains(it)) resultVarieties.add(it)
                                }
                            }
                        }
                    } else {
                        val formattedCustom = token.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                        if (!resultVarieties.contains(formattedCustom)) {
                            resultVarieties.add(formattedCustom)
                            if (context != null) {
                                addCustomVariety(context, formattedCustom)
                            }
                        }
                    }
                }
            }
        }

        return resultVarieties.joinToString(", ")
    }

    data class VarietyMatch(val variety: String, val index: Int)

    fun scanAndExtractVarieties(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val lowerText = text.lowercase()

        val sortedCandidates = (STANDARD_VARIETIES + _allVarietiesFlow.value)
            .distinct()
            .sortedByDescending { it.length }

        val matches = mutableListOf<VarietyMatch>()

        for (v in sortedCandidates) {
            val key = when (v) {
                "Geisha (Gesha)" -> "geisha|gesha"
                "Moka (Mocha)" -> "moka|mocha"
                "Centroamericano (H1)" -> "centroamericano|\\bh1\\b"
                else -> Regex.escape(v.lowercase())
            }
            val regex = Regex("""(?i)\b($key)\b""")
            val match = regex.find(lowerText)
            if (match != null) {
                matches.add(VarietyMatch(v, match.range.first))
            }
        }
        return matches.sortedBy { it.index }.map { it.variety }.distinct()
    }

    fun scanAndExtractVarietiesText(text: String): String {
        return scanAndExtractVarieties(text).joinToString(", ")
    }
}
