package com.example.ui

import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.EspressoExtractionCodec
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.util.SearchUtils

internal fun filterPublicRecipesList(
    list: List<PublicRecipe>,
    query: String
): List<PublicRecipe> {
    val complete = list.filter { recipe ->
        recipe.coffeeName.isNotBlank() &&
            com.example.data.model.PublicRecipeValidator.isCompleteForCommunity(recipe)
    }
    if (query.isBlank()) return complete
    return complete.filter { recipe ->
        SearchUtils.matchesAny(
            query,
            recipe.coffeeName,
            recipe.roaster,
            recipe.origin,
            recipe.process,
            recipe.variety,
            recipe.tastingNotes,
            recipe.grinder,
            recipe.machine,
            recipe.authorName,
            recipe.notes
        ) || matchesRecipeTypeAndBrewFields(
            query = query,
            recipeType = recipe.recipeType,
            brewMethod = recipe.brewMethod,
            targetWaterMl = recipe.targetWaterMl,
            pourStagesJson = recipe.pourStagesJson
        )
    }
}

internal fun sortCoffeesList(
    coffees: List<CoffeeWithRecipes>,
    @Suppress("UNUSED_PARAMETER") roasters: List<RoasterEntity>,
    sortOpt: CoffeeSortOption,
    ascending: Boolean = true
): List<CoffeeWithRecipes> {
    return coffees.sortedWith { a, b ->
        when (sortOpt) {
            CoffeeSortOption.ROASTER_DEFAULT -> {
                val comp = compareWithBlanksLast(a.coffee.roaster, b.coffee.roaster, ascending)
                if (comp != 0) {
                    comp
                } else {
                    if (ascending) {
                        a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                    } else {
                        b.coffee.name.compareTo(a.coffee.name, ignoreCase = true)
                    }
                }
            }
            CoffeeSortOption.ORIGIN_COUNTRY -> {
                val comp = compareWithBlanksLast(a.coffee.originCountry, b.coffee.originCountry, ascending)
                if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
            }
            CoffeeSortOption.REGION -> {
                val comp = compareWithBlanksLast(a.coffee.region, b.coffee.region, ascending)
                if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
            }
            CoffeeSortOption.VARIETY -> {
                val comp = compareWithBlanksLast(a.coffee.variety.trim(), b.coffee.variety.trim(), ascending)
                if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
            }
            CoffeeSortOption.PROCESS -> {
                val comp = compareWithBlanksLast(a.coffee.process.trim(), b.coffee.process.trim(), ascending)
                if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
            }
        }
    }
}

internal fun compareWithBlanksLast(s1: String, s2: String, ascending: Boolean): Int {
    val b1 = s1.isBlank()
    val b2 = s2.isBlank()
    if (b1 && b2) return 0
    if (b1) return 1
    if (b2) return -1
    val result = s1.compareTo(s2, ignoreCase = true)
    return if (ascending) result else -result
}

internal fun matchesCoffeeQuery(cwr: CoffeeWithRecipes, q: String): Boolean {
    val c = cwr.coffee
    if (SearchUtils.matchesAny(
            q, c.name, c.roaster, c.origin, c.process, c.variety, c.notes,
            c.farm, c.altitude, c.displayCountry, c.displayZone, c.roastLevel
        )
    ) {
        return true
    }

    return cwr.recipes.any { r ->
        SearchUtils.matchesAny(
            q,
            r.grinder,
            r.machine,
            r.grindSetting,
            r.roast,
            r.waterTemp,
            r.waterPpm,
            r.grinderUpgrade,
            r.notes
        ) || matchesRecipeTypeAndBrewFields(
            query = q,
            recipeType = r.recipeType,
            brewMethod = r.brewMethod,
            targetWaterMl = r.targetWaterMl,
            pourStagesJson = r.pourStagesJson
        )
    }
}

private fun matchesRecipeTypeAndBrewFields(
    query: String,
    recipeType: String,
    brewMethod: String,
    targetWaterMl: String,
    pourStagesJson: String
): Boolean {
    val hasPourStages = pourStagesJson.isNotBlank() &&
        pourStagesJson.trim() != "[]" &&
        !EspressoExtractionCodec.isEspressoStagesJson(pourStagesJson)
    val isBrew = recipeType.equals(RECIPE_TYPE_BREW, ignoreCase = true) ||
        brewMethod.isNotBlank() ||
        hasPourStages
    val categoryKeywords = if (isBrew) {
        "brew pour pour-over pourover pour over filter"
    } else {
        "espresso"
    }
    val stageLabels = if (hasPourStages) {
        BrewRecipeCodec.decodePourStages(pourStagesJson).joinToString(" ") { it.label }
    } else {
        ""
    }
    if (SearchUtils.matchesAny(
            query,
            recipeType,
            brewMethod,
            targetWaterMl,
            categoryKeywords,
            stageLabels
        )
    ) {
        return true
    }
    val compactQuery = SearchUtils.normalize(query).replace(" ", "").replace("-", "")
    if (compactQuery.length >= 2 && brewMethod.isNotBlank()) {
        val compactMethod = SearchUtils.normalize(brewMethod).replace(" ", "").replace("-", "")
        if (compactMethod.contains(compactQuery)) return true
    }
    return false
}
