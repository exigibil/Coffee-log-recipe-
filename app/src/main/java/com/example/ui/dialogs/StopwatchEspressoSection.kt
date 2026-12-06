package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.UserGrinderEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.BrewStopwatchState
import com.example.ui.EspressoShotRecord
import com.example.ui.components.CompactInputBox
import com.example.ui.evaluateEspressoDialIn
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.util.Locale

@Composable
internal fun StopwatchEspressoSection(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes> = emptyList(),
    learnedProfile: LearnedGrinderProfile? = null,
    activeGrinderSpec: UserGrinderEntity? = null,
    onUpdateEspressoOrigin: (String) -> Unit = {},
    onUpdateEspressoVariety: (String) -> Unit = {},
    onUpdateEspressoProcess: (String) -> Unit = {},
    onUpdateEspressoCoffeeName: (String) -> Unit = {},
    onPickCoffeeForShot: (CoffeeEntity?) -> Unit = {},
    onUpdateDose: (String) -> Unit,
    onToggleDoseLocked: () -> Unit = {},
    onUpdateYieldGrams: (String) -> Unit,
    onUpdateTargetTimeSec: (String) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onUpdateActualYieldGrams: (String) -> Unit,
    onUpdateWaterTemp: (String) -> Unit = {},
    onRecordEspressoShot: () -> Unit,
    onResetEspressoShots: () -> Unit,
    onDeleteEspressoShot: (Long, Int) -> Unit,
    onEditEspressoShot: (EspressoShotRecord) -> Unit = {},
    onApplySuggestedGrind: (Double) -> Unit = {},
    onExportShotSession: () -> Unit = {},
    onShareShotSession: () -> Unit = {}
) {
    var coffeeInfoExpanded by remember { mutableStateOf(false) }
    var showPickCoffeeDialog by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                val doseVal = state.doseGrams.trim().replace(',', '.').toDoubleOrNull()
                val targetYieldVal = state.espressoYieldGrams.trim().replace(',', '.').toDoubleOrNull()
                val actualYieldVal = if (state.elapsedMs > 0L) {
                    state.espressoActualYieldGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: targetYieldVal
                } else {
                    targetYieldVal
                }
                val secs = state.elapsedMs / 1000.0
                val ratioStr = CoffeeMatchingUtils.formatBrewRatio(doseVal, actualYieldVal)
                val flowRateStr = if (actualYieldVal != null && actualYieldVal > 0 && secs >= 1.0) {
                    "${String.format(Locale.US, "%.1f", actualYieldVal / secs)} ml/s"
                } else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ESPRESSO KPI TARGETS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        letterSpacing = 0.7.sp
                    )
                    if (ratioStr != null || flowRateStr != null) {
                        Text(
                            text = listOfNotNull(ratioStr, flowRateStr).joinToString(" · "),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeSuccess,
                            modifier = Modifier.testTag("text_espresso_kpi_ratio")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                CompactStopwatchCoffeeInfoBlock(
                    origin = state.espressoOrigin,
                    variety = state.espressoVariety,
                    process = state.espressoProcess,
                    coffeeName = state.activeCoffeeName,
                    expanded = coffeeInfoExpanded,
                    onToggleExpanded = { coffeeInfoExpanded = !coffeeInfoExpanded },
                    onOriginChange = onUpdateEspressoOrigin,
                    onVarietyChange = onUpdateEspressoVariety,
                    onProcessChange = onUpdateEspressoProcess,
                    onCoffeeNameChange = onUpdateEspressoCoffeeName,
                    onOpenPickCoffee = { showPickCoffeeDialog = true }
                )

                Spacer(modifier = Modifier.height(8.dp))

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

                if (doseVal != null && targetYieldVal != null && doseVal > 0.0 && targetYieldVal > 0.0 && targetYieldVal < doseVal) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Warning: Target yield (${state.espressoYieldGrams.trim()}ml) is lower than dose (${state.doseGrams.trim()}g)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeWarning,
                        modifier = Modifier.testTag("text_espresso_target_warning")
                    )
                }

                GrindWheelAndStepStatusRow(
                    grindInput = state.espressoGrindSize,
                    learnedProfile = learnedProfile,
                    activeGrinderSpec = activeGrinderSpec,
                    onSnapGrind = onUpdateGrindSize
                )

                if (state.elapsedMs > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StopwatchNumberField(
                        value = state.espressoActualYieldGrams,
                        onValueChange = onUpdateActualYieldGrams,
                        label = "Actual Yield Obtained (ml) — complete after stopping",
                        placeholder = state.espressoYieldGrams.ifBlank { "36" },
                        modifier = Modifier.fillMaxWidth(),
                        fieldTestTag = "input_stopwatch_espresso_actual_yield"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onRecordEspressoShot,
                    enabled = state.elapsedMs > 0L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("btn_stopwatch_save_shot"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Log Shot to Session History",
                        color = CoffeeText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                StopwatchSessionShotLogSection(
                    shots = state.espressoShots,
                    onResetEspressoShots = onResetEspressoShots,
                    onDeleteEspressoShot = onDeleteEspressoShot,
                    onEditEspressoShot = onEditEspressoShot,
                    onExportShotSession = onExportShotSession,
                    onShareShotSession = onShareShotSession
                )
            }
        }

        val evaluation = evaluateEspressoDialIn(state, learnedProfile, activeGrinderSpec)
        if (evaluation != null) {
            StopwatchEspressoAdviceCard(
                evaluation = evaluation,
                onApplySuggestedGrind = onApplySuggestedGrind
            )
        }
    }

    if (showPickCoffeeDialog) {
        PickCoffeeForShotDialog(
            coffees = allCoffees,
            onSelectCoffee = { coffee -> onPickCoffeeForShot(coffee) },
            onClearCoffee = { onPickCoffeeForShot(null) },
            onDismiss = { showPickCoffeeDialog = false }
        )
    }
}

@Composable
private fun GrindWheelAndStepStatusRow(
    grindInput: String,
    learnedProfile: LearnedGrinderProfile?,
    activeGrinderSpec: UserGrinderEntity?,
    onSnapGrind: (String) -> Unit
) {
    val entered = GrindTimeLearner.parseNumber(grindInput) ?: return
    val step = activeGrinderSpec?.stepSize?.takeIf { it > 0.0 }
        ?: learnedProfile?.grindStep?.takeIf { it > 0.0 }
        ?: UserGrinderEntity.DEFAULT_STEP_SIZE
    val minGrind = activeGrinderSpec?.effectiveMinGrind ?: learnedProfile?.effectiveMinGrind ?: UserGrinderEntity.DEFAULT_MIN_GRIND
    val maxGrind = activeGrinderSpec?.maxGrind ?: learnedProfile?.maxGrind ?: UserGrinderEntity.DEFAULT_MAX_GRIND
    val zeroPointOffset = activeGrinderSpec?.effectiveZeroPointOffset
        ?: learnedProfile?.effectiveZeroPointOffset
        ?: 0.0
    val numbersPerTurn = activeGrinderSpec?.totalWheelSteps
        ?: learnedProfile?.numbersPerTurn
        ?: UserGrinderEntity.DEFAULT_WHEEL_STEPS

    val wheelReading = GrindTimeLearner.formatWheelReading(entered, numbersPerTurn, zeroPointOffset)
    val isValidStep = GrindTimeLearner.isValidGrindInput(entered, step, minGrind, maxGrind)
    val isHalfStep = GrindTimeLearner.isHalfClickGrindInput(entered, step, minGrind, maxGrind)

    if (wheelReading != null) {
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = wheelReading,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeePrimary,
            modifier = Modifier.testTag("text_stopwatch_grind_wheel_reading")
        )
    }

    if (isHalfStep) {
        Spacer(modifier = Modifier.height(3.dp))
        val stepText = GrindTimeLearner.formatCompactDecimal(step, 3)
        Text(
            text = "Half-click position (step $stepText)",
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeeTextSecondary,
            modifier = Modifier.testTag("text_espresso_grind_half_step")
        )
    } else if (!isValidStep) {
        val nearest = GrindTimeLearner.nearestValidGrind(entered, step, minGrind, maxGrind)
        val nearestText = GrindTimeLearner.formatCompactDecimal(nearest, 3)
        val stepText = GrindTimeLearner.formatCompactDecimal(step, 3)
        val outOfRange = entered < minGrind - 1e-4 || entered > maxGrind + 1e-4
        val warningMsg = if (outOfRange) {
            val minT = GrindTimeLearner.formatCompactDecimal(minGrind, 2)
            val maxT = GrindTimeLearner.formatCompactDecimal(maxGrind, 2)
            if (zeroPointOffset > 0.0 && entered < minGrind - 1e-4) {
                "Below burr touch $minT (nearest: $nearestText)"
            } else {
                "Outside range $minT–$maxT (nearest: $nearestText)"
            }
        } else {
            "Off $stepText step grid (nearest: $nearestText)"
        }
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = warningMsg,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeWarning,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_espresso_grind_step_warning")
            )
            Text(
                text = "Snap to $nearestText",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary,
                modifier = Modifier
                    .clickable { onSnapGrind(nearestText) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("btn_snap_espresso_grind")
            )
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
