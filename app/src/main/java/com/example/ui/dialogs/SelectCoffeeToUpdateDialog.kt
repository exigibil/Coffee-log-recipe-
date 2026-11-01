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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.SearchUtils

@Composable
fun SelectCoffeeToUpdateDialog(
    allCoffees: List<CoffeeWithRecipes>,
    selectedCoffeeId: String?,
    onSelectCoffee: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val filteredCoffees = remember(allCoffees, searchQuery) {
        if (searchQuery.isBlank()) {
            allCoffees
        } else {
            allCoffees.filter { item ->
                SearchUtils.matchesAny(
                    searchQuery,
                    item.coffee.roaster,
                    item.coffee.name,
                    item.coffee.displayCountry,
                    item.coffee.displayZone,
                    item.coffee.origin,
                    item.coffee.variety,
                    item.coffee.process
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .testTag("dialog_select_coffee_to_update"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // ==========================================
                // 1. FIXED TOP HEADER (Fixed at top of screen)
                // ==========================================
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CoffeePrimary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Select Coffee to Update",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Select the target coffee for this scan",
                                fontSize = 11.sp,
                                color = CoffeeTextMuted,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("btn_close_select_coffee_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // ==============================================================
                // 2. FIXED SEARCH BAR AT TOP OF SCREEN (Stays fixed while scrolling!)
                // ==============================================================
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search roaster, coffee, origin, variety…",
                            fontSize = 12.sp,
                            color = CoffeeTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoffeePrimary,
                        unfocusedBorderColor = CoffeeBorder,
                        focusedContainerColor = CoffeeSurfaceVariant,
                        unfocusedContainerColor = CoffeeSurfaceVariant,
                        cursorColor = CoffeePrimary,
                        focusedTextColor = CoffeeText,
                        unfocusedTextColor = CoffeeText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_search_coffee_to_update")
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Status info row (Fixed)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            "${allCoffees.size} coffees in your log"
                        } else {
                            "${filteredCoffees.size} of ${allCoffees.size} matching \"$searchQuery\""
                        },
                        fontSize = 11.sp,
                        color = CoffeeTextMuted,
                        fontWeight = FontWeight.Medium
                    )

                    if (searchQuery.isNotBlank()) {
                        Text(
                            text = "Reset",
                            fontSize = 11.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { searchQuery = "" }
                                .padding(4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(8.dp))

                // ==============================================================
                // 3. SCROLLABLE COFFEE LIST (Scrolls below the fixed top search bar)
                // ==============================================================
                if (filteredCoffees.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No coffees match \"$searchQuery\"",
                                fontSize = 14.sp,
                                color = CoffeeTextMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { searchQuery = "" },
                                colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                            ) {
                                Text("Clear search filter", color = CoffeePrimary, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .lazyListScrollbar(listState),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = filteredCoffees,
                                key = { it.coffee.id }
                            ) { item ->
                                val isSelected = item.coffee.id == selectedCoffeeId
                                CoffeeSelectionCard(
                                    item = item,
                                    isSelected = isSelected,
                                    onClick = {
                                        onSelectCoffee(item.coffee.id)
                                        onDismiss()
                                    }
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
private fun CoffeeSelectionCard(
    item: CoffeeWithRecipes,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) CoffeePrimary else CoffeeBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .testTag("select_coffee_item_${item.coffee.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) CoffeePrimary.copy(alpha = 0.12f) else CoffeeSurface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Roaster badge & Recipe count badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.coffee.roaster.uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary,
                            letterSpacing = 0.5.sp,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(CoffeeBackground, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${item.recipes.size} recipe${if (item.recipes.size != 1) "s" else ""}",
                            fontSize = 10.sp,
                            color = CoffeeTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Coffee Name
                Text(
                    text = item.coffee.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) CoffeePrimary else CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Origin / Process / Variety
                val originDetails = listOfNotNull(
                    item.coffee.displayOrigin.takeIf { it.isNotBlank() },
                    item.coffee.process.takeIf { it.isNotBlank() },
                    item.coffee.variety.takeIf { it.isNotBlank() }
                ).joinToString(" · ")

                if (originDetails.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = originDetails,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Selection Indicator
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) CoffeePrimary else CoffeeBorder,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
