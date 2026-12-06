package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.entity.UserGrinderEntity
import com.example.ui.components.EquipmentQuickChipsRow
import com.example.ui.components.coffeeTextFieldColors
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun DefaultEquipmentDialog(
    preferredGrinder: String,
    preferredMachine: String,
    rememberedGrinders: List<String>,
    rememberedMachines: List<String>,
    onSavePreferredGrinder: (String) -> Unit,
    onSavePreferredMachine: (String) -> Unit,
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {},
    learnedGrinderProfiles: Map<String, LearnedGrinderProfile> = emptyMap(),
    onResetGrinderLearning: (String) -> Unit = {},
    userGrinders: List<UserGrinderEntity> = emptyList(),
    onSaveGrinderWithWheel: ((String, Double, Int) -> Unit)? = null,
    onSaveGrinderSpec: ((String, Double, Int, Int, Double, Double, String) -> Unit)? = null,
    onSaveGrinderFullSpec: ((String, Double, Int, Int, Double, Double, String, String, String, Double) -> Unit)? = null,
    onDeleteUserGrinder: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val defaultGrinderSeed = remember(preferredGrinder, userGrinders) {
        preferredGrinder.ifBlank {
            userGrinders.firstOrNull { it.grinderKey == UserGrinderEntity.MIGNON_SPECIALITA_KEY }?.name
                ?: UserGrinderEntity.MIGNON_SPECIALITA_NAME
        }
    }
    var grinderDraft by remember { mutableStateOf(defaultGrinderSeed) }
    var machineDraft by remember { mutableStateOf(preferredMachine) }
    var isGrinderWheelModalOpen by remember { mutableStateOf(false) }

    val activeKeyForInit = GrindTimeLearner.resolveGrinderKey(grinderDraft, defaultGrinderSeed)
    val initialSpec = userGrinders.firstOrNull { it.grinderKey == activeKeyForInit }
        ?: UserGrinderEntity.mignonSpecialitaDefault()

    var lastLoadedGrinderKey by remember { mutableStateOf(activeKeyForInit) }
    var linesDraft by remember { mutableStateOf(initialSpec.linesBetweenWholeNumbers.toString()) }
    var stepSizeDraft by remember {
        mutableStateOf(GrindTimeLearner.formatCompactDecimal(initialSpec.stepSize, 3))
    }
    var wheelStepsDraft by remember { mutableStateOf(initialSpec.totalWheelSteps.toString()) }
    var directionOverrideDraft by remember { mutableStateOf(initialSpec.directionOverride) }
    var grinderTypeDraft by remember { mutableStateOf(UserGrinderEntity.normalizeGrinderType(initialSpec.grinderType)) }
    var grinderUpgradeDraft by remember { mutableStateOf(initialSpec.grinderUpgrade) }
    var zeroPointOffsetDraft by remember {
        mutableStateOf(
            if (kotlin.math.abs(initialSpec.effectiveZeroPointOffset) > 1e-6) {
                GrindTimeLearner.formatSignedOffset(initialSpec.effectiveZeroPointOffset)
            } else {
                "0"
            }
        )
    }

    fun applyUserGrinderSpec(match: UserGrinderEntity) {
        lastLoadedGrinderKey = match.grinderKey
        linesDraft = match.linesBetweenWholeNumbers.toString()
        stepSizeDraft = GrindTimeLearner.formatCompactDecimal(match.stepSize, 3)
        wheelStepsDraft = match.totalWheelSteps.toString()
        directionOverrideDraft = match.directionOverride
        grinderTypeDraft = UserGrinderEntity.normalizeGrinderType(match.grinderType)
        grinderUpgradeDraft = match.grinderUpgrade
        zeroPointOffsetDraft = if (kotlin.math.abs(match.effectiveZeroPointOffset) > 1e-6) {
            GrindTimeLearner.formatSignedOffset(match.effectiveZeroPointOffset)
        } else {
            "0"
        }
    }

    LaunchedEffect(userGrinders, grinderDraft) {
        val k = GrindTimeLearner.normalizeKey(grinderDraft)
        if (k != lastLoadedGrinderKey) {
            val match = userGrinders.firstOrNull { it.grinderKey == k }
            if (match != null) {
                applyUserGrinderSpec(match)
            }
        }
    }

    val activeGrinderName = grinderDraft.trim().ifBlank { preferredGrinder.trim() }
    val activeGrinderKey = GrindTimeLearner.resolveGrinderKey(activeGrinderName, preferredGrinder)
    val learnedProfile = learnedGrinderProfiles[activeGrinderKey]

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier
            .imePadding()
            .testTag("dialog_settings_equipment"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "My Grinder & Machine",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Pre-fills Stopwatch & Scan forms and shows 1-tap chips on recipes. Tap × to remove wrong items.",
                    fontSize = 11.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 15.sp
                )

                OutlinedTextField(
                    value = grinderDraft,
                    onValueChange = { grinderDraft = it },
                    label = { Text("Default Grinder", fontSize = 11.sp) },
                    placeholder = { Text("e.g. Mignon Specialita", fontSize = 12.sp, color = CoffeeTextMuted) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                    trailingIcon = {
                        IconButton(
                            onClick = { isGrinderWheelModalOpen = true },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("btn_open_grinder_wheel_modal")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = "Configure Grinder Wheel",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = coffeeTextFieldColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_settings_preferred_grinder")
                )

                EquipmentQuickChipsRow(
                    options = rememberedGrinders,
                    selectedValue = grinderDraft,
                    onSelect = { chosen ->
                        grinderDraft = chosen
                        val match = userGrinders.firstOrNull {
                            it.grinderKey == GrindTimeLearner.normalizeKey(chosen)
                        }
                        if (match != null) applyUserGrinderSpec(match)
                        onSavePreferredGrinder(chosen)
                    },
                    onRemove = { removed ->
                        if (grinderDraft.trim().equals(removed, ignoreCase = true)) {
                            grinderDraft = ""
                        }
                        onRemoveRememberedGrinder(removed)
                    },
                    chipTagPrefix = "chip_settings_grinder"
                )

                val normalizedDraftType = UserGrinderEntity.normalizeGrinderType(grinderTypeDraft)
                if (normalizedDraftType != UserGrinderEntity.GRINDER_TYPE_ORIGINAL) {
                    val parsedOffset = UserGrinderEntity.clampZeroOffset(
                        GrindTimeLearner.parseSignedNumber(zeroPointOffsetDraft) ?: 0.0
                    )
                    val summaryParts = buildList {
                        add("Burrs: $normalizedDraftType")
                        grinderUpgradeDraft.trim().takeIf { it.isNotBlank() }?.let { add(it) }
                        if (kotlin.math.abs(parsedOffset) > 1e-6) {
                            add(GrindTimeLearner.formatZeroOffsetBadge(parsedOffset))
                        }
                    }
                    Text(
                        text = summaryParts.joinToString(" · "),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoffeePrimary,
                        modifier = Modifier.testTag("text_settings_grinder_upgrade_summary")
                    )
                }

                OutlinedTextField(
                    value = machineDraft,
                    onValueChange = { machineDraft = it },
                    label = { Text("Default Machine / Brewer", fontSize = 11.sp) },
                    placeholder = { Text("e.g. La Marzocco Linea Micra", fontSize = 12.sp, color = CoffeeTextMuted) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                    colors = coffeeTextFieldColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_settings_preferred_machine")
                )

                EquipmentQuickChipsRow(
                    options = rememberedMachines,
                    selectedValue = machineDraft,
                    onSelect = { chosen ->
                        machineDraft = chosen
                        onSavePreferredMachine(chosen)
                    },
                    onRemove = { removed ->
                        if (machineDraft.trim().equals(removed, ignoreCase = true)) {
                            machineDraft = ""
                        }
                        onRemoveRememberedMachine(removed)
                    },
                    chipTagPrefix = "chip_settings_machine"
                )

                val learnedLine = learnedProfile?.let { GrindTimeLearner.formatLearnedSummaryLine(it) }
                    ?: "Learned: not calibrated yet (log 2 shots with different grinds)"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = learnedLine,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (learnedProfile?.secondsPerGrindUnit != null) CoffeePrimary else CoffeeTextSecondary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("text_grinder_learned_slope")
                    )
                    TextButton(
                        onClick = { onResetGrinderLearning(activeGrinderName) },
                        enabled = learnedProfile?.secondsPerGrindUnit != null,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_reset_grinder_learning")
                    ) {
                        Text(
                            text = "Reset learning",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (learnedProfile?.secondsPerGrindUnit != null) CoffeeDanger else CoffeeTextMuted
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val step = GrindTimeLearner.parseNumber(stepSizeDraft)?.takeIf { it > 0.0 }
                        ?: UserGrinderEntity.DEFAULT_STEP_SIZE
                    val wheel = wheelStepsDraft.trim().toIntOrNull()?.takeIf { it > 0 }
                        ?: UserGrinderEntity.DEFAULT_WHEEL_STEPS
                    val lines = linesDraft.trim().toIntOrNull()?.takeIf { it >= 0 }
                        ?: UserGrinderEntity.roundToSubSteps(step)
                    val minVal = UserGrinderEntity.DEFAULT_MIN_GRIND
                    val maxVal = UserGrinderEntity.DEFAULT_MAX_GRIND
                    val safeType = UserGrinderEntity.normalizeGrinderType(grinderTypeDraft)
                    val isUpgraded = safeType != UserGrinderEntity.GRINDER_TYPE_ORIGINAL
                    val safeUpgrade = if (isUpgraded) grinderUpgradeDraft.trim().take(200) else ""
                    val safeOffset = if (isUpgraded) {
                        UserGrinderEntity.clampZeroOffset(
                            GrindTimeLearner.parseSignedNumber(zeroPointOffsetDraft) ?: 0.0
                        )
                    } else 0.0
                    when {
                        onSaveGrinderFullSpec != null -> onSaveGrinderFullSpec(
                            grinderDraft, step, wheel, lines, minVal, maxVal, directionOverrideDraft,
                            safeType, safeUpgrade, safeOffset
                        )
                        onSaveGrinderSpec != null -> onSaveGrinderSpec(
                            grinderDraft, step, wheel, lines, minVal, maxVal, directionOverrideDraft
                        )
                        onSaveGrinderWithWheel != null -> onSaveGrinderWithWheel(grinderDraft, step, wheel)
                        else -> onSavePreferredGrinder(grinderDraft)
                    }
                    onSavePreferredMachine(machineDraft)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_settings_equipment")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = CoffeeOnPrimary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )

    if (isGrinderWheelModalOpen) {
        val selectedGrinderKey = GrindTimeLearner.normalizeKey(grinderDraft)
        AlertDialog(
            onDismissRequest = { isGrinderWheelModalOpen = false },
            containerColor = CoffeeSurface,
            modifier = Modifier
                .imePadding()
                .testTag("dialog_grinder_wheel_spec"),
            title = {
                Text("Grinder Wheel & Steps", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CoffeeText)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SettingsGrinderWheelSpecSection(
                        linesBetweenWholeDraft = linesDraft,
                        stepSizeDraft = stepSizeDraft,
                        wheelStepsDraft = wheelStepsDraft,
                        directionOverrideDraft = directionOverrideDraft,
                        learnedSlope = learnedProfile?.secondsPerGrindUnit,
                        onLinesBetweenWholeChange = { linesDraft = it },
                        onStepSizeChange = { stepSizeDraft = it },
                        onWheelStepsChange = { wheelStepsDraft = it },
                        onDirectionOverrideChange = { directionOverrideDraft = it },
                        grinderTypeDraft = grinderTypeDraft,
                        grinderUpgradeDraft = grinderUpgradeDraft,
                        zeroPointOffsetDraft = zeroPointOffsetDraft,
                        onGrinderTypeChange = { grinderTypeDraft = it },
                        onGrinderUpgradeChange = { grinderUpgradeDraft = it },
                        onZeroPointOffsetChange = { zeroPointOffsetDraft = it },
                        userGrinders = userGrinders,
                        selectedGrinderKey = selectedGrinderKey,
                        onSelectSavedGrinder = { saved ->
                            grinderDraft = saved.name
                            applyUserGrinderSpec(saved)
                        },
                        onDeleteUserGrinder = onDeleteUserGrinder
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val step = GrindTimeLearner.parseNumber(stepSizeDraft)?.takeIf { it > 0.0 }
                            ?: UserGrinderEntity.DEFAULT_STEP_SIZE
                        val wheel = wheelStepsDraft.trim().toIntOrNull()?.takeIf { it > 0 }
                            ?: UserGrinderEntity.DEFAULT_WHEEL_STEPS
                        val lines = linesDraft.trim().toIntOrNull()?.takeIf { it >= 0 }
                            ?: UserGrinderEntity.roundToSubSteps(step)
                        val minVal = UserGrinderEntity.DEFAULT_MIN_GRIND
                        val maxVal = UserGrinderEntity.DEFAULT_MAX_GRIND
                        val safeType = UserGrinderEntity.normalizeGrinderType(grinderTypeDraft)
                        val isUpgraded = safeType != UserGrinderEntity.GRINDER_TYPE_ORIGINAL
                        val safeUpgrade = if (isUpgraded) grinderUpgradeDraft.trim().take(200) else ""
                        val safeOffset = if (isUpgraded) {
                            UserGrinderEntity.clampZeroOffset(
                                GrindTimeLearner.parseSignedNumber(zeroPointOffsetDraft) ?: 0.0
                            )
                        } else 0.0
                        lastLoadedGrinderKey = GrindTimeLearner.normalizeKey(grinderDraft)
                        when {
                            onSaveGrinderFullSpec != null -> onSaveGrinderFullSpec(
                                grinderDraft, step, wheel, lines, minVal, maxVal, directionOverrideDraft,
                                safeType, safeUpgrade, safeOffset
                            )
                            onSaveGrinderSpec != null -> onSaveGrinderSpec(
                                grinderDraft, step, wheel, lines, minVal, maxVal, directionOverrideDraft
                            )
                            onSaveGrinderWithWheel != null -> onSaveGrinderWithWheel(grinderDraft, step, wheel)
                            else -> onSavePreferredGrinder(grinderDraft)
                        }
                        isGrinderWheelModalOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("btn_close_grinder_wheel_modal")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = CoffeeOnPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save Grinder", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        )
    }
}
