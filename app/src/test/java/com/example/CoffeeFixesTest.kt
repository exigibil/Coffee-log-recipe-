package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.OcrScanPage
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.model.PublicRecipe
import com.example.data.origin.CoffeeCountries
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.ImportMode
import com.example.ui.components.CoffeeCard
import com.example.ui.dialogs.CommunityRecipeCard
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.util.CameraHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoffeeFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // ITEM 1: COUNTRY -> REGION MATCHING (Atlas + Alias + OCR + Contradictions)
    // =========================================================================

    @Test
    fun testCountryRegionCanonicalMappingAndAliases() {
        // Ethiopia alias Sidamo -> canonical Sidama
        val (country1, region1) = CoffeeCountries.resolveCountryAndRegion("Ethiopia", "Sidamo")
        assertEquals("Ethiopia", country1)
        assertEquals("Sidama", region1)

        // Ethiopia "Sidama, Aroresa" -> canonical Sidama (no coffee name spillover)
        val (country2, region2) = CoffeeCountries.resolveCountryAndRegion("Ethiopia", "Sidama, Aroresa")
        assertEquals("Ethiopia", country2)
        assertEquals("Sidama", region2)

        // OCR typo tolerance in Ethiopia region ("Yirgachefe" -> "Yirgacheffe", "Ghimbi" -> "Nekemte (Lekempti)" or Lekempti alias)
        val (country3, region3) = CoffeeCountries.resolveCountryAndRegion("Ethiopia", "Yirgachefe")
        assertEquals("Ethiopia", country3)
        assertEquals("Yirgacheffe", region3)

        // Contradiction check: Colombia + Sidamo must NOT remain contradictory!
        val (fixedCountry, fixedRegion) = CoffeeCountries.resolveCountryAndRegion("Colombia", "Sidamo")
        assertEquals("Ethiopia", fixedCountry)
        assertEquals("Sidama", fixedRegion)

        // Unmatched garbage region text must NOT be copied raw when country is known
        val (keptCountry, clearedRegion) = CoffeeCountries.resolveCountryAndRegion("Colombia", "Xyz Nonexistent Gibberish 999")
        assertEquals("Colombia", keptCountry)
        assertEquals("", clearedRegion)
    }

    @Test
    fun testScanDoesNotDeriveRegionFromNameOrFillAltitudeFromAtlas() {
        // Bag without region or altitude -> both remain empty (no Atlas altitude autofill!)
        val minimalBag = """
            Dropshoot
            Ethiopia
            Natural
            Heirloom
        """.trimIndent()
        val parsed = CoffeeLensParser.parse(minimalBag)
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("", parsed.originZone)
        assertEquals("", parsed.altitude)

        // Bag with ambiguous/unrecognized region text -> never copies raw unverified region
        val rawRegionBag = """
            Guido
            Colombia
            Region: Unknown Random Valley Text
            Washed
        """.trimIndent()
        val parsedRaw = CoffeeLensParser.parse(rawRegionBag)
        assertEquals("Colombia", parsedRaw.originCountry)
        assertEquals("", parsedRaw.originZone)
    }

    // =========================================================================
    // ITEM 2: QR CODE -> DIGITAL PASSPORT (URL, Migration 7->8, Upsert, UI)
    // =========================================================================

    @Test
    fun testDigitalPassportUrlPreservesFullPathAndRejectsUnsafeSchemes() {
        val fullHttps = "https://roaster.example.com/coffees/aroresa?lot=2026-09&utm_source=qr#section"
        assertEquals(fullHttps, CoffeeLensParser.normalizeValidHttpUrl(fullHttps))

        val httpUrl = "http://trace.roaster.ro/lot/42"
        assertEquals(httpUrl, CoffeeLensParser.normalizeValidHttpUrl(httpUrl))

        val parsedFromOcrAndBadQr = CoffeeLensParser.parsePages(
            pages = listOf(OcrScanPage(text = "QR trace: $fullHttps", barcodeUrl = "javascript:alert(1)"))
        )
        assertEquals(fullHttps, parsedFromOcrAndBadQr.passportUrl)

        val parsedFromValidQr = CoffeeLensParser.parsePages(
            pages = listOf(OcrScanPage(text = "Guido Aroresa", barcodeUrl = fullHttps))
        )
        assertEquals(fullHttps, parsedFromValidQr.passportUrl)

        assertEquals("", CoffeeLensParser.normalizeValidHttpUrl("javascript:alert(1)"))
        assertEquals("", CoffeeLensParser.normalizeValidHttpUrl("file:///etc/passwd"))
        assertEquals("", CoffeeLensParser.normalizeValidHttpUrl("intent://foo#Intent;end"))
    }

    @Test
    fun testRoomMigration7To8PreservesExistingCoffeesAndRecipes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_7_to_8_test.db")
        if (dbFile.exists()) dbFile.delete()

        // Create authentic v7 database without digitalPassportUrl column
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `coffees` (
                            `id` TEXT NOT NULL,
                            `roaster` TEXT NOT NULL,
                            `name` TEXT NOT NULL,
                            `originCountry` TEXT NOT NULL DEFAULT '',
                            `originZone` TEXT NOT NULL DEFAULT '',
                            `farm` TEXT NOT NULL DEFAULT '',
                            `altitude` TEXT NOT NULL DEFAULT '',
                            `origin` TEXT NOT NULL,
                            `process` TEXT NOT NULL,
                            `variety` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `recipes` (
                            `id` TEXT NOT NULL,
                            `coffeeId` TEXT NOT NULL,
                            `grinder` TEXT NOT NULL,
                            `grinderType` TEXT NOT NULL,
                            `grinderUpgrade` TEXT NOT NULL,
                            `machine` TEXT NOT NULL,
                            `dose` TEXT NOT NULL,
                            `yieldMl` TEXT NOT NULL,
                            `time` TEXT NOT NULL,
                            `grindSetting` TEXT NOT NULL,
                            `waterTemp` TEXT NOT NULL DEFAULT '',
                            `roast` TEXT NOT NULL,
                            `notes` TEXT NOT NULL,
                            `isPublic` INTEGER NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            PRIMARY KEY(`id`),
                            FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `roasters` (
                            `name` TEXT NOT NULL,
                            `bgHex` TEXT NOT NULL,
                            `textHex` TEXT NOT NULL,
                            `chipHex` TEXT NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            PRIMARY KEY(`name`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO coffees (id, roaster, name, originCountry, originZone, farm, altitude, origin, process, variety, notes, createdAt, updatedAt) " +
                            "VALUES ('c_v7', 'Guido', 'Acalem', 'Ethiopia', 'Guji', '', '2000m', 'Ethiopia · Guji', 'Natural', 'Heirloom', 'Peach', 100, 100)"
                    )
                    db.execSQL(
                        "INSERT INTO recipes (id, coffeeId, grinder, grinderType, grinderUpgrade, machine, dose, yieldMl, time, grindSetting, waterTemp, roast, notes, isPublic, orderIndex) " +
                            "VALUES ('r_v7', 'c_v7', 'Mignon', 'Original', '', 'Lelit Anna', '18.2', '40', '28', '2.5', '93°C', 'Espresso', 'Sweet', 0, 0)"
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val rawHelper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        rawHelper.writableDatabase.close()

        // Open with Room v16 + MIGRATION_7_8 .. MIGRATION_15_16
        val roomDb = Room.databaseBuilder(context, CoffeeDatabase::class.java, dbFile.absolutePath)
            .addMigrations(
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

        runBlocking {
            val loaded = roomDb.coffeeDao().getCoffeeById("c_v7")
            assertTrue(loaded != null)
            assertEquals("Acalem", loaded!!.coffee.name)
            assertEquals("", loaded.coffee.digitalPassportUrl)
            assertEquals(1, loaded.recipes.size)
            assertEquals("18.2", loaded.recipes.first().dose)
            assertEquals(com.example.data.local.entity.RECIPE_TYPE_ESPRESSO, loaded.recipes.first().recipeType)
            assertEquals("", loaded.recipes.first().brewMethod)
            assertEquals("", loaded.recipes.first().targetWaterMl)
            assertEquals("", loaded.recipes.first().pourStagesJson)
        }
        roomDb.close()
        dbFile.delete()
    }

    @Test
    fun testRescanningSameCoffeeUpdatesPassportWithoutCreatingDuplicateAndExportRoundTrips() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), CoroutineScope(Job().apply { cancel() }))

        val existingCoffee = CoffeeEntity(
            id = "c-aroresa",
            roaster = "Guido",
            name = "Aroresa",
            originCountry = "Ethiopia",
            originZone = "Sidama",
            origin = "Ethiopia · Sidama",
            process = "Washed",
            variety = "Heirloom",
            notes = "Papaya",
            digitalPassportUrl = ""
        )
        db.coffeeDao().insertCoffee(existingCoffee)
        db.coffeeDao().insertRecipe(
            RecipeEntity(
                id = "r-aroresa",
                coffeeId = "c-aroresa",
                grinder = "Mignon",
                machine = "Lelit Anna",
                dose = "18.2",
                yieldMl = "40",
                time = "30"
            )
        )

        val scanResult = CoffeeLensParser.parse(
            "Guido\nAroresa\nEthiopia\nSidama\nhttps://guido.ro/lot/aroresa?origin=qr"
        )
        val returnedId = repo.upsertCoffeeFromLens(scanResult)

        assertEquals("c-aroresa", returnedId)
        assertEquals(1, db.coffeeDao().getCoffeeCount())
        val updated = db.coffeeDao().getCoffeeById("c-aroresa")!!.coffee
        assertEquals("https://guido.ro/lot/aroresa?origin=qr", updated.digitalPassportUrl)

        // Export JSON + CSV round-trip
        val allWithRecipes = db.coffeeDao().getAllCoffeesList()
        val roasters = db.roasterDao().getRoastersList()
        val jsonBackup = repo.exportToJSON(allWithRecipes, roasters)
        val csvBackup = repo.exportToCSV(allWithRecipes)
        val jsonRoot = org.json.JSONObject(jsonBackup)
        assertEquals(
            "https://guido.ro/lot/aroresa?origin=qr",
            jsonRoot.getJSONArray("coffees").getJSONObject(0).getString("digitalPassportUrl")
        )
        assertTrue(csvBackup.contains("digitalPassportUrl"))
        assertTrue(csvBackup.contains("https://guido.ro/lot/aroresa?origin=qr"))

        // Re-import JSON into a fresh DB
        val db2 = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo2 = CoffeeRepository(db2.coffeeDao(), db2.roasterDao(), CoroutineScope(Job().apply { cancel() }))
        val importResult = repo2.importData(jsonBackup, ImportMode.REPLACE)
        assertTrue(importResult.isSuccess)
        assertEquals(
            "https://guido.ro/lot/aroresa?origin=qr",
            db2.coffeeDao().getCoffeeById("c-aroresa")!!.coffee.digitalPassportUrl
        )
        db.close()
        db2.close()
    }

    @Test
    fun testCoffeeCardShowsDigitalPassportButtonOnlyWhenUrlIsValid() {
        val coffeeWithPassport = CoffeeEntity(
            id = "c-with-qr",
            roaster = "Guido",
            name = "Aroresa",
            originCountry = "Ethiopia",
            originZone = "Sidama",
            origin = "Ethiopia · Sidama",
            process = "Washed",
            variety = "Heirloom",
            notes = "Papaya",
            digitalPassportUrl = "https://guido.ro/passport/aroresa"
        )
        val coffeeWithoutPassport = coffeeWithPassport.copy(id = "c-no-qr", digitalPassportUrl = "")

        composeRule.setContent {
            CoffeeCard(
                coffeeWithRecipes = CoffeeWithRecipes(coffeeWithPassport, emptyList()),
                roasterEntity = null,
                allRoasters = emptyList(),
                onUpdateCoffeeField = { _, _, _ -> },
                onUpdateRecipeField = { _, _, _, _ -> },
                onAddRecipe = {},
                onDeleteRecipe = { _, _ -> },
                onDeleteCoffee = {},
                onCopyCoffee = { _, _ -> }
            )
            CoffeeCard(
                coffeeWithRecipes = CoffeeWithRecipes(coffeeWithoutPassport, emptyList()),
                roasterEntity = null,
                allRoasters = emptyList(),
                onUpdateCoffeeField = { _, _, _ -> },
                onUpdateRecipeField = { _, _, _, _ -> },
                onAddRecipe = {},
                onDeleteRecipe = { _, _ -> },
                onDeleteCoffee = {},
                onCopyCoffee = { _, _ -> }
            )
        }

        composeRule.onNodeWithTag("btn_digital_passport_c-with-qr").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_digital_passport_c-no-qr").assertDoesNotExist()
    }

    // =========================================================================
    // ITEM 3: RECIPE EDIT IN-PLACE (NO DUPLICATES ON Acalem/Mignon/Lelit Anna)
    // =========================================================================

    @Test
    fun testEditingRecipeUpdatesInPlaceWithoutDuplicatingDuringCloudMerge() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), CoroutineScope(Job().apply { cancel() }))

        val coffee = CoffeeEntity(
            id = "c-acalem",
            roaster = "Dropshoot",
            name = "Acalem",
            originCountry = "Ethiopia",
            originZone = "Guji",
            origin = "Ethiopia · Guji",
            process = "Natural",
            variety = "Heirloom",
            notes = "Peach"
        )
        val recipe = RecipeEntity(
            id = "r-acalem-mignon",
            coffeeId = "c-acalem",
            grinder = "Mignon",
            machine = "Lelit Anna",
            dose = "18.2",
            yieldMl = "40",
            time = "28"
        )
        db.coffeeDao().insertCoffee(coffee)
        db.coffeeDao().insertRecipe(recipe)

        // Update dose 18.2 -> 19
        repo.updateRecipeField("c-acalem", "r-acalem-mignon", "dose", "19")

        val afterEdit = db.coffeeDao().getCoffeeById("c-acalem")!!
        assertEquals(1, afterEdit.recipes.size)
        assertEquals("r-acalem-mignon", afterEdit.recipes.first().id)
        assertEquals("19", afterEdit.recipes.first().dose)

        // Incoming cloud snapshot echoing stale 18.2 while recipe ID is protected OR same ID with different field
        repo.mergeCoffeesAndRecipes(
            incomingCoffees = listOf(CoffeeWithRecipes(coffee, listOf(recipe.copy(dose = "18.2")))),
            incomingRoasters = emptyList(),
            protectedRecipeIds = setOf("r-acalem-mignon")
        )

        val afterProtectedMerge = db.coffeeDao().getCoffeeById("c-acalem")!!
        assertEquals(1, afterProtectedMerge.recipes.size)
        assertEquals("19", afterProtectedMerge.recipes.first().dose)

        // Incoming cloud snapshot matching same coffee & same (grinder, machine) with a DIFFERENT recipe ID
        // must update in-place rather than inserting a second duplicate Mignon/Lelit Anna recipe
        repo.mergeCoffeesAndRecipes(
            incomingCoffees = listOf(CoffeeWithRecipes(coffee, listOf(recipe.copy(id = "r-remote-other-id", dose = "19")))),
            incomingRoasters = emptyList()
        )
        val afterDeduplicatedMerge = db.coffeeDao().getCoffeeById("c-acalem")!!
        assertEquals(1, afterDeduplicatedMerge.recipes.size)

        // Duplicate detector identifies true duplicates without deleting automatically
        db.coffeeDao().insertRecipe(recipe.copy(id = "r-duplicate-copy", dose = "19"))
        val groups = repo.findDuplicateRecipeGroups()
        assertEquals(1, groups.size)
        assertEquals(1, groups.first().duplicates.size)
        assertEquals(2, db.coffeeDao().getCoffeeById("c-acalem")!!.recipes.size) // Not auto-deleted

        db.close()
    }

    // =========================================================================
    // ITEM 4: COMMUNITY CARD — NO DELETE BUTTON + RATE STAR TOGGLE
    // =========================================================================

    @Test
    fun testCommunityRecipeCardHasStarToggleAndNoDeleteButton() {
        var starClickedCount = 0
        val sample = PublicRecipe(
            id = "pub-1",
            authorId = "user-abc",
            authorName = "Elena",
            coffeeName = "Aroresa",
            roaster = "Guido",
            origin = "Ethiopia · Sidama",
            process = "Washed",
            variety = "Heirloom",
            tastingNotes = "Papaya, Passion Fruit",
            grinder = "Mignon",
            machine = "Lelit Anna",
            dose = "18.2",
            yieldMl = "40",
            time = "30",
            starCount = 7
        )

        composeRule.setContent {
            CommunityRecipeCard(
                recipe = sample,
                isImported = false,
                isStarred = false,
                onImport = {},
                onToggleStar = { starClickedCount++ }
            )
        }

        // Delete button must NOT exist in Community card
        composeRule.onAllNodesWithContentDescription("Delete recipe").assertCountEquals(0)
        composeRule.onNodeWithText("Delete").assertDoesNotExist()

        // Star button and count are displayed and interactive
        composeRule.onNodeWithTag("btn_star_recipe_pub-1").assertIsDisplayed()
        composeRule.onNodeWithText("7").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Star recipe").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_star_recipe_pub-1").performClick()
        assertEquals(1, starClickedCount)
    }
}
