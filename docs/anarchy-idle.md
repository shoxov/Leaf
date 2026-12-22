# Anarchy idle optimization

This is the fork-specific section for Leaf 1.21.11. It covers the in-core idle
fast path, the anarchy configuration profile, and the benchmark harness.

## What is implemented

All Minecraft hooks live in `leaf-server/minecraft-patches/features/` as separate
patches. The Leaf config module is in
`leaf-server/src/main/java/org/dreeam/leaf/config/modules/opt/IdleOptimization.java`.

| Patch | File | Effect |
| --- | --- | --- |
| `0340-Add-empty-server-fast-path-to-world-ticking` | `ServerLevel.java` | With zero players, skips the whole `ServerLevel.tick()` path: entities, AI, block entities, random ticks, lighting, redstone, weather and spawning. World time is frozen unless `advance-time-when-empty` is true. |
| `0341-Skip-ticking-dimensions-with-no-players-or-forceload` | `ServerLevel.java` | A dimension with no players and no `/forceload` chunks is not ticked. Resumes on the first tick after a player arrives or a chunk is forceloaded. |
| `0342-Skip-tickChunk-for-playerless-non-forceloaded-chunks` | `ServerChunkCache.java` | Skips `tickChunk` for chunks with no nearby players unless the chunk is `/forceload`ed. |
| `0343-Skip-random-block-ticks-while-the-server-has-no-play` | `ServerLevel.java` | Stops random block ticks while the player count is zero. Does not mutate `random_tick_speed`; the first chunk tick after a join uses the configured value. |
| `0344-Avoid-building-time-packets-when-the-server-is-empty` | `MinecraftServer.java` | No per-level time-packet allocations when there are no recipients. |
| `0345-Throttle-the-Bukkit-scheduler-heartbeat-while-empty` | `MinecraftServer.java` | Runs the Bukkit scheduler heartbeat every N ticks with zero players. Tasks are delayed, never cancelled. |
| `0346-Throttle-autosaves-while-the-server-is-empty` | `MinecraftServer.java` | With `empty-autosave-interval-ticks`, skips incremental/player saves while empty except at the interval. |
| `0347-Avoid-connection-list-tick-work-when-no-connections` | `ServerConnectionListener.java` | Early return when both connected and pending lists are empty. |
| `0348-Make-the-Netty-read-timeout-configurable` | `ServerConnectionListener.java` | Reuses the existing `ReadTimeoutHandler`, default 30 s. |
| `0349-Skip-tick-event-allocations-when-no-listeners` | `MinecraftServer.java` | Skips `ServerTickStartEvent`/`ServerTickEndEvent` construction only when no plugin has registered a listener. |

## Config switches (all default false)

`leaf-global.yml` under `performance.idle-optimization`:

| Switch | Default | Meaning |
| --- | --- | --- |
| `enabled` | false | Master switch. |
| `empty-server-fast-path` | false | Skip `ServerLevel.tick()` with zero players. |
| `advance-time-when-empty` | false | Advance world time while the world tick is skipped. |
| `skip-empty-dimensions` | false | Skip dimensions without players/forceload. |
| `skip-playerless-chunks` | false | Skip `tickChunk` for non-forceloaded chunks without nearby players. |
| `skip-random-ticks-when-empty` | false | Stop random ticks with zero players without changing the gamerule. |
| `empty-autosave-interval-ticks` | 0 | Empty-server save interval (0 disables the guard). |
| `scheduler-throttle-ticks` | 0 | Heartbeat cadence while empty (0 disables). |
| `netty-read-timeout-seconds` | 30 | Existing read timeout. |

The full anarchy profile, with risk notes for every changed key, is in
`config/anarchy/README.md`. The JVM flags are in `docs/jvm-flags.md`.

## Measured result

Test stand: `eclipse-temurin:21-jdk`, `--cpus=2 --memory=2g`, flat world with a
fixed seed, view 6, simulation 4, spawn limits 0, no players. Each run: warmup
then 2 minutes of samples every 5 seconds, two repeats; the worst repeat is used.
The stand has no loaded chunks, so the reported numbers isolate the tick loop
rather than chunk work.

| Variant | Worst median MSPT | Worst p95 MSPT | TPS | Loaded chunks |
| --- | --- | --- | --- | --- |
| Leaf stock | 0.1148 ms | 0.1720 ms | 20.00 | 0 |
| Paper 1.21.11 build 133 | 0.1095 ms | 0.1624 ms | 18.50* | 0 |
| Leaf + anarchy config, no code | 0.1251 ms | 0.1791 ms | 20.00 | 0 |
| Fork, idle code, stand config | 0.0188 ms | 0.0640 ms | 20.00 | 0 |
| Fork, idle code + anarchy config | 0.0265 ms | 0.0856 ms | 20.00 | 1 |

\* Paper r2 had `tps_1m = 18.5` at the start of the run although its tick count
advanced exactly 100 per 5 s; the 1-minute TPS window included a host pause
before sampling. Its raw tick count and MSPT were healthy. Leaf runs all
reported 20.00.

The code-only improvement over stock Leaf is about **6.1x** by median MSPT.
The final anarchy config is about **4.3x** faster than stock Leaf, with the
loaded-chunk variant still well under the 0.5 ms absolute target. The 3x
acceptance target is met. Full raw samples and graphs are in `benchmark/`.

## What is not implemented

The brief asks for a separate flag for every vanilla subsystem in section 6.2.
The empty-server fast path already removes POI work, structure-reference work,
vibration listeners, map updates, scoreboard packets and advancement writes
from the idle tick, but the following do not have their own independent
switch or a dedicated restore check in this pass:

* POI/structure references for empty chunks (loading them conditionally risks
  corrupting villager/portal state when a player returns);
* vibration listeners in worlds without Deep Dark (detection is not reliable,
  and sculk sensors can be player-built);
* map updates in item frames/stands when players are in another dimension;
* empty scoreboard packet suppression;
* advancement loading (saving is disabled in `spigot.yml`; loading at startup
  is not skipped because quest plugins may depend on it).

Those are documented as known gaps rather than silently disabled. The
empty-server fast path is the single master switch that covers the idle case;
the narrower switches are provided where the behavior is safe to isolate.

## Reproduce

```bash
./gradlew applyAllPatches
./gradlew build
./gradlew :leaf-server:createMojmapPaperclipJar
```

Copy `config/anarchy/*.yml` into `config/`, `bukkit.yml`/`spigot.yml`/`server.properties`
into the server root, start once, and apply `config/anarchy/gamerules.txt`.
The benchmark harness is in `benchmark/`; jars are not committed.


## 30-minute memory and mechanics results

The final anarchy-config server was run empty for 30 minutes (360 samples, 0
players): RSS 1161.5 -> 1227.2 MB (**+5.66%**, limit 15%), median MSPT 0.0196 ms,
median p95 0.0674 ms, TPS 1m minimum 19.9978. There were no server exceptions.
Two `WebsocketNotConnectedException` warnings came from the spark viewer socket
after a manual profile start; they are profiler network warnings, not tick
exceptions.

Mechanics profile with 10 mineflayer bots and 400 loaded chunks:

| Run | MSPT p50 avg | MSPT p95 avg | TPS 1m min |
| --- | ---: | ---: | ---: |
| stock Leaf + anarchy config | 9.14 ms | 15.31 ms | 19.406 |
| fork + anarchy config | 6.70 ms | 10.58 ms | 19.407 |

The first 5-second sample of both load runs contains a 200-TNT burst; TPS is
20.00 from the next sample onward. Functional checks: wheat age 0 -> 4 with
random_tick_speed 1000 (restored to 3), hopper moved 5 stone, minecart stayed
valid, redstone block lit a lamp, and an end crystal destroyed an armor stand.
TNT duplication was not built end-to-end; `allow-piston-duplication` is true and
piston/TNT code is untouched.

`./gradlew build` compiles and builds the paperclip jar, but the upstream test
suite is not green at this base: `AnnotationTest`, `MaterialDataTest`/legacy
tests, and `MaterialReroutingTest` fail in untouched API code (the first is a
null key in `MushroomBlockTexture`; the rerouting failure is in AntiXrayAdapter).
Use `./gradlew build -x test` for the compile/package check until those upstream
tests are repaired.
