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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindTimeLearner
import com.example.data.local.entity.UserGrinderEntity
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun SettingsGrinderWheelSpecSection(
    linesBetweenWholeDraft: String,
    stepSizeDraft: String,
    wheelStepsDraft: String,
    directionOverrideDraft: String,
    learnedSlope: Double?,
    onLinesBetweenWholeChange: (String) -> Unit,
    onStepSizeChange: (String) -> Unit,
    onWheelStepsChange: (String) -> Unit,
    onDirectionOverrideChange: (String) -> Unit,
    grinderTypeDraft: String = UserGrinderEntity.GRINDER_TYPE_ORIGINAL,
    grinderUpgradeDraft: String = "",
    zeroPointOffsetDraft: String = "0",
    onGrinderTypeChange: (String) -> Unit = {},
    onGrinderUpgradeChange: (String) -> Unit = {},
    onZeroPointOffsetChange: (String) -> Unit = {},
    userGrinders: List<UserGrinderEntity>,
    selectedGrinderKey: String,
    onSelectSavedGrinder: (UserGrinderEntity) -> Unit,
    onDeleteUserGrinder: (String) -> Unit
) {
    val parsedStep = GrindTimeLearner.parseNumber(stepSizeDraft)?.takeIf { it > 0.0 }
        ?: UserGrinderEntity.DEFAULT_STEP_SIZE
    val parsedWheel = wheelStepsDraft.trim().toIntOrNull()?.takeIf { it > 0 }
        ?: UserGrinderEntity.DEFAULT_WHEEL_STEPS
    val parsedLines = linesBetweenWholeDraft.trim().toIntOrNull()?.takeIf { it >= 0 }
        ?: UserGrinderEntity.roundToSubSteps(parsedStep)
    val clicksPerTurn = UserGrinderEntity.computeClicksPerTurn(parsedWheel, parsedStep)
    val stepText = GrindTimeLearner.formatCompactDecimal(parsedStep, 3)

    var grinderSearchQuery by remember { mutableStateOf("") }
    val filteredGrinders = remember(userGrinders, grinderSearchQuery) {
        if (grinderSearchQuery.isBlank()) userGrinders
        else userGrinders.filter { it.name.contains(grinderSearchQuery, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "GRINDER WHEEL & STEP CONFIG",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary,
            letterSpacing = 0.6.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WheelNumberInput(
                value = linesBetweenWholeDraft,
                onValueChange = { raw ->
                    onLinesBetweenWholeChange(raw)
                    val lines = raw.trim().toIntOrNull()?.takeIf { it >= 0 }
                    if (lines != null) {
                        val derivedStep = UserGrinderEntity.stepSizeFromLines(lines)
                        onStepSizeChange(GrindTimeLearner.formatCompactDecimal(derivedStep, 4))
                    }
                },
                label = "Lines between 1 & 2",
                placeholder = "3",
                keyboardType = KeyboardType.Number,
                testTag = "input_settings_grinder_lines",
                modifier = Modifier.weight(1f)
            )
            WheelNumberInput(
                value = stepSizeDraft,
                onValueChange = onStepSizeChange,
                label = "Step size",
                placeholder = "0.25",
                keyboardType = KeyboardType.Decimal,
                testTag = "input_settings_grinder_step_size",
                modifier = Modifier.weight(1f)
            )
        }

        WheelNumberInput(
            value = wheelStepsDraft,
            onValueChange = onWheelStepsChange,
            label = "Total steps per turn",
            placeholder = "20",
            keyboardType = KeyboardType.Number,
            testTag = "input_settings_grinder_wheel_steps",
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "$clicksPerTurn clicks per turn · $parsedLines lines between 1 & 2 → step $stepText",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeeTextSecondary,
            modifier = Modifier.testTag("text_grinder_wheel_summary")
        )

        GrinderDirectionSelector(
            learnedSlope = learnedSlope,
            directionOverride = directionOverrideDraft,
            onDirectionOverrideChange = onDirectionOverrideChange
        )

        GrinderBurrUpgradeSection(
            grinderTypeDraft = grinderTypeDraft,
            grinderUpgradeDraft = grinderUpgradeDraft,
            zeroPointOffsetDraft = zeroPointOffsetDraft,
            learnedSlope = learnedSlope,
            onGrinderTypeChange = onGrinderTypeChange,
            onGrinderUpgradeChange = onGrinderUpgradeChange,
            onZeroPointOffsetChange = onZeroPointOffsetChange
        )

        if (userGrinders.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 34.dp)
                    .background(CoffeeBackground, RoundedCornerShape(7.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = CoffeeTextMuted, modifier = Modifier.size(14.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (grinderSearchQuery.isEmpty()) {
                        Text(
                            text = "Search saved grinders...",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted,
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = grinderSearchQuery,
                        onValueChange = { grinderSearchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 11.5.sp, color = CoffeeText),
                        cursorBrush = SolidColor(CoffeePrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_search_saved_grinders")
                    )
                }
            }

            Text(
                text = "Select grinder to load config:",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.testTag("row_saved_user_grinders")
            ) {
                filteredGrinders.forEachIndexed { idx, grinder ->
                    val isSelected = grinder.grinderKey == selectedGrinderKey
                    val gStep = GrindTimeLearner.formatCompactDecimal(grinder.stepSize, 3)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurfaceVariant,
                        border = BorderStroke(1.dp, if (isSelected) CoffeePrimary else CoffeeBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSavedGrinder(grinder) }
                            .testTag("chip_user_grinder_$idx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${grinder.name} ($gStep step · ${grinder.totalWheelSteps}/turn)",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CoffeePrimary else CoffeeText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (grinder.isBurrUpgraded) {
                                    val detailParts = buildList {
                                        add(grinder.grinderType)
                                        grinder.grinderUpgrade.trim().takeIf { it.isNotBlank() }?.let { add(it) }
                                        if (kotlin.math.abs(grinder.effectiveZeroPointOffset) > 1e-6) {
                                            add(GrindTimeLearner.formatZeroOffsetBadge(grinder.effectiveZeroPointOffset))
                                        }
                                    }
                                    Text(
                                        text = detailParts.joinToString(" · "),
                                        fontSize = 9.5.sp,
                                        color = CoffeeTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isSelected) "Active" else "Load",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) CoffeePrimary else CoffeeTextMuted
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Delete ${grinder.name}",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { onDeleteUserGrinder(grinder.grinderKey) }
                                        .testTag("btn_delete_user_grinder_$idx")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WheelNumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .background(CoffeeBackground, RoundedCornerShape(7.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(CoffeePrimary),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
    }
}

@Composable
private fun GrinderDirectionSelector(
    learnedSlope: Double?,
    directionOverride: String,
    onDirectionOverrideChange: (String) -> Unit
) {
    val label = GrindTimeLearner.formatDirectionLabel(learnedSlope, directionOverride)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Direction: $label",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeeText,
            modifier = Modifier.testTag("text_grinder_direction")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Triple(UserGrinderEntity.DIRECTION_AUTO, "Auto", "chip_grinder_dir_auto"),
                Triple(UserGrinderEntity.DIRECTION_HIGHER_COARSER, "Higher = coarser", "chip_grinder_dir_coarser"),
                Triple(UserGrinderEntity.DIRECTION_HIGHER_FINER, "Higher = finer", "chip_grinder_dir_finer")
            ).forEach { (value, caption, tag) ->
                val selected = directionOverride == value
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurfaceVariant,
                    border = BorderStroke(1.dp, if (selected) CoffeePrimary else CoffeeBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onDirectionOverrideChange(value) }
                        .testTag(tag)
                ) {
                    Text(
                        text = caption,
                        fontSize = 9.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) CoffeePrimary else CoffeeTextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
