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

## Current playable systems

- Landscape Android launcher and 3D cave / outpost arena.
- Animated player and alien enemies.
- Touch joystick, camera follow and nearest-target automatic firing.
- Six weapon modes: assault rifle, shotgun, flamethrower, laser, rocket launcher and plasma cannon.
- Enemy waves, elite enemies, boss waves and a faster second boss phase.
- XP, level-up choices, damage and fire-rate upgrades, weapon switching and health.
- Crystal resource pickups, kill rewards and lifetime resource tracking.
- Final extraction guardian and a victory state after defeating it.
- Styled HUD, movement joystick, pause menu, settings and game-over summary.
- Local settings persistence for graphics preset, vibration, sensitivity and volume values.

## Build

GitHub Actions workflow: `.github/workflows/cosmic-misfits-android.yml`.

The workflow:
1. Fetches the selected CC0 models and textures.
2. Validates glTF resource references.
3. Builds the Android debug APK with Java 17 and Android SDK 35.
4. Verifies APK signature and archive integrity.
5. Runs a best-effort Android API 35 emulator launch smoke test.
6. Uploads the APK as `COSMIC-MISFITS-debug-APK`.

Local build (after placing the staged model assets in `android/src/main/assets/models`):

```bash
gradle :android:assembleDebug
```

APK output: `android/build/outputs/apk/debug/android-debug.apk`.

## Remaining work

This is an evolving playable build, not a finished commercial release. Remaining work includes real music and sound effects with functional volume mixing, deeper weapon evolutions and synergies, more enemy variety and attack patterns, extraction visuals, stronger VFX and shadows, broader persistent progression, balance tuning and hands-on testing on physical Android devices. The emulator smoke test is not a substitute for testing on the target phone.
