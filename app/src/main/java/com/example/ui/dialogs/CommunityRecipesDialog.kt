package com.example.ui.dialogs

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.ui.components.FastScroller
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.model.PublicRecipe
import com.example.ui.components.WaterPpmCardBadge
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun CommunityRecipesDialog(
    publicRecipes: List<PublicRecipe>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onImportRecipe: (PublicRecipe) -> Unit,
    starredRecipeIds: Set<String> = emptySet(),
    onToggleStar: ((PublicRecipe) -> Unit)? = null,
    currentUserId: String? = null,
    onDeleteRecipe: ((PublicRecipe) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var importedRecipeId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteRecipe by remember { mutableStateOf<PublicRecipe?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .imePadding()
                .testTag("dialog_community_recipes"),
            shape = RoundedCornerShape(18.dp),
            color = CoffeeBackground,
            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // Header Bar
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
                                imageVector = Icons.Default.Public,
                                contentDescription = "Community",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Community Recipes",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Text(
                                text = "Discover public brew dial-ins from other users",
                                fontSize = 11.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("btn_close_community_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search Bar (Clean BasicTextField with no clipping)
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 13.sp,
                        color = CoffeeText,
                        textAlign = TextAlign.Start
                    ),
                    cursorBrush = SolidColor(CoffeePrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("community_search_input"),
                    decorationBox = { innerTextField ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(CoffeeSurface, RoundedCornerShape(10.dp))
                                .border(1.dp, if (searchQuery.isNotBlank()) CoffeePrimary else CoffeeBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = if (searchQuery.isNotBlank()) CoffeePrimary else CoffeeTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search roaster, coffee, machine, grinder, author…",
                                        color = CoffeeTextMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                                innerTextField()
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear",
                                        tint = CoffeeTextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Filter out unrecognized test data
                val cleanRecipes = remember(publicRecipes) {
                    publicRecipes.filter { r ->
                        val isTest = r.coffeeName.contains("test", ignoreCase = true) ||
                                     r.roaster.contains("test", ignoreCase = true) ||
                                     r.authorName.contains("test", ignoreCase = true) ||
                                     r.notes.contains("test data", ignoreCase = true) ||
                                     r.coffeeName.equals("Test Coffee", ignoreCase = true)
                        !isTest
                    }
                }

                // Results count and info badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${cleanRecipes.size} recipes available",
                        fontSize = 11.sp,
                        color = CoffeeTextMuted,
                        fontWeight = FontWeight.Medium
                    )

                    Box(
                        modifier = Modifier
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "🌐 Live Cloud Search",
                            fontSize = 10.sp,
                            color = CoffeeSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Recipes List or Empty State
                if (cleanRecipes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "☕",
                                fontSize = 42.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "No recipes match \"$searchQuery\"" else "No community recipes published yet",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "Try searching for a different bean, roaster, or machine." else "Be the first! Tap 'Public' on any recipe in your coffee cards to share it with other coffee enthusiasts.",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 16.sp
                            )
                        }
                    }
                } else {
                    val communityListState = rememberLazyListState()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LazyColumn(
                            state = communityListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("community_recipes_list"),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 52.dp, end = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(cleanRecipes, key = { it.id }) { recipe ->
                                val isOwnedByUser = !currentUserId.isNullOrBlank() && recipe.authorId == currentUserId
                                CommunityRecipeCard(
                                    recipe = recipe,
                                    isImported = importedRecipeId == recipe.id,
                                    isStarred = recipe.id in starredRecipeIds,
                                    isOwnedByCurrentUser = isOwnedByUser,
                                    onImport = {
                                        importedRecipeId = recipe.id
                                        onImportRecipe(recipe)
                                        Toast.makeText(context, "Added \"${recipe.coffeeName}\" to your Coffee Log!", Toast.LENGTH_SHORT).show()
                                    },
                                    onToggleStar = if (onToggleStar != null) {
                                        { onToggleStar(recipe) }
                                    } else null,
                                    onDelete = if (isOwnedByUser && onDeleteRecipe != null) {
                                        { pendingDeleteRecipe = recipe }
                                    } else null
                                )
                            }
                            item(key = "community_list_bottom_spacer") {
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }

                        FastScroller(
                            state = communityListState,
                            itemCount = cleanRecipes.size,
                            getSectionTitle = { index ->
                                if (index in cleanRecipes.indices) {
                                    val r = cleanRecipes[index]
                                    r.roaster.ifBlank { r.coffeeName }
                                } else ""
                            },
                            modifier = Modifier
                                .align(androidx.compose.ui.Alignment.TopEnd)
                                .fillMaxHeight()
                                .padding(top = 4.dp, bottom = 12.dp)
                                .testTag("community_fast_scroller")
                        )
                    }
                }
            }
        }
    }

    pendingDeleteRecipe?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRecipe = null },
            containerColor = CoffeeSurface,
            title = {
                Text(
                    text = "Remove Community Recipe?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            },
            text = {
                Text(
                    text = "Remove \"${target.coffeeName}\" (${target.roaster}) from public Community Recipes?",
                    fontSize = 13.sp,
                    color = CoffeeTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRecipe?.invoke(target)
                        pendingDeleteRecipe = null
                    },
                    modifier = Modifier.testTag("btn_confirm_delete_public_recipe"),
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                ) {
                    Text("Remove", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecipe = null }) {
                    Text("Cancel", color = CoffeeTextSecondary)
                }
            }
        )
    }
}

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
            // Header: Roaster Badge on left, Author Badge on right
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

            // Coffee Name
            Text(
                text = recipe.coffeeName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Origin / Process / Variety details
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

            // Dial-in Parameters Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CoffeeBackground,
                shape = RoundedCornerShape(7.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    // Grinder & Machine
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

                    // Ratio: Dose, Yield, Time, Roast in a clean compact row with softWrap=false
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

                    val communityStages = remember(recipe.pourStagesJson) {
                        BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
                    }
                    if (communityStages.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val isSnap = recipe.brewMethod.equals("Snap", ignoreCase = true)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("community_pour_stages_${recipe.id}"),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${recipe.brewMethod.ifBlank { "Brew" }} Pours (${communityStages.size})${if (recipe.targetWaterMl.isNotBlank()) " · ${recipe.targetWaterMl}ml" else ""}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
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

                    // Tasting notes / recipe notes if present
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

            // Actions Row: Rate Star button (>=48dp touch target) + Save Recipe button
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
