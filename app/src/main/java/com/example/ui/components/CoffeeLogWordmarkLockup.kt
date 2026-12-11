package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeWordmarkFontFamily
import com.example.ui.theme.PlusJakartaSansFamily
import kotlin.math.max

private const val SUBTITLE_TEXT = "ROASTER & RECIPE JOURNAL"

@Composable
internal fun CoffeeLogWordmarkLockup(
    wordmarkAccent: Color,
    modifier: Modifier = Modifier,
    centerInAvailableSpace: Boolean = true,
    preferredTitleSizesSp: List<Float> = listOf(26f, 24f, 22f, 20f, 18.5f, 17f, 15.5f, 14f, 13f)
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = if (centerInAvailableSpace) Alignment.Center else Alignment.CenterStart
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        val lockupSpec = remember(maxWidthPx, density.density, density.fontScale) {
            val chosenTitleSp = preferredTitleSizesSp.firstOrNull { candidateSp ->
                val measuredTitleWidth = textMeasurer.measure(
                    text = AnnotatedString("Coffee Log"),
                    style = TextStyle(
                        fontFamily = CoffeeWordmarkFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = candidateSp.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    softWrap = false
                ).size.width
                measuredTitleWidth <= maxWidthPx - 2f
            } ?: preferredTitleSizesSp.last()

            val titleStyle = TextStyle(
                fontFamily = CoffeeWordmarkFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = chosenTitleSp.sp,
                lineHeight = (chosenTitleSp * 1.02f).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
            val titleLayout = textMeasurer.measure(
                text = AnnotatedString("Coffee Log"),
                style = titleStyle,
                maxLines = 1,
                softWrap = false
            )
            val loLayout = textMeasurer.measure(
                text = AnnotatedString("Coffee Lo"),
                style = titleStyle,
                maxLines = 1,
                softWrap = false
            )
            val titleWidthPx = titleLayout.size.width.toFloat().coerceAtMost(maxWidthPx)
            val titleHeightPx = titleLayout.size.height.toFloat()
            val titleBaselinePx = titleLayout.firstBaseline

            val subProportions = calculateWordmarkSubtextProportions(
                titleWidthPx = titleWidthPx,
                loWidthPx = loLayout.size.width.toFloat(),
                titleBaselinePx = titleBaselinePx,
                chosenTitleSp = chosenTitleSp,
                baselineOffsetPx = with(density) { (chosenTitleSp * 0.07f).sp.toPx() }
            )
            val subOffsetXPx = subProportions.offsetXPx
            val fitTargetPx = subProportions.fitWidthPx

            val initialSubSp = (chosenTitleSp * 0.27f).coerceIn(4.8f, 7.6f)
            val initialSubStyle = TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = initialSubSp.sp,
                lineHeight = (initialSubSp * 1.10f).sp,
                letterSpacing = 0.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
            val baseSubWidthPx = textMeasurer.measure(
                text = AnnotatedString(SUBTITLE_TEXT),
                style = initialSubStyle,
                maxLines = 1,
                softWrap = false
            ).size.width.toFloat().coerceAtLeast(1f)

            val finalSubSp = if (baseSubWidthPx > fitTargetPx * 0.94f) {
                (initialSubSp * ((fitTargetPx * 0.91f) / baseSubWidthPx)).coerceAtLeast(4.2f)
            } else {
                initialSubSp
            }

            val subBaseStyle = initialSubStyle.copy(
                fontSize = finalSubSp.sp,
                lineHeight = (finalSubSp * 1.10f).sp
            )
            val fittedBaseSubLayout = textMeasurer.measure(
                text = AnnotatedString(SUBTITLE_TEXT),
                style = subBaseStyle,
                maxLines = 1,
                softWrap = false
            )
            val fittedBaseSubWidthPx = fittedBaseSubLayout.size.width.toFloat()
            val subHeightPx = fittedBaseSubLayout.size.height.toFloat()

            val extraWidthPx = (fitTargetPx - fittedBaseSubWidthPx).coerceAtLeast(0f)
            val spacingSp = with(density) { (extraWidthPx / SUBTITLE_TEXT.length.toFloat()).toSp() }

            val subOffsetYPx = subProportions.offsetYPx
            val lockupHeightPx = max(titleHeightPx, subOffsetYPx + subHeightPx)

            WordmarkLockupSpec(
                titleStyle = titleStyle,
                subtitleStyle = subBaseStyle.copy(letterSpacing = spacingSp),
                exactWidthPx = titleWidthPx,
                subtitleWidthPx = fitTargetPx,
                subtitleOffsetXPx = subOffsetXPx,
                subtitleOffsetYPx = subOffsetYPx,
                totalHeightPx = lockupHeightPx
            )
        }

        Box(
            modifier = Modifier
                .width(with(density) { lockupSpec.exactWidthPx.toDp() })
                .height(with(density) { lockupSpec.totalHeightPx.toDp() })
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = CoffeeText)) { append("Coffee ") }
                    withStyle(SpanStyle(color = wordmarkAccent)) { append("Log") }
                },
                style = lockupSpec.titleStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .width(with(density) { lockupSpec.exactWidthPx.toDp() })
                    .testTag("text_brand_title")
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = with(density) { lockupSpec.subtitleOffsetXPx.toDp() },
                        top = with(density) { lockupSpec.subtitleOffsetYPx.toDp() }
                    )
            ) {
                Text(
                    text = SUBTITLE_TEXT,
                    style = lockupSpec.subtitleStyle,
                    color = CoffeeText.copy(alpha = 0.88f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .width(with(density) { lockupSpec.subtitleWidthPx.toDp() })
                        .testTag("text_brand_subtitle")
                )
            }
        }
    }
}

internal data class WordmarkSubtextProportions(
    val offsetXPx: Float,
    val offsetYPx: Float,
    val fitWidthPx: Float,
    val rightLimitPx: Float
)

internal fun calculateWordmarkSubtextProportions(
    titleWidthPx: Float,
    loWidthPx: Float,
    titleBaselinePx: Float,
    chosenTitleSp: Float,
    baselineOffsetPx: Float
): WordmarkSubtextProportions {
    // Reference proportions: subtext indents ~3.5% past left edge of 'C' and finishes cleanly beside 'g' loop (~88.5% of title width)
    val offsetXPx = titleWidthPx * 0.035f
    val rightLimitPx = (loWidthPx + (titleWidthPx - loWidthPx) * 0.04f)
        .coerceIn(titleWidthPx * 0.855f, titleWidthPx * 0.905f)
    val fitWidthPx = (rightLimitPx - offsetXPx).coerceAtLeast(1f)
    val offsetYPx = (titleBaselinePx + baselineOffsetPx.coerceAtLeast(chosenTitleSp * 0.05f)).coerceAtLeast(0f)
    return WordmarkSubtextProportions(
        offsetXPx = offsetXPx,
        offsetYPx = offsetYPx,
        fitWidthPx = fitWidthPx,
        rightLimitPx = rightLimitPx
    )
}

private data class WordmarkLockupSpec(
    val titleStyle: TextStyle,
    val subtitleStyle: TextStyle,
    val exactWidthPx: Float,
    val subtitleWidthPx: Float,
    val subtitleOffsetXPx: Float,
    val subtitleOffsetYPx: Float,
    val totalHeightPx: Float
)
