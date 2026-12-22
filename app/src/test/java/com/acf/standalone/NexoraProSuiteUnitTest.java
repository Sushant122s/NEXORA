package com.acf.standalone;

import com.acf.standalone.core.SafeLog;
import com.acf.standalone.media.ProAudioFxRecorder;
import com.acf.standalone.media.ProEffectsTransitionsCatalog;
import com.acf.standalone.media.ProNleBezierGraphView;
import com.acf.standalone.media.ProNleColorGradingSuite;
import com.acf.standalone.media.ProNleEffectState;
import com.acf.standalone.media.ProNleMaskChromaEngine;
import com.acf.standalone.media.ProNleProjectModel;
import com.acf.standalone.media.VideoTimelineController;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.util.List;

import static org.junit.Assert.*;

public class NexoraProSuiteUnitTest {

    @Test
    public void testEffectStateBoundsAndBeats() {
        ProNleEffectState.clearEffect();
        assertFalse(ProNleEffectState.hasEffect());
        ProNleEffectState.setActiveEffect("Camera Shake");
        ProNleEffectState.effectStartMs = 1000L;
        ProNleEffectState.effectEndMs = 4000L;
        assertTrue(ProNleEffectState.hasEffect());
        assertFalse(ProNleEffectState.isEffectActiveAt(500L));
        assertTrue(ProNleEffectState.isEffectActiveAt(2500L));
        assertFalse(ProNleEffectState.isEffectActiveAt(4500L));

        ProNleEffectState.clearBeats();
        ProNleEffectState.addBeat(1200L);
        assertTrue(ProNleEffectState.hasBeatNear(1220L, 50L));
        ProNleEffectState.removeBeatNear(1200L, 50L);
        assertFalse(ProNleEffectState.hasBeatNear(1200L, 50L));
    }

    @Test
    public void testBezierEasingEvaluation() {
        assertEquals(0f, ProNleBezierGraphView.evalCubicBezier(0f, 0.1f, 1.0f), 0.001f);
        assertEquals(1f, ProNleBezierGraphView.evalCubicBezier(1f, 0.1f, 1.0f), 0.001f);
        float mid = ProNleBezierGraphView.evalCubicBezier(0.5f, 0.1f, 1.0f);
        assertTrue(mid > 0f && mid < 1f);
    }

    @Test
    public void testProjectModelSrtLrcAndEstimate() throws Exception {
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;
        pm.textTracks.clear();
        File srt = File.createTempFile("test_sub", ".srt");
        try (FileWriter fw = new FileWriter(srt)) {
            fw.write("1\n00:00:01,000 --> 00:00:03,500\nHello NEXORA\n\n");
        }
        int addedSrt = pm.importSrtOrLrc(srt);
        assertEquals(1, addedSrt);
        assertEquals("Hello NEXORA", pm.textTracks.get(0).text);
        assertEquals(1000L, pm.textTracks.get(0).startMs);
        assertEquals(3500L, pm.textTracks.get(0).endMs);
        srt.delete();

        File lrc = File.createTempFile("test_lyr", ".lrc");
        try (FileWriter fw = new FileWriter(lrc)) {
            fw.write("[00:05.50]First line\n[00:08.00]Second line\n");
        }
        int addedLrc = pm.importSrtOrLrc(lrc);
        assertEquals(2, addedLrc);
        lrc.delete();

        long est = pm.estimateExportBytes(10_000L);
        assertTrue(est > 1_000_000L);
        assertTrue(ProNleProjectModel.formatBytes(est).endsWith("MB"));
    }

    @Test
    public void testColorGradingAndChromaFilterBuilders() {
        ProNleColorGradingSuite.ACTIVE_GRADE.exposure = 20f;
        ProNleColorGradingSuite.ACTIVE_GRADE.contrast = 15f;
        ProNleColorGradingSuite.ACTIVE_GRADE.vignette = 30f;
        String gradeFilter = ProNleColorGradingSuite.buildFfmpegGradeFilter();
        assertTrue(gradeFilter.contains("eq=brightness="));
        assertTrue(gradeFilter.contains("vignette="));

        ProNleProjectModel.PipTrackItem pip = new ProNleProjectModel.PipTrackItem();
        pip.chromaEnabled = false;
        assertEquals("", ProNleMaskChromaEngine.buildFfmpegChromaFilter(pip));
        pip.chromaEnabled = true;
        pip.chromaColor = 0xFF00FF00;
        String ck = ProNleMaskChromaEngine.buildFfmpegChromaFilter(pip);
        assertTrue(ck.startsWith("chromakey=0x00FF00:"));
    }

    @Test
    public void testEffectsAndTransitionsCatalogCountsAndMath() {
        int fxCount = 0;
        for (List<String[]> list : ProEffectsTransitionsCatalog.EFFECTS_BY_CAT.values()) fxCount += list.size();
        int trCount = 0;
        for (List<String[]> list : ProEffectsTransitionsCatalog.TRANSITIONS_BY_CAT.values()) trCount += list.size();
        assertTrue("Expected >= 25 effects", fxCount >= 25);
        assertTrue("Expected >= 25 transitions", trCount >= 25);

        float[] tr5 = {1.0f, 0f, 0f, 0f, 1.0f};
        ProEffectsTransitionsCatalog.applyLiveEffectTransform("Camera Shake", 1234L, 0.8f, 1.0f, tr5);
        assertTrue(Math.abs(tr5[1]) > 0f || Math.abs(tr5[2]) > 0f);
        assertFalse(ProEffectsTransitionsCatalog.toFfmpegFilter("RGB Split", 0.5f).isEmpty());

        float[] trans5 = {1.0f, 0f, 0f, 0f, 1.0f};
        ProEffectsTransitionsCatalog.applyLiveTransitionTransform(VideoTimelineController.TransitionType.ZOOM, "Spin CW", 0.5f, trans5);
        assertTrue(trans5[3] > 0f);
    }

    @Test
    public void testAudioFxFilterAndSafeLogRedaction() {
        String af = ProAudioFxRecorder.toFfmpegVoiceFilter(1, true);
        assertTrue(af.contains("afftdn="));
        assertTrue(af.contains("asetrate="));

        String raw = "Authorization: Bearer abc.def.ghi sk-1234567890abcdef AIzaSyD1234567890 r8_abcdef123456 sb_publishable_1234567890 eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0In0.sig123";
        String red = SafeLog.redact(raw);
        assertFalse(red.contains("abc.def.ghi"));
        assertFalse(red.contains("sk-1234567890abcdef"));
        assertFalse(red.contains("AIzaSyD1234567890"));
        assertFalse(red.contains("r8_abcdef123456"));
        assertFalse(red.contains("sb_publishable_1234567890"));
        assertFalse(red.contains("sig123"));
    }

    @Test
    public void testClipTransformKeyframeInterpolation() {
        VideoTimelineController.TimelineClip clip = new VideoTimelineController.TimelineClip(new File("dummy.mp4"), 5000L);
        clip.keyframes.add(new VideoTimelineController.ClipKeyframe(0L, 1.0f, 0f, 0f, 1.0f, "Ease"));
        clip.keyframes.add(new VideoTimelineController.ClipKeyframe(2000L, 2.0f, 100f, -50f, 0.5f, "Ease"));
        float[] mid = VideoTimelineController.evaluateClipTransform(clip, 1000L);
        assertEquals(1.5f, mid[0], 0.05f);
        assertEquals(50f, mid[1], 1.0f);
        assertEquals(-25f, mid[2], 1.0f);
        assertEquals(0.75f, mid[4], 0.05f);
    }

    @Test
    public void testByokKeyMaskingAndLutPath() {
        assertEquals("", com.acf.standalone.ai.ByokAiStudioHub.maskKeyPreview(""));
        assertEquals("sk-••••1234", com.acf.standalone.ai.ByokAiStudioHub.maskKeyPreview("sk-abcdef9991234"));
        assertEquals("••••", com.acf.standalone.ai.ByokAiStudioHub.maskKeyPreview("1234"));
        ProNleColorGradingSuite.GradeData copy = ProNleColorGradingSuite.ACTIVE_GRADE.copy();
        assertNotNull(copy.lutPath);
    }

    @Test
    public void testPipOverlayAndKeyframeExportMath() {
        ProNleProjectModel.PipTrackItem pip = new ProNleProjectModel.PipTrackItem();
        pip.startMs = 1000L;
        pip.durationMs = 3000L;
        pip.scale = 0.5f;
        String pipFilter = VideoTimelineController.buildPipOverlayFilter(pip, 1080, 1920, "[pip0]", "[0:v:0]", "[vout]");
        assertTrue(pipFilter.contains("scale=540:-2[pip0]"));
        assertTrue(pipFilter.contains("overlay="));
        assertTrue(pipFilter.contains("enable='between(t,1.00,4.00)'"));

        VideoTimelineController.TimelineClip clip = new VideoTimelineController.TimelineClip(new File("dummy.mp4"), 4000L);
        clip.keyframes.add(new VideoTimelineController.ClipKeyframe(0L, 1.0f, 0f, 0f, 1.0f, "Ease"));
        clip.keyframes.add(new VideoTimelineController.ClipKeyframe(4000L, 1.5f, 0f, 0f, 1.0f, "Ease"));
        String motion = VideoTimelineController.buildKeyframeMotionFilter(clip, 1080, 1920);
        assertTrue(motion.contains("crop="));
        assertTrue(motion.contains("scale=1080:1920"));
    }

    @Test
    public void testAudioMasteringAndSrtAssFormatting() {
        String master = ProAudioFxRecorder.buildMasteringAudioFilter(true, true);
        assertTrue(master.contains("acompressor="));
        assertTrue(master.contains("loudnorm=I=-14"));

        java.util.List<VideoTimelineController.SubtitleCue> cues = java.util.Collections.singletonList(
                new VideoTimelineController.SubtitleCue("Hello World", 1.5, 4.0)
        );
        String srt = ProNleProjectModel.buildSrtContent(cues);
        assertTrue(srt.contains("00:00:01,500 --> 00:00:04,000"));
        assertTrue(srt.contains("Hello World"));

        String ass = ProNleProjectModel.buildAssContent(cues, true);
        assertTrue(ass.contains("{\\k"));
        assertTrue(ass.contains("Dialogue: 0,0:00:01.50,0:00:04.00"));
    }

    @Test
    public void testMaskBlendFfmpegFiltersAndIntegrity() throws Exception {
        assertEquals("", ProNleMaskChromaEngine.buildFfmpegBlendModeFilter("Normal"));
        assertEquals("blend=all_mode=overlay", ProNleMaskChromaEngine.buildFfmpegBlendModeFilter("Overlay"));
        assertEquals("blend=all_mode=softlight", ProNleMaskChromaEngine.buildFfmpegBlendModeFilter("Soft Light"));
        assertEquals("blend=all_mode=difference", ProNleMaskChromaEngine.buildFfmpegBlendModeFilter("Difference"));

        ProNleProjectModel.PipTrackItem pip = new ProNleProjectModel.PipTrackItem();
        pip.maskShape = "Circle";
        pip.maskInvert = true;
        String maskFlt = ProNleMaskChromaEngine.buildFfmpegShapeMaskFilter(pip);
        assertTrue(maskFlt.contains("yuva420p"));
        assertTrue(maskFlt.contains("255-("));

        assertFalse(VideoTimelineController.verifyExportedMp4Integrity(null));
        assertFalse(VideoTimelineController.verifyExportedMp4Integrity(new File("nonexistent_out.mp4")));
        assertTrue(VideoTimelineController.hasSufficientStorage(null, 1024L));
        String pipWithMask = VideoTimelineController.buildPipOverlayFilter(pip, 1080, 1920, "[pip0]", "[0:v:0]", "[vout]");
        assertTrue(pipWithMask.contains("yuva420p"));
        assertTrue(pipWithMask.contains("overlay="));
    }

    @Test
    public void testPart2PhotoLayersAudioMasteringAndSrtAssRoundTrip() {
        com.acf.standalone.media.PhotoLayerEngine.EditorLayer layer =
                new com.acf.standalone.media.PhotoLayerEngine.EditorLayer(
                        com.acf.standalone.media.PhotoLayerEngine.LayerType.ADJUSTMENT_LAYER, "Grade");
        layer.blendMode = "Overlay";
        layer.maskMode = "Radial";
        String json = com.acf.standalone.media.PhotoLayerEngine.serializeLayerSummary(java.util.Collections.singletonList(layer));
        assertTrue(json.contains("ADJUSTMENT_LAYER"));
        assertTrue(json.contains("Radial"));

        String eq = ProAudioFxRecorder.buildParametricEqFilter(new float[]{4.0f, 0f, -2.5f, 3.0f, 0f});
        assertTrue(eq.contains("equalizer=f=60:"));
        assertTrue(eq.contains("equalizer=f=910:"));

        String rack = ProAudioFxRecorder.buildMasteringRackFilter(true, true, true, true);
        assertTrue(rack.contains("agate="));
        assertTrue(rack.contains("acompressor="));
        assertTrue(rack.contains("alimiter="));

        String pan = ProAudioFxRecorder.buildAudioPanVolumeFilter(1.0f, -0.5f);
        assertTrue(pan.contains("pan=stereo|"));

        java.util.List<ProNleProjectModel.AudioKeyframe> kfs = java.util.Arrays.asList(
                new ProNleProjectModel.AudioKeyframe(0L, 1.0f, -1.0f),
                new ProNleProjectModel.AudioKeyframe(2000L, 0.5f, 1.0f)
        );
        float[] interp = ProNleProjectModel.interpolateAudioKeyframe(kfs, 1000L);
        assertEquals(0.75f, interp[0], 0.02f);
        assertEquals(0.0f, interp[1], 0.02f);

        java.util.List<VideoTimelineController.SubtitleCue> cues = java.util.Collections.singletonList(
                new VideoTimelineController.SubtitleCue("Namaste Dosto", 1.0, 3.0)
        );
        String srt = ProNleProjectModel.buildSrtContent(cues);
        java.util.List<ProNleProjectModel.TextTrackItem> parsedSrt = ProNleProjectModel.parseSrtOrAssContent(srt, false);
        assertEquals(1, parsedSrt.size());
        assertEquals("Namaste Dosto", parsedSrt.get(0).text);

        String ass = ProNleProjectModel.buildAssContent(cues, true);
        java.util.List<ProNleProjectModel.TextTrackItem> parsedAss = ProNleProjectModel.parseSrtOrAssContent(ass, true);
        assertEquals(1, parsedAss.size());
        assertEquals("Namaste Dosto", parsedAss.get(0).text);

        assertEquals("Kya haal hai!", ProNleProjectModel.formatHinglishCaption("  kya   haal hai "));
    }

    @Test
    public void testPart3AiVoiceMediaAndBrandKit() throws Exception {
        // AI Studio Pro: Search, Code Blocks & Token Cost
        java.util.List<String> hits = com.acf.standalone.ai.ByokAiStudioHub.searchChatHistory(
                java.util.Arrays.asList("How to export 4K", "Color grading tips", "Export LUT"), "export");
        assertEquals(2, hits.size());
        java.util.List<String> code = com.acf.standalone.ai.ByokAiStudioHub.extractCodeBlocks("Here:\n```java\nint x = 1;\n```");
        assertEquals(1, code.size());
        assertEquals("int x = 1;", code.get(0));
        com.acf.standalone.ai.ByokAiStudioHub.recordTokenUsage("gemini", 1_000_000L, 0L);
        assertTrue(com.acf.standalone.ai.ByokAiStudioHub.estimateCostUsd("gemini") >= 0.34);

        // Voice Studio Pro: Pronunciation Map & Multi-Speaker Dialogue
        java.util.Map<String, String> dict = new java.util.LinkedHashMap<>();
        dict.put("NEXORA", "Nex-ora");
        assertEquals("Welcome to Nex-ora!", com.acf.standalone.voice.VoiceStudioEngine.applyPronunciationMap("Welcome to NEXORA!", dict));
        java.util.List<com.acf.standalone.voice.VoiceStudioEngine.DialogueLine> dlg =
                com.acf.standalone.voice.VoiceStudioEngine.parseMultiSpeakerDialogue("Host: Namaste\nGuest: Hello");
        assertEquals(2, dlg.size());
        assertEquals("Host", dlg.get(0).speaker);
        assertEquals("Guest", dlg.get(1).speaker);

        // Media Library Pro: Duplicate Detector
        File f1 = File.createTempFile("dup1", ".txt");
        File f2 = File.createTempFile("dup2", ".txt");
        try (java.io.FileWriter w1 = new java.io.FileWriter(f1); java.io.FileWriter w2 = new java.io.FileWriter(f2)) {
            w1.write("SAME_CONTENT_12345");
            w2.write("SAME_CONTENT_12345");
        }
        java.util.List<java.util.List<File>> dupes = com.acf.standalone.media.MediaLibraryManager.detectDuplicates(java.util.Arrays.asList(f1, f2));
        assertEquals(1, dupes.size());
        f1.delete();
        f2.delete();

        // Creator Toolkit: Brand Kit Serialization & Templates
        com.acf.standalone.creator.CreatorToolkit.BrandKit bk = new com.acf.standalone.creator.CreatorToolkit.BrandKit();
        bk.brandName = "Studio Alpha";
        bk.primaryHex = "#FF00AA";
        String rawBk = bk.serialize();
        com.acf.standalone.creator.CreatorToolkit.BrandKit parsedBk = com.acf.standalone.creator.CreatorToolkit.BrandKit.fromSerialized(rawBk);
        assertEquals("Studio Alpha", parsedBk.brandName);
        assertEquals("#FF00AA", parsedBk.primaryHex);
        assertEquals(3, com.acf.standalone.creator.CreatorToolkit.getPresetTemplates().size());
    }

    @Test
    public void testP0P1ExportDimensionsAndStateIsolation() {
        // 1. Export resolution + aspect ratio dimension math (even dimensions)
        int[] portrait1080 = VideoTimelineController.computeOutputDimensions(1080, "9:16", 0);
        assertEquals(1080, portrait1080[0]);
        assertEquals(1920, portrait1080[1]);

        int[] landscape1080 = VideoTimelineController.computeOutputDimensions(1080, "16:9", 1);
        assertEquals(1920, landscape1080[0]);
        assertEquals(1080, landscape1080[1]);

        int[] square720 = VideoTimelineController.computeOutputDimensions(720, "1:1", 2);
        assertEquals(720, square720[0]);
        assertEquals(720, square720[1]);

        int[] fourFive1080 = VideoTimelineController.computeOutputDimensions(1080, "4:5", 0);
        assertEquals(1080, fourFive1080[0]);
        assertEquals(1350, fourFive1080[1]);

        int[] cinema239 = VideoTimelineController.computeOutputDimensions(1080, "2.39:1", 0);
        assertEquals(0, cinema239[0] % 2);
        assertEquals(0, cinema239[1] % 2);
        assertEquals(1080, cinema239[1]);

        // 2. Account switch model isolation
        ProNleProjectModel.INSTANCE.aspectRatio = "1:1";
        ProNleProjectModel.INSTANCE.compressorEnabled = true;
        ProNleProjectModel.INSTANCE.speedRamp.constantSpeed = 2.0f;
        ProNleProjectModel.INSTANCE.resetForAccountSwitch();
        assertEquals("9:16", ProNleProjectModel.INSTANCE.aspectRatio);
        assertFalse(ProNleProjectModel.INSTANCE.compressorEnabled);
        assertEquals(1.0f, ProNleProjectModel.INSTANCE.speedRamp.constantSpeed, 0.001f);

        // 3. PhotoLayerEngine layer summary serialization
        com.acf.standalone.media.PhotoLayerEngine.EditorLayer adj =
                new com.acf.standalone.media.PhotoLayerEngine.EditorLayer(
                        com.acf.standalone.media.PhotoLayerEngine.LayerType.ADJUSTMENT_LAYER, "Warm Grade");
        adj.blendMode = "Screen";
        adj.maskMode = "Radial";
        String summary = com.acf.standalone.media.PhotoLayerEngine.serializeLayerSummary(
                java.util.Collections.singletonList(adj));
        assertTrue(summary.contains("ADJUSTMENT_LAYER"));
        assertTrue(summary.contains("Warm Grade"));
    }

    @Test
    public void testMasterFinalSecurityAndFfmpegPipContracts() {
        // 1. SafeLog redaction across all key/token patterns
        String raw = "Authorization: Bearer abc.def.ghi key=AIzaSyDummyKey1234567890 sk-proj-1234567890abcd eyJhbGciOiJIUzI1NiJ9.payload123.sig456";
        String redacted = com.acf.standalone.core.SafeLog.redact(raw);
        assertFalse(redacted.contains("abc.def.ghi"));
        assertFalse(redacted.contains("AIzaSyDummyKey1234567890"));
        assertFalse(redacted.contains("sk-proj-1234567890abcd"));
        assertFalse(redacted.contains("eyJhbGciOiJIUzI1NiJ9"));
        assertTrue(redacted.contains("Bearer [REDACTED]"));
        assertTrue(redacted.contains("[JWT_REDACTED]"));

        // 2. PIP overlay coordinate scaling matches target canvas dimensions
        ProNleProjectModel.PipTrackItem pip = new ProNleProjectModel.PipTrackItem();
        pip.xNorm = 0.5f;
        pip.yNorm = 0.25f;
        pip.scale = 0.5f;
        String pip1080p = VideoTimelineController.buildPipOverlayFilter(pip, 1920, 1080, "[p0]", "[0:v:0]", "[vout]");
        assertTrue(pip1080p.contains("scale=960:-2"));
        assertTrue(pip1080p.contains("overlay="));

        // 3. Export byte estimation across formats/codecs
        ProNleProjectModel.INSTANCE.exportSettings.format = "MP4";
        ProNleProjectModel.INSTANCE.exportSettings.codec = "H.264";
        ProNleProjectModel.INSTANCE.exportSettings.bitrateMbps = 18;
        long h264Bytes = ProNleProjectModel.INSTANCE.estimateExportBytes(10_000L);
        ProNleProjectModel.INSTANCE.exportSettings.codec = "HEVC";
        long hevcBytes = ProNleProjectModel.INSTANCE.estimateExportBytes(10_000L);
        assertTrue(hevcBytes < h264Bytes);
        ProNleProjectModel.INSTANCE.exportSettings.format = "GIF";
        long gifBytes = ProNleProjectModel.INSTANCE.estimateExportBytes(10_000L);
        assertTrue(gifBytes > 0L);
        ProNleProjectModel.INSTANCE.exportSettings.format = "MP4";
        ProNleProjectModel.INSTANCE.exportSettings.codec = "H.264";
    }

    @Test
    public void testPhase11SafeLogCaseInsensitiveRedaction() {
        String raw = "url?key=demoSecret123456&api_key=anotherSecret789 apiKey:colonSecret456";
        String redacted = com.acf.standalone.core.SafeLog.redact(raw);
        assertFalse(redacted.contains("demoSecret123456"));
        assertFalse(redacted.contains("anotherSecret789"));
        assertFalse(redacted.contains("colonSecret456"));
    }
}
