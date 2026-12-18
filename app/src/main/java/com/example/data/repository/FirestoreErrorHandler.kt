package com.example.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class FirestoreOperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

internal object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"
    private val VALID_USER_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    fun requireValidUserId(userId: String): String {
        val trimmed = userId.trim()
        require(VALID_USER_ID_REGEX.matches(trimmed)) {
            "A valid authenticated user ID is required for Firestore operations"
        }
        return trimmed
    }

    /**
     * Logs a structured JSON error payload without PII (no raw email addresses or tokens).
     */
    fun formatErrorJson(
        exception: Throwable,
        operationType: FirestoreOperationType,
        path: String?,
        userId: String? = null
    ): String {
        val causes = generateSequence(exception) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: exception

        val code = (rootError as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"
        return JSONObject().apply {
            put("error", rootError.message ?: rootError.toString())
            put("code", code)
            put("operationType", operationType.value)
            put("path", path ?: JSONObject.NULL)
            put("isAuthenticated", !userId.isNullOrBlank())
            put("userId", if (userId.isNullOrBlank()) JSONObject.NULL else userId)
        }.toString()
    }

    fun handle(
        exception: Throwable,
        operationType: FirestoreOperationType,
        path: String?,
        userId: String? = null
    ): String {
        if (exception is CancellationException) throw exception
        val json = formatErrorJson(exception, operationType, path, userId)
        try {
            Log.e(TAG, "Firestore Error: $json")
        } catch (_: RuntimeException) {
            // Safe in plain JVM tests where android.util.Log may not be mocked
        }
        return json
    }
}
