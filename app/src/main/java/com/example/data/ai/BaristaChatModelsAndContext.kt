package com.example.data.ai

import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import java.util.Locale
import java.util.UUID

enum class BaristaChatRole {
    USER,
    MODEL
}

data class BaristaGroundingSource(
    val title: String,
    val uri: String
)

data class BaristaChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: BaristaChatRole,
    val text: String,
    val focusCoffeeLabel: String? = null,
    val hasAttachedPhoto: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    val matchedSkillTitles: List<String> = emptyList(),
    val learnedNoteTitle: String? = null,
    val groundingSources: List<BaristaGroundingSource> = emptyList(),
    val modelUsed: String? = null
)

sealed interface BaristaChatUiState {
    data object Idle : BaristaChatUiState
    data object Loading : BaristaChatUiState
    data class Streaming(val partialText: String) : BaristaChatUiState
    data class Error(val message: String) : BaristaChatUiState
}

data class GeminiAgentReplyResult(
    val visibleText: String,
    val learnedFacts: List<ParsedLearnedFact>,
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int,
    val groundingSources: List<BaristaGroundingSource> = emptyList(),
    val modelUsed: String = BaristaChatService.MODEL_NAME
)

object BaristaChatContextBuilder {

    fun buildContextSummary(
        allCoffees: List<CoffeeWithRecipes>,
        focusedCoffeeId: String?,
        equipment: EquipmentMemoryState,
        stopwatch: BrewStopwatchState,
        userQuery: String = "",
        knowledgeRoomContext: String? = null
    ): String {
        val sb = StringBuilder()

        if (!knowledgeRoomContext.isNullOrBlank()) {
            sb.appendLine(knowledgeRoomContext)
            sb.appendLine()
        }

        val grinder = equipment.preferredGrinder.ifBlank { "Not set" }
        val machine = equipment.preferredMachine.ifBlank { "Not set" }
        sb.appendLine("USER EQUIPMENT:")
        sb.appendLine("- Preferred Grinder: $grinder")
        sb.appendLine("- Preferred Espresso Machine / Brewer: $machine")

        val isAppSetupQuery = KnowledgeRoomRetriever.isAppSetupOrNavigationQuery(userQuery)
        if (isAppSetupQuery) {
            sb.appendLine("\nQUERY INTENT: App Setup / Navigation How-To (answer strictly with step-by-step screen & button instructions from 'Coffee Log App Navigation & Screens'; do NOT talk about V60/pour-over recipes, timer drafts, or cross-reference grind offsets unless asked).")
        } else {
        val isEspressoMode = stopwatch.brewType.isEspresso
        sb.appendLine(
            if (isEspressoMode) "\nACTIVE ESPRESSO TIMER DRAFT:"
            else "\nACTIVE BREW TIMER DRAFT (${stopwatch.brewType.displayName} — POUR-OVER / FILTER, NOT ESPRESSO):"
        )
        val waterPpm = stopwatch.waterPpm.ifBlank { "Not measured" }
        sb.appendLine("- Current Stopwatch Water TDS: $waterPpm ppm")
        val tempTag = stopwatch.waterTemp.trim().takeIf { it.isNotBlank() }?.let { ", temp ${it}°C" }.orEmpty()
        if (isEspressoMode) {
            val draftYield = stopwatch.espressoActualYieldGrams.ifBlank { stopwatch.espressoYieldGrams }
            sb.appendLine(
                "- Current Espresso Draft: ${stopwatch.doseGrams}g dose -> ${draftYield}ml espresso target, target ${stopwatch.espressoTargetTimeSec}s, grind ${stopwatch.espressoGrindSize.ifBlank { "unset" }}$tempTag"
            )
        } else {
            val brewTargetWater = stopwatch.targetWaterSumMl.takeIf { it > 0 }?.toString()
                ?: stopwatch.targetWaterGrams
            val actualYieldTag = stopwatch.brewActualYieldMl.trim().takeIf { it.isNotBlank() }
                ?.let { ", yield ${it}ml" }.orEmpty()
            sb.appendLine(
                "- Current Brew Draft (${stopwatch.brewType.displayName}): ${stopwatch.doseGrams}g dose -> ${brewTargetWater}ml target water$actualYieldTag, grind ${stopwatch.brewGrindSize.ifBlank { "unset" }}$tempTag"
            )
            if (stopwatch.preparedPours.isNotEmpty()) {
                val stagesDesc = stopwatch.preparedPours.joinToString(" -> ") { st ->
                    val snap = if (stopwatch.brewType.name == "SNAP" && st.snapCount > 0) " (${st.snapCount} snaps)" else ""
                    val wait = if (st.waitSec > 0) " (wait ${st.waitSec}s)" else ""
                    "${st.label} ${st.targetWaterMl}ml$snap$wait"
                }
                sb.appendLine("- Active Pour Plan: $stagesDesc")
            }
        }

        val recentBrewRuns = (stopwatch.brewShots + stopwatch.brewHistory)
            .distinctBy { "${it.id}_${it.brewNumber}_${it.timestamp}" }
            .take(3)
        if (!isEspressoMode) {
            if (recentBrewRuns.isEmpty()) {
                sb.appendLine("- Recorded Brew History: None yet")
            } else {
                sb.appendLine("- Recent Brew History (${recentBrewRuns.size}):")
                recentBrewRuns.forEach { b ->
                    val sec = String.format(Locale.US, "%.0fs", b.totalMs / 1000.0)
                    val beanTag = b.coffeeName.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
                    val grindTag = b.grindSize.takeIf { it.isNotBlank() }?.let { ", grind $it" } ?: ""
                    sb.appendLine("  * Brew #${b.brewNumber} (${b.brewMethod})$beanTag: ${b.doseGrams}g -> ${b.actualYieldMl.ifBlank { b.targetWaterMl }}ml in $sec (${b.pourCount} pours)$grindTag")
                }
            }
        }

        val recentShots = stopwatch.espressoShots.take(3)
        if (recentShots.isEmpty()) {
            if (isEspressoMode) {
                sb.appendLine("- Recorded Shot History: None yet")
            }
        } else {
            val prefix = if (isEspressoMode) "- Recent Espresso Shots:" else "- Separate Espresso Shot History (not active Brew draft):"
            sb.appendLine(prefix)
            recentShots.forEach { shot ->
                val sec = String.format(Locale.US, "%.1fs", shot.totalMs / 1000.0)
                val preInf = shot.firstDripMs?.let { String.format(Locale.US, "%.1fs pre-infusion", it / 1000.0) } ?: "no pre-infusion mark"
                val ppmTag = shot.waterPpm.takeIf { it.isNotBlank() }?.let { ", ${it}ppm" } ?: ""
                sb.appendLine(
                    "  * Shot #${shot.shotNumber}: ${shot.doseGrams}g -> ${shot.yieldGrams}g in $sec ($preInf), grind ${shot.grindSize.ifBlank { "-" }}$ppmTag"
                )
            }
        }
        if (isEspressoMode && recentBrewRuns.isNotEmpty()) {
            sb.appendLine("- Separate Filter Brew History (${recentBrewRuns.size}):")
            recentBrewRuns.forEach { b ->
                val sec = String.format(Locale.US, "%.0fs", b.totalMs / 1000.0)
                val beanTag = b.coffeeName.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
                sb.appendLine("  * Brew #${b.brewNumber} (${b.brewMethod})$beanTag: ${b.doseGrams}g -> ${b.actualYieldMl.ifBlank { b.targetWaterMl }}ml in $sec (${b.pourCount} pours)")
            }
        }

        }

        val qLower = userQuery.trim().lowercase(Locale.US)
        val wantsGrindCross = !isAppSetupQuery && (qLower.isBlank() || GRIND_CONTEXT_KEYWORDS.any { qLower.contains(it) })
        val wantsLibraryOverview = LIBRARY_OVERVIEW_KEYWORDS.any { qLower.contains(it) }

        if (wantsGrindCross) {
            val crossReport = GrindCrossReferenceAnalyzer.analyze(allCoffees)
            if (crossReport.grinderStats.isNotEmpty()) {
                sb.appendLine("\n[SAME-GRINDER ESPRESSO <-> BREW CROSS-REFERENCE]")
                sb.appendLine(crossReport.formatCompactSummary(maxSuggestions = 8))
            }
        }

        val focusedCoffee = focusedCoffeeId?.let { id ->
            allCoffees.firstOrNull { it.coffee.id == id }
        }
        if (focusedCoffee != null) {
            sb.appendLine("\nFOCUSED COFFEE SELECTED BY USER:")
            appendCoffeeDetail(sb, focusedCoffee, maxRecipes = 4)
        }

        val matchedCoffees = searchMatchingCoffees(allCoffees, userQuery)
            .filter { focusedCoffee == null || it.coffee.id != focusedCoffee.coffee.id }
            .take(6)
        if (matchedCoffees.isNotEmpty()) {
            sb.appendLine("\nQUERY-MATCHED COFFEES & RECIPES FROM LIBRARY (${matchedCoffees.size} match(es)):")
            matchedCoffees.forEach { cwr ->
                appendCoffeeDetail(sb, cwr, maxRecipes = 4)
            }
        }

        if (allCoffees.isNotEmpty() && wantsLibraryOverview) {
            appendVarietyDatabaseSummary(sb, allCoffees)
            val matchedIds = matchedCoffees.map { it.coffee.id }.toSet()
            val otherCoffees = allCoffees.filter { cwr ->
                (focusedCoffee == null || cwr.coffee.id != focusedCoffee.coffee.id) &&
                    cwr.coffee.id !in matchedIds
            }
            if (otherCoffees.isNotEmpty()) {
                val preview = otherCoffees.take(25)
                sb.appendLine("\nUSER COFFEE LOG LIBRARY (${allCoffees.size} total coffees, ${preview.size} summarized):")
                preview.forEach { cwr ->
                    appendCompactCoffeeLine(sb, cwr)
                }
            }
        } else if (allCoffees.isEmpty()) {
            sb.appendLine("\nUSER COFFEE LOG LIBRARY: Empty (no saved coffees yet)")
        } else if (focusedCoffee == null && matchedCoffees.isEmpty()) {
            sb.appendLine("\nUSER COFFEE LOG LIBRARY: ${allCoffees.size} coffee(s) saved locally (none matched query directly).")
        } else {
            sb.appendLine("\nUSER COFFEE LOG LIBRARY: ${allCoffees.size} total saved locally (only matched/focused beans included to save tokens).")
        }

        return sb.toString().trim()
    }

    private val GRIND_CONTEXT_KEYWORDS = listOf(
        "grind", "grinder", "dial", "calibrat", "cross",
        "coarse", "fine", "click", "channel", "extract", "sour", "bitter"
    )

    private val LIBRARY_OVERVIEW_KEYWORDS = listOf(
        "variety", "varieties", "database", "library", "all coffee", "all beans",
        "every coffee", "list ", "compare", "overview", "collection", "best coffee",
        "which coffee", "what coffee", "recommend", "roaster", "origin"
    )

    internal fun searchMatchingCoffees(
        allCoffees: List<CoffeeWithRecipes>,
        userQuery: String
    ): List<CoffeeWithRecipes> {
        val tokens = userQuery.trim()
            .lowercase(Locale.US)
            .split(Regex("[^\\p{L}\\p{N}.]+"))
            .filter { it.length >= 2 && it !in SEARCH_STOP_WORDS }
            .distinct()
        if (tokens.isEmpty()) return emptyList()

        return allCoffees.mapNotNull { cwr ->
            val c = cwr.coffee
            val recipeText = cwr.recipes.joinToString(" ") { r ->
                "${r.recipeType} ${r.brewMethod} ${r.grinder} ${r.machine} ${r.dose} ${r.yieldMl} ${r.time} ${r.grindSetting} ${r.waterTemp} ${r.waterPpm} ${r.notes}"
            }
            val haystack = "${c.roaster} ${c.name} ${c.origin} ${c.displayOrigin} ${c.process} ${c.variety} ${c.roastLevel} ${c.notes} $recipeText"
                .lowercase(Locale.US)
            val hits = tokens.count { haystack.contains(it) }
            if (hits > 0) cwr to hits else null
        }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    private val SEARCH_STOP_WORDS = setOf(
        "the", "and", "for", "with", "from", "that", "this", "what", "where", "find",
        "show", "give", "how", "can", "you", "have", "coffee", "recipe", "recipes",
        "my", "in", "on", "to", "of", "is", "are", "me", "please", "app"
    )

    private fun appendVarietyDatabaseSummary(sb: StringBuilder, allCoffees: List<CoffeeWithRecipes>) {
        val grouped = linkedMapOf<String, MutableList<CoffeeWithRecipes>>()
        allCoffees.forEach { cwr ->
            val rawVar = cwr.coffee.variety.trim().ifBlank { "Unspecified Variety" }
            grouped.getOrPut(rawVar) { mutableListOf() }.add(cwr)
        }
        sb.appendLine("\nFULL DATABASE BY VARIETY (${grouped.size} distinct variety entries across ${allCoffees.size} coffees):")
        grouped.entries
            .sortedByDescending { it.value.size }
            .forEach { (variety, list) ->
                val beanBriefs = list.joinToString("; ") { cwr ->
                    val c = cwr.coffee
                    val origin = c.displayOrigin.ifBlank { c.origin }.trim()
                    val details = listOfNotNull(
                        origin.takeIf { it.isNotBlank() },
                        c.process.trim().takeIf { it.isNotBlank() },
                        c.roastLevel.trim().takeIf { it.isNotBlank() },
                        c.notes.trim().takeIf { it.isNotBlank() }?.let { "notes='$it'" },
                        if (cwr.recipes.isNotEmpty()) "${cwr.recipes.size}rec" else null
                    ).joinToString(",")
                    val title = listOf(c.roaster, c.name).filter { it.isNotBlank() }.joinToString("—")
                    "$title($details)"
                }
                sb.appendLine("• $variety (${list.size}): $beanBriefs")
            }
    }

    private fun appendCompactCoffeeLine(sb: StringBuilder, cwr: CoffeeWithRecipes) {
        val c = cwr.coffee
        val origin = c.displayOrigin.ifBlank { c.origin }
        val beanMeta = listOfNotNull(
            origin.takeIf { it.isNotBlank() },
            c.variety.takeIf { it.isNotBlank() },
            c.process.takeIf { it.isNotBlank() },
            c.roastLevel.takeIf { it.isNotBlank() }
        ).joinToString("·")
        val recSummary = cwr.recipes.take(3).joinToString("; ") { r ->
            val typeTag = if (r.brewMethod.isNotBlank()) r.brewMethod else r.recipeType
            val gTag = listOfNotNull(
                r.grinder.takeIf { it.isNotBlank() },
                r.grindSetting.takeIf { it.isNotBlank() }?.let { "grind=$it" },
                r.dose.takeIf { it.isNotBlank() }?.let { "${it}g" }
            ).joinToString(" ")
            "$typeTag($gTag)"
        }.ifBlank { "no recipes" }
        sb.appendLine("- ${c.roaster.ifBlank { "Roaster" }} — ${c.name} [$beanMeta] | $recSummary")
    }

    private fun appendCoffeeDetail(sb: StringBuilder, cwr: CoffeeWithRecipes, maxRecipes: Int) {
        val c = cwr.coffee
        val origin = c.displayOrigin.ifBlank { c.origin }
        val meta = listOfNotNull(
            origin.takeIf { it.isNotBlank() },
            c.displayAltitude.takeIf { it.isNotBlank() }?.let { "Alt $it" },
            c.process.takeIf { it.isNotBlank() },
            c.variety.takeIf { it.isNotBlank() },
            c.roastLevel.takeIf { it.isNotBlank() }?.let { "Roast $it" },
            c.notes.takeIf { it.isNotBlank() }?.let { "Notes: $it" }
        ).joinToString(" | ")
        sb.appendLine("- ${c.roaster.ifBlank { "Roaster" }} — ${c.name} [$meta]")
        cwr.recipes.take(maxRecipes).forEach { r ->
            val parts = listOfNotNull(
                r.recipeType,
                r.brewMethod.takeIf { it.isNotBlank() },
                r.grinder.takeIf { it.isNotBlank() }?.let { "Grinder $it" },
                r.machine.takeIf { it.isNotBlank() }?.let { "Machine $it" },
                r.dose.takeIf { it.isNotBlank() }?.let { "Dose ${it}g" },
                r.yieldMl.takeIf { it.isNotBlank() }?.let { "Yield ${it}ml" },
                r.time.takeIf { it.isNotBlank() }?.let { "Time $it" },
                r.grindSetting.takeIf { it.isNotBlank() }?.let { "Grind $it" },
                r.waterTemp.takeIf { it.isNotBlank() }?.let { "Temp $it" },
                r.waterPpm.takeIf { it.isNotBlank() }?.let { "TDS ${it}ppm" },
                r.notes.takeIf { it.isNotBlank() }?.let { "Recipe note: $it" }
            ).joinToString(", ")
            sb.appendLine("    Recipe: $parts")
        }
    }
}
