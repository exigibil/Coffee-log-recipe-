package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.formatStopwatchWholeSeconds
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning

@Composable
internal fun CoffeeAppHeaderBar(
    searchQuery: String,
    syncStatus: SyncStatus,
    syncCheckState: SyncCheckState,
    storageLocation: StorageLocation,
    pendingChangesCount: Int,
    stopwatchState: BrewStopwatchState,
    onSearchQueryChange: (String) -> Unit,
    onOpenBaristaChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenAddCoffee: () -> Unit,
    onOpenStopwatch: () -> Unit,
    onOpenInfoMenu: () -> Unit,
    onOpenBrewAnalysis: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.coffee_logo),
                    contentDescription = "Coffee Log Logo",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Coffee Log",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onOpenBaristaChat,
                    shape = RoundedCornerShape(999.dp),
                    color = CoffeePrimary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .testTag("btn_barista_chat")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_barista),
                            contentDescription = stringResource(id = R.string.barista_chat_cd),
                            tint = CoffeePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                val indicatorColor = when {
                    syncCheckState is SyncCheckState.AttentionNeeded && storageLocation == StorageLocation.FIREBASE -> CoffeeWarning
                    syncStatus == SyncStatus.SYNCED -> CoffeeSuccess
                    syncStatus == SyncStatus.PENDING_CHANGES -> CoffeeWarning
                    syncStatus == SyncStatus.SYNCING -> CoffeePrimary
                    else -> CoffeeTextMuted
                }
                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(999.dp),
                    color = CoffeeSurface,
                    border = BorderStroke(1.dp, CoffeeBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_settings")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(indicatorColor)
                        )
                        Text(
                            text = when (syncStatus) {
                                SyncStatus.SYNCED -> "Settings"
                                SyncStatus.PENDING_CHANGES -> if (pendingChangesCount > 0) "Settings ($pendingChangesCount)" else "Settings"
                                SyncStatus.SYNCING -> "Syncing…"
                                SyncStatus.OFFLINE -> "Settings"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeText
                        )
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings & Sync Status",
                            modifier = Modifier.size(16.dp),
                            tint = CoffeePrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    color = CoffeeText,
                    textAlign = TextAlign.Start
                ),
                cursorBrush = SolidColor(CoffeePrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("search_input"),
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CoffeeSurface, RoundedCornerShape(10.dp))
                            .border(1.dp, if (searchQuery.isNotBlank()) CoffeePrimary else CoffeeBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = if (searchQuery.isNotBlank()) CoffeePrimary else CoffeeTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search coffee, roasters, notes…",
                                    color = CoffeeTextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                            innerTextField()
                        }
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = CoffeeTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            )

            Surface(
                onClick = onOpenCommunity,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("btn_community_near_search"),
                shape = RoundedCornerShape(10.dp),
                color = CoffeeSurface,
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = "Community Recipes",
                        tint = CoffeePrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Community",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val navScrollState = rememberScrollState()
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = CoffeeSurfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(navScrollState)
                            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onOpenAddCoffee,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_add_coffee")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeOnPrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        val timerActive = stopwatchState.isRunning || stopwatchState.elapsedMs > 0L
                        Button(
                            onClick = onOpenStopwatch,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerActive) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (timerActive) CoffeePrimary else CoffeeBorder
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("btn_brew_stopwatch")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Brew Stopwatch",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (timerActive) formatStopwatchWholeSeconds(stopwatchState.elapsedMs) else "Timer",
                                color = if (timerActive) CoffeePrimary else CoffeeText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = onOpenInfoMenu,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurface),
                            border = BorderStroke(1.dp, CoffeeBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_info_compass")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = "The Espresso Compass & Info Menu",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Info", color = CoffeeText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = onOpenBrewAnalysis,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurface),
                            border = BorderStroke(1.dp, CoffeeBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("btn_brew_analysis")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = "Brew Analysis Scatter Plot",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Analysis", color = CoffeeText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }

                    if (navScrollState.value > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(18.dp)
                                .height(44.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(CoffeeSurfaceVariant, Color.Transparent)
                                    )
                                )
                        )
                    }

                    if (navScrollState.canScrollForward) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(22.dp)
                                .height(44.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, CoffeeSurfaceVariant)
                                    )
                                )
                        )
                    }
                }

                if (navScrollState.maxValue > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 4.dp)
                            .width(42.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(CoffeeBorder.copy(alpha = 0.6f))
                    ) {
                        val scrollFraction = (navScrollState.value.toFloat() / navScrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(18.dp)
                                .offset(x = (scrollFraction * 24.dp.value).dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(CoffeePrimary)
                        )
                    }
                }
            }
        }
    }
}
