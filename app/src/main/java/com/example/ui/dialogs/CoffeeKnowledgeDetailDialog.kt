package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeKnowledgeEntity
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun CoffeeKnowledgeDetailDialog(
    knowledge: CoffeeKnowledgeEntity,
    onToggleFavorite: (String, Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val categoryIcon = when (knowledge.category) {
        "ORIGIN" -> Icons.Default.Public
        "VARIETY" -> Icons.Default.Spa
        else -> Icons.Default.WaterDrop
    }

    val categoryColor = when (knowledge.category) {
        "ORIGIN" -> Color(0xFF00A896)
        "VARIETY" -> Color(0xFF74C69D)
        else -> Color(0xFFE63946)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(categoryColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon,
                            contentDescription = null,
                            tint = categoryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = knowledge.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                        }
                        Text(
                            text = knowledge.category,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = categoryColor
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onToggleFavorite(knowledge.id, knowledge.isFavorite) },
                        modifier = Modifier.size(32.dp).testTag("btn_favorite_knowledge_${knowledge.id}")
                    ) {
                        Icon(
                            imageVector = if (knowledge.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Toggle Favorite",
                            tint = if (knowledge.isFavorite) Color(0xFFE63946) else CoffeeTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp).testTag("btn_close_knowledge_detail")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (knowledge.subtitle.isNotBlank()) {
                    Text(
                        text = knowledge.subtitle,
                        fontSize = 12.sp,
                        color = CoffeePrimary,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (knowledge.cupProfile.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "CUP PROFILE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeTextMuted,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = knowledge.cupProfile,
                                fontSize = 12.sp,
                                color = CoffeeText,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                if (knowledge.altitude.isNotBlank() || knowledge.harvestSeason.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (knowledge.altitude.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                                    .padding(8.dp)
                            ) {
                                Text("ALTITUDE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                Text(knowledge.altitude, fontSize = 11.sp, color = CoffeeText)
                            }
                        }
                        if (knowledge.harvestSeason.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                                    .padding(8.dp)
                            ) {
                                Text("HARVEST", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                Text(knowledge.harvestSeason, fontSize = 11.sp, color = CoffeeText)
                            }
                        }
                    }
                }

                if (knowledge.lineage.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    ) {
                        Text("LINEAGE / GENEALOGY", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                        Text(knowledge.lineage, fontSize = 11.sp, color = CoffeePrimary)
                    }
                }

                if (knowledge.details.isNotBlank()) {
                    Column {
                        Text(
                            text = "OVERVIEW & AGRONOMY",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = knowledge.details,
                            fontSize = 12.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }

                HorizontalDivider(color = CoffeeBorder)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = CoffeeTextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Source: The World Atlas of Coffee (James Hoffmann)",
                        fontSize = 10.sp,
                        color = CoffeeTextMuted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("btn_close_knowledge_popup")
            ) {
                Text("Back to Coffee Card", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    )
}
