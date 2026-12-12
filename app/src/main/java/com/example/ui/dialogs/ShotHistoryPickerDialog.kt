package com.example.ui.dialogs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.ui.EspressoShotRecord
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ShotCoffeeFilterOption(
    val filterKey: String,
    val label: String,
    val count: Int
)

private fun shotCoffeeGroupKey(shot: EspressoShotRecord): String {
    val origin = com.example.data.espresso.GrindTimeLearner.normalizeCoffeeToken(shot.coffeeOrigin)
    val variety = com.example.data.espresso.GrindTimeLearner.normalizeCoffeeToken(shot.coffeeVariety)
    val process = com.example.data.espresso.GrindTimeLearner.normalizeCoffeeToken(shot.coffeeProcess)
    val cName = com.example.data.espresso.GrindTimeLearner.normalizeCoffeeToken(shot.coffeeName)
    val cKey = com.example.data.espresso.GrindTimeLearner.normalizeCoffeeToken(shot.coffeeKey)
    return if (origin.isNotEmpty() || variety.isNotEmpty() || process.isNotEmpty() || cName.isNotEmpty()) {
        "d:$origin|$variety|$process|$cName"
    } else {
        cKey
    }
}

@Composable
fun ShotHistoryPickerDialog(
    shots: List<EspressoShotRecord>,
    onSelectShot: (EspressoShotRecord) -> Unit,
    onDeleteShot: (EspressoShotRecord) -> Unit,
    onEditShot: (EspressoShotRecord) -> Unit = {},
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }
    var selectedCoffeeFilterKey by remember { mutableStateOf<String?>(null) }
    var showClearWarning by remember { mutableStateOf(false) }

    val distinctCoffeeFilters = remember(shots) {
        shots
            .filter {
                it.coffeeOrigin.isNotBlank() ||
                    it.coffeeVariety.isNotBlank() ||
                    it.coffeeProcess.isNotBlank() ||
                    it.coffeeName.isNotBlank() ||
                    it.coffeeKey.isNotBlank()
            }
            .groupBy { shotCoffeeGroupKey(it) }
            .entries
            .map { (key, group) ->
                val sampleOrigin = group.firstOrNull { it.coffeeOrigin.isNotBlank() }?.coffeeOrigin?.trim().orEmpty()
                val sampleVariety = group.firstOrNull { it.coffeeVariety.isNotBlank() }?.coffeeVariety?.trim().orEmpty()
                val sampleProcess = group.firstOrNull { it.coffeeProcess.isNotBlank() }?.coffeeProcess?.trim().orEmpty()
                val sampleName = group.firstOrNull { it.coffeeName.isNotBlank() }?.coffeeName?.trim().orEmpty()
                val chipLabel = listOf(sampleOrigin, sampleVariety, sampleProcess, sampleName)
                    .filter { it.isNotBlank() }
                    .distinctBy { com.example.data.espresso.GrindTimeLearner.normalizeCoffeeToken(it) }
                    .joinToString(" · ")
                    .ifBlank { "Coffee" }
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

    CoffeeAlertDialog(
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
                            text = "Saved ${shots.size} shots (${EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT}/grinder)$coffeeCountSuffix",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    }
                }
                if (shots.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearWarning = true },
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
                            .weight(1f, fill = false)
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
                                onEdit = { onEditShot(shot) },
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

    if (showClearWarning) {
        ConfirmClearShotHistoryDialog(
            onConfirm = {
                showClearWarning = false
                onClearHistory()
            },
            onDismiss = { showClearWarning = false }
        )
    }
}
