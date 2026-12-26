package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.EspressoExtractionCodec
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeePrimaryContainer
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

internal data class EditableEspressoStage(
    val step: Int,
    val timeText: String,
    val barText: String
)

internal fun List<EditableEspressoStage>.reindexed(): List<EditableEspressoStage> {
    val pre = firstOrNull { it.step == 0 } ?: EditableEspressoStage(
        step = 0,
        timeText = "",
        barText = EspressoExtractionCodec.formatBar(EspressoExtractionCodec.DEFAULT_PREINFUSION_BAR)
    )
    val infusions = filter { it.step > 0 }
        .take(EspressoExtractionCodec.MAX_INFUSION_STAGES)
        .mapIndexed { index, stage -> stage.copy(step = index + 1) }
    return listOf(pre.copy(step = 0)) + infusions
}

@Composable
internal fun EspressoStagesHeader(
    totalSec: Int,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(CoffeePrimaryContainer, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = "Extraction Stages",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .background(CoffeePrimary.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                    .border(0.75.dp, CoffeePrimary.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${totalSec}s",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    modifier = Modifier.testTag("text_espresso_stages_total")
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(32.dp)
                .testTag("btn_close_espresso_stages")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun EspressoStageCompactRow(
    stage: EditableEspressoStage,
    isTimeInvalid: Boolean,
    isBarInvalid: Boolean,
    canRemove: Boolean,
    onTimeChange: (String) -> Unit,
    onBarChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val label = EspressoExtractionCodec.stageLabelForStep(stage.step)
    val isPre = stage.step == 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (isPre) CoffeePrimaryContainer.copy(alpha = 0.35f) else CoffeeSurfaceVariant.copy(alpha = 0.32f),
                shape = RoundedCornerShape(9.dp)
            )
            .border(
                width = 0.75.dp,
                color = if (isTimeInvalid || isBarInvalid) CoffeeDanger.copy(alpha = 0.8f) else CoffeeBorder.copy(alpha = 0.65f),
                shape = RoundedCornerShape(9.dp)
            )
            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1.35f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(
                        color = if (isPre) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurfaceVariant,
                        shape = RoundedCornerShape(5.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isPre) "P" else stage.step.toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPre) CoffeePrimary else CoffeeTextSecondary
                )
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isPre) FontWeight.Bold else FontWeight.Medium,
                color = if (isPre) CoffeePrimary else CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        CompactStageNumberBox(
            value = stage.timeText,
            onValueChange = onTimeChange,
            placeholder = "0",
            isError = isTimeInvalid,
            keyboardType = KeyboardType.Number,
            testTag = "input_stage_time_${stage.step}",
            modifier = Modifier.weight(0.85f)
        )

        CompactStageNumberBox(
            value = stage.barText,
            onValueChange = onBarChange,
            placeholder = "9",
            isError = isBarInvalid,
            keyboardType = KeyboardType.Decimal,
            testTag = "input_stage_bar_${stage.step}",
            modifier = Modifier.weight(0.85f)
        )

        if (canRemove) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("btn_remove_stage_${stage.step}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Remove $label",
                    tint = CoffeeDanger,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.width(28.dp))
        }
    }
}

@Composable
private fun CompactStageNumberBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean,
    keyboardType: KeyboardType,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 32.dp)
            .background(CoffeeBackground, RoundedCornerShape(7.dp))
            .border(
                width = if (isError) 1.dp else 0.75.dp,
                color = if (isError) CoffeeDanger else CoffeeBorder,
                shape = RoundedCornerShape(7.dp)
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontSize = 11.5.sp,
                color = CoffeeTextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText,
                textAlign = TextAlign.Center,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            cursorBrush = SolidColor(CoffeePrimary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
