# TASK-0016 — Architecture & Migration Report

## Canonical Single-Engine Architecture
```text
NexoraProTimelineWorkspace (UI, Gestures, Ruler, Mode Strip, Expandable Height)
        ↓ invokes deterministic commands
NexoraCanonicalTimelineBridge (Pure-JVM Canonical Command Adapter)
        ↓ executes validated, lock-safe operations
NexoraV9TimelineEngine (Authoritative Domain Logic, Exact FPS Math, Snap, Snapshots)
        ↓ updates single state source
NexoraEditorScreen State → Preview (ExoPlayer/Image/Gap) + Export (Media3 Transformer)
        ↓ atomic save/load
NexoraProjectPersistence (Schema v3 — SHA-256 Atomic JSON, v1/v2 backward-compatible)
```

## Schema v3 Migration Strategy (Zero Data Loss)
- Existing v1 (`proj_<hashCode>.json`) and v2 (`proj_<sha256>.json`) drafts remain readable via `NexoraAtomicFile.readWithRecovery(...)`.
- Added optional per-clip fields with safe defaults:
  - `locked: Boolean = false`
  - `disabled: Boolean = false`
  - `isGap: Boolean = false`
  - `groupId: String? = null`
  - `colorTag: Int = 0`
  - `linkedAudioId: String? = null`
- Existing `displayName` preservation (from `v10.0.26`) remains intact.

## Retired Duplicate Paths
- **Removed:** Inline `private fun NexoraTimelineSection(...)` (349 lines) from `NexoraEditorScreen.kt`.
- **Re-routed:** All `NexoraBatchBPanel` NLE actions (`Lift`, `Extract`, `Close Gaps`, `Slip`, `Roll`) now execute through `NexoraCanonicalTimelineBridge`.
- **Legacy Java `VideoTimelineController.java`:** Retained strictly for `recovery_autosave.json` crash-recovery compatibility (no Home/Studio/CreatorToolkit navigation button can open legacy `screen=10`).
