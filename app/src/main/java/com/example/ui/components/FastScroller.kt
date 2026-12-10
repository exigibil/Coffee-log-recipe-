package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Interactive fast-scroller for LazyColumn lists.
 * Allows scrubbing rapidly through the list while displaying a prominent section bubble
 * showing the first letter of the active sorting type (e.g., Roaster, Origin, Region).
 */
@Composable
fun FastScroller(
    state: LazyListState,
    itemCount: Int,
    getSectionTitle: (Int) -> String,
    modifier: Modifier = Modifier
) {
    if (itemCount <= 1) return

    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    var showBubbleManually by remember { mutableStateOf(false) }

    // Auto-hide bubble shortly after drag release
    LaunchedEffect(isDragging) {
        if (!isDragging) {
            delay(800)
            showBubbleManually = false
        } else {
            showBubbleManually = true
        }
    }

    // Determine current scroll progress accurately across viewport + content bounds
    val currentScrollProgress by remember(state, itemCount) {
        derivedStateOf {
            val info = state.layoutInfo
            val total = info.totalItemsCount.coerceAtLeast(itemCount)
            val visible = info.visibleItemsInfo
            if (total <= 1 || visible.isEmpty()) {
                0f
            } else if (!state.canScrollBackward) {
                0f
            } else if (!state.canScrollForward) {
                1f
            } else {
                val avgItemSize = visible.sumOf { it.size }.toFloat() / visible.size.toFloat()
                val spacing = info.mainAxisItemSpacing.toFloat()
                val step = (avgItemSize + spacing).coerceAtLeast(1f)
                val totalContentHeight = (step * total - spacing).coerceAtLeast(1f)
                val viewportHeight = (
                    info.viewportEndOffset - info.viewportStartOffset -
                        info.beforeContentPadding - info.afterContentPadding
                    ).toFloat().coerceAtLeast(1f)
                val maxScroll = (totalContentHeight - viewportHeight).coerceAtLeast(1f)
                val scrolled = (state.firstVisibleItemIndex * step + state.firstVisibleItemScrollOffset.toFloat())
                    .coerceAtLeast(0f)
                (scrolled / maxScroll).coerceIn(0f, 1f)
            }
        }
    }

    val effectiveProgress = if (isDragging) dragProgress else currentScrollProgress

    // Calculate active item index and letter
    val activeIndex = remember(effectiveProgress, itemCount) {
        (effectiveProgress * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
    }

    val activeSectionTitle = remember(activeIndex) {
        getSectionTitle(activeIndex)
    }

    val activeFirstLetter = remember(activeSectionTitle) {
        val trimmed = activeSectionTitle.trim()
        if (trimmed.isNotEmpty()) {
            trimmed.first().uppercaseChar().toString()
        } else {
            "#"
        }
    }

    val thumbAlpha by animateFloatAsState(
        targetValue = if (isDragging || state.isScrollInProgress) 1f else 0.45f,
        animationSpec = tween(200),
        label = "thumb_alpha"
    )

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 4.dp,
        animationSpec = tween(150),
        label = "thumb_width"
    )

    BoxWithConstraints(
        modifier = modifier
            .width(24.dp) // Kept inside right scroll gutter without overlapping card controls
            .fillMaxHeight()
    ) {
        val density = LocalDensity.current
        val maxHeightPx = constraints.maxHeight.toFloat()
        val thumbHeightDp = 48.dp
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
        val maxTravelPx = (maxHeightPx - thumbHeightPx).coerceAtLeast(1f)

        val thumbOffsetYPx = (effectiveProgress * maxTravelPx).coerceIn(0f, maxTravelPx)
        val thumbOffsetYDp = with(density) { thumbOffsetYPx.toDp() }

        fun scrollToProgress(progress: Float) {
            val clamped = progress.coerceIn(0f, 1f)
            dragProgress = clamped
            coroutineScope.launch {
                val totalLayoutItems = state.layoutInfo.totalItemsCount.coerceAtLeast(itemCount)
                if (clamped >= 0.96f) {
                    state.scrollToItem((totalLayoutItems - 1).coerceAtLeast(0), 100_000)
                } else {
                    val targetIdx = (clamped * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
                    state.scrollToItem(targetIdx)
                }
            }
        }

        // Touch gesture detector across the full touch area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(itemCount, maxTravelPx) {
                    detectTapGestures(
                        onPress = { offset ->
                            isDragging = true
                            scrollToProgress(offset.y / maxHeightPx)
                            tryAwaitRelease()
                            isDragging = false
                        }
                    )
                }
                .pointerInput(itemCount, maxTravelPx) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            scrollToProgress(offset.y / maxHeightPx)
                        },
                        onDragEnd = {
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            scrollToProgress(change.position.y / maxHeightPx)
                        }
                    )
                }
        ) {
            // Background subtle track line
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(1.dp))
            )

            // Scroller Thumb
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 3.dp)
                    .offset(y = thumbOffsetYDp)
                    .width(thumbWidth)
                    .size(width = thumbWidth, height = thumbHeightDp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(CoffeePrimary.copy(alpha = thumbAlpha))
            )

            // First-letter Floating Section Bubble (displayed to the left of the thumb)
            AnimatedVisibility(
                visible = isDragging || showBubbleManually,
                enter = fadeIn(tween(120)) + scaleIn(tween(120)),
                exit = fadeOut(tween(200)) + scaleOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        // Keep bubble vertically centered on thumb, clamped inside screen
                        val bubbleHeightPx = with(density) { 60.dp.toPx() }
                        val clampedY = (thumbOffsetYPx + (thumbHeightPx / 2) - (bubbleHeightPx / 2))
                            .coerceIn(8f, (maxHeightPx - bubbleHeightPx - 8f).coerceAtLeast(0f))
                        IntOffset(x = with(density) { (-48).dp.roundToPx() }, y = clampedY.roundToInt())
                    }
            ) {
                Box(
                    modifier = Modifier
                        .shadow(elevation = 10.dp, shape = RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .background(CoffeePrimary)
                        .border(1.5.dp, CoffeeBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = activeFirstLetter,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = CoffeeBackground,
                            textAlign = TextAlign.Center
                        )
                        if (activeSectionTitle.isNotBlank()) {
                            Text(
                                text = activeSectionTitle,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeBackground.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
