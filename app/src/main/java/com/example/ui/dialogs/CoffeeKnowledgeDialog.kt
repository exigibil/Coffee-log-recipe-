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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

enum class KnowledgeTab(val title: String, val icon: ImageVector) {
    ORIGINS("ORIGINS", Icons.Default.Public),
    VARIETIES("VARIETIES", Icons.Default.Spa),
    PROCESSING("PROCESSING", Icons.Default.WaterDrop),
    SCIENCE("SCIENCE", Icons.Default.Science)
}

@Composable
fun CoffeeKnowledgeDialog(
    initialTab: KnowledgeTab = KnowledgeTab.ORIGINS,
    onDismiss: () -> Unit
) {
    var selectedTabIndex by remember { mutableIntStateOf(initialTab.ordinal) }
    val tabs = KnowledgeTab.values()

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

                // Scrollable Tabs
                ScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = CoffeeSurface,
                    contentColor = CoffeePrimary,
                    edgePadding = 0.dp,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = CoffeePrimary,
                            height = 3.dp
                        )
                    },
                    divider = { HorizontalDivider(color = CoffeeBorder) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isSelected = selectedTabIndex == index
                        Tab(
                            selected = isSelected,
                            onClick = { selectedTabIndex = index },
                            modifier = Modifier
                                .testTag("knowledge_tab_${tab.name.lowercase()}"),
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = if (isSelected) CoffeePrimary else CoffeeTextMuted
                                    )
                                    Text(
                                        text = tab.title,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) CoffeePrimary else CoffeeTextMuted
                                    )
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Content View for Selected Tab
                Box(modifier = Modifier.weight(1f)) {
                    when (tabs[selectedTabIndex]) {
                        KnowledgeTab.ORIGINS -> OriginsTabContent()
                        KnowledgeTab.VARIETIES -> VarietiesTabContent()
                        KnowledgeTab.PROCESSING -> ProcessingTabContent()
                        KnowledgeTab.SCIENCE -> ScienceTabContent()
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 1: ORIGINS
// ==========================================

data class CoffeeOriginData(
    val country: String,
    val flag: String,
    val regions: String,
    val altitude: String,
    val harvest: String,
    val commonVarieties: String,
    val commonProcesses: String,
    val cupProfile: String,
    val terroirNotes: String
)

@Composable
private fun OriginsTabContent() {
    var searchQuery by remember { mutableStateOf("") }
    var expandedCountry by remember { mutableStateOf<String?>("Ethiopia") }

    val origins = remember {
        listOf(
            CoffeeOriginData(
                country = "Ethiopia",
                flag = "🇪🇹",
                regions = "Yirgacheffe, Guji, Sidama, Harrar, Limu, Jimma",
                altitude = "1,800 – 2,250m",
                harvest = "November – February",
                commonVarieties = "Regional Landraces / Indigenous Heirloom (Dega, Kurume, Wolisho)",
                commonProcesses = "Washed & Natural (Raised African beds)",
                cupProfile = "Intense white jasmine, bergamot, yellow peach, sparkling lemon zest, apricot, and clean black tea clarity.",
                terroirNotes = "The botanical birthplace of Coffea Arabica. High plateaus with ancient forests and rich organic volcanic soils produce extremely dense, aromatic beans."
            ),
            CoffeeOriginData(
                country = "Kenya",
                flag = "🇰🇪",
                regions = "Nyeri, Kirinyaga, Embu, Kiambu, Mt. Kenya slopes",
                altitude = "1,600 – 2,100m",
                harvest = "November – January (Main), June – August (Fly)",
                commonVarieties = "SL-28, SL-34, Batian, Ruiru 11",
                commonProcesses = "Double-washed (traditional Kenya 72-hour underwater soaking)",
                cupProfile = "Vibrant blackcurrant, ruby grapefruit, sparkling phosphoric acidity, savory sweet complexity, and juicy mouthfeel.",
                terroirNotes = "Rich red volcanic soils surrounding Mount Kenya. Famous for double-fermentation and soaking that produces unmatched clarity and sparkling phosphoric acidity."
            ),
            CoffeeOriginData(
                country = "Colombia",
                flag = "🇨🇴",
                regions = "Huila, Cauca, Nariño, Tolima, Antioquia, Quindío, Santander",
                altitude = "1,400 – 2,150m",
                harvest = "September – December (Main), April – June (Mitaca fly crop)",
                commonVarieties = "Castillo, Caturra, Pink Bourbon, Red Bourbon, Colombia, Tabi, Geisha",
                commonProcesses = "Washed, Honey, Anaerobic Fermentations",
                cupProfile = "Crisp red apple, panela raw cane sugar, caramel, milk chocolate, juicy stone fruit, and versatile balanced dial-in range.",
                terroirNotes = "Three Andean mountain ranges create unique microclimates allowing continuous year-round harvests with dramatic diurnal temperature swings."
            ),
            CoffeeOriginData(
                country = "Guatemala",
                flag = "🇬🇹",
                regions = "Antigua, Huehuetenango, Atitlán, Cobán, Fraijanes, San Marcos",
                altitude = "1,400 – 2,000m",
                harvest = "December – April",
                commonVarieties = "Bourbon, Caturra, Catuai, Typica, Pacamara",
                commonProcesses = "Washed",
                cupProfile = "Dark cocoa, sweet toffee, crisp green apple, warm baking spices, and sweet orange zest.",
                terroirNotes = "Volcanic mountain valleys with mineral-rich pumice soil. Antigua's valley is surrounded by three active volcanoes that shelter coffee from harsh frosts."
            ),
            CoffeeOriginData(
                country = "Costa Rica",
                flag = "🇨🇷",
                regions = "Tarrazú, West Valley, Central Valley, Brunca, Orosi",
                altitude = "1,300 – 1,900m",
                harvest = "December – March",
                commonVarieties = "Caturra, Catuai, Villa Sarchi, Geisha, SL-28",
                commonProcesses = "Honey (White, Yellow, Red, Black) & Washed",
                cupProfile = "Honeydew melon, raw sugarcane, sweet apricot, yellow plum, clean silky body, and refined malic acidity.",
                terroirNotes = "Pioneer of the micro-mill revolution, allowing family farms to process lots independently with precise mucilage retention and eco-friendly water management."
            ),
            CoffeeOriginData(
                country = "Brazil",
                flag = "🇧🇷",
                regions = "Sul de Minas, Cerrado Mineiro, Mogiana, Matas de Minas, Espirito Santo",
                altitude = "800 – 1,350m",
                harvest = "May – September",
                commonVarieties = "Yellow Bourbon, Mundo Novo, Red/Yellow Catuai, Topazio",
                commonProcesses = "Natural, Pulped Natural (Cereja Descascada)",
                cupProfile = "Dark chocolate fudge, roasted hazelnut, creamy peanut butter, low malic acidity, heavy syrupy body, and thick crema.",
                terroirNotes = "World's largest coffee producer. Gentle rolling terrain enables modern mechanical picking and expansive sun-drying patios yielding deep sweet chocolate baselines."
            ),
            CoffeeOriginData(
                country = "Panama",
                flag = "🇵🇦",
                regions = "Boquete, Volcán, Renacimiento (Chiriquí Province)",
                altitude = "1,500 – 2,050m",
                harvest = "January – April",
                commonVarieties = "Geisha (Gesha), Typica, Pacamara, Catuai",
                commonProcesses = "Washed, Natural, Yeast Inoculation, Slow Dry",
                cupProfile = "Extraordinary jasmine perfume, lemongrass, bergamot, white peach, mandarin blossom, and sparkling champagne finish.",
                terroirNotes = "Slopes of Volcán Barú blessed with misty winds (bajareque) that slow cherry maturation, concentrating aromatic organic acids and floral precursors."
            ),
            CoffeeOriginData(
                country = "Rwanda & Burundi",
                flag = "🇷🇼",
                regions = "Kayanza, Ngozi (Burundi) · Nyamasheke, Gisenyi, Lake Kivu (Rwanda)",
                altitude = "1,700 – 2,150m",
                harvest = "March – July",
                commonVarieties = "Red Bourbon, Jackson",
                commonProcesses = "Double Washed, Natural",
                cupProfile = "Black tea, dark red cherry, tart cranberry, sweet lime zest, and floral wildflower honey.",
                terroirNotes = "The 'Land of a Thousand Hills'. Extremely high elevations, volcanic soils, and meticulous community washing stations where cherries are sorted hand-by-hand."
            ),
            CoffeeOriginData(
                country = "Indonesia",
                flag = "🇮🇩",
                regions = "Sumatra (Aceh / Lake Toba), Java, Bali (Kintamani), Sulawesi (Toraja), Flores",
                altitude = "1,100 – 1,750m",
                harvest = "September – December & April – June",
                commonVarieties = "Typica, Ateng, Tim Tim, Sigarar Utang",
                commonProcesses = "Wet-Hulled (Giling Basah), Washed",
                cupProfile = "Deep cedar wood, pipe tobacco, dark baker's chocolate, herbal spice, low acidity, and heavy viscous mouthfeel.",
                terroirNotes = "Equatorial island volcanic soils and tropical humidity require Giling Basah processing, where parchment is hulled at 30% moisture to prevent spoilage."
            )
        )
    }

    val filteredOrigins = remember(searchQuery, origins) {
        if (searchQuery.isBlank()) origins
        else {
            origins.filter {
                it.country.contains(searchQuery, ignoreCase = true) ||
                it.regions.contains(searchQuery, ignoreCase = true) ||
                it.commonVarieties.contains(searchQuery, ignoreCase = true) ||
                it.cupProfile.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search Filter
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search country, region, profile…", fontSize = 12.sp, color = CoffeeTextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextMuted, modifier = Modifier.size(16.dp)) },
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
                            text = "🌍 The Bean Belt & Terroir",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "All specialty coffee is cultivated between 25°N and 30°S along the equator. Higher altitudes (1,400m+) cause cooler night temperatures, slowing cherry maturation and concentrating complex sugars and crisp organic acids. Mineral-rich volcanic soils provide potassium and magnesium, unlocking distinctive regional cup profiles.",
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
                                        text = "Altitude: ${origin.altitude}",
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
                            InfoField(label = "✨ Flavor Profile", value = origin.cupProfile, highlight = true)
                            InfoField(label = "🌋 Terroir & Soil", value = origin.terroirNotes)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 2: VARIETIES
// ==========================================

data class VarietyData(
    val name: String,
    val lineage: String,
    val badge: String,
    val colorDot: Color,
    val cupProfile: String,
    val agronomicTraits: String,
    val historyDescription: String
)

@Composable
private fun VarietiesTabContent() {
    val varieties = remember {
        listOf(
            VarietyData(
                name = "Red Bourbon",
                lineage = "Natural mutation of Typica on Réunion (Bourbon) Island",
                badge = "CLASSIC SWEETNESS",
                colorDot = Color(0xFFE53935),
                cupProfile = "High natural sweetness, complex caramel, stone fruits (plum, cherry), balanced malic acidity, and butterscotch finish.",
                agronomicTraits = "Susceptible to coffee leaf rust (CLR) and nematodes. Medium bean size, broad leaves with green tips.",
                historyDescription = "Brought by French missionaries from Yemen to Bourbon Island (now Réunion) in the early 1700s. Widely distributed across Latin America and East Africa as the foundation of specialty quality."
            ),
            VarietyData(
                name = "Yellow Bourbon",
                lineage = "Natural recessive mutation of Red Bourbon (Brazil ~1930)",
                badge = "CITRUS & FLORAL",
                colorDot = Color(0xFFFDD835),
                cupProfile = "Vibrant citrus sweetness, delicate jasmine blossoms, crisp lemon verbena, creamy round body, and remarkably clean cup.",
                agronomicTraits = "Ripens bright golden yellow due to homozygous recessive alleles. Easily sunburned if exposed to excessive radiation without shade.",
                historyDescription = "First documented around 1930 in Pederneiras, São Paulo, Brazil. Highly celebrated across Brazil and Central America for exceptional sweetness and floral nuance in pulped natural lots."
            ),
            VarietyData(
                name = "Pink Bourbon",
                lineage = "Unique Colombian mutation / cross (Huila)",
                badge = "EXOTIC & ELEGANT",
                colorDot = Color(0xFFFF80AB),
                cupProfile = "Striking pink grapefruit, white peach, jasmine, tropical papaya, sparkling champagne acidity, and tea-like floral delicacy.",
                agronomicTraits = "Ripens to an unmistakable salmon-pink color. Cherries are elongated; trees have vigorous upward branches.",
                historyDescription = "Discovered in the high mountains of San Adolfo, Acevedo in Huila, Colombia. Recent genetic testing indicates surprising Ethiopian landrace markers alongside Bourbon ancestry."
            ),
            VarietyData(
                name = "Orange Bourbon",
                lineage = "Spontaneous cross between Red and Yellow Bourbon",
                badge = "HONEY & APRICOT",
                colorDot = Color(0xFFFB8C00),
                cupProfile = "Apricot, orange blossom, sweet honey nectar, milk chocolate, and smooth juicy balance.",
                agronomicTraits = "Intermediate cherry coloration when Red and Yellow Bourbon are grown in close proximity. Stable when isolated.",
                historyDescription = "Found in El Salvador, Colombia, and Brazil. Known for its pleasant harmony of Yellow Bourbon's floral brightness and Red Bourbon's rich syrupy body."
            ),
            VarietyData(
                name = "Geisha (Gesha)",
                lineage = "Wild Ethiopian landrace collected near Gesha mountain in 1931",
                badge = "WORLD RECORD LOTS",
                colorDot = Color(0xFF9C27B0),
                cupProfile = "Unrivaled white jasmine, bergamot, lemongrass, elderflower, white peach, and silken tea body.",
                agronomicTraits = "Very tall, slender tree with wide branch internodes and elongated leaves. Low cherry yield per hectare.",
                historyDescription = "Collected in southwestern Ethiopia, taken to Costa Rica's CATIE in 1953, and planted in Boquete, Panama. Rediscovered in 2004 by the Peterson family at Hacienda La Esmeralda."
            ),
            VarietyData(
                name = "Typica",
                lineage = "Ancestral Arabica variety originating from southwestern Ethiopia",
                badge = "HERITAGE LINEAGE",
                colorDot = Color(0xFF4CAF50),
                cupProfile = "Exceptional cup cleanliness, gentle citric acidity, sweet toffee, floral hints, and refined mouthfeel.",
                agronomicTraits = "Tall tree with bronze-tipped young leaves, low yield, highly susceptible to leaf rust.",
                historyDescription = "The legendary single plant gifted to King Louis XIV of France in 1714 whose progeny populated the Caribbean, Central, and South America."
            ),
            VarietyData(
                name = "Caturra",
                lineage = "Single-gene dwarf mutation of Red Bourbon (Brazil 1937)",
                badge = "BRIGHT CITRIC",
                colorDot = Color(0xFF29B6F6),
                cupProfile = "Bright citric lemon acidity, crisp apple, light to medium body, and clean sugary sweetness.",
                agronomicTraits = "Compact dwarf stature allows dense planting (up to 10,000 trees/ha), making hand picking faster and easier.",
                historyDescription = "Discovered in Minas Gerais, Brazil. Revolutionized coffee agriculture across Colombia and Central America in the mid-20th century."
            ),
            VarietyData(
                name = "SL-28 & SL-34",
                lineage = "Selected by Scott Agricultural Laboratories in Kenya (1935–1939)",
                badge = "SIGNATURE BLACKCURRANT",
                colorDot = Color(0xFFE91E63),
                cupProfile = "Famous blackcurrant, dark berry jam, ruby grapefruit, savory complexity, and intense sparkling phosphoric acidity.",
                agronomicTraits = "SL-28 thrives at high altitudes with exceptional drought tolerance; SL-34 exhibits dark bronze tips and handles heavy rain.",
                historyDescription = "Bred for drought resistance in East Africa, they became the world benchmark for high-acid, deeply complex specialty filter coffees."
            ),
            VarietyData(
                name = "Pacamara",
                lineage = "Artificial cross of Pacas (Bourbon mutation) and Maragogype (Typica giant)",
                badge = "SAVORY & COMPLEX",
                colorDot = Color(0xFF8D6E63),
                cupProfile = "Tamarind, tropical guava, floral notes, dark chocolate, baking spices, and distinct savory sweetness.",
                agronomicTraits = "Massive bean size (Elephant beans). Requires careful roasting to ensure core heat penetration.",
                historyDescription = "Created over 30 years of pedigree selection by the Salvadoran Institute for Coffee Research (ISIC) in El Salvador."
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
                        text = "🧬 Botany & Arabica Lineage",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Coffea Arabica is an allotetraploid plant (44 chromosomes) self-pollinating species, making genetic mutations like Bourbon and Typica true-breeding. Varieties dictate bean density, sugar content, and potential aromatic precursors that develop during roasting.",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        items(varieties) { variety ->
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
