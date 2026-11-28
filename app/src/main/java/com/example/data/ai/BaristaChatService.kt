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
    val timestampMs: Long = System.currentTimeMillis(),
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    val matchedSkillTitles: List<String> = emptyList(),
    val learnedNoteTitle: String? = null
)

sealed interface BaristaChatUiState {
    data object Idle : BaristaChatUiState
    data object Loading : BaristaChatUiState
    data class Streaming(val partialText: String) : BaristaChatUiState
    data class Error(val message: String) : BaristaChatUiState
}

data class GeminiAgentReplyResult(
    val visibleText: String,
    val learnedFacts: List<ParsedLearnedFact>,
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int
)

object BaristaChatContextBuilder {

    fun buildContextSummary(
        allCoffees: List<CoffeeWithRecipes>,
        focusedCoffeeId: String?,
        equipment: EquipmentMemoryState,
        stopwatch: BrewStopwatchState,
        userQuery: String = "",
        knowledgeRoomContext: String? = null
    ): String {
        val sb = StringBuilder()

        if (!knowledgeRoomContext.isNullOrBlank()) {
            sb.appendLine(knowledgeRoomContext)
            sb.appendLine()
        }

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
 * Multi-turn streaming App Knowledge Agent powered by Firebase AI Logic (`Firebase.ai` + App Check),
 * grounded in the signed-in Google user's scanned Knowledge Room and Coffee Log Skills.
 */
object BaristaChatService {

    private const val TAG = "BaristaChatService"
    const val MODEL_NAME = "gemini-3.8-flash"
    private const val TIMEOUT_MS = 60_000L
    private const val MAX_IMAGE_DIM_PX = 1024

    private const val SYSTEM_INSTRUCTION = """
        You are Coffee Log's Gemini App Knowledge Agent — an intelligent in-app assistant connected to the signed-in user's personal Knowledge Room and Coffee Log Skills.
        Your primary job is to scan and use the retrieved entries in [USER KNOWLEDGE ROOM] and [APP CONTEXT SNAPSHOT] to answer questions accurately using the app's own built-in skills, saved coffees, recipes, brew pour/wait stages, timer shots, learned grinder calibration, water TDS rules, and the user's previously learned memories.

        RULES FOR ANSWERING:
        1. Ground every answer in the retrieved Knowledge Room skills and app data first. Cite exact bean names, roasters, recipe numbers, pour stages/wait times, and exact Coffee Log screens/buttons (e.g., Info ⓘ -> Brew Analysis -> Export PNG, or Info ⓘ -> Coffee Guide -> SNAP).
        2. When the user asks "where is...", "how does this app...", or "find my...", answer directly from the retrieved App Navigation, Brew Guides, Espresso Compass, Water PPM, Origins, and Coffee Log entries.
        3. Never invent user beans, shot times, or settings that are not in context. If something isn't logged yet, state what is missing and suggest tapping "Scan App" or logging it in the relevant screen.
        4. Personal Learning Memory: If the user tells you a lasting personal preference, dial-in baseline, grinder quirk, water recipe, or rule they want remembered for their account (e.g., "Remember I prefer 1:2.2 on light Ethiopians" or "My Niche Zero burrs chirp at -2"), append ONE concise marker on its own line at the very end of your response:
           [[LEARN: Short Title | Concise factual insight to save in Knowledge Room]]
           Only emit [[LEARN: ...]] when there is a genuinely useful new user preference or brew insight worth storing across sessions.
        5. Keep responses crisp, structured with short bullets, and practical at the coffee bar.
    """

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.35f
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
        return streamAgentReply(
            userEmail = "",
            history = history,
            userPrompt = userPrompt,
            contextSummary = contextSummary,
            attachedImage = attachedImage,
            onChunk = onChunk
        ).visibleText
    }

    suspend fun streamAgentReply(
        userEmail: String,
        history: List<BaristaChatMessage>,
        userPrompt: String,
        contextSummary: String,
        attachedImage: Bitmap? = null,
        onChunk: (String) -> Unit
    ): GeminiAgentReplyResult {
        val modelHistory: List<Content> = history
            .takeLast(14)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val roleName = if (msg.role == BaristaChatRole.USER) "user" else "model"
                content(roleName) { text(msg.text) }
            }

        val enrichedPrompt = buildString {
            if (userEmail.isNotBlank()) {
                appendLine("[SIGNED-IN GOOGLE ACCOUNT: $userEmail]")
            }
            appendLine("[APP CONTEXT & KNOWLEDGE ROOM SNAPSHOT]")
            appendLine(contextSummary)
            appendLine("[/APP CONTEXT & KNOWLEDGE ROOM SNAPSHOT]")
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
        var promptTokens = 0
        var completionTokens = 0
        var totalTokens = 0

        try {
            val chat = chatModel.startChat(history = modelHistory)
            withTimeout(TIMEOUT_MS) {
                chat.sendMessageStream(userContent).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        val cleanPreview = accumulated.toString()
                            .substringBefore("[[LEARN:")
                            .trimEnd()
                        onChunk(cleanPreview.ifBlank { accumulated.toString() })
                    }
                    chunk.usageMetadata?.let { meta ->
                        val p = (meta.promptTokenCount as? Number)?.toInt() ?: 0
                        val c = (meta.candidatesTokenCount as? Number)?.toInt() ?: 0
                        val t = (meta.totalTokenCount as? Number)?.toInt() ?: 0
                        if (p > 0) promptTokens = p
                        if (c > 0) completionTokens = c
                        if (t > 0) totalTokens = t
                    }
                }
            }
            val rawFinal = accumulated.toString().trim()
            if (rawFinal.isBlank()) {
                throw IllegalStateException("Gemini Knowledge Agent returned an empty response. Please try again.")
            }

            val parsed = KnowledgeRoomRetriever.parseAgentLearningTags(rawFinal)
            val estPrompt = if (promptTokens > 0) promptTokens else estimateTokenCount(enrichedPrompt)
            val estCompletion = if (completionTokens > 0) completionTokens else estimateTokenCount(rawFinal)
            val finalTotal = if (totalTokens > 0) totalTokens else (estPrompt + estCompletion)

            return GeminiAgentReplyResult(
                visibleText = parsed.visibleText,
                learnedFacts = parsed.learnedFacts,
                promptTokens = estPrompt,
                completionTokens = estCompletion,
                totalTokens = finalTotal
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini Knowledge Agent timed out after ${TIMEOUT_MS}ms", e)
            throw IllegalStateException("Gemini Agent timed out after 60 seconds. Please check your connection and try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Gemini Knowledge Agent inference failed", t)
            throw IllegalStateException(formatReadableError(t), t)
        }
    }

    internal fun estimateTokenCount(text: String): Int {
        val chars = text.trim().length
        if (chars == 0) return 0
        return ((chars + 3) / 4).coerceAtLeast(1)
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
                "No internet connection. Connect to the internet to use the Gemini Agent."
            combined.contains("403", ignoreCase = true) ||
                combined.contains("app check", ignoreCase = true) ||
                combined.contains("appcheck", ignoreCase = true) ||
                combined.contains("attestation", ignoreCase = true) ->
                "Firebase App Check verification failed (HTTP 403). Please reopen the app or verify Firebase AI setup."
            msg.isNotBlank() -> msg
            else -> "Could not reach Gemini Agent (${t.javaClass.simpleName})."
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
