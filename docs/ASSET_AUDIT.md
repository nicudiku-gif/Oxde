# COSMIC MISFITS asset audit and implementation plan

Audit date: 2026-12-24

## Existing project map

- **Engine:** Java, LibGDX 1.13.1, Android backend, and `gdx-gltf` 2.3.0.
- **Startup:** `AndroidLauncher` selects GLES 3 when reported by the device, then immediately calls `initialize`. The manifest currently uses the stock light Material theme and has no splash resources.
- **Game flow:** `CosmicMisfitsGame` owns menu, combat, pause, settings, level-up, defeat, and victory states. `startRun()` currently starts combat directly. `update()` contains the only enemy and boss creation paths.
- **Rendering:** a LibGDX `ModelBatch` draws generated primitive geometry; a `gdx-gltf` `SceneManager` draws the animated player, enemies, and static scenery. The camera follows the player. Model assets are fetched by the GitHub Actions workflow into the Android assets tree rather than committed.
- **Current hub:** a generated 36-by-36 room with box walls, ceiling, consoles, windows, and lamps, all created in `buildModels()` / `buildShipInterior()`. There is no hub-safe state or navigable terminal flow.
- **Assets available in this checkout:** no staged model or audio files. The existing CI workflow downloads models and audio from public repositories.

## Candidate comparison

| Candidate | Quality and coverage | Formats and observed cost | Source and license | Android assessment |
| --- | --- | --- | --- | --- |
| **Grab3D Cozy Modular Spaceship Interior Kit** | Purpose-built, coherent ship corridor, viewport, doors, bridge console, engine, bunks, and other furnished interior details; 30 models across a full kit. | GLB; kit page reports 35 MB total. Individual examples: straight corridor 13,104 triangles / 1,003 KB; light bridge console 12,506 triangles / 710 KB; large viewport 9,244 triangles / 792 KB; airlock 16,526 triangles / 1.4 MB. | [Kit](https://grab3d.com/kits/cozy-spaceship-interior), [corridor](https://grab3d.com/models/sci-fi/spaceship-corridor-straight/), [console](https://grab3d.com/models/sci-fi/spaceship-bridge-console/), [viewport](https://grab3d.com/models/sci-fi/spaceship-viewport-window-large/), [airlock](https://grab3d.com/models/sci-fi/spaceship-airlock-door/), and [CC0 terms](https://grab3d.com/license/). The model pages label assets CC0 1.0 and link per-model provenance files. | Best visual fit and modular coverage. Select only a small set of light assets; avoid adding the entire 35 MB kit. GLB is binary glTF and should be checked with the project's `gdx-gltf` loader before reliance. |
| **Grab3D Low Poly Spaceship** | Complete, recognizable starfighter silhouette; useful as a docked ship/ship-bay landmark, not a room interior. | GLB, 4,999 triangles, 500 KB, palette texture; page also offers FBX, BLEND, USDZ, and OBJ. | [Model page](https://grab3d.com/models/sci-fi/low-poly-spaceship), [CC0 terms](https://grab3d.com/license/). The page labels the model CC0 1.0 and links per-model provenance. | Small texture and geometry budget. Better fit than using a high-detail 585,600-triangle / 21 MB sibling model. |
| **Kenney Modular Space Kit** | 40 optimized modular sci-fi pieces, with color variants and some animation; broad but less specifically furnished as a single lived-in ship. | Separate FBX, OBJ, and GLTF files; published ZIP is 7 MB. Per-model triangle and texture counts are not stated on the source page. | [OpenGameArt listing](https://opengameart.org/content/modular-space-kit); CC0, with optional Kenney.nl credit. | A strong low-cost alternative, but the source lists a ZIP and not the individual GLTF sizes; require archive inspection and per-asset budget measurement before choosing. |
| **Quaternius Modular Sci-Fi Megakit** | 270+ modular walls, doors, floors, props, aliens, and other pieces; strongest breadth, but not a complete ship model. | FBX, OBJ, Blend, glTF; 277 models listed. Individual mobile texture/geometry budget is not stated on the page. | [Pack page](https://quaternius.com/packs/modularscifimegakit.html); page calls it CC0, while Quaternius now also publishes a separate [QAL license](https://quaternius.com/license.html). The exact terms for an acquired pack/version need to be retained with the downloaded asset. | Potentially large and visually less targeted. Do not select until the applicable pack-specific terms and actual Android subset are confirmed. |

## Selected source set

Use the Grab3D CC0 assets because the source provides a complete low-poly exterior craft plus a visually coordinated interior kit, direct GLB variants, per-model sizes, and per-model license/provenance files. The implementation subset is:

- **Exterior landmark:** Low Poly Spaceship (GLB, 4,999 triangles, 500 KB).
- **Interior:** straight corridor (GLB, 13,104 triangles, 1,003 KB); light bridge console (GLB, 12,506 triangles, 710 KB); large viewport/window (GLB, 9,244 triangles, 792 KB); airlock door (GLB, 16,526 triangles, 1.4 MB).
- **License records:** include the source license and each chosen model's `LICENSE.txt` / manifest when available. Do not treat a model's appearance on a download site alone as sufficient proof of terms.

The five source GLBs total 4,586,556 bytes. The applied Replit workspace copies use 2,843,028 bytes after downscaling embedded JPEGs to a 512-pixel maximum edge; the 32-pixel ship palette stays unchanged. The GitHub workflow fetches the same five named publisher assets and their provenance files at build time, but currently stages the original publisher GLBs rather than these optimized workspace copies; do not treat the optimized size and decoded-memory measurements as CI output measurements. The 14 interior JPEGs have a conservative decoded RGBA upper bound of about 14 MiB at that size, versus about 200 MiB at the downloaded dimensions. The full kit's 35 MB is intentionally out of budget. Do not use the high-detail 21 MB spaceship or assume the GLB page alone proves that all PBR features work on every Android GPU.

The downloaded per-model notices identify the ship as AI-assisted. The interior pieces identify their geometry and textures as procedural, with AI-assisted authoring code. The source dedicates the listed assets under CC0 1.0; retain each notice and manifest, including its provenance disclosure.

The adjacent source manifests preserve the publishers' original triangle, texture, and download-size metadata. Those fields describe the unmodified source downloads; the optimized GLBs in this project have the separately measured sizes and 512-pixel image cap listed above.

The ship-scene presets instantiate 5 models / about 59,801 triangles on Low, 7 / about 82,149 on Medium, and 8 / about 91,393 on High. Low omits the corridor and uses one viewport; Medium uses two viewports and the corridor; High uses three viewports and the corridor. The airlocks, ship model, and console remain in every preset. This is a geometry budget, not a measured frame-rate or GPU-memory benchmark.

## Staged change plan

1. **Audit and source assets (this stage):** document the engine, states, launch path, renderer, pipeline, candidate comparison, selected sources, license evidence, and size budget. Verify individual downloads and formats before wiring them into CI or the runtime.
2. **Safe ship hub:** replace generated room boxes with imported, detailed GLB interior pieces and the complete low-poly ship landmark. Introduce a distinct hub state; keep all enemy/boss creation reachable only in active mission combat.
3. **Touch-friendly interface:** restyle the existing menu, settings, pause, level-up, defeat, and victory views without removing current actions. Add mission selection and loadout/terminal views only as required by the hub navigation.
4. **Native launch screen:** add Android launch artwork/theme before LibGDX initialization, use factual initialization/failure states only, and remove the launch view only once LibGDX reports successful creation.
5. **Lighting/materials:** keep rendering compatible with GLES 2 and GLES 3; tune the existing ambient/directional lights and materials without depending on unsupported postprocessing.
6. **Interactions/audio:** connect ship terminals, doors/displays, mission entry/return, and loadout actions to real state changes; retain existing game and settings audio behavior.
7. **Android optimization:** bound GLB/texture use, avoid allocating per-frame projectile models/vectors, and dispose owned resources once.
8. **Verification/report:** run source-level, asset-reference, GLB, and non-packaging checks after each stage. Do not run `assembleDebug` or another APK-producing task. Emulator launch and splash behavior remain unverified until the user separately authorizes a build.

## Verification boundary

The asset pages and downloaded GLBs establish binary glTF 2.0 structure, file sizes, triangle counts, embedded image formats/dimensions, and included CC0/provenance statements. The pinned `gdx-gltf` 2.3.0 library contains a dedicated `GLBLoader` and `KHRMaterialsEmissiveStrength` implementation; the game dispatches `.glb` files to that loader and keeps the existing `.gltf` path for the animated player/enemies. This confirms loader/extension code is present, not in-game visual correctness on a physical Android GPU. A successful Android launch and frame-time performance also require later runtime/device checks. No APK will be produced as part of this task.

## Implementation and verification results

- **Hub:** the generated four-wall room was removed. The safe hub now uses the complete low-poly ship and imported corridor, bridge console, viewport panels, and two movable airlock hatches. The mission state remains the only state that runs hostile spawning and combat updates.
- **Navigation and interface:** menu, settings, pause, upgrades, defeat, and victory screens share the updated dark/navy/cyan mobile layout and dynamically sized touch buttons. The mission terminal enters the existing Cave Outpost run; the loadout cycles and saves all six existing weapons; the airlock changes its hatch pose and the safe-exploration boundary.
- **Android startup:** the activity has an API 23-compatible launch background and an API 31 system splash icon. A branded native overlay reports only that engine/ship setup is initializing; it is removed after the first rendered game frame. Runtime failures leave an explicit failure message and close action.
- **Lighting/audio:** primitive and PBR scene lighting was reduced to a controlled ambient/key/rim setup. Imported panels include emissive surfaces. Existing music, sound controls, UI clicks, and confirm sounds remain; airlock/loadout/terminal confirmation uses the existing UI confirm sound.
- **Mobile budgets:** five imported GLBs use 2.84 MB on disk; the interior image maps are limited to 512 px; scene geometry ranges from about 59.8k to 91.4k triangles by graphics preset. Projectile model instances and mob movement no longer allocate a new render model/vector every frame.

### Checks run

- **Asset audit:** validated all five GLB 2.0 headers/chunks and embedded images; confirmed all 14 interior JPEGs are at most 512 px; checked triangle totals, per-asset CC0 notices, manifests, and source file sizes.
- **Stage 2, hub:** compiled the game and launcher Java to Java 8 bytecode; source assertions confirmed all `Mob` creation sites remain inside the mission update path and returning to the hub clears mission actors.
- **Stage 3, menus:** compiled Java and checked that mission, loadout, airlock, settings, pause, restart, return-to-ship, and main-menu actions have matching input handling.
- **Stage 4, splash:** parsed the manifest and all four XML resources; compiled launcher/game Java and checked success/failure callbacks and the first-frame readiness callback.
- **Stages 5–7:** inspected the pinned `gdx-gltf` classes for GLB and emissive-strength loaders, compiled the lighting/material and allocation changes, and computed per-preset static triangle budgets.
- **Packaging:** no Gradle task, APK packaging, publishing, or emulator install was run.

### Still unverified

- Android rendering of the selected assets, airlock animation, splash transition, and screen layout on an emulator or physical phone.
- Android resource linking against the project's full Android SDK toolchain; only XML well-formedness and Java source compilation were checked here.
- Device frame rate, true GPU memory consumption, touch feel, audio playback, and graphics-preset behavior under real GLES 2/3 drivers.
- Existing downloaded astronaut/enemy/audio assets are provided by the repository's Android CI workflow. Their integration with these changes was not launched in this checkout.

The emulator/splash check remains deferred until the user separately authorizes an APK build. No runtime success, physical-device performance, or Android screenshot is claimed.