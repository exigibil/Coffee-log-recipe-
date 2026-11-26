package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CoffeeMatchingUtils
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.ui.EspressoShotRecord
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ShotCoffeeFilterOption(
    val filterKey: String,
    val label: String,
    val count: Int
)

private fun shotCoffeeGroupKey(shot: EspressoShotRecord): String {
    val origin = shot.coffeeOrigin.trim()
    val cKey = shot.coffeeKey.trim()
    val cName = shot.coffeeName.trim()
    return when {
        origin.isNotBlank() && cKey.isNotBlank() -> "$cKey|origin:${origin.lowercase(Locale.ROOT)}"
        origin.isNotBlank() -> "origin:${origin.lowercase(Locale.ROOT)}"
        cKey.isNotBlank() -> cKey
        else -> cName.lowercase(Locale.ROOT)
    }
}

@Composable
fun ShotHistoryPickerDialog(
    shots: List<EspressoShotRecord>,
    onSelectShot: (EspressoShotRecord) -> Unit,
    onDeleteShot: (EspressoShotRecord) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }
    var selectedCoffeeFilterKey by remember { mutableStateOf<String?>(null) }

    val distinctCoffeeFilters = remember(shots) {
        shots
            .filter { it.coffeeOrigin.isNotBlank() || it.coffeeName.isNotBlank() || it.coffeeKey.isNotBlank() }
            .groupBy { shotCoffeeGroupKey(it) }
            .entries
            .map { (key, group) ->
                val sampleOrigin = group.firstOrNull { it.coffeeOrigin.isNotBlank() }?.coffeeOrigin?.trim().orEmpty()
                val sampleName = group.firstOrNull { it.coffeeName.isNotBlank() }?.coffeeName?.trim().orEmpty()
                val chipLabel = when {
                    sampleOrigin.isNotBlank() && sampleName.isNotBlank() -> "$sampleOrigin · $sampleName"
                    sampleOrigin.isNotBlank() -> sampleOrigin
                    sampleName.isNotBlank() -> sampleName
                    else -> "Coffee"
                }
                ShotCoffeeFilterOption(
                    filterKey = key,
                    label = chipLabel,
                    count = group.size
                )
            }
    }

    val activeFilterKey = selectedCoffeeFilterKey?.takeIf { key ->
        distinctCoffeeFilters.any { it.filterKey == key }
    }
    val visibleShots = remember(shots, activeFilterKey) {
        if (activeFilterKey == null) shots
        else shots.filter { shotCoffeeGroupKey(it) == activeFilterKey }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_shot_history_picker"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Add from Shot History",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        val coffeeCountSuffix = if (distinctCoffeeFilters.size > 1) {
                            " · ${distinctCoffeeFilters.size} coffees"
                        } else ""
                        Text(
                            text = "Saved ${shots.size}/${EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT} shots$coffeeCountSuffix",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    }
                }
                if (shots.isNotEmpty()) {
                    TextButton(
                        onClick = onClearHistory,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_clear_shot_history")
                    ) {
                        Text(
                            text = "Clear history",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeDanger
                        )
                    }
                }
            }
        },
        text = {
            if (shots.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No shots logged yet. Stop the stopwatch and tap \"Log Shot to Session History\".",
                        fontSize = 12.sp,
                        color = CoffeeTextMuted
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (distinctCoffeeFilters.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShotHistoryFilterChip(
                                label = "All (${shots.size})",
                                selected = activeFilterKey == null,
                                onClick = { selectedCoffeeFilterKey = null },
                                testTag = "chip_history_coffee_all"
                            )
                            distinctCoffeeFilters.forEachIndexed { idx, opt ->
                                ShotHistoryFilterChip(
                                    label = "${opt.label} (${opt.count})",
                                    selected = activeFilterKey == opt.filterKey,
                                    onClick = { selectedCoffeeFilterKey = opt.filterKey },
                                    testTag = "chip_history_coffee_$idx"
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(visibleShots, key = { idx, s -> "${s.id}_${s.shotNumber}_$idx" }) { index, shot ->
                            ShotHistoryPickerRow(
                                index = index,
                                shot = shot,
                                formattedTimestamp = timeFormat.format(Date(shot.timestamp)),
                                onSelect = {
                                    onSelectShot(shot)
                                    onDismiss()
                                },
                                onDelete = { onDeleteShot(shot) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_shot_history_picker")
            ) {
                Text("Close", color = CoffeePrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun ShotHistoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) CoffeePrimary else CoffeeSurfaceVariant)
            .border(
                1.dp,
                if (selected) CoffeePrimary else CoffeeBorder,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) CoffeeOnPrimary else CoffeeTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShotHistoryPickerRow(
    index: Int,
    shot: EspressoShotRecord,
    formattedTimestamp: String,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val computedRatio = shot.ratio.ifBlank {
        CoffeeMatchingUtils.formatBrewRatio(
            shot.doseGrams,
            shot.yieldGrams.ifBlank { shot.targetYieldGrams }
        ).orEmpty()
    }
    val summaryParts = buildList {
        if (shot.doseGrams.isNotBlank()) add("${shot.doseGrams}g")
        val targetOut = shot.yieldGrams.ifBlank { shot.targetYieldGrams }
        if (targetOut.isNotBlank()) add("→ ${targetOut}g")
        add(formatStopwatchSecondsDecimal(shot.totalMs))
        if (shot.grindSize.isNotBlank()) add("Grind ${shot.grindSize}")
        if (shot.waterPpm.isNotBlank()) add("${shot.waterPpm} ppm")
        if (computedRatio.isNotBlank()) add(computedRatio)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CoffeeSurfaceVariant)
            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag("shot_history_item_$index"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Shot #${shot.shotNumber}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                Text(
                    text = formattedTimestamp,
                    fontSize = 10.sp,
                    color = CoffeeTextMuted
                )
            }
            if (shot.coffeeOrigin.isNotBlank() || shot.coffeeName.isNotBlank() || shot.grinder.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (shot.coffeeOrigin.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .background(CoffeePrimary.copy(alpha = 0.18f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("shot_history_origin_$index")
                        ) {
                            Text(
                                text = shot.coffeeOrigin,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (shot.coffeeName.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = shot.coffeeName,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (shot.grinder.isNotBlank()) {
                        Text(
                            text = shot.grinder,
                            fontSize = 10.sp,
                            color = CoffeeTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = summaryParts.joinToString(" · "),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = CoffeePrimary
            )
            shot.firstDripMs?.let { preMs ->
                Text(
                    text = "First drip: ${formatStopwatchSecondsDecimal(preMs)}",
                    fontSize = 10.sp,
                    color = CoffeeSuccess
                )
            }
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_history_picker_delete_$index")
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete shot from history",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
