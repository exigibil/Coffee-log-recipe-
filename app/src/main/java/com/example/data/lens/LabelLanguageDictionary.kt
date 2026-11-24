package com.example.data.lens

import com.example.data.origin.CoffeeCountries
import com.example.util.SearchUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class CanonicalField {
    NAME,
    ROASTER,
    ORIGIN,
    COUNTRY,
    REGION,
    ALTITUDE,
    PRODUCER,
    FARM,
    PROCESS,
    VARIETY,
    NOTES,
    ROAST_PROFILE,
    ROAST_LEVEL,
    ROAST_DATE,
    DOSE,
    YIELD,
    TIME,
    GRIND,
    WATER_TEMP,
    RECIPE
}

data class OcrLineBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val angle: Float = 0f
) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class OcrScanPage(
    val text: String,
    val lines: List<OcrLineBox> = emptyList(),
    val barcodeUrl: String = "",
    val width: Int = 0,
    val height: Int = 0
)

data class LanguagePack(
    val code: String,
    val name: String,
    val headers: Map<CanonicalField, List<String>>,
    val processTranslations: Map<String, String> = emptyMap(),
    val roastTranslations: Map<String, String> = emptyMap(),
    val flavorTranslations: Map<String, String> = emptyMap(),
    val varietyTranslations: Map<String, String> = emptyMap(),
    val recipeUnits: Map<String, String> = emptyMap()
)

/**
 * Data-driven multi-language coffee bag label dictionary supporting EN, RO, IT, ES, FR, DE, PT.
 * Add support for another language simply by appending one [LanguagePack] entry to [LANGUAGE_PACKS].
 */
object LabelLanguageDictionary {

    val LANGUAGE_PACKS: List<LanguagePack> = listOf(
        LanguagePack(
            code = "en",
            name = "English",
            headers = mapOf(
                CanonicalField.NAME to listOf("coffee name", "coffee", "lot", "lot name", "name"),
                CanonicalField.ROASTER to listOf("roaster", "roastery", "roasted by"),
                CanonicalField.ORIGIN to listOf("origin", "origins", "country of origin"),
                CanonicalField.COUNTRY to listOf("country"),
                CanonicalField.REGION to listOf("region", "zone", "area", "microregion", "subregion", "district", "county"),
                CanonicalField.ALTITUDE to listOf("altitude", "elevation", "masl", "grown at"),
                CanonicalField.PRODUCER to listOf("grower", "growers", "producer", "producers", "farmer", "farmers", "smallholder", "cooperative", "washing station", "mill"),
                CanonicalField.FARM to listOf("farm", "estate", "station"),
                CanonicalField.PROCESS to listOf("process", "processing", "processing method", "method", "fermentation"),
                CanonicalField.VARIETY to listOf("variety", "varieties", "varietal", "varietals", "cultivar", "cultivars"),
                CanonicalField.NOTES to listOf("notes", "note", "tasting notes", "flavor notes", "flavour notes", "taste", "aroma", "flavors", "flavours", "sensory", "cup profile"),
                CanonicalField.ROAST_PROFILE to listOf("roast", "roasting", "roast profile", "roasting profile", "brew method", "preparation", "brew style"),
                CanonicalField.ROAST_LEVEL to listOf("roast level", "roast degree", "roasting level"),
                CanonicalField.ROAST_DATE to listOf("roast date", "roasted on", "roasted date", "roasting date"),
                CanonicalField.DOSE to listOf("dose", "in", "coffee in", "weight in"),
                CanonicalField.YIELD to listOf("yield", "out", "beverage weight", "liquid", "output"),
                CanonicalField.TIME to listOf("time", "brew time", "extraction time", "seconds"),
                CanonicalField.GRIND to listOf("grind", "grind setting", "grinder setting", "click", "clicks"),
                CanonicalField.WATER_TEMP to listOf("water temp", "water temperature", "temp", "temperature"),
                CanonicalField.RECIPE to listOf("recipe", "brew recipe", "espresso recipe", "extraction")
            ),
            processTranslations = mapOf(
                "washed" to "Washed",
                "fully washed" to "Fully Washed",
                "double washed" to "Double Washed",
                "triple washed" to "Triple Washed",
                "natural" to "Natural",
                "super natural" to "Super Natural",
                "dry" to "Natural",
                "sun dried" to "Natural",
                "honey" to "Honey",
                "white honey" to "White Honey",
                "yellow honey" to "Yellow Honey",
                "red honey" to "Red Honey",
                "black honey" to "Black Honey",
                "anaerobic" to "Anaerobic",
                "natural anaerobic" to "Natural Anaerobic",
                "anaerobic natural" to "Anaerobic Natural",
                "washed anaerobic" to "Washed Anaerobic",
                "anaerobic washed" to "Anaerobic Washed",
                "honey anaerobic" to "Honey Anaerobic",
                "anaerobic honey" to "Anaerobic Honey",
                "thermal shock" to "Thermal Shock",
                "thermal fermentation" to "Thermal Fermentation",
                "extended fermentation" to "Extended Fermentation",
                "double fermentation" to "Double Fermentation",
                "lactic fermentation" to "Lactic Fermentation",
                "koji fermentation" to "Koji Fermentation",
                "cold fermentation" to "Cold Fermentation",
                "carbonic maceration" to "Carbonic Maceration",
                "natural maceration" to "Natural Maceration",
                "pulped natural" to "Pulped Natural",
                "semi-washed" to "Semi-Washed",
                "semi washed" to "Semi-Washed",
                "wet-hulled" to "Wet-Hulled",
                "wet hulled" to "Wet-Hulled",
                "giling basah" to "Wet-Hulled",
                "swiss water" to "Swiss Water",
                "sugar cane" to "Sugar Cane",
                "ea decaf" to "EA Decaf",
                "co2 decaf" to "CO2 Decaf",
                "monsooned" to "Monsooned",
                "experimental" to "Experimental",
                "decaf" to "Decaf"
            ),
            roastTranslations = mapOf(
                "espresso" to "Espresso",
                "filter" to "Filter",
                "moka" to "Moka pot",
                "moka pot" to "Moka pot",
                "mokapot" to "Moka pot",
                "ibrik" to "Ibrik",
                "ibric" to "Ibrik",
                "cezve" to "Ibrik",
                "turkish" to "Ibrik",
                "turkish coffee" to "Ibrik",
                "omni" to "Omni",
                "omni roast" to "Omni",
                "omniroast" to "Omni"
            ),
            varietyTranslations = mapOf(
                "heirloom" to "Heirloom",
                "ethiopian heirloom" to "Heirloom",
                "mixed heirloom" to "Heirloom",
                "wild heirloom" to "Heirloom",
                "landrace" to "Heirloom"
            )
        ),
        LanguagePack(
            code = "ro",
            name = "Romanian",
            headers = mapOf(
                CanonicalField.NAME to listOf("nume cafea", "cafea", "lot"),
                CanonicalField.ROASTER to listOf("prajitorie", "prajitor", "prajit de"),
                CanonicalField.ORIGIN to listOf("origine", "tara de origine", "origini"),
                CanonicalField.COUNTRY to listOf("tara"),
                CanonicalField.REGION to listOf("regiune", "zona", "microregiune"),
                CanonicalField.ALTITUDE to listOf("altitudine", "inaltime", "cultivare"),
                CanonicalField.PRODUCER to listOf("cultivator", "cultivatori", "producator", "producatori", "fermier", "statie de spalare"),
                CanonicalField.FARM to listOf("ferma"),
                CanonicalField.PROCESS to listOf("procesare", "proces", "metoda de procesare", "fermentare"),
                CanonicalField.VARIETY to listOf("varietate", "varietati", "soi"),
                CanonicalField.NOTES to listOf("note", "note de degustare", "arome", "gust", "profil aromatic"),
                CanonicalField.ROAST_PROFILE to listOf("profil prajire", "profil de prajire", "metoda de preparare", "mod de preparare", "mod preparare", "preparare", "metoda preparare", "metoda", "prajire"),
                CanonicalField.ROAST_LEVEL to listOf("grad de prajire", "tip de prajire", "nivel de prajire"),
                CanonicalField.ROAST_DATE to listOf("data prajirii", "data de prajire", "prajita la", "prajit la"),
                CanonicalField.DOSE to listOf("doza"),
                CanonicalField.YIELD to listOf("cantitate", "lichid", "rezultat", "extractie lichida"),
                CanonicalField.TIME to listOf("timp", "durata", "secunde"),
                CanonicalField.GRIND to listOf("macinatura", "macinare", "grad de macinare"),
                CanonicalField.WATER_TEMP to listOf("temperatura", "temperatura apei"),
                CanonicalField.RECIPE to listOf("reteta", "retete", "extractie")
            ),
            processTranslations = mapOf(
                "spalata" to "Washed",
                "spalat" to "Washed",
                "dublu spalat" to "Double Washed",
                "dublu spalata" to "Double Washed",
                "naturala" to "Natural",
                "miere" to "Honey",
                "miere alba" to "White Honey",
                "miere galbena" to "Yellow Honey",
                "miere rosie" to "Red Honey",
                "miere neagra" to "Black Honey",
                "anaeroba" to "Anaerobic",
                "anaerobica" to "Anaerobic",
                "fermentatie termica" to "Thermal Fermentation",
                "soc termic" to "Thermal Shock",
                "macerare carbonica" to "Carbonic Maceration",
                "decofeinizata" to "Decaf"
            ),
            roastTranslations = mapOf(
                "filtru" to "Filter",
                "espresso" to "Espresso",
                "moka" to "Moka pot",
                "moka pot" to "Moka pot",
                "ibric" to "Ibrik",
                "ibrik" to "Ibrik",
                "cafea la ibric" to "Ibrik",
                "omni" to "Omni"
            ),
            flavorTranslations = mapOf(
                "papaya" to "papaya",
                "fructul pasiunii" to "passion fruit",
                "grapefruit" to "grapefruit",
                "grepfrut" to "grapefruit",
                "pomelo" to "pomelo",
                "mango" to "mango",
                "ananas" to "pineapple",
                "afine" to "blueberry",
                "zmeura" to "raspberry",
                "capsuni" to "strawberry",
                "cirese" to "cherry",
                "visine" to "sour cherry",
                "piersica" to "peach",
                "piersici" to "peach",
                "caisa" to "apricot",
                "caise" to "apricot",
                "nectarina" to "nectarine",
                "pruna" to "plum",
                "prune" to "plum",
                "mar" to "apple",
                "mere" to "apple",
                "mar verde" to "green apple",
                "mar rosu" to "red apple",
                "para" to "pear",
                "pere" to "pear",
                "portocala" to "orange",
                "portocale" to "orange",
                "portocala rosie" to "blood orange",
                "lamaie" to "lemon",
                "lime" to "lime",
                "citrice" to "citrus",
                "mandarina" to "mandarin",
                "mandarine" to "mandarin",
                "bergamota" to "bergamot",
                "struguri" to "grape",
                "pepene" to "melon",
                "coacaze" to "blackcurrant",
                "smochine" to "fig",
                "curmale" to "date",
                "rodie" to "pomegranate",
                "cocos" to "coconut",
                "merisoare" to "cranberry",
                "fructe tropicale" to "tropical fruit",
                "fructe de padure" to "berries",
                "caramel" to "caramel",
                "zahar brun" to "brown sugar",
                "melasa" to "molasses",
                "miere" to "honey",
                "ciocolata" to "chocolate",
                "ciocolata cu lapte" to "milk chocolate",
                "ciocolata neagra" to "dark chocolate",
                "cacao" to "cacao",
                "vanilie" to "vanilla",
                "sirop" to "syrup",
                "iasomie" to "jasmine",
                "florale" to "floral",
                "flori" to "flowers",
                "flori albe" to "white flowers",
                "flori de portocal" to "orange blossom",
                "lavanda" to "lavender",
                "levantica" to "lavender",
                "trandafir" to "rose",
                "musetel" to "chamomile",
                "hibiscus" to "hibiscus",
                "violete" to "violet",
                "ceai" to "tea",
                "ceai negru" to "black tea",
                "ceai verde" to "green tea",
                "menta" to "mint",
                "busuioc" to "basil",
                "rozmarin" to "rosemary",
                "cimbru" to "thyme",
                "tutun" to "tobacco",
                "cardamom" to "cardamom",
                "scortisoara" to "cinnamon",
                "cuisoare" to "clove",
                "nucsoara" to "nutmeg",
                "anason" to "anise",
                "ghimbir" to "ginger",
                "migdale" to "almond",
                "alune" to "hazelnut",
                "nuci" to "walnut",
                "fistic" to "pistachio"
            ),
            varietyTranslations = mapOf(
                "varietati native" to "Heirloom",
                "varietati locale" to "Heirloom",
                "soiuri locale" to "Heirloom"
            ),
            recipeUnits = mapOf(
                "secunde" to "sec"
            )
        ),
        LanguagePack(
            code = "it",
            name = "Italian",
            headers = mapOf(
                CanonicalField.NAME to listOf("nome caffe", "caffe", "lotto"),
                CanonicalField.ROASTER to listOf("torrefazione", "tostatore"),
                CanonicalField.ORIGIN to listOf("origine", "paese di origine", "paese d'origine"),
                CanonicalField.COUNTRY to listOf("paese"),
                CanonicalField.REGION to listOf("regione", "zona", "area"),
                CanonicalField.ALTITUDE to listOf("altitudine", "altezza", "quota"),
                CanonicalField.PRODUCER to listOf("produttore", "produttori", "coltivatore", "coltivatori", "cooperativa"),
                CanonicalField.FARM to listOf("fattoria", "piantagione", "tenuta"),
                CanonicalField.PROCESS to listOf("lavorazione", "processo", "metodo di lavorazione", "trattamento"),
                CanonicalField.VARIETY to listOf("varieta", "varietal", "cultivar"),
                CanonicalField.NOTES to listOf("note", "note di degustazione", "aromi", "sapori", "gusto", "profilo aromatico"),
                CanonicalField.ROAST_PROFILE to listOf("tostatura", "profilo di tostatura", "preparazione", "metodo di preparazione"),
                CanonicalField.ROAST_LEVEL to listOf("grado di tostatura", "livello di tostatura"),
                CanonicalField.ROAST_DATE to listOf("data di tostatura", "tostato il"),
                CanonicalField.DOSE to listOf("dose", "dosi"),
                CanonicalField.YIELD to listOf("resa", "estratto", "bevanda"),
                CanonicalField.TIME to listOf("tempo", "durata", "secondi"),
                CanonicalField.GRIND to listOf("macinatura", "macinazione"),
                CanonicalField.WATER_TEMP to listOf("temperatura", "temperatura acqua"),
                CanonicalField.RECIPE to listOf("ricetta", "estrazione")
            ),
            processTranslations = mapOf(
                "lavato" to "Washed",
                "lavata" to "Washed",
                "doppio lavaggio" to "Double Washed",
                "naturale" to "Natural",
                "miele" to "Honey",
                "anaerobico" to "Anaerobic",
                "anaerobica" to "Anaerobic",
                "macerazione carbonica" to "Carbonic Maceration",
                "decaffeinato" to "Decaf"
            ),
            roastTranslations = mapOf(
                "filtro" to "Filter",
                "moka" to "Moka pot",
                "caffettiera moka" to "Moka pot",
                "ibrik" to "Ibrik",
                "espresso" to "Espresso"
            ),
            flavorTranslations = mapOf(
                "frutto della passione" to "passion fruit",
                "pompelmo" to "grapefruit",
                "ananas" to "pineapple",
                "mirtilli" to "blueberry",
                "mirtillo" to "blueberry",
                "lampone" to "raspberry",
                "lamponi" to "raspberry",
                "fragola" to "strawberry",
                "fragole" to "strawberry",
                "ciliegia" to "cherry",
                "pesca" to "peach",
                "albicocca" to "apricot",
                "mela" to "apple",
                "pera" to "pear",
                "arancia" to "orange",
                "limone" to "lemon",
                "agrumi" to "citrus",
                "mandarino" to "mandarin",
                "bergamotto" to "bergamot",
                "melograno" to "pomegranate",
                "cioccolato" to "chocolate",
                "cioccolato al latte" to "milk chocolate",
                "cioccolato fondente" to "dark chocolate",
                "caramello" to "caramel",
                "miele" to "honey",
                "vaniglia" to "vanilla",
                "gelsomino" to "jasmine",
                "floreale" to "floral",
                "mandorla" to "almond",
                "mandorle" to "almond",
                "nocciola" to "hazelnut",
                "cannella" to "cinnamon"
            )
        ),
        LanguagePack(
            code = "es",
            name = "Spanish",
            headers = mapOf(
                CanonicalField.NAME to listOf("nombre del cafe", "cafe", "lote"),
                CanonicalField.ROASTER to listOf("tostador", "tostadores", "tostaduria"),
                CanonicalField.ORIGIN to listOf("origen", "pais de origen"),
                CanonicalField.COUNTRY to listOf("pais"),
                CanonicalField.REGION to listOf("region", "zona", "departamento"),
                CanonicalField.ALTITUDE to listOf("altitud", "altura", "msnm"),
                CanonicalField.PRODUCER to listOf("productor", "productores", "cultivador", "agricultores", "beneficio"),
                CanonicalField.FARM to listOf("finca", "hacienda", "estacion"),
                CanonicalField.PROCESS to listOf("proceso", "procesamiento", "beneficio"),
                CanonicalField.VARIETY to listOf("variedad", "variedades", "varietal"),
                CanonicalField.NOTES to listOf("notas", "notas de cata", "sabores", "perfil de sabor", "aromas"),
                CanonicalField.ROAST_PROFILE to listOf("tueste", "perfil de tueste", "preparacion", "metodo de preparacion"),
                CanonicalField.ROAST_LEVEL to listOf("nivel de tueste", "grado de tueste"),
                CanonicalField.ROAST_DATE to listOf("fecha de tueste", "tostado el"),
                CanonicalField.DOSE to listOf("dosis"),
                CanonicalField.YIELD to listOf("rendimiento", "bebida", "salida"),
                CanonicalField.TIME to listOf("tiempo", "duracion", "segundos"),
                CanonicalField.GRIND to listOf("molienda", "molido"),
                CanonicalField.WATER_TEMP to listOf("temperatura", "temperatura del agua"),
                CanonicalField.RECIPE to listOf("receta", "extraccion")
            ),
            processTranslations = mapOf(
                "lavado" to "Washed",
                "lavada" to "Washed",
                "doble lavado" to "Double Washed",
                "natural" to "Natural",
                "miel" to "Honey",
                "anaerobico" to "Anaerobic",
                "anaerobica" to "Anaerobic",
                "fermentacion termica" to "Thermal Fermentation",
                "choque termico" to "Thermal Shock",
                "maceracion carbonica" to "Carbonic Maceration",
                "descafeinado" to "Decaf"
            ),
            roastTranslations = mapOf(
                "filtro" to "Filter",
                "moka" to "Moka pot",
                "cafetera italiana" to "Moka pot",
                "ibrik" to "Ibrik",
                "espresso" to "Espresso"
            ),
            flavorTranslations = mapOf(
                "maracuya" to "passion fruit",
                "pomelo" to "grapefruit",
                "toronja" to "grapefruit",
                "pina" to "pineapple",
                "arandano" to "blueberry",
                "arandanos" to "blueberry",
                "frambuesa" to "raspberry",
                "fresa" to "strawberry",
                "fresas" to "strawberry",
                "cereza" to "cherry",
                "durazno" to "peach",
                "melocoton" to "peach",
                "albaricoque" to "apricot",
                "manzana" to "apple",
                "pera" to "pear",
                "naranja" to "orange",
                "limon" to "lemon",
                "citricos" to "citrus",
                "mandarina" to "mandarin",
                "granada" to "pomegranate",
                "chocolate" to "chocolate",
                "caramelo" to "caramel",
                "panela" to "panela",
                "miel" to "honey",
                "vainilla" to "vanilla",
                "jazmin" to "jasmine",
                "floral" to "floral",
                "almendra" to "almond",
                "avellana" to "hazelnut",
                "canela" to "cinnamon"
            ),
            varietyTranslations = mapOf(
                "variedades nativas" to "Heirloom",
                "etipe nativo" to "Heirloom"
            )
        ),
        LanguagePack(
            code = "fr",
            name = "French",
            headers = mapOf(
                CanonicalField.NAME to listOf("nom du cafe", "cafe", "lot"),
                CanonicalField.ROASTER to listOf("torrefacteur", "torrefaction"),
                CanonicalField.ORIGIN to listOf("origine", "pays d'origine", "pays d origine"),
                CanonicalField.COUNTRY to listOf("pays"),
                CanonicalField.REGION to listOf("region", "zone", "terroir"),
                CanonicalField.ALTITUDE to listOf("altitude", "hauteur"),
                CanonicalField.PRODUCER to listOf("producteur", "producteurs", "cultivateur", "cooperative", "station de lavage"),
                CanonicalField.FARM to listOf("ferme", "domaine"),
                CanonicalField.PROCESS to listOf("traitement", "procede", "methode", "fermentation"),
                CanonicalField.VARIETY to listOf("variete", "varietes", "varietal"),
                CanonicalField.NOTES to listOf("notes", "notes de degustation", "saveurs", "aromes", "profil aromatique"),
                CanonicalField.ROAST_PROFILE to listOf("torrefaction", "profil de torrefaction", "preparation", "methode de preparation"),
                CanonicalField.ROAST_LEVEL to listOf("niveau de torrefaction", "degre de torrefaction"),
                CanonicalField.ROAST_DATE to listOf("date de torrefaction", "torrefie le"),
                CanonicalField.DOSE to listOf("dose"),
                CanonicalField.YIELD to listOf("rendement", "sortie", "boisson"),
                CanonicalField.TIME to listOf("temps", "duree", "secondes"),
                CanonicalField.GRIND to listOf("mouture", "reglage moulin"),
                CanonicalField.WATER_TEMP to listOf("temperature", "temperature eau"),
                CanonicalField.RECIPE to listOf("recette", "extraction")
            ),
            processTranslations = mapOf(
                "lave" to "Washed",
                "lavee" to "Washed",
                "double lavage" to "Double Washed",
                "nature" to "Natural",
                "naturel" to "Natural",
                "naturelle" to "Natural",
                "miel" to "Honey",
                "anaerobie" to "Anaerobic",
                "maceration carbonique" to "Carbonic Maceration",
                "decafeine" to "Decaf"
            ),
            roastTranslations = mapOf(
                "filtre" to "Filter",
                "moka" to "Moka pot",
                "cafetiere italienne" to "Moka pot",
                "ibrik" to "Ibrik",
                "turc" to "Ibrik",
                "espresso" to "Espresso"
            ),
            flavorTranslations = mapOf(
                "fruit de la passion" to "passion fruit",
                "pamplemousse" to "grapefruit",
                "ananas" to "pineapple",
                "myrtille" to "blueberry",
                "myrtilles" to "blueberry",
                "framboise" to "raspberry",
                "fraise" to "strawberry",
                "cerise" to "cherry",
                "peche" to "peach",
                "abricot" to "apricot",
                "pomme" to "apple",
                "poire" to "pear",
                "agrumes" to "citrus",
                "citron" to "lemon",
                "grenade" to "pomegranate",
                "chocolat" to "chocolate",
                "chocolat au lait" to "milk chocolate",
                "chocolat noir" to "dark chocolate",
                "vanille" to "vanilla",
                "jasmin" to "jasmine",
                "amande" to "almond",
                "noisette" to "hazelnut",
                "cannelle" to "cinnamon"
            )
        ),
        LanguagePack(
            code = "de",
            name = "German",
            headers = mapOf(
                CanonicalField.NAME to listOf("kaffeename", "kaffee", "lot"),
                CanonicalField.ROASTER to listOf("roesterei", "rosterei", "roester", "gerostet von"),
                CanonicalField.ORIGIN to listOf("herkunft", "ursprung", "herkunftsland"),
                CanonicalField.COUNTRY to listOf("land"),
                CanonicalField.REGION to listOf("region", "anbaugebiet", "gebiet"),
                CanonicalField.ALTITUDE to listOf("hohe", "hoehe", "anbauhohe", "anbauhoehe"),
                CanonicalField.PRODUCER to listOf("erzeuger", "produzent", "kaffeebauer", "farmer", "kooperative"),
                CanonicalField.FARM to listOf("farm", "bauernhof", "plantage"),
                CanonicalField.PROCESS to listOf("aufbereitung", "prozess", "verarbeitung"),
                CanonicalField.VARIETY to listOf("sorte", "sorten", "varietat", "varietaet"),
                CanonicalField.NOTES to listOf("geschmack", "geschmacksnoten", "aromen", "noten", "geschmacksprofil"),
                CanonicalField.ROAST_PROFILE to listOf("rostung", "roestung", "rostprofil", "zubereitung"),
                CanonicalField.ROAST_LEVEL to listOf("rostgrad", "roestgrad"),
                CanonicalField.ROAST_DATE to listOf("rostdatum", "roestdatum", "gerostet am"),
                CanonicalField.DOSE to listOf("dosis", "menge", "kaffeemehl"),
                CanonicalField.YIELD to listOf("ertrag", "bezug", "ausbeute"),
                CanonicalField.TIME to listOf("zeit", "durchlaufzeit", "sekunden"),
                CanonicalField.GRIND to listOf("mahlgrad", "mahlung"),
                CanonicalField.WATER_TEMP to listOf("temperatur", "wassertemperatur"),
                CanonicalField.RECIPE to listOf("rezept", "bruehrezept", "extraktion")
            ),
            processTranslations = mapOf(
                "gewaschen" to "Washed",
                "doppelt gewaschen" to "Double Washed",
                "naturlich" to "Natural",
                "naturbelassen" to "Natural",
                "trocken aufbereitet" to "Natural",
                "honig" to "Honey",
                "anaerob" to "Anaerobic",
                "kohlensauremazeration" to "Carbonic Maceration",
                "entkoffeiniert" to "Decaf"
            ),
            roastTranslations = mapOf(
                "filterkaffee" to "Filter",
                "moka" to "Moka pot",
                "mokkakocher" to "Moka pot",
                "ibrik" to "Ibrik",
                "mokka" to "Ibrik",
                "espresso" to "Espresso"
            ),
            flavorTranslations = mapOf(
                "maracuja" to "passion fruit",
                "passionsfrucht" to "passion fruit",
                "grapefruit" to "grapefruit",
                "ananas" to "pineapple",
                "heidelbeere" to "blueberry",
                "blaubeere" to "blueberry",
                "himbeere" to "raspberry",
                "erdbeere" to "strawberry",
                "kirsche" to "cherry",
                "pfirsich" to "peach",
                "aprikose" to "apricot",
                "apfel" to "apple",
                "birne" to "pear",
                "zitrus" to "citrus",
                "zitrone" to "lemon",
                "granatapfel" to "pomegranate",
                "schokolade" to "chocolate",
                "dunkle schokolade" to "dark chocolate",
                "vollmilchschokolade" to "milk chocolate",
                "karamell" to "caramel",
                "honig" to "honey",
                "vanille" to "vanilla",
                "jasmin" to "jasmine",
                "blumig" to "floral",
                "mandel" to "almond",
                "haselnuss" to "hazelnut",
                "zimt" to "cinnamon"
            )
        ),
        LanguagePack(
            code = "pt",
            name = "Portuguese",
            headers = mapOf(
                CanonicalField.NAME to listOf("nome do cafe", "cafe", "lote"),
                CanonicalField.ROASTER to listOf("torrefacao", "torrefador"),
                CanonicalField.ORIGIN to listOf("origem", "pais de origem"),
                CanonicalField.COUNTRY to listOf("pais"),
                CanonicalField.REGION to listOf("regiao", "zona"),
                CanonicalField.ALTITUDE to listOf("altitude", "altura"),
                CanonicalField.PRODUCER to listOf("produtor", "produtores", "agricultor", "cooperativa"),
                CanonicalField.FARM to listOf("fazenda", "sitio", "estacao"),
                CanonicalField.PROCESS to listOf("processamento", "processo"),
                CanonicalField.VARIETY to listOf("variedade", "variedades"),
                CanonicalField.NOTES to listOf("notas", "notas sensoriais", "sabores", "aromas"),
                CanonicalField.ROAST_PROFILE to listOf("torra", "perfil de torra", "preparo", "metodo de preparo"),
                CanonicalField.ROAST_LEVEL to listOf("nivel de torra", "grau de torra"),
                CanonicalField.ROAST_DATE to listOf("data da torra", "torrado em"),
                CanonicalField.DOSE to listOf("dose"),
                CanonicalField.YIELD to listOf("rendimento", "bebida", "extracao"),
                CanonicalField.TIME to listOf("tempo", "duracao", "segundos"),
                CanonicalField.GRIND to listOf("moagem"),
                CanonicalField.WATER_TEMP to listOf("temperatura", "temperatura da agua"),
                CanonicalField.RECIPE to listOf("receita")
            ),
            processTranslations = mapOf(
                "lavado" to "Washed",
                "lavada" to "Washed",
                "cereja descascado" to "Pulped Natural",
                "natural" to "Natural",
                "mel" to "Honey",
                "anaerobico" to "Anaerobic",
                "descafeinado" to "Decaf"
            ),
            roastTranslations = mapOf(
                "coado" to "Filter",
                "moka" to "Moka pot",
                "ibrik" to "Ibrik",
                "espresso" to "Espresso"
            ),
            flavorTranslations = mapOf(
                "maracuja" to "passion fruit",
                "toranja" to "grapefruit",
                "abacaxi" to "pineapple",
                "mirtilo" to "blueberry",
                "framboesa" to "raspberry",
                "morango" to "strawberry",
                "cereja" to "cherry",
                "pessego" to "peach",
                "damasco" to "apricot",
                "maca" to "apple",
                "pera" to "pear",
                "laranja" to "orange",
                "limao" to "lemon",
                "citricos" to "citrus",
                "roma" to "pomegranate",
                "chocolate" to "chocolate",
                "caramelo" to "caramel",
                "baunilha" to "vanilla",
                "jasmim" to "jasmine",
                "amendoa" to "almond",
                "avela" to "hazelnut",
                "canela" to "cinnamon"
            )
        )
    )

    private val headerTermToField: Map<String, CanonicalField> by lazy {
        val map = linkedMapOf<String, CanonicalField>()
        for (pack in LANGUAGE_PACKS) {
            for ((field, terms) in pack.headers) {
                for (term in terms) {
                    val norm = normalizeHeaderToken(term)
                    if (norm.isNotEmpty() && !map.containsKey(norm)) {
                        map[norm] = field
                    }
                }
            }
        }
        map
    }

    private val allHeaderTermsSorted: List<Pair<String, CanonicalField>> by lazy {
        headerTermToField.entries
            .map { it.key to it.value }
            .sortedByDescending { it.first.length }
    }

    private val processLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.processTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    private val processEntriesSorted: List<Pair<String, String>> by lazy {
        processLookup.entries.map { it.key to it.value }.sortedByDescending { it.first.length }
    }

    private val roastLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.roastTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    private val flavorLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.flavorTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    private val flavorEntriesSorted: List<Pair<String, String>> by lazy {
        flavorLookup.entries.map { it.key to it.value }.sortedByDescending { it.first.length }
    }

    private val varietyLookup: Map<String, String> by lazy {
        val map = linkedMapOf<String, String>()
        for (pack in LANGUAGE_PACKS) {
            for ((raw, canonical) in pack.varietyTranslations) {
                val norm = normalizeHeaderToken(raw)
                if (norm.isNotEmpty()) map.putIfAbsent(norm, canonical)
            }
        }
        map
    }

    fun normalizeHeaderToken(raw: String): String {
        return SearchUtils.normalize(raw)
            .replace("ß", "ss")
            .replace("ä", "a")
            .replace("ö", "o")
            .replace("ü", "u")
            .replace("œ", "oe")
            .replace(Regex("""[:=\-_•·|.,;!?()\[\]]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun foldOcrConfusions(s: String): String {
        return s.replace('0', 'o')
            .replace('1', 'l')
            .replace('5', 's')
            .replace("rn", "m")
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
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

    /**
     * Resolves a pure header token (e.g. "Altitudine", "REGlUNE", "Varietà") to a [CanonicalField],
     * with accent-insensitivity and 1-edit OCR error tolerance for words >= 5 chars.
     */
    fun matchHeaderToken(rawToken: String): CanonicalField? {
        val norm = normalizeHeaderToken(rawToken)
        if (norm.isBlank()) return null

        headerTermToField[norm]?.let { return it }

        val folded = foldOcrConfusions(norm)
        for ((term, field) in allHeaderTermsSorted) {
            if (foldOcrConfusions(term) == folded) return field
        }

        if (norm.length >= 5) {
            val maxDist = if (norm.length >= 9) 2 else 1
            var bestField: CanonicalField? = null
            var bestDist = Int.MAX_VALUE
            for ((term, field) in allHeaderTermsSorted) {
                if (abs(term.length - norm.length) > maxDist) continue
                val d = levenshtein(folded, foldOcrConfusions(term))
                if (d <= maxDist && d < bestDist) {
                    bestDist = d
                    bestField = field
                }
            }
            if (bestField != null) return bestField
        }
        return null
    }

    /**
     * Parses a header label (supporting bilingual "Region / Regiune" or "Varietal / Varietate")
     * returning the [CanonicalField] ONLY if every slash-part is a recognized header.
     * Never matches phrases like "Origins Collection" because "Collection" is not a header keyword.
     */
    fun matchHeaderPhrase(rawHeader: String): CanonicalField? {
        val trimmed = rawHeader.trim().trimEnd(':', '=', '-', ' ')
        if (trimmed.isBlank()) return null

        // Direct single-phrase match (handles "country of origin", "profil de prajire", etc.)
        matchHeaderToken(trimmed)?.let { return it }

        // Bilingual / multilingual slash or pipe header: "REGION / REGIUNE", "GROWER / CULTIVATOR"
        if (trimmed.contains("/") || trimmed.contains("|")) {
            val parts = trimmed.split(Regex("""\s*[/|]\s*""")).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size in 2..3) {
                val resolved = parts.mapNotNull { matchHeaderToken(it) }
                if (resolved.size == parts.size) {
                    // Prefer more specific field (e.g. FARM/PRODUCER or COUNTRY over generic)
                    return resolved.first()
                }
            }
        }
        return null
    }

    data class HeaderSplitResult(
        val field: CanonicalField,
        val headerText: String,
        val inlineValue: String
    )

    /**
     * Checks if a full line starts with a recognized header followed by ':' or '=' (with optional inline value),
     * OR is a standalone header line (strictly matching [matchHeaderPhrase]).
     * Enforces word boundary & exact header structure so lines like "Origins Collection" or "Natural Honey, Peach"
     * do NOT falsely match as headers.
     */
    fun matchLineAsHeader(line: String): HeaderSplitResult? {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return null

        // 1. Explicit delimiter header: "Origin: Sidamo", "Region / Regiune: Sidama", "Proceso = Lavado"
        val colonIdx = trimmed.indexOfFirst { it == ':' || it == '=' }
        if (colonIdx > 0) {
            val leftPart = trimmed.substring(0, colonIdx).trim()
            val rightPart = trimmed.substring(colonIdx + 1).trim()
            val field = matchHeaderPhrase(leftPart)
            if (field != null) {
                return HeaderSplitResult(field, leftPart, rightPart)
            }
        }

        // 2. Standalone header line (no colon, whole line is the header)
        val standaloneField = matchHeaderPhrase(trimmed)
        if (standaloneField != null) {
            return HeaderSplitResult(standaloneField, trimmed, "")
        }

        // 3. Space-separated table-row header without ':' or '=' (e.g. "Ferma Testi Coffee", "Varietatea Arabica, Heirloom")
        val normLower = SearchUtils.normalize(trimmed)
        for ((prefix, field) in TABLE_ROW_PREFIXES) {
            if (normLower.startsWith("$prefix ")) {
                val words = trimmed.split(Regex("""\s+"""), limit = prefix.split(" ").size + 1)
                val remainder = words.lastOrNull()?.trim().orEmpty()
                if (remainder.isNotBlank()) {
                    val headerText = words.dropLast(1).joinToString(" ")
                    return HeaderSplitResult(field, headerText, remainder)
                }
            }
        }

        return null
    }

    private val TABLE_ROW_PREFIXES: List<Pair<String, CanonicalField>> = listOf(
        "tip de prajire" to CanonicalField.ROAST_LEVEL,
        "profil de prajire" to CanonicalField.ROAST_PROFILE,
        "profil prajire" to CanonicalField.ROAST_PROFILE,
        "roasting profile" to CanonicalField.ROAST_PROFILE,
        "roast profile" to CanonicalField.ROAST_PROFILE,
        "roast level" to CanonicalField.ROAST_LEVEL,
        "data de prajire" to CanonicalField.ROAST_DATE,
        "data prajirii" to CanonicalField.ROAST_DATE,
        "roast date" to CanonicalField.ROAST_DATE,
        "roasted on" to CanonicalField.ROAST_DATE,
        "tasting notes" to CanonicalField.NOTES,
        "flavor notes" to CanonicalField.NOTES,
        "note degustare" to CanonicalField.NOTES,
        "note de degustare" to CanonicalField.NOTES,
        "metoda procesare" to CanonicalField.PROCESS,
        "origine" to CanonicalField.ORIGIN,
        "origini" to CanonicalField.ORIGIN,
        "origin" to CanonicalField.ORIGIN,
        "tara" to CanonicalField.COUNTRY,
        "regiune" to CanonicalField.REGION,
        "regiunea" to CanonicalField.REGION,
        "ferma" to CanonicalField.FARM,
        "ferme" to CanonicalField.FARM,
        "farm" to CanonicalField.FARM,
        "producator" to CanonicalField.PRODUCER,
        "producer" to CanonicalField.PRODUCER,
        "grower" to CanonicalField.PRODUCER,
        "varietatea" to CanonicalField.VARIETY,
        "varietate" to CanonicalField.VARIETY,
        "variety" to CanonicalField.VARIETY,
        "varietal" to CanonicalField.VARIETY,
        "procesare" to CanonicalField.PROCESS,
        "processing" to CanonicalField.PROCESS,
        "process" to CanonicalField.PROCESS,
        "altitudine" to CanonicalField.ALTITUDE,
        "altitude" to CanonicalField.ALTITUDE,
        "elevation" to CanonicalField.ALTITUDE
    )

    /**
     * Checks if a single line contains MULTIPLE merged grid headers (e.g.
     * "REGION / REGIUNE PROCESSING / PROCESARE" or "VARIETAL / VARIETATE ALTITUDE / ALTITUDINE")
     */
    fun containsMultipleHeaderKeywords(line: String): List<CanonicalField> {
        val words = normalizeHeaderToken(line).split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val normLine = " ${words.joinToString(" ")} "
        val found = mutableListOf<CanonicalField>()
        for ((term, field) in allHeaderTermsSorted) {
            if (term.length < 4 && term != "in" && term != "lot") continue
            val regex = Regex("""\b${Regex.escape(term)}\b""")
            if (regex.containsMatchIn(normLine) && !found.contains(field)) {
                found.add(field)
            }
        }
        return found
    }

    /**
     * Translates a process string from any supported language (EN/RO/IT/ES/FR/DE/PT)
     * into its canonical English process name. Returns "" if input is not a recognized process.
     */
    fun translateProcess(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return ""
        processLookup[norm]?.let { return it }

        // Exact token check for compound process strings like "Naturala / Washed" -> take canonical longest match
        for ((key, canonical) in processEntriesSorted) {
            if (Regex("""\b${Regex.escape(key)}\b""").containsMatchIn(norm)) {
                return canonical
            }
        }
        return ""
    }

    fun translateRoast(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return ""
        roastLookup[norm]?.let { return it }
        return ""
    }

    private val roastLevelLookup: Map<String, String> = mapOf(
        "light roast" to "Light",
        "light" to "Light",
        "light medium" to "Medium-Light",
        "light-medium" to "Medium-Light",
        "medium light" to "Medium-Light",
        "medium-light" to "Medium-Light",
        "medium roast" to "Medium",
        "medium" to "Medium",
        "medium dark" to "Medium-Dark",
        "medium-dark" to "Medium-Dark",
        "dark roast" to "Dark",
        "dark" to "Dark",
        "usor" to "Light",
        "usoara" to "Light",
        "deschis" to "Light",
        "deschisa" to "Light",
        "mediu" to "Medium",
        "medie" to "Medium",
        "prajire medie" to "Medium",
        "intens" to "Dark",
        "intensa" to "Dark",
        "intunecata" to "Dark",
        "chiara" to "Light",
        "tostatura chiara" to "Light",
        "tostatura media" to "Medium",
        "tostatura scura" to "Dark",
        "scura" to "Dark",
        "medio" to "Medium",
        "oscuro" to "Dark",
        "suave" to "Light",
        "hell" to "Light",
        "mittel" to "Medium",
        "dunkel" to "Dark"
    )

    private val nonRoastSensoryRegex = Regex(
        """\b(?:aciditat[a-z]*|acidit[aey]?|acidita|acidez|saure|corp[a-z]*|body|bodied|cuerpo|corpo|dulceat[a-z]*|sweetness|balans|balance|echilibru|retrogust|aftertaste)\b"""
    )

    fun translateRoastLevel(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return ""
        if (nonRoastSensoryRegex.containsMatchIn(norm)) return ""
        roastLevelLookup[norm]?.let { return it }
        for ((k, v) in roastLevelLookup.entries.sortedByDescending { it.key.length }) {
            if (Regex("""\b${Regex.escape(k)}\b""").containsMatchIn(norm)) {
                return v
            }
        }
        return ""
    }

    val GENERIC_ROASTER_PHRASES: Set<String> = setOf(
        "coffee roasters",
        "coffee rosters",
        "specialty coffee roasters",
        "specialty coffee rosters",
        "speciality coffee roasters",
        "speciality coffee rosters",
        "coffee roaster",
        "coffee roster",
        "coffeeroasters",
        "coffeerosters",
        "coffe roasters",
        "coffe rosters",
        "roasters",
        "rosters",
        "roaster",
        "roster",
        "roastery",
        "coffee roastery",
        "specialty coffee",
        "speciality coffee",
        "coffee co",
        "coffee company",
        "torrefazione",
        "roesterei",
        "rosterei",
        "tostaduria",
        "torrefaction",
        "prajitorie",
        "prajitorie de cafea"
    )

    private val GENERIC_ROASTER_CORE_WORDS = listOf(
        "roasters", "roaster", "roastery", "rosters", "roster",
        "prajitorie", "torrefazione", "roesterei", "rosterei", "tostaduria"
    )

    private val GENERIC_MODIFIER_WORDS = setOf(
        "coffee", "cafe", "caffe", "specialty", "speciality",
        "artisan", "craft", "micro", "local", "fresh", "co", "company", "de", "the"
    )

    private val KNOWN_BRAND_OCR_TYPOS: Map<String, String> = mapOf(
        "evoquc" to "Evoque",
        "evogue" to "Evoque",
        "evoqe" to "Evoque",
        "evoqve" to "Evoque",
        "cvogue" to "Evoque",
        "cvoque" to "Evoque"
    )

    fun normalizeKnownBrandOcrTypos(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return raw.trim()
        return KNOWN_BRAND_OCR_TYPOS[norm] ?: raw.trim()
    }

    private fun normalizeGenericRoasterText(raw: String): String {
        return normalizeHeaderToken(raw)
            .replace(Regex("""\bcof\s+fee\b"""), "coffee")
            .replace(Regex("""\bco\s+ffee\b"""), "coffee")
            .replace(Regex("""\bcoff\s+ee\b"""), "coffee")
            .replace(Regex("""\broas\s+ters\b"""), "roasters")
            .replace(Regex("""\bros\s+ters\b"""), "rosters")
            .replace(Regex("""\broast\s+ers\b"""), "roasters")
            .replace(Regex("""\broast\s+er\b"""), "roaster")
            .replace(Regex("""\bros\s+ter\b"""), "roster")
            .replace(Regex("""\broast\s+ery\b"""), "roastery")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private val NON_ROASTER_FUZZY_EXCLUSIONS = setOf(
        "roast", "roasts", "roasted", "roasting", "tostato", "tostado", "torrefie", "gerostet"
    )

    private fun isFuzzyRoasterCoreWord(token: String): Boolean {
        if (token.length < 5) return false
        if (NON_ROASTER_FUZZY_EXCLUSIONS.contains(token)) return false
        val folded = foldOcrConfusions(token)
        if (NON_ROASTER_FUZZY_EXCLUSIONS.contains(folded)) return false
        return GENERIC_ROASTER_CORE_WORDS.any { core ->
            val maxDist = if (core.length >= 7) 2 else 1
            kotlin.math.abs(folded.length - core.length) <= maxDist && levenshtein(folded, core) <= maxDist
        }
    }

    fun isGenericRoasterPhrase(raw: String): Boolean {
        val norm = normalizeGenericRoasterText(raw)
        if (norm.isBlank()) return false
        if (GENERIC_ROASTER_PHRASES.contains(norm)) return true
        val collapsed = norm.replace(" ", "")
        if (GENERIC_ROASTER_PHRASES.any { it.replace(" ", "") == collapsed }) return true
        val words = norm.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return false
        return words.any { isFuzzyRoasterCoreWord(it) } &&
            words.all { isFuzzyRoasterCoreWord(it) || GENERIC_MODIFIER_WORDS.contains(it) }
    }

    fun containsGenericRoasterPhrase(raw: String): Boolean {
        val norm = normalizeGenericRoasterText(raw)
        if (norm.isBlank()) return false
        if (isGenericRoasterPhrase(raw)) return true
        if (GENERIC_ROASTER_PHRASES.any { phrase ->
                Regex("""\b${Regex.escape(phrase)}\b""").containsMatchIn(norm)
            }
        ) {
            return true
        }
        val collapsed = norm.replace(" ", "")
        if (collapsed.contains("coffeeroasters") || collapsed.contains("coffeerosters") ||
            collapsed.contains("coffeeroastery")
        ) {
            return true
        }
        val words = norm.split(" ").filter { it.isNotBlank() }
        return words.any { isFuzzyRoasterCoreWord(it) }
    }

    fun stripGenericRoasterSuffix(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (isGenericRoasterPhrase(trimmed)) return ""
        var current = trimmed
            .replace(Regex("""(?i)\bcof\s+fee\b"""), "Coffee")
            .replace(Regex("""(?i)\bco\s+ffee\b"""), "Coffee")
            .replace(Regex("""(?i)\bcoff\s+ee\b"""), "Coffee")
            .replace(Regex("""(?i)\broas\s+ters\b"""), "Roasters")
            .replace(Regex("""(?i)\bros\s+ters\b"""), "Rosters")
        for (phrase in GENERIC_ROASTER_PHRASES.sortedByDescending { it.length }) {
            val suffixRegex = Regex("""(?i)\s+${Regex.escape(phrase)}\.?$""")
            val prefixRegex = Regex("""(?i)^${Regex.escape(phrase)}\s+""")
            current = current.replace(suffixRegex, "").replace(prefixRegex, "").trim()
        }
        val tokens = current.split(Regex("""\s+""")).filter { it.isNotBlank() }.toMutableList()
        while (tokens.size >= 2 && (isFuzzyRoasterCoreWord(normalizeHeaderToken(tokens.last())) ||
                (GENERIC_MODIFIER_WORDS.contains(normalizeHeaderToken(tokens.last())) &&
                    isFuzzyRoasterCoreWord(normalizeHeaderToken(tokens.getOrNull(tokens.size - 2).orEmpty()))))
        ) {
            tokens.removeAt(tokens.lastIndex)
        }
        if (tokens.isNotEmpty() && isFuzzyRoasterCoreWord(normalizeHeaderToken(tokens.last()))) {
            tokens.removeAt(tokens.lastIndex)
        }
        return tokens.joinToString(" ").trim()
    }

    fun titleCaseBrand(raw: String): String {
        val corrected = normalizeKnownBrandOcrTypos(raw)
        if (KNOWN_BRAND_OCR_TYPOS.containsKey(normalizeHeaderToken(raw))) {
            return corrected
        }
        return corrected.trim()
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.length <= 2 && word.all { it.isUpperCase() }) word
                else word.lowercase().replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase() else c.toString() }
            }
    }

    /**
     * Finds a brand word/phrase located adjacent (before, after, above, or below in 2D space,
     * including rotated ~90° vertical text) to a generic roaster phrase such as "COFFEE ROASTERS".
     * Generic phrases themselves are NEVER returned.
     */
    fun extractBrandAdjacentToGenericRoaster(lines: List<OcrLineBox>): String {
        if (lines.isEmpty()) return ""

        val genericBoxes = lines.filter { box ->
            val hdrField = matchLineAsHeader(box.text)?.field
            (hdrField == null || hdrField == CanonicalField.ROASTER) &&
                containsGenericRoasterPhrase(box.text)
        }
        if (genericBoxes.isEmpty()) return ""

        // 1. Check inline first: e.g. "evoque COFFEE ROASTERS" -> strip generic suffix -> "Evoque"
        for (gBox in genericBoxes) {
            val stripped = stripGenericRoasterSuffix(gBox.text)
            if (isPlausibleBrandCandidate(stripped)) {
                return titleCaseBrand(stripped)
            }
        }

        // 2. Look across 2D neighbor boxes (handles horizontal stacked lines AND 90°-rotated logo blocks)
        var bestCandidate = ""
        var bestDistance = Float.MAX_VALUE

        for (gBox in genericBoxes) {
            val refScale = max(gBox.width, gBox.height).toFloat().coerceAtLeast(24f)
            val maxReach = refScale * 2.4f

            for (cand in lines) {
                if (cand === gBox) continue
                val text = cand.text.trim()
                if (!isPlausibleBrandCandidate(text)) continue

                val dx = max(0, max(cand.left - gBox.right, gBox.left - cand.right)).toFloat()
                val dy = max(0, max(cand.top - gBox.bottom, gBox.top - cand.bottom)).toFloat()
                val edgeDist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (edgeDist > maxReach) continue

                // Prefer boxes with matching rotation angle (e.g. both ~90° or both ~0°)
                val angleDiff = abs(cand.angle - gBox.angle).let { diff ->
                    val mod = diff % 360f
                    if (mod > 180f) 360f - mod else mod
                }
                val sameAxisOrientation = (cand.height > cand.width) == (gBox.height > gBox.width)
                val orientationPenalty = when {
                    angleDiff <= 20f || sameAxisOrientation -> 0f
                    else -> refScale * 0.65f
                }

                val weightedScore = edgeDist + orientationPenalty
                if (weightedScore < bestDistance) {
                    bestDistance = weightedScore
                    bestCandidate = text
                }
            }
        }

        return if (bestCandidate.isNotBlank()) titleCaseBrand(bestCandidate) else ""
    }

    fun isPlausibleBrandCandidate(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length !in 2..32) return false
        if (isGenericRoasterPhrase(trimmed)) return false
        val norm = normalizeHeaderToken(trimmed)
        if (norm.isBlank()) return false
        if (norm.contains("http") || norm.contains("www.") || norm.contains("@")) return false
        if (norm.contains("100 arabica") || norm == "arabica" || norm == "explore") return false
        if (norm.contains("scor sca") || norm.startsWith("sca ")) return false
        if (matchHeaderPhrase(trimmed) != null || matchLineAsHeader(trimmed) != null) return false
        if (CoffeeCountries.findCountry(trimmed) != null) return false
        if (translateProcess(trimmed).isNotBlank()) return false
        if (translateRoast(trimmed).isNotBlank()) return false
        if (translateRoastLevel(trimmed).isNotBlank()) return false
        if (containsKnownFlavorWord(trimmed)) return false
        val letters = trimmed.count { it.isLetter() }
        val digits = trimmed.count { it.isDigit() }
        if (letters < 2 || digits > letters) return false
        val words = norm.split(" ").filter { it.isNotBlank() }
        if (words.size > 4) return false
        return true
    }

    fun translateVariety(raw: String): String {
        val norm = normalizeHeaderToken(raw)
        if (norm.isBlank()) return raw.trim()
        varietyLookup[norm]?.let { return it }
        return raw.trim()
    }

    /**
     * Translates tasting/flavor notes from RO/IT/ES/FR/DE/PT into clean English while preserving
     * already-English formatted notes.
     */
    fun translateNotesToEnglish(rawNotes: String): String {
        if (rawNotes.isBlank()) return ""

        val cleanedConjunctions = rawNotes
            .replace(Regex("""\s+(?:și|si|e|y|et|und|and)\s+""", RegexOption.IGNORE_CASE), ", ")

        // Detect delimiter style: if separated by '·' or '•' and all tokens are already English, preserve clean readability
        val segments = cleanedConjunctions
            .split(Regex("""[,;•·|\n]+|\s+-\s+|\s*/\s*"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (segments.isEmpty()) return rawNotes.trim()

        var translatedAny = false
        val mappedSegments = segments.map { seg ->
            val normSeg = normalizeHeaderToken(seg)
            val direct = flavorLookup[normSeg]
            if (direct != null && normalizeHeaderToken(direct) != normSeg) {
                translatedAny = true
                direct
            } else if (direct != null) {
                // Already matches canonical English token; keep segment so original casing/bullets stay intact
                seg
            } else {
                var replaced = seg
                for ((foreign, english) in flavorEntriesSorted) {
                    if (normalizeHeaderToken(english) == foreign) continue
                    if (Regex("""\b${Regex.escape(foreign)}\b""").containsMatchIn(normSeg)) {
                        val normRegex = Regex("""(?i)\b${Regex.escape(foreign)}\b""")
                        if (normRegex.containsMatchIn(replaced)) {
                            replaced = normRegex.replace(replaced, english)
                            translatedAny = true
                        } else if (normSeg == foreign) {
                            replaced = english
                            translatedAny = true
                        }
                    }
                }
                replaced
            }
        }

        // Preserve original format if no translation occurred and it already uses mid-dot bullets cleanly
        if (!translatedAny && (rawNotes.contains("·") || rawNotes.contains("•"))) {
            return rawNotes.trim()
        }

        val joined = mappedSegments.joinToString(", ") { seg ->
            val trimmed = seg.trim()
            if (trimmed == trimmed.uppercase() && trimmed.length > 2) {
                trimmed.lowercase().replaceFirstChar { it.uppercase() }
            } else {
                trimmed
            }
        }
        return joined.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    /**
     * Checks if a line is a known sensory/flavor line (in any supported language).
     */
    fun containsKnownFlavorWord(line: String): Boolean {
        val norm = normalizeHeaderToken(line)
        if (norm.isBlank()) return false
        for (foreign in flavorLookup.keys) {
            if (Regex("""\b${Regex.escape(foreign)}\b""").containsMatchIn(norm)) return true
        }
        return false
    }

    /**
     * Spatial layout parser over ML Kit bounding-box lines from a single upright page.
     * Matches each value to the nearest header (directly below in column or beside on the right)
     * instead of flattening multi-column grids.
     */
    fun extractFieldsFromSpatialBlocks(lines: List<OcrLineBox>): Map<CanonicalField, String> {
        if (lines.isEmpty()) return emptyMap()

        // Step 1: Normalize lines and sort in top-to-bottom, left-to-right reading order
        val expandedLines = mutableListOf<OcrLineBox>()
        for (box in lines) {
            val cleaned = box.text.trim()
            if (cleaned.isNotEmpty()) {
                expandedLines.add(box.copy(text = cleaned))
            }
        }

        val sorted = expandedLines.sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })

        data class DetectedHeader(
            val index: Int,
            val box: OcrLineBox,
            val field: CanonicalField,
            val inlineValue: String
        )

        val headers = mutableListOf<DetectedHeader>()
        val headerIndices = mutableSetOf<Int>()

        for (idx in sorted.indices) {
            val box = sorted[idx]
            val split = matchLineAsHeader(box.text)
            if (split != null) {
                headers.add(DetectedHeader(idx, box, split.field, split.inlineValue))
                headerIndices.add(idx)
            }
        }

        val extracted = linkedMapOf<CanonicalField, String>()
        val usedValueIndices = mutableSetOf<Int>()

        // Apply inline header values first (e.g. "PROCESSING: Washed", "REGION: Sidama, Aroresa")
        for (h in headers) {
            if (h.inlineValue.isNotBlank() && matchHeaderPhrase(h.inlineValue) == null) {
                extracted.putIfAbsent(h.field, h.inlineValue)
                usedValueIndices.add(h.index)
            }
        }

        // For headers without an inline value, search for nearest value box BESIDE or BELOW
        for (h in headers) {
            if (extracted.containsKey(h.field)) continue

            val hb = h.box
            val rowToleranceY = max(hb.height * 0.75f, 18f)

            // Candidate A: To the RIGHT on the same horizontal row
            val besideCandidates = sorted.withIndex().filter { (idx, cand) ->
                idx != h.index &&
                    !headerIndices.contains(idx) &&
                    !usedValueIndices.contains(idx) &&
                    abs(cand.centerY - hb.centerY) <= rowToleranceY &&
                    cand.left >= hb.right - 8 &&
                    // Ensure no other header sits strictly between hb and cand on the same row
                    headers.none { other ->
                        other.index != h.index &&
                            abs(other.box.centerY - hb.centerY) <= rowToleranceY &&
                            other.box.left > hb.right &&
                            other.box.left < cand.left
                    }
            }.sortedBy { (_, cand) -> cand.left - hb.right }

            // Candidate B: Directly BELOW inside column bounds (before the next header in that column)
            val xPadding = max(hb.width * 0.45f, 36f)
            val colLeft = hb.left - xPadding
            val colRight = hb.right + xPadding

            // Find the top edge of any header below hb in the same column (limits vertical search)
            val nextHeaderTopInCol = headers
                .filter { other ->
                    other.index != h.index &&
                        other.box.top > hb.top + hb.height * 0.4f &&
                        min(other.box.right, colRight.toInt()) > max(other.box.left, colLeft.toInt())
                }
                .minOfOrNull { it.box.top } ?: Int.MAX_VALUE

            val belowCandidates = sorted.withIndex().filter { (idx, cand) ->
                idx != h.index &&
                    !headerIndices.contains(idx) &&
                    !usedValueIndices.contains(idx) &&
                    cand.top >= hb.top + (hb.height * 0.35f) &&
                    cand.top < nextHeaderTopInCol &&
                    cand.top <= hb.bottom + max(hb.height * 3.8f, 130f) &&
                    cand.right >= colLeft &&
                    cand.left <= colRight
            }.sortedBy { (_, cand) ->
                val dy = (cand.top - hb.bottom).coerceAtLeast(0).toFloat()
                val dx = abs(cand.centerX - hb.centerX)
                dy + dx * 0.35f
            }

            // Pick closest valid value (if a value is right beside on the same row AND within 2*height horizontally, prefer beside; otherwise prefer closest below)
            val bestBeside = besideCandidates.firstOrNull()
            val bestBelow = belowCandidates.firstOrNull()

            val chosen = when {
                bestBeside != null && bestBelow != null -> {
                    val besideGap = bestBeside.value.left - hb.right
                    val belowGap = (bestBelow.value.top - hb.bottom).coerceAtLeast(0)
                    if (besideGap <= max(hb.height * 3.0f, 80f) && besideGap <= belowGap * 1.5f) {
                        bestBeside
                    } else {
                        bestBelow
                    }
                }
                bestBelow != null -> bestBelow
                bestBeside != null -> bestBeside
                else -> null
            }

            if (chosen != null) {
                extracted[h.field] = chosen.value.text.trim()
                usedValueIndices.add(chosen.index)
            }
        }

        return extracted
    }

    /**
     * Scores an OCR page for orientation quality (used by [CameraHelper] when choosing among 0/90/180/270 rotations).
     * Rewards horizontal line orientation (width > height, angle ~ 0), known coffee domain words, headers, and readable tokens.
     */
    fun scoreRecognizedPage(page: OcrScanPage): Double {
        if (page.text.isBlank()) return -1000.0

        var score = 0.0

        // 1. Line geometry & ML Kit line angles
        if (page.lines.isNotEmpty()) {
            var horizontalLines = 0
            var verticalLines = 0
            var avgAbsAngle = 0.0
            for (line in page.lines) {
                if (line.text.length >= 3) {
                    if (line.width >= line.height) horizontalLines++ else verticalLines++
                    avgAbsAngle += abs(line.angle)
                }
            }
            val counted = horizontalLines + verticalLines
            if (counted > 0) {
                score += (horizontalLines - verticalLines) * 18.0
                val meanAngle = avgAbsAngle / counted
                if (meanAngle <= 15.0) score += 20.0
                else if (meanAngle >= 35.0) score -= 40.0
            }
            // Prefer upright reading order where lines with headers appear above/beside values
            val spatialFields = extractFieldsFromSpatialBlocks(page.lines)
            score += spatialFields.size * 22.0
        }

        // 2. Dictionary headers, countries, process words, sensory words
        val norm = normalizeHeaderToken(page.text)
        val tokens = norm.split(" ").filter { it.length >= 2 }
        score += tokens.size.coerceAtMost(80) * 0.6

        for ((term, _) in allHeaderTermsSorted) {
            if (term.length >= 4 && Regex("""\b${Regex.escape(term)}\b""").containsMatchIn(norm)) {
                score += 8.0
            }
        }

        if (CoffeeCountries.matchCountryInText(page.text) != null) score += 20.0
        if (CoffeeCountries.matchRegionInText(page.text) != null) score += 16.0

        for ((proc, _) in processEntriesSorted) {
            if (proc.length >= 5 && Regex("""\b${Regex.escape(proc)}\b""").containsMatchIn(norm)) {
                score += 10.0
                break
            }
        }

        // Recipe number clue (including handwritten decimal/slash/newline tuples)
        if (Regex("""\d{2}[.,]\d\s*[/⁄\-|]\s*\d""").containsMatchIn(page.text) ||
            Regex("""(?i)\b\d{2}\s*(?:ml|sec|s)\b""").containsMatchIn(page.text) ||
            Regex("""\b1[7-9](?:[.,]\d)?\b.*\b(?:3[5-9]|40)\b""").containsMatchIn(page.text.replace("\n", " "))
        ) {
            score += 14.0
        }

        return score
    }
}
