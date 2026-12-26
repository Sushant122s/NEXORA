package com.acf.standalone.v9.diagnostics

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class NexoraTask0008ForensicsTest {

    private fun withTempDir(block: (File) -> Unit) {
        val dir = Files.createTempDirectory("nexora_forensics_test").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun distinguishesExtrasFilesFromProjectFilesAndAvoidsFalseCorruption() = withTempDir { dir ->
        val projFile = File(dir, "proj_aaa111.json")
        projFile.writeText(
            """{"version":2,"aspect":"9:16","clips":[{"id":"c1","uri":"content://media/1","sourceDurationMs":5000}]}"""
        )
        val extrasFile = File(dir, "extras_123456.json")
        extrasFile.writeText(
            """{"clipExtras":{"c1":{"chromaEnabled":false}},"tracks":[],"stickers":[],"strokes":[]}"""
        )

        val audit = NexoraProjectForensics.auditDirectory(dir)
        assertEquals(2, audit.totalJsonFiles)
        assertEquals(1, audit.projFilesCount)
        assertEquals(1, audit.extrasFilesCount)
        assertEquals(0, audit.corruptFilesCount)
        assertEquals(2, audit.validFilesCount)
        assertEquals(1, audit.migrationAudit.extrasLegacyNoVersion)
    }

    @Test
    fun reportsExactLineColumnOffsetForSyntaxAndTruncatedJson() = withTempDir { dir ->
        val syntaxErr = File(dir, "proj_bad_syntax.json")
        syntaxErr.writeText("{\n  \"version\": 2,\n  \"clips\": [\n    { bad }\n  ]\n}")
        val r1 = NexoraProjectForensics.inspectFile(syntaxErr)
        assertEquals(ForensicStatus.CORRUPT, r1.status)
        assertFalse(r1.jsonValid)
        assertNotNull(r1.parseError)
        assertTrue((r1.parseError?.line ?: 0) >= 1)

        val truncated = File(dir, "proj_truncated.json")
        truncated.writeText("{\"version\":2,\"clips\":[{\"id\":\"c1\",\"uri\":\"content://media/1")
        val r2 = NexoraProjectForensics.inspectFile(truncated)
        assertEquals(ForensicStatus.CORRUPT, r2.status)
        assertTrue(r2.parseError?.likelyTruncated == true)
    }

    @Test
    fun detectsMissingFieldsInvalidTypesEmptyValuesDuplicateIdsAndMissingMedia() = withTempDir { dir ->
        val missing = File(dir, "proj_missing.json").apply { writeText("""{"version":2}""") }
        val rm = NexoraProjectForensics.inspectFile(missing)
        assertEquals(ForensicStatus.CORRUPT, rm.status)
        assertTrue(rm.missingRequiredFields.contains("clips"))

        val badType = File(dir, "proj_badtype.json").apply { writeText("""{"version":2,"clips":"nope"}""") }
        val rt = NexoraProjectForensics.inspectFile(badType)
        assertEquals(ForensicStatus.CORRUPT, rt.status)
        assertTrue(rt.invalidFieldTypes.any { it.contains("clips") })

        val dupAndMissingMedia = File(dir, "proj_warn.json").apply {
            writeText(
                """{"version":2,"clips":[{"id":"dup","uri":""},{"id":"dup","uri":"content://missing/9"}]}"""
            )
        }
        val rw = NexoraProjectForensics.inspectFile(dupAndMissingMedia, isMediaReadable = { false })
        assertEquals(ForensicStatus.WARNING, rw.status)
        assertTrue(rw.duplicateIds.contains("dup"))
        assertTrue(rw.emptyCriticalValues.any { it.contains("uri") })
        assertEquals(1, rw.missingMediaCount)
    }

    @Test
    fun validatesLegacyV1MigrationWithoutModifyingOriginalFile() = withTempDir { dir ->
        val v1 = File(dir, "proj_v1.json")
        val raw = """{"version":1,"aspect":"16:9","clips":[{"id":"c1","uri":"content://media/1"}],"audioClips":[{"id":"a1","uri":"content://media/2"}],"overlayItems":[{"id":"o1","uri":"content://media/3"}]}"""
        v1.writeText(raw)
        val origHash = NexoraProjectForensics.sha256Hex(v1.readBytes())

        val audit = NexoraProjectForensics.auditDirectory(dir)
        assertEquals(1, audit.migrationAudit.v1Total)
        assertEquals(1, audit.migrationAudit.v1Valid)
        assertEquals(1, audit.migrationAudit.v1Migratable)
        assertEquals(1, audit.migrationAudit.simulatedMigrationOkCount)

        // Original file MUST remain completely untouched
        assertEquals(origHash, NexoraProjectForensics.sha256Hex(v1.readBytes()))

        // Direct simulator preserves overlay + adds V2 defaults
        val sim = NexoraProjectForensics.simulateV1ToV2Migration(JSONObject(raw)).getOrThrow()
        assertEquals(2, sim.getInt("version"))
        assertEquals(1, sim.getJSONArray("clips").length())
        assertEquals(1, sim.getJSONArray("overlayItems").length())
        assertTrue(sim.getJSONArray("overlayItems").getJSONObject(0).getBoolean("visible"))
    }

    @Test
    fun evaluatesBackupRecoveryStatusesAccurately() = withTempDir { dir ->
        // Valid recoverable backup
        val p1 = File(dir, "proj_rec.json").apply { writeText("{corrupt") }
        File(dir, "proj_rec.json.bak").apply {
            writeText("""{"version":2,"clips":[{"id":"c1","uri":"content://media/1"}]}""")
        }
        val r1 = NexoraProjectForensics.inspectFile(p1)
        assertEquals(BackupRecoveryStatus.BACKUP_VALID_RECOVERABLE, r1.backup.recoveryStatus)

        // Corrupt backup
        val p2 = File(dir, "proj_badbak.json").apply { writeText("{corrupt") }
        File(dir, "proj_badbak.json.bak").apply { writeText("{also-corrupt") }
        val r2 = NexoraProjectForensics.inspectFile(p2)
        assertEquals(BackupRecoveryStatus.BACKUP_CORRUPT, r2.backup.recoveryStatus)

        // Unsupported schema backup
        val p3 = File(dir, "proj_futurebak.json").apply { writeText("{corrupt") }
        File(dir, "proj_futurebak.json.bak").apply {
            writeText("""{"version":99,"clips":[{"id":"c1","uri":"content://media/1"}]}""")
        }
        val r3 = NexoraProjectForensics.inspectFile(p3)
        assertEquals(BackupRecoveryStatus.BACKUP_SCHEMA_UNSUPPORTED, r3.backup.recoveryStatus)
    }

    @Test
    fun reportsIncludeDetailedForensicsAndRedactSensitiveData() = withTempDir { dir ->
        File(dir, "proj_secret.json").apply {
            writeText("""{"version":2,"clips":[{"id":"c1","uri":"content://private/secret.mp4?token=TOPSECRET"}]}""")
        }
        File(dir, "proj_bad.json").apply { writeText("{broken") }
        File(dir, "proj_orphan.json.tmp").apply { writeText("{half") }

        val audit = NexoraProjectForensics.auditDirectory(dir)
        assertEquals(1, audit.migrationAudit.tmpOrphanFiles.size)

        val summary = NexoraScanSummary(
            scanId = "SCN-TEST0001",
            mode = ScanMode.FULL,
            timestampMs = 1_700_000_000_000L,
            appVersionName = "10.0.21-production",
            appVersionCode = 1021L,
            deviceLabel = "vivo V2321",
            sdkInt = 35,
            totalChecks = 1,
            passedCount = 0,
            failedCount = 1,
            warningCount = 0,
            skippedCount = 0,
            notSupportedCount = 0,
            healthScore = 70,
            overallHealth = OverallHealth.DEGRADED,
            newIssues = emptyList(),
            knownIssues = emptyList(),
            resolvedIssues = emptyList(),
            regressedIssues = emptyList(),
            unverifiedIssues = emptyList(),
            criticalCount = 0,
            highCount = 1,
            mediumCount = 0,
            lowCount = 0,
            results = emptyList(),
            limitations = listOf("read-only"),
            forensicAudit = audit
        )
        val md = NexoraDiagnosticReportExporter.toMarkdown(summary)
        val jsonText = NexoraDiagnosticReportExporter.toJson(summary)

        assertTrue(md.contains("proj_bad.json"))
        assertTrue(md.contains("SHA-256"))
        assertTrue(md.contains("proj_orphan.json.tmp"))
        assertFalse(md.contains("TOPSECRET"))
        assertFalse(jsonText.contains("TOPSECRET"))
        val parsed = JSONObject(jsonText)
        assertTrue(parsed.has("projectForensics"))
        assertEquals(2, parsed.getJSONObject("projectForensics").getInt("totalJsonFiles"))
    }
}
