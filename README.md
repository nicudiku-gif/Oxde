# COSMIC MISFITS — Android 3D survivor shooter

A native Android 3D top-down / isometric survival shooter built with Java, LibGDX and the Android backend. This is an Android app, not a browser game.

## Visual assets

The Android build downloads a curated subset of free CC0 Quaternius assets from the public `agentkaerf/FreeModels` mirror:
- Animated astronaut player model with pistol.
- Three animated alien enemy models.
- Sci-fi outpost props, lockers, crates, barrels and supply equipment.
- Low-poly space rocks, buildings and structural pieces.
- The required glTF buffers, texture maps and CC0 license files are staged into the APK during CI.

The game uses the `gdx-gltf` PBR scene renderer with directional lighting. The workflow validates every external glTF buffer and image reference before compiling.

The ship hub also includes a small CC0 GLB set from Grab3D under `android/src/main/assets/models/ship/`: a complete low-poly ship, corridor, bridge console, viewport wall, and airlock. Each asset is fetched by the Android CI workflow from its exact Grab3D model page, with its source license/provenance notice and manifest. The Replit workspace's measured 512-pixel optimized copies are documented in the audit; the CI workflow currently stages the publisher's original GLB downloads, so those optimized size figures are not claimed for the CI downloads. The asset comparison, download sizes, texture budget, and caveats are recorded in [`docs/ASSET_AUDIT.md`](docs/ASSET_AUDIT.md).

## Current playable systems

- Landscape Android launcher, safe navigable ship hub, and 3D cave / outpost mission.
- Hub mission terminal, persistent weapon loadout, movable airlock hatches, and touch-friendly flight-deck navigation.
- Animated player and alien enemies.
- Touch joystick, camera follow and nearest-target automatic firing.
- Six weapon modes: assault rifle, shotgun, flamethrower, laser, rocket launcher and plasma cannon.
- Enemy waves, elite enemies, boss waves and a faster second boss phase.
- XP, level-up choices, damage and fire-rate upgrades, weapon switching and health.
- Crystal resource pickups, kill rewards and lifetime resource tracking.
- Final extraction guardian and a victory state after defeating it.
- Styled HUD, movement joystick, pause menu, settings and game-over summary.
- CC0 ambient soundtrack and distinct weapon, impact, enemy, level-up, victory and UI sound effects.
- Functional music and SFX volume controls; graphics preset, vibration and sensitivity settings are saved locally.
- Branded native Android launch artwork stays visible until the first initialized game frame; startup failures show an error instead of simulated progress.

## Build

GitHub Actions workflow: `.github/workflows/cosmic-misfits-android.yml`.

The workflow:
1. Fetches selected CC0 models, textures, music and sound effects.
2. Validates glTF resource references.
3. Builds the Android debug APK with Java 17 and Android SDK 35.
4. Verifies APK signature and archive integrity.
5. Uploads the APK as `COSMIC-MISFITS-debug-APK`.
6. Runs a best-effort Android API 35 emulator launch smoke test and captures a screenshot for visual QA.

Local build (after placing the staged model and audio assets in `android/src/main/assets/models` and `android/src/main/assets/audio`):

```bash
gradle :android:assembleDebug
```

APK output: `android/build/outputs/apk/debug/android-debug.apk`.

## Remaining work

This is an evolving playable build, not a finished commercial release. Remaining work includes deeper weapon evolutions and synergies, more enemy variety and attack patterns, a more visible extraction sequence, stronger VFX and shadows, broader persistent progression, balance tuning and hands-on testing on physical Android devices. The emulator smoke test is not a substitute for testing on the target phone.

## Overhaul verification status

Java source compilation and Android XML well-formedness checks pass, and the selected GLB assets, embedded image sizes, license notices, and scene budgets are recorded in [`docs/ASSET_AUDIT.md`](docs/ASSET_AUDIT.md). No APK was built or packaged for this overhaul. Android resource linking, emulator launch/splash verification, and physical-device performance remain unverified until an APK build is separately authorized.


## Audio asset notes

- Ambient music: “Exploration Theme” by Cleyton Kauffman, CC0, distributed with its provenance/license note.
- Weapon sounds: Kenney Sci-Fi Sounds, CC0.
- UI, hit, death, level-up and victory cues: CC0 audio from the Open MOBA audio palette, distributed with its license/provenance notice.