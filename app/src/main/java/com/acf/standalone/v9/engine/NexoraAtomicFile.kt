package com.acf.standalone.v9.engine

import java.io.File
import java.io.FileOutputStream

/**
 * Atomic file writer with fsync, rolling `.bak` backup, and crash-recovery reads.
 * Pure JVM helper with zero Android framework dependency so it can be unit-tested cleanly.
 */
object NexoraAtomicFile {

    fun backupFileFor(target: File): File = File(target.parentFile, "${target.name}.bak")

    fun tempFileFor(target: File): File = File(target.parentFile, "${target.name}.tmp")

    fun writeUtf8Atomic(target: File, content: String): Boolean {
        return try {
            target.parentFile?.mkdirs()
            val tmp = tempFileFor(target)
            val bak = backupFileFor(target)
            val bytes = content.toByteArray(Charsets.UTF_8)

            FileOutputStream(tmp).use { fos ->
                fos.write(bytes)
                fos.flush()
                runCatching { fos.fd.sync() }
            }

            if (target.exists() && target.length() > 0L) {
                runCatching { target.copyTo(bak, overwrite = true) }
            }

            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            true
        } catch (_: Exception) {
            runCatching { tempFileFor(target).delete() }
            false
        }
    }

    /**
     * Reads UTF-8 text from [target], falling back to `.bak` and any optional [legacyFallbacks].
     * Never reads unfinished `.tmp` files. First candidate returning a non-null parse result wins.
     */
    fun <T> readWithRecovery(
        target: File,
        legacyFallbacks: List<File> = emptyList(),
        parser: (String) -> T?
    ): T? {
        val candidates = buildList {
            add(target)
            add(backupFileFor(target))
            addAll(legacyFallbacks)
        }
        for (file in candidates) {
            if (!file.exists() || file.length() == 0L) continue
            val parsed = runCatching { parser(file.readText(Charsets.UTF_8)) }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun deleteAll(target: File, legacyFiles: List<File> = emptyList()): Boolean {
        var allOk = true
        val files = listOf(target, backupFileFor(target), tempFileFor(target)) + legacyFiles
        for (f in files) {
            if (f.exists() && !f.delete()) {
                allOk = false
            }
        }
        return allOk
    }
}
