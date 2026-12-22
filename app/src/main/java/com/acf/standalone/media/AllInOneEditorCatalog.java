package com.acf.standalone.media;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AllInOneEditorCatalog {

    public enum Zone {
        FREE_PHOTO_STUDIO,
        FREE_VIDEO_AUDIO_STUDIO,
        BYOK_AI_STUDIO
    }

    public static class FeatureSpec {
        public final String id;
        public final String name;
        public final String group;
        public final Zone zone;
        public final boolean requiresApiKey;
        public final String controlType; // SLIDER, TEXT, SELECTOR, AI_PROMPT, ACTION
        public final String defaultParam;

        public FeatureSpec(String id, String name, String group, Zone zone, boolean requiresApiKey, String controlType, String defaultParam) {
            this.id = id;
            this.name = name;
            this.group = group;
            this.zone = zone;
            this.requiresApiKey = requiresApiKey;
            this.controlType = controlType;
            this.defaultParam = defaultParam;
        }
    }

    // 1. ALL PHOTO EDITING FEATURES (100% Free & Offline)
    public static List<FeatureSpec> getPhotoStudioFeatures() {
        return Arrays.asList(
            new FeatureSpec("p_crop_rotate", "Crop & Rotate (90°/Free)", "1. Transform", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "1:1|4:5|16:9|Rotate 90°"),
            new FeatureSpec("p_flip", "Flip Photo (Horizontal / Vertical)", "1. Transform", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "Flip Horizontal|Flip Vertical"),
            new FeatureSpec("p_brightness", "Brightness Adjustment", "2. Light & Color", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "0"),
            new FeatureSpec("p_contrast", "Contrast Adjustment", "2. Light & Color", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "100"),
            new FeatureSpec("p_saturation", "Saturation", "2. Light & Color", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "100"),
            new FeatureSpec("p_exposure", "Exposure", "2. Light & Color", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "0"),
            new FeatureSpec("p_highlights_shadows", "Highlights & Shadows", "2. Light & Color", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "50"),
            new FeatureSpec("p_temp_tint", "Temperature & Tint", "2. Light & Color", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "0"),
            new FeatureSpec("p_hsl", "HSL Color Editing (Hue/Sat/Lum)", "3. Pro Grading", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "Red|Green|Blue|Yellow|Cyan|Magenta"),
            new FeatureSpec("p_rgb_curves", "RGB Curves", "3. Pro Grading", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "Master RGB|Red Channel|Green Channel|Blue Channel"),
            new FeatureSpec("p_filters", "Photo Filters (Cinema, Warm, B&W, Vintage)", "4. Filters & Optics", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "Cinematic|Golden Hour|Noir B&W|Kodak 35mm|Tokyo Neon"),
            new FeatureSpec("p_blur", "Blur Effects (Gaussian / Motion)", "4. Filters & Optics", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "15"),
            new FeatureSpec("p_bg_blur", "Background Blur (DSLR Bokeh)", "4. Filters & Optics", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "25"),
            new FeatureSpec("p_sharpen", "Sharpen & Clarity", "4. Filters & Optics", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "30"),
            new FeatureSpec("p_vignette", "Vignette", "4. Filters & Optics", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "40"),
            new FeatureSpec("p_hdr", "HDR Effect", "4. Filters & Optics", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "50"),
            new FeatureSpec("p_retouch", "Photo Retouch, Skin Smooth & Face Beauty", "5. Beauty & Retouch", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "45"),
            new FeatureSpec("p_teeth_eye", "Teeth Whitening & Eye Enhancement", "5. Beauty & Retouch", Zone.FREE_PHOTO_STUDIO, false, "SLIDER", "35"),
            new FeatureSpec("p_text", "Text on Photo & Custom Fonts Import (.ttf)", "6. Overlays & Layers", Zone.FREE_PHOTO_STUDIO, false, "TEXT", "NEXORA STUDIO"),
            new FeatureSpec("p_stickers", "Stickers & Emojis", "6. Overlays & Layers", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "Fire|Crown|Heart|Sparkles|Subscribe|100%"),
            new FeatureSpec("p_frames_collage", "Photo Frames & Multi-Grid Collage", "6. Overlays & Layers", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "2-Grid Split|3-Grid Story|4-Grid Square|Polaroid Frame"),
            new FeatureSpec("p_brush_png", "Drawing Brush, PNG Overlay & Unlimited Layers", "6. Overlays & Layers", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "Neon Brush|Soft Marker|Import PNG Layer"),
            new FeatureSpec("p_watermark", "Custom Watermark & Batch Photo Edit", "7. Pro & Export", Zone.FREE_PHOTO_STUDIO, false, "TEXT", "@unknownverse_2.o"),
            new FeatureSpec("p_export", "Export Photo (JPG / PNG / WebP • 4K)", "7. Pro & Export", Zone.FREE_PHOTO_STUDIO, false, "SELECTOR", "JPG (High Quality)|PNG (Lossless)|WebP (Compact)")
        );
    }

    // 2, 4, 5, 6, 7, 8, 9. ALL VIDEO, AUDIO, EFFECTS, TEXT, TEMPLATES, PRO & EXPORT FEATURES (100% Free & Offline)
    public static List<FeatureSpec> getVideoStudioFeatures() {
        return Arrays.asList(
            // Video Editing
            new FeatureSpec("v_import_cut", "Video Import, Cut, Trim, Split & Merge", "1. Video Timeline", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "ACTION", "Open Multi-Track Timeline"),
            new FeatureSpec("v_transform", "Video Crop, Rotate & Flip", "1. Video Timeline", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "9:16 Reels|16:9 YouTube|1:1 Post|Rotate 90°|Flip H"),
            new FeatureSpec("v_multitrack", "Multi-Layer Timeline, PIP & Video Overlay", "1. Video Timeline", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SLIDER", "100"),
            new FeatureSpec("v_speed", "Speed Control (Slow-Mo 0.25x / Fast 4x / Speed Ramp)", "2. Speed & Motion", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "0.25x Super Slow|0.5x Smooth Slow|1.5x Fast|2x Timelapse|Hero Ramp"),
            new FeatureSpec("v_reverse_freeze", "Reverse Video, Freeze Frame & Zoom In/Out", "2. Speed & Motion", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Reverse Clip|3s Freeze Frame|Ken Burns Zoom In|Zoom Out"),
            new FeatureSpec("v_keyframe", "Advanced Keyframe Animation & Motion Tracking", "2. Speed & Motion", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "ACTION", "Add Keyframe at Playhead"),
            new FeatureSpec("v_stabilize", "Video Stabilization & Motion Blur", "2. Speed & Motion", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SLIDER", "50"),
            new FeatureSpec("v_chroma_mask", "Chroma Key (Green Screen) & Shape Masking", "3. Compositing & Color", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Green Screen (#00FF00)|Blue Screen|Circle Mask|Split Mask"),
            new FeatureSpec("v_grading_lut", "Color Grading, Video Filters & .CUBE LUT Import", "3. Compositing & Color", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Teal & Orange|Kodak Cinema|Tokyo Night|Import .CUBE LUT"),
            new FeatureSpec("v_denoise", "Video Noise Reduction & Opacity Control", "3. Compositing & Color", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SLIDER", "40"),
            // Effects & Transitions
            new FeatureSpec("fx_pack", "3D, Glitch, Neon, Shake, Blur, Flash, Cinematic, VHS, Retro, Light Leak, Particle & RGB FX", "4. Effects & Transitions", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Cyber Glitch|Neon Edge|Bass Shake|VHS 1998|Golden Light Leak|RGB Split"),
            new FeatureSpec("fx_transitions", "Zoom, Slide, Fade, Spin, Mask & Custom Transitions", "4. Effects & Transitions", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Cross Fade|Whip Zoom|3D Spin|Slide Left|Circle Mask Wipe"),
            // Text & Captions
            new FeatureSpec("txt_titles", "Stylish Text, 3D Text, Gradient, Shadow, Outline & Custom Fonts", "5. Text & Subtitles", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "TEXT", "Enter Video Title / Shayari"),
            new FeatureSpec("txt_captions", "Subtitle Editor, Text Animation & Text Tracking", "5. Text & Subtitles", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Typewriter|Pop Bounce|Karaoke Word Sync|Fade Up"),
            // Audio Editing
            new FeatureSpec("aud_music_rec", "Add Music, Extract Audio & Voice Recording", "6. Audio Studio", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "ACTION", "Extract Audio / Record Voiceover"),
            new FeatureSpec("aud_fx_eq", "Voice Changer, Noise Reduction, Audio Equalizer & Volume", "6. Audio Studio", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Deep Bass|Chipmunk|Studio Podcast EQ|Robot|Echo Hall"),
            new FeatureSpec("aud_mix_beat", "Multi-Audio Tracks, Fade In/Out, Beat Sync, SFX, TTS & Speech-to-Text", "6. Audio Studio", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Auto Beat Markers|Fade In/Out (2s)|Offline TTS Voice|Speech-to-Text"),
            // Templates & Pro Tools
            new FeatureSpec("tpl_library", "Reels, Story, YT Intro, Birthday, Wedding, Cinematic, Slideshow & Beat Templates", "7. Templates & Pro", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "Trending Reel 9:16|YouTube Intro|Birthday Wishes|Wedding Highlight|Photo Slideshow"),
            new FeatureSpec("pro_tools", "Proxy Editing, Frame-by-Frame, Undo/Redo, Auto Backup & Draft Resume", "7. Templates & Pro", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "ACTION", "Save Project Backup"),
            // Export Features
            new FeatureSpec("exp_video", "Export: 720p / 1080p / 2K / 4K • 24/30/60 FPS • Custom Bitrate • MP4/MOV • No Watermark", "8. Video Export", Zone.FREE_VIDEO_AUDIO_STUDIO, false, "SELECTOR", "1080p 30FPS MP4|1080p 60FPS MP4|2K 30FPS MP4|4K 60FPS MOV|720p 30FPS MP4")
        );
    }

    // 3. ALL AI FEATURES (BYOK — Requires User's Own API Key in KeyVault)
    public static List<FeatureSpec> getByokAiFeatures() {
        return Arrays.asList(
            new FeatureSpec("ai_photo_enhancer", "AI Photo Enhancer & AI Face Enhancement", "AI Photo & Face", Zone.BYOK_AI_STUDIO, true, "AI_PROMPT", "Enhance facial sharpness and natural skin texture"),
            new FeatureSpec("ai_upscaler", "AI Image Upscaler & AI Video Upscaler (4K)", "AI Super-Res", Zone.BYOK_AI_STUDIO, true, "SELECTOR", "2x Crisp Upscale|4x Ultra HD Upscale"),
            new FeatureSpec("ai_bg_tools", "AI Background Remover, Smart Cutout & BG Changer", "AI Vision", Zone.BYOK_AI_STUDIO, true, "AI_PROMPT", "Remove background or replace with cinematic studio backdrop"),
            new FeatureSpec("ai_object_expand", "AI Object Eraser & AI Image Expand (Outpaint)", "AI Magic Edit", Zone.BYOK_AI_STUDIO, true, "AI_PROMPT", "Erase unwanted object cleanly"),
            new FeatureSpec("ai_generators", "AI Image Generator, AI Video Generator & Image-to-Video", "AI Generative", Zone.BYOK_AI_STUDIO, true, "AI_PROMPT", "Cinematic cyberpunk neon street at night, 8k"),
            new FeatureSpec("ai_stylize", "AI Portrait Maker, AI Cartoon Effect, AI Anime Effect & Relighting", "AI Style & Light", Zone.BYOK_AI_STUDIO, true, "SELECTOR", "Studio Portrait|3D Pixar Cartoon|Japanese Anime|Golden Rim Relight"),
            new FeatureSpec("ai_video_motion", "AI Video Enhancer & AI Slow Motion (Optical Flow)", "AI Video Motion", Zone.BYOK_AI_STUDIO, true, "SELECTOR", "60fps Optical Flow|120fps Super Slow-Mo|Denoise & Sharpen"),
            new FeatureSpec("ai_audio_suite", "AI Auto Captions, AI Voice Cleaner & AI Noise Removal", "AI Audio", Zone.BYOK_AI_STUDIO, true, "SELECTOR", "Hindi/English Auto Captions|Studio Voice Cleaner|Remove Wind/Fan Noise")
        );
    }

    public static Map<String, List<FeatureSpec>> groupByCategory(List<FeatureSpec> items) {
        Map<String, List<FeatureSpec>> grouped = new LinkedHashMap<>();
        for (FeatureSpec item : items) {
            if (!grouped.containsKey(item.group)) {
                grouped.put(item.group, new ArrayList<>());
            }
            grouped.get(item.group).add(item);
        }
        return grouped;
    }
}
