package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted

@Composable
internal fun StopwatchEspressoKpiTargetsRow(
    state: BrewStopwatchState,
    onUpdateDose: (String) -> Unit,
    onToggleDoseLocked: () -> Unit,
    onUpdateYieldGrams: (String) -> Unit,
    onUpdateTargetTimeSec: (String) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onUpdateWaterTemp: (String) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 230.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("row_espresso_kpi_targets"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    DoseWithLockNumberField(
                        value = state.doseGrams,
                        onValueChange = onUpdateDose,
                        isLocked = state.isDoseLocked,
                        onToggleLocked = onToggleDoseLocked,
                        modifier = Modifier.weight(1f)
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoYieldGrams,
                        onValueChange = onUpdateYieldGrams,
                        label = "Target (ml)",
                        placeholder = "36",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_yield"
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoTargetTimeSec,
                        onValueChange = onUpdateTargetTimeSec,
                        label = "Time (s)",
                        placeholder = "28",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_target_time"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    StopwatchCompactNumberField(
                        value = state.espressoGrindSize,
                        onValueChange = onUpdateGrindSize,
                        label = "Grind",
                        placeholder = "2.5",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_grind"
                    )
                    StopwatchCompactNumberField(
                        value = state.waterTemp,
                        onValueChange = onUpdateWaterTemp,
                        label = "Temp (°C)",
                        placeholder = "93",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_temp"
                    )
                }
            }
        } else {
            // All 5 Espresso KPI Targets in ONE single row, with compact dose lock toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("row_espresso_kpi_targets"),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                DoseWithLockNumberField(
                    value = state.doseGrams,
                    onValueChange = onUpdateDose,
                    isLocked = state.isDoseLocked,
                    onToggleLocked = onToggleDoseLocked,
                    modifier = Modifier.weight(1.08f)
                )
                StopwatchCompactNumberField(
                    value = state.espressoYieldGrams,
                    onValueChange = onUpdateYieldGrams,
                    label = "Target (ml)",
                    placeholder = "36",
                    modifier = Modifier.weight(1.04f),
                    fieldTestTag = "input_stopwatch_espresso_yield"
                )
                StopwatchCompactNumberField(
                    value = state.espressoTargetTimeSec,
                    onValueChange = onUpdateTargetTimeSec,
                    label = "Time (s)",
                    placeholder = "28",
                    modifier = Modifier.weight(0.94f),
                    fieldTestTag = "input_stopwatch_espresso_target_time"
                )
                StopwatchCompactNumberField(
                    value = state.espressoGrindSize,
                    onValueChange = onUpdateGrindSize,
                    label = "Grind",
                    placeholder = "2.5",
                    modifier = Modifier.weight(0.92f),
                    fieldTestTag = "input_stopwatch_espresso_grind"
                )
                StopwatchCompactNumberField(
                    value = state.waterTemp,
                    onValueChange = onUpdateWaterTemp,
                    label = "Temp (°C)",
                    placeholder = "93",
                    modifier = Modifier.weight(1.02f),
                    fieldTestTag = "input_stopwatch_espresso_temp"
                )
            }
        }
    }
}

@Composable
private fun DoseWithLockNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    isLocked: Boolean,
    onToggleLocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleLocked)
                .testTag("btn_toggle_dose_lock"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dose (g)",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isLocked) CoffeePrimary else CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = if (isLocked) "Unlock dose" else "Lock dose",
                tint = if (isLocked) CoffeePrimary else CoffeeTextMuted,
                modifier = Modifier.size(11.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .background(CoffeeSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .border(1.dp, if (isLocked) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 4.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            if (value.isEmpty()) {
                Text(
                    text = "18",
                    fontSize = 13.sp,
                    color = CoffeeTextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    color = CoffeeText,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(CoffeePrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_stopwatch_espresso_dose")
            )
        }
    }
}
