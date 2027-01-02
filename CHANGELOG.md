## 0.2.0 — Bounds-aware tracking and dual editions

Tested with Minecraft 1.21.1, NeoForge 21.1.269, Sable 2.0.7 and Sodium.

- Track large ships by distance to their world bounding box instead of only center of mass, preventing detach while standing near the bow or stern of long ships.
- Add 64-block unload hysteresis (`-DshipRenderer.trackingHysteresis`) to prevent detach/full-resync thrashing at the tracking range boundary.
- Ship two JARs per release at the same version:
  - `sable-large-ship-render-optimizer-0.2.0+mc1.21.1-neoforge.jar` — common (client + server: render streaming + bounds-aware tracking).
  - `sable-large-ship-render-optimizer-0.2.0+mc1.21.1-neoforge-client.jar` — client-only (render streaming only, for connecting to stock Sable servers).

## 0.1.0 — Initial beta

Client-side addon for Minecraft 1.21.1. Tested with NeoForge 21.1.269, Sable 2.0.7 and Sodium.

- Defer renderer initialization until synchronization finishes.
- Allocate render resources for occupied sections on large ships.
- Prioritize nearby geometry and spread mesh submissions and uploads across frames.
- Prepare section ordering on background workers.

Install the JAR in the client’s `mods` folder. Keep it off dedicated servers.
Small ships and other rendering paths retain their original behavior. Distant geometry may appear progressively.

[Hyperion measurements and limitations](https://github.com/i218/Sable-Large-Ship-Render-Optimizer/blob/v0.1.0/publish/description.md#hyperion-benchmark)
