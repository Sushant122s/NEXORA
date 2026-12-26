package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URL
import java.nio.file.Files

class NexoraSecurityAndAtomicFileTest {

    @Test
    fun testUpdateUrlAllowlistBlocksUntrustedAndHttp() {
        assertTrue(NexoraUpdateManager.isAllowedUpdateUrl(URL("https://github.com/Sushant122s/NEXORA-Releases/releases/latest/download/NEXORA.apk")))
        assertTrue(NexoraUpdateManager.isAllowedUpdateUrl(URL("https://objects.githubusercontent.com/some/path")))
        assertTrue(NexoraUpdateManager.isAllowedUpdateUrl(URL("https://release-assets.githubusercontent.com/some/path")))

        assertFalse(NexoraUpdateManager.isAllowedUpdateUrl(URL("http://github.com/Sushant122s/NEXORA-Releases/NEXORA.apk")))
        assertFalse(NexoraUpdateManager.isAllowedUpdateUrl(URL("https://evil.example.com/NEXORA.apk")))
        assertFalse(NexoraUpdateManager.isAllowedUpdateUrl(URL("https://github.com.evil.com/NEXORA.apk")))
    }

    @Test
    fun testSigningCertificateVerificationIsFailClosed() {
        val certA = setOf("a".repeat(64))
        val certB = setOf("b".repeat(64))
        val rotated = setOf("b".repeat(64), "a".repeat(64))

        assertTrue(NexoraUpdateManager.hasMatchingSigningCert(certA, certA))
        assertTrue(NexoraUpdateManager.hasMatchingSigningCert(certA, rotated))
        assertFalse(NexoraUpdateManager.hasMatchingSigningCert(certA, certB))
        assertFalse(NexoraUpdateManager.hasMatchingSigningCert(emptySet(), certA))
        assertFalse(NexoraUpdateManager.hasMatchingSigningCert(certA, emptySet()))
        assertFalse(NexoraUpdateManager.hasMatchingSigningCert(emptySet(), emptySet()))
    }

    @Test
    fun testAtomicWriteCreatesBackupRecoversCorruptionAndIgnoresTmp() {
        val dir = Files.createTempDirectory("nexora_atomic_test").toFile()
        try {
            val target = File(dir, "project.json")
            assertTrue(NexoraAtomicFile.writeUtf8Atomic(target, "{\"v\":1}"))
            assertEquals("{\"v\":1}", target.readText(Charsets.UTF_8))
            assertFalse(NexoraAtomicFile.tempFileFor(target).exists())

            assertTrue(NexoraAtomicFile.writeUtf8Atomic(target, "{\"v\":2}"))
            assertEquals("{\"v\":2}", target.readText(Charsets.UTF_8))
            assertEquals("{\"v\":1}", NexoraAtomicFile.backupFileFor(target).readText(Charsets.UTF_8))

            // Leave behind an interrupted .tmp write and corrupt primary file -> must recover `.bak`
            NexoraAtomicFile.tempFileFor(target).writeText("{\"v\":999_PARTIAL")
            target.writeText("{corrupted")
            val recovered = NexoraAtomicFile.readWithRecovery(target) { raw ->
                if (raw.startsWith("{\"v\":") && raw.endsWith("}")) raw else null
            }
            assertNotNull(recovered)
            assertEquals("{\"v\":1}", recovered)

            assertTrue(NexoraAtomicFile.deleteAll(target))
            assertFalse(target.exists())
            assertFalse(NexoraAtomicFile.backupFileFor(target).exists())
            assertFalse(NexoraAtomicFile.tempFileFor(target).exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun testReadWithRecoveryUsesLegacyFallback() {
        val dir = Files.createTempDirectory("nexora_legacy_test").toFile()
        try {
            val target = File(dir, "new_key.json")
            val legacy = File(dir, "old_key.json")
            legacy.writeText("LEGACY_OK")

            val result = NexoraAtomicFile.readWithRecovery(target, listOf(legacy)) { raw ->
                raw.takeIf { it == "LEGACY_OK" }
            }
            assertEquals("LEGACY_OK", result)
            assertNull(NexoraAtomicFile.readWithRecovery(File(dir, "missing.json")) { it })
        } finally {
            dir.deleteRecursively()
        }
    }
}
