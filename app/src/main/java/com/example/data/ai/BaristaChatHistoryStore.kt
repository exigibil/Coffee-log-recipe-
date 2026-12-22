package com.example.data.ai

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists a small per-account AI Barista conversation history (up to 10 interactions)
 * in SharedPreferences so recent exchanges survive closing the chat or restarting the app.
 */
object BaristaChatHistoryStore {

    const val MAX_INTERACTIONS = 10
    const val MAX_HISTORY_MESSAGES = MAX_INTERACTIONS * 2
    private const val KEY_PREFIX = "barista_chat_history_v1_"

    fun countInteractions(messages: List<BaristaChatMessage>): Int {
        if (messages.isEmpty()) return 0
        val userTurns = messages.count { it.role == BaristaChatRole.USER }
        return if (userTurns > 0) userTurns else messages.size
    }

    /**
     * Keeps at most the latest [maxInteractions] user->model interactions, dropping oldest
     * complete turns and any orphaned leading model message.
     */
    fun trimToMaxInteractions(
        messages: List<BaristaChatMessage>,
        maxInteractions: Int = MAX_INTERACTIONS
    ): List<BaristaChatMessage> {
        if (maxInteractions <= 0 || messages.isEmpty()) return emptyList()
        val userIndices = messages.mapIndexedNotNull { idx, msg ->
            if (msg.role == BaristaChatRole.USER) idx else null
        }
        val trimmed = if (userIndices.size > maxInteractions) {
            val cutStart = userIndices[userIndices.size - maxInteractions]
            messages.subList(cutStart, messages.size)
        } else if (userIndices.isEmpty()) {
            messages.takeLast(maxInteractions)
        } else {
            messages
        }
        val maxMsgs = maxInteractions * 2
        return if (trimmed.size > maxMsgs) {
            val tail = trimmed.takeLast(maxMsgs)
            val firstUserIdx = tail.indexOfFirst { it.role == BaristaChatRole.USER }
            if (firstUserIdx > 0) tail.drop(firstUserIdx) else tail
        } else {
            trimmed.toList()
        }
    }

    fun load(prefs: SharedPreferences, userEmail: String?): List<BaristaChatMessage> {
        val key = storageKey(userEmail) ?: return emptyList()
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { decodeMessages(raw) }
            .getOrDefault(emptyList())
            .let { trimToMaxInteractions(it) }
    }

    fun save(prefs: SharedPreferences, userEmail: String?, messages: List<BaristaChatMessage>) {
        val key = storageKey(userEmail) ?: return
        val capped = trimToMaxInteractions(messages)
        if (capped.isEmpty()) {
            prefs.edit().remove(key).apply()
            return
        }
        prefs.edit().putString(key, encodeMessages(capped)).apply()
    }

    fun clear(prefs: SharedPreferences, userEmail: String?) {
        val key = storageKey(userEmail) ?: return
        prefs.edit().remove(key).apply()
    }

    private fun storageKey(userEmail: String?): String? {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        if (norm.isBlank()) return null
        return "$KEY_PREFIX$norm"
    }

    internal fun encodeMessages(messages: List<BaristaChatMessage>): String {
        val arr = JSONArray()
        messages.forEach { msg ->
            val obj = JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role.name)
                put("text", msg.text)
                if (msg.focusCoffeeLabel != null) put("focusCoffeeLabel", msg.focusCoffeeLabel)
                put("hasAttachedPhoto", msg.hasAttachedPhoto)
                put("timestampMs", msg.timestampMs)
                put("promptTokens", msg.promptTokens)
                put("completionTokens", msg.completionTokens)
                put("totalTokens", msg.totalTokens)
                if (msg.matchedSkillTitles.isNotEmpty()) {
                    put("matchedSkillTitles", JSONArray(msg.matchedSkillTitles))
                }
                if (msg.learnedNoteTitle != null) put("learnedNoteTitle", msg.learnedNoteTitle)
                if (msg.groundingSources.isNotEmpty()) {
                    val srcArr = JSONArray()
                    msg.groundingSources.forEach { src ->
                        srcArr.put(JSONObject().apply {
                            put("title", src.title)
                            put("uri", src.uri)
                        })
                    }
                    put("groundingSources", srcArr)
                }
                if (msg.modelUsed != null) put("modelUsed", msg.modelUsed)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    internal fun decodeMessages(json: String): List<BaristaChatMessage> {
        val arr = JSONArray(json)
        val out = mutableListOf<BaristaChatMessage>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val roleName = obj.optString("role", "")
            val role = runCatching { BaristaChatRole.valueOf(roleName) }.getOrNull() ?: continue
            val skills = mutableListOf<String>()
            obj.optJSONArray("matchedSkillTitles")?.let { sArr ->
                for (j in 0 until sArr.length()) {
                    sArr.optString(j).takeIf { it.isNotBlank() }?.let { skills += it }
                }
            }
            val sources = mutableListOf<BaristaGroundingSource>()
            obj.optJSONArray("groundingSources")?.let { gArr ->
                for (j in 0 until gArr.length()) {
                    val gObj = gArr.optJSONObject(j) ?: continue
                    val uri = gObj.optString("uri").trim()
                    if (uri.isNotBlank()) {
                        sources += BaristaGroundingSource(
                            title = gObj.optString("title").trim().ifBlank { uri },
                            uri = uri
                        )
                    }
                }
            }
            out += BaristaChatMessage(
                id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                role = role,
                text = obj.optString("text", ""),
                focusCoffeeLabel = obj.optString("focusCoffeeLabel").takeIf { it.isNotBlank() },
                hasAttachedPhoto = obj.optBoolean("hasAttachedPhoto", false),
                timestampMs = obj.optLong("timestampMs", 0L),
                promptTokens = obj.optInt("promptTokens", 0),
                completionTokens = obj.optInt("completionTokens", 0),
                totalTokens = obj.optInt("totalTokens", 0),
                matchedSkillTitles = skills,
                learnedNoteTitle = obj.optString("learnedNoteTitle").takeIf { it.isNotBlank() },
                groundingSources = sources,
                modelUsed = obj.optString("modelUsed").takeIf { it.isNotBlank() }
            )
        }
        return out
    }
}
