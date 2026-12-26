# NEXORA Architecture Decision Records (`TASK-0010` Phase C)

## ADR-001: Single Authoritative App Version (`T10-001`)
- **Context:** `MainActivity.java` declared `VERSION_CODE = 810` and `VERSION_NAME = "8.1.0-production"` while `app/build.gradle` was `1022` / `10.0.22-production`.
- **Decision:** Remove hardcoded version constants from `MainActivity.java`; read strictly from `PackageManager` via `NexoraUpdateManager.INSTANCE.getInstalledVersionName/Code(this)`.
- **Consequence:** Zero version drift between Gradle, OTA updater, Auth hero badge, and Home footer.

## ADR-002: Real GLES 2.0 2D Strip-Atlas for 3D `.cube` LUT Export (`T10-007`)
- **Context:** `minSdk 24` requires OpenGL ES 2.0 compatibility; `GL_TEXTURE_3D` is GLES 3.0 only.
- **Decision:** Pack parsed `.cube` LUTs (up to `33³`) into an `(N*N) × N` RGBA 2D texture strip (`NexoraCubeLutAtlasBuilder`) and interpolate slices `z0`/`z1` per pixel inside `NexoraCubeLutGlEffect`. Cache imported `.cube` files atomically under `filesDir/nexora_luts/lut_<sha256>.cube` (8 MB cap) and pre-parse on `exportIoExecutor`.
- **Consequence:** Works on all `minSdk 24+` GPUs without GLES 3.0 crashes, zero disk I/O on main/GL thread, zero double-grading when `lutPath` is active, 100% backward compatible with existing project JSONs.

## ADR-003: Shared Obsidian/Cyan Design Identity Across Java & Compose
- **Context:** V9/V10 Compose studio used Obsidian/AMOLED/Cyan (`#090B10`, `#151924`, `#22D3EE`) while legacy `UiKit.java` screens (Auth, Home, Profile, Photo, Voice, Admin, Billing) used purple (`#05040F`, `#100E28`, `#6C47FF`) with broken dark dropdowns in Light theme.
- **Decision:** Align `UiKit.java` tokens, `MainActivity` bars/nav, and Login/Signup/Reset UI directly with `NexoraTheme`.
- **Consequence:** Cohesive brand identity across every screen without risky wholesale Java-to-Compose rewrite of working engines.

## ADR-004: Honest Deferred Boundaries
- Real payment activation, production Supabase migrations, fake AI video-generation/optical-flow/object-tracking claims, and unverified physical device claims remain strictly **disabled / held / marked `NOT_RUN`**.
