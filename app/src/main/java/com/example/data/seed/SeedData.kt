package com.example.data.seed

import com.example.data.CatalogResourceLoader
import com.example.data.CatalogResourceLoader.mapObjects
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.util.CoffeeDataScanner

object SeedData {
    val COLOR_POOL = listOf(
        Triple("#4A3D2E", "#F4E8D8", "#8B6B3C"),
        Triple("#2E4A44", "#E0F4EE", "#3C8B7A"),
        Triple("#4A2E3D", "#F4E0EA", "#8B3C6B"),
        Triple("#3D4A2E", "#EEF4E0", "#6B8B3C"),
        Triple("#2E3D4A", "#E0EAF4", "#3C6B8B")
    )

    fun colorForRoaster(name: String, existingCount: Int): Triple<String, String, String> =
        COLOR_POOL[existingCount % COLOR_POOL.size]

    private val cachedRoot by lazy { CatalogResourceLoader.loadJsonObject("seed_data.json") }

    private val cachedRoasters: List<RoasterEntity> by lazy {
        cachedRoot.getJSONArray("roasters").mapObjects { r ->
            RoasterEntity(
                name = r.optString("name"),
                bgHex = r.optString("bgHex"),
                textHex = r.optString("textHex"),
                chipHex = r.optString("chipHex"),
                orderIndex = r.optInt("orderIndex")
            )
        }
    }

    private val rawInitialCoffeesWithRecipes: List<CoffeeWithRecipes> by lazy {
        cachedRoot.getJSONArray("coffees").mapObjects { item ->
            val c = item.getJSONObject("coffee")
            val coffee = CoffeeEntity(
                id = c.optString("id"),
                roaster = c.optString("roaster"),
                name = c.optString("name"),
                originCountry = c.optString("originCountry"),
                originZone = c.optString("originZone"),
                farm = c.optString("farm"),
                altitude = c.optString("altitude"),
                origin = c.optString("origin"),
                process = c.optString("process"),
                variety = c.optString("variety"),
                notes = c.optString("notes")
            )
            val recipes = item.getJSONArray("recipes").mapObjects { r ->
                RecipeEntity(
                    id = r.optString("id"),
                    coffeeId = r.optString("coffeeId"),
                    grinder = r.optString("grinder"),
                    grinderType = r.optString("grinderType", "Original"),
                    grinderUpgrade = r.optString("grinderUpgrade"),
                    machine = r.optString("machine"),
                    dose = r.optString("dose"),
                    yieldMl = r.optString("yieldMl"),
                    time = r.optString("time"),
                    grindSetting = r.optString("grindSetting"),
                    waterTemp = r.optString("waterTemp"),
                    roast = r.optString("roast", "Espresso"),
                    notes = r.optString("notes"),
                    orderIndex = r.optInt("orderIndex"),
                    recipeType = r.optString("recipeType", RECIPE_TYPE_ESPRESSO)
                )
            }
            CoffeeWithRecipes(coffee = coffee, recipes = recipes)
        }
    }

    fun getInitialRoasters(): List<RoasterEntity> = cachedRoasters

    fun getInitialCoffeesWithRecipes(): List<CoffeeWithRecipes> = rawInitialCoffeesWithRecipes.map { cwr ->
        cwr.copy(coffee = CoffeeDataScanner.scanAndNormalize(cwr.coffee))
    }
}
