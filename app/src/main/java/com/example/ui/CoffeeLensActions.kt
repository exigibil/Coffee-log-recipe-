package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.dialogs.LensMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal suspend fun executeLensGeminiVision(
    env: CoffeeVmEnv,
    bitmaps: List<Bitmap>,
    pages: List<OcrScanPage>,
    combinedText: String,
    offlineParsed: ParsedLensResult,
    knownRoasters: List<String>,
    geminiOverride: (suspend (List<Bitmap>, List<String>) -> com.example.data.lens.GeminiVisionOutcome)?,
    stateSnapshot: LensQueueState
): ParsedLensResult? {
    val barcodeUrl = pages.firstOrNull { it.barcodeUrl.isNotBlank() }?.barcodeUrl.orEmpty()
    val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(env.application)
    val outcome = if (geminiOverride != null) {
        geminiOverride.invoke(bitmaps, knownRoasters)
    } else {
        com.example.data.lens.CoffeeLensGeminiScanner.extractFromImages(bitmaps, knownRoasters)
    }
    return when (outcome) {
        is com.example.data.lens.GeminiVisionOutcome.Success -> {
            var merged = CoffeeLensParser.mergeGeminiAndOcr(
                gemini = outcome.result,
                ocr = offlineParsed,
                rawText = combinedText,
                barcodeUrl = barcodeUrl,
                preferredRecipeOrder = preferredOrder
            )
            if (stateSnapshot.mode == LensMode.UPDATE_EXISTING) {
                val chosen = stateSnapshot.selectedCoffeeId?.let { id ->
                    env.allCoffees.value.find { it.coffee.id == id }
                }
                if (chosen != null) {
                    merged = applyCoffeeToParsedResult(chosen, merged, overwriteIdentity = false)
                }
            }
            if (merged.originCountry.isNotBlank() && merged.originZone.isNotBlank()) {
                env.repository.addCustomRegion(merged.originCountry, merged.originZone)
            }
            merged
        }
        is com.example.data.lens.GeminiVisionOutcome.Failure -> {
            throw IllegalStateException(outcome.errorMessage)
        }
    }
}

internal fun applyCoffeeToParsedResult(
    cwr: CoffeeWithRecipes,
    current: ParsedLensResult,
    overwriteIdentity: Boolean
): ParsedLensResult {
    val c = cwr.coffee
    val r = cwr.recipes.firstOrNull()
    val country = c.displayCountry
    val zone = c.displayZone
    val alt = if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude
    val fullOrigin = if (country.isNotBlank() && zone.isNotBlank()) {
        "$country · $zone"
    } else {
        country.ifBlank { zone }.ifBlank { c.displayOrigin }
    }
    return current.copy(
        roaster = if (overwriteIdentity) c.roaster.ifBlank { current.roaster } else current.roaster.ifBlank { c.roaster },
        name = if (overwriteIdentity) c.name.ifBlank { current.name } else current.name.ifBlank { c.name },
        originCountry = if (overwriteIdentity) country.ifBlank { current.originCountry } else current.originCountry.ifBlank { country },
        originZone = if (overwriteIdentity) zone.ifBlank { current.originZone } else current.originZone.ifBlank { zone },
        farm = if (overwriteIdentity) c.farm.ifBlank { current.farm } else current.farm.ifBlank { c.farm },
        altitude = if (overwriteIdentity) alt.ifBlank { current.altitude } else current.altitude.ifBlank { alt },
        origin = if (overwriteIdentity) fullOrigin.ifBlank { current.origin } else current.origin.ifBlank { fullOrigin },
        process = if (overwriteIdentity) c.process.ifBlank { current.process } else current.process.ifBlank { c.process },
        variety = if (overwriteIdentity) c.variety.ifBlank { current.variety } else current.variety.ifBlank { c.variety },
        notes = if (overwriteIdentity) c.notes.ifBlank { current.notes } else current.notes.ifBlank { c.notes },
        roastLevel = if (overwriteIdentity) c.roastLevel.ifBlank { current.roastLevel } else current.roastLevel.ifBlank { c.roastLevel },
        dose = current.dose.ifBlank { r?.dose.orEmpty() },
        yieldMl = current.yieldMl.ifBlank { r?.yieldMl.orEmpty() },
        time = current.time.ifBlank { r?.time.orEmpty() },
        grindSetting = current.grindSetting.ifBlank { r?.grindSetting.orEmpty() },
        waterTemp = current.waterTemp.ifBlank { r?.waterTemp.orEmpty() },
        grinder = current.grinder.ifBlank { r?.grinder.orEmpty() },
        grinderType = if (current.grinderType != "Original") current.grinderType else r?.grinderType.orEmpty().ifBlank { "Original" },
        grinderUpgrade = current.grinderUpgrade.ifBlank { r?.grinderUpgrade.orEmpty() },
        machine = current.machine.ifBlank { r?.machine.orEmpty() },
        roast = current.roast.ifBlank { r?.roast.orEmpty() },
        passportUrl = current.passportUrl.ifBlank { c.digitalPassportUrl }
    )
}

internal class CoffeeLensActions(
    private val env: CoffeeVmEnv,
    private val lens: CoffeeLensController
) {
    fun trainCustomLabelModel(
        target: CustomLabelTarget,
        sampleLine: String,
        neighborHeader: String = "",
        correctedValue: String = ""
    ) {
        val state = lens._lensState.value
        val activePages = listOfNotNull(state.side1.page, state.side2.page)
        val matchedBox = activePages.flatMap { it.lines }.firstOrNull { box ->
            box.text.trim().equals(sampleLine.trim(), ignoreCase = true) ||
                box.text.contains(sampleLine.trim(), ignoreCase = true)
        }
        val pageHeight = activePages.firstOrNull { matchedBox != null && it.lines.contains(matchedBox) }?.height ?: 0

        val updatedStats = lens.customLabelModel.trainExample(
            target = target,
            rawLine = sampleLine,
            neighborHeader = neighborHeader,
            lineBox = matchedBox,
            pageHeight = pageHeight,
            correctedValue = correctedValue
        )
        lens._customModelStats.value = updatedStats
        lens._trainedLabelExamples.value = lens.customLabelModel.getTrainedExamples()

        reapplyLensScanAfterModelChange(preserveManualWhenBlank = true)
    }

    fun removeCustomLabelExample(example: TrainedLabelExample) {
        lens._customModelStats.value = lens.customLabelModel.removeExample(example)
        lens._trainedLabelExamples.value = lens.customLabelModel.getTrainedExamples()
        reapplyLensScanAfterModelChange(preserveManualWhenBlank = false)
    }

    fun resetCustomLabelModel() {
        lens._customModelStats.value = lens.customLabelModel.resetTraining()
        lens._trainedLabelExamples.value = emptyList()
        val state = lens._lensState.value
        val activePages = listOfNotNull(state.side1.page, state.side2.page)
        if (activePages.any { it.text.isNotBlank() }) {
            lens.mergeCurrentOcrPages()
        } else if (state.rawText.isNotBlank()) {
            lens._lensState.update { it.copy(parsedResult = lens.parseLensText(it.rawText)) }
        }
    }

    private fun reapplyLensScanAfterModelChange(preserveManualWhenBlank: Boolean = true) {
        val state = lens._lensState.value
        val activePages = listOfNotNull(state.side1.page, state.side2.page)
        if (activePages.any { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }) {
            lens.mergeCurrentOcrPages()
        } else if (state.rawText.isNotBlank()) {
            val reparsed = lens.parseLensText(state.rawText)
            lens._lensState.update { cur ->
                val next = if (preserveManualWhenBlank) {
                    reparsed.copy(
                        roaster = reparsed.roaster.ifBlank { cur.parsedResult.roaster },
                        name = reparsed.name.ifBlank { cur.parsedResult.name },
                        originCountry = reparsed.originCountry.ifBlank { cur.parsedResult.originCountry },
                        originZone = reparsed.originZone.ifBlank { cur.parsedResult.originZone },
                        farm = reparsed.farm.ifBlank { cur.parsedResult.farm },
                        origin = reparsed.origin.ifBlank { cur.parsedResult.origin },
                        altitude = reparsed.altitude.ifBlank { cur.parsedResult.altitude },
                        process = reparsed.process.ifBlank { cur.parsedResult.process },
                        variety = reparsed.variety.ifBlank { cur.parsedResult.variety },
                        roastLevel = reparsed.roastLevel.ifBlank { cur.parsedResult.roastLevel },
                        notes = reparsed.notes.ifBlank { cur.parsedResult.notes },
                        dose = reparsed.dose.ifBlank { cur.parsedResult.dose },
                        yieldMl = reparsed.yieldMl.ifBlank { cur.parsedResult.yieldMl },
                        time = reparsed.time.ifBlank { cur.parsedResult.time },
                        grindSetting = reparsed.grindSetting.ifBlank { cur.parsedResult.grindSetting },
                        waterTemp = reparsed.waterTemp.ifBlank { cur.parsedResult.waterTemp }
                    )
                } else {
                    reparsed
                }
                cur.copy(parsedResult = next)
            }
        }
    }

    fun setLensMode(mode: LensMode) {
        lens._lensState.update { cur ->
            var nextResult = cur.parsedResult
            var nextSelectedId = cur.selectedCoffeeId
            if (mode == LensMode.UPDATE_EXISTING) {
                val chosen = (nextSelectedId?.let { id -> env.allCoffees.value.find { it.coffee.id == id } })
                    ?: env.allCoffees.value.firstOrNull()
                if (chosen != null) {
                    nextSelectedId = chosen.coffee.id
                    nextResult = applyCoffeeToParsedResult(
                        chosen,
                        cur.parsedResult,
                        overwriteIdentity = cur.parsedResult.name.isBlank() && cur.parsedResult.roaster.isBlank()
                    )
                }
            }
            cur.copy(mode = mode, selectedCoffeeId = nextSelectedId, parsedResult = nextResult)
        }
    }

    fun setSelectedLensCoffee(coffeeId: String) {
        lens._lensState.update { cur ->
            val chosen = env.allCoffees.value.find { it.coffee.id == coffeeId }
            val nextResult = if (chosen != null) {
                applyCoffeeToParsedResult(chosen, cur.parsedResult, overwriteIdentity = true)
            } else cur.parsedResult
            cur.copy(selectedCoffeeId = coffeeId, parsedResult = nextResult)
        }
    }

    fun updateLensRawText(rawText: String) {
        val parsed = lens.parseLensText(rawText)
        lens._lensState.update { cur ->
            cur.copy(rawText = rawText, parsedResult = parsed, scanStatusMessage = null, scanErrorDetail = null)
        }
    }

    fun updateLensParsedResult(transform: (ParsedLensResult) -> ParsedLensResult) {
        lens._lensState.update { cur ->
            cur.copy(parsedResult = transform(cur.parsedResult))
        }
    }

    fun applyLiveCameraPage(page: OcrScanPage) {
        try {
            val knownRoasters = lens.knownRoasterNamesSnapshot()
            val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(env.application)
            val parsed = CoffeeLensParser.parsePages(
                pages = listOf(page),
                knownRoasters = knownRoasters,
                existingCoffees = env.allCoffees.value,
                preferredRecipeOrder = preferredOrder,
                customModel = lens.customLabelModel
            )
            lens._lensState.update { cur ->
                val preservedUrl = parsed.passportUrl.ifBlank {
                    CoffeeLensParser.normalizeValidHttpUrl(page.barcodeUrl)
                        .ifBlank { cur.parsedResult.passportUrl }
                }
                val nextParsed = if (preservedUrl != parsed.passportUrl) {
                    parsed.copy(passportUrl = preservedUrl)
                } else parsed
                cur.copy(rawText = page.text, parsedResult = nextParsed)
            }
        } catch (t: Throwable) {
            Log.w("CoffeeViewModel", "Live camera OCR page parse error", t)
        }
    }

    fun swapAmbiguousRecipeOrder() {
        lens._lensState.update { cur ->
            val alts = cur.parsedResult.recipeAlternatives
            if (alts.size <= 1) return@update cur
            val currentIdx = alts.indexOfFirst { it.orderLabel == cur.parsedResult.recipeAppliedOrder }
            val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % alts.size
            val chosen = alts[nextIdx]
            BrewRecipeOrderPrefs.savePreferredOrder(env.application, chosen.fieldsOrder)
            cur.copy(
                parsedResult = cur.parsedResult.copy(
                    dose = chosen.dose,
                    grindSetting = chosen.grind,
                    yieldMl = chosen.yieldMl,
                    time = chosen.time,
                    recipeAppliedOrder = chosen.orderLabel,
                    recipeNeedsCheck = true
                )
            )
        }
    }

    fun addCoffeeFromLens(result: ParsedLensResult) {
        env.rememberEquipmentUsed(result.grinder, result.machine)
        env.scope.launch(lens.lensExceptionHandler) {
            try {
                env.saveState.value = "saving…"
                val targetCoffeeId = env.repository.upsertCoffeeFromLens(result)
                val savedCustom = if (result.originCountry.isNotBlank() && result.originZone.isNotBlank()) {
                    env.repository.addCustomRegion(result.originCountry, result.originZone)
                } else null
                env.executeFirebaseSync { uid ->
                    env.database.coffeeDao().getCoffeeById(targetCoffeeId)?.let { cwr ->
                        env.firestoreRepo?.saveCoffee(uid, cwr.coffee)
                        cwr.recipes.forEach { r -> env.firestoreRepo?.saveRecipe(uid, r, cwr.coffee, env.currentAuthorName) }
                    }
                    savedCustom?.let { env.firestoreRepo?.saveCustomRegion(uid, it) }
                }
                lens.releaseLensCameraOnDismiss()
                env.saveState.value = "saved"
                env.isLensOpen.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("CoffeeViewModel", "Error adding coffee from Lens", t)
                env.saveState.value = "error"
            }
        }
    }

    fun updateCoffeeFromLens(coffeeId: String, result: ParsedLensResult) {
        env.rememberEquipmentUsed(result.grinder, result.machine)
        env.scope.launch(lens.lensExceptionHandler) {
            try {
                env.saveState.value = "saving…"
                val updatedCwr = env.repository.updateCoffeeFromLens(coffeeId, result)
                if (updatedCwr == null) {
                    env.saveState.value = "error"
                    env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage("Selected coffee could not be found", coffeeId))
                    return@launch
                }
                val savedCustom = if (result.originCountry.isNotBlank() && result.originZone.isNotBlank()) {
                    env.repository.addCustomRegion(result.originCountry, result.originZone)
                } else null

                env.executeFirebaseSync { uid ->
                    env.firestoreRepo?.saveCoffee(uid, updatedCwr.coffee)
                    updatedCwr.recipes.forEach { r ->
                        env.firestoreRepo?.saveRecipe(uid, r, updatedCwr.coffee, env.currentAuthorName)
                    }
                    savedCustom?.let { env.firestoreRepo?.saveCustomRegion(uid, it) }
                }

                env.stopwatchFeedback.tryEmit(
                    StopwatchSaveFeedback.InfoMessage("Coffee & recipe updated successfully", coffeeId)
                )

                lens.releaseLensCameraOnDismiss()
                env.saveState.value = "saved"
                env.isLensOpen.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("CoffeeViewModel", "Error updating coffee from Lens", t)
                env.saveState.value = "error"
                env.stopwatchFeedback.tryEmit(
                    StopwatchSaveFeedback.InfoMessage(t.localizedMessage ?: "Failed to update coffee from lens", coffeeId)
                )
            }
        }
    }
}
