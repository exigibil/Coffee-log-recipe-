package com.example.data.lens

import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.origin.CoffeeCountries
import com.example.util.SearchUtils
import com.example.util.TempUnitHelper

internal object CoffeeLensMergeAndLibraryHelper {

    fun mergeGeminiAndOcr(
        gemini: ParsedLensResult,
        ocr: ParsedLensResult,
        rawText: String,
        barcodeUrl: String = "",
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER
    ): ParsedLensResult {
        val rawCountry = gemini.originCountry.ifBlank { ocr.originCountry }
        val rawZone = CoffeeLensOriginExtractor.pickBetterRegion(gemini.originZone, ocr.originZone, "")
        val (atlasCountry, resolvedZone) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawZone)
        val resolvedCountry = atlasCountry.ifBlank {
            if (gemini.originCountry.isBlank() && ocr.originCountry.isNotBlank()) ocr.originCountry else ""
        }
        val finalZone = if (resolvedZone.isNotBlank()) {
            resolvedZone
        } else {
            val ocrZone = ocr.originZone
            if (ocrZone.isNotBlank() && (rawText.contains(ocrZone, ignoreCase = true) || gemini.originZone.isBlank()) &&
                CoffeeCountries.isValidCustomPlaceName(ocrZone)
            ) {
                ocrZone
            } else {
                ""
            }
        }
        val farm = gemini.farm.ifBlank { ocr.farm }
        val sanitizedGeminiRoaster = if (LabelLanguageDictionary.isGenericRoasterPhrase(gemini.roaster)) {
            ""
        } else {
            LabelLanguageDictionary.stripGenericRoasterSuffix(gemini.roaster)
        }
        val verifiedGeminiRoaster = CoffeeLensRoasterExtractor.verifyGeminiRoasterAgainstRawText(
            geminiRoaster = sanitizedGeminiRoaster,
            ocrRoaster = ocr.roaster,
            rawText = rawText
        )
        val roaster = verifiedGeminiRoaster.ifBlank { ocr.roaster }

        fun isInvalidCoffeeName(cand: String): Boolean {
            val trimmed = cand.trim()
            if (trimmed.isBlank()) return true
            if (CoffeeLensNameExtractor.isRecipeMashupOrExploreJunk(trimmed)) return true
            if (!Regex("""\p{L}{2,}""").containsMatchIn(trimmed)) return true
            if (Regex("""\b\d+(?:[.,]\d+)?\b""").findAll(trimmed).count() >= 3) return true
            val normCand = SearchUtils.normalize(trimmed)
            if (normCand == "100 arabica" || normCand == "arabica") return true
            if (normCand.contains("scor sca") || normCand.startsWith("sca ")) return true
            if (LabelLanguageDictionary.containsGenericRoasterPhrase(trimmed)) return true
            if (roaster.isNotBlank() && SearchUtils.normalize(roaster) == normCand) return true
            return false
        }
        val rawBestName = when {
            !isInvalidCoffeeName(gemini.name) -> gemini.name
            !isInvalidCoffeeName(ocr.name) -> ocr.name
            finalZone.isNotBlank() -> finalZone
            else -> resolvedCountry
        }
        val candidateName = CoffeeLensTextAndRulesHelper.cleanNameAgainstRegion(
            rawBestName,
            finalZone,
            resolvedCountry,
            rawText.ifBlank { ocr.rawText }
        )
        val validPassport = CoffeeLensTextAndRulesHelper.normalizeValidHttpUrl(
            barcodeUrl.ifBlank { ocr.passportUrl }.ifBlank { gemini.passportUrl }
        )
        val validTemp = TempUnitHelper.parseLabelTemperatureToCelsius(gemini.waterTemp, hasTempHeader = gemini.waterTemp.isNotBlank())
            .ifBlank { ocr.waterTemp }
        val validRoast = gemini.roast.takeIf {
            it in listOf("Espresso", "Filter", "Moka pot", "Ibrik", "Omni")
        }.orEmpty().ifBlank { ocr.roast }
        val validRoastLevel = gemini.roastLevel.ifBlank { ocr.roastLevel }

        val geminiCompleteRecipe = gemini.dose.isNotBlank() && gemini.yieldMl.isNotBlank() &&
            gemini.time.isNotBlank() && gemini.grindSetting.isNotBlank()

        var finalDose = gemini.dose.ifBlank { ocr.dose }
        var finalYield = gemini.yieldMl.ifBlank { ocr.yieldMl }
        var finalTime = gemini.time.ifBlank { ocr.time }
        var finalGrind = gemini.grindSetting.ifBlank { ocr.grindSetting }

        val needsFallbackHw = finalDose.isBlank() || finalYield.isBlank() ||
            finalTime.isBlank() || finalGrind.isBlank()
        val fallbackHandwritten = if (needsFallbackHw && rawText.isNotBlank()) {
            val cleanForRecipe = CoffeeLensTextAndRulesHelper.stripNonRecipeNumericNoise(
                CoffeeLensTextAndRulesHelper.normalizeMultilingualText(rawText)
            )
            CoffeeLensRecipeExtractor.extractHandwrittenOrSlashRecipe(cleanForRecipe, preferredRecipeOrder)
        } else null

        if (finalDose.isBlank()) finalDose = fallbackHandwritten?.dose.orEmpty()
        if (finalYield.isBlank()) finalYield = fallbackHandwritten?.yield.orEmpty()
        if (finalTime.isBlank()) finalTime = fallbackHandwritten?.time.orEmpty()
        if (finalGrind.isBlank()) finalGrind = fallbackHandwritten?.grind.orEmpty()

        val preserveOcrCheck = !geminiCompleteRecipe && (ocr.recipeNeedsCheck || fallbackHandwritten?.needsCheck == true)

        return ParsedLensResult(
            rawText = rawText.ifBlank { ocr.rawText },
            roaster = roaster,
            name = candidateName,
            originCountry = resolvedCountry,
            originZone = finalZone,
            farm = farm,
            altitude = gemini.altitude.ifBlank { ocr.altitude },
            origin = CoffeeLensOriginExtractor.buildOriginString(resolvedCountry, finalZone, farm, ""),
            process = gemini.process.ifBlank { ocr.process },
            variety = gemini.variety.ifBlank { ocr.variety },
            notes = gemini.notes.ifBlank { ocr.notes },
            dose = finalDose,
            yieldMl = finalYield,
            time = finalTime,
            grindSetting = finalGrind,
            waterTemp = validTemp,
            passportUrl = validPassport,
            grinder = ocr.grinder,
            grinderType = ocr.grinderType,
            grinderUpgrade = ocr.grinderUpgrade,
            machine = ocr.machine,
            roast = validRoast,
            roastLevel = validRoastLevel,
            recipeNeedsCheck = preserveOcrCheck,
            recipeAppliedOrder = if (preserveOcrCheck) ocr.recipeAppliedOrder.ifBlank { fallbackHandwritten?.appliedOrder.orEmpty() } else "",
            recipeAlternatives = if (preserveOcrCheck) ocr.recipeAlternatives.ifEmpty { fallbackHandwritten?.alternatives.orEmpty() } else emptyList()
        )
    }

    fun applyExistingLibraryAutocomplete(
        result: ParsedLensResult,
        fullText: String,
        existingCoffees: List<CoffeeWithRecipes>
    ): ParsedLensResult {
        if (existingCoffees.isEmpty()) return result
        val normFull = SearchUtils.normalize(fullText)
        val normRoaster = SearchUtils.normalize(result.roaster)
        val normName = SearchUtils.normalize(result.name)

        val matchedExisting = existingCoffees.firstOrNull { cwr ->
            val c = cwr.coffee
            val cRoasterNorm = SearchUtils.normalize(c.roaster)
            val cNameNorm = SearchUtils.normalize(c.name)
            val roasterOk = normRoaster.isNotBlank() && cRoasterNorm == normRoaster
            val nameOk = cNameNorm.length >= 3 && (
                (normName.isNotBlank() && (cNameNorm.contains(normName) || normName.contains(cNameNorm))) ||
                    Regex("""\b${Regex.escape(cNameNorm)}\b""").containsMatchIn(normFull)
                )
            roasterOk && nameOk
        } ?: existingCoffees.firstOrNull { cwr ->
            if (normRoaster.isNotBlank()) return@firstOrNull false
            val c = cwr.coffee
            val cNameNorm = SearchUtils.normalize(c.name)
            cNameNorm.length >= 5 &&
                Regex("""\b${Regex.escape(cNameNorm)}\b""").containsMatchIn(normFull) &&
                (result.originCountry.isBlank() || c.displayCountry.equals(result.originCountry, ignoreCase = true))
        } ?: return result

        val c = matchedExisting.coffee
        val finalRoaster = if (result.roaster.isBlank()) {
            ""
        } else if (result.roaster.equals(c.roaster, ignoreCase = true)) {
            c.roaster
        } else {
            result.roaster
        }
        val finalName = if (result.name.isBlank() || SearchUtils.normalize(c.name).contains(SearchUtils.normalize(result.name))) {
            c.name
        } else result.name
        val finalCountry = result.originCountry.ifBlank { c.displayCountry }
        val finalZone = if (result.originZone.isNotBlank()) {
            val isResultStaticAtlas = finalCountry.isNotBlank() &&
                CoffeeCountries.resolveCanonicalRegionForCountry(finalCountry, result.originZone).isNotBlank()
            if (!isResultStaticAtlas && c.displayZone.isNotBlank()) c.displayZone else result.originZone
        } else {
            c.displayZone
        }
        val finalFarm = result.farm.ifBlank { c.farm }
        val finalAltitude = result.altitude.ifBlank { if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude }
        val finalProcess = result.process.ifBlank { c.process }
        val finalVariety = result.variety.ifBlank { c.variety }
        val finalNotes = result.notes.ifBlank { c.notes }
        val finalRoastLevel = result.roastLevel.ifBlank { c.roastLevel }

        return result.copy(
            roaster = finalRoaster,
            name = finalName,
            originCountry = finalCountry,
            originZone = finalZone,
            farm = finalFarm,
            altitude = finalAltitude,
            origin = CoffeeLensOriginExtractor.buildOriginString(finalCountry, finalZone, finalFarm, result.origin),
            process = finalProcess,
            variety = finalVariety,
            notes = finalNotes,
            roastLevel = finalRoastLevel
        )
    }
}
