package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.origin.CoffeeCountries
import com.example.data.repository.CoffeeRepository
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.components.CountryRegionEditorDialog
import com.example.ui.dialogs.VarietiesTabContent
import com.example.ui.dialogs.cachedKnowledgeEncyclopedia
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RegionDeleteAndNyasalandTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun cleanup() {
        CoffeeCountries.clearCustomRegions()
    }

    @Test
    fun editCountryRegionModalDeletesCustomRegionAndClearsSelectedWrongPlace() {
        CoffeeCountries.registerCustomRegion("Rwanda", "WrongPlace")
        assertTrue(CoffeeCountries.regionsForCountry("Rwanda").any { it.canonicalName == "Wrongplace" && it.isCustom })

        val deletedPairs = mutableListOf<Pair<String, String>>()
        var savedCountry = ""
        var savedRegion = ""

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CountryRegionEditorDialog(
                    initialCountry = "Rwanda",
                    initialRegion = "Wrongplace",
                    onDismiss = {},
                    onConfirm = { c, r ->
                        savedCountry = c
                        savedRegion = r
                    },
                    onCustomRegionDeleted = { c, r ->
                        deletedPairs.add(c to r)
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_region_dropdown").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("region_option_wrongplace").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_delete_region_wrongplace").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_delete_region_wrongplace").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Rwanda" to "Wrongplace"), deletedPairs)
        assertFalse(CoffeeCountries.regionsForCountry("Rwanda").any { it.canonicalName.equals("Wrongplace", ignoreCase = true) })
        composeRule.onAllNodesWithTag("region_option_wrongplace").assertCountEquals(0)

        // Dismiss menu by clicking a valid region and saving; verifies deleted region was cleared
        composeRule.onNodeWithTag("region_option_huye").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_country_region").performClick()
        composeRule.waitForIdle()

        assertEquals("Rwanda", savedCountry)
        assertEquals("Huye", savedRegion)
    }

    @Test
    fun repositoryAddAndDeleteCustomRegionPersistsInRoomAndRegistry() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo = CoffeeRepository(
                coffeeDao = db.coffeeDao(),
                roasterDao = db.roasterDao(),
                coroutineScope = repoScope,
                customRegionDao = db.customRegionDao(),
                shouldSeedWhenEmpty = { false }
            )
            repo.awaitInitialSeed()

            val added = repo.addCustomRegion("Uganda", "Misspelled Valley")
            assertNotNull(added)
            assertEquals("Misspelled Valley", added?.regionCanonical)
            assertEquals(1, db.customRegionDao().getAllCustomRegions().size)
            assertTrue(CoffeeCountries.regionsForCountry("Uganda").any { it.canonicalName == "Misspelled Valley" && it.isCustom })

            val deletedId = repo.deleteCustomRegion("Uganda", "Misspelled Valley")
            assertEquals(added?.id, deletedId)
            assertTrue(db.customRegionDao().getAllCustomRegions().isEmpty())
            assertFalse(CoffeeCountries.regionsForCountry("Uganda").any { it.canonicalName == "Misspelled Valley" })
        } finally {
            repoScope.cancel()
            db.close()
        }
    }

    @Test
    fun nyasalandExistsInKnowledgeVarietyVarietyTreeAndVarietyManager() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. CoffeeVarietyManager
        assertTrue(CoffeeVarietyManager.STANDARD_VARIETIES.contains("Nyasaland"))
        assertEquals("Nyasaland", CoffeeVarietyManager.standardizeVariety("nyasaland"))
        assertEquals("Nyasaland", CoffeeVarietyManager.standardizeVariety("Bugisu Local"))
        assertTrue(CoffeeVarietyManager.scanAndExtractVarietiesText("Typica, Nyasaland").contains("Nyasaland"))

        // 2. Knowledge Encyclopedia (Variety + Uganda Origin)
        val nyasaland = cachedKnowledgeEncyclopedia.varieties.find { it.name == "Nyasaland" }
        assertNotNull("Expected Nyasaland in knowledge_encyclopedia.json varieties", nyasaland)
        requireNotNull(nyasaland)
        assertEquals("East Africa", nyasaland.originCategory)
        assertTrue(nyasaland.originRegion.contains("Mount Elgon"))
        assertTrue(nyasaland.originRegion.contains("Bugisu"))
        assertTrue(nyasaland.lineage.contains("Typica"))
        assertTrue(nyasaland.lineage.contains("1878"))
        assertTrue(nyasaland.cupProfile.contains("floral", ignoreCase = true))
        assertTrue(nyasaland.cupProfile.contains("almond", ignoreCase = true))
        assertTrue(nyasaland.agronomicTraits.contains("bronze leaf tips", ignoreCase = true))
        assertTrue(nyasaland.historyDescription.contains("white stem borer", ignoreCase = true))
        assertTrue(nyasaland.historyDescription.contains("Slow Food Presidium"))
        assertTrue(nyasaland.historyDescription.contains("World Coffee Research"))

        val ugandaOrigin = cachedKnowledgeEncyclopedia.origins.find { it.country == "Uganda" }
        assertNotNull(ugandaOrigin)
        assertTrue(ugandaOrigin!!.commonVarieties.contains("Nyasaland"))

        // 3. Variety Tree HTML asset
        val treeHtml = context.assets.open("coffee-variety-tree.html").bufferedReader().use { it.readText() }
        assertTrue(treeHtml.contains("Nyasaland (Bugisu)"))
        assertTrue(treeHtml.contains("Jamaican Typica stock, 1878"))

        // 4. Coffee Knowledge Varieties Tab Compose UI search
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                VarietiesTabContent(initialVarietyQuery = "Nyasaland")
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("HISTORIC TYPICA · BUGISU").assertIsDisplayed()
        composeRule.onAllNodesWithText("Nyasaland").assertCountEquals(2)
        composeRule.onAllNodesWithText("Mount Elgon", substring = true).assertCountEquals(2)
    }
}
