package com.example.util

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Temporary diagnostic crash reporter that persists the last 3 uncaught stack traces
 * into app-private filesDir so users can inspect or copy them on next launch, while
 * always chaining to the previous UncaughtExceptionHandler (Crashlytics / system default).
 */
object CrashReporter {
    private const val TAG = "CrashReporter"
    private const val CRASH_DIR_NAME = "crash_logs"
    private const val MAX_CRASH_FILES = 3
    private const val PREFS_NAME = "coffee_crash_reporter_prefs"
    private const val KEY_PENDING_TRACE_FILE = "pending_crash_file"

    @Volatile
    private var installed = false

    @Volatile
    private var previousHandler: Thread.UncaughtExceptionHandler? = null
    private val sequence = java.util.concurrent.atomic.AtomicLong(0L)

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext ?: context
            previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    persistCrashTrace(appContext, thread, throwable)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to persist crash trace", t)
                } finally {
                    try {
                        previousHandler?.uncaughtException(thread, throwable)
                    } catch (_: Throwable) {
                    }
                }
            }
            installed = true
        }
    }

    internal fun persistCrashTrace(context: Context, thread: Thread, throwable: Throwable) {
        val dir = File(context.filesDir, CRASH_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }

        val now = System.currentTimeMillis()
        val seq = sequence.incrementAndGet().toString().padStart(4, '0')
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(now))
        val traceFile = File(dir, "crash_${now}_$seq.txt")

        val report = buildString {
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Time: $timestamp")
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine()
            append(Log.getStackTraceString(throwable))
        }
        traceFile.writeText(report)

        val allFiles = dir.listFiles { f -> f.isFile && f.name.startsWith("crash_") }
            ?.sortedByDescending { it.name }
            .orEmpty()
        allFiles.drop(MAX_CRASH_FILES).forEach { oldFile ->
            try {
                oldFile.delete()
            } catch (_: Throwable) {
            }
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_TRACE_FILE, traceFile.name)
            .commit()
    }

    fun getPendingCrashTrace(context: Context): String? {
        return try {
            val appContext = context.applicationContext ?: context
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val fileName = prefs.getString(KEY_PENDING_TRACE_FILE, null) ?: return null
            val dir = File(appContext.filesDir, CRASH_DIR_NAME)
            val file = File(dir, fileName)
            if (file.exists() && file.isFile) {
                file.readText().takeIf { it.isNotBlank() }
            } else {
                prefs.edit().remove(KEY_PENDING_TRACE_FILE).apply()
                null
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read pending crash trace", t)
            null
        }
    }

    fun dismissPendingCrashTrace(context: Context) {
        try {
            val appContext = context.applicationContext ?: context
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PENDING_TRACE_FILE)
                .apply()
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to dismiss pending crash trace", t)
        }
    }

    fun getSavedCrashFiles(context: Context): List<File> {
        return try {
            val appContext = context.applicationContext ?: context
            val dir = File(appContext.filesDir, CRASH_DIR_NAME)
            dir.listFiles { f -> f.isFile && f.name.startsWith("crash_") }
                ?.sortedByDescending { it.name }
                .orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
