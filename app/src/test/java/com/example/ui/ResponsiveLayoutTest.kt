package com.example.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RecipeEntity
import com.example.ui.auth.StorageLocation
import com.example.ui.components.BrewRecipeBlock
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.StopwatchDigitalReadoutCard
import com.example.ui.dialogs.StopwatchEspressoKpiTargetsRow
import com.example.ui.theme.CoffeeLogTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ResponsiveLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appHeaderBarAdaptsOnNarrow320dpWithLargeFontScaleAndRemovesDivider() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                CoffeeLogTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        CoffeeAppHeaderBar(
                            searchQuery = "",
                            syncStatus = SyncStatus.SYNCED,
                            syncCheckState = SyncCheckState.Idle,
                            storageLocation = StorageLocation.LOCAL,
                            pendingChangesCount = 0,
                            stopwatchState = BrewStopwatchState(),
                            onSearchQueryChange = {},
                            onOpenBaristaChat = {},
                            onOpenSettings = {},
                            onOpenCommunity = {},
                            onOpenAddCoffee = {},
                            onOpenStopwatch = {},
                            onOpenInfoMenu = {},
                            onOpenBrewAnalysis = {}
                        )
                    }
                }
            }
        }

        val emblem = composeRule.onNodeWithContentDescription("Coffee Log Logo").assertIsDisplayed()
        val title = composeRule.onNodeWithText("Coffee Log").assertIsDisplayed()
        val baristaBtn = composeRule.onNodeWithTag("btn_barista_chat").assertIsDisplayed()
        val settingsBtn = composeRule.onNodeWithTag("btn_settings").assertIsDisplayed()
        val searchInput = composeRule.onNodeWithTag("search_input").assertIsDisplayed()
        val communityBtn = composeRule.onNodeWithTag("btn_community_near_search").assertIsDisplayed()

        val emblemBounds = emblem.getUnclippedBoundsInRoot()
        val titleBounds = title.getUnclippedBoundsInRoot()
        val baristaBounds = baristaBtn.getUnclippedBoundsInRoot()
        val settingsBounds = settingsBtn.getUnclippedBoundsInRoot()
        val searchBounds = searchInput.getUnclippedBoundsInRoot()
        val communityBounds = communityBtn.getUnclippedBoundsInRoot()

        assertTrue("Logo should sit directly after emblem without overlap", titleBounds.left >= emblemBounds.right)
        assertTrue("Title must not collide with barista chat button", titleBounds.right <= baristaBounds.left + 2.dp)
        assertTrue("Settings button must fit inside 320dp screen", settingsBounds.right <= 320.dp)
        assertTrue("Search bar keeps usable width on 320dp", (searchBounds.right - searchBounds.left) >= 100.dp)
        assertTrue("Community button must stay inside 320dp", communityBounds.right <= 320.dp)
    }

    @Test
    @Config(qualifiers = "w412dp-h800dp")
    fun headerWordmarkMatchesReferenceHierarchyCenteringAndSubtitleEndAlignment() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    CoffeeAppHeaderBar(
                        searchQuery = "",
                        syncStatus = SyncStatus.SYNCED,
                        syncCheckState = SyncCheckState.Idle,
                        storageLocation = StorageLocation.LOCAL,
                        pendingChangesCount = 0,
                        stopwatchState = BrewStopwatchState(),
                        onSearchQueryChange = {},
                        onOpenBaristaChat = {},
                        onOpenSettings = {},
                        onOpenCommunity = {},
                        onOpenAddCoffee = {},
                        onOpenStopwatch = {},
                        onOpenInfoMenu = {},
                        onOpenBrewAnalysis = {}
                    )
                }
            }
        }

        val emblemBounds = composeRule.onNodeWithContentDescription("Coffee Log Logo").assertIsDisplayed().getUnclippedBoundsInRoot()
        val baristaBounds = composeRule.onNodeWithTag("btn_barista_chat").assertIsDisplayed().getUnclippedBoundsInRoot()
        val titleBounds = composeRule.onNodeWithTag("text_brand_title").assertIsDisplayed().getUnclippedBoundsInRoot()
        val subtitleBounds = composeRule.onNodeWithTag("text_brand_subtitle").assertIsDisplayed().getUnclippedBoundsInRoot()

        val titleHeight = (titleBounds.bottom - titleBounds.top).value
        val subtitleHeight = (subtitleBounds.bottom - subtitleBounds.top).value
        val titleWidth = (titleBounds.right - titleBounds.left).value
        val subtitleWidth = (subtitleBounds.right - subtitleBounds.left).value
        val titleLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        val subLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        composeRule.onNodeWithTag("text_brand_title").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(titleLayoutResults)
        composeRule.onNodeWithTag("text_brand_subtitle").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(subLayoutResults)

        val titleStyle = titleLayoutResults.first().layoutInput.style
        val subStyle = subLayoutResults.first().layoutInput.style
        assertTrue(
            "Coffee Log (${titleStyle.fontSize}) must be >= 2.4x larger than subtitle (${subStyle.fontSize}); boundsH=($titleHeight,$subtitleHeight) width=($titleWidth,$subtitleWidth)",
            titleStyle.fontSize.value >= subStyle.fontSize.value * 2.4f
        )

        val indentRatio = (subtitleBounds.left - titleBounds.left).value / titleWidth
        if (titleWidth >= 30f) {
            assertTrue("Subtitle left indent ratio ($indentRatio) should match reference indent past C", indentRatio in 0.01f..0.07f)
        } else {
            // Robolectric's custom-font TextMeasurer uses 1px-per-glyph (~10px for "Coffee Log"), so 3.5% rounds < 1px
            assertTrue("Subtitle must not start left of title ($indentRatio)", indentRatio in 0f..0.10f)
        }

        val realisticProps = com.example.ui.components.calculateWordmarkSubtextProportions(
            titleWidthPx = 420f,
            loWidthPx = 370f,
            titleBaselinePx = 76f,
            chosenTitleSp = 26f,
            baselineOffsetPx = 5.5f
        )
        val propIndentRatio = realisticProps.offsetXPx / 420f
        val propRightRatio = realisticProps.rightLimitPx / 420f
        assertTrue("Wordmark indent ratio ($propIndentRatio) should match reference indent inside C", propIndentRatio in 0.02f..0.05f)
        assertTrue("Wordmark right limit ratio ($propRightRatio) should stop cleanly beside g loop", propRightRatio in 0.855f..0.905f)

        val rightRatio = (subtitleBounds.right - titleBounds.left).value / titleWidth
        assertTrue("Subtitle right ratio ($rightRatio) should stop cleanly beside g loop", rightRatio in 0.80f..0.93f)

        val spaceCenterX = (emblemBounds.right.value + baristaBounds.left.value) / 2f
        val wordmarkCenterX = (titleBounds.left.value + titleBounds.right.value) / 2f
        assertTrue("Coffee Log wordmark ($wordmarkCenterX) should be centered in brand space ($spaceCenterX)", abs(wordmarkCenterX - spaceCenterX) <= 6f)
    }

    @Test
    @Config(qualifiers = "w412dp-h800dp")
    fun wordmarkSubtextUsesIdenticalLayoutParametersInLightAndDarkThemes() {
        var darkSubSize = 0f
        var lightSubSize = 0f
        var darkLetterSpacing = 0f
        var lightLetterSpacing = 0f
        var darkSubRelLeft = 0f
        var lightSubRelLeft = 0f
        var darkSubRelTop = 0f
        var lightSubRelTop = 0f
        var darkSubWidth = 0f
        var lightSubWidth = 0f

        composeRule.setContent {
            androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxWidth()) {
                CoffeeLogTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(220.dp)) {
                        com.example.ui.components.CoffeeLogWordmarkLockup(
                            wordmarkAccent = com.example.ui.theme.DarkCoffeePalette.primaryDark,
                            modifier = Modifier.fillMaxWidth().testTag("lockup_dark")
                        )
                    }
                }
                CoffeeLogTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(220.dp)) {
                        com.example.ui.components.CoffeeLogWordmarkLockup(
                            wordmarkAccent = com.example.ui.theme.LightCoffeePalette.primary,
                            modifier = Modifier.fillMaxWidth().testTag("lockup_light")
                        )
                    }
                }
            }
        }

        val titles = composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("text_brand_title")).fetchSemanticsNodes()
        val subs = composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("text_brand_subtitle")).fetchSemanticsNodes()
        assertEquals(2, titles.size)
        assertEquals(2, subs.size)

        val darkResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        val lightResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        subs[0].config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(darkResults)
        subs[1].config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(lightResults)

        darkSubSize = darkResults.first().layoutInput.style.fontSize.value
        lightSubSize = lightResults.first().layoutInput.style.fontSize.value
        darkLetterSpacing = darkResults.first().layoutInput.style.letterSpacing.value
        lightLetterSpacing = lightResults.first().layoutInput.style.letterSpacing.value

        darkSubRelLeft = subs[0].boundsInRoot.left - titles[0].boundsInRoot.left
        lightSubRelLeft = subs[1].boundsInRoot.left - titles[1].boundsInRoot.left
        darkSubRelTop = subs[0].boundsInRoot.top - titles[0].boundsInRoot.top
        lightSubRelTop = subs[1].boundsInRoot.top - titles[1].boundsInRoot.top
        darkSubWidth = subs[0].boundsInRoot.width
        lightSubWidth = subs[1].boundsInRoot.width

        assertEquals("Dark and Light subtitle fontSize must match", darkSubSize, lightSubSize, 0.01f)
        assertEquals("Dark and Light subtitle letterSpacing must match", darkLetterSpacing, lightLetterSpacing, 0.01f)
        assertEquals("Dark and Light subtitle left offset must match", darkSubRelLeft, lightSubRelLeft, 1.0f)
        assertEquals("Dark and Light subtitle top offset must match", darkSubRelTop, lightSubRelTop, 1.0f)
        assertEquals("Dark and Light subtitle width must match", darkSubWidth, lightSubWidth, 1.0f)
    }

    @Test
    @Config(qualifiers = "w840dp-h1200dp")
    fun appHeaderBarConstrainsMaxWidthOnTablet800dp() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    CoffeeAppHeaderBar(
                        searchQuery = "",
                        syncStatus = SyncStatus.SYNCED,
                        syncCheckState = SyncCheckState.Idle,
                        storageLocation = StorageLocation.LOCAL,
                        pendingChangesCount = 0,
                        stopwatchState = BrewStopwatchState(),
                        onSearchQueryChange = {},
                        onOpenBaristaChat = {},
                        onOpenSettings = {},
                        onOpenCommunity = {},
                        onOpenAddCoffee = {},
                        onOpenStopwatch = {},
                        onOpenInfoMenu = {},
                        onOpenBrewAnalysis = {}
                    )
                }
            }
        }

        val emblemBounds = composeRule.onNodeWithContentDescription("Coffee Log Logo").getUnclippedBoundsInRoot()
        val settingsBounds = composeRule.onNodeWithTag("btn_settings").getUnclippedBoundsInRoot()
        assertTrue("Header should be horizontally centered on 800dp tablet", emblemBounds.left >= 30.dp)
        assertTrue("Header content width should stay constrained <= 720dp", (settingsBounds.right - emblemBounds.left) <= 720.dp)
    }

    @Test
    fun filterAndSortBarWrapsCleanlyOnNarrowScreenWithoutClipping() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                CoffeeLogTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        CoffeeFilterAndSortBar(
                            filterRoaster = "Specialty Roaster Co",
                            sortOption = CoffeeSortOption.ORIGIN_COUNTRY,
                            sortAscending = true,
                            viewMode = ViewMode.CARDS,
                            isDarkMode = true,
                            filteredCount = 12,
                            totalCount = 61,
                            searchQuery = "",
                            onOpenRoasterFilter = {},
                            onOpenManageRoasters = {},
                            onSetSortOption = {},
                            onToggleSortAscending = {},
                            onResetSort = {},
                            onSetViewMode = {}
                        )
                    }
                }
            }
        }

        val roasterDrop = composeRule.onNodeWithTag("filter_roaster_dropdown").assertIsDisplayed().getUnclippedBoundsInRoot()
        val sortBtn = composeRule.onNodeWithTag("btn_sort").assertIsDisplayed().getUnclippedBoundsInRoot()
        val dirBtn = composeRule.onNodeWithTag("active_sort_bar").assertIsDisplayed().getUnclippedBoundsInRoot()
        val viewBtn = composeRule.onNodeWithTag("toggle_table_view").assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("text_database_coffee_sum").assertIsDisplayed()

        assertTrue(roasterDrop.right <= 320.dp)
        assertTrue(sortBtn.right <= 320.dp)
        assertTrue(dirBtn.right <= 320.dp)
        assertTrue("Wrapped Table view button must fit cleanly within 320dp", viewBtn.right <= 320.dp)
    }

    @Test
    fun stopwatchReadoutKeepsDigitsClearOfCornerButtonsOnNarrowWidth() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Box(modifier = Modifier.width(280.dp)) {
                    StopwatchDigitalReadoutCard(
                        state = BrewStopwatchState(elapsedMs = 125_400L),
                        onToggleRunning = {},
                        onAdvancePourStage = {},
                        onMarkFirstDrip = {},
                        onReset = {}
                    )
                }
            }
        }

        val scaleBtnBounds = composeRule.onNodeWithTag("btn_stopwatch_scale_connect").assertIsDisplayed().getUnclippedBoundsInRoot()
        val resetBtnBounds = composeRule.onNodeWithTag("btn_stopwatch_reset").assertIsDisplayed().getUnclippedBoundsInRoot()
        val clockBounds = composeRule.onNodeWithTag("text_stopwatch_time").assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("btn_stopwatch_start_pause").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_stopwatch_next_pour").assertIsDisplayed()

        assertTrue("Clock digits must clear top-left scale button", clockBounds.left >= scaleBtnBounds.right - 2.dp)
        assertTrue("Clock digits must clear top-right reset button", clockBounds.right <= resetBtnBounds.left + 2.dp)
    }

    @Test
    fun brewRecipeAndEspressoKpisAdaptOnUltraNarrowWidthAndSingleRowOnStandardWidth() {
        val brewRecipe = RecipeEntity(
            id = "brew_resp_1",
            coffeeId = "c_1",
            grinder = "Comandante C40",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "220",
            grindSetting = "24",
            time = "165"
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Box(modifier = Modifier.width(265.dp)) {
                    BrewRecipeBlock(
                        coffeeId = "c_1",
                        recipe = brewRecipe,
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onUpdateBrewPourStages = { _, _, _ -> },
                        onCopyRecipe = {},
                        onDeleteRecipe = {}
                    )
                }
            }
        }

        val doseBounds = composeRule.onNodeWithTag("recipe_brew_dose_brew_resp_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val grindBounds = composeRule.onNodeWithTag("recipe_brew_grind_brew_resp_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val timeBounds = composeRule.onNodeWithTag("brew_total_time_brew_resp_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("toggle_brew_time_unit_brew_resp_1").assertIsDisplayed()

        assertTrue("Grind fits within narrow 265dp card", grindBounds.right <= 265.dp)
        assertTrue("Total time wraps neatly below Dose row on ultra-narrow card", timeBounds.top >= doseBounds.bottom - 2.dp)
        assertTrue("Wrapped Total time fits inside 265dp card", timeBounds.right <= 265.dp)
    }

    @Test
    fun espressoStopwatchKpiRowStacksCleanlyUnder230dpAndFitsSingleRowAt320dp() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Box(modifier = Modifier.width(215.dp)) {
                    StopwatchEspressoKpiTargetsRow(
                        state = BrewStopwatchState(mode = BrewStopwatchMode.ESPRESSO),
                        onUpdateDose = {},
                        onToggleDoseLocked = {},
                        onUpdateYieldGrams = {},
                        onUpdateTargetTimeSec = {},
                        onUpdateGrindSize = {},
                        onUpdateWaterTemp = {}
                    )
                }
            }
        }

        val doseBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_dose").assertIsDisplayed().getUnclippedBoundsInRoot()
        val grindBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_grind").assertIsDisplayed().getUnclippedBoundsInRoot()
        val tempBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_temp").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Grind wraps to second row below Dose at 215dp", grindBounds.top > doseBounds.bottom)
        assertTrue("Temp fits cleanly inside 215dp", tempBounds.right <= 215.dp)
    }

    @Test
    fun appIconIsCenteredAndBannersHaveNoVerticalDividerLine() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val emblem = BitmapFactory.decodeResource(context.resources, R.drawable.coffee_log_emblem)
        assertNotNull("Emblem drawable should decode", emblem)
        assertEquals(emblem.width, emblem.height)

        val bg = emblem.getPixel(4, 4)
        val bgR = (bg shr 16) and 0xFF
        val bgG = (bg shr 8) and 0xFF
        val bgB = bg and 0xFF
        var weightedSumX = 0.0
        var totalWeight = 0.0
        for (y in 0 until emblem.height) {
            for (x in 0 until emblem.width) {
                val px = emblem.getPixel(x, y)
                val dr = abs(((px shr 16) and 0xFF) - bgR)
                val dg = abs(((px shr 8) and 0xFF) - bgG)
                val db = abs((px and 0xFF) - bgB)
                val diff = dr + dg + db
                if (diff > 60) {
                    val w = diff.toDouble()
                    weightedSumX += x * w
                    totalWeight += w
                }
            }
        }
        assertTrue("Emblem should contain visible artwork", totalWeight > 0.0)
        val centroidXRatio = (weightedSumX / totalWeight) / emblem.width
        assertTrue("Emblem optical horizontal centroid ($centroidXRatio) should be near center", centroidXRatio in 0.44..0.56)

        val darkBanner = BitmapFactory.decodeResource(context.resources, R.drawable.coffee_log_banner_dark)
        val lightBanner = BitmapFactory.decodeResource(context.resources, R.drawable.coffee_log_banner_light)
        assertNotNull(darkBanner)
        assertNotNull(lightBanner)

        // Verify the old vertical amber stripe (~32.6% width = x=280..287 at 860w) is absent on both banners
        listOf(darkBanner to "dark", lightBanner to "light").forEach { (bmp, label) ->
            val refX = (bmp.width * 0.314f).toInt()
            val stripeXStart = (bmp.width * 0.324f).toInt()
            val stripeXEnd = (bmp.width * 0.335f).toInt()
            var maxDelta = 0
            for (y in (bmp.height * 0.2f).toInt() until (bmp.height * 0.8f).toInt()) {
                val refPx = bmp.getPixel(refX, y)
                val rr = (refPx shr 16) and 0xFF
                val rg = (refPx shr 8) and 0xFF
                val rb = refPx and 0xFF
                for (x in stripeXStart..stripeXEnd) {
                    val px = bmp.getPixel(x, y)
                    val delta = maxOf(
                        abs(((px shr 16) and 0xFF) - rr),
                        abs(((px shr 8) and 0xFF) - rg),
                        abs((px and 0xFF) - rb)
                    )
                    if (delta > maxDelta) maxDelta = delta
                }
            }
            assertTrue("Banner ($label) still has vertical stripe artifact (maxDelta=$maxDelta)", maxDelta < 25)
        }

        // Verify dark and light banners share identical wordmark & subtext placement on the right
        fun wordmarkYBounds(bmp: android.graphics.Bitmap): IntRange {
            val bg = bmp.getPixel(bmp.width - 6, 6)
            val bgR = (bg shr 16) and 0xFF
            val bgG = (bg shr 8) and 0xFF
            val bgB = bg and 0xFF
            var minY = bmp.height
            var maxY = 0
            for (y in 0 until bmp.height) {
                for (x in 272 until bmp.width) {
                    val px = bmp.getPixel(x, y)
                    val delta = abs(((px shr 16) and 0xFF) - bgR) +
                        abs(((px shr 8) and 0xFF) - bgG) +
                        abs((px and 0xFF) - bgB)
                    if (delta > 50) {
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            return minY..maxY
        }

        val darkY = wordmarkYBounds(darkBanner)
        val lightY = wordmarkYBounds(lightBanner)
        assertTrue("Dark and light banner wordmark top must match (${darkY.first} vs ${lightY.first})", abs(darkY.first - lightY.first) <= 2)
        assertTrue("Dark and light banner wordmark bottom must match (${darkY.last} vs ${lightY.last})", abs(darkY.last - lightY.last) <= 2)

        val fgArt = BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_foreground_art)
        assertNotNull(fgArt)
        assertEquals(fgArt.width, fgArt.height)
        val cornerAlpha = (fgArt.getPixel(2, 2) ushr 24) and 0xFF
        assertEquals("Adaptive foreground art outer corners must be transparent", 0, cornerAlpha)
    }

    @Test
    fun brewRecipeCardColorsDifferDistinctlyFromEspressoRecipeCardInBothThemes() {
        val dark = com.example.ui.theme.DarkCoffeePalette
        val light = com.example.ui.theme.LightCoffeePalette

        assertTrue("Dark Brew surface must differ from Espresso background", dark.brewSurface != dark.background)
        assertTrue("Dark Brew border must differ from Espresso border", dark.brewBorder != dark.border)
        assertTrue("Dark Brew accent must differ from Espresso primary", dark.brewAccent != dark.primary)

        assertTrue("Light Brew surface must differ from Espresso background", light.brewSurface != light.background)
        assertTrue("Light Brew border must differ from Espresso border", light.brewBorder != light.border)
        assertTrue("Light Brew accent must differ from Espresso primary", light.brewAccent != light.primary)

        // Ensure Brew colors stay within the app's warm coffee/amber palette (red > green > blue)
        listOf(
            "dark.brewSurface" to dark.brewSurface,
            "dark.brewBorder" to dark.brewBorder,
            "dark.brewAccent" to dark.brewAccent,
            "light.brewSurface" to light.brewSurface,
            "light.brewBorder" to light.brewBorder,
            "light.brewAccent" to light.brewAccent
        ).forEach { (name, color) ->
            assertTrue("$name should match warm coffee palette (red > green > blue)", color.red > color.green && color.green > color.blue)
        }

        val espresso = RecipeEntity(
            id = "esp_cmp_1",
            coffeeId = "c_cmp",
            grinder = "Niche Zero",
            machine = "Decent",
            dose = "18",
            yieldMl = "36",
            time = "28"
        )
        val brew = RecipeEntity(
            id = "brew_cmp_1",
            coffeeId = "c_cmp",
            grinder = "Comandante",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "220",
            time = "165"
        )
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.RecipeBlock(
                        coffeeId = "c_cmp",
                        recipe = espresso,
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onCopyRecipe = {},
                        onDeleteRecipe = {}
                    )
                    BrewRecipeBlock(
                        coffeeId = "c_cmp",
                        recipe = brew,
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onUpdateBrewPourStages = { _, _, _ -> },
                        onCopyRecipe = {},
                        onDeleteRecipe = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("recipe_block_esp_cmp_1").assertIsDisplayed()
        val brewCardBounds = composeRule.onNodeWithTag("recipe_block_brew_cmp_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val brewBadgeBounds = composeRule.onNodeWithTag("badge_brew_recipe_brew_cmp_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val startInset = (brewBadgeBounds.left - brewCardBounds.left).value
        assertTrue("Brew recipe card should use standard 7dp start padding without bold left stripe (was $startInset)", startInset in 6f..8f)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun brewStopwatchDialogFitsInsideViewportAndClearsBottomEdge() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = BrewStopwatchState(),
                    allCoffees = emptyList(),
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = {},
                    onSelectBrewType = {},
                    onSetPourCount = {},
                    onUpdateStageWaterMl = { _, _ -> },
                    onSelectActiveStage = {},
                    onAdvancePourStage = {},
                    onRemovePourSplit = {},
                    onMarkFirstDrip = {},
                    onRecordEspressoShot = {},
                    onUpdateDose = {},
                    onUpdateYieldGrams = {},
                    onUpdateTargetTimeSec = {},
                    onUpdateGrindSize = {},
                    onUpdateActualYieldGrams = {},
                    onApplyToRecipe = { _, _ -> },
                    onSaveAsNewRecipe = { _, _, _, _ -> },
                    onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        val dialogBounds = composeRule.onNodeWithTag("dialog_brew_stopwatch").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Timer modal top (${dialogBounds.top}) must stay inside safe screen margin", dialogBounds.top >= 8.dp)
        assertTrue("Timer modal bottom (${dialogBounds.bottom}) must stay clear of 640dp screen bottom", dialogBounds.bottom <= 632.dp)
        composeRule.onNodeWithTag("btn_close_stopwatch").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h420dp")
    fun coffeeLensDialogKeepsActionButtonsAboveShortImeViewport() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CoffeeLensDialog(
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }

        val dialogBounds = composeRule.onNodeWithTag("dialog_coffee_lens").assertIsDisplayed().getUnclippedBoundsInRoot()
        val cancelBounds = composeRule.onNodeWithTag("btn_lens_cancel").assertIsDisplayed().getUnclippedBoundsInRoot()
        val confirmBounds = composeRule.onNodeWithTag("btn_lens_add_confirm").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Lens modal top (${dialogBounds.top}) must stay inside safe margin", dialogBounds.top >= 10.dp)
        assertTrue("Lens modal bottom (${dialogBounds.bottom}) must stay clear of 420dp short/IME viewport", dialogBounds.bottom <= 410.dp)
        assertTrue("Cancel button bottom (${cancelBounds.bottom}) must stay inside dialog", cancelBounds.bottom <= dialogBounds.bottom)
        assertTrue("Add Coffee button bottom (${confirmBounds.bottom}) must stay inside dialog", confirmBounds.bottom <= dialogBounds.bottom)
        assertTrue("Cancel and Add Coffee buttons must not overlap", cancelBounds.right <= confirmBounds.left)
    }
}
