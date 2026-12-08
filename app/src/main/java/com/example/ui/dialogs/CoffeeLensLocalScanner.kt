package com.example.ui.dialogs

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.CameraHelper
import kotlinx.coroutines.CancellationException

@Composable
internal fun LensDialogTitle() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CameraAlt,
            contentDescription = null,
            tint = CoffeePrimary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = "Coffee Lens Scanner",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
            Text(
                text = "Scan label to add new or update existing coffee",
                fontSize = 11.sp,
                color = CoffeeTextSecondary
            )
        }
    }
}

internal fun mergeCoffeeIntoParsedResult(
    current: ParsedLensResult,
    cwr: CoffeeWithRecipes,
    overwriteIdentity: Boolean,
    overwriteRecipeFromCoffee: Boolean = false,
    scannedBaseline: ParsedLensResult? = null,
    preferredGrinder: String = "",
    preferredMachine: String = ""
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
    fun pickIdentity(coffeeVal: String, currentVal: String, scanVal: String): String =
        if (overwriteIdentity) coffeeVal.ifBlank { scanVal } else currentVal.ifBlank { coffeeVal }

    fun pickRecipeParam(recipeVal: String?, currentVal: String, scanVal: String): String =
        if (overwriteRecipeFromCoffee) scanVal.ifBlank { recipeVal.orEmpty() }
        else currentVal.ifBlank { recipeVal.orEmpty() }

    val resolvedGrinder = if (overwriteRecipeFromCoffee) {
        scannedBaseline?.grinder.orEmpty().ifBlank { r?.grinder.orEmpty() }.ifBlank { preferredGrinder }
    } else {
        current.grinder.ifBlank { r?.grinder.orEmpty() }
    }
    val resolvedMachine = if (overwriteRecipeFromCoffee) {
        scannedBaseline?.machine.orEmpty().ifBlank { r?.machine.orEmpty() }.ifBlank { preferredMachine }
    } else {
        current.machine.ifBlank { r?.machine.orEmpty() }
    }
    val resolvedGrinderType = if (overwriteRecipeFromCoffee) {
        val scanType = scannedBaseline?.grinderType.orEmpty()
        if (scanType.isNotBlank() && !scanType.equals("Original", ignoreCase = true)) scanType
        else r?.grinderType.orEmpty().ifBlank { "Original" }
    } else {
        if (!current.grinderType.equals("Original", ignoreCase = true) && current.grinderType.isNotBlank()) {
            current.grinderType
        } else {
            r?.grinderType.orEmpty().ifBlank { "Original" }
        }
    }

    return current.copy(
        roaster = pickIdentity(c.roaster, current.roaster, scannedBaseline?.roaster.orEmpty()),
        name = pickIdentity(c.name, current.name, scannedBaseline?.name.orEmpty()),
        originCountry = pickIdentity(country, current.originCountry, scannedBaseline?.originCountry.orEmpty()),
        originZone = pickIdentity(zone, current.originZone, scannedBaseline?.originZone.orEmpty()),
        farm = pickIdentity(c.farm, current.farm, scannedBaseline?.farm.orEmpty()),
        altitude = pickIdentity(alt, current.altitude, scannedBaseline?.altitude.orEmpty()),
        origin = pickIdentity(fullOrigin, current.origin, scannedBaseline?.origin.orEmpty()),
        process = pickIdentity(c.process, current.process, scannedBaseline?.process.orEmpty()),
        variety = pickIdentity(c.variety, current.variety, scannedBaseline?.variety.orEmpty()),
        notes = pickIdentity(c.notes, current.notes, scannedBaseline?.notes.orEmpty()),
        roastLevel = pickIdentity(c.roastLevel, current.roastLevel, scannedBaseline?.roastLevel.orEmpty()),
        dose = pickRecipeParam(r?.dose, current.dose, scannedBaseline?.dose.orEmpty()),
        yieldMl = pickRecipeParam(r?.yieldMl, current.yieldMl, scannedBaseline?.yieldMl.orEmpty()),
        time = pickRecipeParam(r?.time, current.time, scannedBaseline?.time.orEmpty()),
        grindSetting = pickRecipeParam(r?.grindSetting, current.grindSetting, scannedBaseline?.grindSetting.orEmpty()),
        waterTemp = pickRecipeParam(r?.waterTemp, current.waterTemp, scannedBaseline?.waterTemp.orEmpty()),
        grinder = resolvedGrinder,
        grinderType = resolvedGrinderType,
        grinderUpgrade = pickRecipeParam(r?.grinderUpgrade, current.grinderUpgrade, scannedBaseline?.grinderUpgrade.orEmpty()),
        machine = resolvedMachine,
        roast = pickRecipeParam(r?.roast, current.roast, scannedBaseline?.roast.orEmpty()),
        passportUrl = if (overwriteIdentity) {
            c.digitalPassportUrl.ifBlank { scannedBaseline?.passportUrl.orEmpty() }
        } else {
            current.passportUrl.ifBlank { c.digitalPassportUrl }
        }
    )
}

internal suspend fun runLocalPhotoScan(
    context: Context,
    cameraHelper: CameraHelper,
    uris: List<Uri>,
    knownRoasterNames: List<String>,
    allCoffees: List<CoffeeWithRecipes>,
    onRawText: (String) -> Unit,
    onParsed: (ParsedLensResult) -> Unit,
    onStatus: (String?) -> Unit,
    onError: (String?) -> Unit,
    onDone: () -> Unit
) {
    val pages = mutableListOf<OcrScanPage>()
    val uprightBitmaps = mutableListOf<Bitmap>()
    var foundBarcodeUrl = ""
    var photoDecodeFailureCount = 0
    var reportedScanError: String? = null

    try {
        for ((idx, uri) in uris.withIndex()) {
            try {
                val scanned = cameraHelper.scanPageAndBitmapFromUriAwait(uri)
                if (scanned.errorMessage != null && reportedScanError == null) {
                    reportedScanError = scanned.errorMessage
                }
                if (scanned.uprightBitmap != null) uprightBitmaps.add(scanned.uprightBitmap)
                else photoDecodeFailureCount++
                if (scanned.page.text.isNotBlank() || scanned.page.barcodeUrl.isNotBlank()) {
                    pages.add(scanned.page)
                }
                if (scanned.page.barcodeUrl.isNotBlank() && foundBarcodeUrl.isBlank()) {
                    foundBarcodeUrl = scanned.page.barcodeUrl
                }
            } catch (e: CancellationException) {
                throw e
            } catch (oom: OutOfMemoryError) {
                photoDecodeFailureCount++
                reportedScanError = CameraHelper.PHOTO_SCAN_OOM_ERROR
                Log.e("CoffeeLensDialog", "OutOfMemoryError scanning photo #${idx + 1} ($uri)", oom)
            } catch (t: Throwable) {
                photoDecodeFailureCount++
                Log.e("CoffeeLensDialog", "Exception scanning photo #${idx + 1} ($uri)", t)
            }
        }

        val combinedText = pages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        onRawText(combinedText)

        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(context)
        val localModel = CoffeeLabelCustomModel.getInstance(context)
        val offlineParsed = if (pages.isNotEmpty()) {
            CoffeeLensParser.parsePages(
                pages = pages,
                knownRoasters = knownRoasterNames,
                existingCoffees = allCoffees,
                preferredRecipeOrder = preferredOrder,
                customModel = localModel
            ).let { res ->
                if (foundBarcodeUrl.isNotBlank() && res.passportUrl.isBlank()) res.copy(passportUrl = foundBarcodeUrl) else res
            }
        } else {
            ParsedLensResult(rawText = combinedText, passportUrl = foundBarcodeUrl)
        }

        var finalResult = offlineParsed
        if (finalResult.hasAnyDetectedData()) onParsed(finalResult)

        if (uprightBitmaps.isNotEmpty()) {
            onStatus("Analyzing handwriting & label with Gemini Vision…")
            when (val outcome = CoffeeLensGeminiScanner.extractFromImages(uprightBitmaps, knownRoasterNames)) {
                is GeminiVisionOutcome.Success -> {
                    finalResult = CoffeeLensParser.mergeGeminiAndOcr(
                        gemini = outcome.result,
                        ocr = offlineParsed,
                        rawText = combinedText,
                        barcodeUrl = foundBarcodeUrl,
                        preferredRecipeOrder = preferredOrder
                    )
                    onParsed(finalResult)
                    onStatus("Scanned ${uris.size} photo(s) with Gemini Vision + OCR ✓")
                }
                is GeminiVisionOutcome.Failure -> {
                    onParsed(finalResult)
                    if (finalResult.hasAnyDetectedData() || combinedText.isNotBlank()) {
                        onStatus("Offline OCR applied (${outcome.errorMessage})")
                    } else {
                        onStatus(null)
                        onError("No text detected. ${outcome.errorMessage}")
                    }
                }
            }
        } else if (finalResult.hasAnyDetectedData()) {
            onParsed(finalResult)
            onStatus("Offline OCR applied ✓")
        } else if (reportedScanError != null) {
            onStatus(null)
            onError(reportedScanError)
        } else if (photoDecodeFailureCount == uris.size) {
            onStatus(null)
            onError(CameraHelper.PHOTO_SCAN_OOM_ERROR)
        } else {
            onStatus(null)
            onError("OCR returned empty text for selected photo(s).")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: OutOfMemoryError) {
        onStatus(null)
        onError(CameraHelper.PHOTO_SCAN_OOM_ERROR)
    } catch (t: Throwable) {
        onStatus(null)
        onError(t.localizedMessage ?: t.javaClass.simpleName)
    } finally {
        uprightBitmaps.forEach { bmp ->
            try {
                if (!bmp.isRecycled) bmp.recycle()
            } catch (_: Throwable) {}
        }
        uprightBitmaps.clear()
        onDone()
    }
}

@Composable
fun SamplePresetChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(color = CoffeeBackground, shape = RoundedCornerShape(999.dp))
            .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = CoffeePrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
