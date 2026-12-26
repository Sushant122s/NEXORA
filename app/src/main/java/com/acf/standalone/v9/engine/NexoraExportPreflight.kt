package com.acf.standalone.v9.engine

import android.content.Context
import android.os.StatFs
import kotlin.math.max

/**
 * Pure JVM + Android storage/parameter preflight validator run before starting Media3 export.
 * Prevents silent mid-export crashes on insufficient storage or invalid export parameters.
 */
object NexoraExportPreflight {

    val SUPPORTED_FPS: Set<Int> = setOf(24, 25, 30, 50, 60)
    const val MIN_SAFETY_MARGIN_BYTES: Long = 25L * 1024L * 1024L // 25 MB

    fun estimateRequiredBytes(
        durationMs: Long,
        bitrateMbps: Int,
        audioBitrateKbps: Int = 192,
        safetyFactor: Double = 1.3
    ): Long {
        if (durationMs <= 0L) return MIN_SAFETY_MARGIN_BYTES
        val sec = durationMs / 1000.0
        val videoBps = bitrateMbps.coerceIn(1, 120) * 1_000_000.0
        val audioBps = audioBitrateKbps.coerceIn(32, 512) * 1_000.0
        val estimated = ((videoBps + audioBps) / 8.0) * sec * safetyFactor.coerceAtLeast(1.0)
        return max(estimated.toLong(), MIN_SAFETY_MARGIN_BYTES)
    }

    fun hasEnoughStorage(freeBytes: Long, requiredBytes: Long): Boolean =
        freeBytes >= requiredBytes.coerceAtLeast(0L)

    fun evenDimension(raw: Int, minValue: Int = 2): Int {
        val safe = raw.coerceAtLeast(minValue)
        return (safe / 2) * 2
    }

    fun validateExportRequest(
        durationMs: Long,
        bitrateMbps: Int,
        targetFps: Int,
        freeBytes: Long
    ): Result<Unit> {
        if (durationMs < 200L) {
            return Result.failure(IllegalArgumentException("Export duration too short (< 0.2s)."))
        }
        if (targetFps !in SUPPORTED_FPS) {
            return Result.failure(IllegalArgumentException("Unsupported FPS ($targetFps). Use 24, 25, 30, 50, or 60."))
        }
        val required = estimateRequiredBytes(durationMs, bitrateMbps)
        if (!hasEnoughStorage(freeBytes, required)) {
            val freeMb = freeBytes / (1024L * 1024L)
            val needMb = required / (1024L * 1024L)
            return Result.failure(
                IllegalStateException("Insufficient storage: ${freeMb} MB free, need ~${needMb} MB for safe export.")
            )
        }
        return Result.success(Unit)
    }

    fun checkDeviceStorage(
        context: Context,
        durationMs: Long,
        bitrateMbps: Int,
        targetFps: Int
    ): Result<Unit> {
        val freeBytes = runCatching {
            StatFs(context.cacheDir.absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)
        return validateExportRequest(durationMs, bitrateMbps, targetFps, freeBytes)
    }
}
