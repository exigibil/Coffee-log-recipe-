package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.AutoNoteCleanupCandidate
import com.example.data.repository.DuplicateCoffeeGroup
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun DuplicateCoffeesCleanupDialog(
    groups: List<DuplicateCoffeeGroup>,
    onConfirmMerge: () -> Unit,
    onDismiss: () -> Unit
) {
    val totalExtras = groups.sumOf { it.extras.size }
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_duplicate_coffees_cleanup"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MergeType,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Merge Duplicate Coffees",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Found ${groups.size} duplicate coffee group(s) ($totalExtras extra record(s)). Merging moves unique recipes into one coffee, fills blank metadata, and deletes only the extra copies.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groups, key = { it.keeper.coffee.id }) { group ->
                        DuplicateCoffeeGroupPreviewCard(group)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmMerge,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_confirm_merge_duplicate_coffees")
            ) {
                Text("Merge Duplicates", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_merge_duplicate_coffees")
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
private fun DuplicateCoffeeGroupPreviewCard(group: DuplicateCoffeeGroup) {
    val keeper = group.keeper
    val totalRecipesAfter = keeper.recipes.size + group.extras.sumOf { it.recipes.size }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "Keep: ${keeper.coffee.roaster} – ${keeper.coffee.name}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
            Text(
                text = "Merge ${group.extras.size} duplicate copy(ies) -> up to $totalRecipesAfter recipe(s) preserved",
                fontSize = 11.sp,
                color = CoffeePrimary
            )
        }
    }
}

@Composable
fun CleanAutoNotesDialog(
    candidates: List<AutoNoteCleanupCandidate>,
    onConfirmClean: () -> Unit,
    onDismiss: () -> Unit
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_clean_auto_notes"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CleaningServices,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Clean Auto-Generated Shot Notes",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Found ${candidates.size} recipe(s) containing auto-generated stopwatch session text in Personal notes. Your own written notes will be preserved.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(candidates, key = { it.recipeId }) { item ->
                        AutoNotePreviewCard(item)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmClean,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_confirm_clean_auto_notes")
            ) {
                Text("Remove Auto Notes", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_clean_auto_notes")
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
private fun AutoNotePreviewCard(item: AutoNoteCleanupCandidate) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Text(
            text = "${item.roaster} – ${item.coffeeName} (${item.recipeLabel})",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeText
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Current: ${item.originalNotes}",
            fontSize = 10.sp,
            color = CoffeeTextMuted
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = if (item.cleanedNotes.isBlank()) "After cleanup: (empty)" else "Kept user note: ${item.cleanedNotes}",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeeSuccess
        )
    }
}
