package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.BrewParamField
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.origin.CoffeeCountries
import com.example.data.repository.CoffeeRepository
import com.example.ui.CoffeeViewModel
import com.example.ui.LensSide
import com.example.ui.LensSideStatus
import com.example.ui.components.CoffeeCard
import com.example.ui.components.RegionDropdownField
import com.example.ui.dialogs.CoffeeKnowledgeDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.CommunityRecipeCard
import com.example.util.CameraHelper
import com.example.util.ScannedPhotoResult
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoffeeFixes12ItemsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun cleanup() {
        CoffeeCountries.clearCustomRegions()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        BrewRecipeOrderPrefs.savePreferredOrder(ctx, BrewRecipeOrderPrefs.DEFAULT_ORDER)
    }

    // =========================================================================
    // ITEM 1: COUNTRY -> REGION, CUSTOM REGIONS, MIGRATION 8 -> 9, NO INVENTED "Dahwe"
    // =========================================================================

    @Test
    fun testCafeoRwandaGisagaraAddsCustomRegionAndNeverInventsDahwe() {
        val cafeoText = """
            PRĂJITORIE DE SPECIALITATE
            Origine: Rwanda Gisagara
            Altitudine: 1600–1800m
            Varietate: Red Bourbon
            Procesare: Spalata
            Tip de prajire: Medium Roast
            Data prajirii: 22.09.2026
            Cantitate neta: 1000 g
            6427614000174
            www.cafeo.ro
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(cafeoText)
        assertEquals("Morra Origini", parsed.roaster)
        assertEquals("Rwanda", parsed.originCountry)
        assertEquals("Gisagara", parsed.originZone)
        assertFalse(parsed.originZone.contains("Dahwe", ignoreCase = true))
        assertEquals("Rwanda Gisagara", parsed.name)
        assertEquals("Washed", parsed.process)
        assertEquals("Medium", parsed.roastLevel)
        assertEquals("", parsed.roast) // No explicit brew profile -> stays empty
        assertEquals("", parsed.passportUrl) // EAN barcode & bare cafeo.ro without QR/passport path is not a passport URL

        // Verify Gisagara is marked custom in CoffeeCountries without duplicates
        val regions = CoffeeCountries.regionsForCountry("Rwanda")
        val gisagara = regions.find { it.canonicalName.equals("Gisagara", ignoreCase = true) }
        assertTrue(gisagara != null)
        assertTrue(gisagara!!.isCustom)

        // Accent/case-insensitive deduplication
        CoffeeCountries.registerCustomRegion("Rwanda", "gîșagarà")
        val countGisagara = CoffeeCountries.regionsForCountry("Rwanda")
            .count { it.canonicalName.contains("gisagar", ignoreCase = true) || it.canonicalName.contains("gîșagar", ignoreCase = true) }
        assertEquals(1, countGisagara)
    }

    @Test
    fun testRoastDateIgnoredInLensScanAcrossFormatsAndDoesNotBreakSlashRecipes() {
        val labelWithDatesOnly = """
            Guido
            Roasted on: 18/09/26
            Data prajirii: 22.09.2026
            2026-10-19
            Roast Date 19 Oct 2026
            Origine: Ethiopia Guji
            Procesare: Natural
        """.trimIndent()
        val parsed = CoffeeLensParser.parse(labelWithDatesOnly)
        assertEquals("Guido", parsed.roaster)
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("Guji", parsed.originZone)
        assertEquals("Ethiopia Guji", parsed.name)
        assertEquals("Natural", parsed.process)
        assertEquals("", parsed.dose)
        assertEquals("", parsed.grindSetting)
        assertEquals("", parsed.yieldMl)
        assertEquals("", parsed.time)
        assertEquals("", parsed.notes)
        assertEquals("", parsed.roast)

        // Ensure 4-number slash recipes like 18/10/36/28 are NOT falsely stripped as dates
        val labelWithRecipeAndDate = """
            Guido
            Ethiopia Guji
            Roasted on: 18/09/26
            18/10/36/28
        """.trimIndent()
        val parsedRecipe = CoffeeLensParser.parse(labelWithRecipeAndDate)
        assertEquals("18", parsedRecipe.dose)
        assertEquals("10", parsedRecipe.grindSetting)
        assertEquals("36", parsedRecipe.yieldMl)
        assertEquals("28", parsedRecipe.time)
    }

    @Test
    fun testRoomMigration8To9PreservesDataAndCreatesCustomRegionsTable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_8_9_test_${System.currentTimeMillis()}.db")
        if (dbFile.exists()) dbFile.delete()

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `coffees` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `roaster` TEXT NOT NULL,
                            `name` TEXT NOT NULL,
                            `originCountry` TEXT NOT NULL,
                            `originZone` TEXT NOT NULL,
                            `farm` TEXT NOT NULL,
                            `altitude` TEXT NOT NULL,
                            `origin` TEXT NOT NULL,
                            `process` TEXT NOT NULL,
                            `variety` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `digitalPassportUrl` TEXT NOT NULL DEFAULT '',
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `recipes` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `coffeeId` TEXT NOT NULL,
                            `grinder` TEXT NOT NULL,
                            `grinderType` TEXT NOT NULL,
                            `grinderUpgrade` TEXT NOT NULL,
                            `machine` TEXT NOT NULL,
                            `dose` TEXT NOT NULL,
                            `yieldMl` TEXT NOT NULL,
                            `time` TEXT NOT NULL,
                            `grindSetting` TEXT NOT NULL,
                            `waterTemp` TEXT NOT NULL,
                            `roast` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `isPublic` INTEGER NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `roasters` (
                            `name` TEXT NOT NULL PRIMARY KEY,
                            `bgHex` TEXT NOT NULL,
                            `textHex` TEXT NOT NULL,
                            `chipHex` TEXT NOT NULL,
                            `orderIndex` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO coffees (id, roaster, name, originCountry, originZone, farm, altitude, origin, process, variety, notes, digitalPassportUrl, createdAt, updatedAt) " +
                            "VALUES ('c_v8', 'Morra Origini', 'Rwanda Gisagara', 'Rwanda', 'Gisagara', '', '1600-1800m', 'Rwanda · Gisagara', 'Washed', 'Bourbon', '', '', 100, 100)"
                    )
                    db.execSQL(
                        "INSERT INTO recipes (id, coffeeId, grinder, grinderType, grinderUpgrade, machine, dose, yieldMl, time, grindSetting, waterTemp, roast, notes, isPublic, orderIndex) " +
                            "VALUES ('r_v8', 'c_v8', 'Mignon', 'Original', '', 'Lelit', '18', '38', '28', '5', '93°C', 'Espresso', '', 0, 0)"
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(helperConfig).writableDatabase.close()

        val roomDb = Room.databaseBuilder(context, CoffeeDatabase::class.java, dbFile.absolutePath)
            .addMigrations(
                CoffeeDatabase.MIGRATION_8_9,
                CoffeeDatabase.MIGRATION_9_10,
                CoffeeDatabase.MIGRATION_10_11,
                CoffeeDatabase.MIGRATION_11_12,
                CoffeeDatabase.MIGRATION_12_13,
                CoffeeDatabase.MIGRATION_13_14,
                CoffeeDatabase.MIGRATION_14_15,
                CoffeeDatabase.MIGRATION_15_16
            )
            .allowMainThreadQueries()
            .build()

        val loaded = roomDb.coffeeDao().getCoffeeById("c_v8")
        assertTrue(loaded != null)
        assertEquals("Rwanda Gisagara", loaded!!.coffee.name)
        assertEquals("", loaded.coffee.roastLevel)
        assertEquals(1, loaded.recipes.size)
        assertEquals("r_v8", loaded.recipes.first().id)

        // CustomRegionDao should now work and be persisted in v9
        val repo = CoffeeRepository(
            coffeeDao = roomDb.coffeeDao(),
            roasterDao = roomDb.roasterDao(),
            coroutineScope = CoroutineScope(Job().apply { cancel() }),
            customRegionDao = roomDb.customRegionDao()
        )
        val savedCustom = repo.addCustomRegion("Rwanda", "Gisagara")
        assertTrue(savedCustom != null)
        assertEquals("Rwanda", savedCustom!!.countryCanonical)
        assertEquals("Gisagara", savedCustom.regionCanonical)

        val regions = roomDb.customRegionDao().getAllCustomRegions()
        assertEquals(1, regions.size)

        roomDb.close()
        dbFile.delete()
        Unit
    }

    @Test
    fun testCustomRegionShowsCustomBadgeInDropdown() {
        CoffeeCountries.registerCustomRegion("Rwanda", "Gisagara")
        composeRule.setContent {
            RegionDropdownField(
                selectedCountry = "Rwanda",
                selectedRegion = "Gisagara",
                onRegionSelected = {}
            )
        }
        composeRule.onNodeWithTag("dropdown_origin_zone").performClick()
        composeRule.onNodeWithTag("region_option_gisagara").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Custom", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // ITEM 2 & 3 & 5 & 6: EVOQUE TEST BAG (ROTATED ROASTER, NAME FALLBACK, TEMP, 4-NUMBER SOLVER)
    // =========================================================================

    @Test
    fun testEvoqueBagRotatedRoasterOriginNameTempIgnoreScaAndRecipe() {
        val boxes = listOf(
            // Vertical rotated 90 degrees logo text on front of bag
            OcrLineBox(text = "evoque", left = 40, top = 100, right = 90, bottom = 320, angle = 90f),
            OcrLineBox(text = "COFFEE ROASTERS", left = 100, top = 110, right = 135, bottom = 330, angle = 90f),
            OcrLineBox(text = "Etiopia, Sidamo, Bombe", left = 180, top = 120, right = 520, bottom = 160, angle = 0f),
            OcrLineBox(text = "Procesare: Natural", left = 180, top = 175, right = 430, bottom = 210, angle = 0f),
            OcrLineBox(text = "Note: fructe tropicale, capsuni, bergamota", left = 180, top = 220, right = 580, bottom = 260, angle = 0f),
            OcrLineBox(text = "Producator: Testi Coffee", left = 180, top = 270, right = 450, bottom = 300, angle = 0f),
            OcrLineBox(text = "Varietate: Heirloom", left = 180, top = 310, right = 410, bottom = 340, angle = 0f),
            OcrLineBox(text = "Altitudine: 2000m", left = 180, top = 350, right = 390, bottom = 380, angle = 0f),
            OcrLineBox(text = "Espresso", left = 180, top = 390, right = 300, bottom = 420, angle = 0f),
            OcrLineBox(text = "Scor SCA 86", left = 180, top = 430, right = 330, bottom = 460, angle = 0f),
            OcrLineBox(text = "Data prajirii: 19 Oct 2026", left = 180, top = 470, right = 450, bottom = 500, angle = 0f),
            OcrLineBox(text = "18,2/7/30/40ml", left = 180, top = 510, right = 420, bottom = 550, angle = 0f),
            OcrLineBox(text = "www.evoque.coffee", left = 180, top = 560, right = 420, bottom = 590, angle = 0f)
        )
        val fullText = boxes.joinToString("\n") { it.text }
        val page = OcrScanPage(text = fullText, lines = boxes)
        val parsed = CoffeeLensParser.parsePages(listOf(page), emptyList(), emptyList())

        assertEquals("Evoque", parsed.roaster)
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("Sidama", parsed.originZone)
        assertEquals("Ethiopia Sidamo Bombe", parsed.name)
        assertFalse(parsed.name.contains("evoque", ignoreCase = true))
        assertEquals("2000m", parsed.altitude)
        assertEquals("Testi Coffee", parsed.farm)
        assertEquals("Heirloom", parsed.variety)
        assertEquals("Natural", parsed.process)
        assertEquals("Espresso", parsed.roast)
        assertEquals("18.2", parsed.dose)
        assertEquals("7", parsed.grindSetting)
        assertEquals("30", parsed.time)
        assertEquals("40", parsed.yieldMl)
        assertEquals("", parsed.waterTemp) // "Scor SCA 86" must be ignored!
        assertTrue(parsed.notes.contains("Tropical", ignoreCase = true) || parsed.notes.contains("Strawberr", ignoreCase = true))
    }

    // =========================================================================
    // ITEM 4: ROAST PROFILE MULTILINGUAL & EMPTY DEFAULT
    // =========================================================================

    @Test
    fun testRoastProfileMultilingualAndEmptyDefault() {
        val filtru = CoffeeLensParser.parse("Guido\nColombia Huila\nMod preparare: Filtru")
        assertEquals("Filter", filtru.roast)

        val ibrik = CoffeeLensParser.parse("Guido\nEthiopia Guji\nPreparare: Ibric / Cezve")
        assertEquals("Ibrik", ibrik.roast)

        val moka = CoffeeLensParser.parse("Guido\nBrazil Cerrado\nMetoda: Moka Pot")
        assertEquals("Moka pot", moka.roast)

        val omni = CoffeeLensParser.parse("Guido\nKenya Nyeri\nRoasting profile: Omni Roast")
        assertEquals("Omni", omni.roast)

        // Roast level ("Light Roast") stays in roastLevel, never leaks into brew profile roast
        val unmarkedAndLight = CoffeeLensParser.parse("Dropshoot\nKenya Nyeri\nLight Roast\nEspresso / Filter / Moka pot")
        assertEquals("Light", unmarkedAndLight.roastLevel)
        assertEquals("", unmarkedAndLight.roast)

        // Compose UI test: RoastProfileSelectorCell combines Moka pot & Ibrik onto one button
        var selectedRoast = ""
        composeRule.setContent {
            com.example.ui.components.RoastProfileSelectorCell(
                selectedProfile = selectedRoast,
                onProfileSelected = { selectedRoast = it },
                testTag = "roast_selector_test"
            )
        }
        composeRule.onNodeWithTag("roast_selector_test").performClick()
        composeRule.onNodeWithTag("roast_selector_test_espresso").assertIsDisplayed()
        composeRule.onNodeWithTag("roast_selector_test_filter").assertIsDisplayed()
        composeRule.onNodeWithTag("roast_selector_test_moka_pot_ibrik").assertIsDisplayed()
        composeRule.onNodeWithTag("roast_selector_test_ibrik").assertDoesNotExist()
        composeRule.onNodeWithTag("roast_selector_test_omni").assertIsDisplayed()
        composeRule.onNodeWithTag("roast_selector_test_moka_pot_ibrik").performClick()
        assertEquals("Moka pot / Ibrik", selectedRoast)
    }

    // =========================================================================
    // ITEM 5: TEMPERATURE PARSING, KELVIN CONVERSION & COMPOSE TOGGLE
    // =========================================================================

    @Test
    fun testWaterTemperatureStrictParsingAndKelvinToggle() {
        assertEquals("", TempUnitHelper.parseLabelTemperatureToCelsius("Scor SCA 86", hasTempHeader = false))
        assertEquals("93°C", TempUnitHelper.parseLabelTemperatureToCelsius("Water temp: 93°C", hasTempHeader = true))
        assertEquals("93°C", TempUnitHelper.parseLabelTemperatureToCelsius("93 C", hasTempHeader = false))
        assertEquals("93°C", TempUnitHelper.parseLabelTemperatureToCelsius("199.4°F", hasTempHeader = false))
        assertEquals("93°C", TempUnitHelper.parseLabelTemperatureToCelsius("366.15 K", hasTempHeader = false))

        assertEquals("93°C", TempUnitHelper.formatForDisplay("93°C", TempDisplayUnit.CELSIUS))
        assertEquals("366.15 K", TempUnitHelper.formatForDisplay("93°C", TempDisplayUnit.KELVIN))
        assertEquals("93°C", TempUnitHelper.parseUserInputToCelsiusStorage("366.15", TempDisplayUnit.KELVIN))

        val coffee = CoffeeEntity(
            id = "c-temp",
            roaster = "Guido",
            name = "Acalem",
            originCountry = "Ethiopia",
            originZone = "Guji",
            origin = "Ethiopia · Guji",
            process = "Natural",
            variety = "Heirloom",
            notes = ""
        )
        val recipe = RecipeEntity(
            id = "r-temp",
            coffeeId = "c-temp",
            grinder = "Mignon",
            waterTemp = "93°C",
            roast = ""
        )

        var lastUpdatedField = ""
        var lastUpdatedValue = ""
        composeRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                CoffeeCard(
                    coffeeWithRecipes = CoffeeWithRecipes(coffee, listOf(recipe)),
                    roasterEntity = null,
                    allRoasters = emptyList(),
                    onUpdateCoffeeField = { _, _, _ -> },
                    onUpdateRecipeField = { _, _, field, value ->
                        lastUpdatedField = field
                        lastUpdatedValue = value
                    },
                    onAddRecipe = {},
                    onDeleteRecipe = { _, _ -> },
                    onDeleteCoffee = {},
                    onCopyCoffee = { _, _ -> }
                )
            }
        }

        // Verify C/K toggle sits directly in front of "WATER TEMP" label, temp field sits next to label on the same row,
        // and °C / K buttons are equal squarish sizes
        val toggleBounds = composeRule.onNodeWithTag("toggle_temp_unit_r-temp").performScrollTo().getUnclippedBoundsInRoot()
        val labelBounds = composeRule.onNodeWithText("WATER TEMP").performScrollTo().getUnclippedBoundsInRoot()
        val fieldBounds = composeRule.onNodeWithTag("recipe_water_temp_r-temp").performScrollTo().getUnclippedBoundsInRoot()
        val celsiusBounds = composeRule.onNodeWithTag("temp_unit_celsius_r-temp").getUnclippedBoundsInRoot()
        val kelvinBounds = composeRule.onNodeWithTag("temp_unit_kelvin_r-temp").getUnclippedBoundsInRoot()

        assertTrue(
            "C/K toggle (${toggleBounds.right}) must sit in front of WATER TEMP (${labelBounds.left})",
            toggleBounds.right <= labelBounds.left + 1.dp
        )
        assertTrue((labelBounds.left - toggleBounds.right) <= 24.dp)
        assertTrue(
            "Water temp field (${fieldBounds.left}) must sit next to WATER TEMP (${labelBounds.right}) in the same row",
            fieldBounds.left >= labelBounds.right - 1.dp
        )
        val labelCenterY = (labelBounds.top + labelBounds.bottom) / 2
        val fieldCenterY = (fieldBounds.top + fieldBounds.bottom) / 2
        assertTrue(
            "WATER TEMP and temp input must share the same row (deltaY=${kotlin.math.abs(labelCenterY.value - fieldCenterY.value)})",
            kotlin.math.abs(labelCenterY.value - fieldCenterY.value) <= 10f
        )
        val cWidth = (celsiusBounds.right - celsiusBounds.left).value
        val kWidth = (kelvinBounds.right - kelvinBounds.left).value
        val cHeight = (celsiusBounds.bottom - celsiusBounds.top).value
        val kHeight = (kelvinBounds.bottom - kelvinBounds.top).value
        assertTrue("°C ($cWidth) and K ($kWidth) must have matching width", kotlin.math.abs(cWidth - kWidth) <= 0.5f)
        assertTrue("°C ($cHeight) and K ($kHeight) must have matching height", kotlin.math.abs(cHeight - kHeight) <= 0.5f)
        assertTrue("C/K buttons must be squarish ($cWidth x $cHeight)", kotlin.math.abs(cWidth - cHeight) <= 4f)

        // Verify Roast Date field is completely absent from CoffeeCard
        composeRule.onAllNodesWithText("ROAST DATE").assertCountEquals(0)

        // Toggle °C -> K inside CoffeeCard recipe block
        composeRule.onNodeWithTag("recipe_water_temp_r-temp").performScrollTo().assertTextContains("93°C")
        composeRule.onNodeWithTag("temp_unit_kelvin_r-temp").performScrollTo().performClick()
        composeRule.onNodeWithTag("recipe_water_temp_r-temp").performScrollTo().assertTextContains("366.15 K")
        assertEquals("", lastUpdatedField) // toggling display unit alone doesn't corrupt stored value
        assertEquals("", lastUpdatedValue)
    }

    // =========================================================================
    // ITEM 6: HANDWRITTEN 4-NUMBER SOLVER (ANY ORDER, OCR TYPOS, SWAP)
    // =========================================================================

    @Test
    fun testFourNumberPermutationSolverAnyOrderOcrTyposAndSwap() {
        // Explicit OCR unit typos: 40al -> 40 ml, soc -> sec
        val typoSample = "Guido\nEthiopia Sidama\n30soc / 40al / 18.2g / 6"
        val parsedTypo = CoffeeLensParser.parse(typoSample)
        assertEquals("18.2", parsedTypo.dose)
        assertEquals("6", parsedTypo.grindSetting)
        assertEquals("40", parsedTypo.yieldMl)
        assertEquals("30", parsedTypo.time)

        // Ambiguous numbers: 18 (Dose), 7 (Grind), 36 & 38 (both valid in Yield 35-40 AND Time 22-40)
        // Multiple valid permutations out of 24 -> needsCheck = true and swappable alternatives!
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        BrewRecipeOrderPrefs.savePreferredOrder(ctx, BrewRecipeOrderPrefs.DEFAULT_ORDER)
        val ambiguous = CoffeeLensParser.parse(
            text = "Guido\nEthiopia Guji\n18/7/36/38",
            preferredRecipeOrder = BrewRecipeOrderPrefs.loadPreferredOrder(ctx)
        )
        assertTrue(ambiguous.recipeNeedsCheck)
        assertTrue(ambiguous.recipeAlternatives.size > 1)
        assertEquals("18", ambiguous.dose)
        assertEquals("7", ambiguous.grindSetting)
        assertEquals("36", ambiguous.yieldMl)
        assertEquals("38", ambiguous.time)

        // Swapping via ViewModel switches to an alternative valid permutation and persists to BrewRecipeOrderPrefs
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.updateLensRawText("Guido\nEthiopia Guji\n18/7/36/38")
        assertTrue(vm.lensState.value.parsedResult.recipeNeedsCheck)
        val firstOrder = vm.lensState.value.parsedResult.recipeAppliedOrder
        vm.swapAmbiguousRecipeOrder()
        val swappedOrder = vm.lensState.value.parsedResult.recipeAppliedOrder
        assertNotEquals(firstOrder, swappedOrder)
        assertEquals("38", vm.lensState.value.parsedResult.yieldMl)
        assertEquals("36", vm.lensState.value.parsedResult.time)
        val savedOrderLabel = BrewRecipeOrderPrefs.loadPreferredOrder(ctx).joinToString("/") { it.shortLabel }
        assertEquals(swappedOrder, savedOrderLabel)
    }

    // =========================================================================
    // ITEM 7: QR CODE ONLY DIGITAL PASSPORT FILTER
    // =========================================================================

    @Test
    fun testDigitalPassportRejectsEanAndAcceptsQrUrlsOnly() {
        assertEquals("", CoffeeLensParser.normalizeValidHttpUrl("6427614000174"))
        assertEquals("", CoffeeLensParser.normalizeValidHttpUrl("MECARD:N:Evoque"))
        assertEquals("https://evoque.coffee/passport/123", CoffeeLensParser.normalizeValidHttpUrl("https://evoque.coffee/passport/123"))
        assertEquals("http://example.com/lot/a", CoffeeLensParser.normalizeValidHttpUrl("http://example.com/lot/a"))
    }

    // =========================================================================
    // ITEM 8: NON-FREEZING ASYNC VIEWMODEL SCAN QUEUE & NON-DISABLED SIDE BUTTONS
    // =========================================================================

    @Test
    fun testAsyncViewModelQueueAllowsPickingSide2WhileSide1Analyzing() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)

        val side1Gate = CompletableDeferred<Unit>()
        vm.lensPhotoScannerOverride = { uri ->
            if (uri.toString().contains("side1")) {
                side1Gate.await()
                ScannedPhotoResult(
                    page = OcrScanPage(text = "Dropshoot\nEthiopia Guji\nNatural"),
                    uprightBitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                )
            } else {
                ScannedPhotoResult(
                    page = OcrScanPage(text = "18.2/7/30/40ml\nScor SCA 86\nhttps://dropshoot.ro/p/guji"),
                    uprightBitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                )
            }
        }
        vm.lensGeminiOverride = { _, _ -> GeminiVisionOutcome.Failure("Offline test mode") }

        composeRule.setContent {
            CoffeeLensDialog(
                allCoffees = emptyList(),
                allRoasters = emptyList(),
                onDismiss = {},
                onSaveNew = {},
                viewModel = vm
            )
        }

        // Enqueue Side 1 -> it blocks on side1Gate (ANALYZING)
        vm.enqueueLensSidePhoto(LensSide.SIDE_1, Uri.parse("content://test/side1.jpg"))
        withTimeout(3000) {
            while (vm.lensState.value.side1.status != LensSideStatus.ANALYZING) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                delay(15)
            }
        }

        // Even while Side 1 is analyzing, Browse picker button remains enabled and Side 1/Side 2 buttons are removed!
        composeRule.onNodeWithTag("btn_lens_pick_photos").assertIsEnabled()
        composeRule.onAllNodesWithTag("btn_lens_pick_side1").assertCountEquals(0)
        composeRule.onAllNodesWithTag("btn_lens_pick_side2").assertCountEquals(0)

        // Enqueue Side 2 immediately without waiting for Side 1
        vm.enqueueLensSidePhoto(LensSide.SIDE_2, Uri.parse("content://test/side2.jpg"))
        assertEquals(LensSideStatus.QUEUED, vm.lensState.value.side2.status)

        // Unblock Side 1 -> both complete cleanly in serial FIFO order & merge results
        side1Gate.complete(Unit)
        withTimeout(5000) {
            while (
                vm.lensState.value.side1.status != LensSideStatus.DONE ||
                vm.lensState.value.side2.status != LensSideStatus.DONE ||
                vm.lensState.value.isGeminiRunning ||
                vm.lensState.value.parsedResult.dose.isBlank()
            ) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        val merged = vm.lensState.value.parsedResult
        assertEquals("Dropshoot", merged.roaster)
        assertEquals("Ethiopia", merged.originCountry)
        assertEquals("Guji", merged.originZone)
        assertEquals("18.2", merged.dose)
        assertEquals("40", merged.yieldMl)
        assertEquals("https://dropshoot.ro/p/guji", merged.passportUrl)
        assertEquals("", merged.waterTemp)
    }

    // =========================================================================
    // ITEM 9: CREATE vs UPDATE RECIPE (ACALEM BUG)
    // =========================================================================

    @Test
    fun testCreateAndStrictUpdateRecipeNeverOverwritesSibling() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), CoroutineScope(Job().apply { cancel() }))

        val acalemId = repo.addCoffee(
            roaster = "Dropshoot",
            name = "Acalem",
            originCountry = "Ethiopia",
            originZone = "Guji",
            process = "Natural",
            variety = "Heirloom",
            notes = "Peach"
        )
        val initialRecipes = db.coffeeDao().getCoffeeById(acalemId)!!.recipes
        assertEquals(1, initialRecipes.size)
        val r1 = initialRecipes[0]

        val r2 = repo.createRecipe(acalemId, RecipeEntity(id = "r-template", coffeeId = acalemId, grinder = "Niche", dose = "18.5", roast = "Filter"))
        assertNotEquals(r1.id, r2.id)

        // Strict update of r1 preserves r2
        repo.updateRecipe(r1.copy(dose = "19.0", roast = "Espresso"))
        val after = db.coffeeDao().getCoffeeById(acalemId)!!.recipes
        assertEquals(2, after.size)
        assertEquals("19.0", after.first { it.id == r1.id }.dose)
        assertEquals("18.5", after.first { it.id == r2.id }.dose)

        // Updating a non-existent recipe must throw instead of silently creating/overwriting
        try {
            repo.updateRecipe(r1.copy(id = "does-not-exist"))
            fail("Expected updateRecipe to throw for unknown recipe id")
        } catch (_: IllegalStateException) {
            // expected
        }
        db.close()
    }

    // =========================================================================
    // ITEM 10 & 11: COMMUNITY STAR TOGGLE + NO DELETE
    // =========================================================================

    @Test
    fun testCommunityCardHasNoDeleteAndMeets48dpStarTouchTarget() {
        var clicks = 0
        composeRule.setContent {
            CommunityRecipeCard(
                recipe = PublicRecipe(
                    id = "pub-check",
                    authorId = "real-uid-1",
                    authorName = "Andrei",
                    coffeeName = "Ethiopia Sidama",
                    roaster = "Evoque",
                    starCount = 3
                ),
                isImported = false,
                isStarred = false,
                onImport = {},
                onToggleStar = { clicks++ }
            )
        }
        composeRule.onAllNodesWithContentDescription("Delete recipe").assertCountEquals(0)
        val starNode = composeRule.onNodeWithTag("btn_star_recipe_pub-check")
        starNode.assertIsDisplayed()
        val bounds = starNode.getUnclippedBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top) >= 48.dp)
        starNode.performClick()
        assertEquals(1, clicks)
    }

    // =========================================================================
    // ITEM 12: COFFEE KNOWLEDGE COMPACT 4-TAB BAR AT 360dp & LARGE FONT SCALE
    // =========================================================================

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun testCoffeeKnowledgeTabsFitSingleRowAt360dpWithLargeFontScale() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.5f)) {
                CoffeeKnowledgeDialog(onDismiss = {})
            }
        }
        val t1 = composeRule.onNodeWithTag("knowledge_tab_origins")
        val t2 = composeRule.onNodeWithTag("knowledge_tab_varieties")
        val t3 = composeRule.onNodeWithTag("knowledge_tab_processing")

        t1.assertIsDisplayed()
        t2.assertIsDisplayed()
        t3.assertIsDisplayed()
        composeRule.onNodeWithTag("knowledge_tab_science").assertDoesNotExist()

        val b1 = t1.getUnclippedBoundsInRoot()
        val b2 = t2.getUnclippedBoundsInRoot()
        val b3 = t3.getUnclippedBoundsInRoot()

        // All 3 tabs sit on the exact same horizontal row (no wrapping) and meet 48dp height
        assertEquals(b1.top.value, b3.top.value, 2f)
        assertTrue(b1.left < b2.left && b2.left < b3.left)
        assertTrue((b1.bottom - b1.top) >= 48.dp)
    }

    @Test
    fun testMainActivityStartsWithoutCrashing() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertFalse(activity.isFinishing)
        assertFalse(activity.isDestroyed)
        controller.pause().stop().destroy()
    }

    @Test
    fun testRoomLegacyV1AndLegacyV10WithRoastDateMigrateSafelyToV11PreservingAllData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1) Legacy v1 schema -> v11 preserving coffee + recipe rows
        val v1File = File(context.cacheDir, "migration_v1_to_v11_${System.currentTimeMillis()}.db")
        if (v1File.exists()) v1File.delete()
        val v1Helper = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(v1File.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `coffees` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `roaster` TEXT NOT NULL,
                            `name` TEXT NOT NULL,
                            `origin` TEXT NOT NULL,
                            `process` TEXT NOT NULL,
                            `variety` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `recipes` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `coffeeId` TEXT NOT NULL,
                            `grinder` TEXT NOT NULL,
                            `grinderType` TEXT NOT NULL,
                            `grinderUpgrade` TEXT NOT NULL,
                            `machine` TEXT NOT NULL,
                            `dose` TEXT NOT NULL,
                            `yieldMl` TEXT NOT NULL,
                            `time` TEXT NOT NULL,
                            `grindSetting` TEXT NOT NULL,
                            `roast` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `isPublic` INTEGER NOT NULL,
                            `orderIndex` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO coffees (id, roaster, name, origin, process, variety, notes, createdAt, updatedAt) " +
                            "VALUES ('c_v1', 'Guido', 'Ethiopia Guji', 'Ethiopia · Guji', 'Natural', 'Heirloom', 'Peach', 10, 10)"
                    )
                    db.execSQL(
                        "INSERT INTO recipes (id, coffeeId, grinder, grinderType, grinderUpgrade, machine, dose, yieldMl, time, grindSetting, roast, notes, isPublic, orderIndex) " +
                            "VALUES ('r_v1', 'c_v1', 'Mignon', 'Original', '', 'Lelit', '18', '38', '28', '5', 'Espresso', '', 0, 0)"
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(v1Helper).writableDatabase.close()

        val migratedV1Db = Room.databaseBuilder(context, CoffeeDatabase::class.java, v1File.absolutePath)
            .addMigrations(
                CoffeeDatabase.MIGRATION_1_5,
                CoffeeDatabase.MIGRATION_2_5,
                CoffeeDatabase.MIGRATION_3_5,
                CoffeeDatabase.MIGRATION_4_5,
                CoffeeDatabase.MIGRATION_5_6,
                CoffeeDatabase.MIGRATION_6_7,
                CoffeeDatabase.MIGRATION_7_8,
                CoffeeDatabase.MIGRATION_8_9,
                CoffeeDatabase.MIGRATION_9_10,
                CoffeeDatabase.MIGRATION_10_11,
                CoffeeDatabase.MIGRATION_11_12,
                CoffeeDatabase.MIGRATION_12_13,
                CoffeeDatabase.MIGRATION_13_14,
                CoffeeDatabase.MIGRATION_14_15,
                CoffeeDatabase.MIGRATION_15_16
            )
            .allowMainThreadQueries()
            .build()

        val loadedV1 = migratedV1Db.coffeeDao().getCoffeeById("c_v1")
        assertTrue(loadedV1 != null)
        assertEquals("Ethiopia Guji", loadedV1!!.coffee.name)
        assertEquals(1, loadedV1.recipes.size)
        assertEquals("18", loadedV1.recipes.first().dose)
        migratedV1Db.close()
        v1File.delete()

        // 2) Legacy v10 DB that still carries removed roastDate column -> v11 rebuild removes roastDate & keeps all rows
        val v10File = File(context.cacheDir, "migration_v10_roastdate_to_v11_${System.currentTimeMillis()}.db")
        if (v10File.exists()) v10File.delete()
        val v10Helper = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(v10File.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `coffees` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `roaster` TEXT NOT NULL,
                            `name` TEXT NOT NULL,
                            `originCountry` TEXT NOT NULL,
                            `originZone` TEXT NOT NULL,
                            `farm` TEXT NOT NULL,
                            `altitude` TEXT NOT NULL,
                            `origin` TEXT NOT NULL,
                            `process` TEXT NOT NULL,
                            `variety` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `digitalPassportUrl` TEXT NOT NULL,
                            `roastLevel` TEXT NOT NULL,
                            `roastDate` TEXT NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `recipes` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `coffeeId` TEXT NOT NULL,
                            `grinder` TEXT NOT NULL,
                            `grinderType` TEXT NOT NULL,
                            `grinderUpgrade` TEXT NOT NULL,
                            `machine` TEXT NOT NULL,
                            `dose` TEXT NOT NULL,
                            `yieldMl` TEXT NOT NULL,
                            `time` TEXT NOT NULL,
                            `grindSetting` TEXT NOT NULL,
                            `waterTemp` TEXT NOT NULL,
                            `roast` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `isPublic` INTEGER NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `roasters` (
                            `name` TEXT NOT NULL PRIMARY KEY,
                            `bgHex` TEXT NOT NULL,
                            `textHex` TEXT NOT NULL,
                            `chipHex` TEXT NOT NULL,
                            `orderIndex` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `custom_regions` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `countryCanonical` TEXT NOT NULL,
                            `regionCanonical` TEXT NOT NULL,
                            `isCustom` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                    db.execSQL(
                        "INSERT INTO coffees (id, roaster, name, originCountry, originZone, farm, altitude, origin, process, variety, notes, digitalPassportUrl, roastLevel, roastDate, createdAt, updatedAt) " +
                            "VALUES ('c_v10', 'Evoque', 'Ethiopia Sidamo Bombe', 'Ethiopia', 'Sidama', 'Testi', '2000m', 'Ethiopia · Sidama', 'Natural', 'Heirloom', 'Berries', 'https://evoque.coffee/p/1', 'Medium', '2026-09-22', 200, 200)"
                    )
                    db.execSQL(
                        "INSERT INTO recipes (id, coffeeId, grinder, grinderType, grinderUpgrade, machine, dose, yieldMl, time, grindSetting, waterTemp, roast, notes, isPublic, orderIndex) " +
                            "VALUES ('r_v10', 'c_v10', 'Mignon', 'Original', '', 'Lelit', '18.2', '40', '30', '7', '93°C', 'Espresso', '', 0, 0)"
                    )
                    db.execSQL(
                        "INSERT INTO custom_regions (id, countryCanonical, regionCanonical, isCustom, createdAt) " +
                            "VALUES ('cr_1', 'Rwanda', 'Gisagara', 1, 200)"
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(v10Helper).writableDatabase.close()

        val migratedV10Db = Room.databaseBuilder(context, CoffeeDatabase::class.java, v10File.absolutePath)
            .addMigrations(
                CoffeeDatabase.MIGRATION_10_11,
                CoffeeDatabase.MIGRATION_11_12,
                CoffeeDatabase.MIGRATION_12_13,
                CoffeeDatabase.MIGRATION_13_14,
                CoffeeDatabase.MIGRATION_14_15,
                CoffeeDatabase.MIGRATION_15_16
            )
            .allowMainThreadQueries()
            .build()

        val loadedV10 = migratedV10Db.coffeeDao().getCoffeeById("c_v10")
        assertTrue(loadedV10 != null)
        assertEquals("Ethiopia Sidamo Bombe", loadedV10!!.coffee.name)
        assertEquals("https://evoque.coffee/p/1", loadedV10.coffee.digitalPassportUrl)
        assertEquals(1, loadedV10.recipes.size)
        assertEquals(1, migratedV10Db.customRegionDao().getAllCustomRegions().size)

        // Confirm roastDate column is stripped after v10 -> v11 rebuild
        val cols = mutableSetOf<String>()
        migratedV10Db.openHelper.writableDatabase.query("PRAGMA table_info(`coffees`)").use { c ->
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (idx >= 0) cols.add(c.getString(idx))
            }
        }
        assertFalse("roastDate" in cols)

        migratedV10Db.close()
        v10File.delete()
        Unit
    }

    @Test
    fun testCoffeeAppCaseMixedRoastersRenderWithoutDuplicateHeaderKeyCrash() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        val now = System.currentTimeMillis()
        val dao = CoffeeDatabase.getDatabase(app).coffeeDao()
        dao.insertCoffee(
            CoffeeEntity(
                id = "c-mix-upper",
                roaster = "Guido",
                name = "Mixed Case Lot A",
                originCountry = "Ethiopia",
                originZone = "Guji",
                origin = "Ethiopia · Guji",
                process = "Natural",
                variety = "Heirloom",
                notes = "",
                createdAt = now,
                updatedAt = now
            )
        )
        dao.insertCoffee(
            CoffeeEntity(
                id = "c-mix-lower",
                roaster = "guido",
                name = "Mixed Case Lot B",
                originCountry = "Colombia",
                originZone = "Huila",
                origin = "Colombia · Huila",
                process = "Washed",
                variety = "Caturra",
                notes = "",
                createdAt = now,
                updatedAt = now
            )
        )

        composeRule.setContent {
            com.example.ui.CoffeeApp(viewModel = vm)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Coffee Log").assertIsDisplayed()
        Unit
    }

    @Test
    fun testLensConcurrencyNoBitmapRecycleCrashAndGeminiErrorFallback() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(null, vm.startupWarning.value)

        val geminiStarted = CompletableDeferred<Unit>()
        val geminiGate = CompletableDeferred<Unit>()
        var capturedBitmapRef: Bitmap? = null

        vm.lensPhotoScannerOverride = {
            ScannedPhotoResult(
                page = OcrScanPage(text = "Dropshoot\nEthiopia Guji\nNatural\n18.2/7/30/40ml"),
                uprightBitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            )
        }
        vm.lensGeminiOverride = { bitmaps, _ ->
            capturedBitmapRef = bitmaps.firstOrNull()
            geminiStarted.complete(Unit)
            geminiGate.await()
            // Ensure bitmap was NEVER prematurely recycled while Gemini compression was running
            assertTrue(bitmaps.all { !it.isRecycled })
            throw AssertionError("Simulated Firebase AI Error")
        }

        vm.enqueueLensSidePhoto(LensSide.SIDE_1, Uri.parse("content://test/race1.jpg"))
        withTimeout(3000) {
            while (!geminiStarted.isCompleted) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                delay(15)
            }
        }

        // Trigger concurrent clear while Gemini is in flight -> must not recycle in-flight bitmap until job finishes
        assertFalse(capturedBitmapRef!!.isRecycled)
        vm.clearAllLensState()
        assertFalse(capturedBitmapRef!!.isRecycled)
        geminiGate.complete(Unit)
        delay(50)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        // Now verify throwing Error inside Gemini still leaves worker alive & falls back cleanly
        val vm2 = CoffeeViewModel(app)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(null, vm2.startupWarning.value)
        vm2.lensPhotoScannerOverride = {
            ScannedPhotoResult(
                page = OcrScanPage(text = "Dropshoot\nEthiopia Guji\nNatural\n18.2/7/30/40ml"),
                uprightBitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            )
        }
        vm2.lensGeminiOverride = { _, _ ->
            throw AssertionError("Simulated Firebase AI Init Error")
        }
        vm2.enqueueLensSidePhoto(LensSide.SIDE_1, Uri.parse("content://test/fallback.jpg"))

        withTimeout(5000) {
            while (
                vm2.lensState.value.side1.status != LensSideStatus.DONE ||
                vm2.lensState.value.isGeminiRunning ||
                vm2.lensState.value.parsedResult.roaster.isBlank()
            ) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        assertFalse(vm2.lensState.value.isGeminiRunning)
        assertEquals("Dropshoot", vm2.lensState.value.parsedResult.roaster)
        assertEquals("18.2", vm2.lensState.value.parsedResult.dose)
    }

    @Test
    fun testLensDialogUpdateExistingEmptyLibraryAndPickersDoNotCrash() {
        var savedCount = 0
        composeRule.setContent {
            CoffeeLensDialog(
                allCoffees = emptyList(),
                allRoasters = emptyList(),
                onDismiss = {},
                onSaveNew = { savedCount++ },
                onUpdateExisting = { _, _ -> fail("Should fall back to onSaveNew when library is empty") }
            )
        }

        composeRule.onNodeWithTag("tab_lens_update_existing").performClick()
        composeRule.onNodeWithTag("btn_lens_pick_photos").performClick()
        composeRule.onAllNodesWithTag("btn_lens_pick_side1").assertCountEquals(0)
        composeRule.onAllNodesWithTag("btn_lens_pick_side2").assertCountEquals(0)
        composeRule.onNodeWithTag("btn_lens_add_confirm").performClick()

        composeRule.waitForIdle()
        assertEquals(1, savedCount)
    }

    @Test
    fun testCrashReporterKeepsLastThreeTracesAndReadsPending() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        com.example.util.CrashReporter.dismissPendingCrashTrace(context)
        repeat(5) { idx ->
            com.example.util.CrashReporter.persistCrashTrace(
                context = context,
                thread = Thread.currentThread(),
                throwable = IllegalStateException("Test crash #$idx")
            )
        }
        val files = com.example.util.CrashReporter.getSavedCrashFiles(context)
        assertEquals(3, files.size)
        val pending = com.example.util.CrashReporter.getPendingCrashTrace(context)
        assertTrue(pending != null && pending.contains("Test crash #4"))
        com.example.util.CrashReporter.dismissPendingCrashTrace(context)
        assertEquals(null, com.example.util.CrashReporter.getPendingCrashTrace(context))
    }

    @Test
    fun testGeminiScannerModelConstantAndErrorMessages() {
        assertEquals("gemini-3.8-flash", com.example.data.lens.CoffeeLensGeminiScanner.MODEL_NAME)
        assertEquals(
            "Could not scan photo cleanly",
            com.example.util.CameraHelper.PHOTO_SCAN_OOM_ERROR
        )
        val offlineMsg = com.example.data.lens.CoffeeLensGeminiScanner.formatReadableAiError(
            java.net.UnknownHostException("Unable to resolve host")
        )
        assertTrue(offlineMsg.contains("offline OCR", ignoreCase = true))
        val appCheckMsg = com.example.data.lens.CoffeeLensGeminiScanner.formatReadableAiError(
            RuntimeException("403 App Check token invalid")
        )
        assertTrue(appCheckMsg.contains("App Check", ignoreCase = true))
        val modelMsg = com.example.data.lens.CoffeeLensGeminiScanner.formatReadableAiError(
            RuntimeException("404 Model not found")
        )
        assertTrue(modelMsg.contains("gemini-3.8-flash"))
    }

    @Test
    fun testCameraHelperShutdownAndPostShutdownCallsDoNotThrow() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val helper = CameraHelper(context)
        assertFalse(helper.isClosed)

        helper.pauseLiveAnalysis()
        helper.shutdown()
        assertTrue(helper.isClosed)

        // Calling shutdown twice and invoking scan APIs after shutdown must never throw RejectedExecutionException
        helper.shutdown()
        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        helper.scanTextFromBitmap(bmp, onSuccess = {}, onError = {})
        var uriError: Throwable? = null
        helper.scanTextAndBarcodeFromUri(
            uri = Uri.parse("content://test/after_shutdown.jpg"),
            onSuccess = { _, _ -> },
            onError = { uriError = it }
        )
        assertTrue(uriError is IllegalStateException)
        bmp.recycle()
    }

    @Test
    fun testDebugAppCheckHelperProvidedInDebugAndConfigureAppCheckIsSafe() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        assertTrue(com.example.util.getDebugAppCheckProviderFactory() != null)
        // Must not throw even when FirebaseApp / Play Services is unavailable in headless unit tests
        com.example.util.configureAppCheck(context, null)
    }

    @Test
    fun testCommunityDialogScrollsToLastCardAndSupportsAuthorDeleteOnly() {
        val ownUid = "uid-owner-1"
        val otherUid = "uid-other-2"
        val recipes = (1..12).map { idx ->
            PublicRecipe(
                id = "pub-$idx",
                authorId = if (idx == 12) ownUid else otherUid,
                authorName = if (idx == 12) "OwnerUser" else "OtherUser$idx",
                coffeeName = "Lot Number $idx",
                roaster = "Roaster $idx",
                dose = "18g",
                yieldMl = "36g",
                time = "28s",
                starCount = idx
            )
        }
        var deletedRecipe: PublicRecipe? = null

        composeRule.setContent {
            com.example.ui.dialogs.CommunityRecipesDialog(
                publicRecipes = recipes,
                searchQuery = "",
                onSearchQueryChange = {},
                onImportRecipe = {},
                starredRecipeIds = emptySet(),
                onToggleStar = {},
                currentUserId = ownUid,
                onDeleteRecipe = { deletedRecipe = it },
                onDismiss = {}
            )
        }

        // Scroll to the very last item (index 11 -> pub-12) and assert it displays cleanly
        composeRule.onNodeWithTag("community_recipes_list").performScrollToIndex(recipes.lastIndex)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Lot Number 12").assertIsDisplayed()

        // Delete button must NOT appear on other users' recipes, ONLY on authorId == currentUserId
        composeRule.onAllNodesWithContentDescription("Delete from Community").assertCountEquals(1)
        composeRule.onNodeWithTag("btn_delete_public_recipe_pub-12").performClick()
        composeRule.waitForIdle()

        // Confirmation dialog triggers onDeleteRecipe
        composeRule.onNodeWithTag("btn_confirm_delete_public_recipe").performClick()
        composeRule.waitForIdle()
        assertEquals("pub-12", deletedRecipe?.id)
    }

    @Test
    fun testEvoqueOcrTypoCoffeeRostersAndHandwrittenRecipeVariants() {
        // Vertical logo + "COFFEE ROSTERS" OCR typo + space-separated handwritten recipe
        val typoEvoqueText = """
            evoque
            COFFEE ROSTERS
            Etiopia, Sidamo, Bombe
            Procesare: Natural
            18,2 7 30 40
        """.trimIndent()
        val parsed = CoffeeLensParser.parse(typoEvoqueText)
        assertEquals("Evoque", parsed.roaster)
        assertEquals("Ethiopia Sidamo Bombe", parsed.name)
        assertFalse(parsed.name.contains("roster", ignoreCase = true))
        assertEquals("18.2", parsed.dose)
        assertEquals("7", parsed.grindSetting)
        assertEquals("30", parsed.time)
        assertEquals("40", parsed.yieldMl)

        // Comma-separated handwritten recipe
        val commaParsed = CoffeeLensParser.parse("Evoque\nEtiopia Sidamo Bombe\n18.2, 7, 30, 40")
        assertEquals("18.2", commaParsed.dose)
        assertEquals("7", commaParsed.grindSetting)
        assertEquals("30", commaParsed.time)
        assertEquals("40", commaParsed.yieldMl)

        // Newline-separated handwritten recipe
        val newlineParsed = CoffeeLensParser.parse("Evoque\nEtiopia Sidamo Bombe\n18.2\n7\n30\n40")
        assertEquals("18.2", newlineParsed.dose)
        assertEquals("7", newlineParsed.grindSetting)
        assertEquals("30", newlineParsed.time)
        assertEquals("40", newlineParsed.yieldMl)

        // Lowercase 'l' misread for '/' slash separator
        val slashMistypedL = CoffeeLensParser.parse("Evoque\nEtiopia Sidamo Bombe\n18.2 l 7 l 30 l 40")
        assertEquals("18.2", slashMistypedL.dose)
        assertEquals("7", slashMistypedL.grindSetting)
        assertEquals("30", slashMistypedL.time)
        assertEquals("40", slashMistypedL.yieldMl)
    }

    @Test
    fun testMergeGeminiAndOcrRejectsCoffeeRostersNameAndFillsHandwrittenRecipe() {
        val rawText = """
            evoque
            COFFEE ROSTERS
            Etiopia, Sidamo, Bombe
            18,2 7 30 40
        """.trimIndent()
        val ocr = CoffeeLensParser.parse(rawText)
        // Simulate Gemini returning "coffee rosters" as coffee name and only partial dose
        val gemini = ParsedLensResult(
            roaster = "Evoque",
            name = "coffee rosters",
            originCountry = "Ethiopia",
            originZone = "Sidama",
            dose = "18.2",
            grindSetting = "",
            time = "",
            yieldMl = ""
        )
        val merged = CoffeeLensParser.mergeGeminiAndOcr(
            gemini = gemini,
            ocr = ocr,
            rawText = rawText
        )
        assertEquals("Evoque", merged.roaster)
        assertEquals("Ethiopia Sidamo Bombe", merged.name)
        assertEquals("18.2", merged.dose)
        assertEquals("7", merged.grindSetting)
        assertEquals("30", merged.time)
        assertEquals("40", merged.yieldMl)
    }

    @Test
    fun testRealUploadedEvoqueFrontAndBackOcrErrorsExtractedCleanly() {
        val frontOcr = OcrScanPage(
            text = """
                evoquc
                COF FEE ROASTERS
                ETIOPIA SIDAMO
                BENSA BOMBE
                FRUCTE TROPICALE
                CĂPȘUNI
                BERGAMOTĂ
                NATURALA
                ESPRESSO
                WWW.EVOQUE.COFFEE
            """.trimIndent(),
            lines = listOf(
                OcrLineBox(text = "evoquc", left = 40, top = 100, right = 110, bottom = 520, angle = 90f),
                OcrLineBox(text = "COF FEE ROASTERS", left = 12, top = 110, right = 38, bottom = 500, angle = 90f),
                OcrLineBox(text = "ETIOPIA SIDAMO", left = 180, top = 120, right = 500, bottom = 160, angle = 0f),
                OcrLineBox(text = "BENSA BOMBE", left = 180, top = 165, right = 480, bottom = 205, angle = 0f),
                OcrLineBox(text = "FRUCTE TROPICALE", left = 180, top = 240, right = 500, bottom = 275, angle = 0f),
                OcrLineBox(text = "CĂPȘUNI", left = 180, top = 280, right = 360, bottom = 310, angle = 0f),
                OcrLineBox(text = "BERGAMOTĂ", left = 180, top = 315, right = 400, bottom = 345, angle = 0f),
                OcrLineBox(text = "NATURALA", left = 180, top = 390, right = 380, bottom = 420, angle = 0f),
                OcrLineBox(text = "ESPRESSO", left = 180, top = 460, right = 360, bottom = 490, angle = 0f),
                OcrLineBox(text = "WWW.EVOQUE.COFFEE", left = 180, top = 530, right = 480, bottom = 560, angle = 0f)
            )
        )
        val backOcr = OcrScanPage(
            text = """
                CAFEA DE SPECIALITATE
                SINGLE ORIGIN
                ETIOPIA SIDAMO
                BOMBE
                O cafea procesata natural, bogata si complexa, vibrant fructata si cu o eleganta florala.
                Termen de valabilitate: 12 luni. Perioada de odihna de la data prajirii: 3 zile
                BOABE/250GR
                0 704384 307648
                evoquc
                COF FEE ROASTERS
                Origine Etiopia, Sidamo, Bombe
                Ferma Testi Coffee
                Varietatea Arablca, Heirloom
                Procesare Naturala
                Altitudine 2000 m
                Aciditate Medie
                Scor SCA 86
                Data prajirii 19 OCT. 2026
                18,2/7/30/hoal WWW.EVOQUE.COFFEE
            """.trimIndent()
        )
        // Unrelated coffee in library that must NEVER bleed into Evoque scan
        val otherSidamoCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "other-sidamo",
                roaster = "Dropshoot",
                name = "Ethiopia Sidamo",
                originCountry = "Ethiopia",
                originZone = "Sidama",
                altitude = "1700m",
                origin = "Ethiopia · Sidama",
                process = "Washed",
                variety = "Bourbon",
                notes = "Citrus, pineapple",
                roastLevel = "Light"
            ),
            recipes = emptyList()
        )

        val parsed = CoffeeLensParser.parsePages(
            pages = listOf(frontOcr, backOcr),
            knownRoasters = listOf("Guido", "Dropshoot"),
            existingCoffees = listOf(otherSidamoCoffee)
        )

        assertEquals("Evoque", parsed.roaster)
        assertFalse(parsed.name.contains("roster", ignoreCase = true))
        assertFalse(parsed.name.contains("cof fee", ignoreCase = true))
        assertTrue(parsed.name.contains("Bombe", ignoreCase = true))
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("Sidama", parsed.originZone)
        assertEquals("2000m", parsed.altitude)
        assertEquals("Testi Coffee", parsed.farm)
        assertEquals("Natural", parsed.process)
        assertEquals("Heirloom", parsed.variety)
        assertFalse(parsed.variety.contains("Arablca", ignoreCase = true))
        assertEquals("", parsed.roastLevel)
        assertEquals("Espresso", parsed.roast)
        assertTrue(parsed.notes.contains("Tropical", ignoreCase = true))
        assertTrue(parsed.notes.contains("Strawberr", ignoreCase = true))
        assertFalse(parsed.notes.contains("pineapple", ignoreCase = true))
        assertEquals("18.2", parsed.dose)
        assertEquals("7", parsed.grindSetting)
        assertEquals("30", parsed.time)
        assertEquals("40", parsed.yieldMl)
    }
}



