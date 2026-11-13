package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.ui.theme.CoffeeSuccess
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

    // Lock status depends on ANY detected coffee or recipe data (not recipe numbers alone)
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
        // 1. Viewfinder Corner Brackets Overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 3.dp.toPx()
            val cornerLength = 32.dp.toPx()
            val bracketColor = Color(0xFFC9A876).copy(alpha = alphaAnim)

            val marginH = size.width * 0.10f
            val marginV = size.height * 0.12f
            val boxLeft = marginH
            val boxTop = marginV
            val boxRight = size.width - marginH
            val boxBottom = size.height - marginV

            drawPath(
                path = Path().apply {
                    moveTo(boxLeft, boxTop + cornerLength)
                    lineTo(boxLeft, boxTop)
                    lineTo(boxLeft + cornerLength, boxTop)
                },
                color = bracketColor,
                style = Stroke(width = strokeWidth)
            )
            drawPath(
                path = Path().apply {
                    moveTo(boxRight - cornerLength, boxTop)
                    lineTo(boxRight, boxTop)
                    lineTo(boxRight, boxTop + cornerLength)
                },
                color = bracketColor,
                style = Stroke(width = strokeWidth)
            )
            drawPath(
                path = Path().apply {
                    moveTo(boxLeft, boxBottom - cornerLength)
                    lineTo(boxLeft, boxBottom)
                    lineTo(boxLeft + cornerLength, boxBottom)
                },
                color = bracketColor,
                style = Stroke(width = strokeWidth)
            )
            drawPath(
                path = Path().apply {
                    moveTo(boxRight - cornerLength, boxBottom)
                    lineTo(boxRight, boxBottom)
                    lineTo(boxRight, boxBottom - cornerLength)
                },
                color = bracketColor,
                style = Stroke(width = strokeWidth)
            )
        }

        // 2. Top Controls & Status Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live Status Pill
            Box(
                modifier = Modifier
                    .background(
                        color = Color(0xE61E1A14),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (hasAnyDetectedData) CoffeeSuccess else CoffeePrimary,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("overlay_status_pill")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (hasAnyDetectedData) CoffeeSuccess else CoffeePrimary,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasAnyDetectedData) "Label Data Locked" else "Scanning Label…",
                        color = CoffeeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Top Right Action Buttons: Raw OCR, Torch, Close
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (rawOcrText.isNotBlank()) {
                    IconButton(
                        onClick = { showRawOcr = !showRawOcr },
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xE61E1A14), CircleShape)
                            .border(
                                1.dp,
                                if (showRawOcr) CoffeePrimary else CoffeeBorder,
                                CircleShape
                            )
                            .testTag("btn_overlay_raw_ocr")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = "View Raw OCR Text",
                            tint = if (showRawOcr) CoffeePrimary else CoffeeTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xE61E1A14), CircleShape)
                        .border(1.dp, CoffeeBorder, CircleShape)
                        .testTag("btn_overlay_torch")
                ) {
                    Icon(
                        imageVector = if (isTorchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = "Torch",
                        tint = if (isTorchEnabled) CoffeePrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (onCloseCamera != null) {
                    IconButton(
                        onClick = onCloseCamera,
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xE61E1A14), CircleShape)
                            .border(1.dp, CoffeeBorder, CircleShape)
                            .testTag("btn_overlay_close_camera")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Camera",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 3. Bottom Overlay Card: Detected Metadata + Recipe Numbers + Raw OCR Toggle + "Save to Log"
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
            // Optional collapsible Raw OCR text box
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

            // Detected Coffee Name & Subtitle (Roaster / Process / Roast)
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

            // Origin, Variety & Altitude Metadata Pills
            if (originDisplay.isNotBlank() || parsedResult.variety.isNotBlank() || parsedResult.altitude.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (originDisplay.isNotBlank()) {
                        OverlayMetaTag(
                            text = originDisplay,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (parsedResult.variety.isNotBlank()) {
                        OverlayMetaTag(
                            text = parsedResult.variety,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (parsedResult.altitude.isNotBlank()) {
                        OverlayMetaTag(text = parsedResult.altitude)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4 Highlighted Field Badges (Grams, ml, grind, seconds)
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

            // Prominent 'Save to Log' Button (Disabled when nothing has been detected)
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

@Composable
private fun OverlayMetaTag(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0x33C9A876), RoundedCornerShape(6.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = CoffeeText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OverlayDataBadge(
    label: String,
    value: String,
    isActive: Boolean,
    subLabel: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                color = if (isActive) Color(0x33C9A876) else Color(0x4025211B),
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                width = 1.dp,
                color = if (isActive) CoffeePrimary else CoffeeBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) CoffeePrimary else CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) Color.White else CoffeeTextMuted
            )
            Text(
                text = subLabel,
                fontSize = 8.sp,
                color = if (isActive) CoffeePrimary.copy(alpha = 0.8f) else CoffeeTextMuted,
                maxLines = 1
            )
        }
    }
}
