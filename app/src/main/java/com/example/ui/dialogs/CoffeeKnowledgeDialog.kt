package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

enum class KnowledgeTab(val title: String, val icon: ImageVector) {
    ORIGINS("Origins", Icons.Default.Public),
    VARIETIES("Varieties", Icons.Default.Spa),
    PROCESSING("Process", Icons.Default.WaterDrop),
    SCIENCE("Brew", Icons.Default.Science)
}

@Composable
fun CoffeeKnowledgeDialog(
    initialTab: KnowledgeTab = KnowledgeTab.ORIGINS,
    targetCoffee: CoffeeWithRecipes? = null,
    onDismiss: () -> Unit
) {
    var selectedTabIndex by remember(initialTab, targetCoffee?.coffee?.id) { mutableIntStateOf(initialTab.ordinal) }
    val tabs = KnowledgeTab.values()
    val matchedCountry = remember(targetCoffee) {
        targetCoffee?.coffee?.displayCountry?.trim().orEmpty()
    }
    val matchedRegion = remember(targetCoffee) {
        targetCoffee?.coffee?.displayZone?.trim().orEmpty()
    }
    val matchedVariety = remember(targetCoffee) {
        targetCoffee?.coffee?.variety?.trim().orEmpty()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .testTag("coffee_knowledge_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(CoffeePrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalCafe,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Coffee Knowledge",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeText
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(CoffeePrimary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "ENCYCLOPEDIA",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CoffeePrimary
                                    )
                                }
                            }
                            Text(
                                text = "Origins, Varieties, Processing & Brewing Science",
                                fontSize = 11.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("btn_close_coffee_knowledge")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Coffee Knowledge",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compact fixed single-line 4-tab bar (fits at 360dp and large font scales without scrolling)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("knowledge_tab_bar"),
                    shape = RoundedCornerShape(10.dp),
                    color = CoffeeSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val isSelected = selectedTabIndex == index
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) CoffeePrimary.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { selectedTabIndex = index }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("knowledge_tab_${tab.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title,
                                    modifier = Modifier.size(15.dp),
                                    tint = if (isSelected) CoffeePrimary else CoffeeTextMuted
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.title,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CoffeePrimary else CoffeeTextMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.65f)
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(if (isSelected) CoffeePrimary else Color.Transparent)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Context Banner when opened from a specific Coffee row Info button
                if (targetCoffee != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("banner_matched_coffee_knowledge")
                    ) {
                        Text(
                            text = "Matched for ${targetCoffee.coffee.name}" +
                                if (targetCoffee.coffee.roaster.isNotBlank()) " (${targetCoffee.coffee.roaster})" else "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val originLabel = listOf(matchedCountry, matchedRegion).filter { it.isNotBlank() }.joinToString(" · ")
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selectedTabIndex == KnowledgeTab.ORIGINS.ordinal) CoffeePrimary else CoffeeSurface)
                                    .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable { selectedTabIndex = KnowledgeTab.ORIGINS.ordinal }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("chip_matched_origin")
                            ) {
                                Text(
                                    text = "🌍 Origin: ${originLabel.ifBlank { "Explore" }}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedTabIndex == KnowledgeTab.ORIGINS.ordinal) CoffeeBackground else CoffeeText,
                                    maxLines = 1
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selectedTabIndex == KnowledgeTab.VARIETIES.ordinal) CoffeePrimary else CoffeeSurface)
                                    .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable { selectedTabIndex = KnowledgeTab.VARIETIES.ordinal }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("chip_matched_variety")
                            ) {
                                Text(
                                    text = "🌱 Variety: ${matchedVariety.ifBlank { "Explore" }}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedTabIndex == KnowledgeTab.VARIETIES.ordinal) CoffeeBackground else CoffeeText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Content View for Selected Tab
                Box(modifier = Modifier.weight(1f)) {
                    when (tabs[selectedTabIndex]) {
                        KnowledgeTab.ORIGINS -> OriginsTabContent(
                            initialCountry = matchedCountry,
                            initialRegion = matchedRegion
                        )
                        KnowledgeTab.VARIETIES -> VarietiesTabContent(
                            initialVarietyQuery = matchedVariety
                        )
                        KnowledgeTab.PROCESSING -> ProcessingTabContent()
                        KnowledgeTab.SCIENCE -> ScienceTabContent()
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 1: ORIGINS (WORLD COFFEE ATLAS)
// ==========================================

data class CoffeeOriginData(
    val country: String,
    val flag: String,
    val continent: String,
    val regions: String,
    val altitude: String,
    val harvest: String,
    val commonVarieties: String,
    val commonProcesses: String,
    val cupProfile: String,
    val terroirNotes: String
)

@Composable
private fun OriginsTabContent(
    initialCountry: String = "",
    initialRegion: String = ""
) {
    var searchQuery by remember(initialCountry, initialRegion) {
        mutableStateOf(initialCountry.ifBlank { initialRegion })
    }
    var selectedContinent by remember { mutableStateOf("All") }
    var expandedCountry by remember(initialCountry) {
        mutableStateOf<String?>(initialCountry.ifBlank { "Ethiopia" })
    }

    val continents = remember {
        listOf("All", "Africa", "Latin America", "Asia & Pacific")
    }

    val origins = remember {
        listOf(
            CoffeeOriginData(
                country = "Ethiopia",
                flag = "🇪🇹",
                continent = "Africa",
                regions = "Yirgacheffe, Guji, Sidama, Harrar, Limu, Jimma, Kaffa",
                altitude = "1,800 – 2,250m",
                harvest = "November – February",
                commonVarieties = "Regional Landraces / Indigenous Heirloom (Dega, Kurume, Wolisho, wild forest arabicas)",
                commonProcesses = "Washed & Natural (Raised African drying beds)",
                cupProfile = "Intense white jasmine floral, bergamot citrus, ripe yellow peach, apricot, honeysuckle sweetness, and sparkling lemon zest tea clarity.",
                terroirNotes = "The botanical birthplace of Coffea Arabica. High-altitude plateaus with ancient ancestral shade forests and organic volcanic soils foster thousands of wild, genetically diverse forest varieties."
            ),
            CoffeeOriginData(
                country = "Kenya",
                flag = "🇰🇪",
                continent = "Africa",
                regions = "Nyeri, Kirinyaga, Embu, Kiambu, Murang'a (slopes of Mt. Kenya & Aberdares)",
                altitude = "1,600 – 2,100m",
                harvest = "November – January (Main crop), June – August (Fly crop)",
                commonVarieties = "SL-28, SL-34, Batian, Ruiru 11",
                commonProcesses = "Double-washed (traditional 72-hour wet fermentation and overnight soaking)",
                cupProfile = "Vibrant blackcurrant, dark berry jam, ruby grapefruit, savory complexity, sparkling phosphoric acidity, and syrupy body.",
                terroirNotes = "Iron-rich, deep red volcanic loam soils surrounding Mount Kenya. The iconic double-fermentation and clean mountain water soaking produce world-renowned brightness and cleanliness."
            ),
            CoffeeOriginData(
                country = "Rwanda",
                flag = "🇷🇼",
                continent = "Africa",
                regions = "Nyamasheke, Gisenyi, Lake Kivu, Huye, Southern Province",
                altitude = "1,700 – 2,150m",
                harvest = "March – July",
                commonVarieties = "Red Bourbon, Jackson, Mibirizi",
                commonProcesses = "Double Washed, Natural, Honey",
                cupProfile = "Crisp red apple, dark red cherry, dried cranberry, black tea, wildflower honey, and delicate floral aroma.",
                terroirNotes = "The 'Land of a Thousand Hills'. Very high elevations along the Albertine Rift with rich volcanic soils and meticulous community washing stations where cherries are sorted hand-by-hand."
            ),
            CoffeeOriginData(
                country = "Burundi",
                flag = "🇧🇮",
                continent = "Africa",
                regions = "Kayanza, Ngozi, Muyinga, Gitega",
                altitude = "1,650 – 2,100m",
                harvest = "April – July",
                commonVarieties = "Red Bourbon, Jackson",
                commonProcesses = "Fully Washed (Double Fermentation), Natural",
                cupProfile = "Juicy stone fruit, sweet figs, pomegranate, spiced black tea, clean citric lime, and silky sweet mouthfeel.",
                terroirNotes = "Dense network of smallholder farmers growing heirloom Bourbons on steep highland ridges. High altitude and cool nights preserve striking malic and citric acidity."
            ),
            CoffeeOriginData(
                country = "Tanzania",
                flag = "🇹🇿",
                continent = "Africa",
                regions = "Mount Kilimanjaro, Arusha, Mbeya, Tarime, Kigoma",
                altitude = "1,400 – 2,000m",
                harvest = "July – December",
                commonVarieties = "Bourbon (N39), Kent, Blue Mountain selections",
                commonProcesses = "Fully Washed",
                cupProfile = "Bright blackberry, crisp cedar wood, black tea, sweet Meyer lemon, and round medium body.",
                terroirNotes = "Diverse microclimates stretching from the volcanic slopes of Mount Kilimanjaro in the north to the rolling southern highlands of Mbeya. Famous for distinctive round Peaberry separations."
            ),
            CoffeeOriginData(
                country = "Uganda",
                flag = "🇺🇬",
                continent = "Africa",
                regions = "Mount Elgon (Bugisu), Rwenzori Mountains (Mountains of the Moon), West Nile",
                altitude = "1,500 – 2,200m",
                harvest = "October – February (Elgon), April – July (Fly)",
                commonVarieties = "SL-14, SL-28, Bugisu Local, Catimor",
                commonProcesses = "Washed, Natural",
                cupProfile = "Dark dried fruits, prune, molasses, red currant, cocoa, and full syrupy body.",
                terroirNotes = "Mount Elgon in eastern Uganda provides mineral-dense volcanic soils and high elevation. Investments in community processing have elevated Ugandan specialty Arabica onto the world stage."
            ),
            CoffeeOriginData(
                country = "Colombia",
                flag = "🇨🇴",
                continent = "South America",
                regions = "Huila, Cauca, Nariño, Tolima, Antioquia, Santander, Quindío",
                altitude = "1,400 – 2,150m",
                harvest = "September – December (Main), April – June (Mitaca fly crop)",
                commonVarieties = "Castillo, Caturra, Pink Bourbon, Colombia, Tabi, Geisha",
                commonProcesses = "Washed, Honey, Anaerobic Fermentations",
                cupProfile = "Crisp red apple, panela raw cane sugar, sweet milk chocolate, juicy stone fruit, and balanced citric-malic acidity.",
                terroirNotes = "Three Andean mountain ranges (cordilleras) carve diverse microclimates allowing year-round fresh harvests with cool mountain nights and rich volcanic and alluvial soils."
            ),
            CoffeeOriginData(
                country = "Brazil",
                flag = "🇧🇷",
                continent = "South America",
                regions = "Sul de Minas, Cerrado Mineiro, Mogiana, Matas de Minas, Espirito Santo",
                altitude = "800 – 1,350m",
                harvest = "May – September",
                commonVarieties = "Yellow Bourbon, Red/Yellow Catuai, Mundo Novo, Topázio",
                commonProcesses = "Natural, Pulped Natural (Cereja Descascada)",
                cupProfile = "Dark chocolate fudge, roasted hazelnut, toasted almond, low malic acidity, heavy syrupy body, and thick crema.",
                terroirNotes = "The world's largest producer. Expansive rolling terrain enables mechanical picking and vast sun-drying patios yielding exceptionally sweet, nutty profiles essential for classic espresso."
            ),
            CoffeeOriginData(
                country = "Peru",
                flag = "🇵🇪",
                continent = "South America",
                regions = "Cajamarca (Jaén, San Ignacio), Cusco, Junín, San Martín",
                altitude = "1,300 – 2,050m",
                harvest = "April – September",
                commonVarieties = "Typica, Caturra, Bourbon, Pache, Catimor",
                commonProcesses = "Fully Washed, Natural",
                cupProfile = "Smooth milk chocolate, sweet toffee, vanilla cream, crisp red apple, and gentle balanced acidity.",
                terroirNotes = "Grown primarily by smallholder indigenous families on the lush eastern slopes of the Andes. Shade-grown under diverse canopy trees with high prevalence of organic certification."
            ),
            CoffeeOriginData(
                country = "Guatemala",
                flag = "🇬🇹",
                continent = "Latin America",
                regions = "Antigua, Huehuetenango, Atitlán, Cobán, Fraijanes, San Marcos",
                altitude = "1,400 – 2,000m",
                harvest = "December – April",
                commonVarieties = "Bourbon, Caturra, Catuai, Typica, Pacamara",
                commonProcesses = "Washed",
                cupProfile = "Dark cocoa nibs, sweet toffee, green apple, warm cinnamon spice, and sweet orange peel.",
                terroirNotes = "High volcanic valleys sheltered by active volcanic peaks. Antigua's mineral-rich pumice soils and Huehuetenango's dry hot winds from Mexico create exquisite sweetness and complex acidity."
            ),
            CoffeeOriginData(
                country = "Costa Rica",
                flag = "🇨🇷",
                continent = "Latin America",
                regions = "Tarrazú, West Valley, Central Valley, Brunca, Orosi",
                altitude = "1,300 – 1,900m",
                harvest = "December – March",
                commonVarieties = "Caturra, Catuai, Villa Sarchi, Geisha, SL-28",
                commonProcesses = "Honey (White, Yellow, Red, Black), Washed, Natural",
                cupProfile = "Honeydew melon, raw sugarcane, sweet apricot, yellow plum, clean silky body, and refined malic acidity.",
                terroirNotes = "Pioneer of the artisan micro-mill revolution, where small family farms control depulping and precise honey mucilage retention. Tarrazú valley produces world-class dense beans."
            ),
            CoffeeOriginData(
                country = "Panama",
                flag = "🇵🇦",
                continent = "Latin America",
                regions = "Boquete, Volcán, Renacimiento (Chiriquí Province)",
                altitude = "1,500 – 2,050m",
                harvest = "January – April",
                commonVarieties = "Geisha (Gesha), Typica, Pacamara, Catuai",
                commonProcesses = "Washed, Natural, Anaerobic, Slow Dry",
                cupProfile = "Extraordinary jasmine perfume, fresh bergamot, lemongrass, white peach, elderflower, and sparkling champagne finish.",
                terroirNotes = "Microclimates on the slopes of Volcán Barú blessed with misty winds (bajareque) and cool cloud cover that slow cherry ripening, maximizing aromatics and organic acids."
            ),
            CoffeeOriginData(
                country = "El Salvador",
                flag = "🇸🇻",
                continent = "Latin America",
                regions = "Santa Ana (Apaneca-Ilamatepec), Chalatenango, Usulután",
                altitude = "1,200 – 1,850m",
                harvest = "November – March",
                commonVarieties = "Bourbon, Pacas, Pacamara, Orange Bourbon",
                commonProcesses = "Washed, Honey, Natural",
                cupProfile = "Brown sugar sweetness, chocolate fudge, dried apricot, sweet baking spices, and creamy buttery body.",
                terroirNotes = "The birthplace of the Pacas and Pacamara cultivars. Over 60% of coffee land remains dedicated to traditional shade-grown heritage Bourbons on volcanic cordilleras."
            ),
            CoffeeOriginData(
                country = "Honduras",
                flag = "🇭🇳",
                continent = "Latin America",
                regions = "Santa Bárbara, Marcala, Copán, Comayagua, El Paraíso",
                altitude = "1,300 – 1,900m",
                harvest = "December – April",
                commonVarieties = "Pacas, Caturra, Catuai, Bourbon, Lempira, Parainema",
                commonProcesses = "Washed, Natural, Solar Drying on African beds",
                cupProfile = "Sweet black cherry, dark toffee, tropical pineapple, bright peach acidity, and velvety body.",
                terroirNotes = "The largest producer in Central America. Santa Bárbara's steep slopes and lake microclimates create pristine conditions for complex, fruit-forward specialty lots."
            ),
            CoffeeOriginData(
                country = "Mexico",
                flag = "🇲🇽",
                continent = "Latin America",
                regions = "Chiapas (Soconusco), Oaxaca (Pluma Hidalgo), Veracruz (Coatepec), Puebla",
                altitude = "1,100 – 1,800m",
                harvest = "November – March",
                commonVarieties = "Typica, Bourbon, Maragogype, Caturra, Mundo Novo, Marsellesa",
                commonProcesses = "Washed",
                cupProfile = "Milk chocolate, roasted pecan, brown sugar, red apple, gentle citric acidity, and light-medium body.",
                terroirNotes = "Cultivated largely by smallholder indigenous cooperatives under dense shade canopies. Oaxaca's Pluma Hidalgo and Chiapas' Sierra Madre mountains produce sweet, elegant coffees."
            ),
            CoffeeOriginData(
                country = "Indonesia",
                flag = "🇮🇩",
                continent = "Asia & Pacific",
                regions = "Sumatra (Aceh / Lake Toba), Java, Bali (Kintamani), Sulawesi (Toraja), Flores",
                altitude = "1,100 – 1,750m",
                harvest = "September – December & April – June",
                commonVarieties = "Typica, Ateng, Tim Tim, Sigarar Utang, S795",
                commonProcesses = "Wet-Hulled (Giling Basah), Washed, Natural",
                cupProfile = "Deep cedar wood, pipe tobacco, dark cocoa, herbal spice, low acidity, and thick viscous mouthfeel.",
                terroirNotes = "Equatorial volcanic islands with intense rainfall. The traditional Giling Basah method hulls wet parchment at 30% moisture to speed drying, creating iconic earthy depth."
            ),
            CoffeeOriginData(
                country = "India",
                flag = "🇮🇳",
                continent = "Asia & Pacific",
                regions = "Karnataka (Chikmagalur, Coorg, Baba Budan Giri), Kerala (Wayanad), Tamil Nadu",
                altitude = "1,000 – 1,600m",
                harvest = "November – February",
                commonVarieties = "Kent, S795, Cauvery (Catimor), Selection 9",
                commonProcesses = "Washed, Monsooned Malabar, Natural",
                cupProfile = "Warm cardamom, clove, dark chocolate, sweet malt, mild acidity, and heavy creamy body.",
                terroirNotes = "Historical home of coffee outside Africa (Baba Budan brought seven seeds from Yemen ~1670). Grown under dense two-tier shade trees intercropped with pepper, cardamom, and citrus."
            ),
            CoffeeOriginData(
                country = "Papua New Guinea",
                flag = "🇵🇬",
                continent = "Asia & Pacific",
                regions = "Wahgi Valley (Western Highlands), Eastern Highlands, Chimbu",
                altitude = "1,400 – 2,050m",
                harvest = "April – September",
                commonVarieties = "Arusha, Bourbon, Blue Mountain (derived from Jamaica in the 1930s)",
                commonProcesses = "Fully Washed",
                cupProfile = "Tropical mango, sweet grapefruit, cane sugar, clean savory herbal notes, and velvety rich body.",
                terroirNotes = "High, fertile valleys with pristine volcanic soil. Plantings originated from Jamaican Blue Mountain seeds brought in the 1930s, yielding sparkling sweetness and heavy mouthfeel."
            )
        )
    }

    val filteredOrigins = remember(searchQuery, selectedContinent, origins) {
        val exactOrContains = origins.filter { origin ->
            val matchesContinent = selectedContinent == "All" ||
                (selectedContinent == "Latin America" && (origin.continent == "Latin America" || origin.continent == "South America")) ||
                origin.continent == selectedContinent

            val matchesSearch = searchQuery.isBlank() ||
                origin.country.contains(searchQuery, ignoreCase = true) ||
                origin.regions.contains(searchQuery, ignoreCase = true) ||
                origin.commonVarieties.contains(searchQuery, ignoreCase = true) ||
                origin.cupProfile.contains(searchQuery, ignoreCase = true)

            matchesContinent && matchesSearch
        }
        // If opened with an auto-filled origin that isn't an exact card in the atlas, still keep cards browseable when needed
        exactOrContains
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search Filter with quick clear button
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search country, region, profile, variety…", fontSize = 12.sp, color = CoffeeTextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextMuted, modifier = Modifier.size(16.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear origin filter", tint = CoffeeTextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("origins_search_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CoffeeSurface,
                unfocusedContainerColor = CoffeeSurface,
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText
            ),
            shape = RoundedCornerShape(10.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Region Filter Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(continents) { continent ->
                val isSelected = selectedContinent == continent
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) CoffeePrimary else CoffeeSurface)
                        .border(1.dp, if (isSelected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                        .clickable { selectedContinent = continent }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = continent,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) CoffeeBackground else CoffeeText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "🌍 The Bean Belt, Altitude & Terroir",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Specialty coffee is cultivated along the equatorial Bean Belt. Elevated farms (1,400m–2,200m) feature cooler mountain air, extending the cherry maturation period so complex sugars, organic fruit acids, and floral aromatics develop fully before harvest.",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            items(filteredOrigins) { origin ->
                val isExpanded = expandedCountry == origin.country
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { expandedCountry = if (isExpanded) null else origin.country },
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isExpanded) CoffeePrimary.copy(alpha = 0.5f) else CoffeeBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = origin.flag, fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = origin.country,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = CoffeeText
                                    )
                                    Text(
                                        text = "Altitude: ${origin.altitude} • ${origin.continent}",
                                        fontSize = 11.sp,
                                        color = CoffeePrimary
                                    )
                                }
                            }
                            Text(
                                text = if (isExpanded) "▲ Close" else "▼ Details",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeePrimary
                            )
                        }

                        if (isExpanded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = CoffeeBorder)
                            Spacer(modifier = Modifier.height(8.dp))

                            InfoField(label = "📍 Growing Regions", value = origin.regions)
                            InfoField(label = "🗓️ Harvest Cycle", value = origin.harvest)
                            InfoField(label = "🌱 Common Varieties", value = origin.commonVarieties)
                            InfoField(label = "💧 Traditional Processing", value = origin.commonProcesses)
                            InfoField(label = "✨ Cup Profile", value = origin.cupProfile, highlight = true)
                            InfoField(label = "🌋 Terroir & Soil", value = origin.terroirNotes)
                        }
                    }
                }
            }

            if (filteredOrigins.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No exact origin entry for \"${searchQuery.ifBlank { selectedContinent }}\"",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CoffeePrimary)
                                    .clickable {
                                        searchQuery = ""
                                        selectedContinent = "All"
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("btn_show_all_origins")
                            ) {
                                Text(
                                    text = "Show All Origins",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeBackground
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 2: VARIETIES (SORTED FROM ORIGINS)
// ==========================================

data class VarietyData(
    val name: String,
    val originRegion: String,
    val originCategory: String,
    val lineage: String,
    val badge: String,
    val colorDot: Color,
    val cupProfile: String,
    val agronomicTraits: String,
    val historyDescription: String
)

@Composable
private fun VarietiesTabContent(
    initialVarietyQuery: String = ""
) {
    var searchQuery by remember(initialVarietyQuery) { mutableStateOf(initialVarietyQuery) }
    var selectedOriginCategory by remember { mutableStateOf("All Origins") }

    val originFilters = remember {
        listOf("All Origins", "Ethiopia", "Bourbon & Typica", "Latin America", "East Africa", "Asia & Hybrids")
    }

    // Varieties ordered sequentially by origin lineage:
    // 1. Ethiopian Indigenous Heirlooms & Wild Forest
    // 2. Ancestral Diaspora (Typica & Bourbon lineages)
    // 3. Latin American Natural & Dwarf Mutations
    // 4. East African Research Selections
    // 5. Asia, India & Rust-Resistant Hybrids
    val varieties = remember {
        listOf(
            // 1. ETHIOPIA (WILD ARABICA & INDIGENOUS LANDRACES)
            VarietyData(
                name = "Ethiopian Indigenous Heirloom",
                originRegion = "Ethiopia (Indigenous Forest & Garden Landraces)",
                originCategory = "Ethiopia",
                lineage = "Wild Coffea Arabica landraces cultivated across Ethiopian forests and family plots",
                badge = "ANCIENT HEIRLOOM",
                colorDot = Color(0xFF8E24AA),
                cupProfile = "Perfumed white jasmine, bergamot citrus, ripe peach, dried apricot, honeysuckle sweetness, and sparkling lemon tea clarity.",
                agronomicTraits = "Incomparable genetic diversity; natural vigor under indigenous forest shade; exceptional response to high elevations (1,800m–2,250m).",
                historyDescription = "Ethiopia is the sole botanical birthplace of Coffea Arabica. Rather than single cloned varieties, Ethiopian coffees represent thousands of distinct regional heirloom landraces (such as Kurume, Dega, Wolisho, and wild forest selections) cultivated by generations of smallholder families."
            ),
            VarietyData(
                name = "Geisha (Gesha)",
                originRegion = "Ethiopia (Gori Gesha Forest) → Panama",
                originCategory = "Ethiopia",
                lineage = "Wild forest landrace collected from southwestern Ethiopia in 1931",
                badge = "WORLD BENCHMARK FLORAL",
                colorDot = Color(0xFFBA68C8),
                cupProfile = "Unrivaled white jasmine bouquet, fresh bergamot, lemongrass, elderflower, white peach, mandarin orange, and champagne clarity.",
                agronomicTraits = "Very tall, slender tree with elongated leaves and wide branch internodes. Demands high altitudes (1,600m+) and cool mountain mist; low cherry yield.",
                historyDescription = "Collected in 1931 near the mountain forests of Gesha in Ethiopia, propagated in Tanzania and Costa Rica (CATIE), and later planted in Boquete, Panama. Rediscovered in 2004 by the Peterson family at Hacienda La Esmeralda, transforming specialty coffee expectations."
            ),

            // 2. BOURBON & TYPICA FOUNDATION (RÉUNION ISLAND, YEMEN, COLOMBIA)
            VarietyData(
                name = "Typica",
                originRegion = "Yemen & Early Dutch/French Diaspora",
                originCategory = "Bourbon & Typica",
                lineage = "Ancestral variety that formed the foundation of early global Arabica cultivation",
                badge = "HERITAGE LINEAGE",
                colorDot = Color(0xFF4CAF50),
                cupProfile = "Exceptional cup cleanliness, gentle sweet citric acidity, delicate floral top notes, toffee, and light-to-medium silky body.",
                agronomicTraits = "Tall tree with bronze-tipped young shoots, long branches, elongated seeds, low yield, and high susceptibility to leaf rust.",
                historyDescription = "Taken from Yemen to Java by the Dutch, then to Amsterdam Botanical Gardens in 1706. A descendant plant presented to King Louis XIV of France became the progenitor of nearly all historic coffee plantations across the Caribbean and Americas."
            ),
            VarietyData(
                name = "Red Bourbon",
                originRegion = "Réunion (Bourbon) Island",
                originCategory = "Bourbon & Typica",
                lineage = "Natural mutation of ancestral Arabica on Bourbon Island",
                badge = "CLASSIC SWEETNESS",
                colorDot = Color(0xFFE53935),
                cupProfile = "High natural sweetness, complex caramel, stone fruits (plum, black cherry), balanced malic acidity, and butterscotch finish.",
                agronomicTraits = "Broad leaves with green tips, medium-to-high yields compared to Typica, vulnerable to coffee leaf rust and nematodes.",
                historyDescription = "French missionaries introduced trees from Yemen to Île Bourbon (now Réunion) in 1715. The mutation developed denser fruit clusters and higher sweetness, later becoming the historic quality baseline across Latin America and East Africa."
            ),
            VarietyData(
                name = "Yellow Bourbon",
                originRegion = "Réunion Lineage → São Paulo, Brazil (1930)",
                originCategory = "Bourbon & Typica",
                lineage = "Natural recessive mutation of Red Bourbon documented in Pederneiras",
                badge = "CITRUS & FLORAL",
                colorDot = Color(0xFFFDD835),
                cupProfile = "Vibrant citrus sweetness, sweet Meyer lemon, delicate honeysuckle blossoms, clean sugarcane, and creamy round body.",
                agronomicTraits = "Ripens bright golden yellow due to homozygous recessive genetics; prone to sunburn without appropriate agroforestry shade canopy.",
                historyDescription = "First documented around 1930 in São Paulo, Brazil. Extensively planted throughout Brazil and Central America for its distinct sweetness and floral brightness in pulped natural lots."
            ),
            VarietyData(
                name = "Pink Bourbon",
                originRegion = "Huila, Colombia (San Adolfo, Acevedo)",
                originCategory = "Bourbon & Typica",
                lineage = "Spontaneous mutation exhibiting surprising wild Ethiopian landrace genetic markers",
                badge = "EXOTIC & PAPAYA",
                colorDot = Color(0xFFFF80AB),
                cupProfile = "Striking pink grapefruit, white peach, jasmine, tropical papaya, sparkling effervescence, and clean tea-like elegance.",
                agronomicTraits = "Ripens to an unmistakable salmon-pink color; elongated cherries; vigorous branch architecture requiring high elevation.",
                historyDescription = "Discovered in the high mountains of Acevedo, Huila, Colombia. Long presumed to be a simple Red x Yellow Bourbon cross, modern genetic testing revealed strong Ethiopian landrace markers, explaining its extraordinary floral complexity."
            ),
            VarietyData(
                name = "Orange Bourbon",
                originRegion = "El Salvador & Latin America",
                originCategory = "Bourbon & Typica",
                lineage = "Spontaneous natural cross between Red and Yellow Bourbon strains",
                badge = "HONEY & APRICOT",
                colorDot = Color(0xFFFB8C00),
                cupProfile = "Ripe apricot, orange blossom, sweet wild honey nectar, milk chocolate, and smooth juicy balance.",
                agronomicTraits = "Uniform orange cherries when cultivated in isolation; moderate disease susceptibility similar to parent Bourbons.",
                historyDescription = "Documented across Central America, particularly on historic estate farms in Santa Ana, El Salvador. Celebrated for harmonizing Yellow Bourbon's floral brightness with Red Bourbon's rich syrupy body."
            ),

            // 3. LATIN AMERICAN CULTIVARS & MUTATIONS
            VarietyData(
                name = "Caturra",
                originRegion = "Minas Gerais, Brazil → Central America",
                originCategory = "Latin America",
                lineage = "Single-gene dwarf mutation of Red Bourbon discovered in 1937",
                badge = "COMPACT DWARF & BRIGHT",
                colorDot = Color(0xFF29B6F6),
                cupProfile = "Crisp citric acidity (lemon/lime), sweet red apple, light-to-medium clean body, and sweet cane sugar finish.",
                agronomicTraits = "Compact dwarf stature enables dense planting (up to 10,000 trees/ha) and faster, more efficient hand picking.",
                historyDescription = "Selected by the Instituto Agronômico de Campinas (IAC) in Brazil. Revolutionized coffee agriculture across Colombia and Central America in the mid-20th century."
            ),
            VarietyData(
                name = "Pacas",
                originRegion = "Santa Ana, El Salvador (1949)",
                originCategory = "Latin America",
                lineage = "Spontaneous single-gene dwarf mutation of Bourbon identified on the Pacas family farm",
                badge = "SWEET & BALANCED",
                colorDot = Color(0xFF26A69A),
                cupProfile = "Sweet milk chocolate, round citric notes, dried stone fruit, and smooth comforting caramel.",
                agronomicTraits = "Compact bushy tree, highly resilient on rocky volcanic slopes and resistant to strong winds.",
                historyDescription = "Discovered in 1949 by Fernando Alberto Pacas Figueroa in Santa Ana, El Salvador. Accounted for up to 25% of El Salvador's total coffee production and served as the parent of Pacamara."
            ),
            VarietyData(
                name = "Villa Sarchi",
                originRegion = "Alajuela, Costa Rica (1950s)",
                originCategory = "Latin America",
                lineage = "Natural dwarf mutation of Bourbon found near Sarchí village",
                badge = "MALIC ACIDITY & APPLE",
                colorDot = Color(0xFF66BB6A),
                cupProfile = "Crisp green apple acidity, sweet grape, cane syrup sweetness, and silky refined body.",
                agronomicTraits = "Compact stature, thrives in steep highland altitudes with strong resistance to gusty winds.",
                historyDescription = "Identified in the 1950s near the craft village of Sarchí in the West Valley of Costa Rica. Thrives under organic and high-elevation conditions."
            ),
            VarietyData(
                name = "Maragogype",
                originRegion = "Bahia, Brazil (1870)",
                originCategory = "Latin America",
                lineage = "Spontaneous giant mutation of Typica discovered in Bahia",
                badge = "ELEPHANT BEAN",
                colorDot = Color(0xFF78909C),
                cupProfile = "Delicate floral aromatics, sweet cedar, mild stone fruit, balanced soft acidity, and light body.",
                agronomicTraits = "Enormous tree with giant leaves, elongated branch spacing, and massive seeds (elephant beans); low yield per hectare.",
                historyDescription = "Discovered in 1870 near Maragogipe in Bahia, Brazil. Prized for its novelty size and as the parent of celebrated hybrids like Pacamara."
            ),
            VarietyData(
                name = "Mundo Novo",
                originRegion = "São Paulo, Brazil (1943)",
                originCategory = "Latin America",
                lineage = "Spontaneous natural hybrid between Typica (Sumatra) and Red Bourbon",
                badge = "ROBUST BODY & COCOA",
                colorDot = Color(0xFF8D6E63),
                cupProfile = "Dark chocolate, roasted nuts, caramel, heavy syrupy body, and gentle sweet acidity.",
                agronomicTraits = "Tall, vigorous tree with high cherry production and strong resistance to wind; late ripening.",
                historyDescription = "Discovered in Mineiros do Tietê, São Paulo, in 1943. One of Brazil's most successful commercial varieties, balancing Typica sweetness with Bourbon productivity."
            ),
            VarietyData(
                name = "Catuai",
                originRegion = "Campinas, Brazil (1949/1972)",
                originCategory = "Latin America",
                lineage = "Artificial cross between Caturra (dwarf stature) and Mundo Novo (vigor)",
                badge = "VERSATILE & SWEET",
                colorDot = Color(0xFFFFB300),
                cupProfile = "Sweet caramel, brown sugar, milk chocolate, toffee, and balanced citrus acidity.",
                agronomicTraits = "Semi-dwarf stature with tenacious fruit retention against heavy rain and mechanical shaking; available in Red and Yellow forms.",
                historyDescription = "Bred in 1949 by IAC in Brazil and released in 1972. Widely adopted across Brazil, Honduras, and Costa Rica for its dependable productivity and sweetness."
            ),
            VarietyData(
                name = "Pacamara",
                originRegion = "El Salvador (ISIC, 1958)",
                originCategory = "Latin America",
                lineage = "Artificial cross between Pacas (dwarf Bourbon) and Maragogype (giant Typica)",
                badge = "SAVORY & GUAVA",
                colorDot = Color(0xFF5D4037),
                cupProfile = "Tropical guava, tamarind, dried red currant, baking spices, dark chocolate, and unique savory sweet complexity.",
                agronomicTraits = "Intermediate stature with oversized elephant beans; requires skilled roast profiling to ensure complete core heat penetration.",
                historyDescription = "Created through 30 years of pedigree selection by the Salvadoran Institute for Coffee Research (ISIC) in El Salvador. A perennial favorite in Cup of Excellence competitions worldwide."
            ),

            // 4. EAST AFRICAN RESEARCH SELECTIONS
            VarietyData(
                name = "SL-28 & SL-34",
                originRegion = "Kenya (Scott Agricultural Laboratories, 1930s)",
                originCategory = "East Africa",
                lineage = "Selected in the 1930s by Scott Labs from drought-resistant East African Arabicas",
                badge = "SIGNATURE BLACKCURRANT",
                colorDot = Color(0xFFE91E63),
                cupProfile = "Juicy blackcurrant, dark berry jam, ruby red grapefruit, sparkling phosphoric acidity, and winey savory complexity.",
                agronomicTraits = "SL-28 thrives at high altitude with superior drought tolerance; SL-34 features dark bronze shoots and thrives in heavy rainfall.",
                historyDescription = "Identified by Scott Agricultural Laboratories in Kenya during the 1930s. Regarded globally as the benchmark for vibrant East African acidity and complex berry profiles."
            ),
            VarietyData(
                name = "Batian & Ruiru 11",
                originRegion = "Kenya (Coffee Research Station, Ruiru)",
                originCategory = "East Africa",
                lineage = "Advanced backcrosses incorporating SL-28, SL-34, Rume Sudan, and Timor Hybrid",
                badge = "RUST & DISEASE RESISTANT",
                colorDot = Color(0xFF00ACC1),
                cupProfile = "Ripe blackberry, citric lemon, dark chocolate, and clean balanced cup with SL-28 flavor traits.",
                agronomicTraits = "Resistant to Coffee Leaf Rust (CLR) and Coffee Berry Disease (CBD); Ruiru 11 is compact, Batian is a tall true-breeding tree.",
                historyDescription = "Bred in Ruiru, Kenya, to protect farmers against devastating fungal diseases while preserving the iconic Kenyan cup quality."
            ),
            VarietyData(
                name = "Jackson & Mibirizi",
                originRegion = "Rwanda & Burundi (Great Lakes)",
                originCategory = "East Africa",
                lineage = "Historical Bourbon-derived selections adapted to the Great Lakes rift valley",
                badge = "BLACK TEA & CHERRY",
                colorDot = Color(0xFFEC407A),
                cupProfile = "Black tea, dark red cherry, tart cranberry, sweet lime zest, and floral wildflower honey.",
                agronomicTraits = "Thrives on steep volcanic hillsides at 1,700m–2,100m in the Great Lakes region.",
                historyDescription = "Introduced by missionaries in the early 20th century. Mibirizi was Rwanda's first variety, complemented by Jackson selections from India/Kenya, yielding pristine, tea-like Great Lakes cups."
            ),

            // 5. ASIA, INDIA & DISEASE-RESISTANT HYBRIDS
            VarietyData(
                name = "Kent",
                originRegion = "Mysore, India (1920) → East Africa",
                originCategory = "Asia & Hybrids",
                lineage = "Single-tree selection of Typica exhibiting early rust resistance",
                badge = "INDIAN HERITAGE",
                colorDot = Color(0xFF43A047),
                cupProfile = "Smooth baker's chocolate, mild spice, sweet hazelnut, and soft balanced acidity.",
                agronomicTraits = "Tall tree with vigorous growth, initially resistant to early leaf rust races; widespread in India, Kenya, and Tanzania.",
                historyDescription = "Selected by plantation owner L.P. Kent in 1920 on Doddengoodda Estate in Mysore, India. Spread to East Africa where it contributed to local cultivars like K7."
            ),
            VarietyData(
                name = "S795 (Jember)",
                originRegion = "Balehonnur, India (1940s) → Indonesia",
                originCategory = "Asia & Hybrids",
                lineage = "Cross between Kent and S288 (a natural Arabica x Coffea liberica hybrid)",
                badge = "HERBAL SPICE & MAPLE",
                colorDot = Color(0xFF3949AB),
                cupProfile = "Rich cedar, warm baking spice, maple sweetness, brown sugar, and heavy syrup mouthfeel.",
                agronomicTraits = "Strong rust resistance and high yield; known as 'Jember' in Indonesia where it is prized across Sumatra, Java, and Bali.",
                historyDescription = "Bred by the Balehonnur Coffee Research Station in India in the 1940s and widely distributed to Indonesian growers, becoming an Indonesian specialty staple."
            ),
            VarietyData(
                name = "Catimor & Sarchimor",
                originRegion = "CIFC, Portugal → Worldwide",
                originCategory = "Asia & Hybrids",
                lineage = "Crosses of Hibrido de Timor (natural Arabica x Robusta) with Caturra or Villa Sarchi",
                badge = "DISEASE IMMUNITY",
                colorDot = Color(0xFF546E7A),
                cupProfile = "Herbal spice, dark cocoa, walnut, rustic dark berry notes, and heavy full body.",
                agronomicTraits = "High genetic resistance to many races of leaf rust; short compact stature and prolific cherry yields.",
                historyDescription = "Bred in Oeiras, Portugal, at the Centro de Investigação das Ferrugens do Cafeeiro (CIFC) to safeguard coffee farming against global rust epidemics."
            )
        )
    }

    val filteredVarieties = remember(searchQuery, selectedOriginCategory, varieties) {
        fun normAlphaNum(s: String): String = s.lowercase().replace(Regex("""[^a-z0-9]"""), "")
        val queryTokens = searchQuery
            .split(Regex("[,&/+]"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        varieties.filter { variety ->
            val matchesCategory = selectedOriginCategory == "All Origins" ||
                variety.originCategory == selectedOriginCategory

            val matchesSearch = if (queryTokens.isEmpty()) {
                true
            } else {
                val varietyBlob = "${variety.name} ${variety.originRegion} ${variety.lineage} ${variety.cupProfile}"
                val varietyNorm = normAlphaNum(variety.name)
                queryTokens.any { token ->
                    val tokenNorm = normAlphaNum(token)
                    varietyBlob.contains(token, ignoreCase = true) ||
                        (tokenNorm.length >= 2 && (varietyNorm.contains(tokenNorm) || tokenNorm.contains(varietyNorm))) ||
                        (token.equals("geisha (gesha)", ignoreCase = true) && variety.name.contains("Geisha", ignoreCase = true)) ||
                        (token.equals("bourbon", ignoreCase = true) && variety.name.contains("Bourbon", ignoreCase = true))
                }
            }

            matchesCategory && matchesSearch
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search Filter with quick clear button
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search variety, origin, lineage, profile…", fontSize = 12.sp, color = CoffeeTextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextMuted, modifier = Modifier.size(16.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear variety filter", tint = CoffeeTextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("varieties_search_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CoffeeSurface,
                unfocusedContainerColor = CoffeeSurface,
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText
            ),
            shape = RoundedCornerShape(10.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Origin Filter Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(originFilters) { originCat ->
                val isSelected = selectedOriginCategory == originCat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) CoffeePrimary else CoffeeSurface)
                        .border(1.dp, if (isSelected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                        .clickable { selectedOriginCategory = originCat }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = originCat,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) CoffeeBackground else CoffeeText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "🧬 Botany, Lineage & Origin Geography",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Coffea Arabica is a self-pollinating allotetraploid species (44 chromosomes). Below, varieties are sorted geographically from their evolutionary origin: starting in Ethiopia with wild indigenous heirlooms, through the ancestral Bourbon and Typica diaspora, Latin American dwarf mutations, East African research selections, and Asian disease-resistant hybrids.",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            items(filteredVarieties) { variety ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(variety.colorDot, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = variety.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = CoffeeText
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .background(CoffeeSurfaceVariant, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = variety.badge,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeePrimary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "📍 Origin: ${variety.originRegion}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeePrimary
                        )
                        Text(
                            text = "🧬 Lineage: ${variety.lineage}",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = CoffeeBorder)
                        Spacer(modifier = Modifier.height(6.dp))

                        InfoField(label = "✨ Cup Profile", value = variety.cupProfile, highlight = true)
                        InfoField(label = "🌾 Agronomy", value = variety.agronomicTraits)
                        InfoField(label = "📖 Origin History", value = variety.historyDescription)
                    }
                }
            }

            if (filteredVarieties.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No exact variety entry for \"${searchQuery.ifBlank { selectedOriginCategory }}\"",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CoffeePrimary)
                                    .clickable {
                                        searchQuery = ""
                                        selectedOriginCategory = "All Origins"
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("btn_show_all_varieties")
                            ) {
                                Text(
                                    text = "Show All Varieties",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeBackground
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 3: PROCESSING
// ==========================================

data class ProcessData(
    val title: String,
    val iconEmoji: String,
    val summary: String,
    val steps: List<String>,
    val flavorImpact: String,
    val roastAdvice: String
)

@Composable
private fun ProcessingTabContent() {
    val processes = remember {
        listOf(
            ProcessData(
                title = "Washed (Wet Process)",
                iconEmoji = "💧",
                summary = "Cherry skin and sticky pulp (mucilage) are removed prior to drying using fermentation and clean water.",
                steps = listOf(
                    "Cherries are floated in water channels to remove underripe floaters.",
                    "Mechanical pulpers strip outer fruit skins, leaving mucilage-coated seeds.",
                    "Fermentation in concrete or stainless tanks (12–36 hours) breaks down pectin via enzymatic action.",
                    "Washed thoroughly in fresh spring water channels.",
                    "Spread on raised African beds or clean patios, dried to 10%–12% moisture over 8–15 days."
                ),
                flavorImpact = "The purest expression of variety and soil. Sparkling citric/malic acidity, crystal-clear floral notes, light elegant body, and clean finish.",
                roastAdvice = "Ideal for light filter roasts where delicate acidity and floral top notes are showcased without roast interference."
            ),
            ProcessData(
                title = "Natural (Dry Process)",
                iconEmoji = "☀️",
                summary = "Whole ripe cherries are sun-dried intact without removing skin or pulp.",
                steps = listOf(
                    "Ripe whole cherries are harvested and sorted by flotation.",
                    "Spread directly onto raised ventilated beds or drying patios.",
                    "Turned hourly throughout the day for 2 to 4 weeks to prevent mold and ensure uniform drying.",
                    "Fruit flesh slowly shrivels and hardens like a raisin.",
                    "Dry hulling machines peel away the dried outer fruit pod at the final milling stage."
                ),
                flavorImpact = "Wild berry sweetness (blueberry, strawberry, raspberry), winey stone fruits, jammy sweetness, heavy syrup body, and muted sharp acidity.",
                roastAdvice = "Contains more surface sugars that caramelize rapidly. Apply gentle development time to preserve fruit sweetness without scorched bitterness."
            ),
            ProcessData(
                title = "Honey / Pulped Natural",
                iconEmoji = "🍯",
                summary = "Skin is pulped off, but varying amounts of sticky sugary mucilage are left on the parchment during drying.",
                steps = listOf(
                    "Depulpers calibrate exact mucilage retention without water washing.",
                    "White Honey: ~90% mucilage stripped; fast sun-drying (7–10 days). Crisp, clean, delicate sugar sweetness.",
                    "Yellow Honey: ~50% mucilage retained; turned frequently in full sun (8–12 days). Mild apricot and sweet lemon.",
                    "Red Honey: ~20%–25% mucilage retained; dried under partial shade (12–18 days). Sweet berries, caramel.",
                    "Black Honey: 0% mucilage removed; dried under full shade tarps (20–30 days) with minimal turning. Jammy, dark molasses, heavy body."
                ),
                flavorImpact = "Harmonious bridge between Washed clarity and Natural body. Preserves delicate citric acidity while adding creamy mouthfeel and honey sweetness.",
                roastAdvice = "Versatile for both pour-over and sweet, velvety espresso shots."
            ),
            ProcessData(
                title = "Wet-Hulled (Giling Basah)",
                iconEmoji = "🌴",
                summary = "Traditional Indonesian technique where parchment is removed while beans are still moist (30%–35%).",
                steps = listOf(
                    "Smallholders depulp cherries with hand-cranked wooden machines.",
                    "Fermented overnight in bags or buckets, then rinsed briefly.",
                    "Beans are pre-dried for only 1–2 days until moisture drops to ~30%–35%.",
                    "Special wet-huller machines tear off the soft parchment layer.",
                    "The exposed 'naked' green beans are sun-dried directly on roadsides or patios until reaching 11% moisture."
                ),
                flavorImpact = "Deep forest earthiness, cedar, pipe tobacco, dark chocolate, baking spices, low acidity, and heavy viscous crema.",
                roastAdvice = "Produces irregular dark bluish-green beans. Excellent in traditional dark roasts and espresso milk blends."
            ),
            ProcessData(
                title = "Anaerobic & Carbonic Maceration",
                iconEmoji = "🧪",
                summary = "Fermentation conducted inside sealed oxygen-free tanks with controlled temperature and pressure.",
                steps = listOf(
                    "Ripe whole cherries or depulped beans are loaded into airtight stainless steel or food-grade plastic drums.",
                    "Tanks are flushed with CO2 gas (Carbonic Maceration) or oxygen is purged through one-way airlocks (Anaerobic).",
                    "Fermentation monitored for pH, Brix sugars, and temperature for 48 to 120+ hours.",
                    "Specific microbes (such as Lactobacillus yeasts) produce rare lactic and volatile esters.",
                    "Beans are dried slowly on shaded drying beds."
                ),
                flavorImpact = "Uncanny exotic fruit notes: bubblegum, cinnamon spice, passionfruit, rum-soaked cherries, pineapple, and sweet boozy complexity.",
                roastAdvice = "Highly soluble; extracts rapidly. Brew with slightly cooler water to prevent over-extracting boozy notes."
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "⚙️ Post-Harvest Processing",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Coffee inside the cherry consists of outer skin (exocarp), sweet fruit mucilage (mesocarp), paper parchment (endocarp), silverskin, and the seed. Processing removes these layers down to 10–12% moisture. The method determines how much organic fruit sugar penetrates into the seed before roasting.",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        items(processes) { proc ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = proc.iconEmoji, fontSize = 18.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = proc.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = CoffeeText
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = proc.summary,
                        fontSize = 11.sp,
                        color = CoffeeTextMuted,
                        lineHeight = 15.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = CoffeeBorder)
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Method Steps:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    proc.steps.forEachIndexed { i, step ->
                        Text(
                            text = "${i + 1}. $step",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 15.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    InfoField(label = "✨ Cup Profile Impact", value = proc.flavorImpact, highlight = true)
                    InfoField(label = "🔥 Roasting Guidance", value = proc.roastAdvice)
                }
            }
        }
    }
}

// ==========================================
// TAB 4: SCIENCE & DETAILED BREW GUIDES
// ==========================================

data class BrewRecipeGuide(
    val method: String,
    val badge: String,
    val iconEmoji: String,
    val ratio: String,
    val dose: String,
    val water: String,
    val time: String,
    val temp: String,
    val grindSize: String,
    val targetYield: String,
    val steps: List<String>,
    val proTips: String
)

@Composable
private fun ScienceTabContent() {
    val brewGuides = remember {
        listOf(
            BrewRecipeGuide(
                method = "ESPRESSO",
                badge = "PRESSURE EXTRACTION (9 BAR)",
                iconEmoji = "☕",
                ratio = "1 : 2.0 (Normale Standard)",
                dose = "18.0g freshly ground coffee",
                water = "Filtered soft water (~93.0°C / 200°F)",
                time = "27 – 29 seconds",
                temp = "93°C (92°C for dark, 94°C for light)",
                grindSize = "Fine (clumps together lightly when pinched)",
                targetYield = "36.0g liquid espresso in cup",
                steps = listOf(
                    "Flush group head briefly and wipe portafilter basket dry with a clean cloth.",
                    "Grind 18.0g into basket. Use a WDT needle tool to break clumps and evenly fluff the grounds.",
                    "Level the surface gently. Tamp firmly and level with 15–20 kg pressure until grounds are fully compressed.",
                    "Insert and lock portafilter. Place preheated cup and scale under spouts, tare to 0.0g.",
                    "Start pump and timer immediately. If pre-infusion is available, soak grounds for 3–5 seconds at 3 bar.",
                    "Watch flow: First viscous drops should appear around 5–7 seconds, coalescing into a steady honey-like stream.",
                    "Stop extraction promptly when scale reads 36.0g (between 27–29 seconds).",
                    "Stir espresso with a small spoon before sipping to blend crema oils with sweet dense body."
                ),
                proTips = "Dial-in rules: If shot finishes in <25s (sour/thin), grind finer. If shot finishes in >32s (bitter/dry), grind coarser. Change only one variable at a time!"
            ),
            BrewRecipeGuide(
                method = "V60 / POUR-OVER",
                badge = "PERCOLATION FILTER",
                iconEmoji = "⏳",
                ratio = "1 : 16.6 (60g coffee per 1 Liter)",
                dose = "30.0g medium-fine coffee",
                water = "500.0g filtered water at 94°C",
                time = "3:00 – 3:30 minutes total drawdown",
                temp = "94°C (201°F)",
                grindSize = "Medium-Fine (like kosher sea salt)",
                targetYield = "~430g liquid brew (grounds retain ~2x weight)",
                steps = listOf(
                    "Fold cone paper filter along seam, place in Hario V60 dripper, rinse thoroughly with hot water to eliminate paper taste and preheat server. Discard rinse water.",
                    "Add 30.0g ground coffee into filter. Make a shallow central well with finger, tare scale to 0.0g.",
                    "Phase 1 - The Bloom (0:00 – 0:45): Pour 60g water (2x coffee weight) in spiral circles, ensuring all dry grounds are saturated. Give cone one gentle swirl. Wait 45s to allow CO2 degassing.",
                    "Phase 2 - First Pour (0:45 – 1:30): Pour in steady, slow concentric spirals from center outward (avoiding direct stream onto filter paper) up to 250g.",
                    "Phase 3 - Second Pour (1:30 – 2:15): Continue spiral pouring smoothly until reaching the final target of 500.0g.",
                    "Phase 4 - Drawdown (2:15 – 3:30): Give cone one gentle swirl to wash down clinging grounds and settle a flat coffee bed. Allow liquid to drain completely by 3:00–3:30.",
                    "Swirl carafe to aerate and equalize temperature before pouring into cup."
                ),
                proTips = "If drawdown stalls past 3:45 (muddy/bitter), coarsen grind or check grinder fines. If water drains too fast under 2:30 (sour/weak), grind finer."
            ),
            BrewRecipeGuide(
                method = "COLD BREW",
                badge = "SLOW COLD IMMERSION",
                iconEmoji = "🧊",
                ratio = "1 : 8.0 (Rich Concentrate) or 1 : 12 (Ready to drink)",
                dose = "100.0g coarsely ground coffee",
                water = "800.0g cool filtered water",
                time = "16 – 20 hrs (room temp) or 20 – 24 hrs (refrigerated)",
                temp = "Room temp (20°C) or Chilled (4°C)",
                grindSize = "Coarse (like coarse sea salt or breadcrumbs)",
                targetYield = "~650g rich cold brew concentrate",
                steps = listOf(
                    "Coarsely grind fresh coffee. Avoid fine dust to keep brew crystal-clear and sweet.",
                    "Place grounds in a large brewing jar or French press. Add 800g cool filtered water.",
                    "Stir gently for 30 seconds with a bamboo paddle or spoon to ensure all coffee grounds are fully wetted.",
                    "Seal with airtight lid. Place in refrigerator for 20–24 hours (or cool dark cupboard for 16–18 hours).",
                    "Primary Filtration: Decant liquid through a fine stainless steel mesh strainer to remove coarse grounds.",
                    "Secondary Clarification: Pass concentrate through a rinsed V60 paper filter or cloth to capture micro-fines and oils.",
                    "Transfer clean concentrate into an airtight glass bottle and store in refrigerator (fresh for 10–14 days)."
                ),
                proTips = "Serving: Dilute 1:1 with ice water, tonic water, whole milk, or oat milk. Cold extraction minimizes chlorogenic acid breakdown, yielding natural chocolate sweetness with zero bitterness."
            ),
            BrewRecipeGuide(
                method = "FRENCH PRESS",
                badge = "FULL IMMERSION CLEAN METHOD",
                iconEmoji = "🫖",
                ratio = "1 : 13.3 (75g coffee per 1 Liter for robust body)",
                dose = "30.0g coarsely ground coffee",
                water = "400.0g water at 95°C",
                time = "9:00 – 10:00 minutes (Hoffmann Cupping Method)",
                temp = "95°C (directly off the boil)",
                grindSize = "Medium-Coarse",
                targetYield = "~340g silky, sweet, silt-free coffee",
                steps = listOf(
                    "Preheat French press with hot water, then discard. Place 30.0g ground coffee inside, tare scale.",
                    "Pour 400g water rapidly and vigorously directly off the boil to agitate and wet all grounds.",
                    "Rest plunger lid on top of carafe to trap heat, but DO NOT press down. Leave untouched for 4:00 minutes.",
                    "At 4:00 minutes: Remove lid. Use a spoon to gently stir the top crust 2–3 times. The crust will break and grounds will sink.",
                    "Use two spoons to skim off the floating foam, white bubbles, and remaining surface grounds and discard. This eliminates bitter astringent fines.",
                    "Replace plunger lid with mesh screen resting just below the liquid surface. DO NOT PLUNGE TO BOTTOM.",
                    "Wait an additional 5:00 minutes (total 9:00–10:00). Micro-fines naturally settle to the bottom undisturbed.",
                    "Decant slowly into your cup without depressing the plunger. Enjoy rich, heavy body without powdery sludge!"
                ),
                proTips = "Why avoid plunging? Forcing the plunger through the coffee bed creates turbulence, kicking fine sediment back into suspension. Gravity settling yields a cup as clean as pour-over with the heavy sweetness of immersion."
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Extraction Science Overview Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🔬 The Science of Coffee Extraction",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "A roasted coffee bean is ~70% insoluble cellulose fiber and ~30% water-soluble compounds (fruit acids, caffeine, sugars, plant lipids, and bitter melanoidins).",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExtractionPill(title = "<18% Under-extracted", desc = "Sour, salty, sharp, lacking sweetness", color = Color(0xFFEF5350), modifier = Modifier.weight(1f))
                        ExtractionPill(title = "18%–22% Sweet Spot", desc = "Sweet, ripe fruit, balanced acidity, clean finish", color = CoffeePrimary, modifier = Modifier.weight(1f))
                        ExtractionPill(title = ">22% Over-extracted", desc = "Bitter, astringent, dry woody aftertaste", color = Color(0xFFAB47BC), modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "💧 Water Chemistry: Ideal brewing water has 120–150 mg/L TDS with 50–70 ppm calcium/magnesium hardness (which bind with flavor volatiles) and 40–50 ppm bicarbonate alkalinity (which buffers acidity).",
                        fontSize = 11.sp,
                        color = CoffeeTextMuted,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // Detailed Brewing Guides
        items(brewGuides) { guide ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = guide.iconEmoji, fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = guide.method,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = CoffeeText
                            )
                        }

                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = guide.badge,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Ratio & Parameters Grid
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ParamRow(label = "⚖️ Brew Ratio", value = guide.ratio, isBold = true)
                        ParamRow(label = "☕ Coffee Dose", value = guide.dose)
                        ParamRow(label = "💧 Brew Water", value = guide.water)
                        ParamRow(label = "⏱️ Brew Time", value = guide.time)
                        ParamRow(label = "🌡️ Temperature", value = guide.temp)
                        ParamRow(label = "⚙️ Grind Size", value = guide.grindSize)
                        ParamRow(label = "🎯 Target Output", value = guide.targetYield)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Step-by-Step Procedure:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    guide.steps.forEachIndexed { idx, step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(CoffeeSurfaceVariant, CircleShape)
                                    .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeePrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = step,
                                fontSize = 11.sp,
                                color = CoffeeTextSecondary,
                                lineHeight = 16.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "💡 Pro Tip: ${guide.proTips}",
                            fontSize = 11.sp,
                            color = CoffeePrimary,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// SHARED COMPOSABLES
// ==========================================

@Composable
private fun InfoField(label: String, value: String, highlight: Boolean = false) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (highlight) CoffeePrimary else CoffeeTextMuted
        )
        Text(
            text = value,
            fontSize = 11.sp,
            color = if (highlight) CoffeeText else CoffeeTextSecondary,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun ParamRow(label: String, value: String, isBold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 11.sp, color = CoffeeTextMuted)
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
            color = if (isBold) CoffeePrimary else CoffeeText
        )
    }
}

@Composable
private fun ExtractionPill(
    title: String,
    desc: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .padding(6.dp)
    ) {
        Text(text = title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = desc, fontSize = 9.sp, color = CoffeeTextSecondary, lineHeight = 12.sp)
    }
}
