package com.acf.standalone.v9.diagnostics

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class NexoraSmartBugDetectorTest {

    private fun makeCheck(
        id: String,
        module: DiagnosticModule = DiagnosticModule.C_PLAYER_PREVIEW,
        quick: Boolean = false,
        timeoutMs: Long = 2_000L,
        block: suspend () -> NexoraDiagnosticResult
    ) = object : NexoraDiagnosticCheck {
        override val id: String = id
        override val module: DiagnosticModule = module
        override val title: String = id
        override val quickEligible: Boolean = quick
        override val timeoutMs: Long = timeoutMs
        override suspend fun run(): NexoraDiagnosticResult = block()
    }

    @Test
    fun supportsAllFiveResultStatesAndHonestHealthScore() = runBlocking {
        val checks = listOf(
            makeCheck("c_pass", quick = true) {
                NexoraDiagnosticResult("c_pass", DiagnosticModule.A_STARTUP, "Pass", DiagnosticStatus.PASS, summary = "ok")
            },
            makeCheck("c_fail") {
                NexoraDiagnosticResult("c_fail", DiagnosticModule.C_PLAYER_PREVIEW, "Fail", DiagnosticStatus.FAIL, DiagnosticSeverity.HIGH, summary = "boom", errorSignature = "ERR_BOOM")
            },
            makeCheck("c_warn") {
                NexoraDiagnosticResult("c_warn", DiagnosticModule.K_STORAGE_MEMORY, "Warn", DiagnosticStatus.WARNING, DiagnosticSeverity.LOW, summary = "tight", errorSignature = "WARN_TIGHT")
            },
            makeCheck("c_skip") {
                NexoraDiagnosticResult("c_skip", DiagnosticModule.R_OTHER_MODULES, "Skip", DiagnosticStatus.SKIPPED, summary = "skipped")
            },
            makeCheck("c_ns") {
                NexoraDiagnosticResult("c_ns", DiagnosticModule.R_OTHER_MODULES, "NS", DiagnosticStatus.NOT_SUPPORTED, summary = "unsupported")
            }
        )
        val coord = NexoraDiagnosticCoordinator(checks)
        val summary = coord.runScan(ScanMode.FULL, "10.0.20-production", 1020L, "TestDevice", 35)
        assertNotNull(summary)
        summary!!
        assertEquals(5, summary.totalChecks)
        assertEquals(1, summary.passedCount)
        assertEquals(1, summary.failedCount)
        assertEquals(1, summary.warningCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(1, summary.notSupportedCount)
        assertEquals(OverallHealth.CRITICAL, summary.overallHealth)
        assertTrue(summary.healthScore < 100)

        // Even with only SKIPPED checks, never report 100% HEALTHY
        val partialCoord = NexoraDiagnosticCoordinator(listOf(checks[3]))
        val partial = partialCoord.runScan(ScanMode.FULL, "10.0.20-production", 1020L, "TestDevice", 35)!!
        assertEquals(OverallHealth.PARTIAL, partial.overallHealth)
        assertTrue(partial.healthScore < 100)
    }

    @Test
    fun quickScanFiltersChecksAndTimeoutOrExceptionDoNotCrash() = runBlocking {
        val checks = listOf(
            makeCheck("q_ok", quick = true) {
                NexoraDiagnosticResult("q_ok", DiagnosticModule.A_STARTUP, "OK", DiagnosticStatus.PASS, summary = "ok")
            },
            makeCheck("f_throw", quick = false) {
                throw IllegalStateException("unexpected failure")
            },
            makeCheck("f_timeout", quick = false, timeoutMs = 200L) {
                delay(1500L)
                NexoraDiagnosticResult("f_timeout", DiagnosticModule.E_EXPORT_RENDERING, "Slow", DiagnosticStatus.PASS, summary = "late")
            }
        )
        val coord = NexoraDiagnosticCoordinator(checks)
        val quick = coord.runScan(ScanMode.QUICK, "10.0.20-production", 1020L, "Test", 35)!!
        assertEquals(1, quick.totalChecks)
        assertEquals(OverallHealth.HEALTHY, quick.overallHealth)

        val full = coord.runScan(ScanMode.FULL, "10.0.20-production", 1020L, "Test", 35)!!
        assertEquals(3, full.totalChecks)
        assertEquals(2, full.failedCount)
        assertTrue(full.results.any { it.checkId == "f_throw" && it.status == DiagnosticStatus.FAIL })
        assertTrue(full.results.any { it.checkId == "f_timeout" && it.status == DiagnosticStatus.FAIL })
    }

    @Test
    fun preventsDuplicateConcurrentScansAndSupportsCancellation() = runBlocking {
        val checks = listOf(
            makeCheck("slow1", quick = true, timeoutMs = 5_000L) {
                delay(500L)
                NexoraDiagnosticResult("slow1", DiagnosticModule.A_STARTUP, "Slow", DiagnosticStatus.PASS, summary = "ok")
            },
            makeCheck("slow2", quick = true, timeoutMs = 5_000L) {
                delay(500L)
                NexoraDiagnosticResult("slow2", DiagnosticModule.B_MEDIA_IMPORT, "Slow2", DiagnosticStatus.PASS, summary = "ok")
            }
        )
        val coord = NexoraDiagnosticCoordinator(checks)
        val first = async { coord.runScan(ScanMode.QUICK, "10.0.20-production", 1020L, "Test", 35) }
        delay(80L)
        val second = coord.runScan(ScanMode.QUICK, "10.0.20-production", 1020L, "Test", 35)
        assertNull("Concurrent duplicate scan must be rejected", second)
        first.cancel()
        runCatching { first.await() }
        // Coordinator lock must release even after cancellation
        delay(60L)
        assertFalse(coord.isScanning)
    }

    @Test
    fun fingerprintStabilityAndDistinctness() {
        val fp1 = NexoraIssueFingerprint.computeFingerprint(
            DiagnosticModule.C_PLAYER_PREVIEW,
            "C_TEST",
            "ERROR_CODE_PARSING at 20261226_120000_123 uuid 123e4567-e89b-12d3-a456-426614174000 line:42"
        )
        val fp2 = NexoraIssueFingerprint.computeFingerprint(
            DiagnosticModule.C_PLAYER_PREVIEW,
            "C_TEST",
            "ERROR_CODE_PARSING at 20261227_091500_999 uuid 999e4567-e89b-12d3-a456-426614174111 line:99"
        )
        val fpDifferent = NexoraIssueFingerprint.computeFingerprint(
            DiagnosticModule.E_EXPORT_RENDERING,
            "E_TEST",
            "ENCODER_FAILED"
        )
        assertEquals(fp1, fp2)
        assertNotEquals(fp1, fpDifferent)
    }

    @Test
    fun classifiesNewKnownUnverifiedResolvedAndRegressed() {
        val failRes = NexoraDiagnosticResult(
            checkId = "C_ERR",
            module = DiagnosticModule.C_PLAYER_PREVIEW,
            title = "Player Error",
            status = DiagnosticStatus.FAIL,
            severity = DiagnosticSeverity.HIGH,
            summary = "Container unsupported",
            errorSignature = "CONTAINER_UNSUPPORTED"
        )
        val scan1 = NexoraIssueFingerprint.classifyIssues(emptyList(), listOf(failRes), 1000L)
        assertEquals(1, scan1.newIssues.size)
        assertEquals(0, scan1.knownIssues.size)

        // Same issue repeated -> KNOWN
        val scan2 = NexoraIssueFingerprint.classifyIssues(scan1.allTracked, listOf(failRes), 2000L)
        assertEquals(0, scan2.newIssues.size)
        assertEquals(1, scan2.knownIssues.size)
        assertEquals(2, scan2.knownIssues.first().occurrences)

        // Check skipped -> UNVERIFIED (must NOT be falsely marked RESOLVED)
        val skipRes = failRes.copy(status = DiagnosticStatus.SKIPPED)
        val scan3 = NexoraIssueFingerprint.classifyIssues(scan2.allTracked, listOf(skipRes), 3000L)
        assertEquals(0, scan3.resolvedIssues.size)
        assertEquals(1, scan3.unverifiedIssues.size)

        // Check passed -> RESOLVED
        val passRes = failRes.copy(status = DiagnosticStatus.PASS)
        val scan4 = NexoraIssueFingerprint.classifyIssues(scan3.allTracked, listOf(passRes), 4000L)
        assertEquals(1, scan4.resolvedIssues.size)
        assertEquals(IssueLifecycle.RESOLVED, scan4.resolvedIssues.first().lifecycle)

        // Check failed again -> REGRESSED
        val scan5 = NexoraIssueFingerprint.classifyIssues(scan4.allTracked, listOf(failRes), 5000L)
        assertEquals(1, scan5.regressedIssues.size)
        assertEquals(IssueLifecycle.REGRESSED, scan5.regressedIssues.first().lifecycle)
    }

    @Test
    fun persistsHistoryRedactsSecretsAndExportsValidReports() = runBlocking {
        val tempDir = Files.createTempDirectory("nexora_diag_test").toFile()
        try {
            val histFile = File(tempDir, "history.json")
            val secretCheck = makeCheck("P_SECRET", DiagnosticModule.P_SECURITY_PRIVACY, quick = true) {
                NexoraDiagnosticResult(
                    checkId = "P_SECRET",
                    module = DiagnosticModule.P_SECURITY_PRIVACY,
                    title = "Secret Leak Test",
                    status = DiagnosticStatus.FAIL,
                    severity = DiagnosticSeverity.CRITICAL,
                    summary = "Saw key AIzaSySECRETSECRETSECRETSECRET99999 and user@example.com",
                    evidence = "content://com.android.providers/private/IMG_1234.jpg?token=abc123",
                    errorSignature = "SECRET_TEST"
                )
            }
            val coord = NexoraDiagnosticCoordinator(listOf(secretCheck), historyFile = histFile)
            val summary = coord.runScan(ScanMode.FULL, "10.0.20-production", 1020L, "vivo V2321", 35)!!
            val md = NexoraDiagnosticReportExporter.toMarkdown(summary)
            val jsonText = NexoraDiagnosticReportExporter.toJson(summary)

            assertFalse(md.contains("AIzaSySECRET"))
            assertFalse(md.contains("user@example.com"))
            assertFalse(md.contains("IMG_1234.jpg"))
            assertFalse(md.contains("abc123"))
            assertFalse(jsonText.contains("AIzaSySECRET"))
            assertFalse(jsonText.contains("IMG_1234.jpg"))
            val parsed = JSONObject(jsonText)
            assertEquals("10.0.20-production", parsed.getString("appVersionName"))

            // History persisted & reloaded
            val loaded = NexoraDiagnosticHistory.load(histFile)
            assertEquals(1, loaded.scans.size)
            assertEquals(1, loaded.issues.size)

            // Corrupt history handled safely without throwing
            histFile.writeText("{not-json")
            val corruptReload = NexoraDiagnosticHistory.load(histFile)
            assertEquals(0, corruptReload.scans.size)
            assertTrue(NexoraDiagnosticHistory.clear(histFile))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
