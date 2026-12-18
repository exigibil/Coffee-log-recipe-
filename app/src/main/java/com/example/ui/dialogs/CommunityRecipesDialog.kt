package com.example.ui.dialogs

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PublicRecipe
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.components.CoffeeModalDialog
import com.example.ui.components.CoffeeModalHeader
import com.example.ui.components.CoffeeSearchBar
import com.example.ui.components.FastScroller
import com.example.ui.theme.CoffeeBackground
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
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var importedRecipeId by remember { mutableStateOf<String?>(null) }
    var inspectedRecipe by remember { mutableStateOf<PublicRecipe?>(null) }
    var pendingDeleteRecipe by remember { mutableStateOf<PublicRecipe?>(null) }

    val communityListState = rememberLazyListState()

    CoffeeModalDialog(
        onDismissRequest = {
            if (inspectedRecipe != null) inspectedRecipe = null else onDismiss()
        },
        dialogTestTag = "dialog_community_recipes",
        widthFraction = 0.96f,
        heightFraction = 0.92f,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        val currentInspected = inspectedRecipe
        if (currentInspected != null) {
            val latest = publicRecipes.firstOrNull { it.id == currentInspected.id } ?: currentInspected
            CommunityRecipeDetailContent(
                recipe = latest,
                isImported = importedRecipeId == latest.id,
                isStarred = latest.id in starredRecipeIds,
                onImport = {
                    importedRecipeId = latest.id
                    inspectedRecipe = null
                    onImportRecipe(latest)
                    Toast.makeText(context, "Added \"${latest.coffeeName}\" to your Coffee Log!", Toast.LENGTH_SHORT).show()
                },
                onToggleStar = if (onToggleStar != null) {
                    { onToggleStar(latest) }
                } else null,
                onBack = { inspectedRecipe = null },
                onCloseAll = onDismiss
            )
            return@CoffeeModalDialog
        }
        CoffeeModalHeader(
            title = "Community Recipes",
            subtitle = "Discover complete public recipes — tap any card to inspect",
            titleFontSize = 17.sp,
            icon = Icons.Default.Public,
            iconBgAlpha = 0.15f,
            closeButtonSize = 32.dp,
            closeTestTag = "btn_close_community_dialog",
            onDismiss = onDismiss
        )

        Spacer(modifier = Modifier.height(10.dp))

        CoffeeSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = "Search roaster, coffee, machine, grinder, author…",
            inputTestTag = "community_search_input",
            height = 46.dp,
            clearContentDescription = "Clear"
        )

        Spacer(modifier = Modifier.height(8.dp))

                val cleanRecipes = remember(publicRecipes) {
                    publicRecipes.filter { r ->
                        val isTest = r.coffeeName.contains("test", ignoreCase = true) ||
                            r.roaster.contains("test", ignoreCase = true) ||
                            r.authorName.contains("test", ignoreCase = true) ||
                            r.notes.contains("test data", ignoreCase = true) ||
                            r.coffeeName.equals("Test Coffee", ignoreCase = true)
                        !isTest &&
                            r.coffeeName.isNotBlank() &&
                            com.example.data.model.PublicRecipeValidator.isCompleteForCommunity(r)
                    }
                }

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
                            Text(text = "☕", fontSize = 42.sp)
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
                                text = if (searchQuery.isNotBlank()) "Try searching for a different bean, roaster, or machine." else "Share any recipe with Dose, Yield, Time, and Grinder filled in by tapping 'Private' on your coffee card.",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 16.sp
                            )
                        }
                    }
                } else {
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
                                    onInspect = { inspectedRecipe = recipe },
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
                            if (hasMore && onLoadMore != null && searchQuery.isBlank()) {
                                item(key = "community_load_more") {
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = onLoadMore,
                                        enabled = !isLoadingMore,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                            .testTag("btn_load_more_community_recipes")
                                    ) {
                                        Text(
                                            text = if (isLoadingMore) "Loading more…" else "Load more recipes",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CoffeePrimary
                                        )
                                    }
                                }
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
                                .align(Alignment.TopEnd)
                                .fillMaxHeight()
                                .padding(top = 4.dp, bottom = 12.dp)
                                .testTag("community_fast_scroller")
                        )
                    }
                }
            }

    pendingDeleteRecipe?.let { target ->
        CoffeeAlertDialog(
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
