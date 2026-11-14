package com.example.data.lens

import android.graphics.Bitmap
import android.util.Log
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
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
    private const val MODEL_NAME = "gemini-3.8-flash"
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
                "roaster" to Schema.string(
                    description = "Roaster name only if clearly written in text on the bag (never guess from an unlabeled symbol/single-letter logo). Empty string if not found."
                ),
                "name" to Schema.string(
                    description = "Coffee/lot name cleanly formatted (e.g. 'Aroresa'). Empty string if not visible."
                ),
                "country" to Schema.string(
                    description = "Origin country translated to canonical English (e.g. 'Ethiopia', 'Colombia'). Empty string if not visible."
                ),
                "region" to Schema.string(
                    description = "Origin region/zone (e.g. 'Sidama' or 'Huila, Pitalito'). Empty string if not visible."
                ),
                "altitude" to Schema.string(
                    description = "Altitude range or meters (e.g. '1800-2200m'). Empty string if not visible."
                ),
                "producer" to Schema.string(
                    description = "Farm, estate, grower, or producer (e.g. 'Smallholder Farmers', 'Finca Las Marias'). Empty string if not visible."
                ),
                "process" to Schema.string(
                    description = "Processing method translated to English ONLY if listed as process/processing/procesare or standalone process tag (never taken from flavor notes). Empty string if missing."
                ),
                "variety" to Schema.string(
                    description = "Coffee variety/cultivar (e.g. 'Heirloom', 'Pink Bourbon', 'SL28, SL34'). Empty string if not visible."
                ),
                "notes" to Schema.string(
                    description = "Tasting/flavor notes translated to clean English, comma-separated (e.g. 'Papaya, Passion fruit, Grapefruit'). Empty string if not visible."
                ),
                "roast" to Schema.string(
                    description = "Roast profile ONLY if clearly indicated or marked (e.g. filled dot/highlight/circle next to 'Filter', 'Espresso', or 'Omni'). Empty string if unmarked or missing."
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

        val roasterHint = if (knownRoasters.isNotEmpty()) {
            "Known roasters in the user's library (match ONLY if the roaster's name actually appears printed on the bag; if only a monogram/G logo is drawn without the roaster word, leave 'roaster' empty): ${knownRoasters.joinToString(", ")}."
        } else {
            "If the roaster's full name is not printed on the bag (e.g., only a monogram logo), leave 'roaster' as \"\"."
        }

        val prompt = """
            You are a precision specialty coffee bag OCR and handwriting extractor.
            Examine all attached images (front and/or back of the same coffee bag, any language).
            Read printed label fields AND any handwritten pen numbers written on the bag (even when overlapping printed background text).

            STRICT RULES:
            1. Extract ONLY what is visibly present on the label(s). Never guess or invent missing values. Use "" for any field not visible.
            2. Handwritten or printed brew recipe numbers MUST fall strictly within these ranges (ignore bag net weights like 250g, 500g, 1000g, dates, or barcodes):
               - dose: 17.0 to 20.0 (grams)
               - yieldMl: 35.0 to 40.0 (ml)
               - time: 22 to 40 (seconds)
               - grindSetting: 0.1 to 30.0
               Note: Handwritten decimals sometimes use comma ',' (convert to dot '.'), and slash tuples like "18.2 / 6.8 / 40ml / 30 sec" mean dose=18.2, grindSetting=6.8, yieldMl=40, time=30.
            3. Multi-language labels (English, Romanian, Italian, Spanish, French, German, Portuguese, etc.): translate 'country', 'process', 'variety', and tasting 'notes' to canonical English.
            4. 'process': ONLY extract from an explicit Process/Procesare/Lavorazione/Proceso/Traitement/Aufbereitung field or standalone process label. NEVER infer 'Honey', 'Natural', or 'Dry' from flavor notes!
            5. 'roast': Check visual roast profile indicators (filled circle ●, dot, checkmark, highlight) among Filter / Espresso / Omni. Return "Filter", "Espresso", or "Omni" ONLY if one option is visibly marked/selected; otherwise "".
            6. $roasterHint
            7. If country and subregions appear together like "Ethiopia" + "Sidama, Aroresa", put country="Ethiopia" and region="Sidama" (or "Sidama, Aroresa" if not the bag name). If name has a slight OCR spelling variant like "AROROESA" when region shows "Aroresa", return clean name="Aroresa".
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
            GeminiVisionOutcome.Failure("Gemini Vision timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini Vision extraction failed", e)
            GeminiVisionOutcome.Failure(e.localizedMessage ?: "Gemini Vision error")
        }
    }

    /**
     * Parses strict structured JSON returned by Gemini Vision, validating numeric bounds and canonicalizing fields.
     */
    fun parseStrictJson(jsonString: String): ParsedLensResult {
        val json = JSONObject(jsonString)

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

        val roaster = cleanStr("roaster")
        val name = cleanStr("name")
        val rawCountry = cleanStr("country")
        val rawRegion = cleanStr("region")
        val (canonicalCountry, canonicalRegion) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawRegion)
        val altitude = formatAltitudeIfPresent(cleanStr("altitude"))
        val producer = cleanStr("producer")

        val rawProcess = cleanStr("process")
        val canonicalProcess = if (rawProcess.isNotBlank()) {
            LabelLanguageDictionary.translateProcess(rawProcess).ifBlank { rawProcess }
        } else ""

        val rawVariety = cleanStr("variety")
        val canonicalVariety = if (rawVariety.isNotBlank()) {
            val translated = LabelLanguageDictionary.translateVariety(rawVariety)
            CoffeeVarietyManager.standardizeVariety(translated, null).ifBlank { translated }
        } else ""

        val rawNotes = cleanStr("notes")
        val canonicalNotes = if (rawNotes.isNotBlank()) {
            LabelLanguageDictionary.translateNotesToEnglish(rawNotes)
        } else ""

        val rawRoast = cleanStr("roast")
        val canonicalRoast = when (LabelLanguageDictionary.normalizeHeaderToken(rawRoast)) {
            "filter", "filtru", "filtro", "filtre", "filterkaffee", "coado" -> "Filter"
            "espresso" -> "Espresso"
            "omni", "omni roast", "omniroast" -> "Omni"
            else -> ""
        }

        val origin = when {
            canonicalCountry.isNotBlank() && canonicalRegion.isNotBlank() -> "$canonicalCountry · $canonicalRegion"
            canonicalCountry.isNotBlank() && producer.isNotBlank() -> "$canonicalCountry · $producer"
            else -> canonicalCountry.ifBlank { canonicalRegion }
        }

        return ParsedLensResult(
            roaster = roaster,
            name = name,
            originCountry = canonicalCountry,
            originZone = canonicalRegion,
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
            roast = canonicalRoast
        )
    }

    private fun validateRangeNumber(raw: String, minVal: Double, maxVal: Double): String {
        if (raw.isBlank()) return ""
        val cleaned = raw
            .replace(",", ".")
            .replace(Regex("""[^\d.]"""), "")
            .trim('.')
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
