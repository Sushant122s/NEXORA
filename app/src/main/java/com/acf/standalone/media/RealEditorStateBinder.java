package com.acf.standalone.media;

import java.util.Locale;

public class RealEditorStateBinder {

    public static final VideoEditorEngine.EditConfig SHARED_VIDEO_CFG = new VideoEditorEngine.EditConfig();

    public static void applyToPhotoEngine(PhotoEditorEngine engine, String featureId, String param) {
        if (engine == null) return;
        PhotoEditorEngine.PhotoState st = engine.getState();
        String p = param != null ? param.trim() : "";
        String lower = p.toLowerCase(Locale.US);

        try {
            if ("p_brightness".equals(featureId)) {
                st.brightness = (Float.parseFloat(p) - 50f) * 2.2f;
            } else if ("p_contrast".equals(featureId)) {
                st.contrast = 0.4f + (Float.parseFloat(p) / 80f);
            } else if ("p_saturation".equals(featureId)) {
                st.saturation = Float.parseFloat(p) / 50f;
            } else if ("p_exposure".equals(featureId)) {
                st.exposure = 0.5f + (Float.parseFloat(p) / 100f);
            } else if ("p_temp_tint".equals(featureId)) {
                st.warmth = (Float.parseFloat(p) - 50f) * 1.4f;
            } else if ("p_tint".equals(featureId)) {
                st.tint = (Float.parseFloat(p) - 50f) * 1.4f;
            } else if ("p_hdr".equals(featureId)) {
                st.hdrBoost = Float.parseFloat(p) / 100f;
                st.vignette = (Float.parseFloat(p) / 100f) * 0.65f;
            } else if ("p_vignette".equals(featureId)) {
                st.vignette = Float.parseFloat(p) / 100f;
            } else if ("p_blur".equals(featureId)) {
                st.blurRadius = Math.round((Float.parseFloat(p) / 100f) * 18f);
                st.bokehStrength = 0;
            } else if ("p_bg_blur".equals(featureId)) {
                st.bokehStrength = Math.round((Float.parseFloat(p) / 100f) * 20f);
                st.blurRadius = 0;
            } else if ("p_sharpen".equals(featureId)) {
                st.sharpenBoost = Float.parseFloat(p) / 100f;
            } else if ("p_retouch".equals(featureId)) {
                float v = Float.parseFloat(p) / 100f;
                st.brightness = 18f * v;
                st.warmth = 10f * v;
                st.contrast = 1.0f + (0.1f * v);
            } else if ("p_hsl".equals(featureId)) {
                if (lower.contains("red")) st.hslPreset = 1;
                else if (lower.contains("green")) st.hslPreset = 2;
                else if (lower.contains("blue") || lower.contains("cyan")) st.hslPreset = 3;
                else if (lower.contains("yellow") || lower.contains("skin")) st.hslPreset = 4;
                else st.hslPreset = 0;
            } else if ("p_duotone".equals(featureId)) {
                if (lower.contains("cyber")) st.duotonePreset = 1;
                else if (lower.contains("sunset")) st.duotonePreset = 2;
                else if (lower.contains("matrix")) st.duotonePreset = 3;
                else st.duotonePreset = 0;
            } else if ("p_pixelate".equals(featureId)) {
                st.pixelatePrivacy = !st.pixelatePrivacy;
            } else if ("p_frames_collage".equals(featureId)) {
                if (lower.contains("polaroid")) st.frameStyle = 1;
                else if (lower.contains("cinema")) st.frameStyle = 2;
                else if (lower.contains("neon")) st.frameStyle = 3;
                else st.frameStyle = 0;
            } else if ("p_crop_rotate".equals(featureId)) {
                if (lower.contains("rotate")) st.rotationDeg = (st.rotationDeg + 90) % 360;
                else if (lower.contains("1:1")) st.cropIndex = 1;
                else if (lower.contains("4:5")) st.cropIndex = 5;
                else if (lower.contains("9:16")) st.cropIndex = 2;
                else if (lower.contains("16:9")) st.cropIndex = 3;
                else st.cropIndex = 0;
            } else if ("p_flip".equals(featureId)) {
                if (lower.contains("horizontal")) st.flipH = !st.flipH;
                else st.flipV = !st.flipV;
            } else if ("p_filters".equals(featureId)) {
                if (lower.contains("natural") || lower.contains("reset")) st.filterIndex = 0;
                else if (lower.contains("kodak") || lower.contains("golden")) st.filterIndex = 1;
                else if (lower.contains("neon")) st.filterIndex = 2;
                else if (lower.contains("noir") || lower.contains("b&w")) st.filterIndex = 3;
                else if (lower.contains("cinema")) st.filterIndex = 4;
                else st.filterIndex = 5;
            } else if ("p_text".equals(featureId) || "p_watermark".equals(featureId)) {
                st.watermarkText = p;
            }

            if (engine.hasImage()) {
                engine.renderPreview();
            }
        } catch (Throwable ignored) {}
    }

    public static void applyToVideoConfig(String featureId, String param) {
        VideoEditorEngine.EditConfig cfg = SHARED_VIDEO_CFG;
        String p = param != null ? param.trim() : "";
        String lower = p.toLowerCase(Locale.US);

        try {
            if ("v_speed".equals(featureId)) {
                if (lower.contains("0.25")) cfg.speedFactor = 0.25;
                else if (lower.contains("0.5")) cfg.speedFactor = 0.5;
                else if (lower.contains("1.5")) cfg.speedFactor = 1.5;
                else if (lower.contains("2.5") || lower.contains("2x")) cfg.speedFactor = 2.0;
                else if (lower.contains("4x")) cfg.speedFactor = 4.0;
                else cfg.speedFactor = 1.0;
            } else if ("v_transform".equals(featureId)) {
                if (lower.contains("9:16")) cfg.ratioPreset = 3;
                else if (lower.contains("16:9")) cfg.ratioPreset = 4;
                else if (lower.contains("1:1")) cfg.ratioPreset = 5;
                else if (lower.contains("rotate")) cfg.transformPreset = 2;
                else if (lower.contains("flip")) cfg.transformPreset = 1;
                else cfg.ratioPreset = 0;
            } else if ("v_reverse_freeze".equals(featureId)) {
                if (lower.contains("reverse")) cfg.reverseVideo = !cfg.reverseVideo;
                else if (lower.contains("zoom")) cfg.animationPreset = 2;
                else if (lower.contains("beat")) cfg.animationPreset = 3;
                else cfg.animationPreset = 1;
            } else if ("v_keyframe".equals(featureId)) {
                cfg.keyframeCurve = p;
                cfg.animationPreset = lower.contains("bounce") || lower.contains("elastic") ? 3 : 2;
            } else if ("v_grading_lut".equals(featureId)) {
                if (lower.contains("teal") || lower.contains("kodak")) cfg.filterPreset = 1;
                else if (lower.contains("neon")) cfg.filterPreset = 2;
                else if (lower.contains("noir") || lower.contains("b&w")) cfg.filterPreset = 4;
                else if (lower.contains("golden")) cfg.filterPreset = 6;
                else cfg.filterPreset = 0;
            } else if ("fx_pack".equals(featureId) || "v_chroma_mask".equals(featureId)) {
                if (lower.contains("glitch") || lower.contains("rgb")) cfg.proFxPreset = 1;
                else if (lower.contains("neon")) cfg.proFxPreset = 2;
                else if (lower.contains("vhs")) cfg.proFxPreset = 3;
                else if (lower.contains("letterbox") || lower.contains("cinema")) cfg.proFxPreset = 4;
                else if (lower.contains("chroma") || lower.contains("green")) cfg.proFxPreset = 5;
                else cfg.proFxPreset = 0;
            } else if ("txt_titles".equals(featureId) || "txt_captions".equals(featureId)) {
                cfg.watermarkText = p;
            } else if ("aud_fx_eq".equals(featureId)) {
                if (lower.contains("podcast")) cfg.audioEqPreset = 1;
                else if (lower.contains("bass")) cfg.audioEqPreset = 2;
                else if (lower.contains("noise") || lower.contains("clean")) cfg.audioEqPreset = 3;
                else if (lower.contains("deep")) cfg.voiceFxMode = 1;
                else if (lower.contains("chipmunk")) cfg.voiceFxMode = 2;
                else if (lower.contains("echo")) cfg.voiceFxMode = 3;
                else { cfg.audioEqPreset = 0; cfg.voiceFxMode = 0; }
            } else if ("aud_mix_beat".equals(featureId)) {
                if (lower.contains("fade")) cfg.audioFadeInOut = true;
                if (lower.contains("beat")) cfg.animationPreset = 3;
            } else if ("exp_video".equals(featureId)) {
                if (lower.contains("4k")) cfg.ratioPreset = 1;
                else if (lower.contains("1080p")) cfg.ratioPreset = 3;
                if (lower.contains("60fps")) cfg.fpsPreset = 3;
                else if (lower.contains("24fps")) cfg.fpsPreset = 1;
                else cfg.fpsPreset = 2;
            }
        } catch (Throwable ignored) {}
    }
}
