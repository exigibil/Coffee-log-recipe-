package com.example.ui.dialogs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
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

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("knowledge_tab_bar"),
                    shape = RoundedCornerShape(10.dp),
                    color = CoffeeSurface,
                    border = BorderStroke(1.dp, CoffeeBorder)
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

@Composable
internal fun KnowledgeSearchAndFilterBar(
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
internal fun InfoField(label: String, value: String, highlight: Boolean = false) {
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
