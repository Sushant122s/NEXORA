# TASK-0016 Addendum — Clean UI/UX Audit & Button Inventory (`v10.0.28-production`)

## Objective
Simplify NEXORA's active video-editing UI around CapCut-class clarity and discoverability **without removing a single working editing engine capability**.

## Button & Interaction Audit (Keep / Move / Merge / Hide / Remove)

### 1. Timeline Header & Advanced NLE Strip (`NexoraProTimelineWorkspace.kt`)
| Control | Previous State | Decision | Reason |
|---|---|---|---|
| `Roll`, `Slip`, `Slide` | Always visible above ruler | **Hidden under `Advanced ▾` (DEFAULT OFF)** | Technical NLE terms overwhelm everyday users; full engine + drag gestures preserved inside `Advanced` |
| `Lift`, `Extract`, `Close Gaps`, `+Gap 1s` | Always visible above ruler | **Hidden under `Advanced ▾` (DEFAULT OFF)** | Preserved 100%, never exposed in default Simple workspace |
| `Multi`, `Group`, `Dup Sel`, `Del Sel`, `[I`, `O]`, `Loop`, `Clr I/O`, `◀ Ord`, `Ord ▶`, `\|◀`, `▶\|`, `Fit` | Always visible above ruler | **Hidden under `Advanced ▾` (DEFAULT OFF)** | Available on one tap (`Advanced ▾`) with full canonical engine backing |
| `Expand ▴` / `Collapse ▾` | At end of crowded strip | **Kept in sleek 28dp header bar** | Immediate access to precision timeline height |
| Frame timecode + `30fps` badge | Always visible above ruler | **Shown when `Advanced` or non-Select mode active** | Keeps default view calm (`Timeline`) |

### 2. Primary Bottom Toolbar (`NexoraCapCutToolbar.kt`)
| Mode | Control | Decision | Reason |
|---|---|---|---|
| `ROOT` | `Transcript` | **Removed** | Duplicate of `Captions` |
| `ROOT` | `Edit`, `Audio`, `Text`, `Stickers`, `Effects`, `Filters`, `Adjust`, `Overlay`, `Captions`, `Ratio`, `Background` | **Kept & Reordered** | Matches everyday mobile editing mental model |
| `VIDEO` | **`Trim`** | **ADDED & WIRED** | Shows white edge trim handles and clear user guidance |
| `VIDEO` | `Split`, `Trim`, `Delete`, `Volume`, `Speed`, `Animations`, `Filters`, `Adjust`, `Crop`, `Duplicate` | **Moved to Positions 1–10** | Most common clip actions immediately visible without scrolling |
| `VIDEO` | `Maintrack` | **Moved to `OVERLAY`** | Only works when an overlay is selected; misled users in `VIDEO` |
| `VIDEO` | `Isolate voice` | **Removed** | Duplicate of `Enhance voice` (identical handler) |
| `VIDEO` | `Remove BG` / `Video quality` | **Removed from clutter strip** | Accessible via `Adjust` / Pro sheets |
| `TEXT` | `Auto Captions`, `Auto lyrics` | **Removed** | Only displayed Toast saying BYOK API required (no offline model) |
| `TEXT` | `Text template` | **Removed** | Duplicate of `Add text` |
| `TEXT` | `AI writer` | **Renamed to `AI Helper`** | Opens Gemini Copilot honestly |
| `EFFECTS` | `Body effects`, `Photo effects`, `AI effects` | **Merged into `Video effects` + `Browse 150 FX`** | All 3 previously opened the exact same picker |
| `CAPTIONS` | `Auto Captions`, `Caption tmpl`, `Auto lyrics`, `AI emojis` | **Removed** | Kept only real actions: `Enter captions` & `Import` (`.SRT`) |

## Honest Verification Status
- **Source & UI declutter:** Implemented (`NexoraCapCutToolbar.kt`, `NexoraProTimelineWorkspace.kt`, `NexoraEditorScreen.kt`).
- **Functional preservation:** 100% of TASK-0016 engine features remain accessible via `Advanced ▾` and `Browse 150 FX`.
- **Unit tests & CI release:** Tracked in `v10.0.28-production` (`1028`).
- **Before/After screenshots:** Baseline `v10.0.25` screenshot exists in `C:\Users\susha\Downloads\NEXORA_DEVICE_AUDIT\screenshots\07_video_editor.png`; post-install `v10.0.28` device screenshot pending OTA install on Vivo T2 Pro 5G (`NOT RUN` until installed).
