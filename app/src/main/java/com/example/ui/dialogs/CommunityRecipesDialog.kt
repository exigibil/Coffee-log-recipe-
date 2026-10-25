package com.example.ui.dialogs

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PublicRecipe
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
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var importedRecipeId by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp, bottom = 16.dp, start = 12.dp, end = 12.dp)
                .testTag("dialog_community_recipes"),
            shape = RoundedCornerShape(20.dp),
            color = CoffeeBackground,
            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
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
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CoffeePrimary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = "Community",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Community Recipes",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Text(
                                text = "Discover public brew dial-ins from other users",
                                fontSize = 12.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_community_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = CoffeeTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("community_search_input"),
                    placeholder = {
                        Text(
                            text = "Search roaster, coffee, machine, grinder, author…",
                            color = CoffeeTextMuted,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CoffeeText,
                        unfocusedTextColor = CoffeeText,
                        focusedContainerColor = CoffeeSurface,
                        unfocusedContainerColor = CoffeeSurface,
                        focusedBorderColor = CoffeePrimary,
                        unfocusedBorderColor = CoffeeBorder
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Results count and info badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${publicRecipes.size} recipes available",
                        fontSize = 12.sp,
                        color = CoffeeTextMuted,
                        fontWeight = FontWeight.Medium
                    )

                    Box(
                        modifier = Modifier
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "🌐 Live Cloud Search",
                            fontSize = 10.sp,
                            color = CoffeeSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Recipes List or Empty State
                if (publicRecipes.isEmpty()) {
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
                                fontSize = 48.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "No recipes match \"$searchQuery\"" else "No community recipes published yet",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "Try searching for a different bean, roaster, or machine." else "Be the first! Tap 'Public' on any recipe in your coffee cards to share it with other coffee enthusiasts.",
                                fontSize = 13.sp,
                                color = CoffeeTextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(publicRecipes, key = { it.id }) { recipe ->
                            CommunityRecipeCard(
                                recipe = recipe,
                                isImported = importedRecipeId == recipe.id,
                                onImport = {
                                    importedRecipeId = recipe.id
                                    onImportRecipe(recipe)
                                    Toast.makeText(context, "Added \"${recipe.coffeeName}\" to your Coffee Log!", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CommunityRecipeCard(
    recipe: PublicRecipe,
    isImported: Boolean,
    onImport: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("community_recipe_card_${recipe.id}"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Roaster & Coffee Name
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    // Roaster Tag
                    Box(
                        modifier = Modifier
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = recipe.roaster,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = recipe.coffeeName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CoffeeText
                    )

                    if (recipe.origin.isNotBlank() || recipe.process.isNotBlank() || recipe.variety.isNotBlank()) {
                        val details = listOf(recipe.origin, recipe.process, recipe.variety)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        Text(
                            text = details,
                            fontSize = 12.sp,
                            color = CoffeeTextMuted
                        )
                    }
                }

                // Author Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(CoffeeBackground, RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = recipe.authorName,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dial-in Parameters Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CoffeeBackground,
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    // Grinder & Machine
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "⚙️ ${recipe.grinder}${if (recipe.grindSetting.isNotBlank()) " @ ${recipe.grindSetting}" else ""}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = CoffeeText
                        )
                        if (recipe.machine.isNotBlank()) {
                            Text(
                                text = "☕ ${recipe.machine}",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Ratio: Dose, Yield, Time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (recipe.dose.isNotBlank()) {
                            Text(
                                text = "Dose: ${recipe.dose}g",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                        if (recipe.yieldMl.isNotBlank()) {
                            Text(
                                text = "Yield: ${recipe.yieldMl}g",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                        if (recipe.time.isNotBlank()) {
                            Text(
                                text = "Time: ${recipe.time}s",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                        if (recipe.roast.isNotBlank()) {
                            Text(
                                text = recipe.roast,
                                fontSize = 12.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }

                    // Notes if present
                    if (recipe.notes.isNotBlank() || recipe.tastingNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val notesText = listOf(recipe.tastingNotes, recipe.notes)
                            .filter { it.isNotBlank() }
                            .joinToString(" — ")
                        Text(
                            text = "💬 $notesText",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Import Button
            Button(
                onClick = onImport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .testTag("btn_import_recipe_${recipe.id}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isImported) CoffeeSuccess else CoffeePrimary,
                    contentColor = CoffeeBackground
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = if (isImported) Icons.Default.Add else Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isImported) "✓ Saved to My Brews" else "Save Recipe to My Coffee Log",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
