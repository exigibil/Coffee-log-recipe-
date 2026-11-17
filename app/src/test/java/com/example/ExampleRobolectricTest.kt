package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.ImportMode
import com.example.data.seed.SeedData
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.CoffeeSortOption
import com.example.ui.CoffeeViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun readStringFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Coffee Log", appName)
    }

    @Test
    fun testSeedDataIntegrity() {
        val seedCoffees = SeedData.getInitialCoffeesWithRecipes()
        val seedRoasters = SeedData.getInitialRoasters()
        assertEquals(61, seedCoffees.size)
        assertEquals(16, seedRoasters.size)
        assertTrue(seedRoasters.any { it.name == "Guido" })
        assertTrue(seedRoasters.any { it.name == "Mabo" })
        assertTrue(seedRoasters.any { it.name == "Dropshoot" })
    }

    @Test
    fun testCoffeeLensExtractionRules() {
        // Label text with numbers:
        // 18.4 (between 16 and 20 -> Dose)
        // 40 (between 30 and 45 -> Yield)
        // 28 (between 23 and 40 -> Time)
        // 1.5 (between 0.1 and 19 -> Grind)
        val sampleLabel = """
            Guido Coffee Roasters
            William Segura
            Costa Rica · Tarrazu, 1750m
            Thermal Fermentation Catuai
            Cherry, currant
            Dose 18.4g, Yield 40ml, Time 28s, Grind 1.5
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(sampleLabel)
        assertEquals("Guido", parsed.roaster)
        assertEquals("William Segura", parsed.name)
        assertEquals("18.4", parsed.dose)
        assertEquals("40", parsed.yieldMl)
        assertEquals("28", parsed.time)
        assertEquals("1.5", parsed.grindSetting)
        assertEquals("Original", parsed.grinderType)
    }

    @Test
    fun testCoffeeLensUpgradedGrinderRule() {
        val upgradedLabel = """
            Guido Diego Bermudez
            Washed w/ Thermal Shock Castillo
            Upgraded SSP burrs
            18.2g in, 40ml out, 6.5 grind
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(upgradedLabel)
        assertEquals("Guido", parsed.roaster)
        assertEquals("18.2", parsed.dose)
        assertEquals("40", parsed.yieldMl)
        assertEquals("6.5", parsed.grindSetting)
        assertEquals("Upgrade", parsed.grinderType)
        assertEquals("SSP Burrs", parsed.grinderUpgrade)
    }

    @Test
    fun testCoffeeLensExactUserRanges() {
        // Range rules:
        // 16 to 20 are grams (dose)
        // 30 to 45 are ml (yield)
        // 0.1 to 19 are grind settings
        // 23 to 40 are seconds (time)
        val testText = "Brew note: 19.5 with 36.5 for 27.5 and setting 2.8"
        val parsed = CoffeeLensParser.parse(testText)
        assertEquals("19.5", parsed.dose)
        assertEquals("36.5", parsed.yieldMl)
        assertEquals("27.5", parsed.time)
        assertEquals("2.8", parsed.grindSetting)
    }

    @Test
    fun testHandwrittenRecipePatternDoseYieldTimeGrind() {
        // Pattern: 17-20g, 35-40ml, 22-40s, 0.1-30.0 grind
        // Sequence: Dose / Yield / Time / Grind
        val label1 = "Recipe handwritten on bag: 18 / 38 / 28 / 14"
        val parsed1 = CoffeeLensParser.parse(label1)
        assertEquals("18", parsed1.dose)
        assertEquals("38", parsed1.yieldMl)
        assertEquals("28", parsed1.time)
        assertEquals("14", parsed1.grindSetting)

        // Decimal grind setting e.g. 2.5
        val label2 = "18.2 / 38 / 28 / 2.5"
        val parsed2 = CoffeeLensParser.parse(label2)
        assertEquals("18.2", parsed2.dose)
        assertEquals("38", parsed2.yieldMl)
        assertEquals("28", parsed2.time)
        assertEquals("2.5", parsed2.grindSetting)
    }

    @Test
    fun testHandwrittenRecipePatternDoseGrindYieldTime() {
        // Sequence: Dose / Grind / Yield / Time
        val label = "18 / 14 / 38 / 28"
        val parsed = CoffeeLensParser.parse(label)
        assertEquals("18", parsed.dose)
        assertEquals("14", parsed.grindSetting)
        assertEquals("38", parsed.yieldMl)
        assertEquals("28", parsed.time)
    }

    @Test
    fun testUndetectedFieldsRemainEmpty() {
        // If roaster, coffee name, variety, altitude, region, country are not detected, they must remain ""
        val recipeOnlyText = "Recipe: 18 / 38 / 28 / 14"
        val parsed = CoffeeLensParser.parse(recipeOnlyText)
        assertEquals("", parsed.roaster)
        assertEquals("", parsed.name)
        assertEquals("", parsed.originCountry)
        assertEquals("", parsed.originZone)
        assertEquals("", parsed.altitude)
        assertEquals("", parsed.variety)
        assertEquals("18", parsed.dose)
        assertEquals("38", parsed.yieldMl)
        assertEquals("28", parsed.time)
        assertEquals("14", parsed.grindSetting)
    }

    @Test
    fun testDetectedCoffeeFieldsFillCorrectly() {
        val label = """
            Mabo Coffee Roasters
            Chelbesa
            Country: Ethiopia
            Region: Yirgacheffe
            Variety: Kurume
            Altitude: 2000m
            18 / 38 / 28 / 14
        """.trimIndent()
        val parsed = CoffeeLensParser.parse(label)
        assertEquals("Mabo", parsed.roaster)
        assertEquals("Chelbesa", parsed.name)
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("Yirgacheffe", parsed.originZone)
        assertEquals("Kurume", parsed.variety)
        assertEquals("2000m", parsed.altitude)
        assertEquals("18", parsed.dose)
        assertEquals("38", parsed.yieldMl)
        assertEquals("28", parsed.time)
        assertEquals("14", parsed.grindSetting)
    }

    @Test
    fun testDeleteRecipeOnlyDeletesRecipeAndKeepsCoffee() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        val coffee = CoffeeEntity(
            id = "c-single-recipe",
            roaster = "Mabo",
            name = "Chelbesa",
            origin = "Ethiopia",
            process = "Washed",
            variety = "Kurume",
            notes = "Jasmine, peach"
        )
        val recipe = RecipeEntity(
            id = "r-single",
            coffeeId = "c-single-recipe",
            grinder = "Comandante",
            grinderType = "Original",
            dose = "18.0",
            yieldMl = "38",
            time = "28",
            grindSetting = "14"
        )
        db.coffeeDao().insertCoffee(coffee)
        db.coffeeDao().insertRecipe(recipe)

        // Delete the only recipe of this coffee
        repo.deleteRecipe("c-single-recipe", "r-single")

        // Assert: The coffee MUST NOT be deleted; only the recipe is deleted!
        val remainingCoffee = db.coffeeDao().getCoffeeById("c-single-recipe")
        org.junit.Assert.assertNotNull(remainingCoffee)
        org.junit.Assert.assertEquals("Chelbesa", remainingCoffee!!.coffee.name)
        org.junit.Assert.assertTrue(remainingCoffee.recipes.isEmpty())

        db.close()
    }

    @Test
    fun testOfflineJsonExportAndImport() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        val coffee = CoffeeEntity(
            id = "test-c1",
            roaster = "Guido",
            name = "Laurina Natural",
            origin = "Costa Rica",
            process = "Natural",
            variety = "Laurina",
            notes = "Floral and sweet"
        )
        val recipe = RecipeEntity(
            id = "test-r1",
            coffeeId = "test-c1",
            grinder = "Mignon Specialita",
            grinderType = "Original",
            grinderUpgrade = "",
            machine = "Lelit Anna",
            dose = "18.5",
            yieldMl = "42",
            time = "29",
            grindSetting = "1.4",
            roast = "Espresso",
            notes = "Juicy shot",
            isPublic = true
        )
        val roaster = RoasterEntity(
            name = "Guido",
            bgHex = "#3D3D3D",
            textHex = "#E8E8E8",
            chipHex = "#6B6B6B"
        )

        val coffeeWithRecipes = listOf(CoffeeWithRecipes(coffee, listOf(recipe)))
        val roasters = listOf(roaster)

        // Export to JSON purely offline
        val json = repo.exportToJSON(coffeeWithRecipes, roasters)
        assertTrue(json.contains("Laurina Natural"))
        assertTrue(json.contains("Mignon Specialita"))
        assertTrue(json.contains("\"dose\": \"18.5\""))
        assertTrue(json.contains("\"isPublic\": true"))

        // Import JSON in REPLACE mode
        val importResult = repo.importData(json, ImportMode.REPLACE)
        assertTrue(importResult.isSuccess)
        assertEquals(1, importResult.getOrNull())

        val importedList = db.coffeeDao().getAllCoffees().first()
        assertEquals(1, importedList.size)
        assertEquals("Laurina Natural", importedList[0].coffee.name)
        assertEquals(1, importedList[0].recipes.size)
        assertEquals("18.5", importedList[0].recipes[0].dose)
        assertEquals("42", importedList[0].recipes[0].yieldMl)
        assertTrue(importedList[0].recipes[0].isPublic)

        db.close()
    }

    @Test
    fun testOfflineCsvExportAndImport() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        val coffee = CoffeeEntity(
            id = "c-csv",
            roaster = "Mabo",
            name = "Sidra Honey",
            origin = "Ecuador",
            process = "Honey",
            variety = "Sidra",
            notes = "Apricot notes"
        )
        val recipe = RecipeEntity(
            id = "r-csv",
            coffeeId = "c-csv",
            grinder = "DF64",
            grinderType = "Upgrade",
            grinderUpgrade = "SSP MP",
            machine = "Flair 58",
            dose = "18.0",
            yieldMl = "45",
            time = "32",
            grindSetting = "12",
            roast = "Filter",
            notes = "High extraction"
        )

        val list = listOf(CoffeeWithRecipes(coffee, listOf(recipe)))
        val csv = repo.exportToCSV(list)
        assertTrue(csv.contains("Mabo") && csv.contains("Sidra Honey") && csv.contains("DF64") && csv.contains("SSP MP") && csv.contains("Flair 58"))

        val importRes = repo.importData(csv, ImportMode.REPLACE)
        assertTrue(importRes.isSuccess)
        assertEquals(1, importRes.getOrNull())

        val loaded = db.coffeeDao().getAllCoffees().first()
        assertEquals(1, loaded.size)
        assertEquals("Sidra Honey", loaded[0].coffee.name)
        assertEquals("DF64", loaded[0].recipes[0].grinder)
        assertEquals("SSP MP", loaded[0].recipes[0].grinderUpgrade)

        db.close()
    }

    @Test
    fun testOfflineEncryptedSyncPayload() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        val coffee = CoffeeEntity(
            id = "c-enc",
            roaster = "Dropshoot",
            name = "Thermal Anaerobic",
            origin = "Colombia",
            process = "Anaerobic",
            variety = "Castillo",
            notes = "Rum & raisin"
        )
        val recipe = RecipeEntity(
            id = "r-enc",
            coffeeId = "c-enc",
            grinder = "Niche Zero",
            grinderType = "Original",
            grinderUpgrade = "",
            machine = "La Marzocco Micra",
            dose = "18.0",
            yieldMl = "36",
            time = "27",
            grindSetting = "14",
            roast = "Espresso",
            notes = "Super creamy"
        )

        val list = listOf(CoffeeWithRecipes(coffee, listOf(recipe)))
        val roasters = listOf(RoasterEntity("Dropshoot", "#333", "#EEE", "#666"))

        val passphrase = "my-secret-vault-pass"
        val encryptedPayload = repo.generateEncryptedSyncPayload(passphrase, list, roasters)
        assertTrue(encryptedPayload.isNotBlank())

        val result = repo.importEncryptedSyncPayload(encryptedPayload, passphrase, ImportMode.REPLACE)
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull())

        val restored = db.coffeeDao().getAllCoffees().first()
        assertEquals(1, restored.size)
        assertEquals("Thermal Anaerobic", restored[0].coffee.name)
        assertEquals("La Marzocco Micra", restored[0].recipes[0].machine)

        db.close()
    }

    @Test
    fun testRecipeLevelMergeAndNoRoasterDoubling() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        // 1. Seed initial roaster & coffee
        val initialRoaster = RoasterEntity(name = "Mabo", bgHex = "#111", textHex = "#EEE", chipHex = "#444", orderIndex = 0)
        db.roasterDao().insertRoaster(initialRoaster)

        val initialCoffee = CoffeeEntity(
            id = "c-initial",
            roaster = "Mabo",
            name = "Gesha Honey",
            origin = "Columbia", // will standardize to Colombia
            process = "Honey",
            variety = "Geisha",
            notes = "Floral"
        )
        val initialRecipe = RecipeEntity(
            id = "r-initial",
            coffeeId = "c-initial",
            grinder = "Niche Zero",
            grinderType = "Original",
            dose = "18.0",
            yieldMl = "36",
            time = "26",
            grindSetting = "14",
            roast = "Espresso"
        )
        db.coffeeDao().insertCoffee(initialCoffee)
        db.coffeeDao().insertRecipe(initialRecipe)

        // 2. Incoming coffee with SAME roaster (different case), SAME origin, SAME variety (different case), SAME name, but NEW grinder "DF64"
        val incomingCwr = CoffeeWithRecipes(
            CoffeeEntity(
                id = "c-incoming-1",
                roaster = "mabo", // lowercase roaster
                name = "Gesha Honey",
                origin = "Colombia",
                process = "Honey",
                variety = "gesha", // lowercase variety
                notes = "Floral & jasmine"
            ),
            listOf(
                RecipeEntity(
                    id = "r-incoming-1",
                    coffeeId = "c-incoming-1",
                    grinder = "DF64",
                    grinderType = "Upgrade",
                    grinderUpgrade = "SSP MP",
                    dose = "18.0",
                    yieldMl = "45",
                    time = "29",
                    grindSetting = "12",
                    roast = "Filter"
                )
            )
        )
        val incomingRoasters = listOf(RoasterEntity(name = "mabo", bgHex = "#222", textHex = "#FFF", chipHex = "#555"))

        val mergeStats1 = repo.mergeCoffeesAndRecipes(listOf(incomingCwr), incomingRoasters)
        assertEquals(0, mergeStats1.coffeesInserted)
        assertEquals(1, mergeStats1.coffeesMerged)
        assertEquals(1, mergeStats1.recipesInserted)
        assertEquals(0, mergeStats1.roastersAdded) // No roaster doubled!

        val roastersAfterMerge1 = db.roasterDao().getRoastersList()
        assertEquals(1, roastersAfterMerge1.size)
        assertEquals("Mabo", roastersAfterMerge1[0].name) // Canonical casing preserved

        val coffeesAfterMerge1 = db.coffeeDao().getAllCoffeesList()
        assertEquals(1, coffeesAfterMerge1.size)
        assertEquals("c-initial", coffeesAfterMerge1[0].coffee.id) // Merged into existing ID
        assertEquals(2, coffeesAfterMerge1[0].recipes.size) // Now has both Niche Zero and DF64

        // 3. Incoming coffee with SAME grinder "df64" to verify UPSERT pattern (no recipe duplication)
        val incomingUpsert = CoffeeWithRecipes(
            CoffeeEntity(
                id = "c-incoming-2",
                roaster = "Mabo",
                name = "Gesha Honey",
                origin = "Colombia",
                process = "Honey",
                variety = "Geisha",
                notes = "Floral"
            ),
            listOf(
                RecipeEntity(
                    id = "r-incoming-2",
                    coffeeId = "c-incoming-2",
                    grinder = "df64",
                    grinderType = "Upgrade",
                    grinderUpgrade = "SSP Cast", // updated upgrade
                    dose = "19.0",               // updated dose
                    yieldMl = "48",              // updated yield
                    time = "31",                 // updated time
                    grindSetting = "11.5",       // updated setting
                    roast = "Light"
                )
            )
        )

        val mergeStats2 = repo.mergeCoffeesAndRecipes(listOf(incomingUpsert), emptyList())
        assertEquals(0, mergeStats2.coffeesInserted)
        assertEquals(1, mergeStats2.coffeesMerged)
        assertEquals(0, mergeStats2.recipesInserted) // No new recipe inserted
        assertEquals(1, mergeStats2.recipesUpserted) // Existing DF64 recipe upserted!

        val coffeesAfterUpsert = db.coffeeDao().getAllCoffeesList()
        assertEquals(1, coffeesAfterUpsert.size)
        assertEquals(2, coffeesAfterUpsert[0].recipes.size) // Still exactly 2 recipes!

        val df64Recipe = coffeesAfterUpsert[0].recipes.find { it.grinder.equals("df64", ignoreCase = true) }
        org.junit.Assert.assertNotNull(df64Recipe)
        assertEquals("19.0", df64Recipe!!.dose)
        assertEquals("48", df64Recipe.yieldMl)
        assertEquals("SSP Cast", df64Recipe.grinderUpgrade)
        assertEquals("11.5", df64Recipe.grindSetting)

        db.close()
    }

    @Test
    fun testOriginCountryAndRegionExtraction() {
        val c1 = CoffeeEntity(
            id = "c1", roaster = "Guido", name = "Kagumo",
            origin = "Kenya · Kirinyaga, Central Highlands, 1600–1800m",
            process = "Washed", variety = "SL28", notes = ""
        )
        assertEquals("Kenya", c1.originCountry)
        assertEquals("Kirinyaga", c1.region)

        val c2 = CoffeeEntity(
            id = "c2", roaster = "Mabo", name = "Geisha",
            origin = "Costa Rica · Tarrazu, 1750m",
            process = "Natural", variety = "Geisha", notes = ""
        )
        assertEquals("Costa Rica", c2.originCountry)
        assertEquals("Tarrazu", c2.region)

        val c3 = CoffeeEntity(
            id = "c3", roaster = "Dropshoot", name = "Huila Pink",
            origin = "Colombia, Huila",
            process = "Honey", variety = "Pink Bourbon", notes = ""
        )
        assertEquals("Colombia", c3.originCountry)
        assertEquals("Huila", c3.region)

        val c4 = CoffeeEntity(
            id = "c4", roaster = "Guido", name = "Single",
            origin = "Ethiopia",
            process = "Washed", variety = "Heirloom", notes = ""
        )
        assertEquals("Ethiopia", c4.originCountry)
        assertEquals("", c4.region)
    }

    @Test
    fun testCoffeeSortingAndReset() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = CoffeeViewModel(app)
        val seedCoffees = SeedData.getInitialCoffeesWithRecipes()
        val seedRoasters = SeedData.getInitialRoasters()

        // Verify initial state
        assertEquals(CoffeeSortOption.ROASTER_DEFAULT, vm.sortOption.value)
        assertTrue(vm.sortAscending.value)

        // 1. Sort by Origin Country
        val sortedByCountry = vm.sortCoffees(seedCoffees, seedRoasters, CoffeeSortOption.ORIGIN_COUNTRY, ascending = true)
        val countries = sortedByCountry.map { it.coffee.originCountry }
        for (i in 0 until countries.size - 1) {
            val a = countries[i]
            val b = countries[i + 1]
            if (a.isNotBlank() && b.isNotBlank()) {
                assertTrue("Expected $a <= $b in country sort", a.compareTo(b, ignoreCase = true) <= 0)
            }
        }

        // 2. Sort by Process
        val sortedByProcess = vm.sortCoffees(seedCoffees, seedRoasters, CoffeeSortOption.PROCESS, ascending = true)
        val processes = sortedByProcess.map { it.coffee.process.trim() }
        for (i in 0 until processes.size - 1) {
            val a = processes[i]
            val b = processes[i + 1]
            if (a.isNotBlank() && b.isNotBlank()) {
                assertTrue("Expected $a <= $b in process sort", a.compareTo(b, ignoreCase = true) <= 0)
            }
        }

        // 3. Sort by Variety
        val sortedByVariety = vm.sortCoffees(seedCoffees, seedRoasters, CoffeeSortOption.VARIETY, ascending = true)
        val varieties = sortedByVariety.map { it.coffee.variety.trim() }
        for (i in 0 until varieties.size - 1) {
            val a = varieties[i]
            val b = varieties[i + 1]
            if (a.isNotBlank() && b.isNotBlank()) {
                assertTrue("Expected $a <= $b in variety sort", a.compareTo(b, ignoreCase = true) <= 0)
            }
        }

        // 4. Sort by Region
        val sortedByRegion = vm.sortCoffees(seedCoffees, seedRoasters, CoffeeSortOption.REGION, ascending = true)
        val regions = sortedByRegion.map { it.coffee.region.trim() }
        for (i in 0 until regions.size - 1) {
            val a = regions[i]
            val b = regions[i + 1]
            if (a.isNotBlank() && b.isNotBlank()) {
                assertTrue("Expected $a <= $b in region sort", a.compareTo(b, ignoreCase = true) <= 0)
            }
        }

        // 5. Test descending sort
        val descCountry = vm.sortCoffees(seedCoffees, seedRoasters, CoffeeSortOption.ORIGIN_COUNTRY, ascending = false)
        val nonBlankDesc = descCountry.map { it.coffee.originCountry }.filter { it.isNotBlank() }
        for (i in 0 until nonBlankDesc.size - 1) {
            val a = nonBlankDesc[i]
            val b = nonBlankDesc[i + 1]
            assertTrue("Expected $a >= $b in desc country sort", a.compareTo(b, ignoreCase = true) >= 0)
        }

        // 6. Test ViewModel state updates and Reset
        vm.setSortOption(CoffeeSortOption.ORIGIN_COUNTRY)
        assertEquals(CoffeeSortOption.ORIGIN_COUNTRY, vm.sortOption.value)
        assertTrue(vm.sortAscending.value)

        // Calling setSortOption with same option toggles ascending
        vm.setSortOption(CoffeeSortOption.ORIGIN_COUNTRY)
        org.junit.Assert.assertFalse(vm.sortAscending.value)

        vm.toggleSortAscending()
        assertTrue(vm.sortAscending.value)

        // Reset sort restores default Roaster sort
        vm.resetSort()
        assertEquals(CoffeeSortOption.ROASTER_DEFAULT, vm.sortOption.value)
        assertTrue(vm.sortAscending.value)

        // Verify roaster sort A to Z
        val roasterAscSorted = vm.sortCoffees(seedCoffees, seedRoasters, CoffeeSortOption.ROASTER_DEFAULT, ascending = true)
        val nonBlankRoasterAsc = roasterAscSorted.map { it.coffee.roaster }.filter { it.isNotBlank() }
        for (i in 0 until nonBlankRoasterAsc.size - 1) {
            val a = nonBlankRoasterAsc[i]
            val b = nonBlankRoasterAsc[i + 1]
            assertTrue("Expected roaster $a <= $b in asc sort", a.compareTo(b, ignoreCase = true) <= 0)
        }

        // Verify roaster sort Z to A
        val roasterDescSorted = vm.sortCoffees(seedCoffees, seedRoasters, CoffeeSortOption.ROASTER_DEFAULT, ascending = false)
        val nonBlankRoasterDesc = roasterDescSorted.map { it.coffee.roaster }.filter { it.isNotBlank() }
        for (i in 0 until nonBlankRoasterDesc.size - 1) {
            val a = nonBlankRoasterDesc[i]
            val b = nonBlankRoasterDesc[i + 1]
            assertTrue("Expected roaster $a >= $b in desc sort", a.compareTo(b, ignoreCase = true) >= 0)
        }
    }

    @Test
    fun testStandardVarietyListIntegrity() {
        val required = listOf(
            "Aramosa", "Batian", "Bonifieur", "Bourbon", "Castillo", "Catimor", "Catuai", "Caturra",
            "Centroamericano (H1)", "Chiroso", "Colombia", "Heirloom", "Eugenioides", "Excelsa",
            "Geisha (Gesha)", "Java", "K7", "Kona", "Laurina", "Longberry", "Maracaturra", "Maragogype",
            "Marsellesa", "Moka (Mocha)", "Mundo Novo", "Obatã", "Pacamara", "Pacas", "Pache",
            "Parainema", "Pink Bourbon", "Purpuracea", "Ruiru 11", "S795", "Sidra", "Sigarar Utang",
            "SL28", "SL34", "Starmaya", "Tabi", "Tekisic", "Typica", "Wush Wush"
        )
        assertEquals(43, required.size)
        for (variety in required) {
            assertTrue("Expected CoffeeVarietyManager to include $variety", CoffeeVarietyManager.STANDARD_VARIETIES.contains(variety))
        }
    }

    @Test
    fun testVarietyStandardizationAndCommaSeparation() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Ampersand and plus separation to comma separation
        val standardizedAmp = CoffeeVarietyManager.standardizeVariety("Caturra & Catuai", context)
        assertEquals("Caturra, Catuai", standardizedAmp)

        val standardizedSlash = CoffeeVarietyManager.standardizeVariety("Batian / Ruiru 11 + SL28", context)
        assertEquals("Batian, Ruiru 11, SL28", standardizedSlash)

        // 2. Alias mapping to canonical names
        assertEquals("Geisha (Gesha)", CoffeeVarietyManager.standardizeVariety("Gesha", context))
        assertEquals("Geisha (Gesha)", CoffeeVarietyManager.standardizeVariety("Geisha", context))
        assertEquals("Moka (Mocha)", CoffeeVarietyManager.standardizeVariety("Mocha", context))
        assertEquals("Obatã", CoffeeVarietyManager.standardizeVariety("Obata", context))
        assertEquals("Centroamericano (H1)", CoffeeVarietyManager.standardizeVariety("H1", context))
        assertEquals("Pink Bourbon", CoffeeVarietyManager.standardizeVariety("Pink Bourbon", context))
        assertEquals("Wush Wush", CoffeeVarietyManager.standardizeVariety("wush wush", context))

        // 3. Compound varieties mapping
        val multi = CoffeeVarietyManager.standardizeVariety("Red Bourbon, gesha & pacamara", context)
        assertEquals("Bourbon, Geisha (Gesha), Pacamara", multi)
    }

    @Test
    fun testScanningAndExtractionFromUnstructuredTextAndJson() {
        // Scanning text extracts varieties separated by commas
        val bagText = "Imported micro-lot from Nyeri featuring high grown Batian, Ruiru 11 and selected SL28 trees."
        val extracted = CoffeeVarietyManager.scanAndExtractVarietiesText(bagText)
        assertEquals("Batian, Ruiru 11, SL28", extracted)

        val notesText = "Floral notes of jasmine and bergamot from rare Eugenioides and Gesha cultivars."
        val extractedRare = CoffeeVarietyManager.scanAndExtractVarietiesText(notesText)
        assertEquals("Eugenioides, Geisha (Gesha)", extractedRare)
    }

    @Test
    fun testCustomVarietyPersistenceAndJsonImport() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Add custom variety
        val customName = "Yellow Icatu"
        val added = CoffeeVarietyManager.addCustomVariety(context, customName)
        assertEquals("Yellow Icatu", added)

        val allVarieties = CoffeeVarietyManager.getAllVarieties(context)
        assertTrue(allVarieties.contains("Yellow Icatu"))
        assertTrue(allVarieties.contains("Geisha (Gesha)"))

        // Custom variety is preserved and formatted with comma
        val combined = CoffeeVarietyManager.standardizeVariety("Yellow Icatu & Pink Bourbon", context)
        assertEquals("Yellow Icatu, Pink Bourbon", combined)

        // 2. Repository JSON import with empty variety extracts and standardizes with commas
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        val sampleJson = """
            {
                "coffees": [
                    {
                        "coffee": {
                            "id": "json-v1",
                            "roaster": "Guido",
                            "name": "Finca San Luis",
                            "origin": "Colombia · Huila",
                            "process": "Washed",
                            "variety": "",
                            "notes": "Crisp green apple and panela. Grown with Chiroso and Tabi varieties."
                        },
                        "recipes": []
                    }
                ],
                "roasters": [
                    {
                        "name": "Guido",
                        "bgHex": "#3D3D3D",
                        "textHex": "#E8E8E8",
                        "chipHex": "#6B6B6B"
                    }
                ]
            }
        """.trimIndent()

        val importRes = repo.importData(sampleJson, ImportMode.REPLACE)
        assertTrue(importRes.isSuccess)

        val imported = repo.allCoffees.first()
        assertEquals(1, imported.size)
        assertEquals("Chiroso, Tabi", imported[0].coffee.variety)

        db.close()
    }

    @Test
    fun testOriginCountryAndZoneSplit() {
        val sampleOrigin = "Ethiopia · Sidamo, 2000m"
        val country = com.example.data.local.entity.extractCountry(sampleOrigin)
        val zone = com.example.data.local.entity.extractZone(sampleOrigin)

        assertEquals("Ethiopia", country)
        assertEquals("Sidamo", zone)

        val coffee = CoffeeEntity(
            id = "test-origin-1",
            roaster = "Guido",
            name = "Sidamo Heirloom",
            originCountry = "Ethiopia",
            originZone = "Sidamo",
            origin = "Ethiopia · Sidamo",
            process = "Washed",
            variety = "Heirloom",
            notes = "Floral and citrus notes"
        )

        assertEquals("Ethiopia", coffee.displayCountry)
        assertEquals("Sidamo", coffee.displayZone)
        assertEquals("Ethiopia · Sidamo", coffee.displayOrigin)
    }

    @Test
    fun testLensUpdateExistingCoffeeSameVsDifferentParams() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        // 1. Create an existing coffee with initial recipe: 18.2g, 40ml, 28s, 1.2 grind
        val initialRecipe = RecipeEntity(
            id = "recipe-init-1",
            coffeeId = "coffee-update-test",
            grinder = "Mignon Specialita",
            dose = "18.2",
            yieldMl = "40",
            time = "28",
            grindSetting = "1.2"
        )
        db.coffeeDao().insertCoffee(
            CoffeeEntity(
                id = "coffee-update-test",
                roaster = "Guido",
                name = "Ethiopia Sidamo",
                originCountry = "Ethiopia",
                originZone = "Sidamo",
                origin = "Ethiopia · Sidamo",
                process = "Washed",
                variety = "Heirloom",
                notes = "Jasmine"
            )
        )
        db.coffeeDao().insertRecipe(initialRecipe)

        // Verify initial state: 1 recipe
        val cwr1 = db.coffeeDao().getCoffeeById("coffee-update-test")!!
        assertEquals(1, cwr1.recipes.size)

        // 2. Scan with SAME params (18.2g, 40ml, 28s, 1.2): MUST NOT post another recipe
        val sameResult = ParsedLensResult(
            roaster = "Guido",
            name = "Ethiopia Sidamo",
            originCountry = "Ethiopia",
            originZone = "Sidamo",
            dose = "18.2g",
            yieldMl = "40ml",
            time = "28s",
            grindSetting = "1.2"
        )
        repo.updateCoffeeFromLens("coffee-update-test", sameResult)

        // Recipes count must stay 1 (not duplicated)
        val cwr2 = db.coffeeDao().getCoffeeById("coffee-update-test")!!
        assertEquals(1, cwr2.recipes.size)

        // 3. Scan with DIFFERENT params (19.5g, 45ml, 33s, 2.4): MUST post another recipe
        val differentResult = ParsedLensResult(
            roaster = "Guido",
            name = "Ethiopia Sidamo",
            originCountry = "Ethiopia",
            originZone = "Sidamo",
            dose = "19.5",
            yieldMl = "45",
            time = "33",
            grindSetting = "2.4"
        )
        repo.updateCoffeeFromLens("coffee-update-test", differentResult)

        // Recipes count must now be 2!
        val cwr3 = db.coffeeDao().getCoffeeById("coffee-update-test")!!
        assertEquals(2, cwr3.recipes.size)
        assertTrue(cwr3.recipes.any { it.dose.contains("19.5") && it.yieldMl.contains("45") })

        db.close()
    }

    @Test
    fun testNewRoasterAndEmptyRecipeDefaults() = runBlocking {
        // 1. Label with a roaster NOT in the known list
        val newRoasterLabel = """
            Gardelli Specialty Coffee
            Cignale Geisha
            Panama · Boquete 1700m
            Natural Geisha
            Bergamot, jasmine
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(newRoasterLabel)
        assertEquals("Gardelli", parsed.roaster)
        assertEquals("Cignale Geisha", parsed.name)
        // Ensure no fake prewritten numbers
        assertEquals("", parsed.dose)
        assertEquals("", parsed.yieldMl)
        assertEquals("", parsed.time)
        assertEquals("", parsed.grindSetting)

        // 2. Test repository addRecipe and addCoffee have empty recipe fields
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        val coffeeId = repo.addCoffee(
            roaster = "Gardelli Specialty Coffee",
            name = "Cignale Geisha",
            origin = "Panama · Boquete",
            process = "Natural",
            variety = "Geisha",
            notes = "Bergamot"
        )

        // Verify roaster was automatically added to roasters table
        val roasters = db.roasterDao().getRoastersList()
        assertTrue(roasters.any { it.name == "Gardelli Specialty Coffee" })

        // Verify newly created coffee's recipe has empty fields (not prewritten with 18.2, 40, etc.)
        val cwr = db.coffeeDao().getCoffeeById(coffeeId)!!
        assertEquals(1, cwr.recipes.size)
        val r = cwr.recipes[0]
        assertEquals("", r.dose)
        assertEquals("", r.yieldMl)
        assertEquals("", r.time)
        assertEquals("", r.grindSetting)

        // Adding an additional recipe via addRecipe also has empty fields
        repo.addRecipe(coffeeId)
        val updatedCwr = db.coffeeDao().getCoffeeById(coffeeId)!!
        assertEquals(2, updatedCwr.recipes.size)
        val r2 = updatedCwr.recipes[1]
        assertEquals("", r2.dose)
        assertEquals("", r2.yieldMl)
        assertEquals("", r2.time)
        assertEquals("", r2.grindSetting)

        db.close()
    }

    @Test
    fun testGuido1959PinkBourbonLabelExtraction() {
        val label = """
            1959 PINK BOURBON
            1 Kg
            COLOMBIA
            GRAPEFRUIT · RASPBERRY · CINNAMON
            ROASTING PROFILE
            OMNI
            REGION
            Pijao
            PROCESSING
            Washed
            FARM
            Finca Las Marias
            VARIETAL
            Pink Bourbon
            ALTITUDE
            2000 m
            Pentru un gust echilibrat si arome intense, recomandam folosirea in primele doua luni de la prajire, cu o perioada de maturare de minim 10 zile. Termen de valabilitate: 6 luni de la data prajirii, inscriptionata pe ambalaj.
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(label, listOf("Guido", "Dropshoot", "Mabo"))
        assertEquals("Guido", parsed.roaster)
        assertEquals("1959 PINK BOURBON", parsed.name)
        assertEquals("Colombia", parsed.originCountry)
        assertEquals("Pijao", parsed.originZone)
        assertEquals("Finca Las Marias", parsed.farm)
        assertEquals("Washed", parsed.process)
        assertTrue(parsed.variety.contains("Pink Bourbon"))
        assertEquals("GRAPEFRUIT · RASPBERRY · CINNAMON", parsed.notes)
    }

    @Test
    fun testMorraOriginiSidamoImagesExtraction() {
        val morraText = """
            morra origini ethiopia
            sidamo 18.2/4.3/40ml/
            32 sec
            Origine: Sidamo, Ethiopia
            Altitudine: 1700 m.
            Varietate: Heirloom
            Procesare: Natural
            Tip de prăjire: Medium Roast
            Cantitate netă: 1000ge
            Distribuită de Cafeo Direct S.R.L.
            www.cafeo.ro
            Data prăjirii: 18.09.2026
            Note: citrice și ananas
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(morraText)
        assertEquals("Morra Origini", parsed.roaster)
        assertEquals("Ethiopia Sidamo", parsed.name)
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("Sidama", parsed.originZone)
        assertEquals("Natural", parsed.process)
        assertEquals("Heirloom", parsed.variety)
        assertEquals("18.2", parsed.dose)
        assertEquals("4.3", parsed.grindSetting)
        assertEquals("40", parsed.yieldMl)
        assertEquals("32", parsed.time)
        assertEquals("Citrus, pineapple", parsed.notes)
    }

    @Test
    fun testCompoundProcessExtraction() {
        val doubleWashedText = """
            Dropshoot
            Kenya Nyeri
            Procesare: Double Washed
            SL28
        """.trimIndent()
        val parsedDW = CoffeeLensParser.parse(doubleWashedText)
        assertEquals("Double Washed", parsedDW.process)

        val anaerobicNaturalText = """
            Meron
            Costa Rica
            Procesare: Natural Anaerobic
            Geisha
        """.trimIndent()
        val parsedAN = CoffeeLensParser.parse(anaerobicNaturalText)
        assertEquals("Natural Anaerobic", parsedAN.process)
    }

    @Test
    fun testDiacriticsSearchNormalization() {
        assertTrue(com.example.util.SearchUtils.matches("Gabriel Șerban", "serban"))
        assertTrue(com.example.util.SearchUtils.matches("Gabriel Serban", "șerban"))
        assertTrue(com.example.util.SearchUtils.matches("Țară", "tara"))
        assertTrue(com.example.util.SearchUtils.matches("cafea", "căfea"))
        assertTrue(com.example.util.SearchUtils.matches("Prajire", "prăjire"))
        assertTrue(com.example.util.SearchUtils.matches("Sidamo", "sidamo"))
    }

    @Test
    fun testAltitudeAndRegionExtractionFromSpecificCoffees() {
        // 1. Bogalech with origin "Ethiopia · 2200m"
        val rawBogalech = com.example.data.local.entity.CoffeeEntity(
            id = "test-bogalech",
            roaster = "Pressco",
            name = "Etiopia Bogalech",
            origin = "Ethiopia · 2200m",
            process = "Natural",
            variety = "74110",
            notes = "Apricot"
        )
        val normalizedBogalech = com.example.util.CoffeeDataScanner.scanAndNormalize(rawBogalech)
        assertEquals("2200m", normalizedBogalech.altitude)
        assertEquals("Bogalech", normalizedBogalech.originZone)
        assertEquals("Bogalech", normalizedBogalech.displayZone)
        assertEquals("Ethiopia", normalizedBogalech.displayCountry)

        // 2. Idido with origin "Ethiopia · 2050m"
        val rawIdido = com.example.data.local.entity.CoffeeEntity(
            id = "test-idido",
            roaster = "Pressco",
            name = "Etiopia Idido",
            origin = "Ethiopia · 2050m",
            process = "Natural",
            variety = "Heirloom",
            notes = "Berries"
        )
        val normalizedIdido = com.example.util.CoffeeDataScanner.scanAndNormalize(rawIdido)
        assertEquals("2050m", normalizedIdido.altitude)
        assertEquals("Idido", normalizedIdido.originZone)
        assertEquals("Idido", normalizedIdido.displayZone)

        // 3. Finca Las Barias with origin "Guatemala · 1700m (Foundation line)"
        val rawFinca = com.example.data.local.entity.CoffeeEntity(
            id = "test-finca",
            roaster = "Dropshoot",
            name = "Finca Las Barias",
            origin = "Guatemala · 1700m (Foundation line)",
            process = "Washed",
            variety = "Catuai",
            notes = "Plum, chocolate"
        )
        val normalizedFinca = com.example.util.CoffeeDataScanner.scanAndNormalize(rawFinca)
        assertEquals("1700m", normalizedFinca.altitude)
        assertEquals("Finca Las Barias", normalizedFinca.originZone)
        assertEquals("Finca Las Barias", normalizedFinca.farm)

        // 4. Etiopia Kafa with origin "Ethiopia · 2000–2200m (Single Origin)"
        val rawKafa = com.example.data.local.entity.CoffeeEntity(
            id = "test-kafa",
            roaster = "Dropshoot",
            name = "Etiopia Kafa",
            origin = "Ethiopia · 2000–2200m (Single Origin)",
            process = "Natural",
            variety = "Heirloom",
            notes = "Score ~85. Farmer: Israel Degfa."
        )
        val normalizedKafa = com.example.util.CoffeeDataScanner.scanAndNormalize(rawKafa)
        assertEquals("2000–2200m", normalizedKafa.altitude)
        assertEquals("Kafa", normalizedKafa.originZone)
        assertEquals("Israel Degfa", normalizedKafa.farm)
    }

    @Test
    fun testMaiMuLabelAndHandwrittenRecipeParsing() {
        val maimuText = """
            MaiMu
            coffee roasters
            Helsar de Zarcero
            Costa Rica
            Natural
            Milenio
            1600-1800m
            18,2 / 3 / 40ml / 32 sec
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(maimuText)
        assertEquals("MaiMu", parsed.roaster)
        assertEquals("Helsar de Zarcero", parsed.name)
        assertEquals("Costa Rica", parsed.originCountry)
        assertEquals("Zarcero", parsed.originZone)
        assertEquals("Natural", parsed.process)
        assertEquals("Milenio", parsed.variety)
        assertEquals("1600–1800m", parsed.altitude)
        assertEquals("18.2", parsed.dose)
        assertEquals("3", parsed.grindSetting)
        assertEquals("40", parsed.yieldMl)
        assertEquals("32", parsed.time)
    }

    @Test
    fun testGuidoLabelAndHandwrittenRecipeWithBackgroundInterveningWord() {
        val guidoText = """
            Guido
            ARORESA
            Ethiopia
            REGION / REGIUNE PROCESSING / PROCESARE
            Sidama, Aroresa Washed
            VARIETAL / VARIETATE ALTITUDE / ALTITUDINE
            Heirloom 1800-2200m
            Smallholder Farmers
            PAPAYA PASSION FRUIT GRAPEFRUIT
            18,2 / 6,8 / EXPLORE / 40ml / 30 sec
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(guidoText)
        assertEquals("Guido", parsed.roaster)
        assertEquals("ARORESA", parsed.name)
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("Sidama", parsed.originZone)
        assertTrue(!parsed.originZone.contains("PROCESSING", ignoreCase = true))
        assertEquals("Washed", parsed.process)
        assertEquals("Heirloom", parsed.variety)
        assertEquals("1800–2200m", parsed.altitude)
        assertEquals("Smallholder Farmers", parsed.farm)
        assertEquals("18.2", parsed.dose)
        assertEquals("6.8", parsed.grindSetting)
        assertEquals("40", parsed.yieldMl)
        assertEquals("30", parsed.time)
    }

    @Test
    fun testZoneKeywordStrippingFromRegions() {
        // "Guji Zone" -> "Guji", "Guji Adola" -> "Guji Adola" (village Adola preserved)
        val gujiZone = com.example.util.CoffeeDataScanner.cleanZoneWord("Guji Zone")
        assertEquals("Guji", gujiZone)

        val gujiAdola = com.example.util.CoffeeDataScanner.cleanZoneWord("Guji Adola")
        assertEquals("Guji Adola", gujiAdola)

        val jimmaZone = com.example.util.CoffeeDataScanner.cleanZoneWord("Jimma Zone")
        assertEquals("Jimma", jimmaZone)

        val oromiaGujiZone = com.example.util.CoffeeDataScanner.cleanZoneWord("Oromia, Guji Zone")
        assertEquals("Oromia, Guji", oromiaGujiZone)

        // CoffeeEntity displayZone & extractZone
        val entity = com.example.data.local.entity.CoffeeEntity(
            id = "test-guji",
            roaster = "Dropshoot",
            name = "Guji Adola",
            originCountry = "Ethiopia",
            originZone = "Guji Zone",
            process = "Natural",
            variety = "Heirloom",
            notes = "Floral"
        )
        assertEquals("Guji", entity.displayZone)

        val scanned = com.example.util.CoffeeDataScanner.scanAndNormalize(entity)
        assertEquals("Guji", scanned.originZone)
        assertEquals("Ethiopia · Guji", scanned.origin)

        // Adola as village in Guji Adola coffee
        val adolaCoffee = com.example.data.local.entity.CoffeeEntity(
            id = "test-adola",
            roaster = "Mabo",
            name = "Awata Mesina",
            origin = "Ethiopia · Guji Adola, 1800–1900m",
            process = "Natural",
            variety = "Heirloom",
            notes = "Floral"
        )
        val scannedAdola = com.example.util.CoffeeDataScanner.scanAndNormalize(adolaCoffee)
        assertEquals("Guji Adola", scannedAdola.originZone)
        assertEquals("1800–1900m", scannedAdola.altitude)
    }

    @Test
    fun testHandwrittenRecipeExtractionMaiMuWithSoeAndMl() {
        // User photo: 20261103_211950_5115b60f.jpg
        // Contains handwritten: 18,2 / 3 / 40ml / 32 soe
        val labelText = """
            MaiMu
            coffee roasters
            Helsar de Zarcero
            Costa Rica
            Natural
            Milenio
            1600-1800m
            250g
            18,2 / 3 / 40ml / 32 soe
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(labelText)
        assertEquals("MaiMu", parsed.roaster)
        assertEquals("Helsar de Zarcero", parsed.name)
        assertEquals("Costa Rica", parsed.originCountry)
        assertEquals("Zarcero", parsed.originZone)
        assertEquals("1600–1800m", parsed.altitude)
        assertEquals("Natural", parsed.process)
        assertEquals("Milenio", parsed.variety)
        assertEquals("18.2", parsed.dose)
        assertEquals("3", parsed.grindSetting)
        assertEquals("40", parsed.yieldMl)
        assertEquals("32", parsed.time)
    }

    @Test
    fun testHandwrittenRecipeExtractionGuidoWithExploreAndComma() {
        // User photo: 20261029_203034_3c18f5cf.jpg
        // Contains handwritten: 18,2 / 6,8 / 40ml / 30 sec written across EXPLORE
        val labelText = """
            Guido
            ARORESA
            Ethiopia
            Sidama, Aroresa Washed
            Heirloom 1800-2200m
            Smallholder Farmers
            18,2 / 6,8 / EXPLORE / 40ml / 30 sec
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(labelText)
        assertEquals("Guido", parsed.roaster)
        assertEquals("ARORESA", parsed.name)
        assertEquals("18.2", parsed.dose)
        assertEquals("6.8", parsed.grindSetting)
        assertEquals("40", parsed.yieldMl)
        assertEquals("30", parsed.time)
    }

    @Test
    fun testWaterTemperatureExtraction() {
        val labelWithTemp = """
            Dropshoot
            Bombe
            Ethiopia
            Natural
            Dose 18.5g Yield 38ml Time 28s Grind 2.2
            Water Temp: 93°C
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(labelWithTemp)
        assertEquals("93°C", parsed.waterTemp)
        assertEquals("18.5", parsed.dose)
        assertEquals("38", parsed.yieldMl)
    }

    @Test
    fun testDigitalPassportUrlExtraction() {
        val labelWithPassport = """
            MaiMu Coffee Roasters
            Costa Rica Helsar
            https://maimu.ro/product/helsar-de-zarcero
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(labelWithPassport)
        assertEquals("https://maimu.ro/product/helsar-de-zarcero", parsed.passportUrl)
    }

    @Test
    fun testDatabaseNormalizationHistoryAndRevert() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).build()
        val repo = CoffeeRepository(db.coffeeDao(), db.roasterDao(), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() }))

        val coffee = CoffeeEntity(
            id = "test-undo-1",
            roaster = "Morra Origini",
            name = "Idido",
            origin = "Ethiopia",
            originCountry = "Ethiopia",
            originZone = "2000m", // meters in region
            altitude = "",
            process = "Washed",
            variety = "Heirloom",
            notes = "Floral"
        )
        db.coffeeDao().insertCoffee(coffee)

        // Run normalization
        val snapshots = repo.scanAndNormalizeExistingDatabaseCoffees()
        assertEquals(1, snapshots.size)
        val snapshot = snapshots[0]
        assertEquals("2000m", snapshot.after.altitude)

        val updatedInDb = db.coffeeDao().getCoffeeById("test-undo-1")?.coffee
        assertEquals("2000m", updatedInDb?.altitude)

        // Revert normalization
        repo.revertNormalization(snapshot.id)
        val revertedInDb = db.coffeeDao().getCoffeeById("test-undo-1")?.coffee
        assertEquals("", revertedInDb?.altitude)
        assertEquals("2000m", revertedInDb?.originZone)
        db.close()
    }

    @Test
    fun testMeronColombiaLasMariasLabelExtraction() {
        // User scanned text:
        // MEROM
        // Colombiu
        // Las Marias
        // Rio Dulce Gesha
        // rutctie|HeErt
        val scannedText = """
            MEROM
            Colombiu
            Las Marias
            Rio Dulce Gesha
            rutctie|HeErt
        """.trimIndent()

        val parsed = CoffeeLensParser.parse(scannedText)
        assertEquals("Meron", parsed.roaster)
        assertEquals("Colombia", parsed.originCountry)
        assertEquals("Las Marias", parsed.farm)
        assertEquals("Colombia · Las Marias", parsed.origin)
        assertEquals("Rio Dulce Gesha", parsed.name)
        assertEquals("Geisha (Gesha)", parsed.variety)
    }

    @Test
    fun testHandwrittenRecipesVariations() {
        // Test slash-separated recipe 18.2/3/40/32
        val label1 = "MaiMu\nHelsar de Zarcero\n18.2/3/40/32"
        val p1 = CoffeeLensParser.parse(label1)
        assertEquals("18.2", p1.dose)
        assertEquals("3", p1.grindSetting)
        assertEquals("40", p1.yieldMl)
        assertEquals("32", p1.time)

        // Test Guido 18.2/6/40/30
        val label2 = "Guido\nARORESA\n18.2/6/40/30"
        val p2 = CoffeeLensParser.parse(label2)
        assertEquals("18.2", p2.dose)
        assertEquals("6", p2.grindSetting)
        assertEquals("40", p2.yieldMl)
        assertEquals("30", p2.time)

        // Test comma decimal 18,2/6,8/40/30
        val label3 = "Guido\nARORESA\n18,2/6,8/40/30"
        val p3 = CoffeeLensParser.parse(label3)
        assertEquals("18.2", p3.dose)
        assertEquals("6.8", p3.grindSetting)
        assertEquals("40", p3.yieldMl)
        assertEquals("30", p3.time)

        // Test OCR missing decimal: 182/3/40/32
        val label4 = "MaiMu\n182/3/40/32"
        val p4 = CoffeeLensParser.parse(label4)
        assertEquals("18.2", p4.dose)
        assertEquals("3", p4.grindSetting)
        assertEquals("40", p4.yieldMl)
        assertEquals("32", p4.time)

        // Test 3-tuple recipe: 18/36/28
        val label5 = "Mabo\nSidamo\n18/36/28"
        val p5 = CoffeeLensParser.parse(label5)
        assertEquals("18", p5.dose)
        assertEquals("36", p5.yieldMl)
        assertEquals("28", p5.time)
    }

    @Test
    fun testMultilingualTranslationsInLabels() {
        // Romanian label with Rețetă and Procesare: Naturală
        val roLabel = """
            Guido
            Origine: Columbia
            Fermă: Las Marias
            Procesare: Naturală
            Varietate: Milenio
            Rețetă: 18.2 / 3 / 40 / 32
        """.trimIndent()
        val pRo = CoffeeLensParser.parse(roLabel)
        assertEquals("Guido", pRo.roaster)
        assertEquals("Colombia", pRo.originCountry)
        assertEquals("Las Marias", pRo.farm)
        assertEquals("Natural", pRo.process)
        assertEquals("Milenio", pRo.variety)
        assertEquals("18.2", pRo.dose)
        assertEquals("3", pRo.grindSetting)
        assertEquals("40", pRo.yieldMl)
        assertEquals("32", pRo.time)

        // Spanish label with País de origen, Finca, Proceso: Lavado
        val esLabel = """
            Dropshoot
            País de origen: Colombia
            Finca: Las Nubes
            Proceso: Lavado
            Variedad: Geisha
            Dosis: 18.5g
            Molienda: 6.5
            Rendimiento: 40ml
            Tiempo: 30s
        """.trimIndent()
        val pEs = CoffeeLensParser.parse(esLabel)
        assertEquals("Dropshoot", pEs.roaster)
        assertEquals("Colombia", pEs.originCountry)
        assertEquals("Las Nubes", pEs.farm)
        assertEquals("Washed", pEs.process)
        assertEquals("Geisha (Gesha)", pEs.variety)
        assertEquals("18.5", pEs.dose)
        assertEquals("6.5", pEs.grindSetting)
        assertEquals("40", pEs.yieldMl)
        assertEquals("30", pEs.time)

        // French label with Traitement: Lavé, Recette: 18 / 36 / 28
        val frLabel = """
            Mabo
            Pays d'origine: Ethiopie
            Région: Yirgacheffe
            Traitement: Lavé
            Variété: Heirloom
            Recette: 18 / 36 / 28
        """.trimIndent()
        val pFr = CoffeeLensParser.parse(frLabel)
        assertEquals("Mabo", pFr.roaster)
        assertEquals("Ethiopia", pFr.originCountry)
        assertEquals("Yirgacheffe", pFr.originZone)
        assertEquals("Washed", pFr.process)
        assertEquals("Heirloom", pFr.variety)
        assertEquals("18", pFr.dose)
        assertEquals("36", pFr.yieldMl)
        assertEquals("28", pFr.time)
    }

    @Test
    fun testCoffeeKnowledgeTabs() {
        val tabs = com.example.ui.dialogs.KnowledgeTab.values()
        assertEquals(4, tabs.size)
        assertEquals("ORIGINS", tabs[0].name)
        assertEquals("VARIETIES", tabs[1].name)
        assertEquals("PROCESSING", tabs[2].name)
        assertEquals("SCIENCE", tabs[3].name)
    }

    @Test
    fun testTwoSideBagOcrParsingAndLibraryAutocomplete() {
        // Side 1 (Front of bag): Roaster + Coffee Name + Origin
        val side1Front = """
            Guido
            Kagumo
            Kenya
        """.trimIndent()

        // Side 2 (Back of bag): Region, Altitude with comma separator, Farm, Process, Variety, Notes, Recipe
        val side2Back = """
            Region: Kirinyaga
            Farm: Kagumo Cooperative
            Altitude: 1,700-1,850m
            Process: Double Washed
            Variety: SL28, SL34
            Notes: Blackberry, pomegranate, almond
            18,2 / 40ml / 28s / 6,5
        """.trimIndent()

        val parsedTwoSides = CoffeeLensParser.parseMultipleSides(
            texts = listOf(side1Front, side2Back),
            knownRoasters = listOf("Guido", "Mabo")
        )
        assertEquals("Guido", parsedTwoSides.roaster)
        assertEquals("Kagumo", parsedTwoSides.name)
        assertEquals("Kenya", parsedTwoSides.originCountry)
        assertEquals("Kirinyaga", parsedTwoSides.originZone)
        assertEquals("Kagumo Cooperative", parsedTwoSides.farm)
        assertEquals("1700–1850m", parsedTwoSides.altitude)
        assertEquals("Double Washed", parsedTwoSides.process)
        assertEquals("SL28, SL34", parsedTwoSides.variety)
        assertTrue(parsedTwoSides.notes.contains("Blackberry", ignoreCase = true))
        assertEquals("18.2", parsedTwoSides.dose)
        assertEquals("40", parsedTwoSides.yieldMl)
        assertEquals("28", parsedTwoSides.time)
        assertEquals("6.5", parsedTwoSides.grindSetting)

        // Autocomplete match against existing library when only partial side is scanned
        val existingCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-kagumo",
                roaster = "Guido",
                name = "Kenya Kagumo AA",
                origin = "Kenya · Kirinyaga",
                originCountry = "Kenya",
                originZone = "Kirinyaga",
                farm = "Kagumo Factory",
                altitude = "1750m",
                process = "Double Washed",
                variety = "SL28, SL34",
                notes = "Almond, blackberry, pomegranate"
            ),
            recipes = emptyList()
        )
        val partialScan = "guido\nKenya Kagumo AA\n18.2 / 40ml / 27s / 1.2"
        val autocompleted = CoffeeLensParser.parseMultipleSides(
            texts = listOf(partialScan),
            knownRoasters = listOf("Guido"),
            existingCoffees = listOf(existingCoffee)
        )
        assertEquals("Guido", autocompleted.roaster)
        assertEquals("Kenya Kagumo AA", autocompleted.name)
        assertEquals("Kenya", autocompleted.originCountry)
        assertEquals("Kirinyaga", autocompleted.originZone)
        assertEquals("Kagumo Factory", autocompleted.farm)
        assertEquals("1750m", autocompleted.altitude)
        assertEquals("Double Washed", autocompleted.process)
        assertEquals("SL28, SL34", autocompleted.variety)
        assertEquals("18.2", autocompleted.dose)
        assertEquals("40", autocompleted.yieldMl)
        assertEquals("27", autocompleted.time)
        assertEquals("1.2", autocompleted.grindSetting)
    }

    @Test
    fun testRegionInfersCountryAndPomeloNotes() {
        val text = """
            Arusha
            Rwanda Musozi
            1,900m
            Natural
            Red Bourbon
            Strawberry, pomelo
            18.2 / 40ml / 23s / 6
        """.trimIndent()
        val parsed = CoffeeLensParser.parse(text)
        assertEquals("Arusha", parsed.roaster)
        assertEquals("Rwanda", parsed.originCountry)
        assertEquals("1900m", parsed.altitude)
        assertEquals("Natural", parsed.process)
        assertEquals("Bourbon", parsed.variety)
        assertEquals("Strawberry, pomelo", parsed.notes)
        assertEquals("18.2", parsed.dose)
        assertEquals("40", parsed.yieldMl)
        assertEquals("23", parsed.time)
        assertEquals("6", parsed.grindSetting)
    }

    @Test
    fun testRealTestBagTwoSideSpatialExtraction() {
        // Real test bag (Front + Back with handwritten recipe overlapping EXPLORE, no printed roaster name — only "G" logo)
        val frontPage = OcrScanPage(
            text = """
                ETHIOPIA
                AROROESA
                PAPAYA - PASSION FRUIT - GRAPEFRUIT
                250 g
                EXPLORE
                18.2 / 6.8 / 40ml / 30 sec
            """.trimIndent(),
            lines = listOf(
                OcrLineBox("ETHIOPIA", 40, 40, 260, 80, angle = 0f),
                OcrLineBox("AROROESA", 40, 95, 300, 145, angle = 0f),
                OcrLineBox("PAPAYA - PASSION FRUIT - GRAPEFRUIT", 40, 170, 520, 205, angle = 0f),
                OcrLineBox("250 g", 40, 240, 140, 270, angle = 0f),
                OcrLineBox("EXPLORE", 380, 240, 520, 275, angle = 0f),
                OcrLineBox("18.2 / 6.8 / 40ml / 30 sec", 40, 310, 480, 355, angle = 0f)
            )
        )

        val backPage = OcrScanPage(
            text = """
                REGION / REGIUNE
                Sidama, Aroresa
                PROCESSING / PROCESARE
                Washed
                ALTITUDE / ALTITUDINE
                1800 - 2200 m
                VARIETAL / VARIETATE
                Heirloom
                GROWER / CULTIVATOR
                Smallholder Farmers
                ROASTING PROFILE
                Filter / Espresso (filled circle) / OMNI
            """.trimIndent(),
            lines = listOf(
                // Two-column bilingual grid layout: headers on top row, values right beneath each column
                OcrLineBox("REGION / REGIUNE", 40, 40, 280, 75, angle = 0f),
                OcrLineBox("PROCESSING / PROCESARE", 340, 40, 620, 75, angle = 0f),
                OcrLineBox("Sidama, Aroresa", 40, 90, 270, 125, angle = 0f),
                OcrLineBox("Washed", 340, 90, 460, 125, angle = 0f),
                OcrLineBox("ALTITUDE / ALTITUDINE", 40, 160, 300, 195, angle = 0f),
                OcrLineBox("VARIETAL / VARIETATE", 340, 160, 600, 195, angle = 0f),
                OcrLineBox("1800 - 2200 m", 40, 210, 260, 245, angle = 0f),
                OcrLineBox("Heirloom", 340, 210, 480, 245, angle = 0f),
                OcrLineBox("GROWER / CULTIVATOR", 40, 280, 300, 315, angle = 0f),
                OcrLineBox("Smallholder Farmers", 40, 330, 310, 365, angle = 0f),
                OcrLineBox("ROASTING PROFILE", 340, 280, 580, 315, angle = 0f),
                OcrLineBox("Filter / Espresso (filled circle) / OMNI", 340, 330, 680, 365, angle = 0f)
            )
        )

        val parsed = CoffeeLensParser.parsePages(
            pages = listOf(frontPage, backPage),
            knownRoasters = listOf("Guido", "Mabo", "Dropshoot")
        )

        // Task 6: Logo-only ("G" without printed name) must NOT be guessed — user picks from known roasters
        assertEquals("", parsed.roaster)
        assertEquals("Aroresa", parsed.name)
        assertEquals("Ethiopia", parsed.originCountry)
        assertTrue(parsed.originZone.contains("Sidama"))
        assertEquals("1800–2200m", parsed.altitude)
        assertEquals("Smallholder Farmers", parsed.farm)
        assertEquals("Washed", parsed.process)
        assertEquals("Heirloom", parsed.variety)
        assertEquals("Papaya, Passion fruit, Grapefruit", parsed.notes)
        assertEquals("Espresso", parsed.roast)
        assertEquals("18.2", parsed.dose)
        assertEquals("6.8", parsed.grindSetting)
        assertEquals("40", parsed.yieldMl)
        assertEquals("30", parsed.time)
    }

    @Test
    fun testBugFixesProcessCommaOriginHeaderRoasterWordBoundaryAndRanges() {
        // 1. Process must NOT be triggered by flavor words "honey", "natural", "dry"
        val flavorTrapLabel = """
            Origins Collection
            La Palma
            Notes: Natural honey, dry fig, white peach
            ROASTING PROFILE
            Filter / Espresso / OMNI
        """.trimIndent()
        val parsedTrap = CoffeeLensParser.parse(flavorTrapLabel, knownRoasters = listOf("Guido", "Collec"))
        assertEquals("", parsedTrap.process) // NOT Honey/Natural/Dry!
        assertEquals("", parsedTrap.originCountry) // "Origins Collection" did NOT match Origin header
        assertEquals("", parsedTrap.roast) // Unmarked options remain blank

        // 2. Comma normalization must NOT turn "18.2, 40" into "18.2.40"
        val commaListNorm = CoffeeLensParser.normalizeMultilingualText("18.2, 40 and 18,4 / 37,5")
        assertTrue(commaListNorm.contains("18.2, 40"))
        assertTrue(commaListNorm.contains("18.4 / 37.5"))

        // 3. "Huila, Pitalito, Colombia" finds Colombia in ANY position and preserves all region parts
        val multiPartOrigin = CoffeeLensParser.parse("Origin: Huila, Pitalito, Colombia")
        assertEquals("Colombia", multiPartOrigin.originCountry)
        assertEquals("Huila", multiPartOrigin.originZone)
        assertEquals("Colombia · Huila", multiPartOrigin.origin)

        // 4. "Varietal / Varietate" bilingual header works without destructive normalization breaking it
        val bilingualVariety = CoffeeLensParser.parse("Varietal / Varietate\nPink Bourbon")
        assertEquals("Pink Bourbon", bilingualVariety.variety)

        // 5. Roaster matching uses word boundaries (substring in "laguidonia" does not match "Guido")
        val substringRoaster = CoffeeLensParser.parse("Laguidonia Estate\nGuatemala\n18 / 38 / 28 / 5")
        assertEquals("", substringRoaster.roaster)

        // 6. Strict range rejection (250g bag weight, 15g, 45ml, 55s, 35 grind must be rejected)
        val outOfRange = CoffeeLensParser.parse("250g\nDose: 15g\nYield: 45ml\nTime: 55s\nGrind: 35")
        assertEquals("", outOfRange.dose)
        assertEquals("", outOfRange.yieldMl)
        assertEquals("", outOfRange.time)
        assertEquals("", outOfRange.grindSetting)
    }

    @Test
    fun testSevenLanguageLabelDictionaryAndTranslations() {
        // Romanian with accents & uppercase
        val ro = CoffeeLensParser.parse(
            "ORIGINE: ETIOPIA\nREGIUNE: GUJI\nPROCESARE: SPĂLATĂ\nALTITUDINE: 1950 m\nNOTE: CITRICE, PIERSICĂ"
        )
        assertEquals("Ethiopia", ro.originCountry)
        assertEquals("Guji", ro.originZone)
        assertEquals("Washed", ro.process)
        assertEquals("1950m", ro.altitude)
        assertEquals("Citrus, peach", ro.notes)

        // Italian
        val it = CoffeeLensParser.parse(
            "Paese d'origine: Kenia\nRegione: Nyeri\nLavorazione: Lavato\nNote di degustazione: mirtilli, miele"
        )
        assertEquals("Kenya", it.originCountry)
        assertEquals("Nyeri", it.originZone)
        assertEquals("Washed", it.process)
        assertEquals("Blueberry, honey", it.notes)

        // German
        val de = CoffeeLensParser.parse(
            "Herkunft: Kolumbien\nAnbaugebiet: Cauca\nAufbereitung: Gewaschen\nGeschmack: Himbeere, Honig"
        )
        assertEquals("Colombia", de.originCountry)
        assertEquals("Cauca", de.originZone)
        assertEquals("Washed", de.process)
        assertEquals("Raspberry, honey", de.notes)

        // Portuguese
        val pt = CoffeeLensParser.parse(
            "Origem: Brasil\nRegião: Cerrado Mineiro\nProcessamento: Lavado\nNotas sensoriais: maracujá, caramelo"
        )
        assertEquals("Brazil", pt.originCountry)
        assertEquals("Cerrado Mineiro", pt.originZone)
        assertEquals("Washed", pt.process)
        assertEquals("Passion fruit, caramel", pt.notes)
    }

    @Test
    fun testGeminiVisionStrictJsonParsingAndRangeEnforcement() {
        val validJson = """
            {
              "dose": "18,2",
              "yieldMl": "40",
              "time": "30",
              "grindSetting": "6.8",
              "roaster": "",
              "name": "Aroresa",
              "country": "Ethiopia",
              "region": "Sidama",
              "altitude": "1800 - 2200 m",
              "producer": "Smallholder Farmers",
              "process": "Spălată",
              "variety": "Heirloom",
              "notes": "Papaya, Fructul pasiunii, Grapefruit",
              "roast": "Espresso"
            }
        """.trimIndent()
        val parsed = CoffeeLensGeminiScanner.parseStrictJson(validJson)
        assertEquals("", parsed.roaster)
        assertEquals("Aroresa", parsed.name)
        assertEquals("Ethiopia", parsed.originCountry)
        assertEquals("Sidama", parsed.originZone)
        assertEquals("1800–2200m", parsed.altitude)
        assertEquals("Smallholder Farmers", parsed.farm)
        assertEquals("Washed", parsed.process)
        assertEquals("Heirloom", parsed.variety)
        assertEquals("Papaya, passion fruit, Grapefruit", parsed.notes)
        assertEquals("Espresso", parsed.roast)
        assertEquals("18.2", parsed.dose)
        assertEquals("40", parsed.yieldMl)
        assertEquals("30", parsed.time)
        assertEquals("6.8", parsed.grindSetting)

        // Out-of-range values inside JSON (like 250g bag weight) must be rejected
        val invalidRangeJson = """
            {
              "dose": "250",
              "yieldMl": "45",
              "time": "15",
              "grindSetting": "35.0",
              "roaster": "",
              "name": "Chelbesa",
              "country": "Ethiopia",
              "region": "",
              "altitude": "",
              "producer": "",
              "process": "",
              "variety": "",
              "notes": "",
              "roast": ""
            }
        """.trimIndent()
        val sanitized = CoffeeLensGeminiScanner.parseStrictJson(invalidRangeJson)
        assertEquals("", sanitized.dose)
        assertEquals("", sanitized.yieldMl)
        assertEquals("", sanitized.time)
        assertEquals("", sanitized.grindSetting)
        assertEquals("", sanitized.roast)
    }
}
