package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.ParsedLensResult
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun CameraScannerOverlay(
    parsedResult: ParsedLensResult,
    isTorchEnabled: Boolean,
    onToggleTorch: () -> Unit,
    onSaveToLog: () -> Unit,
    onOpenDetails: () -> Unit,
    onCloseCamera: (() -> Unit)? = null,
    rawOcrText: String = parsedResult.rawText,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    var showRawOcr by remember { mutableStateOf(false) }
    val hasAnyDetectedData = parsedResult.hasAnyDetectedData()

    val subtitleParts = remember(parsedResult) {
        buildList {
            if (parsedResult.roaster.isNotBlank()) add("Roaster: ${parsedResult.roaster}")
            if (parsedResult.process.isNotBlank()) add(parsedResult.process)
            if (parsedResult.roast.isNotBlank()) add(parsedResult.roast)
        }.joinToString(" · ")
    }

    val originDisplay = remember(parsedResult) {
        when {
            parsedResult.originCountry.isNotBlank() && parsedResult.originZone.isNotBlank() ->
                "${parsedResult.originCountry} · ${parsedResult.originZone}"
            parsedResult.origin.isNotBlank() -> parsedResult.origin
            else -> parsedResult.originCountry.ifBlank { parsedResult.originZone }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("camera_scanner_overlay")
    ) {
        ViewfinderBracketsOverlay(alphaAnim = alphaAnim)

        ScannerTopControlsBar(
            hasAnyDetectedData = hasAnyDetectedData,
            rawOcrText = rawOcrText,
            showRawOcr = showRawOcr,
            isTorchEnabled = isTorchEnabled,
            onToggleRawOcr = { showRawOcr = !showRawOcr },
            onToggleTorch = onToggleTorch,
            onCloseCamera = onCloseCamera,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    color = Color(0xF21C1814),
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                )
                .border(
                    width = 1.dp,
                    color = CoffeeBorder,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                )
                .padding(12.dp)
        ) {
            AnimatedVisibility(visible = showRawOcr && rawOcrText.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .background(CoffeeBackground, RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .testTag("overlay_raw_ocr_box")
                ) {
                    Text(
                        text = "RAW OCR TEXT",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = rawOcrText,
                        fontSize = 10.sp,
                        color = CoffeeTextSecondary,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 80.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalCafe,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = parsedResult.name.ifBlank {
                                if (hasAnyDetectedData) "Coffee Label Detected" else "Point camera at coffee bag"
                            },
                            color = CoffeeText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitleParts.isNotBlank()) {
                            Text(
                                text = subtitleParts,
                                color = CoffeePrimary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenDetails,
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("btn_overlay_tweak"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = SolidColor(CoffeeBorder)
                    )
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeeTextSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tweak", fontSize = 11.sp, color = CoffeeTextSecondary)
                }
            }

            if (originDisplay.isNotBlank() || parsedResult.variety.isNotBlank() || parsedResult.altitude.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (originDisplay.isNotBlank()) {
                        OverlayMetaTag(text = originDisplay, modifier = Modifier.weight(1f, fill = false))
                    }
                    if (parsedResult.variety.isNotBlank()) {
                        OverlayMetaTag(text = parsedResult.variety, modifier = Modifier.weight(1f, fill = false))
                    }
                    if (parsedResult.altitude.isNotBlank()) {
                        OverlayMetaTag(text = parsedResult.altitude)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OverlayDataBadge(
                    label = "GRAMS",
                    value = if (parsedResult.dose.isNotBlank()) "${parsedResult.dose}g" else "—",
                    isActive = parsedResult.dose.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    subLabel = "17–20g"
                )
                OverlayDataBadge(
                    label = "YIELD",
                    value = if (parsedResult.yieldMl.isNotBlank()) "${parsedResult.yieldMl}ml" else "—",
                    isActive = parsedResult.yieldMl.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    subLabel = "35–40ml"
                )
                OverlayDataBadge(
                    label = "GRIND",
                    value = if (parsedResult.grindSetting.isNotBlank()) parsedResult.grindSetting else "—",
                    isActive = parsedResult.grindSetting.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    subLabel = if (parsedResult.grinderType == "Upgrade") "Upgraded" else "0.1–30.0"
                )
                OverlayDataBadge(
                    label = "TIME",
                    value = if (parsedResult.time.isNotBlank()) "${parsedResult.time}s" else "—",
                    isActive = parsedResult.time.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    subLabel = "22–40s"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onSaveToLog,
                enabled = hasAnyDetectedData,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_overlay_save_to_log"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoffeePrimary,
                    disabledContainerColor = CoffeeBorder.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    tint = if (hasAnyDetectedData) CoffeeBackground else CoffeeTextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasAnyDetectedData) "Save to Log" else "No Label Data Yet",
                    color = if (hasAnyDetectedData) CoffeeBackground else CoffeeTextMuted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
