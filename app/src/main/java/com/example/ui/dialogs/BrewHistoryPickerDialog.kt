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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindTimeLearner
import com.example.data.repository.BrewShotHistoryRepository
import com.example.ui.BrewShotRecord
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class BrewFilterOption(
    val key: String,
    val label: String,
    val count: Int
)

private fun brewCoffeeGroupKey(brew: BrewShotRecord): String {
    val origin = GrindTimeLearner.normalizeCoffeeToken(brew.coffeeOrigin)
    val variety = GrindTimeLearner.normalizeCoffeeToken(brew.coffeeVariety)
    val process = GrindTimeLearner.normalizeCoffeeToken(brew.coffeeProcess)
    val cName = GrindTimeLearner.normalizeCoffeeToken(brew.coffeeName)
    val cKey = GrindTimeLearner.normalizeCoffeeToken(brew.coffeeKey)
    return if (origin.isNotEmpty() || variety.isNotEmpty() || process.isNotEmpty() || cName.isNotEmpty()) {
        "d:$origin|$variety|$process|$cName"
    } else {
        cKey
    }
}

@Composable
fun BrewHistoryPickerDialog(
    brews: List<BrewShotRecord>,
    onSelectBrew: (BrewShotRecord) -> Unit,
    onDeleteBrew: (BrewShotRecord) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }
    var selectedMethodFilter by remember { mutableStateOf<String?>(null) }
    var selectedCoffeeFilter by remember { mutableStateOf<String?>(null) }
    var showClearWarning by remember { mutableStateOf(false) }

    val methodFilters = remember(brews) {
        brews
            .groupBy { it.brewMethod.trim().ifBlank { "BREW" } }
            .entries
            .map { (method, list) -> BrewFilterOption(method, method, list.size) }
            .sortedByDescending { it.count }
    }

    val coffeeFilters = remember(brews) {
        brews
            .filter {
                it.coffeeOrigin.isNotBlank() || it.coffeeVariety.isNotBlank() ||
                    it.coffeeProcess.isNotBlank() || it.coffeeName.isNotBlank() || it.coffeeKey.isNotBlank()
            }
            .groupBy { brewCoffeeGroupKey(it) }
            .entries
            .map { (key, group) ->
                val sampleOrigin = group.firstOrNull { it.coffeeOrigin.isNotBlank() }?.coffeeOrigin?.trim().orEmpty()
                val sampleVariety = group.firstOrNull { it.coffeeVariety.isNotBlank() }?.coffeeVariety?.trim().orEmpty()
                val sampleProcess = group.firstOrNull { it.coffeeProcess.isNotBlank() }?.coffeeProcess?.trim().orEmpty()
                val sampleName = group.firstOrNull { it.coffeeName.isNotBlank() }?.coffeeName?.trim().orEmpty()
                val label = listOf(sampleOrigin, sampleVariety, sampleProcess, sampleName)
                    .filter { it.isNotBlank() }
                    .distinctBy { GrindTimeLearner.normalizeCoffeeToken(it) }
                    .joinToString(" · ")
                    .ifBlank { "Coffee" }
                BrewFilterOption(key, label, group.size)
            }
    }

    val activeMethod = selectedMethodFilter?.takeIf { m -> methodFilters.any { it.key == m } }
    val activeCoffee = selectedCoffeeFilter?.takeIf { c -> coffeeFilters.any { it.key == c } }
    val visibleBrews = remember(brews, activeMethod, activeCoffee) {
        brews.filter { brew ->
            val methodOk = activeMethod == null || brew.brewMethod.trim().ifBlank { "BREW" } == activeMethod
            val coffeeOk = activeCoffee == null || brewCoffeeGroupKey(brew) == activeCoffee
            methodOk && coffeeOk
        }
    }

    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_brew_history_picker"),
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
                            text = "Add from Brew History",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        val coffeeSuffix = if (coffeeFilters.size > 1) " · ${coffeeFilters.size} coffees" else ""
                        Text(
                            text = "Saved ${brews.size} brews (${BrewShotHistoryRepository.MAX_BREW_HISTORY_COUNT} max)$coffeeSuffix",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    }
                }
                if (brews.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearWarning = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_clear_brew_history")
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
            if (brews.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No brews logged yet. Stop the stopwatch and tap \"Log Brew to History\".",
                        fontSize = 12.sp,
                        color = CoffeeTextMuted
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (methodFilters.size > 1 || coffeeFilters.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShotHistoryFilterChip(
                                label = "All (${brews.size})",
                                selected = activeMethod == null && activeCoffee == null,
                                onClick = {
                                    selectedMethodFilter = null
                                    selectedCoffeeFilter = null
                                },
                                testTag = "chip_brew_history_all"
                            )
                            if (methodFilters.size > 1) {
                                methodFilters.forEachIndexed { idx, opt ->
                                    ShotHistoryFilterChip(
                                        label = "${opt.label} (${opt.count})",
                                        selected = activeMethod == opt.key,
                                        onClick = {
                                            selectedMethodFilter = if (activeMethod == opt.key) null else opt.key
                                        },
                                        testTag = "chip_brew_history_method_$idx"
                                    )
                                }
                            }
                            if (coffeeFilters.size > 1) {
                                coffeeFilters.forEachIndexed { idx, opt ->
                                    ShotHistoryFilterChip(
                                        label = "${opt.label} (${opt.count})",
                                        selected = activeCoffee == opt.key,
                                        onClick = {
                                            selectedCoffeeFilter = if (activeCoffee == opt.key) null else opt.key
                                        },
                                        testTag = "chip_brew_history_coffee_$idx"
                                    )
                                }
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
                        itemsIndexed(visibleBrews, key = { idx, b -> "${b.id}_${b.brewNumber}_$idx" }) { index, brew ->
                            BrewShotSummaryCard(
                                brew = brew,
                                formattedTimestamp = timeFormat.format(Date(brew.timestamp)),
                                cardTestTag = "brew_history_item_$index",
                                deleteButtonTestTag = "btn_brew_history_delete_$index",
                                nameTag = "brew_history_name_$index",
                                originTag = "brew_history_origin_$index",
                                metaTag = "brew_history_meta_$index",
                                paramsTag = "brew_history_params_$index",
                                grinderTag = "brew_history_grinder_$index",
                                onCardClick = {
                                    onSelectBrew(brew)
                                    onDismiss()
                                },
                                onDelete = { onDeleteBrew(brew) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_brew_history_picker")
            ) {
                Text("Close", color = CoffeePrimary, fontWeight = FontWeight.Bold)
            }
        }
    )

    if (showClearWarning) {
        ConfirmClearBrewHistoryDialog(
            onConfirm = {
                showClearWarning = false
                onClearHistory()
            },
            onDismiss = { showClearWarning = false }
        )
    }
}

@Composable
private fun ConfirmClearBrewHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_confirm_clear_brew_history"),
        title = {
            Text(
                text = "Clear Brew History?",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Text(
                text = "Clears all saved pour-over and filter brew history. Espresso shot history and grinder calibration will not be affected.",
                fontSize = 13.sp,
                color = CoffeeTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_clear_brew_history")
            ) {
                Text("Clear history", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_cancel_clear_brew_history")
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}
