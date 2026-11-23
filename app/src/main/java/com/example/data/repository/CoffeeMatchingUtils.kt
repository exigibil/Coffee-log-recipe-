package com.example.data.repository

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

private val DIACRITICS_REGEX = Regex("\\p{Mn}+")
private val MULTI_SPACE_REGEX = Regex("\\s+")

private val ESPRESSO_AUTO_SHOT_NOTE_REGEX = Regex(
    """^Shot \d+s(?: · First drip \d+\.\ds)?(?: @ grind [^\n]+?)?(?: \((?:KPI Target Met — Dialed In|(?:Too Fast|Too Slow) \([+-]\d+\.\ds\) · Grind (?:Finer|Coarser)|Adjust Yield Cutoff)\))?$"""
)

private val POUR_OVER_AUTO_SHOT_NOTE_REGEX = Regex(
    """^(?:V60|Snap|Chemex|Kalita Wave|AeroPress|French Press|BREW|Moka Pot) \[\d+s · \d+ml](?:: [^\n]+)?$"""
)

object CoffeeMatchingUtils {

    fun normalizeMatchToken(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
        val stripped = decomposed.replace(DIACRITICS_REGEX, "")
        return stripped.replace(MULTI_SPACE_REGEX, " ").trim().lowercase(Locale.ROOT)
    }

    fun normalizeRoasterToken(raw: String): String {
        val norm = normalizeMatchToken(raw)
        return if (norm == "unlabeled") "" else norm
    }

    fun effectiveOrigin(coffee: CoffeeEntity): String {
        val raw = coffee.origin.ifBlank {
            listOf(coffee.originCountry, coffee.originZone)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
        }
        return raw.replace(Regex("""\bColumbia\b""", RegexOption.IGNORE_CASE), "Colombia")
    }

    /**
     * Same-coffee rule:
     * - Compare roaster + coffee name after trimming, collapsing spaces, lowercasing, and removing accents.
     * - If either roaster is empty (or "Unlabeled"), match by name + origin.
     * - A different non-empty roaster with the same coffee name is ALWAYS a different coffee.
     */
    fun isSameCoffee(
        roasterA: String,
        nameA: String,
        originA: String,
        roasterB: String,
        nameB: String,
        originB: String,
        countryA: String = "",
        zoneA: String = "",
        countryB: String = "",
        zoneB: String = ""
    ): Boolean {
        val nNameA = normalizeMatchToken(nameA)
        val nNameB = normalizeMatchToken(nameB)
        if (nNameA.isBlank() || nNameA != nNameB) return false

        val nRoasterA = normalizeRoasterToken(roasterA)
        val nRoasterB = normalizeRoasterToken(roasterB)

        if (nRoasterA.isNotEmpty() && nRoasterB.isNotEmpty()) {
            return nRoasterA == nRoasterB
        }

        val nOriginA = normalizeMatchToken(originA)
        val nOriginB = normalizeMatchToken(originB)
        if (nOriginA == nOriginB) return true

        val nCountryA = normalizeMatchToken(countryA.ifBlank { originA })
        val nCountryB = normalizeMatchToken(countryB.ifBlank { originB })
        val nZoneA = normalizeMatchToken(zoneA)
        val nZoneB = normalizeMatchToken(zoneB)
        return nCountryA.isNotEmpty() &&
            nCountryA == nCountryB &&
            (nZoneA.isEmpty() || nZoneB.isEmpty())
    }

    fun isSameCoffee(a: CoffeeEntity, b: CoffeeEntity): Boolean {
        return isSameCoffee(
            roasterA = a.roaster,
            nameA = a.name,
            originA = effectiveOrigin(a),
            roasterB = b.roaster,
            nameB = b.name,
            originB = effectiveOrigin(b),
            countryA = a.originCountry,
            zoneA = a.region,
            countryB = b.originCountry,
            zoneB = b.region
        )
    }

    /**
     * Produces a canonical deduplication key when matching coffee identity across imports/sync.
     * Uses normalized roaster + normalized name; falls back to name + origin when roaster is empty.
     */
    fun buildCoffeeMatchKey(roaster: String, origin: String, name: String): String {
        val nName = normalizeMatchToken(name)
        val nRoaster = normalizeRoasterToken(roaster)
        val nOrigin = normalizeMatchToken(origin)
        return if (nRoaster.isNotEmpty()) {
            "R||$nRoaster|||$nName"
        } else {
            "O||$nOrigin|||$nName"
        }
    }

    /**
     * Normalizes numeric measurements (e.g. "18.0" == "18", "28s" == "28", "40g" == "40")
     * while preserving non-numeric strings as case-insensitive normalized tokens.
     */
    fun normalizeParamValue(raw: String, unitSuffixes: List<String> = emptyList()): String {
        var cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return ""
        for (suffix in unitSuffixes) {
            if (cleaned.endsWith(suffix, ignoreCase = true)) {
                val without = cleaned.dropLast(suffix.length).trim()
                if (without.toDoubleOrNull() != null) {
                    cleaned = without
                    break
                }
            }
        }
        val num = cleaned.toDoubleOrNull()
        return if (num != null && !num.isNaN() && !num.isInfinite()) {
            BigDecimal.valueOf(num).stripTrailingZeros().toPlainString()
        } else {
            normalizeMatchToken(raw)
        }
    }

    /**
     * Checks whether two recipes represent an identical shot/brew for deduplicating stopwatch saves.
     * Compares grinder, machine, dose, yield, time, and grind setting (plus brew method & pour stages for Brew).
     * If ANY parameter differs (even only the time), returns false.
     */
    fun isIdenticalRecipeForStopwatchSave(existing: RecipeEntity, candidate: RecipeEntity): Boolean {
        if (existing.isBrewRecipe() != candidate.isBrewRecipe()) return false
        if (normalizeMatchToken(existing.grinder) != normalizeMatchToken(candidate.grinder)) return false
        if (normalizeMatchToken(existing.machine) != normalizeMatchToken(candidate.machine)) return false
        if (normalizeParamValue(existing.dose, listOf("g")) != normalizeParamValue(candidate.dose, listOf("g"))) return false
        if (normalizeParamValue(existing.yieldMl, listOf("ml", "g")) != normalizeParamValue(candidate.yieldMl, listOf("ml", "g"))) return false
        if (normalizeParamValue(existing.time, listOf("s", "sec")) != normalizeParamValue(candidate.time, listOf("s", "sec"))) return false
        if (normalizeParamValue(existing.grindSetting) != normalizeParamValue(candidate.grindSetting)) return false
        if (normalizeParamValue(existing.waterPpm, listOf("ppm", "mg/l")) != normalizeParamValue(candidate.waterPpm, listOf("ppm", "mg/l"))) return false
        if (candidate.isBrewRecipe()) {
            if (normalizeMatchToken(existing.brewMethod) != normalizeMatchToken(candidate.brewMethod)) return false
            if (normalizeParamValue(existing.targetWaterMl, listOf("ml")) != normalizeParamValue(candidate.targetWaterMl, listOf("ml"))) return false
            if (existing.pourStagesJson.trim() != candidate.pourStagesJson.trim()) return false
        }
        return true
    }

    /**
     * Fills ONLY currently blank/empty fields on [existing] from [incoming] without overwriting any non-empty values.
     */
    fun fillOnlyEmptyCoffeeFields(
        existing: CoffeeEntity,
        originCountry: String = "",
        originZone: String = "",
        origin: String = "",
        process: String = "",
        variety: String = "",
        farm: String = "",
        altitude: String = "",
        notes: String = "",
        digitalPassportUrl: String = "",
        roastLevel: String = "",
        roasterIfUnlabeled: String = ""
    ): CoffeeEntity {
        val nextRoaster = if (normalizeRoasterToken(existing.roaster).isEmpty() && normalizeRoasterToken(roasterIfUnlabeled).isNotEmpty()) {
            roasterIfUnlabeled.trim()
        } else {
            existing.roaster
        }
        val nextCountry = existing.originCountry.ifBlank { originCountry.trim() }
        val nextZone = existing.originZone.ifBlank { originZone.trim() }
        val nextOrigin = existing.origin.ifBlank {
            origin.trim().ifBlank {
                listOf(nextCountry, nextZone).filter { it.isNotBlank() }.joinToString(" · ")
            }
        }
        val nextProcess = existing.process.ifBlank { process.trim() }
        val nextVariety = existing.variety.ifBlank { variety.trim() }
        val nextFarm = existing.farm.ifBlank { farm.trim() }
        val nextAltitude = existing.altitude.ifBlank { altitude.trim() }
        val nextNotes = existing.notes.ifBlank { notes.trim() }
        val nextPassport = existing.digitalPassportUrl.ifBlank { digitalPassportUrl.trim() }
        val nextRoastLevel = existing.roastLevel.ifBlank { roastLevel.trim() }

        val changed = nextRoaster != existing.roaster ||
            nextCountry != existing.originCountry ||
            nextZone != existing.originZone ||
            nextOrigin != existing.origin ||
            nextProcess != existing.process ||
            nextVariety != existing.variety ||
            nextFarm != existing.farm ||
            nextAltitude != existing.altitude ||
            nextNotes != existing.notes ||
            nextPassport != existing.digitalPassportUrl ||
            nextRoastLevel != existing.roastLevel

        return if (!changed) {
            existing
        } else {
            existing.copy(
                roaster = nextRoaster,
                originCountry = nextCountry,
                originZone = nextZone,
                origin = nextOrigin,
                process = nextProcess,
                variety = nextVariety,
                farm = nextFarm,
                altitude = nextAltitude,
                notes = nextNotes,
                digitalPassportUrl = nextPassport,
                roastLevel = nextRoastLevel,
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    /**
     * Consistent HALF_UP 1-decimal brew ratio string (`1 : 2.2` for 40 / 18.2).
     */
    fun formatBrewRatio(doseStr: String, yieldStr: String): String? {
        val dose = doseStr.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val yield = yieldStr.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        return formatBrewRatio(dose, yield)
    }

    fun formatBrewRatio(dose: Double?, yield: Double?): String? {
        if (dose == null || yield == null || dose <= 0.0 || yield <= 0.0) return null
        val raw = yield / dose
        if (raw.isNaN() || raw.isInfinite()) return null
        val rounded = BigDecimal.valueOf(raw).setScale(1, RoundingMode.HALF_UP).toDouble()
        return String.format(Locale.US, "1 : %.1f", rounded)
    }

    fun isAutoGeneratedStopwatchNoteLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        return ESPRESSO_AUTO_SHOT_NOTE_REGEX.matches(trimmed) ||
            POUR_OVER_AUTO_SHOT_NOTE_REGEX.matches(trimmed)
    }

    fun containsAutoGeneratedStopwatchNotes(notes: String): Boolean {
        if (notes.isBlank()) return false
        return notes.lineSequence().any { isAutoGeneratedStopwatchNoteLine(it) }
    }

    /**
     * Removes ONLY lines matching auto-generated stopwatch / session history patterns,
     * leaving user-written notes intact.
     */
    fun stripAutoGeneratedStopwatchNotes(notes: String): String {
        if (notes.isBlank()) return notes
        val kept = notes.lineSequence()
            .filterNot { isAutoGeneratedStopwatchNoteLine(it) }
            .toList()
        return kept.joinToString("\n").trim()
    }
}
