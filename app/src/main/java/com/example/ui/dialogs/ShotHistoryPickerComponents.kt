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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CoffeeMatchingUtils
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

@Composable
internal fun ConfirmClearShotHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_confirm_clear_shot_history"),
        title = {
            Text(
                text = "Clear Shot History?",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Text(
                text = "Clearing history also clears the learned grinder calibration for all grinders. Continue?",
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
                    .testTag("btn_confirm_clear_shot_history")
            ) {
                Text("Clear history", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_cancel_clear_shot_history")
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
internal fun ShotHistoryFilterChip(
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
internal fun ShotHistoryPickerRow(
    index: Int,
    shot: EspressoShotRecord,
    formattedTimestamp: String,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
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
                if (shot.excludedFromLearning) {
                    Box(
                        modifier = Modifier
                            .background(CoffeeBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Excluded",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeTextMuted
                        )
                    }
                }
            }
            val varietyAndProcess = listOf(shot.coffeeVariety.trim(), shot.coffeeProcess.trim())
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (shot.coffeeOrigin.isNotBlank() || varietyAndProcess.isNotBlank() || shot.coffeeName.isNotBlank() || shot.grinder.isNotBlank()) {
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
                    if (varietyAndProcess.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .background(CoffeePrimary.copy(alpha = 0.10f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = varietyAndProcess,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (shot.coffeeName.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(5.dp))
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
            onClick = onEdit,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_history_picker_edit_$index")
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit shot",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(16.dp)
            )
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
