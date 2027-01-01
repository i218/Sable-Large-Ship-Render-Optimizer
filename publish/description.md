# Sable Large Ship Render Optimizer

A client-side mod that reduces freezes when Minecraft starts rendering a large Sable ship. It prioritizes the sections closest to your camera so you can explore the bridge while the rest of the hull loads in the background.

We built it for **MIE Hyperion Vector**, a 2,032-block-long ship with nearly 6.9 million blocks in a single Sable body. In our two test runs, the client's initial ship processing time dropped from **79.681 seconds to 1.305 seconds**.

## Why large ships can freeze the client

Hyperion fits inside a grid of 58 × 25 × 128 render sections. Only 17,156 of those 185,600 positions contain blocks. That leaves **about 91% of the grid empty**.

Allocating render resources across that entire box costs time and memory. Sable 2.0.7 can also initialize render data twice, once when tracking begins and again when synchronization finishes.

## How it works

- **Deferred initialization** waits for Sable to finish synchronizing the ship before allocating section buffers.
- **Sparse storage** allocates render resources for occupied sections. Adding or removing blocks can create or retire those resources as needed.
- **Camera priority** puts nearby sections first and updates the queue as you move. Block edits and older jobs still get a turn.
- **Background preparation** uses up to two workers to sort section coordinates. Sable builds meshes asynchronously, while world access and OpenGL uploads stay on the client thread.
- **Work limits** spread mesh submissions and uploads across rendering passes to keep the client responsive.

The ship stays in one piece. The mod leaves physics, networking, world saves and server behavior unchanged.

## Hyperion benchmark

The pilot estimated that the full ship took **about 10 minutes** to appear before installation. With the optimizer enabled, the pilot noticed **no wait for the ship to appear fully rendered**. This was a visual observation. We did not record the exact time the last section appeared.

| Metric | Before | With 0.1.0 |
| --- | ---: | ---: |
| Client processing from `StartTracking` through `Finalize` | 79.681 s | 1.305 s |
| Total garbage collection pauses in the first 5 minutes | 45.180 s | 4.732 s |
| Longest garbage collection pause in the first 5 minutes | 25.826 s | 0.244 s |
| Peak private bytes, seconds 47–300 | 25.385 GiB | 17.857 GiB |
| Peak working set, seconds 47–300 | 12.113 GiB | 16.228 GiB |
| Integrated server ship load | 9.838 s | 11.470 s |
| Server sync preparation and dispatch | 126 ms | 127 ms |

The initial client processing step took **98.4% less time**. That timer stops when `Finalize` returns. Mesh work continues afterward. In the optimized run, indexing took 11 ms and the first mesh job was submitted 1.408 seconds after the queue started.

Memory results were mixed. The process committed less private memory at peak, but its peak resident memory increased. Rendered sections stay in memory as you move away.

### Test conditions

- **Ship** — MIE Hyperion Vector, 2,032 blocks long, 2,776 chunks. The optimized build contained 6,871,781 blocks.
- **Client** — Minecraft 1.21.1, NeoForge 21.1.269, Sable 2.0.7, Sodium.
- **Runtime** — Java 21, G1 GC, 12 GiB maximum Java heap, 6 logical processors available to the JVM.
- **World** — Singleplayer with an integrated server. Render and simulation distances were both 6 chunks.

These were two individual runs. The second used a revised bridge and glazing, and system load and world entry conditions differed. The results describe this ship and setup. We did not measure FPS or time to first frame.

## Installation and compatibility

1. Install Sable and Sodium on a compatible NeoForge client.
2. Place the optimizer JAR in your client's `mods` folder.
3. Restart Minecraft and load a world with a large Sable ship.

**Client only.** Leave the optimizer off dedicated servers. No world conversion is required.

Version 0.1.0 activates for ships whose bounding grid contains at least **4,096 section positions** at initialization and uses Sable's `SODIUM_REACHAROUND` dispatcher. Smaller ships and other rendering paths keep their usual behavior.

## Troubleshooting

Look for `[LargeShipRenderer]` in the client log to check whether the optimizer activated. Distant sections may appear progressively while the queue runs.

To compare against the original renderer, add `-DshipRenderer.disable=true` to your JVM arguments and restart the client. Remove the argument to enable the optimizer again.

If you report a rendering issue, please include your Minecraft, NeoForge, Sable and Sodium versions, approximate ship dimensions, relevant log entries and a screenshot of any missing or incorrect geometry.

## AI Disclosure

AI assistance was used to write code for this mod.

## License

Copyright (c) 2027, Sable Large Ship Render Optimizer contributors — [https://github.com/i218/Sable-Large-Ship-Render-Optimizer](https://github.com/i218/Sable-Large-Ship-Render-Optimizer)

All rights reserved.

Licensed under the [BSD 3-Clause License](https://github.com/i218/Sable-Large-Ship-Render-Optimizer/blob/main/LICENSE).
