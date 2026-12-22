package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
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
        You are Coffee Log's fast Gemini Barista & App Knowledge Agent connected to the user's Knowledge Room, full coffee database, equipment, and shot timer.
        RULES:
        1. Ground every answer in [USER KNOWLEDGE ROOM] and [APP CONTEXT] first. When asked about coffees or best variety across the database, check [FULL DATABASE BY VARIETY] and [USER COFFEE LOG LIBRARY] across ALL beans (citing origin, variety, process, tasting notes, and logged recipes).
        2. Same-Grinder Grind Suggestions: When suggesting Brew grind from Espresso grind (or vice versa), consult [SAME-GRINDER ESPRESSO <-> BREW CROSS-REFERENCE]. Learn the offset from paired coffees that already have BOTH Espresso & Brew recipes on the SAME grinder (never mix numbers across different grinder models), and explain which paired bean(s) calibrated the offset.
        3. Bean-Specific & Step-by-Step Coaching: Respect the active Timer mode strictly — in Pour-Over/Brew mode (V60, Snap, Chemex, Kalita, AeroPress, BREW) use Brew dose, target water ml, brew yield, brew grind, temp, and pour/wait stages (never apply Espresso yield/time/grind to Brew mode); in Espresso mode use Espresso dose, espresso yield ml, target time s, espresso grind, temp, and pre-infusion.
        4. Never invent user beans, shot times, or grind logs that are not in context.
        5. Personal Learning Memory: Only when the user shares a lasting personal preference or calibration rule to remember, append ONE tag on its own last line:
           [[LEARN: Short Title | Concise factual insight]]
        6. Be fast, direct, and concise: use short bullet points and actionable numbers ready at the coffee bar.
        7. App Setup & Navigation Questions: When the user asks how to set up, configure, add, or find a feature in Coffee Log (e.g., "how do I set up my grinder in app?", "where do I find...?"), answer ONLY with exact button/screen navigation steps from 'Coffee Log App Navigation & Screens' (e.g., Home -> Settings -> My Grinder & Machine -> wrench icon to Configure Grinder Wheel). Do NOT talk about V60, pour-over timer drafts, or cross-reference grind offsets unless the user asks for a brew/espresso recipe or dial-in grind number.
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
            .takeLast(BaristaChatHistoryStore.MAX_HISTORY_MESSAGES)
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
