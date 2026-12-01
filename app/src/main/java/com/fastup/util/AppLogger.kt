package com.fastup.util

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

enum class LogLevel {
    DEBUG, INFO, WARN, ERROR
}

data class LogEntry(
    val id: Long,
    val timestamp: Long,
    val level: LogLevel,
    val tag: String,
    val message: String
) {
    val formattedTime: String
        get() = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
}

object AppLogger {
    private const val MAX_LOGS = 1000
    const val DEFAULT_RETENTION_DAYS = 7
    private const val PREFS_NAME = "fastup_settings"
    private const val KEY_LOG_RETENTION_DAYS = "log_retention_days"

    private var sequence = 0L
    private var logDir: File? = null
    private var retentionDays: Int = DEFAULT_RETENTION_DAYS
    private val fileExecutor = Executors.newSingleThreadExecutor()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun init(context: Context) {
        val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
        logDir = File(baseDir, "logs").apply { mkdirs() }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        retentionDays = prefs.getInt(KEY_LOG_RETENTION_DAYS, DEFAULT_RETENTION_DAYS)
        fileExecutor.execute { pruneOldLogs() }
    }

    fun setRetentionDays(context: Context, days: Int) {
        retentionDays = days.coerceAtLeast(1)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LOG_RETENTION_DAYS, retentionDays)
            .apply()
        fileExecutor.execute { pruneOldLogs() }
    }

    fun getRetentionDays(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_LOG_RETENTION_DAYS, DEFAULT_RETENTION_DAYS)
    }

    fun log(level: LogLevel, tag: String, message: String) {
        when (level) {
            LogLevel.DEBUG -> Log.d(tag, message)
            LogLevel.INFO -> Log.i(tag, message)
            LogLevel.WARN -> Log.w(tag, message)
            LogLevel.ERROR -> Log.e(tag, message)
        }

        val now = System.currentTimeMillis()
        val entry = LogEntry(
            id = ++sequence,
            timestamp = now,
            level = level,
            tag = tag,
            message = message
        )

        synchronized(this) {
            val current = _logs.value
            val updated = if (current.size >= MAX_LOGS) {
                current.drop(current.size - MAX_LOGS + 1) + entry
            } else {
                current + entry
            }
            _logs.value = updated
        }

        val dir = logDir ?: return
        fileExecutor.execute {
            appendToFile(dir, now, level, tag, message)
        }
    }

    private fun appendToFile(dir: File, timestamp: Long, level: LogLevel, tag: String, message: String) {
        try {
            val dateStr = synchronized(dateFormat) { dateFormat.format(Date(timestamp)) }
            val tsStr = synchronized(timestampFormat) { timestampFormat.format(Date(timestamp)) }
            val file = File(dir, "fastup-$dateStr.log")
            FileWriter(file, true).use { writer ->
                writer.append("[$tsStr] [${level.name}] [$tag] $message\n")
            }
        } catch (e: Exception) {
            Log.e("AppLogger", "Failed to write log to file", e)
        }
    }

    private fun pruneOldLogs() {
        val dir = logDir ?: return
        val cutoffMs = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith("fastup-") && file.name.endsWith(".log")) {
                if (file.lastModified() < cutoffMs) {
                    file.delete()
                }
            }
        }
    }

    fun d(tag: String, message: String) = log(LogLevel.DEBUG, tag, message)
    fun i(tag: String, message: String) = log(LogLevel.INFO, tag, message)
    fun w(tag: String, message: String) = log(LogLevel.WARN, tag, message)
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val fullMsg = if (throwable != null) "$message: ${throwable.message}\n${Log.getStackTraceString(throwable)}" else message
        log(LogLevel.ERROR, tag, fullMsg)
    }

    fun clear() {
        synchronized(this) {
            _logs.value = emptyList()
        }
        val dir = logDir ?: return
        fileExecutor.execute {
            dir.listFiles()?.forEach { if (it.isFile && it.name.endsWith(".log")) it.delete() }
        }
    }
}
