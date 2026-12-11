package com.example.ui.dialogs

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.StopwatchBrewType
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun StopwatchDialogHeader(
    state: BrewStopwatchState,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CoffeePrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Brew & Extraction Stopwatch",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (state.isRunning) {
                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("badge_stopwatch_screen_on")
                        ) {
                            Text(
                                text = "Screen awake",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeePrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Text(
                    text = if (!state.brewType.isEspresso)
                        "${state.brewType.displayName} · ${state.pourCount} prepared pour${if (state.pourCount > 1) "s" else ""} · Target ${state.targetWaterSumMl} ml"
                    else
                        "Espresso KPI targets, timer & dial-in guide",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_stopwatch")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close Stopwatch",
                tint = CoffeeTextSecondary
            )
        }
    }
}

@Composable
internal fun StopwatchModeAndTypeBar(
    state: BrewStopwatchState,
    onSelectMode: (BrewStopwatchMode) -> Unit,
    onSelectBrewType: (StopwatchBrewType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BrewStopwatchMode.entries.forEach { modeOption ->
                val selected = state.mode == modeOption
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) CoffeePrimary else Color.Transparent)
                        .clickable { onSelectMode(modeOption) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag(
                            if (modeOption == BrewStopwatchMode.POUR_OVER) "tab_stopwatch_pourover"
                            else "tab_stopwatch_espresso"
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (modeOption == BrewStopwatchMode.POUR_OVER) Icons.Default.WaterDrop else Icons.Default.LocalCafe,
                        contentDescription = null,
                        tint = if (selected) CoffeeOnPrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (modeOption == BrewStopwatchMode.POUR_OVER) "Brew" else "Espresso",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) CoffeeOnPrimary else CoffeeText,
                        maxLines = 1
                    )
                }
            }
        }

        if (state.mode == BrewStopwatchMode.POUR_OVER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StopwatchBrewType.entries.filter { !it.isEspresso }.forEach { type ->
                    val isSelected = state.brewType == type
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurface)
                            .border(
                                1.dp,
                                if (isSelected) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectBrewType(type) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("chip_brew_type_${type.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = type.displayName,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) CoffeePrimary else CoffeeTextSecondary,
                            softWrap = false,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

