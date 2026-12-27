# Clutch & Drive — Android MVP

A side-view 2D clutch-and-drive training simulation for Android, written in Kotlin.
Train hill starts, gear shifts, speed limits, stop signs and traffic lights with
responsive **Clutch / Throttle / Brake** sliders and a manual gearbox (**R, N, 1–6**).

This is a runnable test version (MVP): 8 structured training levels plus a sandbox
free-drive hill, with star ratings and an error breakdown at level completion.

## Features

- **Decoupled simulation kernel** (`sim` package, zero Android dependencies):
  fixed-timestep loop (dt = 1/60 s with accumulator), terrain gradients with
  gravity/rolling-resistance/aero-drag/brake forces, manual gearbox with clutch
  engagement curve and bite-point (Schleifpunkt) zone, engine rpm dynamics,
  wheel roll-back on slopes, engine stall below the stall rpm, starter restart.
- **2D side-view renderer** (`SurfaceView` Canvas): terrain slope, car body with
  rotating wheels, speed-limit signs, stop signs, traffic lights (red → green),
  bite-point glow indicator plus rpm/clutch gauge strip.
- **Jetpack Compose HUD**: three sliders (Clutch, Throttle, Brake), gear selector
  (R, N, 1–6), ignition/restart button after stall, pause menu, level selector,
  mute toggle, result dialog with stars and error breakdown.
- **Procedural audio** (`AudioTrack`, no external assets): rpm-mapped engine hum
  with harmonics, stall cough, starter crank, gear-shift/UI click, mute toggle.
- **27 JVM unit tests** for the simulation kernel (JUnit 4).

## Project structure

```
app/src/main/java/com/majestatics/clutchgame/
├── MainActivity.kt               # Compose host (landscape)
├── GameController.kt             # Owns simulator + inputs + audio + UiState
├── sim/                          # Pure Kotlin kernel (no Android imports)
│   ├── Gearbox.kt                # R, N, 1..6 with ratios
│   ├── VehicleSpec.kt            # Vehicle parameters, torque curve, bite zone
│   ├── Terrain.kt                # Segment-based gradient/elevation profile
│   ├── VehicleState.kt           # DriverInputs + VehicleState
│   ├── Simulator.kt              # Fixed-timestep physics/drivetrain/stall
│   ├── Level.kt                  # Level definitions + evaluation + star rating
│   └── LevelFactory.kt           # 8 training levels + sandbox
├── audio/EngineAudio.kt          # Procedural AudioTrack engine synthesizer
├── render/GameSurfaceView.kt     # Side-view Canvas renderer
└── ui/ClutchGameApp.kt           # Compose HUD, dialogs, sliders, gear selector
app/src/test/java/com/majestatics/clutchgame/sim/   # JUnit kernel tests
```

## Building

Requirements: **JDK 17**, **Gradle 8.7**, **Android SDK 34** (minSdk 24).

The wrapper JAR is not checked in. Either open the project in Android Studio
(which offers to set up the wrapper), or generate it once with a local Gradle:

```bash
gradle wrapper --gradle-version 8.7
```

Then:

```bash
# Unit tests (pure JVM, no emulator needed)
./gradlew :app:testDebugUnitTest

# Assemble the debug APK
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Testing the simulation kernel standalone

The `sim` package has no Android dependencies, so the tests also run with a plain
Kotlin compiler + JUnit 4:

```bash
kotlinc app/src/main/java/com/majestatics/clutchgame/sim/*.kt \
  app/src/test/java/com/majestatics/clutchgame/sim/*.kt \
  -cp junit-4.13.2.jar:hamcrest-core-1.3.jar -d sim-tests.jar
java -cp sim-tests.jar:junit-4.13.2.jar:hamcrest-core-1.3.jar:kotlin-stdlib.jar \
  org.junit.runner.JUnitCore \
  com.majestatics.clutchgame.sim.GearboxTest \
  com.majestatics.clutchgame.sim.ClutchAndStallTest \
  com.majestatics.clutchgame.sim.HillRollbackTest \
  com.majestatics.clutchgame.sim.LevelEvaluatorTest
```

## Controls

| Control | Action |
| --- | --- |
| Clutch slider | 0 % = released (locked), 100 % = pressed (open). The bite-point zone is roughly 20–55 % pedal travel. |
| Throttle slider | Engine torque 0–100 %. |
| Brake slider | Service brake 0–100 %. |
| Gear buttons | R, N, 1–6. |
| Ignition / Restart | Appears after a stall; cranks the engine. |
| Menu / Levels | Pause menu and level selector (includes Sandbox). |

## Training levels

1. **Flat Start & Gears** – pull away and shift up.
2. **Gentle Hill Start** – 12 % incline, bite-point control.
3. **Steep Hill Start** – 18 % incline.
4. **Speed Limit Zone** – 30 km/h zone.
5. **Urban Stop Sign** – full stop at the sign.
6. **Traffic Light** – red → green transitions.
7. **Downhill Engine Brake** – 8 % descent + stop sign.
8. **Mountain Combined** – hill start + stop sign + speed zone.
9. **Sandbox Free-Drive Hill** – no rules, mixed terrain, all mechanics.

Failure/penalty rules: engine stall (counted), roll-back beyond 1.0 m (fail),
0.3 m (warning), speeding, running a red light (fail), missing a stop-line halt.
Stars: 3 = clean, 2 = up to 2 error points, 1 = more errors, 0 = failed.

## Milestone status

- **Milestone 1 – Physics kernel + JUnit tests:** done (27 tests passing).
- **Milestone 2 – Procedural AudioTrack synthesizer:** done.
- **Milestone 3 – Renderer + Compose controls + playable levels + evaluation:** done.

## TODO / known limitations (MVP → full version)

- Expand from 9 to **20 curated levels** (more mountain passes, night races,
  traffic-light sequences, combined urban/mountain scenarios).
- Generate and check in the **Gradle wrapper JAR** (`gradle wrapper`).
- Add **wheel slip / traction control** model (currently unlimited traction).
- Clutch model is a single-plate slip model; no dual-mass flywheel or torque
  converter behaviour.
- Renderer: parallax background, more roadside props, damage/scuff effects.
- Audio: gear-shift synchronizer sound, load-dependent pitch, separate exhaust note.
- Save best star ratings per level (DataStore), haptics (optional).
- UI polish: touch pedals as alternative input, accessibility, tablett layouts.
- Instrumented tests on emulator for renderer/audio smoke checks.
