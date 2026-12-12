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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.components.CompactInputBox
import com.example.ui.components.ProcessSelectorField
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun CompactStopwatchCoffeeInfoBlock(
    origin: String,
    variety: String,
    process: String,
    coffeeName: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOriginChange: (String) -> Unit,
    onVarietyChange: (String) -> Unit,
    onProcessChange: (String) -> Unit,
    onCoffeeNameChange: (String) -> Unit,
    onOpenPickCoffee: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Origin",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted
        )
        CompactInputBox(
            value = origin,
            onValueChange = onOriginChange,
            placeholder = "e.g. Ethiopia Guji",
            fieldTestTag = "input_stopwatch_espresso_origin",
            containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
            minHeight = 36.dp,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        val extraCount = listOf(variety, process, coffeeName).count { it.isNotBlank() }
        val chipText = when {
            expanded -> "Coffee info ▴"
            extraCount > 0 -> "Coffee info ($extraCount) ▾"
            else -> "Coffee info ▾"
        }
        Box(
            modifier = Modifier
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (expanded || extraCount > 0) CoffeePrimary.copy(alpha = 0.14f) else CoffeeSurfaceVariant)
                .border(1.dp, if (expanded || extraCount > 0) CoffeePrimary.copy(alpha = 0.5f) else CoffeeBorder, RoundedCornerShape(7.dp))
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("btn_toggle_coffee_info"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = chipText,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (expanded || extraCount > 0) CoffeePrimary else CoffeeTextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    if (expanded) {
        Spacer(modifier = Modifier.height(6.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(8.dp)
                .testTag("section_stopwatch_coffee_info"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactLabeledCoffeeField(
                    value = variety,
                    onValueChange = onVarietyChange,
                    label = "Variety",
                    placeholder = "e.g. Bourbon",
                    fieldTestTag = "input_stopwatch_espresso_variety",
                    modifier = Modifier.weight(1f)
                )
                ProcessSelectorField(
                    value = process,
                    onValueChange = onProcessChange,
                    label = "Process",
                    placeholder = "e.g. Washed",
                    fieldTestTag = "input_stopwatch_espresso_process",
                    containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                    labelFontSize = 9.5.sp,
                    minHeight = 36.dp,
                    fontSize = 11.5.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                CompactLabeledCoffeeField(
                    value = coffeeName,
                    onValueChange = onCoffeeNameChange,
                    label = "Coffee name (optional)",
                    placeholder = "e.g. Worka Sakaro",
                    fieldTestTag = "input_stopwatch_espresso_coffee_name",
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CoffeePrimary.copy(alpha = 0.14f))
                        .border(1.dp, CoffeePrimary.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenPickCoffee)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("btn_pick_coffee_for_shot"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Pick from my coffees",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun CompactLabeledCoffeeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    fieldTestTag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        CompactInputBox(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            fieldTestTag = fieldTestTag,
            containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
            minHeight = 36.dp,
            fontSize = 11.5.sp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun PickCoffeeForShotDialog(
    coffees: List<CoffeeWithRecipes>,
    onSelectCoffee: (CoffeeEntity) -> Unit,
    onClearCoffee: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(coffees, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) coffees
        else coffees.filter { item ->
            val c = item.coffee
            c.roaster.lowercase().contains(q) ||
                c.name.lowercase().contains(q) ||
                c.displayOrigin.lowercase().contains(q) ||
                c.variety.lowercase().contains(q) ||
                c.process.lowercase().contains(q)
        }
    }

    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_pick_coffee_for_shot"),
        title = {
            Text(
                text = "Pick from my coffees",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactInputBox(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Filter by name, origin, variety, process...",
                    fieldTestTag = "input_pick_coffee_search",
                    containerColor = CoffeeSurfaceVariant.copy(alpha = 0.55f),
                    minHeight = 38.dp,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        Text(
                            text = if (coffees.isEmpty()) "No coffees in your log yet." else "No coffees match \"$search\".",
                            fontSize = 12.sp,
                            color = CoffeeTextMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, item -> item.coffee.id }) { idx, item ->
                            val c = item.coffee
                            val title = listOf(c.roaster.trim(), c.name.trim())
                                .filter { it.isNotBlank() }
                                .joinToString(" – ")
                                .ifBlank { "Unnamed Coffee" }
                            val origin = c.displayOrigin.ifBlank { CoffeeMatchingUtils.effectiveOrigin(c) }.trim()
                            val meta = listOf(origin, c.variety.trim(), c.process.trim())
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CoffeeSurfaceVariant)
                                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onSelectCoffee(c)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("pick_coffee_item_$idx")
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (meta.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = meta,
                                        fontSize = 10.5.sp,
                                        color = CoffeePrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_close_pick_coffee_for_shot")
            ) {
                Text("Close", color = CoffeeTextSecondary)
            }
        },
        dismissButton = if (onClearCoffee != null) {
            {
                TextButton(
                    onClick = {
                        onClearCoffee()
                        onDismiss()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_clear_pick_coffee_for_shot")
                ) {
                    Text("Clear", color = CoffeePrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        } else null
    )
}
