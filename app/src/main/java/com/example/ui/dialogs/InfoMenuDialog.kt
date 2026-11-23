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
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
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
                            .size(32.dp)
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
                    // 1. Featured Primary Guide: Coffee Knowledge (Encyclopedia & Atlas)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .clickable { onOpenCoffeeKnowledge() }
                            .testTag("btn_menu_coffee_knowledge"),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CoffeePrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoStories,
                                    contentDescription = null,
                                    tint = CoffeeOnPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Coffee Knowledge",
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
                                            text = "ENCYCLOPEDIA & ATLAS",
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
                                    text = "Origins, Heirloom & botanical varieties, Processing & Brewing Science with exact ratios",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted,
                                    lineHeight = 16.sp
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Coffee Knowledge",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // 2. Featured Button: Espresso Taste Compass
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .clickable { onOpenEspressoCompass() }
                            .testTag("btn_menu_espresso_compass"),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CoffeePrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Explore,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Espresso Taste Compass",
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
                                            text = "DIAL-IN",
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
                                    text = "Interactive dial-in diagram, extraction rules & flavor map by Barista Hustle",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted,
                                    lineHeight = 16.sp
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Espresso Taste Compass",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // 3. Interactive Coffee Variety Family Tree (HTML/JS viewer)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .clickable { onOpenVarietyTree() }
                            .testTag("btn_menu_variety_tree"),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CoffeePrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountTree,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Coffee Variety Tree",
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
                                            text = "FAMILY TREE",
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
                                    text = "Interactive botanical lineage, branches, A–Z index & growing regions",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted,
                                    lineHeight = 16.sp
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Coffee Variety Tree",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // 3B. Brew Analysis Scatter Plot (Time x TDS x Yield)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .clickable { onOpenBrewAnalysis() }
                            .testTag("btn_menu_brew_analysis"),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CoffeePrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Analytics,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Brew Analysis",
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
                                            text = "SCATTER PLOT",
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
                                    text = "Visualize Brew Time, Water TDS (ppm) & Yield across logged recipes",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted,
                                    lineHeight = 16.sp
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Brew Analysis",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // 4. Quick Reference: Standard Brew Ratios
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.LocalCafe,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Standard Brew Ratios",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = CoffeeText
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            BrewRatioRow(name = "Ristretto", ratio = "1 : 1 — 1 : 1.5", desc = "Rich, heavy body, reduced acidity")
                            Spacer(modifier = Modifier.height(6.dp))
                            BrewRatioRow(name = "Espresso Normale", ratio = "1 : 2 — 1 : 2.5", desc = "Standard espresso, balanced sweet & sour")
                            Spacer(modifier = Modifier.height(6.dp))
                            BrewRatioRow(name = "Lungo", ratio = "1 : 3 — 1 : 4", desc = "High extraction, lighter body, tea-like")
                            Spacer(modifier = Modifier.height(6.dp))
                            BrewRatioRow(name = "Filter / V60", ratio = "1 : 16.6 (60g/L)", desc = "Bright clarity, sparkling fruit acidity")
                        }
                    }

                    // 5. Dial-in Golden Rules
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Dial-in Golden Rules",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = CoffeeText
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "• Lock Dose First: Keep dry grounds consistent (e.g. 18.0g) while dialing in.\n" +
                                        "• Taste Sour / Salty? Increase yield or grind slightly finer to extract more sweetness.\n" +
                                        "• Taste Bitter / Dry / Astringent? Decrease yield or coarsen grind to extract less.\n" +
                                        "• Water Temp: 92°C–94°C for dark/medium roasts, 94°C–96°C for light roasts.",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrewRatioRow(name: String, ratio: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CoffeeText)
            Text(text = desc, fontSize = 10.sp, color = CoffeeTextMuted)
        }
        Text(
            text = ratio,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = CoffeePrimary
        )
    }
}
