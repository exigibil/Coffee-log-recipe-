package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeTextMuted

@Composable
internal fun ShotHeaderPill(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    fontWeight: FontWeight,
    tag: String
) {
    Box(
        modifier = Modifier
            .background(backgroundColor, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .semantics(mergeDescendants = true) {}
            .testTag(tag)
    ) {
        Text(
            text = text,
            fontSize = 9.5.sp,
            fontWeight = fontWeight,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ShotPairedParamChip(
    label: String,
    targetText: String,
    resultText: String,
    resultColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(CoffeeSurface.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.5.dp)
    ) {
        Text(
            text = label,
            fontSize = 7.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.3.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = targetText,
                fontSize = 9.sp,
                lineHeight = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                color = CoffeeTextMuted,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "→",
                fontSize = 8.5.sp,
                lineHeight = 11.5.sp,
                color = CoffeeTextMuted,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = resultText,
                fontSize = 10.sp,
                lineHeight = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = resultColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun ShotSingleParamChip(
    label: String,
    valueText: String,
    valueColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(CoffeeSurface.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.5.dp)
    ) {
        Text(
            text = label,
            fontSize = 7.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.3.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = valueText,
            fontSize = 10.sp,
            lineHeight = 11.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun ShotCompactInlineChip(
    label: String,
    valueText: String,
    valueColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .background(CoffeeSurface.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = label,
            fontSize = 7.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = valueText,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
