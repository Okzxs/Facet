package com.facet.music.core.diagnostics

import android.content.Context
import android.os.Build
import com.facet.music.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashReporter {

    private const val MAX_REPORTS = 20
    private const val DIR = "diagnostics/crashes"
    private const val PREFS = "facet_diagnostics"
    private const val KEY_PENDING_SIGNATURE = "pending_crash_signature"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(appContext, thread.name, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun consumePendingSignature(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val value = prefs.getString(KEY_PENDING_SIGNATURE, null)?.takeIf { it.isNotBlank() }
        if (value != null) {
            prefs.edit().remove(KEY_PENDING_SIGNATURE).apply()
        }
        return value
    }

    fun reports(context: Context): List<File> {
        val dir = File(context.filesDir, DIR)
        return dir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun read(file: File): String = runCatching { file.readText() }.getOrDefault("")

    fun clear(context: Context) {
        reports(context).forEach { runCatching { it.delete() } }
    }

    private fun buildSignature(error: Throwable): String {
        val name = error::class.java.simpleName.ifBlank { "Error" }
        val frame = error.stackTrace.firstOrNull { it.className.startsWith("com.facet.music") }
            ?: error.stackTrace.firstOrNull()
        val loc = if (frame != null) {
            val file = frame.fileName ?: frame.className.substringAfterLast('.')
            "$file:${frame.lineNumber}"
        } else {
            "unknown"
        }
        return "crash:$name:$loc".take(120)
    }

    private fun write(context: Context, thread: String, error: Throwable) {
        val signature = buildSignature(error)
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PENDING_SIGNATURE, signature)
                .commit()
        }
        val dir = File(context.filesDir, DIR)
        if (!dir.exists() && !dir.mkdirs()) return
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val body = buildString {
            appendLine("time=$stamp")
            appendLine("version=${BuildConfig.VERSION_NAME}")
            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("android=${Build.VERSION.SDK_INT}")
            appendLine("thread=$thread")
            appendLine()
            appendLine(error.stackTraceToString())
        }
        File(dir, "crash-$stamp.txt").writeText(body)
        val all = dir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        all.drop(MAX_REPORTS).forEach { runCatching { it.delete() } }
    }
}
