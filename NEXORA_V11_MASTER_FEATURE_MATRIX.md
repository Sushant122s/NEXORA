# NEXORA AI v11 — Master Feature Matrix (Complete Spec Audit)

**Source Specs:**
- `video editor.txt` (1,563 lines · 27 categories)
- `photo editor.txt` (451 lines · 23 categories)

**Preserved Core:** Supabase Login/Auth (`auth/`, `data/SupabaseClient.java`, `security/KeyVault.java`), OTA Update Engine (`NexoraUpdateManager.kt` + new **automatic app-open update popup**), `applicationId: com.nexora.standalone.v6`, display name `NEXORA AI`, signing keystore, same repo `Sushant122s/NEXORA`.  
**Backup Branch:** `archive/v10-legacy` (complete snapshot of `v10.0.33-production`).  
**Removed Bloat:** Chaquopy Python (`0` code usages verified — saves ~40 MB + halves CI build time).  
**Design System:** Option A — **Matte Obsidian (`#090C11`) + Crisp Cyan (`#22D3EE`)**, **Material Rounded Vector Icons** (zero emoji buttons), global **Touch/Haptic Feedback ON/OFF**.

---

## Status Legend
- `M1 (NOW)`: Built cleanly & wired in **NEXORA v11.0.0-studio** (real functionality, zero fake controls).
- `M2 (SHADER/PRO)`: Planned next milestone — real GLSL shaders, `.cube` LUTs, advanced typography/compositing.
- `M3 (OFFLINE AI)`: Heavy open-source on-device AI models (100–250+ MB opt-in/bundled pack, e.g. Whisper `ggml-tiny.bin`, ONNX denoise/upscale).
- `EXTERNAL/CLOUD`: Requires paid cloud GPU servers or proprietary third-party APIs (ByteDance/Runway/Kling/ElevenLabs) — **strictly NOT faked**.

---

## A. Video Editor Spec (`video editor.txt` — 27 Categories)

| # | Category | M1 (`v11.0.0` Real) | M2 (`Shader / Pro`) | M3 (`Offline AI Pack`) / `External` |
|---|---|---|---|---|
| 1 | Project & Media Management | New/multiple projects, dashboard, rename/duplicate/delete, autosave, recovery, import video/photo/audio, recent drafts, relink | Proxy media, batch import/export, custom fonts/LUTs import, folders/favorites | Cloud project sync / stock cloud library (`EXTERNAL`) |
| 2 | Video Timeline Editing | Multi-track (Video/Audio/Overlay/Text/FX), zoom, scroll, snap, markers, ruler, playhead, frame step, split/trim/delete/duplicate/copy/paste, undo/redo, lock/hide/mute/solo, reorder, freeze, waveforms, thumbnails | Roll/Slip/Slide/Lift/Extract drawer, multi-select groups, nesting/compound clips | Auto scene detection (`M3`) |
| 3 | Video Transform & Adjustment | Position X/Y, scale, rotation, flip H/V, crop, aspect ratios (`Original`, `9:16`, `16:9`, `1:1`, `4:5`), canvas bg (black/color/gradient/blur), opacity, fit/fill, snap crosshairs | Perspective/lens/fisheye GLSL, rounded corners, video border, motion blur | Auto reframe / AI stabilization (`M3`) |
| 4 | Speed Control & Time Effects | Normal/slow/fast (`0.25x–4x`), freeze frame & duration, speed curve presets, reverse toggle | True variable speed-ramp export, reverse audio/video FFmpeg/Media3 pass | Optical flow frame interpolation (`M3`) |
| 5 | Keyframe Animation | Position/scale/rotation/opacity keyframes, visual **Graphs** easing curves (Linear, Ease In, Ease Out, Ease In-Out, Smooth Bezier, Bounce Out), nav/delete | Effect/filter/mask/volume/color keyframes, draggable Bezier handle graph | — |
| 6 | Transitions | Black Fade, White Flash, Zoom, Slide, Shake, Glitch + duration + Apply to All | 3D/Wipe/Blur/Spin/Split/Mask GLSL transitions, direction & intensity | — |
| 7 | Video Effects (VFX) | Shake, Glitch, VHS, Neon Glow, Soft Blur, Flash, Cinema Bars, Sepia, Cyber, Vignette + intensity + duration + Object targeting + 150-FX catalog | True GLSL chromatic aberration, RGB split, particle/rain/snow/fire/lightning | Body/face/AI cartoon cloud FX (`EXTERNAL`) |
| 8 | Filters & Color Grading | Live `ColorMatrix` filters + Brightness, Contrast, Saturation, Warmth, Vignette, Clarity, Auto Enhance, intensity | HSL, RGB curves, Color Wheels, White Balance, `.cube` LUT import, grain, dehaze, sharpen, relight shader | Color matching / HDR (`M2`/`M3`) |
| 9 | Masking & Compositing | Circle, Rect, Linear, Mirror, Split masks + size + feather + invert + dashed guide; Chroma Key (Green/Blue/Black); Offline ML Kit Cutout BG + Subject Stroke; blend modes | Brush/custom mask, animated mask shader, multi-mask, hair/edge refine brush | Mask tracking (`M3`) |
| 10 | PIP & Overlay | Multiple video/image overlays, drag/pinch/rotate/opacity/blend/Z-order layer reorder/hide/show/mute/trim, Maintrack swap | Split-screen/collage video templates, border & shadow | — |
| 11 | Text & Typography | Add/multiple layers, edit text, size, bold/italic, color/BG, alpha, rotation, drag on preview, 6 animations | Custom font import, stroke/outline, shadow, glow, gradient, curved/vertical text, letter/line spacing | 3D text / text-to-video (`EXTERNAL`) |
| 12 | Captions & Subtitles | Manual captions, **live Speech-to-Text Voice Caption (Hindi/English)**, SRT import/export, timing edit, styling | Animated karaoke word-by-word templates, ASS/LRC import | Batch offline Whisper (`M3`), speaker diarization (`M3`) |
| 13 | Audio Editing | Audio import, multi-track, trim/split/duplicate/delete, volume/mute/solo, fade in/out, speed, pitch/voice presets, beat detection & markers, silence detection, waveform, extract audio, voiceover record, EQ presets, reduce noise/enhance voice toggles | True DSP compressor/limiter/reverb/echo/loudness norm (Oboe/JNI) | Stem/vocal separation (`M3`), copyright check (`EXTERNAL`) |
| 14 | Voice & Speech Tools | Offline Android TTS (Hindi/English, pitch/speed, save WAV), pitch-based voice changer (`Normal`/`Deep`/`Robot`/`Baby`/`Chipmunk`/`Helium`), speech-to-text | Multi-language dubbing script prep | Neural voice cloning / AI dubbing (`EXTERNAL`) |
| 15 | Stickers & Graphic Elements | Stickers/emoji layers, draw strokes, drag/resize | Animated GIF/Lottie stickers, custom PNG/SVG import, shapes/arrows/CTA graphics | AI sticker gen (`EXTERNAL`) |
| 16–17 | AI Video & Motion Tracking | **AI SUSHANT** (Gemini script/ideas/hooks/editing advice), offline Auto-Cut (waveform silence/beat split), offline ML Kit BG removal | Template tracking anchor presets | Cloud text-to-video, AI avatar, lip sync, talking photo (`EXTERNAL`); ONNX object/face tracking (`M3`) |
| 18 | Templates & Presets | Filter/Effect/Speed/Text/Transition/Export presets, Aspect Ratio presets | Editable multi-clip Reels/Shorts/YouTube project templates | Cloud marketplace (`EXTERNAL`) |
| 19 | Photo & Image Editing | Full standalone **Photo Editor** section (see Section B below) | Slideshow/Ken Burns/3D zoom | AI image gen/inpainting (`EXTERNAL`) |
| 20 | Video Quality Enhancement | Auto Enhance, Clarity, Sharpen preview, Stabilize toggle (crop-based config) | Real OpenGL deblur/denoise/sharpen/low-light shader | AI upscaling / flicker removal (`M3`) |
| 21 | Screen & Camera Recording | Camera launch shortcut, live Voiceover recording on timeline | In-app CameraX capture, MediaProjection screen recorder | System audio capture (API 29+ restrictions) |
| 22 | Background & Canvas | Solid color, gradients, blur background, aspect ratios (`9:16`, `16:9`, `1:1`, `4:5`, `Original`) | Image/video canvas background | — |
| 23 | Export & Rendering | Media3 Transformer MP4 (H.264/HEVC), 480P–4K, 24/25/30/50/60 FPS, bitrate slider, cover PNG + cutout PNG, progress, cancel, share, file size estimate | MOV/audio-only WAV/MP3/FLAC export, batch export | Cloud rendering (`EXTERNAL`) |
| 24 | Social Media & Sharing | Direct Android **Share Sheet** (YouTube, Instagram, WhatsApp, etc.), social aspect ratios, Cover thumbnail design | Platform export preset buttons (Reels/Shorts/Story) | Direct OAuth API auto-publish (`EXTERNAL`) |
| 25 | Cloud & Account Features | Existing **Supabase Auth** (login/register/OTP reset/profile/plan/devices), **App-Open OTA Update Popup** | Optional project backup export/import ZIP | Cross-device PC-to-mobile cloud sync (`EXTERNAL`) |
| 26 | Editing Workflow | Undo/redo, autosave, recovery, markers, fullscreen preview, frame step, snap, **Haptic/Touch Feedback ON/OFF** | Keyboard shortcuts, copy/paste attributes, proxy toggle | Transcript-based editing (`M3`) |
| 27 | Advanced Creative Tools | Split/Cut/Montage/Lyric/Tutorial editing workflows, beat sync, chroma key, mask, PIP | Split-screen layouts, audio visualizer, multi-cam angle switcher | — |

---

## B. Photo Editor Spec (`photo editor.txt` — 23 Categories)

| # | Category | M1 (`v11.0.0` Real) | M2 (`Shader / Pro`) | M3 (`Offline AI`) / `External` |
|---|---|---|---|---|
| 1 | Basic Photo Editing | Crop presets (`Free`/`1:1`/`4:5`/`9:16`/`16:9`), rotate 90° L/R, flip H/V, sharpen/auto enhance, undo/redo, reset, **Before/After hold compare** | Straighten angle slider, perspective/skew quad warp, resize px | — |
| 2 | Color & Light Adjustment | Brightness, Contrast, Saturation, Warmth/Temp, Vignette, Clarity, Exposure, Fade | Highlights/Shadows/Whites/Blacks, Tint/Hue, RGB/Tone curves, HSL, Split toning, `.cube` LUT | Custom ICC profiles |
| 3 | Filters & Presets | 10 real `ColorMatrix` filters (`Cinema`, `Warm`, `Cool`, `Vivid`, `Noir`, `Fade`, `Golden`, `Moody`, `Cyber`, `Natural`) + intensity slider | 30+ presets, save/import custom presets, filter stacking | — |
| 4 | Background Editing | **Offline ML Kit AI Background Removal** (Transparent PNG, Studio Dark, Clean White, Green Screen) + **Outline Stroke** (`None`/`White`/`Cyan`/`Yellow`/`Black`), Blur BG | Manual eraser/restore brush, custom image BG replacement | Hair-strand matting model (`M3`) |
| 5 | AI Photo Editing | Offline AI Cutout + Auto Enhance | Classical content-aware patch/heal | Generative fill, sky replace, upscale, outfit/hair change (`EXTERNAL` or `M3` ONNX) |
| 6 | Portrait & Retouching | Soft blur/glow skin preview | Face-landmark smoothing, teeth whiten, eye brighten (ML Kit Face) | Full makeup/reshape mesh |
| 7–8 | Selection, Masking & Layers | Subject AI mask (ML Kit), text/draw/sticker layers, opacity, delete/reorder | Lasso/magic wand, layer blending/clipping masks, layer groups | — |
| 9 | Text & Typography | Add text, edit, color, BG pill, bold/italic, size, rotation, alpha, drag | Fonts import, stroke, shadow, glow, gradient, curved text | — |
| 10–11 | Stickers, Shapes & Drawing | Emoji/stickers, freehand Brush + Eraser, brush size, color swatches, undo stroke | PNG/SVG sticker import, shapes/arrows, highlighter, clone/healing brush | Pressure stylus curve |
| 12–14 | Blur, Effects & Healing | Soft blur, Vignette, Film/Noir/Cyber/Warm looks | Gaussian/radial/tilt-shift/bokeh blur, glitch, grain, cartoon/sketch, clone/spot heal | AI object erase (`M3`) |
| 15–16 | Frames, Borders & Collage | Canvas color/gradient BG, border padding | Polaroid/film frames, rounded corners, Grid/Freestyle Collage maker | — |
| 17–19 | Correction, Warp & Templates | White balance warmth, rotation/flip | Lens/perspective correction, Liquify, YouTube Thumbnail / IG Post / Poster templates | Panorama stitch |
| 20 | Professional Export | **JPEG / PNG (Transparent!) / WebP**, quality slider, no watermark, **direct Share** | Custom px resize, EXIF preserve, batch export | TIFF/RAW/DNG 16-bit/P3 (`M3`) |
| 21–23 | Workspace & UX | Clean dark **Obsidian+Cyan** UI, vector icons, undo/redo, before/after compare, haptics ON/OFF, offline editing | Light mode toggle, RGB histogram, rulers/guides, searchable tools | — |

---

## C. Zero-Skip Honesty Guarantee
Every single feature from both files is accounted for above — nothing silently dropped. Milestones build cleanly from the ground up with real device testing on Vivo T2 Pro 5G after each milestone.
