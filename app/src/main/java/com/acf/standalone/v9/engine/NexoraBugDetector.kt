package com.acf.standalone.v9.engine

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NexoraBugDetector {
    private const val DIR_NAME = "nexora_crashes"
    private const val MAX_CRUMBS = 40
    private val breadcrumbs = ArrayDeque<String>()
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val secretRegex = Regex(
        """(AIza[0-9A-Za-z_\-]{20,}|sk-[0-9A-Za-z_\-]{16,}|Bearer\s+[0-9A-Za-z._\-]+|([?&](?:key|api_key|token|access_token)=)[^&\s]+)"""
    )

    private fun redact(raw: String): String =
        secretRegex.replace(raw) { m ->
            val prefix = m.groupValues.getOrNull(2).orEmpty()
            if (prefix.isNotEmpty()) "${prefix}[REDACTED]" else "[REDACTED]"
        }

    @Synchronized
    fun crumb(event: String) {
        val ts = synchronized(timeFmt) { timeFmt.format(Date()) }
        breadcrumbs.addLast("[$ts] $event")
        while (breadcrumbs.size > MAX_CRUMBS) breadcrumbs.removeFirst()
    }

    @Synchronized
    fun dumpBreadcrumbs(): String {
        if (breadcrumbs.isEmpty()) return "(no recent actions)"
        return breadcrumbs.joinToString("\n")
    }

    fun report(
        context: Context,
        category: String,
        action: String,
        reason: String,
        throwable: Throwable? = null,
        extraState: String = "",
        showToast: Boolean = true
    ) {
        try {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val file = File(dir, "bug_${category.lowercase(Locale.US)}_$stamp.txt")
            val stackText = if (throwable != null) {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                sw.toString()
            } else {
                "(no exception — logical/state failure)"
            }
            file.writeText(
                buildString {
                    appendLine("NEXORA Auto Bug Report")
                    appendLine("Time: $stamp")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("Category: $category")
                    appendLine("Action: $action")
                    appendLine("Reason: ${redact(reason)}")
                    if (extraState.isNotBlank()) {
                        appendLine("State: ${redact(extraState)}")
                    }
                    appendLine("--- Last $MAX_CRUMBS User Actions ---")
                    appendLine(redact(dumpBreadcrumbs()))
                    appendLine("--- Stack Trace ---")
                    appendLine(redact(stackText))
                }
            )
            // Keep max 30 latest reports so storage stays light
            val all = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".txt") }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            if (all.size > 30) all.drop(30).forEach { runCatching { it.delete() } }

            if (showToast) {
                mainHandler.post {
                    runCatching {
                        Toast.makeText(
                            context.applicationContext,
                            "Bug captured ($category): Me -> Beta Crash Logs",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    inline fun guard(
        context: Context,
        category: String,
        action: String,
        extraState: String = "",
        block: () -> Unit
    ) {
        crumb("START:$category/$action")
        try {
            block()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            report(
                context = context,
                category = category,
                action = action,
                reason = "${e.javaClass.simpleName}: ${e.message}",
                throwable = e,
                extraState = extraState
            )
        }
    }

    fun exportAllReportsToDownloads(context: Context): File? {
        return try {
            val crashDir = File(context.filesDir, DIR_NAME)
            val files = crashDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".txt") }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            val combined = buildString {
                appendLine("=== NEXORA COMBINED BUG REPORT ===")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
                appendLine("Total Saved Reports: ${files.size}")
                appendLine("--- Current Session Breadcrumbs ---")
                appendLine(dumpBreadcrumbs())
                appendLine()
                files.take(20).forEach { f ->
                    appendLine("========== ${f.name} ==========")
                    appendLine(f.readText())
                }
            }
            val dl = android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS
            )
            val out = if (dl != null && dl.exists() && dl.canWrite()) {
                File(dl, "NEXORA_BUG_REPORT.txt")
            } else {
                File(context.getExternalFilesDir(null) ?: context.filesDir, "NEXORA_BUG_REPORT.txt")
            }
            out.writeText(combined)
            out
        } catch (_: Exception) {
            null
        }
    }
}
