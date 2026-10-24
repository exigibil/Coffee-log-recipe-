package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

    val hasDetectedNumbers = parsedResult.dose.isNotBlank() ||
            parsedResult.yieldMl.isNotBlank() ||
            parsedResult.grindSetting.isNotBlank() ||
            parsedResult.time.isNotBlank()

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

            // Top-Left Corner
            drawPath(
                path = Path().apply {
                    moveTo(boxLeft, boxTop + cornerLength)
                    lineTo(boxLeft, boxTop)
                    lineTo(boxLeft + cornerLength, boxTop)
                },
                color = bracketColor,
                style = Stroke(width = strokeWidth)
            )

            // Top-Right Corner
            drawPath(
                path = Path().apply {
                    moveTo(boxRight - cornerLength, boxTop)
                    lineTo(boxRight, boxTop)
                    lineTo(boxRight, boxTop + cornerLength)
                },
                color = bracketColor,
                style = Stroke(width = strokeWidth)
            )

            // Bottom-Left Corner
            drawPath(
                path = Path().apply {
                    moveTo(boxLeft, boxBottom - cornerLength)
                    lineTo(boxLeft, boxBottom)
                    lineTo(boxLeft + cornerLength, boxBottom)
                },
                color = bracketColor,
                style = Stroke(width = strokeWidth)
            )

            // Bottom-Right Corner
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
                        color = if (hasDetectedNumbers) CoffeeSuccess else CoffeePrimary,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (hasDetectedNumbers) CoffeeSuccess else CoffeePrimary,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasDetectedNumbers) "Label Data Locked" else "Scanning Label…",
                        color = CoffeeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Top Right Action Buttons: Torch and Close
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

        // 3. Bottom Overlay Card: Highlighted Detected Fields + "Save to Log"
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
            // Detected Coffee Name & Roaster Header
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
                            text = parsedResult.name.ifBlank { "Coffee Label Detected" },
                            color = CoffeeText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (parsedResult.roaster.isNotBlank()) {
                            Text(
                                text = "Roaster: ${parsedResult.roaster}" +
                                        if (parsedResult.process.isNotBlank()) " · ${parsedResult.process}" else "",
                                color = CoffeePrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Tweak / Edit Button
                OutlinedButton(
                    onClick = onOpenDetails,
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("btn_overlay_tweak"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder)
                    )
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeeTextSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tweak", fontSize = 11.sp, color = CoffeeTextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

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
                    subLabel = "16–20g"
                )
                OverlayDataBadge(
                    label = "YIELD",
                    value = if (parsedResult.yieldMl.isNotBlank()) "${parsedResult.yieldMl}ml" else "—",
                    isActive = parsedResult.yieldMl.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    subLabel = "30–45ml"
                )
                OverlayDataBadge(
                    label = "GRIND",
                    value = if (parsedResult.grindSetting.isNotBlank()) parsedResult.grindSetting else "—",
                    isActive = parsedResult.grindSetting.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    subLabel = if (parsedResult.grinderType == "Upgrade") "Upgraded" else "0.1–19"
                )
                OverlayDataBadge(
                    label = "TIME",
                    value = if (parsedResult.time.isNotBlank()) "${parsedResult.time}s" else "—",
                    isActive = parsedResult.time.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    subLabel = "23–40s"
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Prominent 'Save to Log' Button
            Button(
                onClick = onSaveToLog,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("btn_overlay_save_to_log"),
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    tint = CoffeeBackground,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Save to Log",
                    color = CoffeeBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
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
