package com.example.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ProcessSelectorField
import com.example.ui.components.coffeeTextFieldColors
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

internal const val QA_PROMPT_BEST_BY_VARIETY =
    "Search my entire coffee database across all saved beans and tell me what is my best coffee by variety, comparing origins, processes, tasting notes, and logged recipes."

internal const val QA_PROMPT_BREW_FOR_COFFEE_GUIDE =
    "I want to know what brew I need for a specific coffee. Guide me by asking for its origin, variety, and process, then recommend the best brew method and recipe."

internal const val QA_PROMPT_DIFF_BREW_METHODS =
    "What are the differences between the brew methods in Coffee Log (Espresso, V60, SNAP, Chemex, Kalita Wave, AeroPress, Cold Brew, French Press) in flavor, clarity, body, grind size, and when to choose each?"

internal const val QA_PROMPT_EXPLAIN_SNAP_029 =
    "Explain the SNAP 029 pour & wait recipe and how to brew with it step by step."

internal const val QA_PROMPT_BREW_GRIND_FROM_ESPRESSO =
    "Suggest grind sizes for Brew based on my Espresso grind sizes by learning the offset from other recipes in my database where both Espresso and Brew exist on the same coffee and grinder."

internal const val QA_PROMPT_STEP_BY_STEP =
    "Help me make a brew or espresso step by step. First ask if I'm making Brew (filter/pour-over) or Espresso and which coffee/grinder I'm using, then walk me through one step at a time."

internal const val QA_PROMPT_STEP_BY_STEP_BREW =
    "Help me make a Brew (filter/pour-over) step by step. Ask which coffee, brew method, and grinder I'm using first, then guide me one step at a time."

internal const val QA_PROMPT_STEP_BY_STEP_ESPRESSO =
    "Help me pull an Espresso shot step by step. Ask which coffee, grinder, and machine I'm using first, then guide me one step at a time."

internal fun buildBrewForCoffeePrompt(origin: String, variety: String, process: String): String {
    val o = origin.trim()
    val v = variety.trim()
    val p = process.trim()
    if (o.isEmpty() && v.isEmpty() && p.isEmpty()) {
        return QA_PROMPT_BREW_FOR_COFFEE_GUIDE
    }
    return "What brew method and recipe should I use for a coffee with " +
        "Origin: ${o.ifEmpty { "unspecified" }}, " +
        "Variety: ${v.ifEmpty { "unspecified" }}, " +
        "Process: ${p.ifEmpty { "unspecified" }}? " +
        "Guide me with target method, dose, water, grind, temp, and pour steps."
}

@Composable
internal fun BaristaQaRoomDialog(
    onSelectPrompt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var expandBeanGuide by remember { mutableStateOf(false) }
    var beanOrigin by remember { mutableStateOf("") }
    var beanVariety by remember { mutableStateOf("") }
    var beanProcess by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("dialog_barista_qa_room"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Q&A Room",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText
                    )
                    Text(
                        text = "Preset questions for your AI Barista",
                        fontSize = 11.sp,
                        color = CoffeeTextMuted
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QaPresetCard(
                    title = "1. Best coffee by variety",
                    subtitle = "Search across all saved coffees in your database",
                    tag = "btn_qa_preset_0",
                    onClick = { onSelectPrompt(QA_PROMPT_BEST_BY_VARIETY) }
                )

                // Preset 2: Interactive Origin / Variety / Process coffee brew advisor
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CoffeeSurfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(
                        1.dp,
                        if (expandBeanGuide) CoffeePrimary.copy(alpha = 0.65f) else CoffeeBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp)
                                .clickable { expandBeanGuide = !expandBeanGuide }
                                .testTag("btn_qa_preset_1"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "2. What brew do I need for a coffee?",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeText
                                )
                                Text(
                                    text = "Tell the AI origin, variety & process, or let it guide you",
                                    fontSize = 10.5.sp,
                                    color = CoffeeTextSecondary
                                )
                            }
                            Icon(
                                imageVector = if (expandBeanGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle coffee details form",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(visible = expandBeanGuide) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = beanOrigin,
                                    onValueChange = { beanOrigin = it },
                                    singleLine = true,
                                    placeholder = { Text("Origin (e.g. Ethiopia Guji)", fontSize = 11.sp) },
                                    colors = coffeeTextFieldColors(containerColor = CoffeeSurface),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_qa_bean_origin")
                                )
                                OutlinedTextField(
                                    value = beanVariety,
                                    onValueChange = { beanVariety = it },
                                    singleLine = true,
                                    placeholder = { Text("Variety (e.g. Geisha, SL28)", fontSize = 11.sp) },
                                    colors = coffeeTextFieldColors(containerColor = CoffeeSurface),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_qa_bean_variety")
                                )
                                ProcessSelectorField(
                                    value = beanProcess,
                                    onValueChange = { beanProcess = it },
                                    label = "PROCESS",
                                    placeholder = "Process (e.g. Washed, Natural)",
                                    fieldTestTag = "input_qa_bean_process",
                                    containerColor = CoffeeSurface,
                                    labelFontSize = 10.sp,
                                    minHeight = 42.dp,
                                    fontSize = 12.sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onSelectPrompt(QA_PROMPT_BREW_FOR_COFFEE_GUIDE) },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, CoffeeBorder),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .testTag("btn_qa_bean_guide_me")
                                    ) {
                                        Text("Guide me", fontSize = 11.sp, color = CoffeeTextSecondary)
                                    }
                                    Button(
                                        onClick = {
                                            onSelectPrompt(
                                                buildBrewForCoffeePrompt(beanOrigin, beanVariety, beanProcess)
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 40.dp)
                                            .testTag("btn_qa_bean_submit")
                                    ) {
                                        Text(
                                            text = "Get Brew Guide",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CoffeeOnPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                QaPresetCard(
                    title = "3. Differences between brew methods",
                    subtitle = "Compare Espresso, V60, SNAP, Chemex, Kalita & AeroPress",
                    tag = "btn_qa_preset_2",
                    onClick = { onSelectPrompt(QA_PROMPT_DIFF_BREW_METHODS) }
                )

                QaPresetCard(
                    title = "4. Explain SNAP 029 recipe",
                    subtitle = "How SNAP pour stages, snaps, and wait times work",
                    tag = "btn_qa_preset_3",
                    onClick = { onSelectPrompt(QA_PROMPT_EXPLAIN_SNAP_029) }
                )

                QaPresetCard(
                    title = "5. Brew grind from Espresso grind",
                    subtitle = "Learn offset from paired Espresso + Brew on same coffee",
                    tag = "btn_qa_preset_4",
                    onClick = { onSelectPrompt(QA_PROMPT_BREW_GRIND_FROM_ESPRESSO) }
                )

                // Preset 6: Step-by-step Brew / Espresso coach
                Surface(
                    onClick = { onSelectPrompt(QA_PROMPT_STEP_BY_STEP) },
                    shape = RoundedCornerShape(10.dp),
                    color = CoffeeSurfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, CoffeeBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_qa_preset_5")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "6. Help me with a brew / espresso step by step",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeText
                                )
                                Text(
                                    text = "Live interactive guidance one step at a time",
                                    fontSize = 10.5.sp,
                                    color = CoffeeTextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectPrompt(QA_PROMPT_STEP_BY_STEP_BREW) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 36.dp)
                                    .testTag("btn_qa_step_brew")
                            ) {
                                Text("Step-by-step Brew", fontSize = 10.5.sp, color = CoffeePrimary, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = { onSelectPrompt(QA_PROMPT_STEP_BY_STEP_ESPRESSO) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 36.dp)
                                    .testTag("btn_qa_step_espresso")
                            ) {
                                Text("Step-by-step Espresso", fontSize = 10.5.sp, color = CoffeePrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_barista_qa")
            ) {
                Text("Close", color = CoffeePrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun QaPresetCard(
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = CoffeeSurfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, CoffeeBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = CoffeeTextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                tint = CoffeePrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
