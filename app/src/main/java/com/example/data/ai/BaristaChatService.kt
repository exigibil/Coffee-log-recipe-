package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.UUID

enum class BaristaChatRole {
    USER,
    MODEL
}

data class BaristaChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: BaristaChatRole,
    val text: String,
    val focusCoffeeLabel: String? = null,
    val hasAttachedPhoto: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface BaristaChatUiState {
    data object Idle : BaristaChatUiState
    data object Loading : BaristaChatUiState
    data class Streaming(val partialText: String) : BaristaChatUiState
    data class Error(val message: String) : BaristaChatUiState
}

object BaristaChatContextBuilder {

    fun buildContextSummary(
        allCoffees: List<CoffeeWithRecipes>,
        focusedCoffeeId: String?,
        equipment: EquipmentMemoryState,
        stopwatch: BrewStopwatchState,
        userQuery: String = ""
    ): String {
        val sb = StringBuilder()

        val grinder = equipment.preferredGrinder.ifBlank { "Not set" }
        val machine = equipment.preferredMachine.ifBlank { "Not set" }
        sb.appendLine("USER EQUIPMENT:")
        sb.appendLine("- Preferred Grinder: $grinder")
        sb.appendLine("- Preferred Espresso Machine / Brewer: $machine")

        sb.appendLine("\nACTIVE TIMER / RECENT ESPRESSO SHOTS:")
        val waterPpm = stopwatch.waterPpm.ifBlank { "Not measured" }
        sb.appendLine("- Current Stopwatch Water TDS: $waterPpm ppm")
        val draftYield = stopwatch.espressoActualYieldGrams.ifBlank { stopwatch.espressoYieldGrams }
        sb.appendLine(
            "- Current Draft (${stopwatch.brewType.name}): ${stopwatch.doseGrams}g in -> ${draftYield}g espresso / ${stopwatch.targetWaterGrams}ml filter target, target ${stopwatch.espressoTargetTimeSec}s, grind ${stopwatch.espressoGrindSize.ifBlank { "unset" }}"
        )
        val recentShots = stopwatch.espressoShots.take(5)
        if (recentShots.isEmpty()) {
            sb.appendLine("- Recorded Shot History: None yet")
        } else {
            recentShots.forEach { shot ->
                val sec = String.format(Locale.US, "%.1fs", shot.totalMs / 1000.0)
                val preInf = shot.firstDripMs?.let { String.format(Locale.US, "%.1fs pre-infusion", it / 1000.0) } ?: "no pre-infusion mark"
                val ppmTag = shot.waterPpm.takeIf { it.isNotBlank() }?.let { ", ${it}ppm" } ?: ""
                sb.appendLine(
                    "  * Shot #${shot.shotNumber}: ${shot.doseGrams}g -> ${shot.yieldGrams}g in $sec ($preInf), grind ${shot.grindSize.ifBlank { "-" }}$ppmTag"
                )
            }
        }

        val focusedCoffee = focusedCoffeeId?.let { id ->
            allCoffees.firstOrNull { it.coffee.id == id }
        }
        if (focusedCoffee != null) {
            sb.appendLine("\nFOCUSED COFFEE SELECTED BY USER:")
            appendCoffeeDetail(sb, focusedCoffee, maxRecipes = 6)
        }

        val matchedCoffees = searchMatchingCoffees(allCoffees, userQuery)
            .filter { focusedCoffee == null || it.coffee.id != focusedCoffee.coffee.id }
            .take(8)
        if (matchedCoffees.isNotEmpty()) {
            sb.appendLine("\nQUERY-MATCHED COFFEES & RECIPES FROM FULL LIBRARY (${matchedCoffees.size} match(es)):")
            matchedCoffees.forEach { cwr ->
                appendCoffeeDetail(sb, cwr, maxRecipes = 5)
            }
        }

        val matchedIds = matchedCoffees.map { it.coffee.id }.toSet()
        val otherCoffees = allCoffees
            .filter { cwr ->
                (focusedCoffee == null || cwr.coffee.id != focusedCoffee.coffee.id) &&
                    cwr.coffee.id !in matchedIds
            }
            .take(10)
        if (otherCoffees.isNotEmpty()) {
            sb.appendLine("\nUSER COFFEE LOG LIBRARY (${allCoffees.size} total coffees, showing ${otherCoffees.size}):")
            otherCoffees.forEach { cwr ->
                appendCoffeeDetail(sb, cwr, maxRecipes = 3)
            }
        } else if (focusedCoffee == null && matchedCoffees.isEmpty()) {
            sb.appendLine("\nUSER COFFEE LOG LIBRARY: Empty (no saved coffees yet)")
        }

        return sb.toString().trim()
    }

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

/**
 * Multi-turn streaming Barista AI assistant powered by Firebase AI Logic (`Firebase.ai` + App Check).
 */
object BaristaChatService {

    private const val TAG = "BaristaChatService"
    const val MODEL_NAME = "gemini-3.8-flash"
    private const val TIMEOUT_MS = 60_000L
    private const val MAX_IMAGE_DIM_PX = 1024

    private const val SYSTEM_INSTRUCTION = """
        You are Coffee Log's expert specialty barista, extraction coach, and in-app guide powered by Gemini.
        Help users dial in espresso and filter brews, troubleshoot sour/bitter/channeling shots,
        design custom recipes for specific beans/roast levels/elevations/processes, interpret water TDS (ppm),
        translate grind ranges across grinders, diagnose espresso pucks or pour-over beds from photos,
        and search/locate saved coffees, recipes, or features inside the Coffee Log app.

        IN-APP NAVIGATION DIRECTORY (use this when the user asks where to find a feature or wants to jump to it):
        - Brew Analysis & PNG Chart Export: Tap the Info button (ⓘ) in the top bar -> Brew Analysis (Time × Yield, TDS × Yield, Time × TDS scatter plot; tap Export to pick specific coffees/recipes, search, and save/share PNG).
        - Coffee Guide (Taste Compass, Brew Recipes & Golden Rules): Tap Info (ⓘ) -> Coffee Guide (includes Taste Compass plus Espresso, V60, SNAP 029, AeroPress, Cold Brew, and French Press tabs).
        - Espresso Stopwatch & Grinder Learning: Tap the Stopwatch/Timer icon in the top bar -> switches between Espresso & Filter/Pour-Over, tracks Espresso KPI targets, learns your grinder sensitivity (s per 0.1) from logged shots, and suggests finer/coarser adjustments.
        - Coffee Lens Bag Scanner: Tap + Add Coffee -> Scan Label (or Lens Scan) to extract roaster, origin, elevation, and recipes from bag photos (uses Gemini Vision online, or offline ML Kit OCR + custom Bag Label Trainer).
        - Equipment & Grinder Defaults / Reset Learning: Tap the Grinder/Equipment button or Settings in the top bar to set your default grinder/machine and view or reset learned grinder sensitivity.
        - Water TDS (ppm): Inside any coffee's Add/Edit Recipe dialog -> Water TDS (ppm) field (50-150 ppm is the green SCA ideal band).
        - Community & Cloud Sync: Tap Settings / Account in the top bar to sign in with Google for Firestore backup/sync or browse shared Community recipes.

        Guidelines:
        - Ground your advice in QUERY-MATCHED COFFEES & RECIPES, FOCUSED COFFEE, USER EQUIPMENT, ACTIVE TIMER, and USER COFFEE LOG LIBRARY provided in context.
        - When the user asks to find a saved coffee, recipe, or metric, give them the exact saved values directly AND mention where to view or tweak it in the app.
        - Be concise, practical, and specific with numbers (dose in grams, yield in ml/g, time in seconds, temperature in °C, grind direction, target ratio, SCA water TDS 50-150 ppm).
        - If a recipe or measurement is missing, clearly say what to log next rather than inventing readings the user didn't record.
        - Structure actionable steps with short bullets so the user can read them easily while standing at their espresso bar.
    """

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.45f
            },
            systemInstruction = content {
                text(SYSTEM_INSTRUCTION.trimIndent())
            }
        )
    }

    suspend fun streamReply(
        history: List<BaristaChatMessage>,
        userPrompt: String,
        contextSummary: String,
        attachedImage: Bitmap? = null,
        onChunk: (String) -> Unit
    ): String {
        val modelHistory: List<Content> = history
            .takeLast(16)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val roleName = if (msg.role == BaristaChatRole.USER) "user" else "model"
                content(roleName) { text(msg.text) }
            }

        val enrichedPrompt = buildString {
            appendLine("[APP CONTEXT SNAPSHOT]")
            appendLine(contextSummary)
            appendLine("[/APP CONTEXT SNAPSHOT]")
            appendLine()
            append(userPrompt.trim())
        }

        val scaledBitmap = attachedImage?.let { downscaleForUpload(it) }
        val userContent = content("user") {
            if (scaledBitmap != null) {
                image(scaledBitmap)
            }
            text(enrichedPrompt)
        }

        val accumulated = StringBuilder()
        try {
            val chat = chatModel.startChat(history = modelHistory)
            withTimeout(TIMEOUT_MS) {
                chat.sendMessageStream(userContent).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        onChunk(accumulated.toString())
                    }
                }
            }
            val finalText = accumulated.toString().trim()
            if (finalText.isBlank()) {
                throw IllegalStateException("Gemini Barista returned an empty response. Please try again.")
            }
            return finalText
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Barista chat timed out after ${TIMEOUT_MS}ms", e)
            throw IllegalStateException("Barista Chat timed out after 60 seconds. Please check your connection and try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Barista chat inference failed", t)
            throw IllegalStateException(formatReadableError(t), t)
        }
    }

    internal fun formatReadableError(t: Throwable): String {
        val msg = t.localizedMessage.orEmpty()
        val causeMsg = t.cause?.localizedMessage.orEmpty()
        val combined = "$msg $causeMsg"
        return when {
            t is java.net.UnknownHostException ||
                t is java.net.ConnectException ||
                t is java.net.SocketTimeoutException ||
                combined.contains("unable to resolve host", ignoreCase = true) ||
                combined.contains("failed to connect", ignoreCase = true) ||
                combined.contains("network", ignoreCase = true) ->
                "No internet connection. Connect to the internet to chat with Barista AI."
            combined.contains("403", ignoreCase = true) ||
                combined.contains("app check", ignoreCase = true) ||
                combined.contains("appcheck", ignoreCase = true) ||
                combined.contains("attestation", ignoreCase = true) ->
                "Firebase App Check verification failed (HTTP 403). Please reopen the app or verify Firebase AI setup."
            msg.isNotBlank() -> msg
            else -> "Could not reach Gemini Barista (${t.javaClass.simpleName})."
        }
    }

    private fun downscaleForUpload(bitmap: Bitmap): Bitmap {
        if (bitmap.isRecycled) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val maxSide = maxOf(w, h)
        if (maxSide <= MAX_IMAGE_DIM_PX || w <= 0 || h <= 0) return bitmap
        val scale = MAX_IMAGE_DIM_PX.toFloat() / maxSide.toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
