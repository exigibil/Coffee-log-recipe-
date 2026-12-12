package com.example.ui.dialogs

import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.data.espresso.LearnerShot
import com.example.ui.BrewStopwatchState
import com.example.ui.StopwatchBrewType
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.coffeeTextFieldColors
import com.example.ui.evaluateEspressoDialIn
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import java.util.Locale

@Composable
internal fun StopwatchCompactNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null,
    keyboardType: KeyboardType = KeyboardType.Decimal
) {
    CompactLabeledField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        modifier = modifier,
        fieldTestTag = fieldTestTag,
        containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
        labelFontSize = 9.sp,
        minHeight = 40.dp,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        placeholderFontSize = 13.sp,
        horizontalPadding = 4.dp,
        verticalPadding = 9.dp,
        textAlign = TextAlign.Center,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType)
    )
}

@Composable
internal fun KeepStopwatchScreenOnEffect(
    isRunning: Boolean,
    dialogView: View,
    dialogWindow: Window?,
    activityWindow: Window?
) {
    DisposableEffect(isRunning, dialogView, dialogWindow, activityWindow) {
        dialogView.keepScreenOn = isRunning
        if (isRunning) {
            dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            dialogView.keepScreenOn = false
            dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
internal fun StopwatchNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = placeholder,
                    fontSize = 12.sp,
                    color = CoffeeTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            textStyle = TextStyle(
                fontSize = 13.sp,
                color = CoffeeText,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = coffeeTextFieldColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
        )
    }
}

fun formatStopwatchTenths(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalTenths = safe / 100L
    val tenths = (totalTenths % 10L).toInt()
    val totalSec = totalTenths / 10L
    val secs = (totalSec % 60L).toInt()
    val mins = (totalSec / 60L).toInt()
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

fun formatStopwatchWholeSeconds(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = (safe / 1000L).toInt()
    val secs = totalSec % 60
    val mins = totalSec / 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun formatStopwatchSecondsDecimal(ms: Long): String {
    val secs = ms.coerceAtLeast(0L) / 1000.0
    return String.format(Locale.US, "%.1fs", secs)
}

fun buildStopwatchSummaryText(
    state: BrewStopwatchState,
    learnedProfile: LearnedGrinderProfile? = null
): String {
    val totalSec = ((state.elapsedMs + 500L) / 1000L).toInt()
    return if (!state.brewType.isEspresso) {
        val header = buildString {
            append("${state.brewType.displayName} Brew — ${formatStopwatchWholeSeconds(state.elapsedMs)} (${totalSec}s)")
            if (state.doseGrams.isNotBlank() || state.targetWaterSumMl > 0) {
                append(" · ${state.doseGrams.ifBlank { "?" }}g : ${state.targetWaterSumMl}ml")
            }
            state.brewGrindSize.trim().takeIf { it.isNotBlank() }?.let { append(" · Grind $it") }
        }
        val ppmLine = state.waterPpm.trim().takeIf { it.isNotBlank() }?.let { listOf("Water: $it ppm") } ?: emptyList()
        val stageLines = state.preparedPours.flatMapIndexed { idx, stage ->
            val snapTag = if (state.brewType == StopwatchBrewType.SNAP && stage.snapCount > 0) {
                " · Snap ${stage.snapCount}"
            } else ""
            val mainLine = "- #${stage.stepNumber} ${stage.label}: ${formatStopwatchWholeSeconds(stage.elapsedMs)} · ${stage.targetWaterMl.ifBlank { "0" }}ml$snapTag"
            val nextStage = state.preparedPours.getOrNull(idx + 1)
            if (nextStage != null && stage.waitSec > 0) {
                listOf(mainLine, "  ↳ Wait ${stage.waitSec}s before ${nextStage.label}")
            } else {
                listOf(mainLine)
            }
        }
        (listOf(header) + ppmLine + stageLines).joinToString("\n")
    } else {
        val pre = state.espressoFirstDripMs?.let { " · Pre-infusion ${formatStopwatchSecondsDecimal(it)}" } ?: ""
        val yieldOut = state.espressoActualYieldGrams.trim().ifBlank { state.espressoYieldGrams.trim() }
        val qty = if (state.doseGrams.isNotBlank() || yieldOut.isNotBlank()) {
            " · ${state.doseGrams.ifBlank { "?" }}g → ${yieldOut.ifBlank { "?" }}g"
        } else ""
        val grind = state.espressoGrindSize.trim().takeIf { it.isNotBlank() }?.let { " · Grind $it" } ?: ""
        val header = "Espresso Extraction — ${formatStopwatchSecondsDecimal(state.elapsedMs)} (${totalSec}s)$pre$qty$grind"
        val ppmLine = state.waterPpm.trim().takeIf { it.isNotBlank() }?.let { listOf("Water: $it ppm") } ?: emptyList()

        val lastShot = state.espressoShots.maxWithOrNull(
            compareBy<com.example.ui.EspressoShotRecord>({ it.timestamp }, { it.shotNumber })
        )
        val effectiveProfile = if (state.espressoShots.size >= 2) {
            val orderedShots = state.espressoShots.sortedBy { it.shotNumber }
            val learnerShots = orderedShots.map { s ->
                LearnerShot(
                    grindSetting = GrindTimeLearner.parseNumber(s.grindSize),
                    timeSec = s.totalMs / 1000.0,
                    doseGrams = GrindTimeLearner.parseNumber(s.doseGrams),
                    yieldGrams = GrindTimeLearner.parseNumber(s.yieldGrams.ifBlank { s.targetYieldGrams }),
                    targetTimeSec = GrindTimeLearner.parseNumber(s.targetTimeSec),
                    timestamp = s.timestamp,
                    coffeeKey = s.coffeeKey,
                    coffeeOrigin = s.coffeeOrigin,
                    grinder = s.grinder,
                    excludedFromLearning = s.excludedFromLearning
                )
            }
            val refGrinder = lastShot?.grinder?.ifBlank { state.activeGrinder } ?: state.activeGrinder
            val refCoffeeKey = lastShot?.coffeeKey?.ifBlank { state.activeCoffeeKey } ?: state.activeCoffeeKey
            val est = GrindTimeLearner.computeSessionSlope(
                rawShots = learnerShots,
                defaultGrinder = refGrinder,
                targetCoffeeKey = refCoffeeKey,
                targetGrinder = refGrinder
            )
            est?.let {
                LearnedGrinderProfile(
                    grinderKey = GrindTimeLearner.resolveGrinderKey(refGrinder, ""),
                    grinderName = GrindTimeLearner.resolveGrinderName(refGrinder, ""),
                    secondsPerGrindUnit = it.slopeSecondsPerUnit,
                    sampleCount = it.sampleCount,
                    lastUpdated = System.currentTimeMillis(),
                    grindStep = learnedProfile?.grindStep?.takeIf { it > 0.0 } ?: it.observedGrindStep,
                    minGrind = learnedProfile?.minGrind ?: 0.0,
                    maxGrind = learnedProfile?.maxGrind
                )
            }
        } else null

        val eval = evaluateEspressoDialIn(state, effectiveProfile)
        val evalLines = eval?.let { listOf("KPI: ${it.verdictTitle}") + it.suggestions.map { s -> "* $s" } } ?: emptyList()

        val copySuggestionLine = if (lastShot != null && effectiveProfile?.secondsPerGrindUnit != null) {
            val lg = GrindTimeLearner.parseNumber(lastShot.grindSize)
            val lt = GrindTimeLearner.parseNumber(lastShot.targetTimeSec)
            val lDose = GrindTimeLearner.parseNumber(lastShot.doseGrams)
            val lActualYield = GrindTimeLearner.parseNumber(lastShot.yieldGrams)
            val lTargetYield = GrindTimeLearner.parseNumber(lastShot.targetYieldGrams) ?: lActualYield
            val validTarget = lDose == null || lTargetYield == null || lTargetYield >= lDose
            if (validTarget && lg != null && lt != null) {
                GrindTimeLearner.suggestGrindAdjustment(
                    measuredTimeSec = lastShot.totalMs / 1000.0,
                    targetTimeSec = lt,
                    currentGrind = lg,
                    profile = effectiveProfile,
                    toleranceSec = 0.0,
                    actualYieldGrams = lActualYield,
                    targetYieldGrams = lTargetYield,
                    doseGrams = lDose
                )?.let { listOf(it.copyLogText) } ?: emptyList()
            } else emptyList()
        } else emptyList()

        val shots = state.espressoShots.map { sh ->
            val sp = sh.firstDripMs?.let { " · Pre-infusion ${formatStopwatchSecondsDecimal(it)}" } ?: ""
            "- Shot #${sh.shotNumber}: ${formatStopwatchSecondsDecimal(sh.totalMs)}$sp"
        }
        (listOf(header) + ppmLine + evalLines + copySuggestionLine + shots).joinToString("\n")
    }
}

internal fun validateBrewTempAndPpm(waterTempInput: String, waterPpmInput: String): String? {
    val (_, tempErr) = com.example.util.TempUnitHelper.parseValidatedBrewTempToCelsiusStorage(
        waterTempInput,
        com.example.util.TempDisplayUnit.CELSIUS
    )
    if (tempErr != null) return tempErr
    val rawPpm = waterPpmInput.trim()
    if (rawPpm.isNotEmpty()) {
        val numeric = rawPpm.replace(',', '.').toDoubleOrNull()
        if (numeric == null || !numeric.isFinite() ||
            numeric < com.example.util.WaterPpmGuide.MIN_PPM ||
            numeric > com.example.util.WaterPpmGuide.MAX_PPM
        ) {
            return "Water TDS must be between 0 and 1000 ppm"
        }
    }
    return null
}
