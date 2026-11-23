package com.example.ui.dialogs

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun LensCustomModelTrainerCard(
    rawText: String,
    detectedRoastDate: String,
    detectedElevation: String,
    modelStats: CustomModelStats,
    onTrainExample: (target: CustomLabelTarget, sampleLine: String) -> Unit,
    onResetModel: () -> Unit
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var trainingSampleLine by remember { mutableStateOf("") }

    val ocrLines = remember(rawText) {
        rawText.lines()
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .take(12)
    }

    LaunchedEffect(rawText) {
        if (trainingSampleLine.isBlank() && ocrLines.isNotEmpty()) {
            trainingSampleLine = ocrLines.firstOrNull { line ->
                line.any { it.isDigit() }
            } ?: ocrLines.first()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_lens_custom_model_trainer"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp)
                    .testTag("btn_toggle_model_trainer"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ModelTraining,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "ML Kit Bag Label Trainer",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        Text(
                            text = "Trained samples: ${modelStats.totalTrainedExamples} (Roast Date ${modelStats.roastDateExamplesCount} · Elevation ${modelStats.elevationExamplesCount})",
                            fontSize = 10.sp,
                            color = CoffeeTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse trainer" else "Expand trainer",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Teach the on-device ML Kit classifier custom formats from camera scans for Roast Date and Elevation.",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 15.sp
                    )

                    if (ocrLines.isNotEmpty()) {
                        Text(
                            text = "TAP AN OCR LINE TO TRAIN:",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ocrLines.forEachIndexed { idx, line ->
                                val selected = trainingSampleLine == line
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface)
                                        .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                                        .clickable { trainingSampleLine = line }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .testTag("chip_trainer_ocr_line_$idx")
                                ) {
                                    Text(
                                        text = line,
                                        fontSize = 11.sp,
                                        color = if (selected) CoffeePrimary else CoffeeText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = trainingSampleLine,
                        onValueChange = { trainingSampleLine = it },
                        label = { Text("Label line to learn", fontSize = 11.sp) },
                        placeholder = { Text("e.g. Roasted 14 Nov 2026 or Elev. 1950 msnm", color = CoffeeTextMuted, fontSize = 11.sp) },
                        singleLine = true,
                        colors = coffeeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_trainer_sample_line")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val candidate = trainingSampleLine.trim().ifBlank { detectedRoastDate.trim() }
                                if (candidate.isNotBlank()) {
                                    onTrainExample(CustomLabelTarget.ROAST_DATE, candidate)
                                    Toast.makeText(context, "Trained Roast Date pattern ✓", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = trainingSampleLine.isNotBlank() || detectedRoastDate.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("btn_train_roast_date")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = CoffeeOnPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Train Roast Date", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CoffeeOnPrimary)
                        }

                        OutlinedButton(
                            onClick = {
                                val candidate = trainingSampleLine.trim().ifBlank { detectedElevation.trim() }
                                if (candidate.isNotBlank()) {
                                    onTrainExample(CustomLabelTarget.ELEVATION, candidate)
                                    Toast.makeText(context, "Trained Elevation pattern ✓", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = trainingSampleLine.isNotBlank() || detectedElevation.isNotBlank(),
                            border = BorderStroke(1.dp, CoffeeSuccess),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("btn_train_elevation")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Height,
                                contentDescription = null,
                                tint = CoffeeSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Train Elevation", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CoffeeSuccess)
                        }
                    }

                    if (modelStats.totalTrainedExamples > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    onResetModel()
                                    Toast.makeText(context, "Custom label model reset to baseline", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("btn_reset_custom_model")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = "Reset custom model",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset Trained Weights", fontSize = 11.sp, color = CoffeeTextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
