package com.example.data.ai

import com.example.data.equipment.EquipmentMemoryState
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.KnowledgeSourceType
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import java.util.Locale

object AppKnowledgeScanner {

    fun buildScannedEntries(
        userEmail: String,
        allCoffees: List<CoffeeWithRecipes>,
        roasters: List<RoasterEntity>,
        customRegions: List<CustomRegionEntity>,
        equipment: EquipmentMemoryState,
        stopwatch: BrewStopwatchState,
        learnedGrinders: Map<String, LearnedGrinderProfile>,
        nowMs: Long = System.currentTimeMillis()
    ): List<KnowledgeRoomEntryEntity> {
        val normEmail = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        if (normEmail.isBlank()) return emptyList()

        val entries = mutableListOf<KnowledgeRoomEntryEntity>()
        entries += AppKnowledgeSkillCatalog.buildSkillEntries(normEmail, nowMs)

        // 1. Saved Coffees & their Espresso/Brew Recipes (including pour stages + wait times)
        allCoffees.forEach { cwr ->
            val c = cwr.coffee
            val originText = c.displayOrigin.ifBlank { c.origin }
            val recipesText = if (cwr.recipes.isEmpty()) {
                "No recipes logged yet."
            } else {
                cwr.recipes.joinToString("\n") { r ->
                    val kind = if (r.isBrewRecipe()) "BREW(${r.brewMethod.ifBlank { "Filter" }})" else "ESPRESSO"
                    val baseParts = listOfNotNull(
                        kind,
                        r.grinder.takeIf { it.isNotBlank() }?.let { "Grinder: $it" },
                        r.machine.takeIf { it.isNotBlank() }?.let { "Brewer/Machine: $it" },
                        r.dose.takeIf { it.isNotBlank() }?.let { "Dose: ${it}g" },
                        r.targetWaterMl.takeIf { it.isNotBlank() }?.let { "TargetWater: ${it}ml" },
                        r.yieldMl.takeIf { it.isNotBlank() }?.let { "Yield: ${it}ml" },
                        r.time.takeIf { it.isNotBlank() }?.let { "Time: $it" },
                        r.grindSetting.takeIf { it.isNotBlank() }?.let { "Grind: $it" },
                        r.waterTemp.takeIf { it.isNotBlank() }?.let { "Temp: $it" },
                        r.waterPpm.takeIf { it.isNotBlank() }?.let { "WaterTDS: ${it}ppm" },
                        r.notes.takeIf { it.isNotBlank() }?.let { "Notes: $it" }
                    ).joinToString(" | ")
                    val stages = if (r.pourStagesJson.isNotBlank()) {
                        BrewRecipeCodec.decodePourStages(r.pourStagesJson)
                    } else emptyList()
                    val stageText = if (stages.isNotEmpty()) {
                        " | Pours: " + stages.joinToString(" -> ") { s ->
                            val snapPart = s.snaps?.let { ", ${it}sn" } ?: ""
                            val waitPart = if (s.waitSec > 0) ", wait ${s.waitSec}s" else ""
                            "${s.label} ${s.waterMl}ml/${s.timeSec}s$snapPart$waitPart"
                        }
                    } else ""
                    "• $baseParts$stageText"
                }
            }

            val body = buildString {
                appendLine("Coffee ID: ${c.id}")
                appendLine("Roaster: ${c.roaster.ifBlank { "Unknown" }} | Name: ${c.name}")
                val meta = listOfNotNull(
                    originText.takeIf { it.isNotBlank() }?.let { "Origin: $it" },
                    c.displayAltitude.takeIf { it.isNotBlank() }?.let { "Altitude: $it" },
                    c.farm.takeIf { it.isNotBlank() }?.let { "Farm: $it" },
                    c.process.takeIf { it.isNotBlank() }?.let { "Process: $it" },
                    c.variety.takeIf { it.isNotBlank() }?.let { "Variety: $it" },
                    c.roastLevel.takeIf { it.isNotBlank() }?.let { "Roast: $it" },
                    c.notes.takeIf { it.isNotBlank() }?.let { "Tasting Notes: $it" }
                )
                if (meta.isNotEmpty()) appendLine(meta.joinToString(" | "))
                appendLine("Recipes (${cwr.recipes.size}):")
                append(recipesText)
            }.trim()

            val tags = buildString {
                append("${c.roaster} ${c.name} $originText ${c.process} ${c.variety} ${c.roastLevel} ${c.notes} ")
                cwr.recipes.forEach { r ->
                    append("${r.recipeType} ${r.brewMethod} ${r.grinder} ${r.machine} ${r.grindSetting} ${r.waterPpm} ")
                }
            }.trim()

            entries += AppKnowledgeSkillCatalog.skillEntry(
                userEmail = normEmail,
                entryKey = "coffee:${c.id}",
                sourceType = KnowledgeSourceType.COFFEE_LOG,
                category = "My Coffees",
                title = "${c.roaster.ifBlank { "Roaster" }} — ${c.name}",
                tags = tags,
                content = body,
                updatedAt = nowMs
            )
        }

        // 2. Equipment, Roasters, Custom Regions & Learned Grinder Sensitivity
        val grinderSummaries = learnedGrinders.values.joinToString("\n") { p ->
            val slope = p.secondsPerGrindUnit?.let { String.format(Locale.US, "%.2fs per 1.0 unit", it) } ?: "calibrating"
            "• ${p.grinderName}: slope $slope (${p.sampleCount} shots, step ${p.grindStep})"
        }
        val equipmentContent = buildString {
            appendLine("Preferred Grinder: ${equipment.preferredGrinder.ifBlank { "Not set" }}")
            appendLine("Preferred Machine/Brewer: ${equipment.preferredMachine.ifBlank { "Not set" }}")
            if (equipment.rememberedGrinders.isNotEmpty()) {
                appendLine("Remembered Grinders: ${equipment.rememberedGrinders.joinToString(", ")}")
            }
            if (equipment.rememberedMachines.isNotEmpty()) {
                appendLine("Remembered Machines/Brewers: ${equipment.rememberedMachines.joinToString(", ")}")
            }
            if (roasters.isNotEmpty()) {
                appendLine("Saved Roasters (${roasters.size}): ${roasters.take(30).joinToString(", ") { it.name }}")
            }
            if (customRegions.isNotEmpty()) {
                appendLine("Custom Regions: ${customRegions.joinToString(", ") { "${it.countryCanonical} · ${it.regionCanonical}" }}")
            }
            if (grinderSummaries.isNotBlank()) {
                appendLine("Learned Grinder Profiles:")
                append(grinderSummaries)
            }
        }.trim()

        entries += AppKnowledgeSkillCatalog.skillEntry(
            userEmail = normEmail,
            entryKey = "equipment:profile",
            sourceType = KnowledgeSourceType.EQUIPMENT,
            category = "Equipment & Grinders",
            title = "Equipment, Roasters & Learned Grinder Calibration",
            tags = "equipment grinder machine roaster calibration slope learning custom region",
            content = equipmentContent,
            updatedAt = nowMs
        )

        // 3. Stopwatch Draft & Recent Brew / Shot Telemetry (strictly separated by active mode)
        entries += buildTimerKnowledgeEntry(
            userEmail = normEmail,
            stopwatch = stopwatch,
            nowMs = nowMs
        )

        // 4. Same-Grinder Espresso <-> Brew Cross-Calibration & Single-Recipe Suggestions
        val crossReport = GrindCrossReferenceAnalyzer.analyze(allCoffees)
        val crossTags = buildString {
            append("grind size espresso brew filter v60 snap suggest missing single recipe same grinder cross calibration ")
            crossReport.grinderStats.forEach { append("${it.grinderName} ") }
            crossReport.singleRecipeSuggestions.forEach { append("${it.coffeeLabel} ${it.origin} ${it.variety} ") }
        }.trim()
        entries += AppKnowledgeSkillCatalog.skillEntry(
            userEmail = normEmail,
            entryKey = "equipment:grinder_cross_calibration",
            sourceType = KnowledgeSourceType.EQUIPMENT,
            category = "Grinder Cross-Calibration",
            title = "Same-Grinder Espresso & Brew Grind Suggestions",
            tags = crossTags,
            content = crossReport.formatCompactSummary(maxSuggestions = 12),
            updatedAt = nowMs
        )

        return entries
    }

    fun buildTimerKnowledgeEntry(
        userEmail: String,
        stopwatch: BrewStopwatchState,
        nowMs: Long = System.currentTimeMillis()
    ): KnowledgeRoomEntryEntity {
        val normEmail = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        val isEspresso = stopwatch.brewType.isEspresso
        val tempText = stopwatch.waterTemp.trim().takeIf { it.isNotBlank() }?.let { "${it}°C" } ?: "unset"
        val ppmText = stopwatch.waterPpm.ifBlank { "unset" }

        val content = if (!isEspresso) {
            val brewTargetWater = stopwatch.targetWaterSumMl.takeIf { it > 0 }?.toString()
                ?: stopwatch.targetWaterGrams
            val recentBrews = (stopwatch.brewShots + stopwatch.brewHistory)
                .distinctBy { "${it.id}_${it.brewNumber}_${it.timestamp}" }
                .take(10)
            buildString {
                appendLine("Active Timer Mode: POUR-OVER / FILTER BREW (${stopwatch.brewType.displayName} — NOT Espresso)")
                appendLine(
                    "Brew Draft -> Dose: ${stopwatch.doseGrams}g | Target Water: ${brewTargetWater}ml | Brew Yield: ${stopwatch.brewActualYieldMl.ifBlank { "not measured yet" }} | Brew Grind: ${stopwatch.brewGrindSize.ifBlank { "unset" }} | Water Temp: $tempText | Water TDS: $ppmText ppm"
                )
                if (stopwatch.preparedPours.isNotEmpty()) {
                    val stagesDesc = stopwatch.preparedPours.joinToString(" -> ") { st ->
                        val snapPart = if (stopwatch.brewType.name == "SNAP" && st.snapCount > 0) " (${st.snapCount} snaps)" else ""
                        val w = if (st.waitSec > 0) " (wait ${st.waitSec}s)" else ""
                        "${st.label} ${st.targetWaterMl}ml$snapPart$w"
                    }
                    appendLine("Active Pour Plan (${stopwatch.preparedPours.size} pours): $stagesDesc")
                }
                appendLine("Recent Recorded Brews (${recentBrews.size}):")
                if (recentBrews.isEmpty()) {
                    append("None recorded yet.")
                } else {
                    append(recentBrews.joinToString("\n") { b ->
                        val sec = String.format(Locale.US, "%.0fs", b.totalMs / 1000.0)
                        val beanTag = b.coffeeName.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
                        val grindTag = b.grindSize.takeIf { it.isNotBlank() }?.let { ", grind $it" } ?: ""
                        val ppmTag = b.waterPpm.takeIf { it.isNotBlank() }?.let { ", ${it}ppm" } ?: ""
                        "• Brew #${b.brewNumber} (${b.brewMethod})$beanTag: ${b.doseGrams}g -> ${b.actualYieldMl.ifBlank { b.targetWaterMl }}ml in $sec (${b.pourCount} pours)$grindTag$ppmTag"
                    })
                }
            }.trim()
        } else {
            val shotLines = stopwatch.espressoShots.take(10).joinToString("\n") { s ->
                val sec = String.format(Locale.US, "%.1fs", s.totalMs / 1000.0)
                val pre = s.firstDripMs?.let { String.format(Locale.US, "%.1fs pre-infusion", it / 1000.0) } ?: "no pre-inf mark"
                val beanTag = s.coffeeName.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
                val ppmTag = s.waterPpm.takeIf { it.isNotBlank() }?.let { ", ${it}ppm" } ?: ""
                "• Shot #${s.shotNumber}$beanTag: ${s.doseGrams}g -> ${s.yieldGrams}g in $sec ($pre), grind ${s.grindSize.ifBlank { "-" }}$ppmTag"
            }
            val actualTag = stopwatch.espressoActualYieldGrams.trim().takeIf { it.isNotBlank() }?.let { " | Actual Yield: ${it}ml" }.orEmpty()
            buildString {
                appendLine("Active Timer Mode: ESPRESSO")
                appendLine(
                    "Espresso Draft -> Dose: ${stopwatch.doseGrams}g | Target Yield: ${stopwatch.espressoYieldGrams}ml$actualTag | Target Time: ${stopwatch.espressoTargetTimeSec}s | Espresso Grind: ${stopwatch.espressoGrindSize.ifBlank { "unset" }} | Water Temp: $tempText | Water TDS: $ppmText ppm"
                )
                appendLine("Recent Recorded Espresso Shots (${stopwatch.espressoShots.size}):")
                append(if (shotLines.isBlank()) "None recorded yet." else shotLines)
            }.trim()
        }

        return AppKnowledgeSkillCatalog.skillEntry(
            userEmail = normEmail,
            entryKey = "timer:recent_shots",
            sourceType = KnowledgeSourceType.TIMER_SHOT,
            category = if (isEspresso) "Espresso Timer" else "Brew Timer",
            title = if (isEspresso) "Stopwatch Draft & Recent Shot Telemetry" else "Stopwatch Draft & Recent Brew Telemetry",
            tags = if (isEspresso) {
                "timer stopwatch espresso shot pre-infusion yield dose grind temp time ppm"
            } else {
                "timer stopwatch brew pour filter v60 snap chemex kalita aeropress yield dose grind temp wait ppm"
            },
            content = content,
            updatedAt = nowMs
        )
    }
}

data class KnowledgeRetrievalResult(
    val selectedEntries: List<KnowledgeRoomEntryEntity>,
    val matchedSkillTitles: List<String>,
    val formattedKnowledgeContext: String
)

data class ParsedLearnedFact(
    val title: String,
    val content: String
)

data class ParsedAgentResponse(
    val visibleText: String,
    val learnedFacts: List<ParsedLearnedFact>
)

object KnowledgeRoomRetriever {

    private val LEARN_TAG_REGEX = Regex("""\[\[LEARN\s*:\s*([^|\]]+?)\s*\|\s*([^\]]+?)\s*\]\]""", RegexOption.IGNORE_CASE)

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "from", "that", "this", "what", "where", "when",
        "find", "show", "give", "how", "can", "you", "have", "coffee", "my", "in",
        "on", "to", "of", "is", "are", "me", "please", "app", "tell", "about", "what's"
    )

    private val GRIND_CROSS_KEYWORDS = setOf(
        "grind", "grinder", "espresso", "brew", "filter", "v60", "snap",
        "suggest", "suggestion", "missing", "single", "other", "same", "size", "calibrate"
    )

    private val BREW_GUIDE_BOOST_KEYWORDS = setOf(
        "difference", "differences", "method", "methods", "brew", "snap",
        "step", "guide", "pour", "v60", "chemex", "kalita", "aeropress"
    )

    private val APP_SETUP_PHRASES = listOf(
        "set up", "setup", "configure", "where do i find", "where i find",
        "where is", "where can i find", "how do i find", "in the app", "in app",
        "add grinder", "my grinder", "default grinder", "grinder wheel", "burr",
        "zero offset", "zero-point", "add machine", "default machine", "settings"
    )

    private val BREW_OR_DIAL_IN_OVERRIDE_WORDS = setOf(
        "v60", "chemex", "kalita", "aeropress", "snap", "pour", "bloom",
        "dial", "offset", "cross", "coarse", "coarser", "fine", "finer",
        "sour", "salty", "bitter", "dry", "astringent", "extract", "channel",
        "dose", "yield", "bloom", "click", "clicks", "recipe", "brew grind",
        "suggest", "suggestion", "ratio", "tds", "ppm"
    )

    fun isAppSetupOrNavigationQuery(userQuery: String): Boolean {
        val qLower = userQuery.trim().lowercase(Locale.US)
        if (qLower.isBlank()) return false
        val matchesAppSetup = APP_SETUP_PHRASES.any { qLower.contains(it) }
        if (!matchesAppSetup) return false
        val mentionsBrewOrDialIn = BREW_OR_DIAL_IN_OVERRIDE_WORDS.any { word ->
            if (word.contains(" ")) qLower.contains(word)
            else Regex("""\b${Regex.escape(word)}\b""").containsMatchIn(qLower)
        }
        return !mentionsBrewOrDialIn
    }

    fun retrieveForQuery(
        entries: List<KnowledgeRoomEntryEntity>,
        userQuery: String,
        focusedCoffeeId: String? = null,
        maxEntries: Int = 5
    ): KnowledgeRetrievalResult {
        if (entries.isEmpty()) {
            return KnowledgeRetrievalResult(
                selectedEntries = emptyList(),
                matchedSkillTitles = emptyList(),
                formattedKnowledgeContext = "KNOWLEDGE ROOM: Empty (tap Scan App to index app skills and coffees)."
            )
        }

        val isAppSetupQuery = isAppSetupOrNavigationQuery(userQuery)
        val queryTokens = userQuery.trim()
            .lowercase(Locale.US)
            .split(Regex("[^\\p{L}\\p{N}.]+"))
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .distinct()
        val wantsGrindCross = !isAppSetupQuery && queryTokens.any { it in GRIND_CROSS_KEYWORDS }
        val wantsBrewGuide = !isAppSetupQuery && queryTokens.any { it in BREW_GUIDE_BOOST_KEYWORDS }

        val focusedEntryKey = focusedCoffeeId?.takeIf { it.isNotBlank() }?.let { "coffee:$it" }

        val scored = entries.mapNotNull { entry ->
            var keywordHits = 0
            if (queryTokens.isNotEmpty()) {
                val titleLower = entry.title.lowercase(Locale.US)
                val tagsLower = entry.tags.lowercase(Locale.US)
                val contentLower = entry.content.lowercase(Locale.US)
                val categoryLower = entry.skillCategory.lowercase(Locale.US)

                queryTokens.forEach { tok ->
                    if (titleLower.contains(tok)) keywordHits += 30
                    if (tagsLower.contains(tok)) keywordHits += 20
                    if (categoryLower.contains(tok)) keywordHits += 15
                    if (contentLower.contains(tok)) keywordHits += 10
                }
            }

            val isFocused = focusedEntryKey != null && entry.entryKey == focusedEntryKey
            val isNavEntry = entry.entryKey == "skill:navigation_directory"
            val isCrossCalib = wantsGrindCross && entry.entryKey == "equipment:grinder_cross_calibration"
            val isRelevantGuide = wantsBrewGuide && (entry.sourceType == KnowledgeSourceType.BREW_GUIDE || entry.entryKey == "skill:lens_and_pour_wait")
            val isEssentialContext = entry.sourceType == KnowledgeSourceType.LEARNED_MEMORY ||
                (!isAppSetupQuery && entry.sourceType == KnowledgeSourceType.TIMER_SHOT) ||
                entry.entryKey == "equipment:profile"

            if (queryTokens.isNotEmpty() &&
                !isFocused &&
                !(isAppSetupQuery && isNavEntry) &&
                !isCrossCalib &&
                !isRelevantGuide &&
                !isEssentialContext &&
                keywordHits == 0
            ) {
                return@mapNotNull null
            }

            var score = keywordHits
            if (isFocused) score += 1000
            if (isAppSetupQuery && isNavEntry) score += 250
            if (isAppSetupQuery && entry.entryKey == "equipment:profile") score += 45
            if (isAppSetupQuery && entry.entryKey == "equipment:grinder_cross_calibration") score -= 100
            if (isCrossCalib) score += 120
            if (isRelevantGuide) score += 45
            when (entry.sourceType) {
                KnowledgeSourceType.LEARNED_MEMORY -> score += 25
                KnowledgeSourceType.EQUIPMENT -> score += 12
                KnowledgeSourceType.TIMER_SHOT -> score += if (isAppSetupQuery) -50 else 12
                KnowledgeSourceType.APP_SKILL -> score += 6
                KnowledgeSourceType.BREW_GUIDE -> score += 5
                KnowledgeSourceType.COFFEE_LOG -> score += 4
            }
            entry to score
        }
            .sortedWith(compareByDescending<Pair<KnowledgeRoomEntryEntity, Int>> { it.second }.thenByDescending { it.first.updatedAt })

        val chosen = scored.take(maxEntries).map { it.first }
        val skillTitles = chosen
            .filter { it.sourceType != KnowledgeSourceType.COFFEE_LOG }
            .map { it.title }
            .distinct()
            .take(4)

        val formatted = buildString {
            appendLine("USER KNOWLEDGE ROOM (${entries.size} total indexed entries, showing top ${chosen.size}):")
            chosen.forEach { e ->
                appendLine("### [${e.sourceType} · ${e.skillCategory}] ${e.title}")
                appendLine(e.content)
                appendLine()
            }
        }.trim()

        return KnowledgeRetrievalResult(
            selectedEntries = chosen,
            matchedSkillTitles = skillTitles,
            formattedKnowledgeContext = formatted
        )
    }

    fun parseAgentLearningTags(rawReply: String): ParsedAgentResponse {
        val learned = mutableListOf<ParsedLearnedFact>()
        LEARN_TAG_REGEX.findAll(rawReply).forEach { match ->
            val title = match.groupValues.getOrNull(1)?.trim().orEmpty().take(80)
            val insight = match.groupValues.getOrNull(2)?.trim().orEmpty().take(400)
            if (title.isNotBlank() && insight.isNotBlank()) {
                learned += ParsedLearnedFact(title = title, content = insight)
            }
        }
        val cleanVisible = LEARN_TAG_REGEX.replace(rawReply, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return ParsedAgentResponse(
            visibleText = cleanVisible.ifBlank { rawReply.trim() },
            learnedFacts = learned
        )
    }
}
