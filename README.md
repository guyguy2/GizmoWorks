# Contraption Works

A 16-bit libGDX (Kotlin) Rube Goldberg contraption puzzle game inspired by Dynamix / Sierra On-Line's *The Incredible Machine* (1992-1995), built from the ground up for Android touchscreens.

## Heritage & Mobile Touch Controls

*The Incredible Machine* defined the chain-reaction contraption genre with constrained Parts Bins, a `BLUEPRINT` vs `SIMULATING` toggle lever, environmental gravity and air pressure modifiers, and an open-ended Freeform Sandbox. **Contraption Works** adapts every desktop mechanic cleanly for mobile touchscreens:

- **+44 u Upward Thumb Drag Offset:** Dragged parts float 44 virtual units above your fingertip with a cyan anchor crosshair underneath so fingers never obscure ramp angles or drop alignments.
- **Auto-Collapsing Right Parts Dock:** A 152 u two-column bin (`>= 56 x 56 u` tiles) that collapses into a 36 u edge tab as soon as a drag enters the playfield, expanding again on drop.
- **Tap-to-Connect Socket Wiring:** Tapping `ROPE`, `FAN_BELT`, or `LINK` highlights compatible sockets with pulsing rings (`Source -> optional Pulley(s) -> Target`), eliminating error-prone edge-to-edge drags.
- **Contextual Selection Bar & 8 u Snap Grid:** Floating bottom-left `>= 48 x 48 u` buttons for `-15 deg` / `+15 deg` step rotation, `FLIP`, 4-way `4 u` micro-nudge, `LINK`, and `DEL`, plus hardware keyboard shortcuts (`Space`, `Q`/`E`/`R`, `F`, Arrow keys, `G`, `H`, `Ctrl+Z`/`Ctrl+Y`).
- **Instant `PLAY / STOP` Lever & 20-Step Undo/Redo:** Deterministic 60 Hz physics with `1x`/`2x` fast-forward and `0 ms` snapshot restore back to the exact pre-run blueprint.
- **`ASSISTED` vs `CLASSIC` Modes:** Toggleable 1.0-second dotted trajectory preview arc in Settings alongside 2-stage hints (Stage 1 Strategy Clue + Stage 2 Translucent Cyan Ghost Blueprint).

## Screenshots (`Pixel_10`, `emulator-5564`)

| Title Screen | Campaign Chapters (30 Puzzles) |
|---|---|
| ![Title Screen](screenshots/01_title.png) | ![Chapter Select](screenshots/05_chapters.png) |

| Blueprint, Ghost Hint & Selection Bar | Puzzle Solved Modal |
|---|---|
| ![Blueprint & Hint](screenshots/07_blueprint_hint_selection.png) | ![Puzzle Solved](screenshots/08b_puzzle_solved_modal.png) |

| Freeform Sandbox & Clockwork Simulation | Sandbox Environment & Save Slots |
|---|---|
| ![Clockwork Simulation](screenshots/12_sandbox_sim.png) | ![Sandbox Save Slots](screenshots/14_sandbox_slots.png) |

## Contraption Catalog & Campaign

- **25 Interactive Parts + 2 Fixed Terrain Props:**
  - *Balls & Floaters:* `TENNIS_BALL`, `BASKETBALL`, `BOWLING_BALL`, `BALLOON`
  - *Surfaces & Kinetics:* `WOOD_PLANK`, `CONVEYOR_BELT`, `TRAMPOLINE`, `SEESAW`, `DOMINO`, `WOOD_CRATE`
  - *Connectors & Drive:* `ROPE`, `PULLEY`, `FAN_BELT`, `BRASS_GEAR`
  - *Power & Air:* `ELECTRIC_MOTOR`, `HAMSTER_WHEEL`, `ELECTRIC_FAN`, `BELLOWS`
  - *Gizmos & Ignition:* `BOXING_GLOVE`, `SCISSORS`, `CANDLE`, `BOTTLE_ROCKET`
  - *Targets, Circuits & Terrain:* `GOAL_BASKET`, `WALL_SWITCH`, `WORKSHOP_LAMP`, `STEEL_WALL`, `SPIKE_STRIP`
- **30 Campaign Puzzles Across 5 Chapters:**
  1. **Tinker's Bench** (`bg_workshop_wood`) - Ramps, trampolines, dominoes, seesaw catapults
  2. **Belts & Gears** (`bg_workshop_clockwork`) - Motors, fan belts, gear reversals, wall switches, workshop lamps
  3. **Pulleys & Air** (`bg_workshop_attic`) - Balloons, pulley ropes, scissors drops, fans, bellows
  4. **Sparks & Rockets** (`bg_workshop_lab`) - Candles, bottle rockets, rope burns, boxing gloves, crate shatters, hamster generator
  5. **Mad Inventor's Lab** (`bg_workshop_lunar`) - Gravity (`Zero-G`, `Moon`, `Earth`, `Heavy`), Air Pressure (`Thin`, `Normal`, `Dense`), and compound multi-stage contraptions
- **Freeform Sandbox:** Unrestricted access to all parts, live Environment Inspector, 3 pre-built sample contraptions, and 6 persistent local save slots.

## Architecture

```text
app/src/main/java/com/happypuppy/gizmoworks/
├── AndroidLauncher.kt            # Android 12+ splash, edge-to-edge bars, ANIMATOR_DURATION_SCALE
├── GizmoWorksGdxGame.kt          # ApplicationAdapter, ExtendViewport(960, 540), lifecycle
├── sim/                          # 100% pure Kotlin (zero android.* / libGDX imports)
│   ├── ContraptionModels.kt      # PartType (25+2), PlacedPart, ConnectorEdge, GamePhase
│   ├── ConnectorGraph.kt         # Circuits, gear meshing, belt RPM, polyline rope/pulley solver
│   ├── ContraptionPhysics.kt     # 60 Hz OBB/circle physics, gravity/air pressure, wind cones
│   ├── MechanismSystems.kt       # Candle ignition/burn, scissors, glove, bellows, basket, spikes
│   ├── GoalEvaluator.kt          # 0.45 s settle goal checks & 1-3 star rating
│   ├── PuzzleCatalog.kt          # 30 campaign puzzles + 3 sandbox templates
│   ├── BlueprintEditor.kt        # 8 u snap grid, Tap-to-Connect wiring, 20-step Undo/Redo
│   ├── ContraptionEngine.kt      # Fixed-step accumulator, trajectory preview arc, snapshot reset
│   └── ContraptionSaveCodec.kt   # Corruption-safe progress, 6 sandbox slots & settings codec
├── render/                       # WorkshopSprites, WorkshopBackdropRenderer, ContraptionRenderer
├── input/                        # WorkshopInputController (+44u offset, pinch-zoom, hotkeys)
├── audio/                        # WorkshopAudioController (24 SFX, 2 loops, 3 music WAVs)
├── ui/                           # WorkshopTheme, StartupSplashController, GameUiPrimitives, WorkshopHudAndModals
└── data/                         # GameRepository (local libGDX Preferences)
```

## Build, Test & Verify

Run all 74 deterministic JVM unit tests (including `PuzzleSolvabilityTest` proving all 30 campaign puzzles solvable), Android lint, and the R8 release APK build:

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Install and launch on `Pixel_10` (`emulator-5564`):

```bash
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.gizmoworks/.AndroidLauncher
```

Asset regeneration scripts:

```bash
uv run --no-project --with pillow --with numpy python3 scripts/generate_art.py
uv run --no-project --with pillow --with numpy python3 scripts/process_sprites.py
uv run --no-project --with numpy --with scipy python3 scripts/generate_sfx.py
```

## License

Licensed under the [MIT](LICENSE) License.
