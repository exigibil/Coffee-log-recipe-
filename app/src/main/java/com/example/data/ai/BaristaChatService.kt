package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.UUID

enum class BaristaChatRole {
    USER,
    MODEL
}

data class BaristaGroundingSource(
    val title: String,
    val uri: String
)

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
    val learnedNoteTitle: String? = null,
    val groundingSources: List<BaristaGroundingSource> = emptyList(),
    val modelUsed: String? = null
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
    val totalTokens: Int,
    val groundingSources: List<BaristaGroundingSource> = emptyList(),
    val modelUsed: String = BaristaChatService.MODEL_NAME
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
        val recentShots = stopwatch.espressoShots.take(3)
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

        val crossReport = GrindCrossReferenceAnalyzer.analyze(allCoffees)
        if (crossReport.grinderStats.isNotEmpty()) {
            sb.appendLine("\n[SAME-GRINDER ESPRESSO <-> BREW CROSS-REFERENCE]")
            sb.appendLine(crossReport.formatCompactSummary(maxSuggestions = 8))
        }

        val focusedCoffee = focusedCoffeeId?.let { id ->
            allCoffees.firstOrNull { it.coffee.id == id }
        }
        if (focusedCoffee != null) {
            sb.appendLine("\nFOCUSED COFFEE SELECTED BY USER:")
            appendCoffeeDetail(sb, focusedCoffee, maxRecipes = 4)
        }

        val matchedCoffees = searchMatchingCoffees(allCoffees, userQuery)
            .filter { focusedCoffee == null || it.coffee.id != focusedCoffee.coffee.id }
            .take(5)
        if (matchedCoffees.isNotEmpty()) {
            sb.appendLine("\nQUERY-MATCHED COFFEES & RECIPES FROM FULL LIBRARY (${matchedCoffees.size} match(es)):")
            matchedCoffees.forEach { cwr ->
                appendCoffeeDetail(sb, cwr, maxRecipes = 4)
            }
        }

        val matchedIds = matchedCoffees.map { it.coffee.id }.toSet()
        val otherCoffees = allCoffees
            .filter { cwr ->
                (focusedCoffee == null || cwr.coffee.id != focusedCoffee.coffee.id) &&
                    cwr.coffee.id !in matchedIds
            }
            .take(8)
        if (otherCoffees.isNotEmpty()) {
            sb.appendLine("\nUSER COFFEE LOG LIBRARY (${allCoffees.size} total coffees, compact index of ${otherCoffees.size}):")
            otherCoffees.forEach { cwr ->
                appendCompactCoffeeLine(sb, cwr)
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

    private fun appendCompactCoffeeLine(sb: StringBuilder, cwr: CoffeeWithRecipes) {
        val c = cwr.coffee
        val origin = c.displayOrigin.ifBlank { c.origin }
        val beanMeta = listOfNotNull(
            origin.takeIf { it.isNotBlank() },
            c.variety.takeIf { it.isNotBlank() },
            c.process.takeIf { it.isNotBlank() },
            c.roastLevel.takeIf { it.isNotBlank() }
        ).joinToString("·")
        val recSummary = cwr.recipes.take(3).joinToString("; ") { r ->
            val typeTag = if (r.brewMethod.isNotBlank()) r.brewMethod else r.recipeType
            val gTag = listOfNotNull(
                r.grinder.takeIf { it.isNotBlank() },
                r.grindSetting.takeIf { it.isNotBlank() }?.let { "grind=$it" },
                r.dose.takeIf { it.isNotBlank() }?.let { "${it}g" }
            ).joinToString(" ")
            "$typeTag($gTag)"
        }.ifBlank { "no recipes" }
        sb.appendLine("- ${c.roaster.ifBlank { "Roaster" }} — ${c.name} [$beanMeta] | $recSummary")
    }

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
 * Ultra-fast multi-turn streaming App Knowledge Agent powered by Firebase AI Logic (`Firebase.ai` + App Check),
 * using `gemini-3.5-flash-lite` with low thinking latency, resilient fallback, optional Google Search grounding,
 * and Knowledge Room + same-grinder Espresso <-> Brew cross-calibration.
 */
object BaristaChatService {

    private const val TAG = "BaristaChatService"
    const val MODEL_NAME = "gemini-3.5-flash-lite"
    const val FALLBACK_MODEL_NAME = "gemini-3.8-flash"
    private const val FAST_TIMEOUT_MS = 25_000L
    private const val GROUNDED_OR_VISION_TIMEOUT_MS = 35_000L
    private const val MAX_IMAGE_DIM_PX = 896

    private const val SYSTEM_INSTRUCTION = """
        You are Coffee Log's fast Gemini Barista & App Knowledge Agent connected to the user's Knowledge Room, coffee library, equipment, and shot timer.
        RULES:
        1. Ground every answer in [USER KNOWLEDGE ROOM] and [APP CONTEXT] first. Cite exact bean names, roasters, grinders, grind settings, origins, varieties, pour/wait stages, and Coffee Log buttons.
        2. Same-Grinder Grind Suggestions: When the user has a coffee with ONLY ONE recipe (only Espresso or only Brew) or asks what grind size to use for the missing method, consult [SAME-GRINDER ESPRESSO <-> BREW CROSS-REFERENCE]. ONLY transfer or estimate grind sizes between recipes that use the SAME grinder (never compare numbers across different grinder models), and factor in origin, variety, process, and roast level. If that grinder has no reference for the target method yet, say so clearly (and if Google Search grounding is enabled, look up typical grind guidance for that grinder).
        3. Never invent user beans, shot times, or grind logs that are not in context.
        4. Personal Learning Memory: Only when the user shares a lasting personal preference or calibration rule to remember, append ONE tag on its own last line:
           [[LEARN: Short Title | Concise factual insight]]
        5. Be fast, direct, and concise: use short bullet points and actionable numbers ready at the coffee bar.
    """

    private val fastConfig by lazy {
        generationConfig {
            maxOutputTokens = 700
            thinkingConfig = thinkingConfig {
                thinkingLevel = ThinkingLevel.LOW
            }
        }
    }

    private val systemPromptContent by lazy {
        content {
            text(SYSTEM_INSTRUCTION.trimIndent())
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = fastConfig,
            systemInstruction = systemPromptContent
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = fastConfig,
            systemInstruction = systemPromptContent
        )
    }

    private val primaryGoogleSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = fastConfig,
            systemInstruction = systemPromptContent,
            tools = listOf(Tool.googleSearch())
        )
    }

    private val fallbackGoogleSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = fastConfig,
            systemInstruction = systemPromptContent,
            tools = listOf(Tool.googleSearch())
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
            useGoogleSearch = false,
            onChunk = onChunk
        ).visibleText
    }

    suspend fun streamAgentReply(
        userEmail: String,
        history: List<BaristaChatMessage>,
        userPrompt: String,
        contextSummary: String,
        attachedImage: Bitmap? = null,
        useGoogleSearch: Boolean = false,
        onChunk: (String) -> Unit
    ): GeminiAgentReplyResult {
        val modelHistory: List<Content> = history
            .takeLast(6)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val roleName = if (msg.role == BaristaChatRole.USER) "user" else "model"
                content(roleName) { text(msg.text) }
            }

        val enrichedPrompt = buildString {
            if (userEmail.isNotBlank()) {
                appendLine("[ACCOUNT: $userEmail]")
            }
            appendLine("[APP CONTEXT]")
            appendLine(contextSummary)
            appendLine("[/APP CONTEXT]")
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

        val timeoutMs = if (useGoogleSearch || scaledBitmap != null) {
            GROUNDED_OR_VISION_TIMEOUT_MS
        } else {
            FAST_TIMEOUT_MS
        }

        val primaryModel = if (useGoogleSearch) primaryGoogleSearchModel else primaryChatModel
        val backupModel = if (useGoogleSearch) fallbackGoogleSearchModel else fallbackChatModel

        return try {
            executeAttempt(
                model = primaryModel,
                modelLabel = MODEL_NAME,
                modelHistory = modelHistory,
                userContent = userContent,
                enrichedPrompt = enrichedPrompt,
                timeoutMs = timeoutMs,
                onChunk = onChunk
            )
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            Log.w(TAG, "Primary model $MODEL_NAME timed out; retrying with $FALLBACK_MODEL_NAME")
            retryWithFallback(
                backupModel = backupModel,
                modelHistory = modelHistory,
                userContent = userContent,
                enrichedPrompt = enrichedPrompt,
                timeoutMs = timeoutMs,
                firstError = ce,
                onChunk = onChunk
            )
        } catch (t: Throwable) {
            if (isRetryableBusyOrTransient(t)) {
                Log.w(TAG, "Primary model $MODEL_NAME failed transiently (${t.localizedMessage}); switching to $FALLBACK_MODEL_NAME")
                delay(250L)
                retryWithFallback(
                    backupModel = backupModel,
                    modelHistory = modelHistory,
                    userContent = userContent,
                    enrichedPrompt = enrichedPrompt,
                    timeoutMs = timeoutMs,
                    firstError = t,
                    onChunk = onChunk
                )
            } else {
                Log.e(TAG, "Gemini Knowledge Agent inference failed", t)
                throw IllegalStateException(formatReadableError(t), t)
            }
        }
    }

    private suspend fun retryWithFallback(
        backupModel: com.google.firebase.ai.GenerativeModel,
        modelHistory: List<Content>,
        userContent: Content,
        enrichedPrompt: String,
        timeoutMs: Long,
        firstError: Throwable,
        onChunk: (String) -> Unit
    ): GeminiAgentReplyResult {
        return try {
            executeAttempt(
                model = backupModel,
                modelLabel = FALLBACK_MODEL_NAME,
                modelHistory = modelHistory,
                userContent = userContent,
                enrichedPrompt = enrichedPrompt,
                timeoutMs = timeoutMs,
                onChunk = onChunk
            )
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            Log.e(TAG, "Fallback model $FALLBACK_MODEL_NAME also timed out", ce)
            throw IllegalStateException(formatReadableError(ce), ce)
        } catch (fallbackErr: Throwable) {
            Log.e(TAG, "Fallback model $FALLBACK_MODEL_NAME failed", fallbackErr)
            throw IllegalStateException(formatReadableError(fallbackErr), firstError)
        }
    }

    private suspend fun executeAttempt(
        model: com.google.firebase.ai.GenerativeModel,
        modelLabel: String,
        modelHistory: List<Content>,
        userContent: Content,
        enrichedPrompt: String,
        timeoutMs: Long,
        onChunk: (String) -> Unit
    ): GeminiAgentReplyResult {
        val accumulated = StringBuilder()
        var promptTokens = 0
        var completionTokens = 0
        var totalTokens = 0
        val collectedSources = linkedMapOf<String, BaristaGroundingSource>()

        val chat = model.startChat(history = modelHistory)
        withTimeout(timeoutMs) {
            chat.sendMessageStream(userContent).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    val cleanPreview = accumulated.toString()
                        .substringBefore("[[LEARN:")
                        .trimEnd()
                    onChunk(cleanPreview.ifBlank { accumulated.toString() })
                }
                chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri?.trim().orEmpty()
                    val title = web?.title?.trim().orEmpty().ifBlank { uri }
                    if (uri.isNotBlank() && uri !in collectedSources) {
                        collectedSources[uri] = BaristaGroundingSource(title = title, uri = uri)
                    }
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
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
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
            totalTokens = finalTotal,
            groundingSources = collectedSources.values.toList(),
            modelUsed = modelLabel
        )
    }

    internal fun isRetryableBusyOrTransient(t: Throwable): Boolean {
        if (t is TimeoutCancellationException) return true
        val combined = "${t.localizedMessage.orEmpty()} ${t.cause?.localizedMessage.orEmpty()}"
            .lowercase(Locale.US)
        return combined.contains("503") ||
            combined.contains("504") ||
            combined.contains("429") ||
            combined.contains("overloaded") ||
            combined.contains("busy") ||
            combined.contains("unavailable") ||
            combined.contains("resource_exhausted") ||
            combined.contains("rate limit") ||
            combined.contains("deadline") ||
            combined.contains("timeout") ||
            combined.contains("timed out")
    }

    internal fun estimateTokenCount(text: String): Int {
        val chars = text.trim().length
        if (chars == 0) return 0
        return ((chars + 3) / 4).coerceAtLeast(1)
    }

    internal fun formatReadableError(t: Throwable): String {
        if (t is TimeoutCancellationException) {
            return "Gemini timed out while responding. Tap Retry or disable Google Web mode for faster local answers."
        }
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
            combined.contains("503", ignoreCase = true) ||
                combined.contains("overloaded", ignoreCase = true) ||
                combined.contains("busy", ignoreCase = true) ||
                combined.contains("unavailable", ignoreCase = true) ->
                "Gemini is temporarily busy (503). Tap Retry in a few seconds."
            combined.contains("429", ignoreCase = true) ||
                combined.contains("resource_exhausted", ignoreCase = true) ||
                combined.contains("rate limit", ignoreCase = true) ||
                combined.contains("quota", ignoreCase = true) ->
                "Gemini rate limit reached (429). Wait a few seconds and tap Retry."
            combined.contains("deadline", ignoreCase = true) ||
                combined.contains("timeout", ignoreCase = true) ||
                combined.contains("timed out", ignoreCase = true) ->
                "Gemini request timed out. Tap Retry for a quick retry."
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
