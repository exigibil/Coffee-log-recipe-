package com.example.data.lens

import android.graphics.Bitmap
import android.util.Log
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.TempUnitHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

sealed interface GeminiVisionOutcome {
    data class Success(val result: ParsedLensResult) : GeminiVisionOutcome
    data class Failure(val errorMessage: String) : GeminiVisionOutcome
}

/**
 * Multimodal Gemini Vision scanner powered by Firebase AI Logic (`Firebase.ai` + App Check).
 * No client-side Gemini API key is ever bundled or stored in source or `.env`.
 */
object CoffeeLensGeminiScanner {

    private const val TAG = "CoffeeLensGemini"
    const val MODEL_NAME = "gemini-3.8-flash"
    private const val TIMEOUT_MS = 60_000L

    private val lensSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "dose" to Schema.string(
                    description = "Coffee dose in grams strictly in range 17.0-20.0 (e.g. '18.2'). Ignore bag weight like 250g/500g/1000g. Empty string if not visible."
                ),
                "yieldMl" to Schema.string(
                    description = "Espresso liquid yield in ml strictly in range 35.0-40.0 (e.g. '40'). Empty string if not visible."
                ),
                "time" to Schema.string(
                    description = "Brew/extraction time in seconds strictly in range 22-40 (e.g. '30'). Empty string if not visible."
                ),
                "grindSetting" to Schema.string(
                    description = "Grind size/setting strictly in range 0.1-30.0 (e.g. '6.8'). Empty string if not visible."
                ),
                "waterTemp" to Schema.string(
                    description = "Water brewing temperature in Celsius (e.g. '93°C', range 80-100°C). Convert Kelvin or Fahrenheit if labeled with unit. NEVER use SCA score like 'Scor SCA 86'. Empty string if missing."
                ),
                "roaster" to Schema.string(
                    description = "Roaster brand name ONLY if literally written in text (even vertically/rotated 90 degrees) or clearly named by a printed domain (e.g. www.evoque.coffee -> 'Evoque'). If only an unlabeled monogram/icon logo (e.g. a circled 'G') is shown, return \"\". NEVER guess a roaster name."
                ),
                "name" to Schema.string(
                    description = "Dedicated coffee/lot name if printed (NEVER roaster, 'Coffee Roasters', 'Coffee Rosters', 'EXPLORE', slash recipe codes like '6e/G8 éxPLORE', or '100% Arabica'). If no separate lot name is printed, use the printed region name (or translated origin if written together). Empty string if neither exists."
                ),
                "country" to Schema.string(
                    description = "Origin country translated to canonical English (e.g. 'Ethiopia', 'Colombia', 'Rwanda'). Empty string if not visible."
                ),
                "region" to Schema.string(
                    description = "Exact origin region/zone visibly printed on label (e.g. 'Sidama', 'Gisagara'). NEVER invent extra district words not printed on the bag. Empty string if not visible."
                ),
                "altitude" to Schema.string(
                    description = "Altitude range or meters literally printed on bag (e.g. '1600-1800m', '2000m'). Never guess from country knowledge. Empty string if not visible."
                ),
                "producer" to Schema.string(
                    description = "Farm, estate, grower, or producer (e.g. 'Smallholder Farmers', 'Testi Coffee', 'Finca Las Marias'). Empty string if not visible."
                ),
                "process" to Schema.string(
                    description = "Processing method translated to English ONLY if listed as process/processing/procesare or standalone process tag (never taken from flavor notes). Empty string if missing."
                ),
                "variety" to Schema.string(
                    description = "Coffee variety/cultivar (e.g. 'Heirloom', 'Pink Bourbon', 'Red Bourbon'). Never return '100% Arabica' as variety. Empty string if not visible."
                ),
                "notes" to Schema.string(
                    description = "Tasting/flavor notes translated to clean English, comma-separated (e.g. 'Tropical fruits, strawberries, bergamot'). Empty string if not visible."
                ),
                "roast" to Schema.string(
                    description = "Brew/roast profile ONLY: 'Espresso', 'Filter', 'Moka pot', 'Ibrik', or 'Omni' when clearly selected/marked or singly printed. Empty string if unmarked or missing. NEVER put 'Light', 'Medium', or 'Dark' here."
                ),
                "roastLevel" to Schema.string(
                    description = "Roast degree/level if printed (e.g. 'Light', 'Medium', 'Dark' from 'Medium Roast' / 'Tip de prăjire: Medium Roast'). Empty string if not visible."
                )
            )
        )
    }

    private val visionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = lensSchema
                temperature = 0.0f
            }
        )
    }

    suspend fun extractFromImages(
        bitmaps: List<Bitmap>,
        knownRoasters: List<String> = emptyList()
    ): GeminiVisionOutcome {
        val validBitmaps = bitmaps.filter { !it.isRecycled && it.width > 0 && it.height > 0 }.take(2)
        if (validBitmaps.isEmpty()) {
            return GeminiVisionOutcome.Failure("No valid image frames available")
        }

        val roasterHint = "STRICT ROASTER RULE: Only extract 'roaster' when the roaster's brand word or website domain is literally printed in text on the bag (never infer or guess a roaster such as 'Arusha' or 'Guido' from a coffee name, origin, or an unlabeled monogram/icon logo like (G)). If no roaster text/domain is printed, 'roaster' MUST be \"\"."

        val prompt = """
            You are a precision specialty coffee bag OCR and handwriting extractor.
            Examine all attached images (front and/or back of the same coffee bag, any language, including rotated 90° text).
            Read printed label fields AND any handwritten pen numbers written on the bag (even when overlapping printed background text).

            STRICT RULES:
            1. Extract ONLY what is visibly present on the label(s). Never invent or guess unprinted words (e.g. do NOT expand "Rwanda Gisagara" into unprinted subdistricts). Use "" for any field not visible.
            2. CAREFULLY inspect the entire bag (corners, blank areas, margins, over printed text) for ANY handwritten pen/marker brew recipe numbers! Handwritten brew numbers MUST fall strictly within these ranges (ignore bag weights like 250g/500g/1000g, SCA scores like "Scor SCA 86", dates, altitudes, or EAN barcodes):
               - dose: 17.0 to 20.0 (grams)
               - yieldMl: 35.0 to 40.0 (ml)
               - time: 22 to 40 (seconds)
               - grindSetting: 0.1 to 30.0
               Note: Handwritten numbers may appear in ANY order, separated by '/', '-', spaces, commas, or newlines, with or without units (`g`, `ml`, `s`/`sec`), and decimals may use comma ',' (convert to '.'). Examples: "18,2/7/30/40ml" or "18.2  7  30  40" -> dose=18.2, grindSetting=7, time=30, yieldMl=40. Copy every readable handwritten value into its JSON field!
            3. Roaster: NEVER output generic phrases like "Coffee Roasters", "Coffee Rosters", "Roasters", "Roastery", "Specialty Coffee", or "Coffee Co". Find the adjacent brand word (even rotated 90°, e.g. "evoque COFFEE ROASTERS" -> "Evoque"). Domain names (www.evoque.coffee -> "Evoque") also identify roasters; "Cafeo Direct"/"www.cafeo.ro" is Morra Origini. NEVER match roaster from an unlabeled logo or origin similarity.
            4. Coffee Name: Use a real lot/product name if present (e.g. "ARORESA", "Bombe", "Helsar de Zarcero"). NEVER use the roaster name, "Coffee Roasters", "Coffee Rosters", "EXPLORE", "6e/G8 éxPLORE", domain, "100% Arabica", or "Scor SCA 86". If no separate lot name exists, fall back to the printed region name (e.g. "Sidama", or "Rwanda Gisagara" / "Ethiopia Sidamo Bombe" when written as an origin line).
            5. Multi-language labels (EN/RO/IT/ES/FR/DE/PT): translate 'country', 'process', 'variety', and 'notes' to canonical English. 'process' ONLY from explicit process field/tag, never from flavor notes. Never put "100% Arabica" in 'variety'.
            6. 'roast': ONLY return "Espresso", "Filter", "Moka pot", "Ibrik", or "Omni" when visibly marked (filled dot ●, checkmark) or singly printed (e.g. "ESPRESSO"). Leave "" if multiple unmarked options or missing. Put "Light"/"Medium"/"Dark" roast degrees (e.g. "Medium Roast") in 'roastLevel', NEVER in 'roast'.
            7. $roasterHint
            8. Ignore EAN/UPC barcodes completely; only read URLs from text/QR context.
            9. Completely IGNORE roast dates, best-before dates, and packaging dates (e.g. "Roast Date", "Roasted on", "Data prajirii", "Prajita la", "22.09.2026", "18/09/26", "19 Oct 2026"). Never copy roast dates into 'name', 'notes', 'roastLevel', 'waterTemp', or recipe numbers.
        """.trimIndent()

        return try {
            val response = withTimeout(TIMEOUT_MS) {
                visionModel.generateContent(
                    content {
                        validBitmaps.forEach { image(it) }
                        text(prompt)
                    }
                )
            }
            val jsonText = response.text?.trim().orEmpty()
            if (jsonText.isBlank()) {
                Log.w(TAG, "Gemini Vision returned empty response")
                GeminiVisionOutcome.Failure("Gemini Vision returned empty response")
            } else {
                Log.d(TAG, "Gemini Vision JSON received (${jsonText.length} chars)")
                val parsed = parseStrictJson(jsonText)
                GeminiVisionOutcome.Success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini Vision request timed out after ${TIMEOUT_MS}ms", e)
            GeminiVisionOutcome.Failure("Gemini Vision timed out — offline OCR active")
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Gemini Vision extraction failed", t)
            GeminiVisionOutcome.Failure(formatReadableAiError(t))
        }
    }

    internal fun formatReadableAiError(t: Throwable): String {
        val msg = t.localizedMessage.orEmpty()
        val causeMsg = t.cause?.localizedMessage.orEmpty()
        val combined = "$msg $causeMsg"
        return when {
            t is java.net.UnknownHostException ||
                t is java.net.ConnectException ||
                t is java.net.SocketTimeoutException ||
                combined.contains("unable to resolve host", ignoreCase = true) ||
                combined.contains("network", ignoreCase = true) ||
                combined.contains("failed to connect", ignoreCase = true) ->
                "No internet connection — using offline OCR"
            combined.contains("403", ignoreCase = true) ||
                combined.contains("app check", ignoreCase = true) ||
                combined.contains("appcheck", ignoreCase = true) ||
                combined.contains("attestation", ignoreCase = true) ->
                "App Check attestation unavailable — using offline OCR"
            combined.contains("404", ignoreCase = true) ||
                combined.contains("not found", ignoreCase = true) ||
                combined.contains("model", ignoreCase = true) && combined.contains("unsupported", ignoreCase = true) ->
                "Gemini model ($MODEL_NAME) unavailable — using offline OCR"
            msg.isNotBlank() -> msg
            else -> t.javaClass.simpleName
        }
    }

    fun parseStrictJson(jsonString: String): ParsedLensResult {
        val cleanedJson = jsonString.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val json = JSONObject(cleanedJson)

        fun cleanStr(key: String): String {
            val v = json.optString(key, "").trim()
            return if (v.equals("null", ignoreCase = true) || v == "—" || v == "-") "" else v
        }

        val rawDose = cleanStr("dose")
        val rawYield = cleanStr("yieldMl")
        val rawTime = cleanStr("time")
        val rawGrind = cleanStr("grindSetting")

        val validDose = validateRangeNumber(rawDose, 17.0, 20.0)
        val validYield = validateRangeNumber(rawYield, 35.0, 40.0)
        val validTime = validateRangeNumber(rawTime, 22.0, 40.0)
        val validGrind = validateRangeNumber(rawGrind, 0.1, 30.0)
        val validTemp = TempUnitHelper.parseLabelTemperatureToCelsius(cleanStr("waterTemp"), hasTempHeader = true)

        val rawRoaster = cleanStr("roaster")
        val roaster = if (LabelLanguageDictionary.isGenericRoasterPhrase(rawRoaster)) {
            ""
        } else {
            val stripped = LabelLanguageDictionary.stripGenericRoasterSuffix(rawRoaster)
            if (stripped.isBlank()) "" else LabelLanguageDictionary.titleCaseBrand(stripped)
        }

        val rawName = cleanStr("name")
        val normRawName = com.example.util.SearchUtils.normalize(rawName)
        val hasExploreSlashNoise = normRawName.split(" ").contains("explore") ||
            (rawName.contains('/') && rawName.contains(Regex("""\d"""))) ||
            Regex("""\d+\p{L}+|\p{L}+\d+""").findAll(rawName).count() >= 2
        val name = if (rawName.contains("100% arabica", ignoreCase = true) ||
            LabelLanguageDictionary.containsGenericRoasterPhrase(rawName) ||
            (roaster.isNotBlank() && rawName.equals(roaster, ignoreCase = true)) ||
            rawName.contains("scor sca", ignoreCase = true) ||
            hasExploreSlashNoise
        ) {
            ""
        } else {
            rawName
        }

        val rawCountry = cleanStr("country")
        val rawRegion = cleanStr("region")
        val (canonicalCountry, resolvedZone) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawRegion)
        val finalZone = if (resolvedZone.isNotBlank()) {
            resolvedZone
        } else if (canonicalCountry.isNotBlank() && CoffeeCountries.isValidCustomPlaceName(rawRegion)) {
            // Keep clean single-region name (registration happens safely when verified against printed text in merge)
            CoffeeCountries.cleanTitleCasePlace(rawRegion)
        } else {
            ""
        }

        val altitude = formatAltitudeIfPresent(cleanStr("altitude"))
        val producer = cleanStr("producer")

        val rawProcess = cleanStr("process")
        val canonicalProcess = if (rawProcess.isNotBlank()) {
            LabelLanguageDictionary.translateProcess(rawProcess).ifBlank { rawProcess }
        } else ""

        val rawVariety = cleanStr("variety")
        val canonicalVariety = if (rawVariety.isNotBlank() && !rawVariety.contains("arabica", ignoreCase = true)) {
            val translated = LabelLanguageDictionary.translateVariety(rawVariety)
            CoffeeVarietyManager.standardizeVariety(translated, null).ifBlank { translated }
        } else ""

        val rawNotes = cleanStr("notes")
        val canonicalNotes = if (rawNotes.isNotBlank()) {
            LabelLanguageDictionary.translateNotesToEnglish(rawNotes)
        } else ""

        val rawRoast = cleanStr("roast")
        val canonicalRoast = LabelLanguageDictionary.translateRoast(rawRoast)

        val rawRoastLevel = cleanStr("roastLevel")
        val canonicalRoastLevel = LabelLanguageDictionary.translateRoastLevel(rawRoastLevel)
            .ifBlank {
                // If model mistakenly put Light/Medium/Dark inside roast, recover it into roastLevel
                LabelLanguageDictionary.translateRoastLevel(rawRoast)
            }

        val origin = when {
            canonicalCountry.isNotBlank() && finalZone.isNotBlank() -> "$canonicalCountry · $finalZone"
            canonicalCountry.isNotBlank() && producer.isNotBlank() -> "$canonicalCountry · $producer"
            else -> canonicalCountry.ifBlank { finalZone }
        }

        return ParsedLensResult(
            roaster = roaster,
            name = name,
            originCountry = canonicalCountry,
            originZone = finalZone,
            farm = producer,
            altitude = altitude,
            origin = origin,
            process = canonicalProcess,
            variety = canonicalVariety,
            notes = canonicalNotes,
            dose = validDose,
            yieldMl = validYield,
            time = validTime,
            grindSetting = validGrind,
            waterTemp = validTemp,
            roast = canonicalRoast,
            roastLevel = canonicalRoastLevel
        )
    }

    private fun validateRangeNumber(raw: String, minVal: Double, maxVal: Double): String {
        if (raw.isBlank()) return ""
        val firstNum = Regex("""\d{1,3}(?:[.,]\d{1,2})?""").find(raw)?.value ?: return ""
        val cleaned = firstNum.replace(",", ".").trim('.')
        val num = cleaned.toDoubleOrNull() ?: return ""
        if (num < minVal || num > maxVal) return ""
        return if (num % 1.0 == 0.0 && !cleaned.contains('.')) {
            num.toInt().toString()
        } else {
            cleaned
        }
    }

    private fun formatAltitudeIfPresent(raw: String): String {
        if (raw.isBlank()) return ""
        val (extracted, _) = com.example.util.CoffeeDataScanner.extractAltitude(raw)
        return extracted.ifBlank { raw.trim() }
    }
}
