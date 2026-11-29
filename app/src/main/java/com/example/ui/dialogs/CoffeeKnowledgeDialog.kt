package com.example.ui.dialogs

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Public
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
import com.example.data.CatalogResourceLoader
import com.example.data.CatalogResourceLoader.mapObjects
import com.example.data.CatalogResourceLoader.toStringList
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
    PROCESSING("Process", Icons.Default.WaterDrop)
}

@Composable
fun CoffeeKnowledgeDialog(
    initialTab: KnowledgeTab = KnowledgeTab.ORIGINS,
    targetCoffee: CoffeeWithRecipes? = null,
    onBackToInfo: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler { onBackToInfo?.invoke() ?: onDismiss() }
    var selectedTabIndex by remember(initialTab, targetCoffee?.coffee?.id) {
        mutableIntStateOf(initialTab.ordinal.coerceIn(0, KnowledgeTab.values().lastIndex))
    }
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onBackToInfo != null) {
                            IconButton(
                                onClick = onBackToInfo,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_back_to_info")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Info Menu",
                                    tint = CoffeeText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        } else {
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
                        }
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
                                text = "Origins, Varieties & Processing",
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

private data class KnowledgeEncyclopediaCache(
    val origins: List<CoffeeOriginData>,
    val varieties: List<VarietyData>,
    val processes: List<ProcessData>
)

private val cachedKnowledgeEncyclopedia: KnowledgeEncyclopediaCache by lazy {
    val root = CatalogResourceLoader.loadJsonObject("knowledge_encyclopedia.json")
    KnowledgeEncyclopediaCache(
        origins = root.getJSONArray("origins").mapObjects { o ->
            CoffeeOriginData(
                country = o.optString("country"),
                flag = o.optString("flag"),
                continent = o.optString("continent"),
                regions = o.optString("regions"),
                altitude = o.optString("altitude"),
                harvest = o.optString("harvest"),
                commonVarieties = o.optString("commonVarieties"),
                commonProcesses = o.optString("commonProcesses"),
                cupProfile = o.optString("cupProfile"),
                terroirNotes = o.optString("terroirNotes")
            )
        },
        varieties = root.getJSONArray("varieties").mapObjects { v ->
            VarietyData(
                name = v.optString("name"),
                originRegion = v.optString("originRegion"),
                originCategory = v.optString("originCategory"),
                lineage = v.optString("lineage"),
                badge = v.optString("badge"),
                colorDot = Color(v.optLong("colorDot")),
                cupProfile = v.optString("cupProfile"),
                agronomicTraits = v.optString("agronomicTraits"),
                historyDescription = v.optString("historyDescription")
            )
        },
        processes = root.getJSONArray("processes").mapObjects { p ->
            ProcessData(
                title = p.optString("title"),
                iconEmoji = p.optString("iconEmoji"),
                summary = p.optString("summary"),
                steps = p.optJSONArray("steps")?.toStringList().orEmpty(),
                flavorImpact = p.optString("flavorImpact"),
                roastAdvice = p.optString("roastAdvice")
            )
        }
    )
}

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

    val origins = remember { cachedKnowledgeEncyclopedia.origins }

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
        KnowledgeSearchAndFilterBar(
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            placeholder = "Search country, region, profile, variety…",
            clearContentDescription = "Clear origin filter",
            searchTestTag = "origins_search_input",
            filterOptions = continents,
            selectedFilter = selectedContinent,
            onSelectFilter = { selectedContinent = it }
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
    val varieties = remember { cachedKnowledgeEncyclopedia.varieties }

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
        KnowledgeSearchAndFilterBar(
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            placeholder = "Search variety, origin, lineage, profile…",
            clearContentDescription = "Clear variety filter",
            searchTestTag = "varieties_search_input",
            filterOptions = originFilters,
            selectedFilter = selectedOriginCategory,
            onSelectFilter = { selectedOriginCategory = it }
        )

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
    val processes = remember { cachedKnowledgeEncyclopedia.processes }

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
// SHARED COMPOSABLES
// ==========================================

@Composable
private fun KnowledgeSearchAndFilterBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    placeholder: String,
    clearContentDescription: String,
    searchTestTag: String,
    filterOptions: List<String>,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit
) {
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text(placeholder, fontSize = 12.sp, color = CoffeeTextMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextMuted, modifier = Modifier.size(16.dp)) },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = clearContentDescription, tint = CoffeeTextMuted, modifier = Modifier.size(16.dp))
                }
            }
        },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(searchTestTag),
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

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(filterOptions) { option ->
            val isSelected = selectedFilter == option
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) CoffeePrimary else CoffeeSurface)
                    .border(1.dp, if (isSelected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                    .clickable { onSelectFilter(option) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = option,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) CoffeeBackground else CoffeeText
                )
            }
        }
    }
}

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
