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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.EspressoShotRecord
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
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

@Composable
fun ShotHistoryPickerDialog(
    shots: List<EspressoShotRecord>,
    onSelectShot: (EspressoShotRecord) -> Unit,
    onDeleteShot: (EspressoShotRecord) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add from Shot History",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText
                    )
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(shots, key = { idx, s -> "${s.id}_${s.shotNumber}_$idx" }) { index, shot ->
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
