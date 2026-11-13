package com.example.data.origin

import com.example.util.SearchUtils

data class CoffeeCountryInfo(
    val canonicalName: String,
    val aliases: List<String>,
    val famousRegions: List<String>
)

object CoffeeCountries {

    val COUNTRIES = listOf(
        // Africa
        CoffeeCountryInfo(
            canonicalName = "Ethiopia",
            aliases = listOf("Etiopia", "Aethiopia", "Éthiopie", "Ethiopie", "Äthiopien", "Athiopien", "Etiopía"),
            famousRegions = listOf(
                "Sidamo", "Sidama", "Yirgacheffe", "Guji", "Bensa", "Aroresa",
                "Kochere", "Jimma", "Limu", "Harrar", "Kaffa", "Gedeb", "Uraga",
                "Chire", "Hambela", "Oromia", "Illubabor"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Kenya",
            aliases = listOf("Kenia"),
            famousRegions = listOf(
                "Nyeri", "Kirinyaga", "Kiambu", "Embu", "Murang'a", "Muranga",
                "Machakos", "Meru", "Bungoma", "Nakuru"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Rwanda",
            aliases = listOf("Ruanda", "Ruwanda"),
            famousRegions = listOf(
                "Huye", "Nyamagabe", "Gicumbi", "Rutsiro", "Karongi", "Nyamasheke",
                "Gisenyi", "Kigali", "Cyangugu"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Burundi",
            aliases = emptyList(),
            famousRegions = listOf("Kayanza", "Ngozi", "Muyinga", "Gitega", "Kirundo", "Bubanza")
        ),
        CoffeeCountryInfo(
            canonicalName = "Uganda",
            aliases = listOf("Ouganda"),
            famousRegions = listOf("Mt. Elgon", "Mount Elgon", "Mbale", "Rwenzori", "Nebbi", "Bugisu")
        ),
        CoffeeCountryInfo(
            canonicalName = "Tanzania",
            aliases = listOf("Tanzanie", "Tansania", "Tanzânia"),
            famousRegions = listOf("Kilimanjaro", "Mbeya", "Tarime", "Arusha", "Kagera", "Ruvuma")
        ),
        CoffeeCountryInfo(
            canonicalName = "DR Congo",
            aliases = listOf("Democratic Republic of the Congo", "Congo", "Republica Democrata Congo", "RDC"),
            famousRegions = listOf("Kivu", "North Kivu", "South Kivu", "Ituri")
        ),
        CoffeeCountryInfo(
            canonicalName = "Yemen",
            aliases = listOf("Iemen", "Jemen", "Yémen", "Iémen"),
            famousRegions = listOf("Haraaz", "Bani Mattar", "Bani Ismail", "Mattari", "San'a", "Hirazi")
        ),
        CoffeeCountryInfo(
            canonicalName = "Madagascar",
            aliases = emptyList(),
            famousRegions = listOf("Sambirano", "Vatovavy-Fitovinany")
        ),
        CoffeeCountryInfo(
            canonicalName = "Cameroon",
            aliases = listOf("Camerun"),
            famousRegions = listOf("Boyo", "Bamenda", "Santa")
        ),
        CoffeeCountryInfo(
            canonicalName = "Ivory Coast",
            aliases = listOf("Côte d'Ivoire", "Cote d'Ivoire", "Coasta de Fildes"),
            famousRegions = listOf("Man", "Divo", "Abengourou")
        ),

        // Central America & Caribbean
        CoffeeCountryInfo(
            canonicalName = "Costa Rica",
            aliases = emptyList(),
            famousRegions = listOf(
                "Tarrazu", "Tarrazú", "Zarcero", "Naranjo", "Central Valley", "West Valley", "Brunca",
                "Tres Rios", "Tres Ríos", "Orosi", "Turrialba", "Guanacaste", "Alajuela", "Sabanilla"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Guatemala",
            aliases = listOf("Guatimala"),
            famousRegions = listOf(
                "Antigua", "Huehuetenango", "Coban", "Cobán", "Atitlan", "Atitlán",
                "Fraijanes", "San Marcos", "Acatenango", "Oriente"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Panama",
            aliases = listOf("Panamá"),
            famousRegions = listOf("Boquete", "Volcan", "Volcán", "Renacimiento", "Chiriqui", "Chiriquí")
        ),
        CoffeeCountryInfo(
            canonicalName = "Honduras",
            aliases = emptyList(),
            famousRegions = listOf(
                "Marcala", "Copan", "Copán", "Montecillos", "Comayagua",
                "Agalta", "El Paraiso", "Opalaca"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "El Salvador",
            aliases = listOf("Salvador"),
            famousRegions = listOf(
                "Santa Ana", "Apaneca-Ilamatepec", "Alotepec-Metapan",
                "El Balsamo", "Tecapa-Chinameca", "Cacahuatique"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Nicaragua",
            aliases = emptyList(),
            famousRegions = listOf("Matagalpa", "Jinotega", "Nueva Segovia", "Madriz", "Esteli")
        ),
        CoffeeCountryInfo(
            canonicalName = "Mexico",
            aliases = listOf("Mexic", "México"),
            famousRegions = listOf("Chiapas", "Oaxaca", "Veracruz", "Puebla", "Coatepec", "Pluma Hidalgo")
        ),
        CoffeeCountryInfo(
            canonicalName = "Jamaica",
            aliases = emptyList(),
            famousRegions = listOf("Blue Mountain", "Mavis Bank", "Clydesdale")
        ),
        CoffeeCountryInfo(
            canonicalName = "Dominican Republic",
            aliases = listOf("Republica Dominicana"),
            famousRegions = listOf("Barahona", "Cibao", "Valdesia")
        ),
        CoffeeCountryInfo(
            canonicalName = "Cuba",
            aliases = emptyList(),
            famousRegions = listOf("Sierra Maestra", "Escambray")
        ),

        // South America
        CoffeeCountryInfo(
            canonicalName = "Colombia",
            aliases = listOf("Columbia", "Colombiu", "Columbiu", "Colombie", "Colômbia", "Kolumbien"),
            famousRegions = listOf(
                "Huila", "Pijao", "Antioquia", "Cauca", "Tolima", "Nariño", "Narino",
                "Quindio", "Quindío", "Santander", "Caldas", "Risaralda",
                "Sierra Nevada", "Valle del Cauca", "Cundinamarca", "Boyaca"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Brazil",
            aliases = listOf("Brasil", "Brazilia", "Brasilia", "Brésil", "Bresil", "Brasilien"),
            famousRegions = listOf(
                "Cerrado Mineiro", "Sul de Minas", "Mogiana", "Alta Mogiana",
                "Espirito Santo", "Espírito Santo", "Matas de Minas", "Bahia",
                "Chapada Diamantina", "Parana", "Montanhas do Espirito Santo"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Peru",
            aliases = listOf("Perú"),
            famousRegions = listOf("Cajamarca", "Cusco", "Junin", "San Martin", "Villa Rica", "Chanchamayo", "Puno")
        ),
        CoffeeCountryInfo(
            canonicalName = "Bolivia",
            aliases = emptyList(),
            famousRegions = listOf("Caranavi", "Yungas", "La Paz")
        ),
        CoffeeCountryInfo(
            canonicalName = "Ecuador",
            aliases = emptyList(),
            famousRegions = listOf("Loja", "Pichincha", "Galapagos", "Zamora Chinchipe", "Manabi")
        ),

        // Asia & Oceania
        CoffeeCountryInfo(
            canonicalName = "Indonesia",
            aliases = emptyList(),
            famousRegions = listOf(
                "Sumatra", "Aceh", "Gayo", "Mandheling", "Java", "Sulawesi",
                "Toraja", "Bali", "Flores", "Papua", "Lintong", "Kintamani"
            )
        ),
        CoffeeCountryInfo(
            canonicalName = "Papua New Guinea",
            aliases = listOf("Papua Noua Guinee", "PNG"),
            famousRegions = listOf("Wahgi Valley", "Eastern Highlands", "Western Highlands", "Simbu", "Goroka")
        ),
        CoffeeCountryInfo(
            canonicalName = "Vietnam",
            aliases = listOf("Viet Nam"),
            famousRegions = listOf("Da Lat", "Dak Lak", "Lam Dong", "Central Highlands", "Cau Dat")
        ),
        CoffeeCountryInfo(
            canonicalName = "India",
            aliases = emptyList(),
            famousRegions = listOf("Chikmagalur", "Coorg", "Kodagu", "Baba Budan", "Malabar", "Wayanad", "Araku Valley")
        ),
        CoffeeCountryInfo(
            canonicalName = "Thailand",
            aliases = listOf("Thailanda"),
            famousRegions = listOf("Chiang Mai", "Chiang Rai", "Doi Chang", "Doi Chaang")
        ),
        CoffeeCountryInfo(
            canonicalName = "Myanmar",
            aliases = listOf("Burma", "Birmania"),
            famousRegions = listOf("Ywangan", "Shan State", "Mandalay")
        ),
        CoffeeCountryInfo(
            canonicalName = "Philippines",
            aliases = listOf("Filipine"),
            famousRegions = listOf("Benguet", "Sagada", "Davao", "Matutum")
        ),
        CoffeeCountryInfo(
            canonicalName = "China",
            aliases = listOf("China (Yunnan)"),
            famousRegions = listOf("Yunnan", "Pu'er", "Baoshan", "Lincang")
        ),
        CoffeeCountryInfo(
            canonicalName = "East Timor",
            aliases = listOf("Timor-Leste", "Timor"),
            famousRegions = listOf("Ermera", "Maubisse", "Ainaro")
        ),
        CoffeeCountryInfo(
            canonicalName = "United States",
            aliases = listOf("Hawaii", "USA"),
            famousRegions = listOf("Kona", "Ka'u", "Maui")
        )
    )

    /**
     * Finds country info matching the given name or alias.
     */
    fun findCountry(text: String): CoffeeCountryInfo? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        return COUNTRIES.firstOrNull { country ->
            SearchUtils.normalize(country.canonicalName) == SearchUtils.normalize(trimmed) ||
            country.aliases.any { SearchUtils.normalize(it) == SearchUtils.normalize(trimmed) }
        }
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
     * Looks for a known region in text (case- and accent-insensitive), optionally scoped to a given country.
     */
    fun matchRegionInText(fullText: String, countryScope: String? = null): Pair<String, CoffeeCountryInfo>? {
        val normText = SearchUtils.normalize(fullText)
        if (!countryScope.isNullOrBlank()) {
            val targetCountry = findCountry(countryScope)
            if (targetCountry != null) {
                for (region in targetCountry.famousRegions) {
                    val regex = Regex("""(?i)\b${Regex.escape(region)}\b""")
                    if (regex.containsMatchIn(fullText)) {
                        return region to targetCountry
                    }
                    val normRegion = SearchUtils.normalize(region)
                    if (normRegion.isNotBlank() && Regex("""\b${Regex.escape(normRegion)}\b""").containsMatchIn(normText)) {
                        return region to targetCountry
                    }
                }
            }
        }
        for (country in COUNTRIES) {
            for (region in country.famousRegions) {
                val regex = Regex("""(?i)\b${Regex.escape(region)}\b""")
                if (regex.containsMatchIn(fullText)) {
                    return region to country
                }
                val normRegion = SearchUtils.normalize(region)
                if (normRegion.isNotBlank() && Regex("""\b${Regex.escape(normRegion)}\b""").containsMatchIn(normText)) {
                    return region to country
                }
            }
        }
        return null
    }
}
