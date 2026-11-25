package com.example.ui.dialogs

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun InfoMenuDialog(
    onDismiss: () -> Unit,
    onOpenCoffeeKnowledge: () -> Unit,
    onOpenEspressoCompass: () -> Unit,
    onOpenVarietyTree: () -> Unit = {},
    onOpenBrewAnalysis: () -> Unit = {}
) {
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .testTag("info_menu_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                InfoMenuHeader(onDismiss = onDismiss)

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Featured First Item: Coffee Guide (Brew Recipes & Espresso Compass)
                    InfoMenuCard(
                        title = "Coffee Guide",
                        badge = "Espresso/Brew",
                        subtitle = "Step by Step guide for beginners",
                        icon = Icons.Default.Explore,
                        featured = true,
                        testTag = "btn_menu_espresso_compass",
                        chevronContentDescription = "Open Coffee Guide",
                        onClick = onOpenEspressoCompass
                    )

                    // 2. Coffee Knowledge (Encyclopedia & Atlas)
                    InfoMenuCard(
                        title = "Coffee Knowledge",
                        badge = "ENCYCLOPEDIA & ATLAS",
                        subtitle = "Origins, Heirloom & botanical varieties & Processing guides",
                        icon = Icons.Default.AutoStories,
                        featured = false,
                        testTag = "btn_menu_coffee_knowledge",
                        chevronContentDescription = "Open Coffee Knowledge",
                        onClick = onOpenCoffeeKnowledge
                    )

                    // 3. Interactive Coffee Variety Family Tree (HTML/JS viewer)
                    InfoMenuCard(
                        title = "Coffee Variety Tree",
                        badge = "FAMILY TREE",
                        subtitle = "Interactive botanical lineage, branches, A–Z index & growing regions",
                        icon = Icons.Default.AccountTree,
                        featured = false,
                        testTag = "btn_menu_variety_tree",
                        chevronContentDescription = "Open Coffee Variety Tree",
                        onClick = onOpenVarietyTree
                    )

                    // 4. Brew Analysis Scatter Plot (Time x TDS x Yield)
                    InfoMenuCard(
                        title = "Brew Analysis",
                        badge = "SCATTER PLOT",
                        subtitle = "Visualize Brew Time, Water TDS (ppm) & Yield across logged recipes",
                        icon = Icons.Default.Analytics,
                        featured = false,
                        testTag = "btn_menu_brew_analysis",
                        chevronContentDescription = "Open Brew Analysis",
                        onClick = onOpenBrewAnalysis
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoMenuHeader(onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CoffeePrimary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Coffee & Dial-in Info",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                Text(
                    text = "Encyclopedia, origins & extraction guides",
                    fontSize = 12.sp,
                    color = CoffeeTextMuted
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_info_menu")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close Info Menu",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun InfoMenuCard(
    title: String,
    badge: String,
    subtitle: String,
    icon: ImageVector,
    featured: Boolean,
    testTag: String,
    chevronContentDescription: String,
    onClick: () -> Unit
) {
    val containerColor: Color = if (featured) CoffeeSurfaceVariant else CoffeeSurface
    val iconBgColor: Color = if (featured) CoffeePrimary else CoffeePrimary.copy(alpha = 0.2f)
    val iconTintColor: Color = if (featured) CoffeeOnPrimary else CoffeePrimary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(if (featured) 46.dp else 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTintColor,
                    modifier = Modifier.size(if (featured) 26.dp else 24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .background(
                                CoffeePrimary.copy(alpha = 0.2f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary,
                            softWrap = false,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = CoffeeTextMuted,
                    lineHeight = 16.sp
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = chevronContentDescription,
                tint = CoffeePrimary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
