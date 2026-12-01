package com.example.ui.dialogs

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun BrewGuideCard(
    guide: BrewRecipeGuide,
    index: Int,
    onUsePreset: (BrewGuidePreset) -> Unit
) {
    val context = LocalContext.current

    fun openSafeUrl(rawUrl: String) {
        if (!isAllowedManualHttpUrl(rawUrl)) {
            Toast.makeText(context, "Only http/https manual links are allowed", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl.trim()))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open manual link", Toast.LENGTH_SHORT).show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brew_guide_card_$index"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (guide.useSnapLogo) {
                        Snap029LogoBadge(
                            width = 36.dp,
                            height = 26.dp,
                            numberFontSize = 10.sp,
                            modifier = Modifier.testTag("snap_029_badge_card")
                        )
                    } else {
                        Text(text = guide.iconEmoji, fontSize = 20.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = guide.method,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CoffeeText
                    )
                }

                Box(
                    modifier = Modifier
                        .background(CoffeePrimary.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = guide.badge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }

            if (guide.intro.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = guide.intro,
                    fontSize = 11.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            BrewGuideParamsBox(guide = guide)

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Step-by-Step Procedure:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            guide.steps.forEachIndexed { idx, step ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .background(CoffeeSurfaceVariant, CircleShape)
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = step,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                    .border(1.dp, CoffeePrimary.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .padding(8.dp)
            ) {
                Text(
                    text = "💡 Pro Tip: ${guide.proTips}",
                    fontSize = 11.sp,
                    color = CoffeePrimary,
                    lineHeight = 15.sp
                )
            }

            if (guide.sourceName.isNotBlank() || guide.manualUrl.isNotBlank() || guide.preset != null) {
                Spacer(modifier = Modifier.height(10.dp))
                BrewGuideFooterActions(
                    guide = guide,
                    index = index,
                    onOpenManual = { openSafeUrl(guide.manualUrl) },
                    onUsePreset = { guide.preset?.let(onUsePreset) }
                )
            }
        }
    }
}

@Composable
private fun BrewGuideParamsBox(guide: BrewRecipeGuide) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        GuideParamRow(label = "⚖️ Brew Ratio", value = guide.ratio, isBold = true)
        GuideParamRow(label = "☕ Coffee Dose", value = guide.dose)
        GuideParamRow(label = "💧 Brew Water", value = guide.water)
        GuideParamRow(label = "⏱️ Brew Time", value = guide.time)
        GuideParamRow(label = "🌡️ Temperature", value = guide.temp)
        GuideParamRow(label = "⚙️ Grind Size", value = guide.grindSize)
        GuideParamRow(label = "🎯 Target Output", value = guide.targetYield)
    }
}

@Composable
private fun GuideParamRow(label: String, value: String, isBold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 11.sp, color = CoffeeTextMuted)
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
            color = if (isBold) CoffeePrimary else CoffeeText
        )
    }
}

@Composable
private fun BrewGuideFooterActions(
    guide: BrewRecipeGuide,
    index: Int,
    onOpenManual: () -> Unit,
    onUsePreset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (guide.sourceName.isNotBlank()) {
            Text(
                text = "Source: ${guide.sourceName}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText
            )
        }
        if (guide.manualUrl.isNotBlank()) {
            Text(
                text = guide.manualUrl,
                fontSize = 11.sp,
                color = CoffeePrimary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clickable(enabled = isAllowedManualHttpUrl(guide.manualUrl), onClick = onOpenManual)
                    .padding(vertical = 2.dp)
                    .testTag("link_brew_guide_manual_$index")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (guide.manualUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = onOpenManual,
                    enabled = isAllowedManualHttpUrl(guide.manualUrl),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_brew_manual_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInBrowser,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Open manual",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1
                    )
                }
            }
            if (guide.preset != null) {
                Button(
                    onClick = onUsePreset,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_use_brew_guide_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Use this recipe",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeOnPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun Snap029LogoBadge(
    width: Dp,
    height: Dp,
    numberFontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val stripeColors = remember {
        listOf(
            Color(0xFF4A1822),
            Color(0xFFC2282B),
            Color(0xFFE0641B),
            Color(0xFFF0B41C)
        )
    }
    val innerBandPadding = height * 0.32f
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFF3EFE6))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .semantics { contentDescription = "SNAP 029 logo" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeWidth = size.minDimension * 0.08f
            val baseRadius = size.minDimension * 0.34f
            stripeColors.forEachIndexed { idx, color ->
                val offset = (idx + 0.5f) * stripeWidth
                val cornerR = (baseRadius - offset).coerceAtLeast(stripeWidth * 0.5f)
                val path = Path().apply {
                    moveTo(offset, -1f)
                    lineTo(offset, size.height - offset - cornerR)
                    quadraticTo(offset, size.height - offset, offset + cornerR, size.height - offset)
                    lineTo(size.width + 1f, size.height - offset)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = stripeWidth + 0.5f, cap = StrokeCap.Butt)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = innerBandPadding, bottom = innerBandPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "029",
                fontSize = numberFontSize,
                lineHeight = numberFontSize,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1F1A18),
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
