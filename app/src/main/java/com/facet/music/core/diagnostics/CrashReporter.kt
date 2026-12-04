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

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(appContext, thread.name, error) }
            previous?.uncaughtException(thread, error)
        }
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

    private fun write(context: Context, thread: String, error: Throwable) {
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
