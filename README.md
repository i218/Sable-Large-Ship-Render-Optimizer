# Sable Large Ship Render Optimizer

An experimental optimization mod for large Sable ships (Minecraft 1.21.1, NeoForge 21.1.269, Sable 2.0.7, Sodium). It ships in two editions per release at the same version:
- **Common (`sable-large-ship-render-optimizer-<version>.jar`)** — client + server: progressive sparse Sodium rendering on the client plus world-bounds tracking with unload hysteresis on the server (required on dedicated servers for multiplayer, and recommended for singleplayer).
- **Client-only (`sable-large-ship-render-optimizer-<version>-client.jar`)** — client rendering path only, for connecting to stock Sable servers without server-side changes.

**Status — experimental 0.2.0.** Tested in singleplayer on MIE Hyperion Vector. See the [benchmark and test conditions](publish/description.md#hyperion-benchmark).

## Why this exists

A 2,032-block test ship spans a grid of 58 × 25 × 128 sections. Only 17,156 of its 185,600 positions contain blocks. Eagerly allocating render resources across the bounding box includes 168,444 empty positions. Sable 2.0.7 can also initialize render data both when tracking starts and when synchronization finishes.

The mod keeps the ship as one physical body. It changes the client rendering path only. The server, world format, physics and network protocol stay unchanged.

## How it works

1. **Deferred initialization.** Before Sable finalizes a large body, the renderer keeps its bounds and skips section buffer allocation.
2. **Sparse storage.** The grid indexes nonempty sections. Editing a section can create or retire its render resources. Existing buffers survive compatible changes to the bounds.
3. **Progressive rendering.** The scheduler prioritizes distance in the body's local coordinate system. It reorders pending work after the camera moves 48 blocks and reserves turns for edits and older work.
4. **Asynchronous preparation.** Up to two background workers sort immutable coordinate snapshots. Sable's dispatcher builds meshes asynchronously. World access and OpenGL uploads stay on the client thread.
5. **World-bounds tracking with hysteresis (common edition).** Sable tracks sub-levels by distance from a player to the body's center of mass (`sub_level_tracking_range`, default 320 blocks) with no hysteresis, which can detach a long ship while a player walks near its bow or stern. The common edition measures distance to the world `boundingBox()` and adds 64-block unload hysteresis so large ships stay attached without detach/resync thrashing.

The optimization applies to bodies with at least 4,096 grid positions at initialization, using Sable's `SODIUM_REACHAROUND` dispatcher. Small bodies and other dispatchers keep their standard rendering path. The first indexing pass still scans loaded sections. Distant sections remain resident once rendered.

## Automated builds

GitHub Actions runs the build and synthetic tests on branch pushes and pull requests.
Download the optimizer artifact for the JAR and SHA-256 checksum.
A matching version tag such as `v0.1.0` creates a draft GitHub release for review.
The build uses Java 21, Gradle 8.14.3, Python 3.12 and a checksum-verified Sable JAR.
See [the workflow](.github/workflows/build.yml) for the clean build steps.

## Build offline

| Requirement | Target |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.269 |
| Sable | 2.0.7, exact artifact verified by SHA-256 |
| Sodium | 0.8.15 in the reference client |
| Toolchain | Windows, JDK 21, Python 3.11+ |

Use a local Minecraft installation with the matching NeoForge client libraries and Sable JAR. The builder reads the existing `libraries` and `mods` directories. It does not download dependencies, install mods or launch Minecraft.

From the repository root in PowerShell, set the paths for your machine and run the build.

```powershell
$env:MINECRAFT_HOME = 'D:\Games\Minecraft'
$env:JAVA_HOME = 'D:\Tools\jdk-21'
python build.py
```

The outputs are `sable-large-ship-render-optimizer-0.2.0.jar` (common: client + server) and `sable-large-ship-render-optimizer-0.2.0-client.jar` (client-only) in the repository root. To keep workstation-specific values out of Git, you can put `minecraft`, `java_home` and optional `probe` paths in an ignored `build.local.json`. Environment variables take precedence.

### Tests

The default build checks the mixin targets against the installed bytecode, replays a synthetic workload with stationary and moving cameras, and exercises resource allocation, edits, retirement and teardown using renderer doubles. The test classes are excluded from the JAR.

To replay the reference ship fixture, set `SHIP_RENDERER_PROBE` to the directory containing `before` with a single saved Sable body and rebuild. This regression test expects the 2,776-chunk reference snapshot, 17,156 occupied sections and 517 section centers within 96 blocks of the reference entry point. The save is private and is not distributed here.

## Runtime controls

Set JVM properties with `-Dname=value`. The budgets are soft limits per dispatcher pass. A single GL call may overrun its budget.

| Property | Default | Meaning |
| --- | ---: | --- |
| `shipRenderer.issueUs` | 1150 | Microseconds for section creation and mesh submission |
| `shipRenderer.uploadUs` | 750 | Microseconds for queued uploads, capped at 64 operations |
| `shipRenderer.batch` | 48 | Maximum section jobs per pass |
| `shipRenderer.backlog` | 48 | Pause submissions when queued builds and uploads reach this count |
| `shipRenderer.disable` | false | Keep the original grid and tracking implementations |
| `shipRenderer.tracking.disable` | false | Disable only bounds-aware tracking (common edition) |
| `shipRenderer.trackingHysteresis` | 64.0 | Extra blocks beyond `sub_level_tracking_range` before stopping tracking (common edition) |

## First in-game validation

Use a disposable copy of a world with one client running. Check the log for `[LargeShipRenderer]` events. The `submitted` event means jobs have been handed off. It does not prove that every mesh has reached the screen.

Check first visible geometry, camera movement, block edits across section boundaries, translucent surfaces, lighting, resource reloads and world exit. Compare private bytes, working set, available system commit and frame times against a baseline with identical settings. To roll back, remove the add-on JAR from the closed test client.

## AI Disclosure

AI assistance was used to write code for this mod.

## License

Copyright (c) 2027, Sable Large Ship Render Optimizer contributors — [https://github.com/i218/Sable-Large-Ship-Render-Optimizer](https://github.com/i218/Sable-Large-Ship-Render-Optimizer)

All rights reserved.

Licensed under the [BSD 3-Clause License](https://github.com/i218/Sable-Large-Ship-Render-Optimizer/blob/main/LICENSE).

Third-party mods, models, saved worlds and binaries are excluded.
