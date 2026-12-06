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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.CoffeeWarning
import kotlin.math.abs

@Composable
internal fun GrinderBurrUpgradeSection(
    grinderTypeDraft: String,
    grinderUpgradeDraft: String,
    zeroPointOffsetDraft: String,
    learnedSlope: Double?,
    onGrinderTypeChange: (String) -> Unit,
    onGrinderUpgradeChange: (String) -> Unit,
    onZeroPointOffsetChange: (String) -> Unit
) {
    val normalizedType = UserGrinderEntity.normalizeGrinderType(grinderTypeDraft)
    val isUpgraded = normalizedType != UserGrinderEntity.GRINDER_TYPE_ORIGINAL

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeBackground.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "BURRS / SETUP",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary,
            letterSpacing = 0.6.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Triple(UserGrinderEntity.GRINDER_TYPE_ORIGINAL, "Original", "chip_settings_grinder_type_original"),
                Triple(UserGrinderEntity.GRINDER_TYPE_UPGRADE, "Upgrade", "chip_settings_grinder_type_upgrade"),
                Triple(UserGrinderEntity.GRINDER_TYPE_OTHER, "Other", "chip_settings_grinder_type_other")
            ).forEach { (typeValue, caption, tag) ->
                val selected = normalizedType == typeValue
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurfaceVariant,
                    border = BorderStroke(1.dp, if (selected) CoffeePrimary else CoffeeBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onGrinderTypeChange(typeValue) }
                        .testTag(tag)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = caption,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) CoffeePrimary else CoffeeTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (isUpgraded) {
            CompactUpgradeField(
                value = grinderUpgradeDraft,
                onValueChange = { onGrinderUpgradeChange(it.take(200)) },
                label = "Modified burrs / upgrade detail",
                placeholder = "e.g. SSP HU burrs",
                keyboardType = KeyboardType.Text,
                testTag = "input_settings_grinder_upgrade_detail"
            )

            CompactUpgradeField(
                value = zeroPointOffsetDraft,
                onValueChange = { raw ->
                    onZeroPointOffsetChange(sanitizeSignedDecimalInput(raw))
                },
                label = "Zero-point offset (burr touch)",
                placeholder = "0.0 (e.g. +0.5 or -0.25)",
                keyboardType = KeyboardType.Text,
                testTag = "input_settings_grinder_zero_offset"
            )

            val rawParsedOffset = GrindTimeLearner.parseSignedNumber(zeroPointOffsetDraft)
            val isOutOfRange = rawParsedOffset != null &&
                (rawParsedOffset < UserGrinderEntity.MIN_ZERO_OFFSET || rawParsedOffset > UserGrinderEntity.MAX_ZERO_OFFSET)
            val isInvalidText = zeroPointOffsetDraft.trim().isNotEmpty() &&
                zeroPointOffsetDraft.trim() !in setOf("-", "+", ".", "-.", "+.") &&
                rawParsedOffset == null

            val effectiveOffset = UserGrinderEntity.clampZeroOffset(rawParsedOffset ?: 0.0)
            val previewText = when {
                isInvalidText -> "Enter a numeric offset (e.g. +0.5 or -0.25)"
                isOutOfRange -> "Offset clamped to -50..50 on save"
                abs(effectiveOffset) <= 1e-6 -> "Dial 0 matches burr touch (default zero point)"
                else -> {
                    val sampleDial = if (effectiveOffset > 0.0) effectiveOffset + 2.0 else 2.0
                    val fromZero = GrindTimeLearner.computeFromZeroSetting(sampleDial, effectiveOffset)
                    val offsetText = GrindTimeLearner.formatSignedOffset(effectiveOffset)
                    val dialText = GrindTimeLearner.formatCompactDecimal(sampleDial, 2)
                    val fromZeroText = GrindTimeLearner.formatCompactDecimal(fromZero, 2)
                    "Burr touch at $offsetText → dial $dialText reads $fromZeroText from zero"
                }
            }

            Text(
                text = previewText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = if (isInvalidText || isOutOfRange) CoffeeWarning else CoffeeTextSecondary,
                modifier = Modifier.testTag("text_grinder_zero_offset_preview")
            )

            if (learnedSlope != null) {
                Text(
                    text = "Tip: Reset grinder learning if switching burrs.",
                    fontSize = 9.5.sp,
                    color = CoffeeTextMuted,
                    modifier = Modifier.testTag("text_grinder_reset_learning_hint")
                )
            }
        }
    }
}

@Composable
private fun CompactUpgradeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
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
                .background(CoffeeSurfaceVariant, RoundedCornerShape(7.dp))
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

private fun sanitizeSignedDecimalInput(raw: String): String {
    val trimmed = raw.trim().replace(',', '.')
    if (trimmed.isEmpty()) return ""
    val sb = StringBuilder()
    var hasDot = false
    trimmed.forEachIndexed { idx, ch ->
        when {
            (ch == '+' || ch == '-') && idx == 0 -> sb.append(ch)
            ch == '.' && !hasDot -> {
                hasDot = true
                sb.append(ch)
            }
            ch.isDigit() -> sb.append(ch)
        }
    }
    return sb.toString()
}
