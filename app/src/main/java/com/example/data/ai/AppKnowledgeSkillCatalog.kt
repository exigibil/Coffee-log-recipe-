package com.example.data.ai

import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.KnowledgeSourceType
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.dialogs.buildDefaultBrewGuides
import com.example.util.WaterPpmGuide
import java.util.Locale

object AppKnowledgeSkillCatalog {

    fun buildSkillEntries(userEmail: String, timestampMs: Long): List<KnowledgeRoomEntryEntity> {
        val entries = mutableListOf<KnowledgeRoomEntryEntity>()

        entries += skillEntry(
            userEmail = userEmail,
            entryKey = "skill:navigation_directory",
            sourceType = KnowledgeSourceType.APP_SKILL,
            category = "App Navigation",
            title = "Coffee Log App Navigation & Screens",
            tags = "navigation menu top bar info settings timer lens scan analysis export community setup set up configure add edit change default grinder machine brewer wheel burr zero offset dial compass guide taste where find screen",
            updatedAt = timestampMs,
            content = """
                Where to find features & how to set things up in Coffee Log:
                - How to set up a Grinder (or Machine/Brewer) in the app:
                  1) On Home, tap the 'Settings' pill (top-right corner with the sync dot).
                  2) Tap 'My Grinder & Machine'.
                  3) Type your grinder name in 'Default Grinder' (e.g., Mignon Specialita) or tap a saved grinder chip (tap × to remove an old one).
                  4) Optional: tap the wrench/build icon inside the 'Default Grinder' field to open 'Configure Grinder Wheel' (set grind step, dial wheel range/lines, min/max, burr type/upgrade, zero-point offset, and finer/coarser direction).
                  5) Set 'Default Machine / Brewer' in the same dialog, then tap 'Save'.
                  Note: Your saved grinder pre-fills the Timer and Lens Scan forms and appears as a 1-tap chip on recipes.
                - Home Header: Tap the Gemini Knowledge Agent icon (sparkle cup) for Agent Chat, Q&A presets, Knowledge Room, and conversation history (last 10 interactions). Tap the 'Settings' pill for Google account, Firebase Cloud vs Local storage, My Grinder & Machine, Temperature Unit (°C/°F), Dark/Light theme, and Data Cleanup.
                - Community Recipes: Tap 'Community' next to the Home search bar to browse, inspect, star, and save shared recipes.
                - Add & Scan Coffees/Recipes: Tap 'Add' in the Home action bar or the bottom-right 'Lens Scan' button to scan front/back bag photos with Gemini Vision or offline ML Kit OCR + custom Bag Label Trainer, and save Espresso or Brew recipes directly to new or existing coffees.
                - Brew Timer / Stopwatch: Tap 'Timer' in the Home action bar for Espresso (first-drip pre-infusion mark, shot history, Grinder Learning, KPI card) and Filter/Pour-Over tabs (V60, Snap, Chemex, Kalita Wave, AeroPress, BREW) with per-pour target ml, snaps, and wait-time countdown between pours.
                - Info Menu (tap 'Info' in the Home action bar):
                  1) Brew Analysis & PNG Chart Export (Time × Yield, TDS × Yield, Time × TDS scatter plots, recipe picker & PNG share/save).
                  2) Coffee Guide (Taste Compass for diagnosing Espresso & Brew taste + step-by-step Espresso, V60, SNAP Oddly Specific, AeroPress, Cold Brew, French Press guides with 'Use this recipe').
                  3) Coffee Knowledge Encyclopedia (Origins Atlas, Botanical Varieties, Processing Methods).
                  4) Variety Lineage Tree (interactive botanical family tree).
            """.trimIndent()
        )

        entries += skillEntry(
            userEmail = userEmail,
            entryKey = "skill:espresso_compass",
            sourceType = KnowledgeSourceType.APP_SKILL,
            category = "Espresso Dial-In",
            title = "Espresso Taste Compass & Grinder Learning Skill",
            tags = "espresso compass sour salty bitter dry dialing grind finer coarser yield dose ratio wdt pre-infusion",
            updatedAt = timestampMs,
            content = """
                Barista Hustle Espresso Compass Rules in Coffee Guide:
                - Lock Dose First: Keep dry dose steady (e.g., 18.0g) while dialing in.
                - Sweet Spot (Balanced & Sweet): Rich, complex, transparent finish, even puck extraction.
                - Under-extracted (Sour / Salty / Thin / Fast <25s): Improve extraction or extract more -> grind finer, improve puck prep (WDT), or increase yield.
                - Over-extracted (Bitter / Dry / Astringent / Slow >32s): Extract less -> grind coarser, decrease yield, or fix channeling.
                - Yield rule: When adjusting yield, keep dose fixed; only change grind if shot time moves too far off target.
                - Timer Grinder Learning: Coffee Log tracks `secondsPerGrindUnit` per grinder across shots in the same coffee+grinder session to suggest exact next grind numbers.
            """.trimIndent()
        )

        entries += skillEntry(
            userEmail = userEmail,
            entryKey = "skill:water_ppm_tds",
            sourceType = KnowledgeSourceType.APP_SKILL,
            category = "Water & TDS",
            title = "Water PPM / TDS Targets & Diagnostics",
            tags = "water ppm tds hardness soft hard sca espresso filter brew scale chalky flat",
            updatedAt = timestampMs,
            content = """
                Coffee Log Water TDS (ppm / mg/L) Guide:
                - Espresso ideal target: ${WaterPpmGuide.ESPRESSO_TARGET_MIN.toInt()}–${WaterPpmGuide.ESPRESSO_TARGET_MAX.toInt()} ppm (SCA window ${WaterPpmGuide.SCA_WINDOW_MIN.toInt()}–${WaterPpmGuide.SCA_WINDOW_MAX.toInt()} ppm, ~${WaterPpmGuide.SCA_TARGET.toInt()} ppm target).
                - Filter / Pour-Over ideal target: ${WaterPpmGuide.BREW_TARGET_MIN.toInt()}–${WaterPpmGuide.BREW_TARGET_MAX.toInt()} ppm (${WaterPpmGuide.BREW_ACCEPTABLE_MIN.toInt()}–${WaterPpmGuide.BREW_ACCEPTABLE_MAX.toInt()} ppm acceptable).
                - Below ${WaterPpmGuide.SOFT_THRESHOLD.toInt()} ppm (Soft): ${WaterPpmGuide.SOFT_MESSAGE}.
                - Above ${WaterPpmGuide.HARD_THRESHOLD.toInt()} ppm (Hard): ${WaterPpmGuide.HARD_MESSAGE}.
                - Note: ${WaterPpmGuide.INFO_TEXT}
            """.trimIndent()
        )

        entries += skillEntry(
            userEmail = userEmail,
            entryKey = "skill:lens_and_pour_wait",
            sourceType = KnowledgeSourceType.APP_SKILL,
            category = "Timer & Lens",
            title = "Lens Bag Scanner & Pour-Over Wait Stages",
            tags = "lens ocr gemini vision ml kit trainer pour stages wait time snap bloom v60",
            updatedAt = timestampMs,
            content = """
                Lens Scanner & Pour Stage Mechanics:
                - Lens Scan supports Front + Back bag photos, Gemini Vision structured extraction, offline ML Kit fallback, and user-taught Bag Label rules.
                - Filter Pour-Over Timer & Brew Recipes support multi-stage pours (Bloom + Pour 2..5) with water (ml), pour time (s), Snap counts (for Oddly Specific SNAP), and Wait Time (s) between pours.
                - When tapping Next Pour during an active stage that has a Wait Time > 0, the timer counts the wait pause before continuing to the next pour stage.
                - Active brewer field defaults to the selected brew tab (V60, Snap, Chemex, Kalita Wave, AeroPress, BREW) and can save custom brewer setups.
            """.trimIndent()
        )

        // Built-in Brew Guides from CoffeeKnowledgeBrewGuides
        buildDefaultBrewGuides().forEach { guide ->
            val slug = guide.method.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
            val stageSummary = guide.preset?.stages?.joinToString(" -> ") { st ->
                val snapTxt = st.snaps?.let { " ($it snaps)" } ?: ""
                "${st.label}: ${st.waterMl}ml / ${st.timeSec}s$snapTxt"
            }
            val body = buildString {
                appendLine("${guide.method} (${guide.badge})")
                if (guide.intro.isNotBlank()) appendLine(guide.intro)
                appendLine("Ratio: ${guide.ratio} | Dose: ${guide.dose} | Water: ${guide.water} | Time: ${guide.time} | Temp: ${guide.temp} | Grind: ${guide.grindSize} | Target: ${guide.targetYield}")
                if (!stageSummary.isNullOrBlank()) appendLine("Preset stages: $stageSummary")
                if (guide.goldenRules.isNotEmpty()) {
                    appendLine("Golden rules: ${guide.goldenRules.joinToString(" ; ")}")
                }
                appendLine("Pro tip: ${guide.proTips}")
            }.trim()

            entries += skillEntry(
                userEmail = userEmail,
                entryKey = "guide:$slug",
                sourceType = KnowledgeSourceType.BREW_GUIDE,
                category = "Brew Guides",
                title = "${guide.method} Brew Guide",
                tags = "${guide.method} ${guide.badge} brew recipe ratio dose pour wait snap",
                updatedAt = timestampMs,
                content = body
            )
        }

        // Origins & Varieties Atlas Skill
        val countriesOverview = CoffeeCountries.COUNTRIES.take(25).joinToString("; ") { c ->
            val regs = c.regions.take(6).joinToString(", ") { it.canonicalName }
            "${c.canonicalName} ($regs)"
        }
        val varietyOverview = CoffeeVarietyManager.STANDARD_VARIETIES.joinToString(", ")
        entries += skillEntry(
            userEmail = userEmail,
            entryKey = "skill:origins_varieties_processing",
            sourceType = KnowledgeSourceType.APP_SKILL,
            category = "Origins & Varieties",
            title = "Coffee Origins Atlas, Varieties & Processing Encyclopedia",
            tags = "origin country region ethiopia kenya colombia brazil panama variety bourbon typica geisha sl28 washed natural honey anaerobic",
            updatedAt = timestampMs,
            content = """
                Built-in Coffee Encyclopedia Coverage:
                - Tracked Origin Countries & Famous Regions: $countriesOverview
                - Standard Botanical Varieties (${CoffeeVarietyManager.STANDARD_VARIETIES.size}): $varietyOverview
                - Processing Methods: Washed (clean citric/floral clarity), Natural (berry/jammy sweetness, heavy body), Honey/Pulped Natural (White/Yellow/Red/Black honey bridge), Wet-Hulled/Giling Basah (earthy/cedar/dark cocoa), Anaerobic & Carbonic Maceration (exotic fruit esters; brew slightly cooler to avoid over-extraction).
            """.trimIndent()
        )

        return entries
    }

    internal fun skillEntry(
        userEmail: String,
        entryKey: String,
        sourceType: String,
        category: String,
        title: String,
        tags: String,
        content: String,
        updatedAt: Long
    ): KnowledgeRoomEntryEntity {
        val normEmail = normalizeEmail(userEmail)
        return KnowledgeRoomEntryEntity(
            id = "$normEmail::$entryKey",
            userEmail = normEmail,
            entryKey = entryKey,
            sourceType = sourceType,
            skillCategory = category,
            title = title,
            content = content,
            tags = tags,
            updatedAt = updatedAt
        )
    }

    fun normalizeEmail(raw: String?): String =
        raw.orEmpty().trim().lowercase(Locale.US)
}
