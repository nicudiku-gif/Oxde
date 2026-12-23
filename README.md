# COSMIC MISFITS — Native Android prototype

A native Android 3D top-down survival-shooter prototype built with Kotlin-compatible Java + LibGDX (Android backend). It is not a web game.

## Build
The GitHub Actions workflow `.github/workflows/cosmic-misfits-android.yml` builds a debug APK with Android SDK 35 and Java 17 and uploads it as an Actions artifact.

To build locally with Android SDK and Gradle installed:

```bash
gradle :android:assembleDebug
```

APK output: `android/build/outputs/apk/debug/android-debug.apk`.

## Current playable slice
- Landscape Android launcher and 3D perspective cave arena
- Touch joystick movement and automatic nearest-target firing
- Enemy waves, enemy pursuit, player health, kills, XP and level-up choice screen
- Crystal resource pickups represented in the arena and resource rewards on enemy defeat
- Pause, settings, restart, main menu and game-over summary
- Settings controls for music/SFX volume values, graphics preset, vibration toggle and movement sensitivity

## Known incomplete systems
This is an initial playable foundation, not a finished commercial game. Dedicated weapon classes/evolutions, full boss phases, actual audio assets/mixing, extraction/victory objective, robust persistent save data, detailed character/enemy animation, and device-level QA remain to be implemented. The APK is not considered verified until the workflow succeeds and the package is install-tested on Android.
