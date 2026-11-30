package com.example.ui.components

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun ViewfinderBracketsOverlay(alphaAnim: Float) {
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
}

@Composable
internal fun ScannerTopControlsBar(
    hasAnyDetectedData: Boolean,
    rawOcrText: String,
    showRawOcr: Boolean,
    isTorchEnabled: Boolean,
    onToggleRawOcr: () -> Unit,
    onToggleTorch: () -> Unit,
    onCloseCamera: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .background(color = Color(0xE61E1A14), shape = RoundedCornerShape(999.dp))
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

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (rawOcrText.isNotBlank()) {
                IconButton(
                    onClick = onToggleRawOcr,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xE61E1A14), CircleShape)
                        .border(1.dp, if (showRawOcr) CoffeePrimary else CoffeeBorder, CircleShape)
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
}

@Composable
internal fun OverlayMetaTag(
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
