package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.espresso.LearnerShot
import com.example.ui.BrewStopwatchState
import com.example.ui.EspressoShotRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun buildEspressoShotSessionExportText(
    shots: List<EspressoShotRecord>,
    sessionWaterPpm: String = "",
    preferredGrinder: String = "",
    preferredMachine: String = "",
    nowMs: Long = System.currentTimeMillis(),
    learnedProfile: LearnedGrinderProfile? = null
): String {
    if (shots.isEmpty()) {
        return "Espresso Shot Session Log\nNo shots logged in the current session."
    }

    val exportDateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val shotClockFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    val ordered = shots.sortedBy { it.shotNumber }

    val sb = StringBuilder()
    sb.appendLine("Espresso Shot Session Log")
    sb.appendLine("Shots: ${ordered.size} · Exported: ${exportDateFmt.format(Date(nowMs))}")

    val equipmentParts = listOfNotNull(
        preferredGrinder.trim().takeIf { it.isNotBlank() }?.let { "Grinder: $it" },
        preferredMachine.trim().takeIf { it.isNotBlank() }?.let { "Machine: $it" }
    )
    if (equipmentParts.isNotEmpty()) {
        sb.appendLine(equipmentParts.joinToString(" · "))
    }

    val effectivePpm = sessionWaterPpm.trim().ifBlank {
        ordered.firstOrNull { it.waterPpm.isNotBlank() }?.waterPpm.orEmpty().trim()
    }
    if (effectivePpm.isNotBlank()) {
        sb.appendLine("Water TDS: $effectivePpm ppm")
    }

    val avgTimeSec = ordered.map { it.totalMs / 1000.0 }.average()
    val preInfusionList = ordered.mapNotNull { it.firstDripMs?.let { d -> d / 1000.0 } }
    val yieldList = ordered.mapNotNull { it.yieldGrams.trim().replace(',', '.').toDoubleOrNull() }
    val summaryParts = mutableListOf(String.format(Locale.US, "Avg Time: %.1fs", avgTimeSec))
    if (preInfusionList.isNotEmpty()) {
        summaryParts.add(String.format(Locale.US, "Avg Pre-infusion: %.1fs", preInfusionList.average()))
    }
    if (yieldList.isNotEmpty()) {
        summaryParts.add(String.format(Locale.US, "Avg Yield: %.1fml", yieldList.average()))
    }
    sb.appendLine("Session Summary: ${summaryParts.joinToString(" · ")}")
    sb.appendLine()
    sb.appendLine("Logged Shots:")

    ordered.forEach { shot ->
        val totalSec = shot.totalMs.coerceAtLeast(0L) / 1000.0
        val lineParts = mutableListOf<String>()
        val idLabel = listOf(shot.coffeeOrigin.trim(), shot.coffeeName.trim())
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")
        val coffeeTag = if (idLabel.isNotBlank()) " [$idLabel]" else ""
        lineParts.add("Shot #${shot.shotNumber}$coffeeTag (${shotClockFmt.format(Date(shot.timestamp))})")
        val timeText = String.format(Locale.US, "%.1fs", totalSec)
        val preText = shot.firstDripMs?.let { String.format(Locale.US, "Pre-infusion %.1fs", it / 1000.0) }
        lineParts.add(if (preText != null) "$timeText · $preText" else timeText)

        if (shot.doseGrams.isNotBlank() || shot.yieldGrams.isNotBlank()) {
            val dose = shot.doseGrams.ifBlank { "?" }
            val yieldMl = shot.yieldGrams.ifBlank { "?" }
            val ratioSuffix = if (shot.ratio.isNotBlank()) " (${shot.ratio})" else ""
            lineParts.add("${dose}g → ${yieldMl}ml$ratioSuffix")
        }
        val yieldNum = shot.yieldGrams.trim().replace(',', '.').toDoubleOrNull()
        if (yieldNum != null && totalSec > 0.0) {
            lineParts.add(String.format(Locale.US, "%.2f ml/s", yieldNum / totalSec))
        }
        if (shot.grindSize.isNotBlank()) {
            lineParts.add("Grind ${shot.grindSize}")
        }
        if (shot.targetTimeSec.isNotBlank()) {
            lineParts.add("Target ${shot.targetTimeSec}s")
        }
        if (shot.waterTemp.isNotBlank()) {
            lineParts.add("Temp ${shot.waterTemp}")
        }
        if (shot.waterPpm.isNotBlank()) {
            lineParts.add("Water ${shot.waterPpm} ppm")
        }
        sb.appendLine("${shot.shotNumber}. ${lineParts.joinToString(" · ")}")
    }

    val lastShot = ordered.lastOrNull()
    if (lastShot != null) {
        val lastGrind = GrindTimeLearner.parseNumber(lastShot.grindSize)
        val lastTarget = GrindTimeLearner.parseNumber(lastShot.targetTimeSec)
        val lastTimeSec = lastShot.totalMs / 1000.0
        val lastDose = GrindTimeLearner.parseNumber(lastShot.doseGrams)
        val lastActualYield = GrindTimeLearner.parseNumber(lastShot.yieldGrams)
        val lastTargetYield = GrindTimeLearner.parseNumber(lastShot.targetYieldGrams) ?: lastActualYield
        val validTarget = lastDose == null || lastTargetYield == null || lastTargetYield >= lastDose
        if (validTarget && lastGrind != null && lastTarget != null && lastTarget > 0.0 && lastTimeSec > 0.0) {
            val learnerShots = ordered.map { s ->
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
            val sessionEstimate = GrindTimeLearner.computeSessionSlope(
                rawShots = learnerShots,
                defaultGrinder = preferredGrinder,
                targetCoffeeKey = lastShot.coffeeKey,
                targetGrinder = lastShot.grinder.ifBlank { preferredGrinder },
                grindStep = learnedProfile?.grindStep ?: 0.0
            )
            val effectiveProfile = sessionEstimate?.let { est ->
                LearnedGrinderProfile(
                    grinderKey = GrindTimeLearner.resolveGrinderKey(lastShot.grinder, preferredGrinder),
                    grinderName = GrindTimeLearner.resolveGrinderName(lastShot.grinder, preferredGrinder),
                    secondsPerGrindUnit = est.slopeSecondsPerUnit,
                    sampleCount = est.sampleCount,
                    lastUpdated = nowMs,
                    grindStep = learnedProfile?.grindStep?.takeIf { it > 0.0 } ?: est.observedGrindStep,
                    minGrind = learnedProfile?.minGrind ?: 0.0,
                    maxGrind = learnedProfile?.maxGrind
                )
            }
            val suggestion = GrindTimeLearner.suggestGrindAdjustment(
                measuredTimeSec = lastTimeSec,
                targetTimeSec = lastTarget,
                currentGrind = lastGrind,
                profile = effectiveProfile,
                toleranceSec = 0.0,
                actualYieldGrams = lastActualYield,
                targetYieldGrams = lastTargetYield,
                doseGrams = lastDose
            )
            if (suggestion != null) {
                sb.appendLine(suggestion.copyLogText)
            }
        }
    }

    return sb.toString().trimEnd()
}

fun buildEspressoShotSessionExportText(
    state: BrewStopwatchState,
    preferredGrinder: String = "",
    preferredMachine: String = "",
    nowMs: Long = System.currentTimeMillis(),
    learnedProfile: LearnedGrinderProfile? = null
): String = buildEspressoShotSessionExportText(
    shots = state.espressoShots,
    sessionWaterPpm = state.waterPpm,
    preferredGrinder = state.activeGrinder.ifBlank { preferredGrinder },
    preferredMachine = preferredMachine,
    nowMs = nowMs,
    learnedProfile = learnedProfile
)

internal fun copyTextToClipboardWithToast(
    context: Context,
    label: String,
    text: String,
    toastMessage: String
) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    } catch (_: Throwable) {
        Toast.makeText(context, "Unable to copy to clipboard", Toast.LENGTH_SHORT).show()
    }
}

internal fun sharePlainTextWithChooser(
    context: Context,
    subject: String,
    text: String
) {
    try {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, subject)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    } catch (_: Throwable) {
        copyTextToClipboardWithToast(
            context = context,
            label = subject,
            text = text,
            toastMessage = "No share target available — copied session text instead"
        )
    }
}

@androidx.compose.runtime.Composable
internal fun ShotSessionExportDialog(
    exportText: String,
    onCopyText: () -> Unit,
    onShareText: () -> Unit,
    onDismiss: () -> Unit
) {
    com.example.ui.components.CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.example.ui.theme.CoffeeSurface,
        title = {
            androidx.compose.material3.Text(
                text = "Export Espresso Shot Session",
                fontSize = 16.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = com.example.ui.theme.CoffeeText
            )
        },
        text = {
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .background(
                        com.example.ui.theme.CoffeeSurfaceVariant,
                        androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                    )
                    .border(
                        1.dp,
                        com.example.ui.theme.CoffeeBorder,
                        androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                    )
                    .padding(10.dp)
            ) {
                androidx.compose.material3.Text(
                    text = exportText,
                    fontSize = 11.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = com.example.ui.theme.CoffeeText,
                    lineHeight = 16.sp,
                    modifier = androidx.compose.ui.Modifier.testTag("text_shot_session_export_preview")
                )
            }
        },
        confirmButton = {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onShareText,
                    modifier = androidx.compose.ui.Modifier.testTag("btn_share_shot_session_modal")
                ) {
                    androidx.compose.material3.Text(
                        text = "Share",
                        color = com.example.ui.theme.CoffeeText,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    )
                }
                androidx.compose.material3.Button(
                    onClick = onCopyText,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = com.example.ui.theme.CoffeePrimary
                    ),
                    modifier = androidx.compose.ui.Modifier.testTag("btn_copy_shot_session_text")
                ) {
                    androidx.compose.material3.Text(
                        text = "Copy Text",
                        color = com.example.ui.theme.CoffeeOnPrimary,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(
                onClick = onDismiss,
                modifier = androidx.compose.ui.Modifier.testTag("btn_close_shot_session_export")
            ) {
                androidx.compose.material3.Text(
                    text = "Close",
                    color = com.example.ui.theme.CoffeeTextSecondary
                )
            }
        }
    )
}

