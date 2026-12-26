# TASK-0009 — NEXORA FUTURE PRO MASTER TRANSFORMATION

**Project:** NEXORA Android Video Editor  
**Repository:** `Sushant122s/NEXORA`  
**Base branch:** `main`  
**Task file destination:** `AI_WORKFLOW/CHATGPT_TO_ANTIGRAVITY/TASK-0009_FUTURE_PRO_MASTER_TRANSFORMATION.md`  
**Linked report:** `RPT-0010_FUTURE_PRO_MASTER_TRANSFORMATION.md`  
**Current known production baseline:** `v10.0.21-production` / `versionCode 1021` (re-read the live repository before acting; never assume this remains current)  
**Release target:** one final production release only after the complete transformation acceptance gates pass. If the baseline is still 1021, the next version may be `10.0.22-production` / `1022`; otherwise increment from the verified current baseline.  
**Product owner / creator credit:** **Sushant Pandey**  
**Priority:** P0 — major product transformation  
**Execution mode:** autonomous, milestone-based, evidence-driven; continue through phases without asking for routine approvals.

---

## 0. MISSION — READ THIS FIRST

Transform NEXORA into a distinctive, futuristic, professional, mobile-first nonlinear video editor with advanced editing capabilities comparable in breadth and workflow quality to leading mobile editors such as CapCut, while maintaining a clearly original NEXORA identity. CapCut is a capability/workflow reference only. **Do not copy its logo, branding, proprietary assets, screen layouts, exact visual compositions, copywriting, or protected content.** Create an original NEXORA design language and interaction model.

This is not a UI-only task. Every delivered control must invoke a real operation. Every editing operation must persist correctly and, where applicable, render consistently in the live preview and final export. AI features must perform validated editing work, not merely display chat text. Existing working features, project files, user data, authentication, security controls, update verification, signing, and OTA infrastructure must be preserved.

### Product targets

1. Complete product-wide redesign: onboarding/login, home, editor, media/import, projects, templates, AI Lab, profile, settings, help, diagnostics, update screens, dialogs, sheets, empty states, error states, and all other reachable screens.
2. Professional multi-track timeline covering the complete 300-point specification in Section 12.
3. At least **150 distinct, genuinely implemented animation presets**.
4. At least **150 distinct, genuinely implemented video effects**.
5. At least **150 distinct, genuinely implemented transitions**.
6. Accurate live preview, frame-accurate scrubbing, and preview/export parity for every supported feature.
7. Fully functional Home hub: every visible control and tab has a working, tested destination/action.
8. Secure, useful Gemini API integration with project-aware editing assistance and safe, user-approved timeline actions.
9. Premium motion design and micro-interactions throughout the app, with accessibility, reduced-motion support, and performance safeguards.
10. The app may grow to **600 MB installed/download size if justified by real functionality**, but never inflate size with unused assets or duplicate native libraries. Prefer downloadable optional packs for large creative assets when technically appropriate.

**Important:** These are product targets, not permission to fake completion. An item counts as implemented only when its operation is wired, validated, persisted, previewed, exported where relevant, and tested. Unsupported items must be reported as incomplete with a reason and dependency.

---

## 1. EXECUTION CONTRACT AND SAFETY RULES

1. Start from the latest `origin/main` after the task PR is merged. Verify the actual HEAD SHA, current version, release state, open PRs, CI policy, and repository workflow files first.
2. Read `AI_WORKFLOW/PROJECT_STATUS.md`, all relevant previous reports, the current Smart Bug Detector implementation/report, the project architecture, and existing tests before modifying code.
3. Create a timestamped source backup or a recoverable Git checkpoint before risky refactors. Preserve the working tree and do not overwrite user data.
4. **Do not perform a blind rewrite.** Inventory both legacy Java/FFmpeg and Kotlin/Compose/Media3 stacks. Trace the launcher, navigation, editor entry points, timeline state, project persistence, preview renderer, export renderer, AI configuration, auth, and all reachable UI controls. Decide and document the canonical path before consolidating duplicate code.
5. Preserve project file backward compatibility. Use versioned, tested migrations. Never delete, rewrite, or auto-restore user projects/media without an explicit user-confirmed action and a verified backup.
6. Do not weaken updater certificate verification, APK signature checks, authentication, encryption, billing boundaries, Supabase RLS, network security, or CI/release protections.
7. Do not put Gemini API keys, signing credentials, Supabase service-role keys, tokens, or other secrets in source code, Git history, APK resources, logs, diagnostic reports, or screenshots.
8. No production database migration, live billing activation, paid external service commitment, or credential creation. Prepare a reviewed migration proposal only if required; do not execute it against production.
9. Do not silently upload projects, media, prompts containing private content, analytics, or diagnostic reports. Obtain clear user consent before any cloud transfer. Redact sensitive values from reports.
10. Do not claim physical-device tests, export tests, UI tests, security tests, or release verification unless the corresponding evidence exists.
11. Repository policy currently says GitHub Actions is the build/test source of truth. Re-read and follow the current policy; do not bypass it with unsupported local signing/build commands.
12. Preserve the existing OTA pipeline. Do not publish intermediate phases or incomplete internal milestones as production releases. Make **one final production release only after the applicable release gates pass**. Do not bypass an existing release gate to force publication.
13. If a genuine blocker requires credentials, user consent, paid resources, a destructive decision, or unavailable hardware, document the exact blocker, complete all safe independent work, and stop only at that boundary. Do not repeatedly ask routine questions.
14. Work autonomously through all planned phases. Update `PROJECT_STATUS.md` and the report after every milestone. Continue to the next milestone when its gate passes.
15. Do not close or merge unrelated historical PRs. The last observed project status showed old PR #2 and #4 open despite their tasks being marked completed; verify their current state and leave unrelated cleanup outside this task.

---

## 2. REQUIRED BASELINE AUDIT — PHASE 0

Before implementing, produce a reproducible baseline inventory:

### 2.1 Repository and architecture
- Current branch, HEAD SHA, versionName/versionCode, release tag, CI workflows, signing and OTA flow.
- Complete source/resource/native-library inventory and dependency versions.
- Current app launch flow, all activities, Compose navigation destinations, fragments/views, dialogs, bottom sheets, tabs, routes, and deep links.
- Trace which editor stack is actually launched and which code paths are reachable in production.
- Identify duplicate/overlapping timeline, project model, effects, transitions, masks, keyframes, AI, audio, preview, and export implementations.
- Identify dead/unreferenced code only with symbol/reference evidence. Do not remove it during the audit.
- Identify large classes and high-coupling modules; propose safe extraction order.

### 2.2 Full function audit
Create a screen-by-screen, control-by-control inventory. For every visible control record:
- Screen and component identifier.
- Intended behavior.
- Actual callback/route/service invoked.
- Data/state dependency.
- Persistence behavior.
- Preview/export effect, if applicable.
- Status: `WORKING`, `PARTIAL`, `UI_ONLY`, `BROKEN`, `DUPLICATE`, `UNREACHABLE`, or `NOT_VERIFIED`.
- Evidence: source path and line/symbol, test name, and/or device proof.

Explicitly audit all Home tabs currently known from the prior architecture report: `EDIT`, `TEMPLATES`, `AI_LAB`, `PROJECTS`, and `ME`, plus all controls discovered in the current branch. Discover the current live implementation rather than assuming the old report is still accurate.

### 2.3 Existing issue and diagnostics reconciliation
- Re-run current source/CI diagnostics and inspect the latest full device report if available.
- Reconcile stable issue fingerprints across scans. Do not leave stale findings as current without explanation.
- Specifically investigate the historical `NX-93EA2EFF` / saved-project-integrity false-positive history. The prior forensic report found that `extras_*.json` uses a different legitimate schema than `proj_*.json`; verify current code and current device data before changing lifecycle status.
- Add a `FALSE_POSITIVE` or equivalent explicit disposition if the current issue lifecycle schema lacks a safe way to distinguish a proven false positive from an unresolved issue. Preserve historical auditability.
- Investigate the existing lint baseline (`279 errors, 253 warnings` was reported on the last known main snapshot). Separate true lint errors, Media3 opt-in diagnostics, generated/dependency findings, and warnings; do not blanket suppress them.
- Inventory native `.so` files, ABI compatibility, duplicate/unused binaries, licenses/notices, and known vulnerability scan coverage. No removal without linkage/runtime proof.

### Phase 0 deliverables
- `RPT-0010` baseline section with architecture and screen/control inventory.
- Feature status matrix for all existing functionality.
- Risk register ordered Critical/High/Medium/Low.
- Architecture Decision Record identifying the canonical timeline/project/preview/export architecture and a reversible migration plan.
- Test baseline and known gaps.

**Gate 0:** No major redesign/refactor begins until the active application paths, project persistence, renderer/exporter paths, auth, AI key storage, and OTA/signing boundaries are understood and recorded.

---

## 3. ORIGINAL NEXORA DESIGN SYSTEM — PHASE 1

Create a complete design system before applying screen-by-screen redesign.

### 3.1 Brand identity
- Product name: `NEXORA`.
- Creator credit: `Created by Sushant Pandey` (tasteful, consistent, non-intrusive; do not put the full credit on every editing surface).
- Design must be original and recognizable as NEXORA, not a reskin of CapCut.
- Create original logo/wordmark treatments using project-owned vector resources. Do not imitate third-party trademarks.
- Establish a coherent visual system: color roles, typography scale, spacing, radii, elevation, surfaces, borders, icon family, motion tokens, and layout breakpoints.

### 3.2 Visual direction
Use a premium futuristic creative-studio aesthetic: cinematic dark surfaces with controlled luminous accents, strong hierarchy, restrained gradients, crisp typography, precise timeline visuals, tactile controls, and polished transitions. Avoid excessive neon, clutter, tiny text, low-contrast gray, glass effects that reduce readability, and decorative animations that slow editing.

Support:
- Dark theme as the primary studio experience.
- Light theme where currently supported or safely implementable.
- AMOLED-friendly dark surfaces where useful.
- Dynamic sizing for supported Android phones and screen densities.
- Accessibility contrast, content descriptions, touch targets, and font scaling.
- Reduced-motion mode and a setting to reduce or disable decorative animation.

### 3.3 Motion system
Create a reusable motion library with documented duration/easing tokens. Use consistent navigation transitions, sheet/dialog entry, button feedback, loading/skeleton states, timeline selection feedback, drag/drop feedback, success/error feedback, and subtle haptics only where appropriate. Avoid blocking transitions; editing operations must remain responsive. Respect Android reduced-motion/accessibility settings.

### 3.4 Required redesigned surfaces
- Splash/launch and onboarding.
- Login, sign-up, password reset, session/account states, and authentication errors.
- Home dashboard and every tab.
- New project/import/media picker/camera entry points.
- Main editor workspace and every editing tool panel.
- Animation/effect/transition libraries and asset detail panels.
- Text/subtitle, audio, overlay/PIP, masking, color grading, keyframe, and export flows.
- AI assistant/AI Lab and AI settings/key setup.
- Projects/drafts/recent projects, project recovery, missing media, and storage management.
- Templates and template application flow.
- Profile, account, preferences, app settings, help/tutorials, diagnostics, about, legal/privacy, and updater.
- All dialogs, confirmation sheets, menus, snackbars, empty states, loading states, permission states, offline states, and fatal/recoverable error surfaces.

**No decorative-only controls:** Every button, tab, row, icon action, menu item, gesture affordance, and CTA must perform its advertised behavior or be removed/clearly disabled with a reason.

**Gate 1:** New design tokens and navigation shell compile and pass UI smoke tests; existing routes/data remain reachable. Do not redesign isolated screens with inconsistent styles.

---

## 4. HOME HUB AND APP-WIDE FUNCTIONALITY — PHASE 2

Audit and fully wire all Home functions. Do not assume any control is operational because it has a click listener.

### Home requirements
- Clear primary `New Project`/`Edit` action.
- Recent projects with real thumbnails, timestamps, duration, resolution, open/rename/duplicate/delete (with confirmation), and recovery states.
- Templates that can be previewed, selected, downloaded if applicable, and applied to a real project.
- AI Lab with working assistant tasks, model/API status, privacy disclosures, and settings.
- Project library with search/filter/sort, draft handling, missing media detection/relinking, and recovery.
- Profile/ME tab with actual account/session state, settings, help, app version, and update status.
- Media import from supported Android photo picker/storage providers, permissions handled with least privilege, recent media, and reliable URI persistence.
- Home actions must have loading, permission-denied, no-network, empty, error, and success states.
- No dead card, placeholder count, fake recent project, dummy template, nonfunctional search, or misleading status.

### Authentication/login redesign
- Redesign login and related screens in NEXORA visual language.
- Preserve the existing authentication provider and session semantics unless a migration is justified and tested.
- Validate sign-in, sign-up if supported, password reset, expired sessions, logout, retry, offline state, and server error handling.
- Never invent successful login states or bypass provider validation.
- Avoid collecting unnecessary personal data. Do not log passwords, OTPs, tokens, or sensitive account data.

### Global settings and help
- Working theme, haptics, reduced motion, export defaults, cache/storage controls, privacy/AI controls, account, update check, help, diagnostics, and app information.
- Add contextual editing help: explain the currently selected tool and give concise step-by-step guidance.
- Help articles/tutorials must match actual app behavior and version.

**Gate 2:** Automated navigation tests cover every Home tab and every primary Home action. Generate a reachable-control audit showing no unexplained UI-only buttons.

---

## 5. CANONICAL EDITOR ARCHITECTURE — PHASE 3

The previous audit described coexisting legacy Java/FFmpeg and Kotlin/Compose/Media3 editor stacks. Reconfirm the current state and then implement a deliberate architecture.

### 5.1 Required architectural decisions
- One canonical timeline domain model and timebase.
- Stable globally unique clip, track, effect, transition, keyframe, marker, and project IDs.
- A single project serialization/migration boundary with safe versioning.
- Explicit media source in/out, timeline position, duration, transform, track order, layer order, and resource reference semantics.
- A command/transaction model for edits, undo/redo, autosave, and crash recovery.
- Separate UI, domain, persistence, preview rendering, export rendering, and AI action layers.
- A renderer capability registry that declares whether each feature is supported in preview, export, device hardware, and current project format.
- Avoid two conflicting sources of truth between Compose state, legacy Java state, extras JSON, and export filtergraph state.

### 5.2 Migration rules
- Reuse proven code when it is correct; adapt with explicit interfaces rather than duplicating logic.
- Migrate incrementally with adapters and parity tests.
- Do not delete legacy code until no production routes or projects depend on it and equivalent behavior is verified.
- Never change project semantics silently. Add schema migration tests and round-trip tests.
- Make all editing operations deterministic and frame/timebase aware.
- Document the reason for choosing Media3, FFmpeg, OpenGL/Vulkan/Canvas or any combination. Do not introduce a new heavy engine solely for appearance.

### 5.3 Performance architecture
- Device capability and memory profile detection.
- Preview resolution tiers and adaptive playback quality.
- Thumbnail, waveform, shader, and render caches with bounded memory and eviction.
- Avoid decoding full-resolution media for tiny timeline thumbnails.
- Use background executors/coroutines with cancellation and lifecycle safety.
- Handle rotation, background/foreground transitions, low storage, thermal pressure, and memory pressure.
- Monitor dropped frames and preview latency without excessive telemetry.

**Gate 3:** Architecture decision, migration strategy, model invariants, and persistence/undo integration tests approved by evidence before large-scale timeline features are wired.

---

## 6. PROFESSIONAL TIMELINE AND EDITING ENGINE — PHASE 4

Implement the 300-point timeline requirements in Section 12 as real product capabilities, prioritizing correctness and project-data safety.

### Core editing behavior
- Multi-track video/audio/text/subtitle/sticker/effect/transition/PIP timeline.
- Track create/delete/duplicate/reorder/group/rename/color/visibility/lock/mute/solo/height.
- Clip split/trim/ripple/normal delete/duplicate/copy/paste/cut/move/replace/freeze/reverse/speed/crop/rotate/flip/resize/position/lock/disable/rename/multi-select/group/link/unlink.
- Frame-accurate source/timeline calculations and collision handling.
- Insert, overwrite, lift, extract, ripple, roll, slip, and slide operations with correct downstream synchronization.
- Snapping, markers, in/out points, timecode, frame navigation, loop, and zoom controls.
- Keyframe editing, interpolation/easing/Bezier curves, graph view, and serialization.
- Audio editing, waveform, fades, gain, pan, ducking, normalization, channel controls, voiceover/music/SFX tracks, and synchronization.
- Text, captions, subtitle import/export, timing, style, merge/split, and animation.
- Masking, blending, PIP, compositing, effect stacks, transition stacks, and layer ordering.
- Undo/redo across compound edits; autosave and crash recovery.

### Interaction quality
- Touch-first interactions with clear drag handles and predictable gestures.
- Long-press context actions, multi-selection, snapping guides, clip-edge hit targets, resizable timeline, adjustable track heights, and responsive tool panels.
- Keyboard shortcuts only where a keyboard is attached/supported; do not make them a dependency for phone usability.
- No accidental data loss on drag, delete, replace, or app interruption.

### Feature parity rule
A timeline feature is not complete if it only changes UI state. It must update the canonical model, survive save/reopen, integrate with undo/redo, update preview, and affect export when it is a renderable property.

**Gate 4:** All core timeline operations pass unit/property tests and save/load round trips. Critical editing paths pass integration tests on single-clip, multi-clip, multi-track, mixed image/video/audio, and long-timeline test projects.

---

## 7. PREVIEW, COMPOSITING AND EXPORT PARITY — PHASE 5

This phase is a hard quality requirement.

### Preview
- Live, responsive preview of supported clips, layers, effects, transitions, masks, text, stickers, audio timing, and keyframes.
- Smooth scrubbing with frame scheduling and stable playhead synchronization.
- Frame-step navigation and full-screen preview.
- Preview resolution controls and adaptive quality under load.
- Correct orientation, pixel aspect ratio, crop, transform, color space, alpha, and timestamps.
- Clear unsupported-feature warnings before editing/export rather than silently rendering differently.

### Export
- Shared declarative render specification or a rigorously tested mapping from the canonical timeline to the export graph.
- Multi-clip and multi-track correctness; no “first active clip only” behavior for per-clip properties.
- Correct transitions at boundaries and correct effect time ranges/order.
- Correct variable-speed timing, reverse, freeze frames, image clips, PIP, masks, keyframes, subtitles, overlays, audio mix, fades, pan, gain, ducking, and sync.
- Export preflight for missing/unreadable media, unsupported codecs/features, inadequate storage, invalid durations, and incompatible transitions.
- Cancellation, pause/resume where supported, progress, background behavior, failure diagnostics, and resource release.
- Output metadata, duration, resolution, frame rate, audio channel/sample rate, and A/V sync validation.

### Golden test corpus
Build a legal, synthetic/local test corpus: still images (JPG/JPEG/PNG/WEBP), portrait/landscape clips, variable frame rate, silent clips, multiple audio tracks, transparent overlays, subtitle fixtures, long media, rotation, and mixed-media timelines. Do not include copyrighted sample packs.

Compare representative preview frames against exported frames using documented tolerances. Exact pixel equality is not mandatory where decoder/color-space differences are understood, but all material differences must be explained and bounded.

**Gate 5:** No known preview/export mismatch for any feature marked fully supported. Export output is verified by metadata and actual decode/playback; A/V synchronization is measured rather than inferred from a successful process exit.

---

## 8. 150+ ANIMATIONS, 150+ EFFECTS, 150+ TRANSITIONS — PHASE 6

The catalog targets are mandatory product goals, but must be filled with distinct implementations—not duplicate names or static thumbnails.

### 8.1 Shared catalog contract
Every item must have:
- Stable unique ID and unique display name.
- Category, short description, tags, default parameters, supported media/layer types, and compatibility constraints.
- Real implementation reference (shader, render operation, transition algorithm, keyframe preset or tested composition).
- Preview renderer and export renderer mapping, or an explicit `NOT_SUPPORTED` status until parity is delivered.
- Duration/intensity/parameter bounds where applicable.
- Thumbnail or short preview generated from the actual implementation (not misleading stock art).
- Search, category, favorites/recent, and clear selection/application behavior.
- Automated test coverage and a visible status in the internal catalog validation report.

Do not count a parameter-only rename, hue variation, duplicated preset, or arbitrary number of near-identical entries as a distinct feature. Reusable primitives are acceptable, but each catalog item must produce a meaningfully distinct, validated result.

### 8.2 Animation library — minimum 150
Deliver at least 150 distinct, functioning animations across useful groups such as:
- Text in/out/loop/word/character/kinetic/title animations.
- Clip entrance/exit and transform motion.
- Position/scale/rotation/opacity animations.
- Camera/pan/zoom/parallax-style moves where actually supported.
- Motion presets with linear, ease, overshoot, spring-like, and custom curve behavior.
- Sticker/overlay animations.
- Mask/reveal animations.
- Combo animations only when the component actions and timing are real and editable.

Each animation must expose supported timing/parameters, support timeline placement, update live preview, serialize, survive reopening, and render in export.

### 8.3 Effects library — minimum 150
Build real effects grouped by families such as:
- Color correction and grading (exposure, contrast, curves, white balance, HSL, split tone, LUT where implemented).
- Blur/focus (Gaussian, directional, radial, motion-style approximations only when correctly named, background blur).
- Light/lens (glow, bloom, vignette, flare-style procedural effects, light leaks if generated from owned assets).
- Distortion (warp, ripple, chromatic aberration, lens distortion, pixelation, glitch variants with distinct algorithms/parameters).
- Cinematic/film (grain, halation-style approximation, gate weave, sharpen, fade, tone curves).
- Stylization (posterize, duotone, edge, emboss, sketch-style processing, mosaic, noise).
- Keying/compositing and selective adjustments where supported.

No false labels such as “AI background removal”, “optical flow”, “3D”, or “motion tracking” unless that capability truly exists and has been validated. Do not label a simple bitrate adjustment as optical flow.

### 8.4 Transition library — minimum 150
Build distinct transitions grouped by:
- Dissolve/fade and luminance variants.
- Wipes, directional wipes, iris/shape reveals.
- Push/slide/split/cover/reveal.
- Zoom/pull/scale/rotation.
- Blur/focus/motion-style transitions.
- Glitch/digital/pixel/mosaic.
- Light/flash/luma-based transitions.
- Mask/geometric/texture transitions.
- 3D/spatial-style transitions only if a genuine renderer supports them on target devices.

Each transition must validate adjacent clip compatibility, expose duration and parameters, preview at the actual playhead, persist on the correct cut/boundary, and export without gaps/black frames/audio drift.

### 8.5 Catalog integrity gates
- Count unique IDs from the source catalog at build/test time.
- Detect duplicate IDs, duplicate implementations, missing renderer mappings, placeholder callbacks, empty thumbnail resources, and preview/export mismatch.
- Provide a machine-readable catalog report with `implemented`, `preview-only`, `export-only`, `unsupported`, and `test-failed` counts.
- Do not mark the 150/150/150 target complete until all three minima pass the catalog integrity and test gates.

**Gate 6:** 150+ distinct animation implementations, 150+ distinct effect implementations, and 150+ distinct transition implementations all pass applicable preview, persistence, export, and regression tests. If any target is not met, report the exact count and continue work; do not publish a release claiming the target is achieved.

---

## 9. GEMINI AI — SECURE, PROJECT-AWARE EDITING ASSISTANT — PHASE 7

Integrate the current supported Google Gemini API using the official documentation and supported API/model options available at implementation time. Do not hardcode an obsolete model name or use an abandoned SDK. Record the chosen API/model, endpoint or SDK, date verified, rate-limit/error handling, and fallback strategy in the report.

### 9.1 Security and key management
- Reuse and review the existing `KeyVault`/Android Keystore-backed AI credential storage before creating another store.
- Never hardcode an API key in Kotlin/Java, resources, BuildConfig committed values, GitHub, APK, or test fixtures.
- Provide a clear BYOK (bring-your-own-key) setup/settings flow if direct client API access is used. Encrypt credentials at rest with Android Keystore; support replace/remove and explain the data flow.
- For shared product credentials, use a properly secured backend proxy with server-side secret storage, authenticated requests, quotas, abuse controls, and privacy policy. Do not create or deploy paid backend resources without owner authorization.
- Do not claim that an API key embedded in a public APK is secret. Document client-side key exposure risk and appropriate safeguards.
- Never upload source media, project files, or private text without user consent. Prefer compact, redacted project metadata and explicit user-selected context.
- Redact API keys, authorization headers, prompt content with personal data, and provider responses containing secrets from logs/reports.

### 9.2 AI assistant capabilities
Build a persistent but non-obstructive editor-aware assistant that can:
- Explain the selected tool, timeline concepts, keyframes, effects, transitions, audio, captions, and export settings.
- Analyze selected clip/project metadata and provide context-aware editing suggestions.
- Suggest a coherent editing plan based on user intent, target format, clip duration, and available assets.
- Recommend suitable effects, transitions, pacing, title styles, aspect ratio, music timing, and color direction.
- Help generate/edit captions and subtitles where API capabilities and user consent permit.
- Help users troubleshoot failed imports, unsupported media, export errors, missing files, and performance problems.
- Teach step-by-step procedures and show the exact controls to open.
- Propose safe timeline operations such as trim, split, reorder, add text, add effect, set keyframes, adjust audio, and apply transitions.

### 9.3 Safe action execution
- Model responses must never execute arbitrary code, shell commands, SQL, arbitrary URLs, or unrestricted app intents.
- Define a strict, versioned, typed allowlist of editor actions with validated parameters and capability checks.
- First show an action plan/diff or preview. User must explicitly approve edits that modify the project.
- Apply changes through the same canonical command/undo system as manual edits.
- Capture a project snapshot/undo transaction before multi-step AI changes; support undo/rollback.
- Reject invalid IDs, out-of-range times, unsupported effects, missing media, incompatible transitions, and malformed action payloads.
- AI must not overwrite or delete media/project files without explicit confirmation.
- Display the active model/provider, connection status, usage/error state, and when data leaves the device.
- Editing must continue normally when Gemini is unavailable, quota is exhausted, or the device is offline.

### 9.4 UI and interaction
- AI Lab redesign.
- Editor contextual AI drawer/panel.
- Prompt suggestions and recent sessions with privacy controls.
- Action plan preview, accept, reject, edit parameters, and undo.
- Helpful error messages for invalid key, auth, quota, safety refusal, rate limit, network, and provider outage.
- Do not make claims of AI video generation, object tracking, background removal, speech recognition, or other advanced capabilities unless the exact API/model and full local integration are implemented and tested.

**Gate 7:** Key storage/security tests, action-schema tests, prompt-injection boundary tests, no-network fallback tests, consent tests, and end-to-end AI-to-timeline undo tests pass. No secret appears in code, APK configuration, Git history, or reports.

---

## 10. PROFESSIONAL HELP, ONBOARDING AND EDITING EDUCATION — PHASE 8

- Add first-run onboarding that is short, skippable, and explains the original NEXORA workflow.
- Add contextual help for every major editor tool.
- Add searchable help/how-to content that matches the shipped feature set.
- Provide beginner and advanced explanations without overwhelming the workspace.
- Add guided editing workflows for common tasks (Reels/Shorts, montage, cinematic clip, captions, voiceover, music, export) only where the workflow can be completed with real tools.
- Add optional first-use tips and a setting to disable them.
- Keep AI help and offline help separate; core help must remain usable without API access.
- Avoid fake testimonials, fake user counts, fake ratings, or fabricated template claims.

**Gate 8:** Help links and tutorials resolve to existing controls and pass navigation/content validation.

---

## 11. QUALITY, SECURITY, PERFORMANCE AND RELEASE GATES — PHASE 9

### 11.1 Required test layers
- Unit tests for domain operations, timeline arithmetic, snapping, collisions, keyframes, curves, audio timing, effect parameters, transition math, project migrations, and AI action validation.
- Property-based or randomized tests for timeline invariants and editing operation sequences where feasible.
- Persistence round-trip tests for every project component and all supported schema versions.
- Renderer tests for each catalog item and supported parameter ranges.
- Preview/export integration tests for mixed media and multiple tracks.
- UI navigation and interaction tests for all Home tabs and critical settings/login/editor flows.
- Regression tests for known issues, including image playback routing and saved-project forensic classification.
- Long-timeline, large-media, memory-pressure, low-storage, cancellation, background/foreground, and app-process-death tests.
- Accessibility and reduced-motion checks.
- Dependency/native library inventory, license notices, and security scans.

### 11.2 Device validation
Test at minimum on an Android device with API 35 comparable to the owner’s Vivo T2 Pro 5G (V2321, 8 GB RAM), when accessible, and on the minimum supported API level through emulator/CI where feasible. Include import, image clip, video clip, mixed timeline, effect, transition, text, audio, save/reopen, AI unavailable/available, export, update, and crash/recovery flows.

If the owner device is not connected/authorized, mark physical-device checks `NOT RUN`; never fabricate device success. Follow the repository's actual release policy and do not bypass safety gates.

### 11.3 Performance acceptance
Measure and report:
- Cold start and home navigation latency.
- Editor open time.
- Preview startup/scrub latency and dropped frames.
- Memory footprint on representative short and long projects.
- Import time and thumbnail/waveform generation.
- Export duration, peak memory, thermal behavior, and A/V sync.
- APK/AAB size and installed size.

Use bounded caches and adaptive preview quality. Do not treat 600 MB as a required target; it is an upper allowance only.

### 11.4 Release acceptance
- CI build, unit tests, lint policy, signing, artifact integrity, updater metadata, checksum, release notes, and post-publication verification must pass.
- VersionCode must increase monotonically from the actual latest production release.
- Preserve signing identity and existing update verification.
- Do not publish internal phase APKs as production.
- Release notes must accurately distinguish completed capabilities, known limitations, and device tests not run.
- If the 150/150/150 catalog targets or critical preview/export parity gates remain incomplete, do not describe the product as fully transformed or publish a release under a false completion claim.

**Gate 9:** Final report contains test evidence, feature matrix, catalog counts, issue closure evidence, performance measurements, artifact hashes, and precise known limitations. Existing OTA pipeline is used without weakening any security/release check.

---

## 12. COMPLETE PROFESSIONAL TIMELINE FEATURE SPECIFICATION — 300 REQUIREMENTS

Implement and test this specification as the target capability matrix. Do not silently omit items. For each item, maintain a status and evidence record. Some desktop-style operations may need touch-first mobile interaction equivalents, but their editing semantics must remain correct.

### 12.1 Timeline structure (1–23)
1. Multi-track Timeline
2. Multiple Video Tracks
3. Multiple Audio Tracks
4. Main Video Track
5. Overlay Tracks
6. PIP Tracks
7. Text Tracks
8. Subtitle Tracks
9. Sticker Tracks
10. Effects Tracks
11. Transition Layers
12. Track Creation
13. Track Deletion
14. Track Duplication
15. Track Reordering
16. Track Grouping
17. Track Height Adjustment
18. Track Visibility
19. Track Locking
20. Track Muting
21. Track Solo
22. Track Renaming
23. Track Color Labels

### 12.2 Clip editing (24–52)
24. Split Clip
25. Trim Start
26. Trim End
27. Ripple Delete
28. Normal Delete
29. Duplicate Clip
30. Copy Clip
31. Paste Clip
32. Cut Clip
33. Move Clip
34. Replace Clip
35. Freeze Frame
36. Reverse Clip
37. Clip Speed Adjustment
38. Clip Duration Adjustment
39. Clip Rotation
40. Clip Flipping
41. Clip Cropping
42. Clip Resizing
43. Clip Positioning
44. Clip Locking
45. Clip Disabling
46. Clip Renaming
47. Multiple Clip Selection
48. Batch Clip Editing
49. Clip Grouping
50. Clip Color Labels
51. Linked Clips
52. Unlinked Clips

### 12.3 Professional editing operations (53–70)
53. Ripple Editing
54. Ripple Trim
55. Ripple Insert
56. Roll Editing
57. Slip Editing
58. Slide Editing
59. Insert Editing
60. Overwrite Editing
61. Replace Editing
62. Lift Editing
63. Extract Editing
64. Sync Lock
65. Track Targeting
66. Collision Handling
67. Gap Closing
68. Gap Creation
69. Multi-track Ripple Editing
70. Frame-Accurate Editing

### 12.4 Timeline navigation (71–100)
71. Timeline Zoom In
72. Timeline Zoom Out
73. Fit Timeline
74. Zoom to Clip
75. Zoom to Playhead
76. Horizontal Scrolling
77. Vertical Scrolling
78. Timeline Ruler
79. Timecode Display
80. Frame Counter
81. Playhead Navigation
82. Frame-by-Frame Navigation
83. Previous Frame
84. Next Frame
85. Previous Edit Point
86. Next Edit Point
87. Jump to Beginning
88. Jump to Ending
89. Playback Loop
90. In Point Selection
91. Out Point Selection
92. Timeline Markers
93. Marker Renaming
94. Marker Deletion
95. Marker Navigation
96. Timeline Snapping
97. Dynamic Snapping Guides
98. Snap Sensitivity
99. Playhead Snapping
100. Clip Edge Snapping

### 12.5 Advanced keyframe timeline (101–130)
101. Position Keyframes
102. Scale Keyframes
103. Rotation Keyframes
104. Opacity Keyframes
105. Volume Keyframes
106. Audio Pan Keyframes
107. Brightness Keyframes
108. Contrast Keyframes
109. Saturation Keyframes
110. Blur Keyframes
111. Effect Keyframes
112. Mask Keyframes
113. Text Keyframes
114. Transition Keyframes
115. Add Keyframe
116. Delete Keyframe
117. Move Keyframe
118. Copy Keyframe
119. Paste Keyframe
120. Multi-Keyframe Selection
121. Keyframe Interpolation
122. Linear Interpolation
123. Ease In
124. Ease Out
125. Ease In-Out
126. Custom Bezier Curves
127. Keyframe Graph Editor
128. Animation Curve Editing
129. Keyframe Timeline Zoom
130. Keyframe Navigation

### 12.6 Audio timeline (131–158)
131. Audio Waveform Display
132. Multiple Audio Layers
133. Audio Splitting
134. Audio Trimming
135. Audio Copy
136. Audio Paste
137. Audio Duplication
138. Audio Replacement
139. Audio Fade In
140. Audio Fade Out
141. Volume Automation
142. Audio Gain
143. Audio Pan
144. Audio Ducking
145. Audio Synchronization
146. Voice-over Track
147. Music Track
148. Sound Effects Track
149. Audio Mute
150. Audio Solo
151. Audio Keyframes
152. Audio Speed Adjustment
153. Audio Duration Adjustment
154. Audio Looping
155. Audio Normalization
156. Audio Waveform Caching
157. Audio Channel Control
158. Audio Clip Linking

### 12.7 Text and subtitle timeline (159–180)
159. Multiple Text Layers
160. Text Duration Adjustment
161. Text Splitting
162. Text Trimming
163. Text Duplication
164. Text Copy/Paste
165. Text Animation
166. Text Keyframes
167. Text Positioning
168. Text Scaling
169. Text Rotation
170. Text Opacity
171. Subtitle Tracks
172. Auto Caption Timeline
173. SRT Import
174. SRT Export
175. ASS Subtitle Support
176. Subtitle Synchronization
177. Subtitle Timing Adjustment
178. Subtitle Splitting
179. Subtitle Merging
180. Subtitle Styling

### 12.8 Effects and transitions timeline (181–202)
181. Multiple Effects Layers
182. Effect Stacking
183. Effect Ordering
184. Effect Duration
185. Effect Intensity
186. Effect Keyframes
187. Effect Enable/Disable
188. Effect Duplication
189. Effect Copy/Paste
190. Effect Replacement
191. Effect Removal
192. Effect Time Range
193. Effect Preview
194. Video Transitions
195. Transition Placement
196. Transition Duration
197. Transition Adjustment
198. Transition Preview
199. Transition Parameters
200. Transition Synchronization
201. Multiple Transitions
202. Transition Compatibility Validation

### 12.9 Mask and compositing timeline (203–216)
203. Mask Layers
204. Mask Duration
205. Mask Keyframes
206. Mask Position
207. Mask Scaling
208. Mask Rotation
209. Mask Feather
210. Mask Opacity
211. Mask Animation
212. Blending Modes
213. Layer Ordering
214. Overlay Synchronization
215. PIP Layer Management
216. Compositing Control

### 12.10 Timeline preview and performance (217–232)
217. Real-Time Preview
218. Smooth Timeline Scrubbing
219. Frame-Accurate Preview
220. Full-Screen Preview
221. Preview Resolution Control
222. Proxy Playback
223. Render Cache
224. Thumbnail Cache
225. Waveform Cache
226. Background Rendering
227. Playback Synchronization
228. Frame Scheduling
229. Memory Management
230. Timeline Virtualization
231. Dropped Frame Monitoring
232. Efficient Bitmap Management

### 12.11 Professional workflow (233–246)
233. Undo
234. Redo
235. Multi-Operation Undo
236. Editing History
237. Autosave
238. Crash Recovery
239. Project Restoration
240. Non-Destructive Editing
241. Project Versioning
242. Missing Media Detection
243. Media Relinking
244. Timeline State Restoration
245. Editing Transaction Management
246. Project Integrity Validation

### 12.12 Timeline interface and interaction (247–265)
247. Drag-and-Drop Editing
248. Long-Press Clip Actions
249. Context Menu
250. Multi-Select
251. Clip Selection Highlighting
252. Track Headers
253. Clip Thumbnails
254. Waveform Visualization
255. Timeline Toolbar
256. Resizable Timeline Panel
257. Adjustable Track Heights
258. Custom Workspace Layout
259. Keyboard Shortcuts
260. Touch Gestures
261. Two-Finger Timeline Zoom
262. Playhead Dragging
263. Precision Clip Movement
264. Timeline Tool Selection
265. Contextual Editing Controls

### 12.13 Timeline data and engine integration (266–285)
266. Unified Timeline Data Model
267. Stable Clip IDs
268. Stable Track IDs
269. Accurate Timebase Management
270. Frame-Accurate Time Calculation
271. Source In/Out Management
272. Track Ordering Persistence
273. Keyframe Serialization
274. Effect Serialization
275. Transition Serialization
276. Audio Configuration Serialization
277. Project Version Compatibility
278. Safe Project Migration
279. Preview Synchronization
280. Export Synchronization
281. FFmpeg Filtergraph Integration
282. Timeline Collision Validation
283. Media Reference Validation
284. Timeline Integrity Checking
285. Reliable Project Save/Load

### 12.14 Professional timeline testing (286–300)
286. Split Operation Testing
287. Trim Operation Testing
288. Ripple Operation Testing
289. Roll Operation Testing
290. Slip Operation Testing
291. Slide Operation Testing
292. Multi-track Synchronization Testing
293. Keyframe Testing
294. Audio Synchronization Testing
295. Effect Integration Testing
296. Transition Testing
297. Undo/Redo Testing
298. Project Save/Load Testing
299. Export Accuracy Testing
300. Long Timeline Performance Testing

---

## 13. REQUIRED PROJECT STATUS AND REPORT UPDATES

Update `AI_WORKFLOW/PROJECT_STATUS.md` as the single source of truth:
- Register `TASK-0009` and its current phase/status.
- Register `RPT-0010` when report is created.
- Record implementation commits, CI run IDs, test results, catalog counts, release status, and known blockers.
- Do not mark a phase complete until its gate passes.
- Do not claim feature counts based on planned entries; count only implementations that pass validation.

Create/maintain `AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0010_FUTURE_PRO_MASTER_TRANSFORMATION.md` with:
1. Executive summary and exact base/HEAD SHAs.
2. Before/after architecture and navigation diagrams.
3. Screen/control audit and status matrix.
4. Feature-by-feature implementation matrix for the 300 timeline points.
5. Animation/effect/transition unique counts and catalog validation evidence.
6. Gemini integration design, chosen API/model verification date, key management, consent, and AI action safety tests.
7. Preview/export parity evidence and sample media test results.
8. Test names, CI links, failures and fixes.
9. Lint/native dependency/security results.
10. Device/model/Android version and explicit `NOT RUN` entries where applicable.
11. Performance and APK/AAB/install-size measurements.
12. Data migration/backward-compatibility proof.
13. OTA release URL, version, checksum, and post-publication verification (only if a final release is legitimately published).
14. Remaining limitations, risks, and exact unfinished counts.

---

## 14. FINAL ACCEPTANCE CHECKLIST

The task is fully complete only when all applicable items below are supported by evidence:

- [ ] Full source, navigation, screen, and control inventory completed.
- [ ] Architecture Decision Record resolves canonical timeline, persistence, preview, and export ownership.
- [ ] Original NEXORA design system implemented consistently across the app.
- [ ] Login/auth screens redesigned without auth/security regression.
- [ ] Every Home tab and visible Home control works and is tested.
- [ ] Every reachable internal screen is redesigned and its controls audited.
- [ ] All 300 timeline requirements have explicit status and evidence.
- [ ] Core professional editing operations work, persist, undo/redo, preview, and export correctly.
- [ ] 150+ distinct working animations validated.
- [ ] 150+ distinct working effects validated.
- [ ] 150+ distinct working transitions validated.
- [ ] No UI-only feature is presented as complete.
- [ ] Preview/export parity gates pass for all features marked supported.
- [ ] Gemini assistant works with secure key handling, user consent, validated actions, and undo/rollback.
- [ ] Contextual editing help and offline help work.
- [ ] Project migration, save/load, backup, crash recovery, and media relinking are tested.
- [ ] Image/video/audio playback and mixed timeline export regression tests pass.
- [ ] No unresolved Critical/High defects remain without a documented release-blocking exception.
- [ ] CI/build/signing/updater/OTA protections remain intact.
- [ ] Accessibility, reduced motion, and performance safeguards are validated.
- [ ] Final report and project status are accurate and complete.
- [ ] Final release is published only when existing release rules and this task's applicable gates pass.

**Definition of done:** NEXORA behaves as a cohesive, original, professional mobile editing product—not a collection of disconnected screens, catalogs, AI chat, and timeline buttons. Every claim in the release notes must be traceable to implementation and test evidence.
