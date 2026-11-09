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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.atlas.AtlasBrewGuide
import com.example.data.atlas.AtlasOriginCountry
import com.example.data.atlas.AtlasProcessingMethod
import com.example.data.atlas.AtlasVariety
import com.example.data.atlas.WorldAtlasOfCoffeeRepository
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

import com.example.ui.CoffeeViewModel
import com.example.data.local.entity.CoffeeKnowledgeEntity
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class AtlasTab {
    ORIGINS,
    VARIETIES,
    PROCESSING,
    BREW_SCIENCE
}

@Composable
fun WorldAtlasDialog(
    viewModel: CoffeeViewModel? = null,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(AtlasTab.ORIGINS) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .testTag("world_atlas_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                // Header with prominent unclipped Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CoffeePrimary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "World of Coffee",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText,
                                maxLines = 1
                            )
                            Text(
                                text = "Source: The World Atlas of Coffee (James Hoffmann)",
                                fontSize = 10.sp,
                                color = CoffeePrimary,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Prominent Top Close Button
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp),
                        color = CoffeeSurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder),
                        modifier = Modifier.testTag("btn_close_world_atlas")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close World of Coffee",
                                tint = CoffeeText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Close",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Navigation Tabs: Origins, Varieties, Process, Science (Single clean row, no duplicate search row)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    AtlasTabPill(
                        title = "Origins",
                        icon = Icons.Default.Public,
                        isSelected = selectedTab == AtlasTab.ORIGINS,
                        onClick = { selectedTab = AtlasTab.ORIGINS },
                        tag = "tab_atlas_origins",
                        modifier = Modifier.weight(1f)
                    )
                    AtlasTabPill(
                        title = "Varieties",
                        icon = Icons.Default.Spa,
                        isSelected = selectedTab == AtlasTab.VARIETIES,
                        onClick = { selectedTab = AtlasTab.VARIETIES },
                        tag = "tab_atlas_varieties",
                        modifier = Modifier.weight(1f)
                    )
                    AtlasTabPill(
                        title = "Process",
                        icon = Icons.Default.WaterDrop,
                        isSelected = selectedTab == AtlasTab.PROCESSING,
                        onClick = { selectedTab = AtlasTab.PROCESSING },
                        tag = "tab_atlas_process",
                        modifier = Modifier.weight(1f)
                    )
                    AtlasTabPill(
                        title = "Science",
                        icon = Icons.Default.Science,
                        isSelected = selectedTab == AtlasTab.BREW_SCIENCE,
                        onClick = { selectedTab = AtlasTab.BREW_SCIENCE },
                        tag = "tab_atlas_science",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(8.dp))

                // Tab Content Body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (selectedTab) {
                        AtlasTab.ORIGINS -> OriginsTabContent()
                        AtlasTab.VARIETIES -> VarietiesTabContent()
                        AtlasTab.PROCESSING -> ProcessingTabContent()
                        AtlasTab.BREW_SCIENCE -> BrewScienceTabContent()
                    }
                }

                // Bottom Close Button for effortless closing
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("btn_bottom_close_atlas"),
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = CoffeeBackground
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Close World of Coffee",
                        color = CoffeeBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AtlasTabPill(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) CoffeePrimary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) CoffeeBackground else CoffeeTextSecondary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = title,
                color = if (isSelected) CoffeeBackground else CoffeeText,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun OriginsTabContent() {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(WorldAtlasOfCoffeeRepository.ORIGINS) { origin ->
            OriginCard(origin)
        }
    }
}

@Composable
private fun OriginCard(origin: AtlasOriginCountry) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
            .clickable { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = origin.country,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = CoffeeText
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = origin.continent.uppercase(),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Harvest: ${origin.harvestSeason} • ${origin.typicalAltitude}",
                        fontSize = 11.sp,
                        color = CoffeeTextMuted
                    )
                }

                Text(
                    text = if (expanded) "▲" else "▼",
                    color = CoffeePrimary,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Taste: ${origin.flavorProfile}",
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )

            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = origin.overview,
                    fontSize = 11.sp,
                    color = CoffeeText,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Key Regions & Terroirs:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = CoffeePrimary
                )
                Spacer(modifier = Modifier.height(4.dp))

                origin.regions.forEach { region ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                            .padding(bottom = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = region.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = CoffeeText
                            )
                            Text(
                                text = region.altitude,
                                fontSize = 10.sp,
                                color = CoffeePrimary
                            )
                        }
                        if (region.cupCharacteristics.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = region.cupCharacteristics,
                                fontSize = 10.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun VarietiesTabContent() {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // Educational Overview: How Coffee Cultivars Mutate & Evolve
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, CoffeePrimary.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🧬 How Coffee Varieties Mutate & Evolve",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• Spontaneous Mutations: Natural genetic shifts in plant biology produced single-gene mutations like Bourbon (from Typica) with higher sweetness, Caturra & Pacas (compact dwarf mutations), and Maragogype (giant elephant bean).\n" +
                               "• Natural & Artificial Hybrids: Mundo Novo formed naturally when Typica and Bourbon crossed in Brazil. Breeders then created Catuai by crossing Caturra x Mundo Novo, and Pacamara by crossing Pacas x Maragogype.\n" +
                               "• Disease Resistance: Timor Hybrid (Híbrido de Timor, Arabica x Robusta cross) provided genetics for rust-resistant lines like Castillo, Catimor, and Colombia.",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        items(WorldAtlasOfCoffeeRepository.VARIETIES) { variety ->
            VarietyCard(variety)
        }
    }
}

@Composable
private fun VarietyCard(variety: AtlasVariety) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp)),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = variety.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = CoffeeText
                )
                Box(
                    modifier = Modifier
                        .background(CoffeePrimary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Yield: ${variety.yield}",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Lineage: ${variety.lineage}",
                fontSize = 11.sp,
                color = CoffeePrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = variety.description,
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cup: ",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = CoffeeText
                )
                Text(
                    text = variety.cupProfile,
                    fontSize = 10.sp,
                    color = CoffeeTextMuted,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@Composable
private fun ProcessingTabContent() {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, CoffeePrimary.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "☕ How Post-Harvest Processing Shapes the Cup",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "The seed (coffee bean) sits inside skin, fruit pulp, sticky pectin mucilage, and parchment. How and when these layers are removed determines the chemical development of acidity, sweetness, and mouthfeel:\n" +
                               "• Washed: Mucilage stripped before drying → sparkling clarity, vibrant acidity, terroir transparency.\n" +
                               "• Natural: Dried whole in fruit → heavy body, intense fruit sweetness, boozy berry notes.\n" +
                               "• Honey: Mucilage partially retained → honey sweetness, velvety stone fruit, balanced acidity.\n" +
                               "• Wet-Hulled: Dried without parchment at high moisture → deep syrupy body, earthy spice, low acid.",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        items(WorldAtlasOfCoffeeRepository.PROCESSING_METHODS) { method ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp)),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = method.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = method.description,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 15.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Key Steps:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = CoffeePrimary
                    )
                    method.keySteps.forEach { step ->
                        Text(
                            text = "• $step",
                            fontSize = 10.sp,
                            color = CoffeeText,
                            lineHeight = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Flavor Profile: ${method.flavorProfile}",
                            fontSize = 10.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrewScienceTabContent() {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(WorldAtlasOfCoffeeRepository.BREW_SCIENCE) { guide ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp)),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = guide.method,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ratio: ",
                                fontSize = 11.sp,
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = guide.brewRatio,
                                fontSize = 11.sp,
                                color = CoffeeText,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Temp: ",
                                fontSize = 11.sp,
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = guide.waterTemp,
                                fontSize = 11.sp,
                                color = CoffeeTextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        guide.keySteps.forEachIndexed { idx, step ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeePrimary,
                                    modifier = Modifier.width(18.dp)
                                )
                                Text(
                                    text = step,
                                    fontSize = 11.sp,
                                    color = CoffeeText,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                            .padding(7.dp)
                    ) {
                        Text(
                            text = "💡 Pro Tip: ${guide.proTips}",
                            fontSize = 10.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }
    }
}



