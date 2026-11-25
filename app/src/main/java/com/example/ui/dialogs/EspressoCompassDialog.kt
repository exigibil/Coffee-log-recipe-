package com.example.ui.dialogs

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

private const val BARISTA_HUSTLE_SOURCE_URL = "https://www.baristahustle.com/the-espresso-compass"

enum class EspressoCompassTab(val title: String, val icon: ImageVector) {
    BREW_RECIPES("Brew Recipes", Icons.Default.LocalCafe),
    COMPASS("Taste Compass", Icons.Default.Explore)
}

@Composable
fun EspressoCompassDialog(
    initialTab: EspressoCompassTab = EspressoCompassTab.BREW_RECIPES,
    allCoffees: List<CoffeeWithRecipes> = emptyList(),
    preferredGrinder: String = "",
    onUseBrewGuidePreset: ((
        targetCoffeeId: String?,
        newCoffeeName: String,
        newCoffeeRoaster: String,
        preset: BrewGuidePreset,
        grinder: String
    ) -> Unit)? = null,
    onBackToInfo: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler { onBackToInfo?.invoke() ?: onDismiss() }

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var pendingPreset by remember { mutableStateOf<BrewGuidePreset?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .testTag("espresso_compass_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                EspressoCompassHeader(
                    onBackToInfo = onBackToInfo,
                    onDismiss = onDismiss
                )

                Spacer(modifier = Modifier.height(10.dp))

                EspressoCompassTabBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        EspressoCompassTab.BREW_RECIPES -> BrewScienceGuidesContent(
                            onUsePreset = { preset -> pendingPreset = preset }
                        )
                        EspressoCompassTab.COMPASS -> EspressoCompassTabContent(
                            onOpenBrewRecipes = { selectedTab = EspressoCompassTab.BREW_RECIPES }
                        )
                    }
                }
            }
        }
    }

    pendingPreset?.let { preset ->
        UseBrewGuideRecipeDialog(
            preset = preset,
            allCoffees = allCoffees,
            preferredGrinder = preferredGrinder,
            onDismiss = { pendingPreset = null },
            onConfirmSave = { targetId, newName, newRoaster, filledPreset, grinder ->
                onUseBrewGuidePreset?.invoke(targetId, newName, newRoaster, filledPreset, grinder)
                pendingPreset = null
                onDismiss()
            }
        )
    }
}

@Composable
private fun EspressoCompassHeader(
    onBackToInfo: (() -> Unit)?,
    onDismiss: () -> Unit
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CoffeePrimary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Explore,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column {
                Text(
                    text = "Coffee Guide",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Step by Step guide for beginners",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_espresso_compass")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun EspressoCompassTabBar(
    selectedTab: EspressoCompassTab,
    onSelectTab: (EspressoCompassTab) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("compass_brew_tab_bar"),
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
            EspressoCompassTab.values().forEach { tab ->
                val isSelected = selectedTab == tab
                val tabTag = when (tab) {
                    EspressoCompassTab.BREW_RECIPES -> "compass_tab_brew_recipes"
                    EspressoCompassTab.COMPASS -> "compass_tab_compass"
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) CoffeePrimary.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag(tabTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.title,
                            modifier = Modifier.size(15.dp),
                            tint = if (isSelected) CoffeePrimary else CoffeeTextMuted
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.title,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) CoffeePrimary else CoffeeTextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (isSelected) CoffeePrimary else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun EspressoCompassTabContent(
    onOpenBrewRecipes: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Image(
                painter = painterResource(id = R.drawable.espresso_compass),
                contentDescription = "The Espresso Compass by Barista Hustle",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.FillWidth
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BARISTA_HUSTLE_SOURCE_URL))
                    context.startActivity(intent)
                } catch (_: Exception) {
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("btn_open_compass_source"),
            colors = ButtonDefaults.buttonColors(
                containerColor = CoffeeSurfaceVariant,
                contentColor = CoffeePrimary
            ),
            border = BorderStroke(1.dp, CoffeeBorder),
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Source: Barista Hustle (baristahustle.com)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "DIAL-IN KEY RULES",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(6.dp))

        DialInRuleCard(
            title = "🟢 Sweet Spot (Balanced & Sweet)",
            desc = "Rich, luscious, fruity, complex, with a transparent and lingering finish. Even extraction across the puck."
        )
        Spacer(modifier = Modifier.height(6.dp))

        DialInRuleCard(
            title = "🟡 Under-extracted (Sour / Salty)",
            desc = "Improve extraction and/or extract more: Grind finer, distribute more evenly (WDT), or increase yield."
        )
        Spacer(modifier = Modifier.height(6.dp))

        DialInRuleCard(
            title = "🔴 Over-extracted (Bitter / Dry)",
            desc = "Extract less and/or decrease yield: Grind coarser, decrease yield, or address channel cracks."
        )
        Spacer(modifier = Modifier.height(6.dp))

        DialInRuleCard(
            title = "⚖️ Adjusting Yield",
            desc = "When adjusting yield, do not change the dose! Time will change as a result. Only adjust grind if your shot time is too far off."
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onOpenBrewRecipes,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("btn_switch_to_brew_recipes"),
            colors = ButtonDefaults.buttonColors(
                containerColor = CoffeePrimary.copy(alpha = 0.16f),
                contentColor = CoffeePrimary
            ),
            border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocalCafe,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Open Step-by-Step Brew Recipes",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun DialInRuleCard(
    title: String,
    desc: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CoffeeSurface)
            .border(1.dp, CoffeeBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(10.dp)
    ) {
        Column {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )
        }
    }
}
