package com.acf.standalone.v9.engine

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NexoraCrashReporter {
    private const val DIR_NAME = "nexora_crashes"
    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrashLog(appCtx, thread.name, throwable)
            } catch (_: Exception) {}
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrashLog(context: Context, threadName: String, throwable: Throwable) {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "crash_$stamp.txt")
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        file.writeText(
            buildString {
                appendLine("NEXORA Crash Report")
                appendLine("Time: $stamp")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
                appendLine("Thread: $threadName")
                appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message}")
                appendLine("--- Last 40 User Actions ---")
                appendLine(NexoraBugDetector.dumpBreadcrumbs())
                appendLine("--- Stack Trace ---")
                appendLine(sw.toString())
            }
        )
    }

    fun getCrashFiles(context: Context): List<File> {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()?.filter { it.isFile && it.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    fun clearAll(context: Context) {
        getCrashFiles(context).forEach { runCatching { it.delete() } }
    }
}
