package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.CoffeeLensParser
import com.example.data.seed.SeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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
        assertEquals(15, seedRoasters.size)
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
}
