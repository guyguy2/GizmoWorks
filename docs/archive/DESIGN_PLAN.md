# Gizmo Works - 16-Bit Incredible Machine Spiritual Successor Design & Implementation Plan

## 1. The Incredible Machine Research Summary (1992-1995 Heritage & Mobile Adaptation)

### 1.1 Original Series History & Mechanics (Dynamix / Sierra On-Line)
*The Incredible Machine* (TIM), designed and programmed by Kevin Ryan and produced by Jeff Tunnell (Jeff Tunnell Productions) at Dynamix and published by Sierra On-Line, defined the Rube Goldberg physics-puzzle genre across home computers:
- **Release Heritage:** Debuted in late 1992 on Classic Mac OS and early 1993 on MS-DOS PC, followed rapidly by *The Even More Incredible Machine* (1993, expanding the puzzle roster to 160 levels), the cartoon spin-off *Sid & Al's Incredible Toons* (1993), *The Incredible Machine 2* (1994, 200+ puzzles adding electrical circuits, thermal triggers, lasers, and a puzzle editor), ports to 3DO (1994), FM Towns, and PC-98, and later spiritual successor *Contraption Maker* (2013/2014).
- **Amiga & 90s Home-Computer Context:** While the original *TIM* had no official commercial Amiga release (focusing on PC/DOS, Classic Mac, and 3DO), it belongs directly to the same 1990s golden era of home-computer chain-reaction puzzlers alongside Amiga classics such as *Pushover*, *Lemmings*, and *The Humans*. Upgrading TIM's 256-color VGA workshop into richly shaded 16-bit Amiga/SNES workshop pixel art paired with crisp Amiga Paula-inspired mechanical foley SFX captures that exact nostalgic spirit.
- **Core Contraption Loop:**
  - **Constrained Parts Bin + Pre-Placed Anchors:** Each puzzle presents a fixed workbench containing locked architectural pieces (ramps, switches, target baskets, walls) and a strictly budgeted Parts Bin of interactive parts.
  - **Blueprint vs. Simulation Switch:** Players drag, rotate, flip, and wire parts in `BLUEPRINT` (Edit) mode, then throw the prominent `PLAY` toggle lever to run the 2D physics simulation (`SIMULATING`) and watch chain reactions unfold. If a reaction falls short, flipping back to `BLUEPRINT` snaps all parts instantaneously back to their exact starting poses.
  - **Environmental Modifiers & Multiple Solutions:** Later chapters vary **Gravity** (`Zero-G`, `Moon`, `Earth`, `Heavy`) and **Air Pressure** (`Thin`, `Normal`, `Dense`), changing ball trajectories and balloon buoyancy. Most puzzles permit multiple creative solutions rather than a single rigid pixel check.
  - **Freeform Mode:** An open-ended sandbox workbench granting unrestricted access to all parts and physics sliders so players can invent, test, save, and replay custom contraptions.

### 1.2 Mobile Touch UX Challenges & Concrete Solutions
Translating a mouse-and-keyboard desktop contraption builder onto a smartphone touchscreen introduces six well-known friction points. **Gizmo Works** solves every one explicitly:

| Mobile UX Friction Point | Root Cause on Phones | Gizmo Works Mobile Solution |
|---|---|---|
| **Fat-Finger Occlusion** | A fingertip covers the part being placed, hiding ramp edges, gear teeth, and drop alignments. | **+44 u Upward Drag Offset:** While dragging any part or placing from the Parts Bin, the sprite floats `44` virtual units above the finger with a crisp cyan anchor crosshair underneath, plus a floating contextual Selection Bar once released. |
| **Fine Rotation & Alignment** | Two-finger twist gestures are jittery on small screens and clash with zoom; pixel-nudging ramps with a thumb is frustrating. | **Contextual Gizmo Bar + Snap Grid:** Selecting any placed part opens a `>= 48 u` bottom-left floating bar with `-15 deg` / `+15 deg` step rotation buttons, `Flip H`, a 4-way `4 u` micro-nudge D-pad, toggleable `8 u` snap grid, and an optional `1.0 s` dotted first-drop trajectory arc (`ASSISTED` default vs `CLASSIC` mode). |
| **Parts Bin Clutter** | A desktop side panel or tall drawer eats 30-50% of a phone screen, obscuring the build area. | **Auto-Collapsing Right Parts Dock:** A `152 u` two-column dock (`>= 56 x 56 u` tiles with badge counts) that automatically collapses to a `36 u` edge tab the moment a drag enters the playfield, and expands again on drop. |
| **Long-Distance Rope & Belt Wiring** | Dragging ropes/belts from edge to edge triggers Android system back/notification gestures and fails on finger slips. | **Tap-to-Connect Socket Wiring:** Tapping `ROPE` or `FAN_BELT` (or tapping `Connect` on a selected socketed part) highlights all compatible sockets with pulsing cyan rings; players simply tap `Source -> (optional Pulley) -> Target` with zero continuous drag required. |
| **Test-Fail-Reset Friction** | Slow transitions or manual resets kill experimentation momentum during iterative Rube Goldberg tuning. | **Instant `PLAY / STOP` Lever + 20-Step Undo/Redo:** Prominent `>= 56 u` `PLAY / STOP` toggle switch in the top-right HUD, `1x / 2x` fast-forward toggle, `0 ms` snapshot restore on `STOP`, and full 20-step Undo/Redo history for placements, moves, rotations, deletions, and wiring. |
| **Overview vs. Detail Blindness** | Full-machine contraptions span the whole workbench, yet small gears and candles require close inspection. | **Fit-by-Default + Smooth Pinch/Pan:** The entire `780 x 472` playfield renders cleanly at `1.0x` by default (`>= 48 u` tappable hitboxes), while 2-finger pinch-to-zoom (`1.0x..2.0x`), 2-finger/empty-space pan, and a 1-tap `FIT` button make tight mechanical clusters effortless. |

---

## 2. Project Identity, Recommended Decisions & Toolchain

- **Title:** Gizmo Works
- **Repository Directory:** `/Users/guy/dev/android/games/gizmo-works/`
- **Package ID:** `com.happypuppy.gizmoworks`
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Recommended Design & UX Decisions:**
  1. **Play-Safe Original IP & Comic-Mischief Rating (`E`):** Uses original studio naming (**Gizmo Works**), wooden workbench aesthetics, red/gold party balloons, cartoon spring-loaded boxing gloves, safety-tipped workshop candles, and paper-tube **Bottle Rockets** instead of dynamite or firearms.
  2. **16-Bit Amiga / SNES Workshop Pixel Art:** Custom cohesive sprites generated on flat `#FF00FF` magenta and alpha-cut via `scripts/process_sprites.py`, paired with 5 widescreen 16-bit workshop/lab horizon backdrops (`bg_workshop_wood`, `bg_workshop_clockwork`, `bg_workshop_attic`, `bg_workshop_lab`, `bg_workshop_lunar`).
  3. **Pure-Kotlin Deterministic 60 Hz Contraption Physics:** Custom pure-Kotlin rigid-body, OBB/circle collision, rotational torque graph, polyline rope/pulley solver, air-cone buoyancy, and thermal trigger engine inside `sim/` (zero `gdx-box2d` JNI dependencies), ensuring deterministic cross-device behavior and sub-second JVM solvability proofs for all 30 campaign puzzles.
  4. **Landscape Workshop Layout (`sensorLandscape`):** `ExtendViewport(960f, 540f)` Y-up with cover-aspect workshop backdrops, `52 u` Top HUD Bar (`y = 488..540`), `780 x 472` playfield (`x = 12..792, y = 12..484`), and auto-collapsing `152 u` Right Parts Bin Dock (`x = 800..952`).
  5. **Assist Modes & Audio:** Supports `ASSISTED` (default, shows dotted 1-second ball trajectory arc and socket compatibility highlights) and `CLASSIC` (pure manual intuition, no trajectory arc), plus `24` peak-normalized SFX, `2` clean mechanical loops (`motor_hum_loop.wav`, `fan_whir_loop.wav`), and `3` original 16-bit workshop music tracks.
- **Build & Google Play Compliance:**
  - Gradle `9.9.2`, Android Gradle Plugin `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties`, and test tasks configured with Java 21 toolchain.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant policy gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF page alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no analytics, no telemetry).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via:
    ```bash
    bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/gizmo-works
    ```
- **Reference Templates:**
  - `/Users/guy/dev/android/games/carrier-fury/` (Gradle `9.9.2` / AGP `9.5.2` / JDK 21 / `libGDX 1.14.2` / R8 / splash / Option A UI patterns)
  - `/Users/guy/dev/android/games/meadow-minesweeper/` (multi-touch zoom/pan viewport + puzzle catalog + save codec patterns)
  - `/Users/guy/dev/android/games/simple-dig/` & `/Users/guy/dev/android/games/root-beer-rush/` (16-bit sprite alpha-cut + normalized `.wav` audio scripts)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Curated 25-Part Contraption Catalog & Pure-Kotlin Simulation (`sim/`)

All physics, collision math, rotational/electrical circuits, rope/pulley constraints, 30 campaign puzzle layouts + reference solutions, hint logic, undo stack, and save serialization live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/gizmoworks/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 3.1 Why Pure-Kotlin 60 Hz Physics Beats `gdx-box2d` Here
1. **Cross-Device Determinism & JVM Proofs:** Floating-point C++ JNI differences never cause a puzzle to work on `Pixel_10` and fail in JVM tests. Every single one of the 30 campaign puzzles is deterministically simulated and proven solvable inside `PuzzleSolvabilityTest.kt` on every Gradle build.
2. **Rube Goldberg Semantics:** Contraption puzzles rely on clean rule-based interactions (rope tension thresholds, gear spin reversal, belt transfer, wind cones, candle fuse delays, domino toppling, seesaw catapulting) that require custom game logic regardless of rigid-body engine.
3. **Sub-5 MB Lean APK:** Avoids bundling extra `libgdx-box2d.so` binaries while still maintaining 16 KB ELF alignment via pure `libgdx.so`.

### 3.2 Complete 25 Interactive Parts + 2 Fixed Terrain Props

| # | Part ID | Category | Physics & Dimensions | Interactions & Connectors |
|---|---|---|---|---|
| 1 | `TENNIS_BALL` | Balls & Floaters | Dynamic circle `r = 14 u`, `mass = 0.6`, `restitution = 0.86` | High-bounce ball; blown strongly by fans/bellows; triggers switches/seesaws. |
| 2 | `BASKETBALL` | Balls & Floaters | Dynamic circle `r = 22 u`, `mass = 1.4`, `restitution = 0.72` | Classic primary goal ball for `GOAL_BASKET`; smooth rolling bounce. |
| 3 | `BOWLING_BALL` | Balls & Floaters | Dynamic circle `r = 22 u`, `mass = 5.5`, `restitution = 0.14` | Heavy weight; crushes `WOOD_CRATE`, catapults seesaws, pulls heavy ropes, low bounce. |
| 4 | `BALLOON` | Balls & Floaters | Buoyant circle `r = 18 u`, `mass = 0.3`, upward lift scaled by `airPressure` | Floats upward; has bottom `ROPE` socket; popped by `CANDLE`, `SCISSORS`, `SPIKE_STRIP`, or rocket exhaust. |
| 5 | `WOOD_PLANK` | Surfaces & Kinetics | Static OBB (`120 x 14 u`), rotatable `-75..+75 deg` (`15 deg` step) | Primary ramp/bridge/deflector (`friction = 0.25`); supports rolling acceleration. |
| 6 | `CONVEYOR_BELT` | Surfaces & Kinetics | Static OBB (`128 x 24 u`), horizontal/angled, `BELT_SOCKET` | Powered by `ELECTRIC_MOTOR` or `HAMSTER_WHEEL` via `FAN_BELT`; imparts `+/- 155 u/s` tangential drive; flip reverses direction. |
| 7 | `TRAMPOLINE` | Surfaces & Kinetics | Static elastic pad (`84 x 20 u`), rotatable `-45..+45 deg` | Launches falling/rolling balls along normal at `1.25x` restitution (`minBounceSpeed = 340 u/s`). |
| 8 | `SEESAW` | Surfaces & Kinetics | Pivoted plank (`136 x 12 u`) around center fulcrum (`-28..+28 deg`), left/right `ROPE` sockets | Transfers downward heavy impact on one arm into upward catapult impulse on the opposite arm. |
| 9 | `DOMINO` | Surfaces & Kinetics | Upright block (`14 x 46 u`), `mass = 0.9`, flippable fall bias | Topples sequentially when nudged (`angle >= 16 deg`), triggering switches, ramps, or next dominoes. |
| 10 | `WOOD_CRATE` | Surfaces & Kinetics | Dynamic/breakable box (`44 x 44 u`), `mass = 2.8`, `restitution = 0.10` | Blocks paths, weighs down seesaws/ropes, or shatters into splinters under heavy `BOWLING_BALL` / `BOTTLE_ROCKET` impact (`momentum >= 950`). |
| 11 | `ROPE` | Connectors & Drive | Polyline tether connecting two `ROPE_SOCKET`s (optionally via `PULLEY`s) | Transmits tension force and pull-trigger events; can be cut by `SCISSORS` or burned (`0.35 s`) by `CANDLE`. |
| 12 | `PULLEY` | Connectors & Drive | Fixed overhead wheel (`r = 16 u`) routing `ROPE` segments | Redirects rope pull vectors cleanly across corners/ceilings; spins visually as rope travels. |
| 13 | `FAN_BELT` | Connectors & Drive | Closed rubber drive loop linking 2 `BELT_SOCKET`s (`maxDist = 360 u`) | Transfers rotational torque (`rpm` + `spinDir`) from motors/wheels/gears to belts/fans/gears. |
| 14 | `BRASS_GEAR` | Connectors & Drive | Meshing gear (`r = 26 u`), `BELT_SOCKET` + perimeter teeth | Meshes automatically with adjacent gears (`dist <= 56 u`), reversing spin direction (`-spinDir`) and driving attached belts. |
| 15 | `ELECTRIC_MOTOR` | Power & Air | Powered drive box (`48 x 48 u`), `BELT_SOCKET` + `WIRE_SOCKET`, flip reverses dir | Outputs steady `1.0` torque when active (always on unless wired to a `WALL_SWITCH`). |
| 16 | `HAMSTER_WHEEL` | Power & Air | Dynamic generator cage (`56 x 56 u`), `BELT_SOCKET`, flip reverses dir | Starts asleep (`0` rpm); startled by nearby ball impact, domino tap, or bell bump to sprint for `8.0 s` (`1.2` torque). |
| 17 | `ELECTRIC_FAN` | Power & Air | Air blower (`46 x 46 u`), rotatable `8` directions (`45 deg`), `BELT_SOCKET` | Generates a `240 u` directional air cone (`180 u/s` wind flow) when spun via `FAN_BELT` or `BRASS_GEAR` (or self-powered toggle in locked props). |
| 18 | `BELLOWS` | Power & Air | Squeeze-air nozzle (`52 x 36 u`), flippable left/right | Compressing top paddle via falling ball/weight fires a strong `0.45 s` `340 u/s` air burst (`260 u` reach), then resets. |
| 19 | `BOXING_GLOVE` | Gizmos & Ignition | Spring-loaded glove (`52 x 38 u`), flippable left/right, `ROPE` or bump trigger | Fires a `44 u` spring punch (`+460 u/s` impulse) when bumped on trigger pad or pulled via `ROPE`. |
| 20 | `SCISSORS` | Gizmos & Ignition | Mounted shears (`44 x 32 u`), `ROPE_CUT` trigger zone | Snaps shut when bumped by a ball, domino, or seesaw, cleanly severing any `ROPE` passing through its blade zone. |
| 21 | `CANDLE` | Gizmos & Ignition | Wax candle (`24 x 42 u`) with active flame tip | Ignites `BOTTLE_ROCKET` fuses (`0.20 s`), burns `ROPE` (`0.35 s`), pops `BALLOON` (`0.05 s`); extinguished if hit by `ELECTRIC_FAN` / `BELLOWS` wind cone. |
| 22 | `BOTTLE_ROCKET` | Gizmos & Ignition | Paper rocket (`22 x 44 u`), rotatable `8` directions (`45 deg`) | Ignited by `CANDLE` flame or `0.25 s` spark; accelerates along nose vector (`480 u/s` thrust for `1.3 s`), pushing crates/balls and lighting targets. |
| 23 | `GOAL_BASKET` | Targets & Circuits | Wooden hoop & net (`64 x 52 u`), top sensor funnel | Captures `BASKETBALL` / `TENNIS_BALL` / `BOWLING_BALL` entering top rim; plays net swish and tallies goal count. |
| 24 | `WALL_SWITCH` | Targets & Circuits | Toggle lever (`38 x 38 u`), `WIRE_SOCKET` + `ROPE_SOCKET` | Flips `ON <-> OFF` when bumped by ball/domino/glove or pulled by `ROPE`; toggles connected `ELECTRIC_MOTOR` or `WORKSHOP_LAMP`. |
| 25 | `WORKSHOP_LAMP` | Targets & Circuits | Bulb fixture (`36 x 46 u`), `WIRE_SOCKET` | Lights up (`ON`) when powered by closed `WALL_SWITCH` or running `HAMSTER_WHEEL` / `ELECTRIC_MOTOR` generator link. |
| F1 | `STEEL_WALL` | Fixed Terrain | Pre-placed locked steel beam/barrier (variable length) | Immovable structural wall/floor (`restitution = 0.35`, `friction = 0.2`); cannot be removed by player. |
| F2 | `SPIKE_STRIP` | Fixed Terrain | Pre-placed locked brass tack strip (`64 x 16 u`) | Pops any `BALLOON` touching its teeth (`0.01 s`); acts as solid floor for hard balls. |

### 3.3 Deterministic 6-Stage Physics Tick (`ContraptionPhysics.kt`)
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), `dt` clamped at `<= 0.05f`, max `4` substeps/frame (`8` substeps in `2x` fast-forward mode), with `2` internal collision sub-passes and `4` constraint solver iterations per step to guarantee zero tunneling at high speeds.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` for subtle non-gameplay particle offsets only; all physics and collision resolution are 100% deterministic.
- **Per-Tick Execution Order:**
  1. **Circuit & Torque Graph (`ConnectorGraph.kt`):** Propagate `WALL_SWITCH` states to wired `ELECTRIC_MOTOR`s -> propagate active `rpm` & `spinDir` across `FAN_BELT` edges and meshing `BRASS_GEAR` pairs (flipping sign on gear tooth mesh) -> update `CONVEYOR_BELT` surface speeds and `ELECTRIC_FAN` active flags.
  2. **Environmental & Wind Forces (`ContraptionPhysics.kt`):** Apply `gravity = -480f * gravityScale` (`Zero-G = 0.0f`, `Moon = 0.38f`, `Earth = 1.0f`, `Heavy = 1.45f`), air drag `vel *= pow(0.992f, dt)`, `BALLOON` upward buoyancy `(+480f * (0.45f + 0.95f * airPressure))`, oriented `ELECTRIC_FAN` / `BELLOWS` wind cone accelerations (with falloff over `240 u` / `260 u`), and active `BOTTLE_ROCKET` thrust.
  3. **Rigid-Body & Kinematic Surfaces:** Integrate dynamic bodies; resolve Circle-vs-OBB (local-space closest-point clamping, Coulomb rolling torque/friction, `CONVEYOR_BELT` tangential velocity injection, `TRAMPOLINE` minimum launch speed), Circle-vs-Circle elastic impulses, `DOMINO` angular topple cascade, and `SEESAW` fulcrum angular impulse + end-arm catapult transfer.
  4. **Rope & Pulley Solver (`ConnectorGraph.kt`):** Solve total polyline distance `sum(|p[i+1] - p[i]|) <= rope.restLength` across `[anchorA -> pulley_1..N -> anchorB]` using inverse-mass position correction and pull-force delivery to `WALL_SWITCH`, `BOXING_GLOVE`, and `SEESAW` endpoints.
  5. **Mechanism & Thermal Triggers (`MechanismSystems.kt`):** Update `CANDLE` flame proximity (`0.20 s` rocket fuse, `0.35 s` rope burn-through, `0.05 s` balloon pop, wind extinguishment if inside active fan/bellows cone), `SCISSORS` blade overlap severing `ROPE`s, `BOXING_GLOVE` punch extension + impulse, `BELLOWS` squeeze burst timer, `HAMSTER_WHEEL` startle timer, `WOOD_CRATE` momentum shatter (`>= 950`), and `SPIKE_STRIP` balloon pop.
  6. **Goal Evaluation (`GoalEvaluator.kt`):** Evaluate win conditions cleanly with a `0.45 s` settle confirmation (`BALLS_IN_BASKET`, `ALL_BALLOONS_POPPED`, `ALL_LAMPS_LIT`, `TARGET_IN_ZONE`, `DOMINOES_TOPPLED`, or `COMPOUND_AND` combinations).

### 3.4 30-Puzzle Campaign (`PuzzleCatalog.kt`), Hint System & Freeform Sandbox
Five chapters of 6 curated puzzles each (`30` total), progressively introducing mechanics while rewarding parsimony (`3 Stars`: solved using `<= parParts` with unused bonus parts; `2 Stars`: solved using full bin; `1 Star`: solved after viewing Stage 2 Blueprint Hint):

| Chapter | Title & Backdrop | Mechanics Introduced | Example Puzzle Arc |
|---|---|---|---|
| **1** | **Tinker's Bench** (`bg_workshop_wood`) | Balls, Wood Planks, Trampolines, Seesaws, Goal Basket | `1-1` Ramp Drop -> `1-3` Trampoline Bank Shot -> `1-6` Bowling Ball Seesaw Catapult |
| **2** | **Belts & Gears** (`bg_workshop_clockwork`) | Electric Motors, Fan Belts, Conveyors, Brass Gears, Wall Switches, Workshop Lamps | `2-1` Belt Drive Delivery -> `2-3` Gear Reverse Chain -> `2-6` Dual-Switch Lamp & Basket |
| **3** | **Pulleys & Air** (`bg_workshop_attic`) | Ropes, Pulleys, Balloons, Scissors, Electric Fans, Bellows | `3-1` Balloon Lift & Spike Pop -> `3-3` Scissors Rope Drop -> `3-6` Bellows Fan Relay |
| **4** | **Sparks & Rockets** (`bg_workshop_lab`) | Candles, Bottle Rockets, Boxing Gloves, Dominoes, Wood Crates, Hamster Wheels | `4-1` Domino Switch Trigger -> `4-3` Candle Rocket Launch -> `4-6` Hamster Crate Shatter |
| **5** | **Mad Inventor's Lab** (`bg_workshop_lunar`) | Gravity (`Moon 0.38x`, `Heavy 1.45x`, `Zero-G 0.0x`), Air Pressure (`Thin`/`Dense`), Multi-Stage Compound Goals | `5-1` Moon Bounce -> `5-3` Dense-Air Balloon Express -> `5-6` The Grand Contraption (5-stage Rube Goldberg finale) |

- **2-Stage Non-Spoiling Hint System:**
  - **Stage 1 (Strategy Clue):** Highlights the primary bottleneck zone and displays a concise 1-sentence engineering clue (e.g., *"Use the Heavy Bowling Ball on the Seesaw right arm to launch the Tennis Ball over the steel wall."*).
  - **Stage 2 (Blueprint Ghost):** Renders translucent cyan ghost outlines (`35%` alpha) for the verified reference solution placements on the workbench (deducting `3-star` eligibility to max `2` stars if used, never locking out completion).
- **Freeform Workshop Sandbox (`SANDBOX_EDIT <-> SANDBOX_RUN`):**
  - Unlimited Parts Bin access across all `25` interactive parts plus `STEEL_WALL` and `SPIKE_STRIP` props.
  - Live Environment Inspector modal: Gravity preset (`Zero-G`, `Moon`, `Earth`, `Heavy`), Air Pressure (`Thin`, `Normal`, `Dense`), and Backdrop picker (`5` scenes).
  - `6` local blueprint save slots persisted via `ContraptionSaveCodec.kt` plus `3` pre-built sample contraption templates to inspect, remix, and tinker with immediately.

### 3.5 Canonical `GamePhase` State Machine & Save Codec (`ContraptionSaveCodec.kt`)

```text
INTRO ---> READY ---> CHAPTER_SELECT ---> EDITING (BLUEPRINT) <---> SIMULATING (PLAY)
                                            |                            |
                                            +---> PAUSED <--- (BACK) <---+
                                            |                            |
                                            v                            v
                                      SANDBOX_EDIT <-> SANDBOX_RUN   PUZZLE_SOLVED ---> NEXT PUZZLE
```

- **Auto-Pause & Snapshot Safety:** `onPause()` or Android `BACK` transitions active simulation cleanly into `PAUSED` (silencing mechanical loops), and `STOP` resets every dynamic entity deterministically back to the pre-run blueprint snapshot.
- **Corruption-Safe Persistence (`ContraptionSaveCodec.kt`):** Atomic local JSON/key-value serialization of campaign completion (`puzzleId -> stars, bestTimeSec, bestPartsUsed`), `6` sandbox contraption blueprints, and all Settings toggles, with strict fallback defaults on corrupt/missing data.

---

## 4. 16-Bit Art Direction, Asset Manifest & Normalized Audio Pipeline

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly so every visual and audio asset is original, cohesive, license-safe, and verified prior to integration.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit Amiga/SNES tinker workshop pixel art, crisp dark outlines, warm tactile wood brass and steel shading, clean silhouettes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** All foreground parts and props generated `1:1` on flat solid `#FF00FF` magenta with generous margins, zero floor shadow, canonical right/up orientation (`facing RIGHT` or upright `0 deg`), and **strictly no pink or magenta colors anywhere on subjects** (balloons are crimson-red `#E11D48` or golden-amber `#F59E0B`; boxing glove is cherry-red leather; tennis ball is electric lime; basketball is burnt orange).
- **Post-Processing & QA:**
  - `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy` for corner-seeded 4-neighbor BFS flood-fill alpha-cut, enclosed interior cutout pass (critical for pulley spokes, gear cutouts, basketball hoops, scissors handles, and hamster wheel bars), 2px magenta edge despill, tight-crop + resize, and dark checkerboard (`#1C1412` / `#2C201C`) contact-sheet rendering.
  - Visually inspect the contact sheet before Phase 3 to guarantee zero uncut magenta pockets or fringe halos.

### 4.2 Complete Visual Asset Manifest (`app/src/main/assets/`)

- **5 Widescreen Workshop Backdrops (`sprites/bg_*.png`, `1024 x 576`, `0.74x` attenuated brightness + edge vignette, scaled with cover aspect):**
  - `bg_workshop_wood.png` (Warm oak tinkerer's wall pegboard & workbench frame, clear muted center)
  - `bg_workshop_clockwork.png` (Brass-trimmed drafting room with distant blueprint grid & shelves along edges)
  - `bg_workshop_attic.png` (Cozy timber-rafter attic workshop with subtle skylight beams)
  - `bg_workshop_lab.png` (Slate-blue brick inventor's lab with muted oscilloscope silhouettes at far corners)
  - `bg_workshop_lunar.png` (Deep midnight observatory dome window showing starry void & lunar horizon)
- **33 Alpha-Cut Sprites (`sprites/`):**
  - Balls & Floaters: `part_tennis_ball.png` (`36px`), `part_basketball.png` (`52px`), `part_bowling_ball.png` (`52px`), `part_balloon.png` (`56px`), `fx_balloon_pop_1.png`, `fx_balloon_pop_2.png`
  - Surfaces & Kinetics: `part_wood_plank.png` (`128px` w), `part_conveyor_frame.png` (`136px` w), `part_trampoline.png` (`92px` w), `part_seesaw_plank.png` (`144px` w), `part_seesaw_fulcrum.png` (`36px`), `part_domino.png` (`52px` h), `part_wood_crate.png` (`52px`), `fx_crate_splinter.png`
  - Connectors & Power: `part_pulley.png` (`40px`), `part_brass_gear.png` (`58px`), `part_electric_motor.png` (`56px`), `part_hamster_cage.png` (`64px`), `part_hamster_runner_1.png`, `part_hamster_runner_2.png`
  - Air, Gizmos & Ignition: `part_electric_fan.png` (`54px`), `part_fan_blades.png` (`42px`), `part_bellows.png` (`56px`), `part_boxing_glove.png` (`60px`), `part_scissors_open.png` (`48px`), `part_scissors_shut.png` (`48px`), `part_candle.png` (`48px`), `fx_flame_1.png`, `fx_flame_2.png`, `part_bottle_rocket.png` (`52px`)
  - Targets, Circuits & Terrain: `part_goal_basket.png` (`72px`), `part_wall_switch.png` (`44px`), `part_workshop_lamp_off.png` (`52px`), `part_workshop_lamp_on.png` (`52px`), `prop_steel_wall.png` (`128px` w), `prop_spike_strip.png` (`72px` w)
  - *(Note: Dynamic ropes, fan belts, conveyor tread chevrons, wind gusts, rocket exhaust trails, and ghost trajectory arcs are drawn cleanly via pooled `ShapeRenderer` / crisp vector geometry with `GL_BLEND` enabled so arbitrary lengths and angles stay razor-sharp without stretching.)*
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (tabular monospace numerals + crisp HUD/modal glyph set)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png` for `INTRO` & `ABOUT`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Audio Manifest (`scripts/generate_sfx.py`)
Synthesize all audio as `22050 Hz` 16-bit mono PCM `.wav` files (zero external licensing risk, instant `SoundPool` load, verified via `ffmpeg -af volumedetect`):
- **24 Peak-Normalized SFX (`-0.7 dB` peak, cooldown-throttled `>= 45 ms` per sound ID):**
  - `part_pickup.wav`, `part_snap.wav`, `part_rotate.wav`, `part_delete.wav`, `wire_connect.wav`, `lever_play.wav`, `lever_stop.wav`
  - `bounce_tennis.wav`, `bounce_basket.wav`, `thud_bowling.wav`, `trampoline_boing.wav`, `domino_clack.wav`, `crate_shatter.wav`
  - `balloon_pop.wav`, `scissors_snip.wav`, `glove_boing.wav`, `bellows_puff.wav`, `switch_click.wav`, `lamp_buzz_on.wav`
  - `fuse_spark.wav`, `rocket_whoosh.wav`, `goal_swish.wav`, `puzzle_solved.wav`, `ui_click.wav`
- **2 Loop Channels (`-4.0 dB` peak, tracked stream IDs stopped on `STOP`, `PAUSED`, `onPause()`):**
  - `motor_hum_loop.wav` (warm brushed electric motor hum active only when a motor/hamster wheel spins)
  - `fan_whir_loop.wav` (soft wooden fan blade breeze active only when a powered fan spins)
- **3 Peak-Normalized Music Tracks (`-6.0 dB` peak):**
  1. `music/title_theme.wav` - 100% original playful 16-bit clockwork-workshop harpsichord & synth theme
  2. `music/workshop_theme.wav` - calm, inquisitive blueprint tinkering groove for `EDITING` & `SANDBOX_EDIT`
  3. `music/sim_run_theme.wav` - upbeat kinetic contraption-in-motion march for `SIMULATING` & `SANDBOX_RUN`

---

## 5. Mobile Touch Workshop Controls, Option A Dark-First UI & Accessibility

### 5.1 Multi-Touch Workshop Controls (`WorkshopInputController.kt`)
- **Viewport Unprojection & Gesture Isolation:**
  - Single finger on a Parts Bin tile -> begins drag-and-drop spawn directly onto the playfield with `+44 u` upward thumb offset; Parts Bin auto-collapses once the pointer crosses `x < 792`.
  - Single finger on an editable playfield part -> selects part and drags with `+44 u` upward offset (if moved past `6 u` slop); releasing without drag toggles selection and opens the floating **Contextual Selection Bar**.
  - Single finger in `WIRE_CONNECT` mode -> taps glowing compatible sockets (`Source -> Pulley(s) -> Target`) with immediate cyan rubber-band preview; tapping empty space cancels cleanly.
  - Two-finger pinch / drag on empty playfield -> smooth camera zoom (`1.0x..2.0x`) and pan clamped to `[12..792, 12..484]`; `FIT` HUD button resets zoom to `1.0x`.
- **Contextual Selection Bar (Bottom-Left Floating Pill, `>= 48 x 48 u` buttons with `>= 8 u` gaps):**
  - **`-15°` / `+15°` Rotate** (when part is rotatable)
  - **`FLIP`** (horizontal flip for conveyors, seesaws, bellows, boxing gloves, motors, hamster wheels, dominoes)
  - **4-Way Nudge (`<-`, `^`, `v`, `->`)** (`4 u` precision nudge per tap)
  - **`LINK`** (enters Tap-to-Connect mode for `ROPE` / `FAN_BELT` / `WALL_SWITCH` sockets)
  - **`DEL`** (returns part to Parts Bin and pushes Undo command)
- **Hardware Keyboard Support:** `Space` Play/Stop toggle, `Q/E` or `R` rotate `+/-15 deg`, `F` flip, Arrow keys nudge `4 u`, `Delete/Backspace` remove selected part, `G` snap grid toggle, `H` hint, `Ctrl+Z` / `Ctrl+Y` Undo/Redo, `P` / `Esc` / Android `BACK` pause cleanly.

### 5.2 HappyPuppyApps Option A Dark-First UI & Modals (`WorkshopHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:**
  - `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** `ThemeContrastTest.kt` asserts `>= 4.5:1` contrast for all text/background pairs and `>= 3.0:1` for UI accents.
- **Top HUD Bar (`52 u` tall, `y = 488..540`, inset clear of cutouts):**
  - Left: Chapter/Puzzle badge + concise Goal Pill (`"Dunk 1 Basketball"` / `"Light 2 Lamps"` / `"Pop All Balloons"`).
  - Center: `UNDO`, `REDO`, `GRID` (snap `8 u`), `FIT` (when zoomed), `HINT` (2-stage clue/ghost), and `1x / 2x` simulation speed toggle.
  - Right: High-visibility **`PLAY` / `STOP`** lever button (`#34D399` emerald when ready, `#FB7185` coral during `SIMULATING`) + `>= 48 u` `PAUSE` button.
- **Title Screen (`READY`):**
  - Workshop hero card with **`CAMPAIGN (30 PUZZLES)`**, **`FREEFORM SANDBOX`**, **`HOW TO TINKER`** (visual 3-card quick guide: Place & Nudge, Tap-to-Connect Ropes/Belts, Pull Play Lever), and **`SETTINGS`** / **`ABOUT`**.
- **Chapter & Puzzle Select (`CHAPTER_SELECT`):**
  - 5 Chapter tabs (`1..5`) + 6 Puzzle cards per chapter showing puzzle number, title, goal icon, earned stars (`0..3`), and total `Stars: X / 90` counter.
- **Puzzle Solved Modal (`PUZZLE_SOLVED`):**
  - Displays `1..3` animated stars, simulation time, spare parts count, **`NEXT PUZZLE`**, **`REPLAY`**, and **`TWEAK BLUEPRINT`** (`EDITING`).
- **Settings Screen (Option A Grouped Cards - Every Toggle Wired):**
  1. **Audio & Feedback:** Sound Effects (`On/Off`), Music (`On/Off`), Haptics (`On/Off`).
  2. **Workshop Controls:** Assist Trajectory Arc (`Assisted` / `Classic`), Default Snap Grid (`On/Off`).
  3. **Accessibility:** Reduced Motion (`Off/On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
  4. **Data & About:** Reset Campaign Progress (confirmation dialog with **`Cancel`** safe default) and **About Gizmo Works** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"`, Privacy Policy link / MIT License info).
- **Splash & Studio Intro (`StartupSplashController.kt`):**
  - Android 12+ system splash (`#0B1020`, adaptive vector gear+bulb emblem, `splash_branding_happy_puppy.webp`), handing over seamlessly into the `~1.1 s` tap-to-skip Happy Puppy Presents + game emblem intro.

---

## 6. Kotlin + libGDX Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/gizmo-works/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Alpha-cut, interior cutout, 2px despill, contact sheet
│   └── generate_sfx.py                      # 24 SFX + 2 loops + 3 music WAVs + volumedetect audit
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk = 36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # sensorLandscape, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # arcade_ui.fnt + arcade_ui.png
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # title_theme, workshop_theme, sim_run_theme
        │   │   ├── sfx/                     # 24 SFX + 2 loop WAVs
        │   │   └── sprites/                 # 5 workshop backdrops + 33 alpha-cut parts/FX sprites
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/gizmoworks/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── GizmoWorksGdxGame.kt     # Thin ApplicationAdapter, ExtendViewport(960, 540), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── ContraptionModels.kt # PartType (25), PlacedPart, Wire/Belt/Rope edges, GamePhase, Events
        │       │   ├── ConnectorGraph.kt    # Circuit propagation, gear meshing, belt RPM, rope/pulley solver
        │       │   ├── ContraptionPhysics.kt# 60 Hz OBB/circle collisions, gravity/air pressure, wind cones
        │       │   ├── MechanismSystems.kt  # Candle ignition, scissors, boxing glove, bellows, hamster, crate
        │       │   ├── GoalEvaluator.kt     # Goal rules, settle confirmation, 1-3 star rating
        │       │   ├── PuzzleCatalog.kt     # 5 chapters x 6 puzzles (30 total) + reference solutions & hints
        │       │   ├── BlueprintEditor.kt   # Grid snap, placement bounds, Tap-to-Connect validation, 20-step Undo/Redo
        │       │   ├── ContraptionEngine.kt # Fixed-step accumulator, trajectory preview arc, snapshot reset
        │       │   └── ContraptionSaveCodec.kt # Corruption-safe progress, 6 sandbox slots & settings codec
        │       ├── render/
        │       │   ├── WorkshopSprites.kt   # Texture loader & centralized dispose()
        │       │   ├── WorkshopBackdropRenderer.kt # Cover-aspect workshop backdrop + subtle blueprint grid
        │       │   └── ContraptionRenderer.kt # Painter's order, animated gears/ropes/belts/wind, GL_BLEND
        │       ├── input/
        │       │   └── WorkshopInputController.kt # +44u drag offset, tap-to-connect, pinch-zoom, hotkeys
        │       ├── audio/
        │       │   └── WorkshopAudioController.kt # Cooldown SFX, motor/fan loop management, 3 music tracks
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── WorkshopHudAndModals.kt # Top HUD, Parts Dock, Selection Bar, Chapter grid, Sandbox, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences (stars, sandbox blueprints, assist/grid/audio toggles)
        └── test/java/com/happypuppy/gizmoworks/sim/
            ├── PhysicsAndCollisionsTest.kt  # Gravity/air pressure, OBB ramps, conveyor, trampoline, seesaw
            ├── ConnectorGraphTest.kt        # Gear spin reversal, fan belt torque, switch circuits, rope/pulley
            ├── MechanismsAndHeatTest.kt     # Candle fuse/rope burn/wind out, scissors, glove, bellows, crate
            ├── PuzzleSolvabilityTest.kt     # Deterministically simulates & proves ALL 30 campaign puzzles solvable
            ├── BlueprintAndUndoTest.kt      # Snap grid, socket wiring validation, 20-step Undo/Redo, snapshot reset
            ├── SaveCodecTest.kt             # Round-trip campaign stars, 6 sandbox slots, corrupt-string fallback
            └── ThemeContrastTest.kt         # WCAG >= 4.5:1 text & >= 3.0:1 UI accent contrast assertions
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Contraption Engine & 30-Puzzle Solvability Proofs
1. Create `/Users/guy/dev/android/games/gizmo-works/` with Gradle `9.9.2` / AGP `9.5.2` / libGDX `1.14.2` config (`targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21), `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, and sync shared skills.
2. Implement all `sim/` modules (`ContraptionModels.kt`, `ConnectorGraph.kt`, `ContraptionPhysics.kt`, `MechanismSystems.kt`, `GoalEvaluator.kt`, `PuzzleCatalog.kt`, `BlueprintEditor.kt`, `ContraptionEngine.kt`, `ContraptionSaveCodec.kt`) with zero Android/libGDX imports.
3. Write `>= 45` deterministic JVM unit tests, including `PuzzleSolvabilityTest.kt` running every single one of the `30` campaign puzzle reference solutions end-to-end on the `60 Hz` engine to prove `100%` solvability, plus physics/collision, gear/belt/rope, candle/scissors/rocket, undo/redo, save codec, and WCAG contrast tests.

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & Normalized Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit Amiga/SNES workshop pixel-art prefix to generate all `5` workshop backdrops and `33` foreground part/prop sprites on flat `#FF00FF` magenta (strictly zero pink/magenta on subjects).
2. Run `scripts/process_sprites.py` via `uv` for BFS alpha-cut, interior cutout pass, 2px magenta despill, tight-crop/resize, and dark checkerboard contact-sheet rendering; inspect the contact sheet visually and regenerate any asset with uncut pockets or fringe halos.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png` plus adaptive vector launcher and `#0B1020` system splash resources.
4. Run `scripts/generate_sfx.py` to synthesize all `24` SFX (`-0.7 dB` peak), `2` mechanical loops (`-4.0 dB` peak), and `3` music tracks (`-6.0 dB` peak), and verify every WAV file with `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Mobile Touch Workshop Controls, Audio & Option A UI
1. Implement `WorkshopSprites.kt`, `WorkshopBackdropRenderer.kt`, and `ContraptionRenderer.kt` (painter's order, animated gears/hamster/flame, polyline ropes/belts, wind particles, rocket smoke, `ASSISTED` trajectory preview arc, ghost Stage-2 hints, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `WorkshopInputController.kt` (`+44 u` drag offset, auto-collapsing Parts Dock, Tap-to-Connect socket wiring, Contextual Selection Bar, 2-finger pinch-zoom/pan, hardware keyboard shortcuts) and `WorkshopAudioController.kt` (cooldown SFX, clean motor/fan loop lifecycle, music tracks, haptics, `reducedMotion`).
3. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `WorkshopHudAndModals.kt` (Top HUD Bar, Parts Dock, Selection Bar, Title, Chapter/Puzzle Grid, Puzzle Solved modal, Sandbox Environment Inspector & 6 Save Slots, Pause, Settings, About), `GameRepository.kt`, `GizmoWorksGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`):
   - Measure cold start via `am start -W`.
   - Exercise Title, Chapter Select, Campaign puzzles (drag with offset, rotate/nudge, Tap-to-Connect rope/belt, `PLAY/STOP` simulation, Undo/Redo, 2-stage Hint, Puzzle Solved -> Next Puzzle), Freeform Sandbox + Environment modifiers + Save/Load slot, Pause/Resume + `HOME` auto-pause, Settings (`Assisted` vs `Classic` trajectory, Snap Grid, Audio toggles, Reduced Motion), and About screen.
   - Confirm clean `logcat` (zero crashes/ANRs/OpenGL errors) and capture verified screenshots into `screenshots/`.
4. Write `README.md` with screenshot gallery, *The Incredible Machine* heritage & mechanics overview, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
