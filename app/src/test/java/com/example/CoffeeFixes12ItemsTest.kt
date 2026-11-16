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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
        assertEquals("22.09.2026", parsed.roastDate)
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
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(helperConfig).writableDatabase.close()

        val roomDb = Room.databaseBuilder(context, CoffeeDatabase::class.java, dbFile.absolutePath)
            .addMigrations(CoffeeDatabase.MIGRATION_8_9)
            .allowMainThreadQueries()
            .build()

        val loaded = roomDb.coffeeDao().getCoffeeById("c_v8")
        assertTrue(loaded != null)
        assertEquals("Rwanda Gisagara", loaded!!.coffee.name)
        assertEquals("", loaded.coffee.roastLevel)
        assertEquals("", loaded.coffee.roastDate)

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
        assertEquals("19 Oct 2026", parsed.roastDate)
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

        // Compose UI test: 5-option RoastProfileSelectorCell renders all 5 options and updates to Moka pot / Ibrik / Omni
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
        composeRule.onNodeWithTag("roast_selector_test_moka_pot").assertIsDisplayed()
        composeRule.onNodeWithTag("roast_selector_test_ibrik").assertIsDisplayed()
        composeRule.onNodeWithTag("roast_selector_test_omni").assertIsDisplayed()
        composeRule.onNodeWithTag("roast_selector_test_ibrik").performClick()
        assertEquals("Ibrik", selectedRoast)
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

        // Even while Side 1 is analyzing, BOTH Side 1 & Side 2 picker buttons remain enabled in UI!
        composeRule.onNodeWithTag("btn_lens_pick_photos").assertIsEnabled()
        composeRule.onNodeWithTag("btn_lens_pick_side1").assertIsEnabled()
        composeRule.onNodeWithTag("btn_lens_pick_side2").assertIsEnabled()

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
        val t4 = composeRule.onNodeWithTag("knowledge_tab_science")

        t1.assertIsDisplayed()
        t2.assertIsDisplayed()
        t3.assertIsDisplayed()
        t4.assertIsDisplayed()

        val b1 = t1.getUnclippedBoundsInRoot()
        val b2 = t2.getUnclippedBoundsInRoot()
        val b3 = t3.getUnclippedBoundsInRoot()
        val b4 = t4.getUnclippedBoundsInRoot()

        // All 4 tabs sit on the exact same horizontal row (no wrapping) and meet 48dp height
        assertEquals(b1.top.value, b4.top.value, 2f)
        assertTrue(b1.left < b2.left && b2.left < b3.left && b3.left < b4.left)
        assertTrue((b1.bottom - b1.top) >= 48.dp)
    }
}
