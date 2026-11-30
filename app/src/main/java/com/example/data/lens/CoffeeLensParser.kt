package com.example.data.lens

import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.origin.CoffeeCountries
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils

object CoffeeLensParser {

    const val MIN_DOSE = 17.0
    const val MAX_DOSE = 20.0
    const val MIN_YIELD = 35.0
    const val MAX_YIELD = 40.0
    const val MIN_TIME = 22.0
    const val MAX_TIME = 40.0
    const val MIN_GRIND = 0.1
    const val MAX_GRIND = 30.0

    fun normalizeMultilingualText(text: String): String =
        CoffeeLensTextAndRulesHelper.normalizeMultilingualText(text)

    fun verifyActiveExtractionRules(
        rawText: String,
        parsed: ParsedLensResult
    ): ExtractionRulesVerification =
        CoffeeLensTextAndRulesHelper.verifyActiveExtractionRules(rawText, parsed)

    fun normalizeValidHttpUrl(rawUrl: String): String =
        CoffeeLensTextAndRulesHelper.normalizeValidHttpUrl(rawUrl)

    fun parsePages(
        pages: List<OcrScanPage>,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList(),
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        val validPages = pages.filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        if (validPages.isEmpty()) return ParsedLensResult()
        if (validPages.size == 1) {
            return parseSinglePageInternal(validPages[0], knownRoasters, existingCoffees, preferredRecipeOrder, customModel)
        }

        val combinedText = validPages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        val individualResults = validPages.map {
            parseSinglePageInternal(it, knownRoasters, emptyList(), preferredRecipeOrder, customModel)
        }
        val combinedResult = parse(combinedText, knownRoasters, emptyList(), preferredRecipeOrder, customModel)

        var merged = individualResults.first()
        for (indiv in individualResults.drop(1)) {
            val rawCountry = merged.originCountry.ifBlank { indiv.originCountry }.ifBlank { combinedResult.originCountry }
            val rawZone = CoffeeLensOriginExtractor.pickBetterRegion(merged.originZone, indiv.originZone, combinedResult.originZone)
            val hasCustomTrainedRegion = rawZone.isNotBlank() && (indiv.originZone.isNotBlank() || merged.originZone.isNotBlank()) &&
                customModel?.getTrainedExamples()?.any { it.target == CustomLabelTarget.REGION } == true
            val (resolvedCountry, resolvedZone) = CoffeeLensOriginExtractor.resolveCountryAndRegionAllowingCustom(
                rawCountry,
                rawZone,
                explicitOriginOrRegion = hasCustomTrainedRegion
            )
            val nextCountry = resolvedCountry.ifBlank {
                if (rawCountry.isNotBlank() && customModel?.hasCustomOriginCountryValue(rawCountry) == true) rawCountry else ""
            }
            val nextZone = resolvedZone.ifBlank {
                if (hasCustomTrainedRegion) CoffeeCountries.cleanTitleCasePlace(rawZone).ifBlank { rawZone } else ""
            }
            val nextFarm = merged.farm.ifBlank { indiv.farm }.ifBlank { combinedResult.farm }
            val nextOrigin = CoffeeLensOriginExtractor.buildOriginString(
                nextCountry,
                nextZone,
                nextFarm,
                merged.origin.ifBlank { indiv.origin }
            )

            val nextName = CoffeeLensNameExtractor.pickBetterName(
                merged.name,
                indiv.name,
                combinedResult.name,
                nextCountry,
                nextZone
            )

            val hasMergedRecipe = merged.dose.isNotBlank() || merged.yieldMl.isNotBlank() ||
                merged.time.isNotBlank() || merged.grindSetting.isNotBlank()
            val hasIndivRecipe = indiv.dose.isNotBlank() || indiv.yieldMl.isNotBlank() ||
                indiv.time.isNotBlank() || indiv.grindSetting.isNotBlank()
            val recipeFrom = when {
                hasMergedRecipe -> merged
                hasIndivRecipe -> indiv
                else -> combinedResult
            }

            merged = merged.copy(
                rawText = combinedText,
                roaster = merged.roaster.ifBlank { indiv.roaster }.ifBlank { combinedResult.roaster },
                name = CoffeeLensTextAndRulesHelper.cleanNameAgainstRegion(nextName, nextZone, nextCountry, combinedText),
                originCountry = nextCountry,
                originZone = nextZone,
                farm = nextFarm,
                altitude = merged.altitude.ifBlank { indiv.altitude }.ifBlank { combinedResult.altitude },
                origin = nextOrigin,
                process = merged.process.ifBlank { indiv.process }.ifBlank { combinedResult.process },
                variety = merged.variety.ifBlank { indiv.variety }.ifBlank { combinedResult.variety },
                notes = merged.notes.ifBlank { indiv.notes }.ifBlank { combinedResult.notes },
                dose = merged.dose.ifBlank { indiv.dose }.ifBlank { combinedResult.dose },
                yieldMl = merged.yieldMl.ifBlank { indiv.yieldMl }.ifBlank { combinedResult.yieldMl },
                time = merged.time.ifBlank { indiv.time }.ifBlank { combinedResult.time },
                grindSetting = merged.grindSetting.ifBlank { indiv.grindSetting }.ifBlank { combinedResult.grindSetting },
                recipeNeedsCheck = recipeFrom.recipeNeedsCheck,
                recipeAppliedOrder = recipeFrom.recipeAppliedOrder,
                recipeAlternatives = recipeFrom.recipeAlternatives,
                waterTemp = merged.waterTemp.ifBlank { indiv.waterTemp }.ifBlank { combinedResult.waterTemp },
                passportUrl = normalizeValidHttpUrl(merged.passportUrl.ifBlank { indiv.passportUrl }.ifBlank { combinedResult.passportUrl }),
                grinderType = if (merged.grinderType != "Original") merged.grinderType else if (indiv.grinderType != "Original") indiv.grinderType else combinedResult.grinderType,
                grinderUpgrade = merged.grinderUpgrade.ifBlank { indiv.grinderUpgrade }.ifBlank { combinedResult.grinderUpgrade },
                roast = merged.roast.ifBlank { indiv.roast }.ifBlank { combinedResult.roast },
                roastLevel = merged.roastLevel.ifBlank { indiv.roastLevel }.ifBlank { combinedResult.roastLevel }
            )
        }

        val mergedRawCountry = merged.originCountry.ifBlank { combinedResult.originCountry }
        val mergedRawZone = CoffeeLensOriginExtractor.pickBetterRegion(merged.originZone, combinedResult.originZone, "")
        val hasCustomTrainedFinalRegion = mergedRawZone.isNotBlank() &&
            customModel?.getTrainedExamples()?.any { it.target == CustomLabelTarget.REGION } == true
        val (resolvedFinalCountry, resolvedFinalZone) = CoffeeLensOriginExtractor.resolveCountryAndRegionAllowingCustom(
            mergedRawCountry,
            mergedRawZone,
            explicitOriginOrRegion = hasCustomTrainedFinalRegion
        )
        val finalCountry = resolvedFinalCountry.ifBlank {
            if (mergedRawCountry.isNotBlank() && customModel?.hasCustomOriginCountryValue(mergedRawCountry) == true) mergedRawCountry else ""
        }
        val finalZone = resolvedFinalZone.ifBlank {
            if (hasCustomTrainedFinalRegion) CoffeeCountries.cleanTitleCasePlace(mergedRawZone).ifBlank { mergedRawZone } else ""
        }
        val finalFarm = merged.farm.ifBlank { combinedResult.farm }
        val finalName = CoffeeLensTextAndRulesHelper.cleanNameAgainstRegion(
            merged.name.ifBlank { combinedResult.name },
            finalZone,
            finalCountry,
            combinedText
        )

        val preLib = merged.copy(
            rawText = combinedText,
            roaster = merged.roaster.ifBlank { combinedResult.roaster },
            name = finalName,
            originCountry = finalCountry,
            originZone = finalZone,
            farm = finalFarm,
            altitude = merged.altitude.ifBlank { combinedResult.altitude },
            origin = CoffeeLensOriginExtractor.buildOriginString(
                finalCountry,
                finalZone,
                finalFarm,
                merged.origin.ifBlank { combinedResult.origin }
            ),
            process = merged.process.ifBlank { combinedResult.process },
            variety = merged.variety.ifBlank { combinedResult.variety },
            notes = merged.notes.ifBlank { combinedResult.notes },
            dose = merged.dose.ifBlank { combinedResult.dose },
            yieldMl = merged.yieldMl.ifBlank { combinedResult.yieldMl },
            time = merged.time.ifBlank { combinedResult.time },
            grindSetting = merged.grindSetting.ifBlank { combinedResult.grindSetting },
            waterTemp = merged.waterTemp.ifBlank { combinedResult.waterTemp },
            passportUrl = normalizeValidHttpUrl(merged.passportUrl.ifBlank { combinedResult.passportUrl }),
            roast = merged.roast.ifBlank { combinedResult.roast },
            roastLevel = merged.roastLevel.ifBlank { combinedResult.roastLevel }
        )

        return CoffeeLensMergeAndLibraryHelper.applyExistingLibraryAutocomplete(preLib, combinedText, existingCoffees)
    }

    fun parse(
        text: String,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList(),
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        if (text.isBlank()) return ParsedLensResult()
        val page = OcrScanPage(text = text)
        return parseSinglePageInternal(page, knownRoasters, existingCoffees, preferredRecipeOrder, customModel)
    }

    fun parseMultipleSides(
        texts: List<String>,
        knownRoasters: List<String> = emptyList(),
        existingCoffees: List<CoffeeWithRecipes> = emptyList(),
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        val pages = texts.map { it.trim() }.filter { it.isNotEmpty() }.map { OcrScanPage(text = it) }
        return parsePages(pages, knownRoasters, existingCoffees, preferredRecipeOrder, customModel)
    }

    fun mergeGeminiAndOcr(
        gemini: ParsedLensResult,
        ocr: ParsedLensResult,
        rawText: String,
        barcodeUrl: String = "",
        preferredRecipeOrder: List<BrewParamField> = BrewRecipeOrderPrefs.DEFAULT_ORDER
    ): ParsedLensResult = CoffeeLensMergeAndLibraryHelper.mergeGeminiAndOcr(
        gemini = gemini,
        ocr = ocr,
        rawText = rawText,
        barcodeUrl = barcodeUrl,
        preferredRecipeOrder = preferredRecipeOrder
    )

    private fun parseSinglePageInternal(
        page: OcrScanPage,
        knownRoasters: List<String>,
        existingCoffees: List<CoffeeWithRecipes>,
        preferredRecipeOrder: List<BrewParamField>,
        customModel: CoffeeLabelCustomModel? = null
    ): ParsedLensResult {
        val text = page.text
        if (text.isBlank()) {
            return if (page.barcodeUrl.isNotBlank()) ParsedLensResult(passportUrl = page.barcodeUrl) else ParsedLensResult()
        }

        val normalizedText = normalizeMultilingualText(text)
        val lines = normalizedText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fullText = normalizedText.replace("\n", " ")

        val spatialFields = if (page.lines.isNotEmpty()) {
            val normalizedBoxes = page.lines.map { box ->
                box.copy(text = normalizeMultilingualText(box.text))
            }
            LabelLanguageDictionary.extractFieldsFromSpatialBlocks(normalizedBoxes)
        } else {
            emptyMap()
        }

        val filteredLines = lines.filterNot { CoffeeLensTextAndRulesHelper.isRoastDateLine(it) }
        val effectiveLines = if (filteredLines.isNotEmpty()) filteredLines else lines
        val filteredFullText = effectiveLines.joinToString(" ")

        val allRoasterCandidates = (knownRoasters + CoffeeLensRoasterExtractor.KNOWN_ROASTERS)
            .distinct()
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }

        val activeModel = customModel ?: CoffeeLabelCustomModel.createInMemoryForTest()

        val ruleRoaster = CoffeeLensRoasterExtractor.detectRoaster(
            fullText = filteredFullText,
            lines = effectiveLines,
            pageLines = page.lines,
            spatialFields = spatialFields,
            allRoasterCandidates = allRoasterCandidates
        )
        val modelRoasterPrediction = activeModel.predictField(CustomLabelTarget.ROASTER, page)
        val detectedRoaster = if (modelRoasterPrediction != null &&
            (ruleRoaster.isBlank() || modelRoasterPrediction.matchedByCustomTraining)
        ) {
            modelRoasterPrediction.extractedValue
        } else {
            ruleRoaster
        }

        val ruleProcess = CoffeeLensBeanAttributesExtractor.detectProcess(lines = effectiveLines, spatialFields = spatialFields)
        val modelProcessPrediction = activeModel.predictField(CustomLabelTarget.PROCESS, page)
        val detectedProcess = if (modelProcessPrediction != null &&
            (ruleProcess.isBlank() || modelProcessPrediction.matchedByCustomTraining)
        ) {
            modelProcessPrediction.extractedValue
        } else {
            ruleProcess
        }

        val ruleVariety = CoffeeLensBeanAttributesExtractor.detectVariety(
            fullText = filteredFullText,
            lines = effectiveLines,
            spatialFields = spatialFields
        )
        val modelVarietyPrediction = activeModel.predictField(CustomLabelTarget.VARIETY, page)
        val detectedVariety = if (modelVarietyPrediction != null &&
            (ruleVariety.isBlank() || modelVarietyPrediction.matchedByCustomTraining)
        ) {
            modelVarietyPrediction.extractedValue
        } else {
            ruleVariety
        }

        val originResult = CoffeeLensOriginExtractor.detectOriginCountryAndRegion(
            fullText = filteredFullText,
            lines = effectiveLines,
            spatialFields = spatialFields,
            detectedRoaster = detectedRoaster,
            detectedProcess = detectedProcess,
            detectedVariety = detectedVariety
        )
        val modelCountryPrediction = activeModel.predictOriginCountry(page)
        val modelRegionPrediction = activeModel.predictRegion(page)

        var detectedCountry = if (modelCountryPrediction != null &&
            (originResult.country.isBlank() || modelCountryPrediction.matchedByCustomTraining)
        ) {
            modelCountryPrediction.extractedValue
        } else {
            originResult.country
        }
        var detectedRegion = if (modelRegionPrediction != null &&
            (originResult.region.isBlank() || modelRegionPrediction.matchedByCustomTraining)
        ) {
            modelRegionPrediction.extractedValue
        } else {
            originResult.region
        }
        if (detectedCountry.isBlank() && detectedRegion.isNotBlank()) {
            CoffeeCountries.findCountryAndRegionAcrossAtlas(detectedRegion)?.let { (cInfo, canonReg) ->
                detectedCountry = cInfo.canonicalName
                detectedRegion = canonReg
            }
        }
        if (detectedCountry.isNotBlank() && detectedRegion.isNotBlank()) {
            val canon = CoffeeCountries.resolveCanonicalRegionForCountry(detectedCountry, detectedRegion)
            if (canon.isNotBlank() &&
                (modelRegionPrediction?.matchedByCustomTraining != true ||
                    SearchUtils.normalize(canon) == SearchUtils.normalize(detectedRegion))
            ) {
                detectedRegion = canon
            } else if (modelRegionPrediction != null && modelRegionPrediction.matchedByCustomTraining) {
                CoffeeCountries.registerCustomRegion(detectedCountry, detectedRegion)?.second?.let {
                    detectedRegion = it
                }
            }
        }

        val ruleFarm = CoffeeLensBeanAttributesExtractor.detectProducerOrFarm(
            lines = effectiveLines,
            spatialFields = spatialFields
        )
        val modelFarmPrediction = activeModel.predictField(CustomLabelTarget.FARM, page)
        val detectedFarm = if (modelFarmPrediction != null &&
            (ruleFarm.isBlank() || modelFarmPrediction.matchedByCustomTraining)
        ) {
            modelFarmPrediction.extractedValue
        } else {
            ruleFarm
        }

        val spatialAltitude = spatialFields[CanonicalField.ALTITUDE].orEmpty()
        val ruleAltitude = if (spatialAltitude.isNotBlank()) {
            CoffeeDataScanner.extractAltitude(normalizeMultilingualText(spatialAltitude)).first
                .ifBlank { CoffeeDataScanner.extractAltitude(filteredFullText).first }
        } else {
            CoffeeDataScanner.extractAltitude(filteredFullText).first
        }
        val modelElevationPrediction = activeModel.predictElevation(page)
        val detectedAltitude = ruleAltitude.ifBlank {
            modelElevationPrediction?.extractedValue.orEmpty()
        }

        var grinderType = "Original"
        var grinderUpgrade = ""
        if (CoffeeLensTextAndRulesHelper.containsWord(filteredFullText, "upgrade") ||
            CoffeeLensTextAndRulesHelper.containsWord(filteredFullText, "ssp") ||
            CoffeeLensTextAndRulesHelper.containsWord(filteredFullText, "with sita") ||
            CoffeeLensTextAndRulesHelper.containsWord(filteredFullText, "burrs")
        ) {
            grinderType = "Upgrade"
            grinderUpgrade = when {
                CoffeeLensTextAndRulesHelper.containsWord(filteredFullText, "ssp") -> "SSP Burrs"
                CoffeeLensTextAndRulesHelper.containsWord(filteredFullText, "sita") -> "With sita"
                else -> "Upgraded"
            }
        }

        val detectedRoast = CoffeeLensBeanAttributesExtractor.detectRoastProfile(effectiveLines, filteredFullText, spatialFields)
        val ruleRoastLevel = CoffeeLensBeanAttributesExtractor.detectRoastLevel(effectiveLines, spatialFields)
        val modelRoastLevelPrediction = activeModel.predictField(CustomLabelTarget.ROAST_LEVEL, page)
        val detectedRoastLevel = if (modelRoastLevelPrediction != null &&
            (ruleRoastLevel.isBlank() || modelRoastLevelPrediction.matchedByCustomTraining)
        ) {
            modelRoastLevelPrediction.extractedValue
        } else {
            ruleRoastLevel
        }

        val recipe = CoffeeLensRecipeExtractor.extractStrictRecipeNumbers(filteredFullText, spatialFields, preferredRecipeOrder)
        val modelDosePrediction = activeModel.predictField(CustomLabelTarget.DOSE, page)
        val modelYieldPrediction = activeModel.predictField(CustomLabelTarget.YIELD, page)
        val modelTimePrediction = activeModel.predictField(CustomLabelTarget.TIME, page)
        val modelGrindPrediction = activeModel.predictField(CustomLabelTarget.GRIND_SETTING, page)

        val finalDose = if (modelDosePrediction != null && (recipe.dose.isBlank() || modelDosePrediction.matchedByCustomTraining)) {
            modelDosePrediction.extractedValue
        } else recipe.dose
        val finalYield = if (modelYieldPrediction != null && (recipe.yield.isBlank() || modelYieldPrediction.matchedByCustomTraining)) {
            modelYieldPrediction.extractedValue
        } else recipe.yield
        val finalTime = if (modelTimePrediction != null && (recipe.time.isBlank() || modelTimePrediction.matchedByCustomTraining)) {
            modelTimePrediction.extractedValue
        } else recipe.time
        val finalGrind = if (modelGrindPrediction != null && (recipe.grind.isBlank() || modelGrindPrediction.matchedByCustomTraining)) {
            modelGrindPrediction.extractedValue
        } else recipe.grind

        val ruleWaterTemp = CoffeeLensRecipeExtractor.detectWaterTemp(filteredFullText, spatialFields)
        val modelWaterTempPrediction = activeModel.predictField(CustomLabelTarget.WATER_TEMP, page)
        val detectedWaterTemp = if (modelWaterTempPrediction != null &&
            (ruleWaterTemp.isBlank() || modelWaterTempPrediction.matchedByCustomTraining)
        ) {
            modelWaterTempPrediction.extractedValue
        } else {
            ruleWaterTemp
        }

        val detectedPassportUrl = normalizeValidHttpUrl(page.barcodeUrl)
            .ifBlank { CoffeeLensTextAndRulesHelper.detectPassportUrl(filteredFullText) }

        val ruleNotes = CoffeeLensBeanAttributesExtractor.detectAndTranslateNotes(effectiveLines, spatialFields)
        val modelNotesPrediction = activeModel.predictField(CustomLabelTarget.NOTES, page)
        val detectedNotes = if (modelNotesPrediction != null &&
            (ruleNotes.isBlank() || modelNotesPrediction.matchedByCustomTraining)
        ) {
            modelNotesPrediction.extractedValue
        } else {
            ruleNotes
        }

        val rawDetectedName = CoffeeLensNameExtractor.detectCoffeeName(
            lines = effectiveLines,
            spatialFields = spatialFields,
            detectedRoaster = detectedRoaster,
            allRoasterCandidates = allRoasterCandidates,
            detectedCountry = detectedCountry,
            detectedRegion = detectedRegion,
            detectedFarm = detectedFarm,
            detectedNotes = detectedNotes,
            detectedProcess = detectedProcess,
            detectedVariety = detectedVariety,
            printedOriginFallback = originResult.translatedOriginFallback
        )
        val modelNamePrediction = activeModel.predictField(CustomLabelTarget.COFFEE_NAME, page)
        val cleanedName = if (modelNamePrediction != null &&
            (rawDetectedName.isBlank() || modelNamePrediction.matchedByCustomTraining)
        ) {
            modelNamePrediction.extractedValue
        } else {
            CoffeeLensTextAndRulesHelper.cleanNameAgainstRegion(rawDetectedName, detectedRegion, detectedCountry, filteredFullText)
        }
        val detectedOrigin = CoffeeLensOriginExtractor.buildOriginString(detectedCountry, detectedRegion, detectedFarm, "")

        val baseResult = ParsedLensResult(
            rawText = text,
            roaster = detectedRoaster,
            name = cleanedName,
            originCountry = detectedCountry,
            originZone = detectedRegion,
            farm = detectedFarm,
            altitude = detectedAltitude,
            origin = detectedOrigin,
            process = detectedProcess,
            variety = detectedVariety,
            notes = detectedNotes,
            dose = finalDose,
            yieldMl = finalYield,
            time = finalTime,
            grindSetting = finalGrind,
            waterTemp = detectedWaterTemp,
            passportUrl = detectedPassportUrl,
            grinder = "",
            grinderType = grinderType,
            grinderUpgrade = grinderUpgrade,
            machine = "",
            roast = detectedRoast,
            roastLevel = detectedRoastLevel,
            recipeNeedsCheck = recipe.needsCheck,
            recipeAppliedOrder = recipe.appliedOrder,
            recipeAlternatives = recipe.alternatives
        )

        return CoffeeLensMergeAndLibraryHelper.applyExistingLibraryAutocomplete(baseResult, fullText, existingCoffees)
    }
}
