package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.model.PublicRecipe
import com.example.ui.components.WaterPpmCardBadge
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeBrewAccent
import com.example.ui.theme.CoffeeBrewBorder
import com.example.ui.theme.CoffeeBrewSurface
import com.example.ui.theme.CoffeeBrewSurfaceVariant
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun CommunityRecipeCard(
    recipe: PublicRecipe,
    isImported: Boolean,
    isStarred: Boolean = false,
    isOwnedByCurrentUser: Boolean = false,
    onImport: () -> Unit,
    onToggleStar: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("community_recipe_card_${recipe.id}"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(CoffeeSurfaceVariant, RoundedCornerShape(5.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = recipe.roaster,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(CoffeeBackground, RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = recipe.authorName,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoffeeTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = recipe.coffeeName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (recipe.origin.isNotBlank() || recipe.process.isNotBlank() || recipe.variety.isNotBlank()) {
                val details = listOf(recipe.origin, recipe.process, recipe.variety)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                    text = details,
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val communityStages = remember(recipe.pourStagesJson) {
                BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
            }
            val isCommunityBrew = recipe.recipeType.equals(RECIPE_TYPE_BREW, ignoreCase = true) ||
                communityStages.isNotEmpty()

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (isCommunityBrew) CoffeeBrewSurface else CoffeeBackground,
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(
                    1.dp,
                    if (isCommunityBrew) CoffeeBrewBorder else CoffeeBorder.copy(alpha = 0.6f)
                )
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚙️ ${recipe.grinder}${if (recipe.grindSetting.isNotBlank()) " @ ${recipe.grindSetting}" else ""}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = CoffeeText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (recipe.machine.isNotBlank()) {
                            Text(
                                text = "☕ ${recipe.machine}",
                                fontSize = 11.sp,
                                color = CoffeeTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (recipe.dose.isNotBlank()) {
                            Text(
                                text = "Dose: ${recipe.dose}g",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (recipe.yieldMl.isNotBlank()) {
                            Text(
                                text = "Yield: ${recipe.yieldMl}g",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (recipe.time.isNotBlank()) {
                            Text(
                                text = "Time: ${recipe.time}s",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (recipe.roast.isNotBlank()) {
                            Text(
                                text = recipe.roast,
                                fontSize = 11.sp,
                                color = CoffeeTextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (communityStages.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val isSnap = recipe.brewMethod.equals("Snap", ignoreCase = true)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    CoffeeBrewSurfaceVariant.copy(alpha = 0.72f),
                                    RoundedCornerShape(6.dp)
                                )
                                .border(0.5.dp, CoffeeBrewBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("community_pour_stages_${recipe.id}"),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${recipe.brewMethod.ifBlank { "Brew" }} Pours (${communityStages.size})${if (recipe.targetWaterMl.isNotBlank()) " · ${recipe.targetWaterMl}ml" else ""}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeBrewAccent
                            )
                            communityStages.forEachIndexed { idx, st ->
                                val snapTag = if (isSnap && (st.snaps ?: 0) > 0) " · Snap ${st.snaps}" else ""
                                Text(
                                    text = "#${st.stepNumber} ${st.label}: ${st.waterMl.ifBlank { "0" }}ml · ${st.timeSec}s$snapTag",
                                    fontSize = 10.sp,
                                    color = CoffeeTextSecondary
                                )
                                if (idx < communityStages.lastIndex && st.waitSec > 0) {
                                    Text(
                                        text = "  ↳ Wait ${st.waitSec}s before ${communityStages[idx + 1].label}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = CoffeePrimary
                                    )
                                }
                            }
                        }
                    }

                    if (recipe.waterPpm.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        WaterPpmCardBadge(
                            waterPpm = recipe.waterPpm,
                            testTag = "badge_community_water_ppm_${recipe.id}"
                        )
                    }

                    if (recipe.notes.isNotBlank() || recipe.tastingNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val notesText = listOf(recipe.tastingNotes, recipe.notes)
                            .filter { it.isNotBlank() }
                            .joinToString(" — ")
                        Text(
                            text = "💬 $notesText",
                            fontSize = 10.sp,
                            color = CoffeeTextMuted,
                            lineHeight = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onToggleStar?.invoke() },
                    enabled = onToggleStar != null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 68.dp)
                        .testTag("btn_star_recipe_${recipe.id}"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isStarred) CoffeePrimary.copy(alpha = 0.16f) else CoffeeBackground,
                        contentColor = if (isStarred) CoffeePrimary else CoffeeTextSecondary
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isStarred) CoffeePrimary else CoffeeBorder
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = if (isStarred) Icons.Default.Star else Icons.Default.StarOutline,
                        contentDescription = if (isStarred) "Unstar recipe" else "Star recipe",
                        tint = if (isStarred) CoffeePrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = recipe.starCount.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isStarred) CoffeePrimary else CoffeeText,
                        modifier = Modifier.testTag("star_count_${recipe.id}")
                    )
                }

                Button(
                    onClick = onImport,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_import_recipe_${recipe.id}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isImported) CoffeeSuccess else CoffeePrimary,
                        contentColor = CoffeeBackground
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = if (isImported) Icons.Default.Add else Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isImported) "✓ Saved to My Brews" else "Save Recipe to My Log",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isOwnedByCurrentUser && onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_delete_public_recipe_${recipe.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CoffeeBackground,
                            contentColor = CoffeeTextSecondary
                        ),
                        border = BorderStroke(1.dp, CoffeeBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete from Community",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
