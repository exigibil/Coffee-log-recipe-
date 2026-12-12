package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.TrainedLabelExample
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted

@Composable
internal fun LearnedRulesModalDialog(
    trainedExamples: List<TrainedLabelExample>,
    onRemoveExample: (TrainedLabelExample) -> Unit,
    onDismiss: () -> Unit
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_learned_rules"),
        title = {
            Text(
                text = "Learned Rules (${trainedExamples.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                trainedExamples.forEachIndexed { idx, ex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                            .border(0.5.dp, CoffeeBorder, RoundedCornerShape(7.dp))
                            .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val ruleLabel = buildString {
                            append("${ex.target.displayName}: \"${ex.rawLine}\"")
                            if (ex.correctedValue.isNotBlank()) {
                                append(" → \"${ex.correctedValue}\"")
                            }
                        }
                        Text(
                            text = ruleLabel,
                            fontSize = 11.sp,
                            color = CoffeeText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("trained_rule_item_$idx")
                        )
                        IconButton(
                            onClick = { onRemoveExample(ex) },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("btn_remove_trained_rule_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove trained rule",
                                tint = CoffeeTextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_close_learned_rules")
            ) {
                Text("Done", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    )
}

@Composable
internal fun TrainerCompactField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    fieldTestTag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 8.5.sp,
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
                .background(CoffeeSurface, RoundedCornerShape(7.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 10.5.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 11.5.sp,
                    color = CoffeeText,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(CoffeePrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(fieldTestTag)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrainerTargetChipRow(
    targets: List<CustomLabelTarget>,
    selectedTarget: CustomLabelTarget,
    modelStats: CustomModelStats,
    onSelectTarget: (CustomLabelTarget) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        targets.forEach { target ->
            val isSelected = selectedTarget == target
            val count = modelStats.countFor(target)
            val label = if (count > 0) "${target.displayName} ($count)" else target.displayName
            Box(
                modifier = Modifier
                    .heightIn(min = 26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) CoffeePrimary else CoffeeSurface)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) CoffeePrimary else CoffeeBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectTarget(target) }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("chip_train_target_${target.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) CoffeeOnPrimary else CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
