package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.compose.ui.unit.height
import com.example.ui.components.FastScroller
import com.example.ui.theme.CoffeeLogTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FastScrollerBubbleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleRoasters = listOf(
        "Alpha Roasters", "Bravo Coffee", "Charlie Beans", "Delta Brew", "Echo Roast",
        "Foxtrot Origins", "Guido Roasters", "Horizon Coffee", "Indigo Beans", "Juliet Roast",
        "Kilo Coffee", "Lima Roasters", "Mabo Coffee", "Niche Roasters", "Origo Coffee",
        "Pulse Beans", "Quartz Roast", "Rwanda Direct", "Square Mile", "Tango Roasters",
        "Umber Coffee", "Victor Roast", "Workshop Coffee", "Xeno Beans", "Zulu Coffee"
    )

    private fun verifyFastScrollerBubble(darkTheme: Boolean) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = darkTheme) {
                val listState = rememberLazyListState()
                Box(modifier = Modifier.width(360.dp).height(500.dp)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(sampleRoasters) { name ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(text = name)
                            }
                        }
                    }

                    FastScroller(
                        state = listState,
                        itemCount = sampleRoasters.size,
                        getSectionTitle = { idx -> sampleRoasters[idx] },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxHeight()
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()

        // Drag the fast scroller to the bottom (Zulu Coffee -> "Z") while keeping pointer pressed
        composeRule.onNodeWithTag("fast_scroll_track").performTouchInput {
            down(Offset(centerX, 20f))
            moveTo(Offset(centerX, bottom - 2f))
        }
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()

        // Verify floating bubble expands beyond the 24dp track, sits to the left of the track, and shows letter + title
        val trackBounds = composeRule.onNodeWithTag("fast_scroll_track").getUnclippedBoundsInRoot()
        val bubble = composeRule.onNodeWithTag("fast_scroll_bubble")
        bubble.assertIsDisplayed()
        val bubbleBounds = bubble.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected bubble width >= 56dp so letter is never squished, got ${bubbleBounds.width}",
            bubbleBounds.width >= 56.dp
        )
        assertTrue(
            "Expected bubble height >= 40dp, got ${bubbleBounds.height}",
            bubbleBounds.height >= 40.dp
        )
        assertTrue(
            "Expected bubble (${bubbleBounds.right}) to sit left of the scroller track (${trackBounds.left})",
            bubbleBounds.right <= trackBounds.left
        )

        val letterNode = composeRule.onNodeWithTag("fast_scroll_bubble_letter", useUnmergedTree = true)
        letterNode.assertIsDisplayed().assertTextEquals("Z")
        val letterBounds = letterNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected letter text width > 0dp, got ${letterBounds.width}",
            letterBounds.width > 0.dp
        )

        val titleNode = composeRule.onNodeWithTag("fast_scroll_bubble_title", useUnmergedTree = true)
        titleNode.assertIsDisplayed().assertTextEquals("Zulu Coffee")

        composeRule.onNodeWithTag("fast_scroll_track").performTouchInput { up() }
        composeRule.mainClock.autoAdvance = true
    }

    @Test
    fun fastScrollerShowsLegibleWideLetterBubbleInDarkTheme() {
        verifyFastScrollerBubble(darkTheme = true)
    }

    @Test
    fun fastScrollerShowsLegibleWideLetterBubbleInLightTheme() {
        verifyFastScrollerBubble(darkTheme = false)
    }
}
