package com.example.ui.components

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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import com.example.util.WaterPpmGuide
import com.example.util.WaterPpmHelper
import com.example.util.WaterPpmStatus

/**
 * Displays the water-drop icon + `"<ppm> ppm"` ONLY when [waterPpm] has a value.
 * Renders nothing when empty.
 */
@Composable
fun WaterPpmCardBadge(
    waterPpm: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    testTag: String? = null
) {
    val formatted = WaterPpmHelper.formatBadgeText(waterPpm)
    if (formatted.isEmpty()) return

    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(CoffeePrimary.copy(alpha = 0.14f))
            .border(1.dp, CoffeePrimary.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
            .then(clickModifier)
            .padding(horizontal = 7.dp, vertical = 3.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Default.WaterDrop,
            contentDescription = "Water TDS $formatted",
            tint = CoffeePrimary,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = formatted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeePrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun WaterPpmInputSection(
    waterPpm: String,
    isEspresso: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fieldTestTag: String = "input_water_ppm",
    hintTestTag: String = "hint_water_ppm",
    infoTestTag: String = "info_water_ppm",
    compact: Boolean = false
) {
    val hint = remember(waterPpm, isEspresso) {
        WaterPpmHelper.evaluateHint(waterPpm, isEspresso = isEspresso)
    }
    val hintColor: Color = when (hint?.status) {
        WaterPpmStatus.SOFT -> CoffeeWarning
        WaterPpmStatus.GOOD -> CoffeeSuccess
        WaterPpmStatus.ACCEPTABLE -> CoffeePrimary
        WaterPpmStatus.HARD -> CoffeeDanger
        null -> CoffeeTextMuted
    }

    if (compact) {
        var showCompactGuide by remember { mutableStateOf(false) }
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(0.95f)
                ) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Water TDS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextSecondary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Water TDS guide",
                        tint = CoffeeTextMuted,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable { showCompactGuide = !showCompactGuide }
                            .testTag(infoTestTag)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.05f)
                        .heightIn(min = 38.dp)
                        .background(CoffeeSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (waterPpm.isEmpty()) {
                                Text(
                                    text = if (isEspresso) "e.g. 120" else "e.g. 60",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = waterPpm,
                                onValueChange = { raw -> onValueChange(WaterPpmHelper.sanitizeInput(raw)) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 12.5.sp,
                                    color = CoffeeText,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                cursorBrush = SolidColor(CoffeePrimary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(fieldTestTag)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ppm",
                            fontSize = 10.sp,
                            color = CoffeeTextMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (hint != null) {
                Text(
                    text = hint.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = hintColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(hintTestTag)
                )
            } else if (showCompactGuide) {
                Text(
                    text = WaterPpmGuide.INFO_TEXT,
                    fontSize = 10.sp,
                    color = CoffeeTextMuted,
                    lineHeight = 13.sp,
                    modifier = Modifier.testTag(hintTestTag)
                )
            }
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WaterDrop,
                contentDescription = null,
                tint = CoffeePrimary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Water TDS (ppm)",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextSecondary
            )
        }

        OutlinedTextField(
            value = waterPpm,
            onValueChange = { raw -> onValueChange(WaterPpmHelper.sanitizeInput(raw)) },
            singleLine = true,
            placeholder = {
                Text(
                    text = if (isEspresso) "Optional · e.g. 120" else "Optional · e.g. 60",
                    fontSize = 12.sp,
                    color = CoffeeTextMuted
                )
            },
            suffix = {
                Text(
                    text = "ppm",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    fontWeight = FontWeight.Medium
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(
                fontSize = 13.sp,
                color = CoffeeText,
                fontWeight = FontWeight.Medium
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(fieldTestTag)
        )

        if (hint != null) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = hintColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, hintColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag(hintTestTag)
            ) {
                Text(
                    text = hint.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = hintColor,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        } else {
            Text(
                text = WaterPpmHelper.baselineGuideText(isEspresso = isEspresso),
                fontSize = 10.sp,
                color = CoffeeTextMuted,
                lineHeight = 14.sp,
                modifier = Modifier.testTag(hintTestTag)
            )
        }

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 5.dp)
                .semantics(mergeDescendants = true) {}
                .testTag(infoTestTag)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = CoffeeTextMuted,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(12.dp)
            )
            Text(
                text = WaterPpmGuide.INFO_TEXT,
                fontSize = 10.sp,
                color = CoffeeTextMuted,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
fun WaterPpmEditDialog(
    initialValue: String,
    isEspresso: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_edit_water_ppm"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WaterDrop,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Water TDS (ppm)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            }
        },
        text = {
            WaterPpmInputSection(
                waterPpm = draft,
                isEspresso = isEspresso,
                onValueChange = { draft = it },
                fieldTestTag = "input_dialog_water_ppm",
                hintTestTag = "hint_dialog_water_ppm",
                infoTestTag = "info_dialog_water_ppm"
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(WaterPpmHelper.normalizeForStorage(draft)) },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_water_ppm")
            ) {
                Text("Save", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (draft.isNotEmpty()) {
                    TextButton(
                        onClick = { onSave("") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_clear_water_ppm")
                    ) {
                        Text("Clear", color = CoffeeTextMuted)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = CoffeeTextSecondary)
                }
            }
        }
    )
}
