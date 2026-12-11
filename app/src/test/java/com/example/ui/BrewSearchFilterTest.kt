package com.example.ui

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrewSearchFilterTest {

    private fun coffeeWithMethod(
        id: String,
        name: String,
        recipeType: String = RECIPE_TYPE_BREW,
        brewMethod: String = "",
        pourStagesJson: String = ""
    ): CoffeeWithRecipes = CoffeeWithRecipes(
        coffee = CoffeeEntity(
            id = id,
            name = name,
            roaster = "Test Roaster",
            origin = "Ethiopia",
            process = "",
            variety = "",
            notes = ""
        ),
        recipes = listOf(
            RecipeEntity(
                id = "r_$id",
                coffeeId = id,
                grinder = "Comandante C40",
                recipeType = recipeType,
                brewMethod = brewMethod,
                pourStagesJson = pourStagesJson,
                targetWaterMl = if (recipeType == RECIPE_TYPE_BREW) "250" else "",
                dose = "15",
                yieldMl = "220",
                time = "165"
            )
        )
    )

    @Test
    fun searchingBrewShowsAllBrewMethodsAndExcludesEspressoOnly() {
        val v60 = coffeeWithMethod("c_v60", "Guji Floral", brewMethod = "V60")
        val snap = coffeeWithMethod("c_snap", "Nyeri SL28", brewMethod = "Snap")
        val chemex = coffeeWithMethod("c_chemex", "Tarrazu Clean", brewMethod = "Chemex")
        val aero = coffeeWithMethod("c_aero", "Huila Pink Bourbon", brewMethod = "AeroPress")
        val kalita = coffeeWithMethod("c_kalita", "Gedeo Sweet", brewMethod = "Kalita Wave")
        val genericBrew = coffeeWithMethod("c_brew", "Yirgacheffe Filter", brewMethod = "BREW")
        val espressoOnly = coffeeWithMethod("c_esp", "Brazil Nutty", recipeType = RECIPE_TYPE_ESPRESSO, brewMethod = "")

        val all = listOf(v60, snap, chemex, aero, kalita, genericBrew, espressoOnly)

        val brewMatches = all.filter { matchesCoffeeQuery(it, "brew") }.map { it.coffee.id }
        assertEquals(
            listOf("c_v60", "c_snap", "c_chemex", "c_aero", "c_kalita", "c_brew"),
            brewMatches
        )
        assertFalse(matchesCoffeeQuery(espressoOnly, "brew"))
        assertTrue(matchesCoffeeQuery(espressoOnly, "espresso"))
    }

    @Test
    fun searchingSpecificBrewMethodFiltersToMatchingMethod() {
        val v60 = coffeeWithMethod("c_v60", "Guji Floral", brewMethod = "V60")
        val snap = coffeeWithMethod("c_snap", "Nyeri SL28", brewMethod = "Snap")
        val chemex = coffeeWithMethod("c_chemex", "Tarrazu Clean", brewMethod = "Chemex")
        val aero = coffeeWithMethod("c_aero", "Huila Pink Bourbon", brewMethod = "AeroPress")
        val kalita = coffeeWithMethod("c_kalita", "Gedeo Sweet", brewMethod = "Kalita Wave")
        val all = listOf(v60, snap, chemex, aero, kalita)

        assertEquals(listOf("c_v60"), all.filter { matchesCoffeeQuery(it, "v60") }.map { it.coffee.id })
        assertEquals(listOf("c_snap"), all.filter { matchesCoffeeQuery(it, "snap") }.map { it.coffee.id })
        assertEquals(listOf("c_chemex"), all.filter { matchesCoffeeQuery(it, "chemex") }.map { it.coffee.id })
        assertEquals(listOf("c_aero"), all.filter { matchesCoffeeQuery(it, "aeropress") }.map { it.coffee.id })
        assertEquals(listOf("c_aero"), all.filter { matchesCoffeeQuery(it, "aero press") }.map { it.coffee.id })
        assertEquals(listOf("c_kalita"), all.filter { matchesCoffeeQuery(it, "kalita") }.map { it.coffee.id })
    }

    @Test
    fun communityPublicRecipeSearchMatchesBrewAndMethods() {
        val v60Public = PublicRecipe(
            id = "p_v60",
            coffeeName = "Worka Sakaro",
            roaster = "Roaster A",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            targetWaterMl = "250"
        )
        val snapPublic = PublicRecipe(
            id = "p_snap",
            coffeeName = "Kirinyaga",
            roaster = "Roaster B",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "Snap",
            targetWaterMl = "240"
        )
        val espPublic = PublicRecipe(
            id = "p_esp",
            coffeeName = "Cerrado",
            roaster = "Roaster C",
            recipeType = RECIPE_TYPE_ESPRESSO
        )

        val list = listOf(v60Public, snapPublic, espPublic)
        assertEquals(listOf("p_v60", "p_snap"), filterPublicRecipesList(list, "brew").map { it.id })
        assertEquals(listOf("p_v60"), filterPublicRecipesList(list, "V60").map { it.id })
        assertEquals(listOf("p_snap"), filterPublicRecipesList(list, "snap").map { it.id })
        assertEquals(listOf("p_esp"), filterPublicRecipesList(list, "espresso").map { it.id })
    }
}
