package com.example.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
                        text = "Pick a clear question to ask your AI Barista",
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
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QaSectionHeader("HOW TO…")
                QaPresetCard(
                    title = "How to set up my grinder in the app?",
                    subtitle = "Settings → My Grinder & Machine, dial wheel, burrs & offset",
                    tag = "btn_qa_preset_howto_grinder",
                    onClick = { onSelectPrompt(QA_PROMPT_HOWTO_SETUP_GRINDER) }
                )
                QaPresetCard(
                    title = "How to add a coffee, scan a bag, or log a recipe?",
                    subtitle = "Using + Add, Lens Scan, or Timer",
                    tag = "btn_qa_preset_howto_add",
                    onClick = { onSelectPrompt(QA_PROMPT_HOWTO_ADD_COFFEE) }
                )
                QaPresetCard(
                    title = "How to find Brew grind from Espresso grind?",
                    subtitle = "Estimate offset from paired recipes on your same grinder",
                    tag = "btn_qa_preset_4",
                    onClick = { onSelectPrompt(QA_PROMPT_BREW_GRIND_FROM_ESPRESSO) }
                )

                QaSectionHeader("WHERE DO I FIND…")
                QaPresetCard(
                    title = "Where do I find Settings, Timer, Analysis & Guides?",
                    subtitle = "Full map of screens and buttons in Coffee Log",
                    tag = "btn_qa_preset_where_find",
                    onClick = { onSelectPrompt(QA_PROMPT_WHERE_FIND_FEATURES) }
                )
                QaPresetCard(
                    title = "Where do I find my best coffee by variety?",
                    subtitle = "Search and compare all saved beans in your database",
                    tag = "btn_qa_preset_0",
                    onClick = { onSelectPrompt(QA_PROMPT_BEST_BY_VARIETY) }
                )

                QaSectionHeader("HOW IT IS MADE (ESPRESSO, V60, SNAP…)")
                Surface(
                    onClick = { onSelectPrompt(QA_PROMPT_DIFF_BREW_METHODS) },
                    shape = RoundedCornerShape(10.dp),
                    color = CoffeeSurfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, CoffeeBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_qa_preset_2")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "How is Espresso, V60, SNAP, Chemex, Kalita… made?",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        Text(
                            text = "Tap the card to compare all methods, or pick one below",
                            fontSize = 10.5.sp,
                            color = CoffeeTextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QaMiniChip("Espresso", "btn_qa_made_espresso") { onSelectPrompt(QA_PROMPT_HOW_MADE_ESPRESSO) }
                            QaMiniChip("V60", "btn_qa_made_v60") { onSelectPrompt(QA_PROMPT_HOW_MADE_V60) }
                            QaMiniChip("SNAP 029", "btn_qa_preset_3") { onSelectPrompt(QA_PROMPT_EXPLAIN_SNAP_029) }
                            QaMiniChip("Chemex", "btn_qa_made_chemex") { onSelectPrompt(QA_PROMPT_HOW_MADE_CHEMEX) }
                            QaMiniChip("Kalita", "btn_qa_made_kalita") { onSelectPrompt(QA_PROMPT_HOW_MADE_KALITA) }
                            QaMiniChip("AeroPress", "btn_qa_made_aeropress") { onSelectPrompt(QA_PROMPT_HOW_MADE_AEROPRESS) }
                        }
                    }
                }

                // Interactive Origin / Variety / Process coffee brew advisor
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
                                    text = "How should I brew a specific coffee?",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeText
                                )
                                Text(
                                    text = "Enter origin, variety & process to get a recipe",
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
                        Text(
                            text = "How to make a brew or espresso step by step?",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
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
                                    .heightIn(min = 38.dp)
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
                                    .heightIn(min = 38.dp)
                                    .testTag("btn_qa_step_espresso")
                            ) {
                                Text("Step-by-step Espresso", fontSize = 10.5.sp, color = CoffeePrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                QaSectionHeader("HOW I DETERMINE THE TASTE")
                QaPresetCard(
                    title = "How do I determine the taste in Espresso?",
                    subtitle = "Sour, salty, bitter, dry, balanced & what to adjust",
                    tag = "btn_qa_preset_taste_espresso",
                    onClick = { onSelectPrompt(QA_PROMPT_TASTE_ESPRESSO) }
                )
                QaPresetCard(
                    title = "How do I determine the taste in Brew / Filter?",
                    subtitle = "Weak, sour, bitter, astringent, muddy & how to fix",
                    tag = "btn_qa_preset_taste_brew",
                    onClick = { onSelectPrompt(QA_PROMPT_TASTE_BREW) }
                )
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
private fun QaSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeePrimary,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun QaMiniChip(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = CoffeeSurface,
        border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.55f)),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeePrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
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
