package com.acf.standalone.v9.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class NexoraUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String
)

sealed class UpdateCheckResult {
    data class Available(val info: NexoraUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersionName: String, val currentVersionCode: Long) : UpdateCheckResult()
    data class Skipped(val reason: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object NexoraUpdateManager {
    private const val UPDATE_METADATA_URL =
        "https://raw.githubusercontent.com/Sushant122s/NEXORA-Releases/main/latest.json"
    private const val FILE_PROVIDER_AUTHORITY = "com.nexora.standalone.v6.mediaprovider"
    private const val AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    fun getInstalledVersionCode(context: Context): Long {
        val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pInfo.versionCode.toLong()
        }
    }

    fun getInstalledVersionName(context: Context): String {
        val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return pInfo.versionName ?: "unknown"
    }

    fun checkForUpdate(
        context: Context,
        isManual: Boolean,
        metadataUrl: String = UPDATE_METADATA_URL
    ): UpdateCheckResult {
        val prefs = NexoraV9AppSettings.load(context)
        if (!isManual && !prefs.autoUpdateCheck) {
            return UpdateCheckResult.Skipped("Auto update check is OFF")
        }
        val now = System.currentTimeMillis()
        if (!isManual && (now - prefs.lastUpdateCheckMs) < AUTO_CHECK_INTERVAL_MS) {
            return UpdateCheckResult.Skipped("Checked recently")
        }

        return try {
            val conn = (URL(metadataUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return UpdateCheckResult.Error("Server returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val info = NexoraUpdateInfo(
                versionCode = json.getLong("versionCode"),
                versionName = json.getString("versionName"),
                apkUrl = json.getString("apkUrl"),
                sha256 = json.optString("sha256", "").trim().lowercase(),
                notes = json.optString("notes", "New NEXORA update available.")
            )

            NexoraV9AppSettings.save(context, prefs.copy(lastUpdateCheckMs = now))

            val currentCode = getInstalledVersionCode(context)
            if (info.versionCode > currentCode) {
                UpdateCheckResult.Available(info)
            } else {
                UpdateCheckResult.UpToDate(getInstalledVersionName(context), currentCode)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "No internet connection")
        }
    }

    fun downloadAndVerifyApk(
        context: Context,
        info: NexoraUpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> {
        return runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "NEXORA-update.apk")
            if (outFile.exists()) outFile.delete()

            val parsedUrl = URL(info.apkUrl)
            val allowedHosts = setOf(
                "github.com",
                "objects.githubusercontent.com",
                "release-assets.githubusercontent.com"
            )
            if (!parsedUrl.protocol.equals("https", ignoreCase = true) ||
                parsedUrl.host.lowercase() !in allowedHosts
            ) {
                error("Blocked untrusted update URL host: ${parsedUrl.host}")
            }
            if (info.sha256.length != 64 || !info.sha256.matches(Regex("^[0-9a-fA-F]{64}$"))) {
                error("Update rejected: missing or invalid SHA-256 hash in metadata.")
            }
            val conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                error("Download failed: HTTP ${conn.responseCode}")
            }
            val finalUrl = conn.url
            if (!finalUrl.protocol.equals("https", ignoreCase = true) ||
                finalUrl.host.lowercase() !in allowedHosts
            ) {
                conn.disconnect()
                error("Blocked untrusted redirect host: ${finalUrl.host}")
            }

            val total = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }
            conn.disconnect()

            val actual = sha256(outFile)
            if (!actual.equals(info.sha256, ignoreCase = true)) {
                outFile.delete()
                error("SHA-256 mismatch! Download corrupted or tampered.")
            }

            val pkgInfo = context.packageManager.getPackageArchiveInfo(
                outFile.absolutePath,
                PackageManager.GET_SIGNING_CERTIFICATES
            ) ?: run {
                outFile.delete()
                error("Invalid APK file.")
            }
            if (pkgInfo.packageName != context.packageName) {
                outFile.delete()
                error("Package ID mismatch: ${pkgInfo.packageName}")
            }

            // Verify APK signing certificate matches currently installed app
            val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        PackageManager.GET_SIGNING_CERTIFICATES
                    } else {
                        PackageManager.GET_SIGNATURES
                    }
                )
            }

            fun certDigests(info: android.content.pm.PackageInfo): Set<String> {
                val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val si = info.signingInfo
                    if (si == null) emptyArray()
                    else if (si.hasMultipleSigners()) si.apkContentsSigners
                    else si.signingCertificateHistory
                } else {
                    @Suppress("DEPRECATION")
                    info.signatures ?: emptyArray()
                }
                return sigs.map { sig ->
                    MessageDigest.getInstance("SHA-256")
                        .digest(sig.toByteArray())
                        .joinToString("") { "%02x".format(it) }
                }.toSet()
            }

            val installedCerts = certDigests(installedInfo)
            val downloadedCerts = certDigests(pkgInfo)
            if (installedCerts.isNotEmpty() && downloadedCerts.intersect(installedCerts).isEmpty()) {
                outFile.delete()
                error("Signing certificate mismatch! APK is not signed by the official NEXORA key.")
            }

            onProgress(100)
            outFile
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Result<Unit> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                error("Allow 'Install unknown apps' for NEXORA, then tap Install again.")
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val r = fis.read(buf)
                if (r <= 0) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
