package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CatalogResourceLoader
import com.example.data.CatalogResourceLoader.mapObjects
import com.example.data.CatalogResourceLoader.toStringList
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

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

data class ProcessData(
    val title: String,
    val iconEmoji: String,
    val summary: String,
    val steps: List<String>,
    val flavorImpact: String,
    val roastAdvice: String
)

internal data class KnowledgeEncyclopediaCache(
    val origins: List<CoffeeOriginData>,
    val varieties: List<VarietyData>,
    val processes: List<ProcessData>
)

internal val cachedKnowledgeEncyclopedia: KnowledgeEncyclopediaCache by lazy {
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
internal fun OriginsTabContent(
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
        origins.filter { origin ->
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
                    border = BorderStroke(1.dp, if (isExpanded) CoffeePrimary.copy(alpha = 0.5f) else CoffeeBorder)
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
                        border = BorderStroke(1.dp, CoffeeBorder)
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

@Composable
internal fun ProcessingTabContent() {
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
                border = BorderStroke(1.dp, CoffeeBorder)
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
