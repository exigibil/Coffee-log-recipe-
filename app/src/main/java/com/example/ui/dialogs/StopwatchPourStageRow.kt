package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PreparedPourStage
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning

private val WAIT_SECOND_PRESETS = listOf(0, 5, 10, 15, 20, 30, 45, 60)

@Composable
private fun PourStageSnapDropdown(
    stepNumber: Int,
    snapCount: Int,
    onSelectSnapCount: (Int) -> Unit
) {
    var expanded by remember(stepNumber) { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(CoffeeSurface)
                .border(
                    1.dp,
                    if (snapCount > 0) CoffeePrimary else CoffeeBorder,
                    RoundedCornerShape(6.dp)
                )
                .clickable { expanded = true }
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .testTag("dropdown_pour_snap_$stepNumber"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Snap",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1
            )
            Text(
                text = "$snapCount",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (snapCount > 0) CoffeePrimary else CoffeeText,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select Snap count for stage $stepNumber",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CoffeeSurfaceVariant)
        ) {
            (0..6).forEach { count ->
                val isSelected = snapCount == count
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "$count",
                            color = if (isSelected) CoffeePrimary else CoffeeText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectSnapCount(count)
                    },
                    modifier = Modifier.testTag("option_pour_snap_${stepNumber}_$count")
                )
            }
        }
    }
}

@Composable
private fun PourStageWaitDropdown(
    stepNumber: Int,
    nextStageLabel: String,
    waitSec: Int,
    isWaitingActive: Boolean = false,
    waitRemainingMs: Long = 0L,
    onSelectWaitSec: (Int) -> Unit,
    onOpenCustomWait: () -> Unit
) {
    var expanded by remember(stepNumber) { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isWaitingActive) CoffeeWarning.copy(alpha = 0.16f) else CoffeeSurface)
                .border(
                    1.dp,
                    when {
                        isWaitingActive -> CoffeeWarning
                        waitSec > 0 -> CoffeePrimary
                        else -> CoffeeBorder
                    },
                    RoundedCornerShape(6.dp)
                )
                .clickable { expanded = true }
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .testTag("dropdown_pour_wait_$stepNumber"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Timer,
                contentDescription = null,
                tint = when {
                    isWaitingActive -> CoffeeWarning
                    waitSec > 0 -> CoffeePrimary
                    else -> CoffeeTextMuted
                },
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "Wait→$nextStageLabel",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isWaitingActive) CoffeeWarning else CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isWaitingActive) {
                    val remSec = ((waitRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                    "${remSec}s/${waitSec}s"
                } else {
                    "${waitSec}s"
                },
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    isWaitingActive -> CoffeeWarning
                    waitSec > 0 -> CoffeePrimary
                    else -> CoffeeText
                },
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select wait seconds after pour $stepNumber",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CoffeeSurfaceVariant)
        ) {
            WAIT_SECOND_PRESETS.forEach { sec ->
                val isSelected = waitSec == sec
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (sec == 0) "0s (No wait)" else "${sec}s",
                            color = if (isSelected) CoffeePrimary else CoffeeText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectWaitSec(sec)
                    },
                    modifier = Modifier.testTag("option_pour_wait_${stepNumber}_$sec")
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Custom seconds…",
                        color = CoffeePrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    expanded = false
                    onOpenCustomWait()
                },
                modifier = Modifier.testTag("option_pour_wait_${stepNumber}_custom")
            )
        }
    }
}

@Composable
internal fun PreparedPourStageRow(
    stage: PreparedPourStage,
    isActive: Boolean,
    isWaitingAfter: Boolean = false,
    waitRemainingMs: Long = 0L,
    showSnapSelector: Boolean,
    nextStageLabel: String? = null,
    onSelectStage: () -> Unit,
    onUpdateSnapCount: (Int) -> Unit,
    onUpdateWaitSec: (Int) -> Unit,
    onOpenCustomWait: () -> Unit,
    onUpdateWaterMl: (String) -> Unit,
    onResetStage: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isWaitingAfter -> CoffeeWarning.copy(alpha = 0.14f)
                    isActive -> CoffeePrimary.copy(alpha = 0.14f)
                    stage.isCompleted -> CoffeeSuccess.copy(alpha = 0.10f)
                    else -> CoffeeSurfaceVariant
                }
            )
            .border(
                1.dp,
                when {
                    isWaitingAfter -> CoffeeWarning
                    isActive -> CoffeePrimary
                    stage.isCompleted -> CoffeeSuccess.copy(alpha = 0.5f)
                    else -> CoffeeBorder
                },
                RoundedCornerShape(8.dp)
            )
            .clickable { onSelectStage() }
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("prepared_pour_row_${stage.stepNumber}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "#${stage.stepNumber} ${stage.label}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = formatStopwatchWholeSeconds(stage.elapsedMs),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) CoffeePrimary else CoffeeTextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("text_pour_time_${stage.stepNumber}")
                )
                if (isWaitingAfter) {
                    Text(
                        text = "WAIT",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeWarning,
                        maxLines = 1,
                        softWrap = false
                    )
                } else if (isActive) {
                    Text(
                        text = "ACTIVE",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                } else if (stage.isCompleted) {
                    Text(
                        text = "DONE",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeSuccess,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier
                    .width(68.dp)
                    .heightIn(min = 28.dp)
                    .background(CoffeeSurface, RoundedCornerShape(6.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                BasicTextField(
                    value = stage.targetWaterMl,
                    onValueChange = onUpdateWaterMl,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText, fontWeight = FontWeight.SemiBold),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    cursorBrush = SolidColor(CoffeePrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_pour_ml_${stage.stepNumber}")
                )
                Text("ml", fontSize = 9.5.sp, color = CoffeeTextMuted, maxLines = 1)
            }

            if (stage.isCompleted || stage.elapsedMs > 0L || stage.waitElapsedMs > 0L) {
                IconButton(
                    onClick = onResetStage,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Clear stage ${stage.stepNumber} time",
                        tint = CoffeeTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        if (showSnapSelector || nextStageLabel != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showSnapSelector) {
                    PourStageSnapDropdown(
                        stepNumber = stage.stepNumber,
                        snapCount = stage.snapCount,
                        onSelectSnapCount = onUpdateSnapCount
                    )
                }
                if (nextStageLabel != null) {
                    PourStageWaitDropdown(
                        stepNumber = stage.stepNumber,
                        nextStageLabel = nextStageLabel,
                        waitSec = stage.waitSec,
                        isWaitingActive = isWaitingAfter,
                        waitRemainingMs = waitRemainingMs,
                        onSelectWaitSec = onUpdateWaitSec,
                        onOpenCustomWait = onOpenCustomWait
                    )
                }
            }
        }
    }
}
