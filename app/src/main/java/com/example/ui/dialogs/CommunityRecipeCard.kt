package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Visibility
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
import com.example.data.model.PublicRecipeValidator
import com.example.ui.components.WaterPpmCardBadge
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeBrewAccent
import com.example.ui.theme.CoffeeBrewBorder
import com.example.ui.theme.CoffeeBrewSurface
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
    onInspect: (() -> Unit)? = null,
    onToggleStar: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val communityStages = remember(recipe.pourStagesJson) {
        BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
    }
    val isCommunityBrew = recipe.recipeType.equals(RECIPE_TYPE_BREW, ignoreCase = true) ||
        recipe.brewMethod.isNotBlank() ||
        communityStages.isNotEmpty()
    val yieldDisplay = remember(isCommunityBrew, recipe.yieldMl, recipe.targetWaterMl) {
        PublicRecipeValidator.formatYieldForDisplay(isCommunityBrew, recipe.yieldMl, recipe.targetWaterMl)
    }
    val timeDisplay = remember(recipe.time) {
        PublicRecipeValidator.formatTimeForDisplay(recipe.time)
    }
    val typeLabel = if (isCommunityBrew) {
        recipe.brewMethod.ifBlank { "Brew" }
    } else {
        "Espresso"
    }
    val metaLine = remember(recipe.origin, recipe.process, recipe.variety) {
        listOf(recipe.origin, recipe.process, recipe.variety)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onInspect != null) Modifier.clickable(onClick = onInspect) else Modifier
            )
            .testTag("community_recipe_card_${recipe.id}"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isCommunityBrew) CoffeeBrewBorder else CoffeeBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Row 1: Roaster + Type badge + Author
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(5.dp))
                            .border(0.75.dp, CoffeeBorder, RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = recipe.roaster,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(
                                if (isCommunityBrew) CoffeeBrewSurface else CoffeeBackground,
                                RoundedCornerShape(5.dp)
                            )
                            .border(
                                0.75.dp,
                                if (isCommunityBrew) CoffeeBrewBorder else CoffeeBorder.copy(alpha = 0.7f),
                                RoundedCornerShape(5.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = typeLabel,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCommunityBrew) CoffeeBrewAccent else CoffeeTextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(CoffeeBackground, RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = recipe.authorName,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoffeeTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Row 2: Coffee Name + single-line metadata
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = recipe.coffeeName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        fontSize = 10.sp,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Row 3: Compact key specs strip (full details open in Inspect dialog)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (isCommunityBrew) CoffeeBrewSurface else CoffeeBackground,
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(
                    0.75.dp,
                    if (isCommunityBrew) CoffeeBrewBorder else CoffeeBorder.copy(alpha = 0.6f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (recipe.dose.isNotBlank()) {
                            CompactMetricText(label = "Dose", value = "${recipe.dose}g")
                        }
                        if (yieldDisplay.isNotBlank()) {
                            CompactMetricText(label = if (isCommunityBrew) "Water" else "Yield", value = yieldDisplay)
                        }
                        if (timeDisplay.isNotBlank()) {
                            CompactMetricText(label = "Time", value = timeDisplay)
                        }
                        if (communityStages.isNotEmpty()) {
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${communityStages.size} pours",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeBrewAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (recipe.grinder.isNotBlank()) {
                            Text(
                                text = "⚙️ ${recipe.grinder}${if (recipe.grindSetting.isNotBlank()) " @ ${recipe.grindSetting}" else ""}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = CoffeeTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        if (recipe.waterPpm.isNotBlank()) {
                            WaterPpmCardBadge(
                                waterPpm = recipe.waterPpm,
                                testTag = "badge_community_water_ppm_${recipe.id}"
                            )
                        }
                    }
                }
            }

            // Row 4: Compact action bar (all controls >= 48.dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onToggleStar?.invoke() },
                    enabled = onToggleStar != null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 58.dp)
                        .testTag("btn_star_recipe_${recipe.id}"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isStarred) CoffeePrimary.copy(alpha = 0.16f) else CoffeeBackground,
                        contentColor = if (isStarred) CoffeePrimary else CoffeeTextSecondary
                    ),
                    border = BorderStroke(1.dp, if (isStarred) CoffeePrimary else CoffeeBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = if (isStarred) Icons.Default.Star else Icons.Default.StarOutline,
                        contentDescription = if (isStarred) "Unstar recipe" else "Star recipe",
                        tint = if (isStarred) CoffeePrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = recipe.starCount.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isStarred) CoffeePrimary else CoffeeText,
                        modifier = Modifier.testTag("star_count_${recipe.id}")
                    )
                }

                if (onInspect != null) {
                    OutlinedButton(
                        onClick = onInspect,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_inspect_recipe_${recipe.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CoffeeBackground,
                            contentColor = CoffeeText
                        ),
                        border = BorderStroke(1.dp, CoffeeBorder),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Inspect recipe",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Inspect",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = if (isImported) Icons.Default.Check else Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isImported) "Saved" else "Save",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isOwnedByCurrentUser && onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp)
                            .testTag("btn_delete_public_recipe_${recipe.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CoffeeBackground,
                            contentColor = CoffeeTextSecondary
                        ),
                        border = BorderStroke(1.dp, CoffeeBorder),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete from Community",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactMetricText(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            fontSize = 9.5.sp,
            color = CoffeeTextMuted,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}
