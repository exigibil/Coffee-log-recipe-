package com.example.ui.dialogs

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CatalogResourceLoader
import com.example.data.CatalogResourceLoader.mapObjects
import com.example.data.CatalogResourceLoader.toStringList
import com.example.data.local.entity.BrewPourStageRecord
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

const val SNAP_MANUAL_URL: String = "https://oddlyspecific.coffee/qr-manual"

data class BrewGuidePreset(
    val methodName: String,
    val brewMethod: String,
    val dose: String,
    val targetWaterMl: String,
    val yieldMl: String,
    val timeSec: Int,
    val grindSetting: String,
    val waterTemp: String,
    val waterPpm: String = "",
    val notes: String = "",
    val stages: List<BrewPourStageRecord>
)

data class BrewRatioItem(
    val name: String,
    val ratio: String,
    val desc: String
)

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
    val proTips: String,
    val intro: String = "",
    val sourceName: String = "",
    val manualUrl: String = "",
    val preset: BrewGuidePreset? = null,
    val ratioGuide: List<BrewRatioItem> = emptyList(),
    val goldenRules: List<String> = emptyList(),
    val useSnapLogo: Boolean = false
)

fun isAllowedManualHttpUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") return false
    return !uri.host.isNullOrBlank()
}

private val cachedBrewGuides: List<BrewRecipeGuide> by lazy {
    CatalogResourceLoader.loadJsonArray("brew_guides.json").mapObjects { g ->
        val pObj = g.optJSONObject("preset")
        val preset = if (pObj != null) {
            BrewGuidePreset(
                methodName = pObj.optString("methodName"),
                brewMethod = pObj.optString("brewMethod"),
                dose = pObj.optString("dose"),
                targetWaterMl = pObj.optString("targetWaterMl"),
                yieldMl = pObj.optString("yieldMl"),
                timeSec = pObj.optInt("timeSec"),
                grindSetting = pObj.optString("grindSetting"),
                waterTemp = pObj.optString("waterTemp"),
                waterPpm = pObj.optString("waterPpm"),
                notes = pObj.optString("notes"),
                stages = pObj.optJSONArray("stages")?.mapObjects { st ->
                    BrewPourStageRecord(
                        stepNumber = st.optInt("stepNumber"),
                        label = st.optString("label"),
                        waterMl = st.optString("waterMl"),
                        timeSec = st.optInt("timeSec"),
                        snaps = if (st.isNull("snaps")) null else st.optInt("snaps")
                    )
                }.orEmpty()
            )
        } else null

        BrewRecipeGuide(
            method = g.optString("method"),
            badge = g.optString("badge"),
            iconEmoji = g.optString("iconEmoji"),
            ratio = g.optString("ratio"),
            dose = g.optString("dose"),
            water = g.optString("water"),
            time = g.optString("time"),
            temp = g.optString("temp"),
            grindSize = g.optString("grindSize"),
            targetYield = g.optString("targetYield"),
            steps = g.optJSONArray("steps")?.toStringList().orEmpty(),
            proTips = g.optString("proTips"),
            intro = g.optString("intro"),
            sourceName = g.optString("sourceName"),
            manualUrl = g.optString("manualUrl"),
            preset = preset,
            ratioGuide = g.optJSONArray("ratioGuide")?.mapObjects { r ->
                BrewRatioItem(
                    name = r.optString("name"),
                    ratio = r.optString("ratio"),
                    desc = r.optString("desc")
                )
            }.orEmpty(),
            goldenRules = g.optJSONArray("goldenRules")?.toStringList().orEmpty(),
            useSnapLogo = g.optBoolean("useSnapLogo", false)
        )
    }
}

fun buildDefaultBrewGuides(): List<BrewRecipeGuide> = cachedBrewGuides

private data class BrewMethodTabMeta(
    val label: String,
    val tag: String
)

private val brewMethodTabs = listOf(
    BrewMethodTabMeta(label = "Espresso", tag = "brew_method_tab_espresso"),
    BrewMethodTabMeta(label = "V60", tag = "brew_method_tab_v60"),
    BrewMethodTabMeta(label = "Snap", tag = "brew_method_tab_snap"),
    BrewMethodTabMeta(label = "AeroPress", tag = "brew_method_tab_aeropress"),
    BrewMethodTabMeta(label = "Cold Brew", tag = "brew_method_tab_cold_brew"),
    BrewMethodTabMeta(label = "French Press", tag = "brew_method_tab_french_press")
)

@Composable
fun BrewScienceGuidesContent(
    onUsePreset: (BrewGuidePreset) -> Unit
) {
    val brewGuides = remember { buildDefaultBrewGuides() }
    var selectedGuideIndex by remember { mutableIntStateOf(0) }
    val safeIndex = selectedGuideIndex.coerceIn(0, brewGuides.lastIndex.coerceAtLeast(0))

    Column(modifier = Modifier.fillMaxSize()) {
        BrewMethodTabsBar(
            guides = brewGuides,
            selectedIndex = safeIndex,
            onSelectIndex = { selectedGuideIndex = it }
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("knowledge_brew_guides_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeGuide = brewGuides[safeIndex]

            item(key = "guide_$safeIndex") {
                BrewGuideCard(
                    guide = activeGuide,
                    index = safeIndex,
                    onUsePreset = onUsePreset
                )
            }

            if (activeGuide.ratioGuide.isNotEmpty() || activeGuide.goldenRules.isNotEmpty()) {
                item(key = "ratios_rules_$safeIndex") {
                    RecipeRatiosAndGoldenRulesSection(
                        guide = activeGuide,
                        index = safeIndex
                    )
                }
            }

            item(key = "extraction_science") {
                ExtractionScienceOverviewCard()
            }
        }
    }
}

@Composable
private fun RecipeRatiosAndGoldenRulesSection(
    guide: BrewRecipeGuide,
    index: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (guide.ratioGuide.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_recipe_brew_ratios_$index"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "☕ Standard Brew Ratios",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    guide.ratioGuide.forEachIndexed { idx, item ->
                        if (idx > 0) Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = item.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CoffeeText)
                                Text(text = item.desc, fontSize = 10.sp, color = CoffeeTextMuted)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.ratio,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = CoffeePrimary
                            )
                        }
                    }
                }
            }
        }

        if (guide.goldenRules.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_recipe_golden_rules_$index"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🎛️ Dial-in Golden Rules",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    guide.goldenRules.forEach { rule ->
                        Text(
                            text = "• $rule",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrewMethodTabsBar(
    guides: List<BrewRecipeGuide>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brew_method_tab_bar"),
        shape = RoundedCornerShape(10.dp),
        color = CoffeeSurface,
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            brewMethodTabs.chunked(3).forEachIndexed { rowIndex, rowTabs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rowTabs.forEachIndexed { colIndex, tab ->
                        val tabIndex = rowIndex * 3 + colIndex
                        val isSelected = selectedIndex == tabIndex
                        val guide = guides.getOrNull(tabIndex)
                        val emoji = guide?.iconEmoji.orEmpty()
                        val useSnapLogo = guide?.useSnapLogo == true
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) CoffeePrimary.copy(alpha = 0.18f) else CoffeeSurfaceVariant.copy(alpha = 0.55f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) CoffeePrimary.copy(alpha = 0.7f) else CoffeeBorder.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectIndex(tabIndex) }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag(tab.tag),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (useSnapLogo) {
                                    Snap029LogoBadge(
                                        width = 26.dp,
                                        height = 19.dp,
                                        numberFontSize = 7.5.sp,
                                        modifier = Modifier.testTag("snap_029_badge_tab")
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                } else if (emoji.isNotEmpty()) {
                                    Text(text = emoji, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CoffeePrimary else CoffeeTextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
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
private fun ExtractionScienceOverviewCard() {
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
                text = "Only ~30% of a coffee bean can dissolve in water (the other ~70% is woody fiber). Extraction % is how much of the grounds dissolved into your cup — aim for 18%–22% for sweetness before harsh bitterness comes out.",
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExtractionPill(
                    title = "<18% Under-extracted",
                    desc = "Pulled too little flavor — sour, salty, thin.\nFix: Grind finer or brew longer.",
                    color = Color(0xFFEF5350),
                    modifier = Modifier.weight(1f)
                )
                ExtractionPill(
                    title = "18%–22% Sweet Spot",
                    desc = "Balanced extraction — sweet fruit, smooth body.\nTarget: Keep grind & time here.",
                    color = CoffeePrimary,
                    modifier = Modifier.weight(1f)
                )
                ExtractionPill(
                    title = ">22% Over-extracted",
                    desc = "Pulled too much — bitter, dry, woody finish.\nFix: Grind coarser or brew shorter.",
                    color = Color(0xFFAB47BC),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "💧 Water Guide: Aim for 120–150 ppm total minerals (TDS) — 50–70 ppm hardness (minerals that pull out flavor & sweetness) and 40–50 ppm alkalinity (buffers sharp sourness).",
                fontSize = 10.5.sp,
                color = CoffeeTextMuted,
                lineHeight = 14.5.sp
            )
        }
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
