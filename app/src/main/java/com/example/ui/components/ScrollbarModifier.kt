package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CoffeePrimary

/**
 * Draws a smooth, proportional scrollbar alongside a [LazyListState].
 * Renders a subtle track and an interactive thumb that moves with the scroll position.
 */
fun Modifier.lazyListScrollbar(
    state: LazyListState,
    color: Color? = null,
    width: Dp = 4.dp
): Modifier = this.composed {
    val resolvedColor = color ?: CoffeePrimary
    val isScrolling = state.isScrollInProgress
    val alpha by animateFloatAsState(
        targetValue = if (isScrolling) 0.85f else 0.4f,
        animationSpec = tween(durationMillis = 200),
        label = "scrollbar_alpha"
    )

    drawWithContent {
        drawContent()

        val layoutInfo = state.layoutInfo
        val totalItems = layoutInfo.totalItemsCount
        if (totalItems <= 0) return@drawWithContent

        val visibleItems = layoutInfo.visibleItemsInfo
        if (visibleItems.isEmpty()) return@drawWithContent

        val firstVisible = visibleItems.first().index
        val visibleCount = visibleItems.size
        if (visibleCount >= totalItems) return@drawWithContent // All items fit on screen

        val viewportHeight = size.height
        val widthPx = width.toPx()
        val trackX = size.width - widthPx - 2.dp.toPx()

        // Subtle background track
        drawRoundRect(
            color = resolvedColor.copy(alpha = 0.12f),
            topLeft = Offset(trackX, 0f),
            size = Size(widthPx, viewportHeight),
            cornerRadius = CornerRadius(widthPx / 2, widthPx / 2)
        )

        // Active thumb
        val minThumbHeight = 36.dp.toPx()
        val thumbHeight = ((visibleCount.toFloat() / totalItems.toFloat()) * viewportHeight)
            .coerceAtLeast(minThumbHeight)
            .coerceAtMost(viewportHeight)

        val maxOffset = viewportHeight - thumbHeight
        val denominator = (totalItems - visibleCount).toFloat().coerceAtLeast(1f)
        val scrollProgress = (firstVisible.toFloat() / denominator).coerceIn(0f, 1f)
        val thumbOffset = scrollProgress * maxOffset

        drawRoundRect(
            color = resolvedColor.copy(alpha = alpha),
            topLeft = Offset(trackX, thumbOffset),
            size = Size(widthPx, thumbHeight),
            cornerRadius = CornerRadius(widthPx / 2, widthPx / 2)
        )
    }
}
