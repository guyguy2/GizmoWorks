# Gizmo Works - AGENTS.md

Repo-specific contract for **Gizmo Works**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.gizmoworks`
- **Stack:** libGDX `1.14.2` (Kotlin, JVM `17`); `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`; `sensorLandscape` (`ExtendViewport(960f, 540f)`, Y-up); zero `INTERNET` permission.

## Architecture & Invariants
- `sim/`, `ui/WorkshopTheme.kt`, and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests execute deterministically.
- `render/`, `input/`, `audio/`, `ui/`, and `data/` (`GameRepository`) preserve zero-GC `render()` loops, cover-aspect backdrops, `GL_BLEND` hygiene after `SpriteBatch.end()`, and full resource disposal in `dispose()`.
- Preserve core gameplay invariants: 25 interactive parts + 2 fixed terrain props (`STEEL_WALL`, `SPIKE_STRIP`), deterministic 60 Hz 6-stage contraption tick, 30 campaign puzzles across 5 chapters (all verified solvable in `PuzzleSolvabilityTest`), Freeform Sandbox with 6 local save slots, `+44 u` upward drag offset, Tap-to-Connect socket wiring, 20-step Undo/Redo, and `ASSISTED` vs `CLASSIC` modes.

## Build & Verify
```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```
Target `Pixel_10` explicitly with `-s emulator-5564` (never bare `adb`, never physical phones). See [README.md](README.md) and [DESIGN_PLAN.md](DESIGN_PLAN.md).

## Agent Execution

- Use subagents (`invoke_subagent`, `run_workflow`, `/swarm`) and/or Rex panes running separate `agy` instances (`rex split` / `rex window new ... -- agy -i "..."` or `agy -p "..."`) as needed when parallelism, context isolation, or a live monitorable session makes sense. Skip delegation for trivial edits; isolate concurrent writers via `workspace: "share"` or `git worktree add`, and follow `/Users/guy/dev/android/AGENTS.md` (Section 4) and `android-orchestration`.
- Prompt the user **one decision or action at a time** (multiple choice via `ask_question` when available, with `(Recommended)` first and a brief reason; see `/Users/guy/dev/android/AGENTS.md` Section 5).
- **UI Controls:** Prefer clear, recognizable icons over text labels in buttons, toolbars, and compact controls whenever the meaning is obvious (pair icon-only controls with localized `contentDescription`, tooltips where helpful, and `>= 48.dp` touch targets; keep concise text only when an icon alone would be ambiguous).
