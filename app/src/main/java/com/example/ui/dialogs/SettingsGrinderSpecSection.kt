package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindTimeLearner
import com.example.data.local.entity.UserGrinderEntity
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@OptIn(ExperimentalLayoutApi::class)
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "GRINDER WHEEL & STEP CONFIG",
            fontSize = 10.sp,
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
                label = "Lines between steps",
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
            label = "Total steps",
            placeholder = "20",
            keyboardType = KeyboardType.Number,
            testTag = "input_settings_grinder_wheel_steps",
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "$clicksPerTurn clicks per turn · $parsedLines lines between steps → step $stepText",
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

        if (userGrinders.isNotEmpty()) {
            Text(
                text = "Saved grinders (Room + Cloud):",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("row_saved_user_grinders")
            ) {
                userGrinders.forEachIndexed { idx, grinder ->
                    val isSelected = grinder.grinderKey == selectedGrinderKey
                    val gStep = GrindTimeLearner.formatCompactDecimal(grinder.stepSize, 3)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurfaceVariant,
                        border = BorderStroke(1.dp, if (isSelected) CoffeePrimary else CoffeeBorder),
                        modifier = Modifier
                            .clickable { onSelectSavedGrinder(grinder) }
                            .testTag("chip_user_grinder_$idx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${grinder.name} ($gStep · ${grinder.totalWheelSteps}/turn)",
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) CoffeePrimary else CoffeeText
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Delete ${grinder.name}",
                                tint = CoffeeTextMuted,
                                modifier = Modifier
                                    .size(13.dp)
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
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 9.5.sp, maxLines = 1) },
        placeholder = { Text(placeholder, fontSize = 12.sp, color = CoffeeTextMuted) },
        singleLine = true,
        textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CoffeePrimary,
            unfocusedBorderColor = CoffeeBorder,
            focusedTextColor = CoffeeText,
            unfocusedTextColor = CoffeeText,
            cursorColor = CoffeePrimary
        ),
        modifier = modifier.testTag(testTag)
    )
}

@OptIn(ExperimentalLayoutApi::class)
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Triple(UserGrinderEntity.DIRECTION_AUTO, "Auto (learned)", "chip_grinder_dir_auto"),
                Triple(UserGrinderEntity.DIRECTION_HIGHER_COARSER, "Higher = coarser", "chip_grinder_dir_coarser"),
                Triple(UserGrinderEntity.DIRECTION_HIGHER_FINER, "Higher = finer", "chip_grinder_dir_finer")
            ).forEach { (value, caption, tag) ->
                val selected = directionOverride == value
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurfaceVariant,
                    border = BorderStroke(1.dp, if (selected) CoffeePrimary else CoffeeBorder),
                    modifier = Modifier
                        .clickable { onDirectionOverrideChange(value) }
                        .testTag(tag)
                ) {
                    Text(
                        text = caption,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) CoffeePrimary else CoffeeTextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
