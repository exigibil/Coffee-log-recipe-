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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun VarietiesTabContent(
    initialVarietyQuery: String = ""
) {
    var searchQuery by remember(initialVarietyQuery) { mutableStateOf(initialVarietyQuery) }
    var selectedOriginCategory by remember { mutableStateOf("All Origins") }

    val originFilters = remember {
        listOf("All Origins", "Ethiopia", "Bourbon & Typica", "Latin America", "East Africa", "Asia & Hybrids")
    }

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
                    border = BorderStroke(1.dp, CoffeeBorder)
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
