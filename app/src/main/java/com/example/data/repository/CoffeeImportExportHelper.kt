package com.example.data.repository

import com.example.data.lens.CoffeeLensParser
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.extractCountry
import com.example.data.local.entity.extractZone
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CoffeeDataScanner
import com.example.util.WaterPpmHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object CoffeeImportExportHelper {

    suspend fun exportToJSON(
        coffees: List<CoffeeWithRecipes>,
        roasters: List<RoasterEntity>
    ): String = withContext(Dispatchers.Default) {
        val root = JSONObject()
        root.put("app", "coffee-log")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val roasterArray = JSONArray()
        val roasterColorsObj = JSONObject()
        roasters.forEach { r ->
            roasterArray.put(r.name)
            val cObj = JSONObject()
            cObj.put("bg", r.bgHex)
            cObj.put("text", r.textHex)
            cObj.put("chip", r.chipHex)
            roasterColorsObj.put(r.name, cObj)
        }
        root.put("roasters", roasterArray)
        root.put("roasterColors", roasterColorsObj)

        val coffeeArray = JSONArray()
        coffees.forEach { cwr ->
            val cObj = JSONObject()
            cObj.put("id", cwr.coffee.id)
            cObj.put("roaster", cwr.coffee.roaster)
            cObj.put("name", cwr.coffee.name)
            cObj.put("originCountry", cwr.coffee.displayCountry)
            cObj.put("originZone", cwr.coffee.displayZone)
            cObj.put("farm", cwr.coffee.farm)
            cObj.put("altitude", cwr.coffee.altitude)
            cObj.put("origin", cwr.coffee.origin)
            cObj.put("process", cwr.coffee.process)
            cObj.put("variety", cwr.coffee.variety)
            cObj.put("notes", cwr.coffee.notes)
            cObj.put("digitalPassportUrl", cwr.coffee.digitalPassportUrl)
            cObj.put("roastLevel", cwr.coffee.roastLevel)

            val recArray = JSONArray()
            cwr.recipes.forEach { rec ->
                val rObj = JSONObject()
                rObj.put("id", rec.id)
                rObj.put("grinder", rec.grinder)
                rObj.put("grinderType", rec.grinderType)
                rObj.put("grinderUpgrade", rec.grinderUpgrade)
                rObj.put("machine", rec.machine)
                rObj.put("dose", rec.dose)
                rObj.put("yieldMl", rec.yieldMl)
                rObj.put("time", rec.time)
                rObj.put("grindSetting", rec.grindSetting)
                rObj.put("waterTemp", rec.waterTemp)
                rObj.put("roast", rec.roast)
                rObj.put("notes", rec.notes)
                rObj.put("isPublic", rec.isPublic)
                rObj.put("recipeType", rec.recipeType)
                rObj.put("brewMethod", rec.brewMethod)
                rObj.put("targetWaterMl", rec.targetWaterMl)
                rObj.put("pourStagesJson", rec.pourStagesJson)
                rObj.put("waterPpm", rec.waterPpm)
                recArray.put(rObj)
            }
            cObj.put("recipes", recArray)
            coffeeArray.put(cObj)
        }
        root.put("coffees", coffeeArray)
        root.toString(2)
    }

    suspend fun exportToCSV(coffees: List<CoffeeWithRecipes>): String = withContext(Dispatchers.Default) {
        val sb = StringBuilder()
        sb.append("roaster,name,country,region,farm,altitude,origin,process,variety,notes,grinder,grinderType,grinderUpgrade,machine,dose,yieldMl,time,grindSetting,waterTemp,roast,brewNotes,digitalPassportUrl,roastLevel,recipeType,brewMethod,targetWaterMl,pourStagesJson,waterPpm\n")
        coffees.forEach { cwr ->
            cwr.recipes.forEach { rec ->
                val row = listOf(
                    cwr.coffee.roaster,
                    cwr.coffee.name,
                    cwr.coffee.displayCountry,
                    cwr.coffee.displayZone,
                    cwr.coffee.farm,
                    cwr.coffee.altitude,
                    cwr.coffee.origin,
                    cwr.coffee.process,
                    cwr.coffee.variety,
                    cwr.coffee.notes,
                    rec.grinder,
                    rec.grinderType,
                    rec.grinderUpgrade,
                    rec.machine,
                    rec.dose,
                    rec.yieldMl,
                    rec.time,
                    rec.grindSetting,
                    rec.waterTemp,
                    rec.roast,
                    rec.notes,
                    cwr.coffee.digitalPassportUrl,
                    cwr.coffee.roastLevel,
                    rec.recipeType,
                    rec.brewMethod,
                    rec.targetWaterMl,
                    rec.pourStagesJson,
                    rec.waterPpm
                ).map { csvEscape(it) }
                sb.append(row.joinToString(",")).append("\n")
            }
        }
        sb.toString()
    }

    private fun csvEscape(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    suspend fun importData(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        text: String,
        mode: ImportMode
    ): Result<Int> {
        return try {
            val isJSON = text.trimStart().startsWith("{")
            val coffeesToInsert = mutableListOf<CoffeeWithRecipes>()
            val roastersToInsert = mutableListOf<RoasterEntity>()

            if (isJSON) {
                parseJsonImport(text, coffeesToInsert, roastersToInsert)
            } else {
                parseCsvImport(text, coffeesToInsert)
            }

            if (mode == ImportMode.REPLACE) {
                coffeeDao.deleteAllRecipes()
                coffeeDao.deleteAllCoffees()
                if (roastersToInsert.isNotEmpty()) {
                    roasterDao.deleteAllRoasters()
                    val uniqueRoasters = mutableListOf<RoasterEntity>()
                    roastersToInsert.forEach { r ->
                        val trimmed = r.name.trim()
                        if (trimmed.isNotEmpty() && uniqueRoasters.none { it.name.trim().equals(trimmed, ignoreCase = true) }) {
                            uniqueRoasters.add(r.copy(name = trimmed))
                        }
                    }
                    roasterDao.insertRoasters(uniqueRoasters)
                }
                coffeeDao.insertCoffees(coffeesToInsert.map { it.coffee })
                coffeeDao.insertRecipes(coffeesToInsert.flatMap { it.recipes })
                Result.success(coffeesToInsert.size)
            } else {
                val stats = CoffeeMergeAndCleanupHelper.mergeCoffeesAndRecipes(
                    coffeeDao = coffeeDao,
                    roasterDao = roasterDao,
                    incomingCoffees = coffeesToInsert,
                    incomingRoasters = roastersToInsert
                )
                Result.success(stats.coffeesInserted + stats.coffeesMerged)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseJsonImport(
        text: String,
        coffeesToInsert: MutableList<CoffeeWithRecipes>,
        roastersToInsert: MutableList<RoasterEntity>
    ) {
        val root = JSONObject(text)
        val cArray = root.optJSONArray("coffees") ?: JSONArray()
        val rColors = root.optJSONObject("roasterColors")

        for (i in 0 until cArray.length()) {
            val rawObj = cArray.getJSONObject(i)
            val cObj = rawObj.optJSONObject("coffee") ?: rawObj
            val id = cObj.optString("id", "c" + System.currentTimeMillis() + i)
            val roaster = cObj.optString("roaster", "Unlabeled")
            val name = cObj.optString("name", "Untitled")
            val origin = CoffeeMergeAndCleanupHelper.standardizeOriginText(cObj.optString("origin", ""))
            val process = cObj.optString("process", "")
            val rawVariety = cObj.optString("variety", "")
            val notes = cObj.optString("notes", "")
            val farm = cObj.optString("farm", "")
            val altitude = cObj.optString("altitude", "")
            val country = cObj.optString("originCountry", "")
            val zone = cObj.optString("originZone", "")
            val digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(cObj.optString("digitalPassportUrl", ""))
            val roastLevel = cObj.optString("roastLevel", "")
            val variety = if (rawVariety.isNotBlank()) {
                CoffeeVarietyManager.standardizeVariety(rawVariety)
            } else {
                val fromNotes = CoffeeVarietyManager.scanAndExtractVarieties(notes)
                if (fromNotes.isNotEmpty()) {
                    fromNotes.joinToString(", ")
                } else {
                    val fromName = CoffeeVarietyManager.scanAndExtractVarieties(name)
                    if (fromName.isNotEmpty()) fromName.joinToString(", ") else ""
                }
            }

            val rawCoffeeEntity = CoffeeEntity(
                id = id,
                roaster = roaster,
                name = name,
                originCountry = country.ifBlank { extractCountry(origin) },
                originZone = zone.ifBlank { extractZone(origin) },
                farm = farm,
                altitude = altitude,
                origin = origin,
                process = process,
                variety = variety,
                notes = notes,
                digitalPassportUrl = digitalPassportUrl,
                roastLevel = roastLevel
            )
            val coffeeEntity = CoffeeDataScanner.scanAndNormalize(rawCoffeeEntity, deriveRegionFallback = false)
            val recArray = rawObj.optJSONArray("recipes") ?: cObj.optJSONArray("recipes") ?: JSONArray()
            val recipes = mutableListOf<RecipeEntity>()

            for (j in 0 until recArray.length()) {
                val rObj = recArray.getJSONObject(j)
                val rId = rObj.optString("id", "$id-r$j")
                recipes.add(
                    RecipeEntity(
                        id = rId,
                        coffeeId = id,
                        grinder = rObj.optString("grinder", ""),
                        grinderType = rObj.optString("grinderType", "Original"),
                        grinderUpgrade = rObj.optString("grinderUpgrade", ""),
                        machine = rObj.optString("machine", ""),
                        dose = rObj.optString("dose", ""),
                        yieldMl = rObj.optString("yieldMl", ""),
                        time = rObj.optString("time", ""),
                        grindSetting = rObj.optString("grindSetting", ""),
                        waterTemp = rObj.optString("waterTemp", ""),
                        roast = rObj.optString("roast", ""),
                        notes = rObj.optString("notes", ""),
                        orderIndex = j,
                        isPublic = rObj.optBoolean("isPublic", false),
                        recipeType = rObj.optString("recipeType", RECIPE_TYPE_ESPRESSO).ifBlank { RECIPE_TYPE_ESPRESSO },
                        brewMethod = rObj.optString("brewMethod", ""),
                        targetWaterMl = rObj.optString("targetWaterMl", ""),
                        pourStagesJson = rObj.optString("pourStagesJson", ""),
                        waterPpm = WaterPpmHelper.normalizeForStorage(rObj.optString("waterPpm", ""))
                    )
                )
            }
            if (recipes.isEmpty()) {
                recipes.add(
                    RecipeEntity(
                        id = "$id-r0",
                        coffeeId = id,
                        grinder = "",
                        grinderType = "Original",
                        grinderUpgrade = "",
                        machine = "",
                        dose = "",
                        yieldMl = "",
                        time = "",
                        grindSetting = "",
                        waterTemp = "",
                        roast = "",
                        notes = ""
                    )
                )
            }
            coffeesToInsert.add(CoffeeWithRecipes(coffeeEntity, recipes))
        }

        if (rColors != null) {
            val keys = rColors.keys()
            var idx = 0
            while (keys.hasNext()) {
                val k = keys.next()
                val colorObj = rColors.getJSONObject(k)
                roastersToInsert.add(
                    RoasterEntity(
                        name = k,
                        bgHex = colorObj.optString("bg", "#3D3D3D"),
                        textHex = colorObj.optString("text", "#E8E8E8"),
                        chipHex = colorObj.optString("chip", "#6B6B6B"),
                        orderIndex = idx++
                    )
                )
            }
        }
    }

    private fun parseCsvImport(
        text: String,
        coffeesToInsert: MutableList<CoffeeWithRecipes>
    ) {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return

        val headerCells = parseCSVLine(lines[0]).map { it.trim().lowercase() }
        val colMap = headerCells.withIndex().associate { it.value to it.index }
        val hasNamedHeaders = colMap.containsKey("roaster") && (colMap.containsKey("origin") || colMap.containsKey("country"))

        val groups = mutableMapOf<String, CoffeeWithRecipes>()
        for (i in 1 until lines.size) {
            val cells = parseCSVLine(lines[i])
            if (cells.size >= 4) {
                fun getVal(col: String, fallbackIdx: Int): String {
                    val idx = if (hasNamedHeaders) colMap[col] else fallbackIdx
                    return if (idx != null && idx < cells.size) cells[idx] else ""
                }

                val roaster = getVal("roaster", 0).ifBlank { "Unlabeled" }
                val name = getVal("name", 1).ifBlank { "Untitled" }
                val country = getVal("country", -1)
                val region = getVal("region", -1)
                val farm = getVal("farm", -1)
                val altitude = getVal("altitude", -1)
                val rawOrigin = if (hasNamedHeaders) {
                    getVal("origin", 2).ifBlank {
                        if (country.isNotBlank() && region.isNotBlank()) "$country · $region"
                        else country.ifBlank { region }
                    }
                } else {
                    cells.getOrNull(2) ?: ""
                }
                val origin = CoffeeMergeAndCleanupHelper.standardizeOriginText(rawOrigin)
                val process = getVal("process", 3)
                val rawVariety = getVal("variety", 4)
                val notes = getVal("notes", 5)
                val variety = if (rawVariety.isNotBlank()) {
                    CoffeeVarietyManager.standardizeVariety(rawVariety)
                } else {
                    val scanned = CoffeeVarietyManager.scanAndExtractVarieties("$name $notes $origin")
                    if (scanned.isNotEmpty()) scanned.joinToString(", ") else ""
                }
                val key = "$roaster|||$name|||$origin"

                val coffeeId = "c" + System.currentTimeMillis() + i
                val digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(getVal("digitalpassporturl", -1))
                val roastLevel = getVal("roastlevel", -1)
                val rawCoffee = CoffeeEntity(
                    id = coffeeId,
                    roaster = roaster,
                    name = name,
                    originCountry = country.ifBlank { extractCountry(origin) },
                    originZone = region.ifBlank { extractZone(origin) },
                    farm = farm,
                    altitude = altitude,
                    origin = origin,
                    process = process,
                    variety = variety,
                    notes = notes,
                    digitalPassportUrl = digitalPassportUrl,
                    roastLevel = roastLevel
                )
                val normalizedCoffee = CoffeeDataScanner.scanAndNormalize(rawCoffee, deriveRegionFallback = false)

                val cwr = groups.getOrPut(key) {
                    CoffeeWithRecipes(normalizedCoffee, mutableListOf())
                }
                val recId = "r_${UUID.randomUUID()}"
                val recipe = RecipeEntity(
                    id = recId,
                    coffeeId = cwr.coffee.id,
                    grinder = getVal("grinder", 6),
                    grinderType = getVal("grindertype", 7).ifBlank { "Original" },
                    grinderUpgrade = getVal("grinderupgrade", 8),
                    machine = getVal("machine", 9),
                    dose = getVal("dose", 10),
                    yieldMl = getVal("yieldml", 11),
                    time = getVal("time", 12),
                    grindSetting = getVal("grindsetting", 13),
                    waterTemp = getVal("watertemp", -1),
                    roast = getVal("roast", 14),
                    notes = if (hasNamedHeaders) getVal("brewnotes", -1).ifBlank { getVal("recipe_notes", 15) } else (cells.getOrNull(15) ?: ""),
                    recipeType = if (hasNamedHeaders) getVal("recipetype", -1).ifBlank { RECIPE_TYPE_ESPRESSO } else RECIPE_TYPE_ESPRESSO,
                    brewMethod = if (hasNamedHeaders) getVal("brewmethod", -1) else "",
                    targetWaterMl = if (hasNamedHeaders) getVal("targetwaterml", -1) else "",
                    pourStagesJson = if (hasNamedHeaders) getVal("pourstagesjson", -1) else "",
                    waterPpm = if (hasNamedHeaders) WaterPpmHelper.normalizeForStorage(getVal("waterppm", -1)) else ""
                )
                (cwr.recipes as MutableList).add(recipe)
            }
        }
        coffeesToInsert.addAll(groups.values)
    }

    private fun parseCSVLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(c)
                }
            } else {
                if (c == '"') {
                    inQuotes = true
                } else if (c == ',') {
                    result.add(cur.toString().trim())
                    cur = StringBuilder()
                } else {
                    cur.append(c)
                }
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }
}
