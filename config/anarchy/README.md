# Anarchy profile (Leaf 1.21.11)

This directory contains a complete, production-oriented configuration set for an
anarchy server. File placement:

| File | Destination |
| --- | --- |
| `paper-global.yml`, `paper-world-defaults.yml`, `leaf-global.yml`, `gale-global.yml` | `config/` |
| `bukkit.yml`, `spigot.yml`, `server.properties` | server root |
| `gamerules.txt` | not copied; run the commands as console/RCON per world |

Stop the server first. Remove or align `world*/paper-world.yml` and
`world*/gale-world.yml` if they already exist: per-world files override the
defaults in this profile. Then start once and apply `gamerules.txt`.

> The delivered YAML files preserve the upstream defaults and comments; only the
> keys listed below were changed. A full upstream copy is intentional so that a
> server administrator can diff it against a fresh Leaf installation.

## Warning: gameplay changes that must be announced

* World time and weather are frozen (`advance_time`, `advance_weather`).
* Fire spread is disabled (`fire_spread_radius_around_player: 0`; the 1.21.11
  replacement for `doFireTick=false`).
* Wandering traders and phantoms do not spawn; raids do not start; vines and
  patrols are disabled.
* Empty-server mode freezes dimensions/chunks/random ticks and delays scheduler
  tasks while there are zero real players. The world resumes on the first tick
  after a join/teleport.
* `stats.disable-saving` and `advancements.disable-saving` are enabled. If a
  quest plugin uses advancement progress, set `advancements.disable-saving` back
  to `false` before deployment.
* `unsupported-settings.allow-piston-duplication` enables every piston
  duplication exploit (including TNT duping). This is required by the anarchy
  brief, not only by TNT machines.

## Changed keys and risks

The `restore` column describes what happens when a player enters or returns to
the affected area. Entries marked "manual" require an explicit config edit.

### paper-global.yml

| Key | Value | Why | What it can break | Restore on join |
| --- | --- | --- | --- | --- |
| `misc.max-joins-per-tick` | 4 | Stops join storms from consuming a whole tick. | A large reconnect wave queues; players may wait an extra tick. | no change |
| `misc.region-file-cache-size` | 512 | Keeps many active regions open. | More heap use; default 256. | no change |
| `unsupported-settings.allow-piston-duplication` | true | TNT duping (the 1.21.11 setting behind the requested `tnt-duplication`). | Also enables other piston dupes; griefing surface grows. | manual |

### paper-world-defaults.yml

| Key | Value | Why | What it can break | Restore on join |
| --- | --- | --- | --- | --- |
| `chunks.auto-save-interval` | 6000 | Explicit 5-minute interval, matching the brief. | More disk I/O than a 10-minute interval; empty-server saves are separately capped at 12000 ticks. | no change |
| `chunks.max-auto-save-chunks-per-tick` | 24 | Bounds save spikes. | None expected. | no change |
| `chunks.prevent-moving-into-unloaded-chunks` | true | Stops entities/players falling into unloaded terrain. | Can block movement at chunk borders/edge farms. | no change |
| `collisions.max-entity-collisions` | 2 | Less collision search with large farms. | Minor cramming/pushing differences in dense entity piles. | near players automatically |
| `collisions.allow-player-cramming-damage` | true | Preserve vanilla cramming damage. | None intended. | no change |
| `collisions.fix-climbing-bypassing-cramming-rule` | true | Preserve vanilla fix. | None intended. | no change |
| `entities.spawning.per-player-mob-spawns` | true | Per-player caps for anarchy and async spawning. | Mob farms behave per-player; distant players have independent caps. | near players automatically |
| `entities.spawning.spawn-limits.monster` | 50 | Requested cap. | Fewer hostiles than paper defaults. | near players automatically |
| `entities.spawning.spawn-limits.creature` | 8 | Requested cap. | Fewer passive animals. | near players automatically |
| `entities.spawning.spawn-limits.water_creature` | 4 | Requested cap. | Fewer water animals. | near players automatically |
| `entities.spawning.spawn-limits.ambient` | 2 | Requested cap. | Fewer bats/ambient. Section 6.1 asks 0; see the note below. | near players automatically |
| `environment.optimize-explosions` | false | Left off until the 200-TNT entity-damage test is run. | No change. | n/a |
| `environment.disable-thunder` | false | Do not remove anarchy lightning. | No change. | n/a |
| `misc.redstone-implementation` | ALTERNATE_CURRENT | Requested fast redstone. The old `use-faster-eigencraft-redstone` flag does not exist. | Update order differs from VANILLA; pistons/observers are therefore an intentional gameplay risk. | no change |
| `hopper.cooldown-when-full` | true | Equivalent of the requested `hopper.disable-when-full`. | Full hoppers skip work; vanilla still moves items when space exists. | automatic when space exists |

### spigot.yml

| Key | Value | Why | What it can break | Restore on join |
| --- | --- | --- | --- | --- |
| `world-settings.default.view-distance` | 7 | Requested view; less client chunk work. | Shorter view. | no change |
| `world-settings.default.simulation-distance` | 5 | Requested simulation distance. | Entities/farms beyond 5 chunks pause. | when player comes within range |
| `merge-radius.item` | 4.0 | Requested merge radius. | Items stack differently from vanilla (0.5). | no change |
| `merge-radius.exp` | 8.0 | Requested merge radius. | XP orbs grouping differs from vanilla. | no change |
| `item-despawn-rate` | 6000 | Keep vanilla 5-minute despawn. | Do not lower without warning. | no change |
| `entity-activation-range.monsters` | 24 | Requested. | Distant hostiles idle. | when player comes within range |
| `entity-activation-range.animals` | 12 | Requested. | Distant animal farms slow. | when player comes within range |
| `entity-activation-range.water` | 6 | Requested. | Distant water mobs idle. | when player comes within range |
| `entity-activation-range.villagers` | 12 | Requested. | Distant trading halls need /forceload. | when player comes within range |
| `entity-activation-range.flying-monsters` | 16 | Requested flying range. | Distant ghasts/phantoms idle. | when player comes within range |
| `entity-activation-range.misc` | 6 | Requested. | Distant misc entities idle. | when player comes within range |
| `entity-activation-range.tick-inactive-villagers` | false | Requested. | Inactive villagers stop ticking; iron farms/trading need a player or ticket. | when player comes within range |
| `ticks-per.hopper-transfer` | 8 | Requested hopper cooldown ceiling. | None intended (vanilla is 8). | no change |
| `stats.disable-saving` | true | Stats are unused; avoids writes. | `/stats` and plugins relying on persisted statistics lose history. | manual |
| `advancements.disable-saving` | true | Avoid advancement persistence. | Quest plugins relying on saved advancements break; set false if quests exist. | manual |

### bukkit.yml

| Key | Value | Why | What it can break | Restore on join |
| --- | --- | --- | --- | --- |
| `spawn-limits.monsters` | 50 | Requested. | Fewer hostiles. | near players automatically |
| `spawn-limits.animals` | 8 | Requested. | Fewer passive mobs. | near players automatically |
| `spawn-limits.water-animals` | 4 | Requested. | Fewer water mobs. | near players automatically |
| `spawn-limits.ambient` | 2 | Requested. | Fewer ambient mobs. Section 6.1 asks 0; see below. | near players automatically |

### leaf-global.yml

| Key | Value | Why | What it can break | Restore on join |
| --- | --- | --- | --- | --- |
| `async.async-chunk-send.enabled` | true | Async chunk packet preparation (the `async-chunks: true` intent; the literal key does not exist). | Off-thread packet preparation; rare ordering differences. | n/a |
| `async.async-playerdata-save.enabled` | true | Avoid main-thread player saves. | Concurrent player-data writes; players may see a short save delay. | n/a |
| `performance.idle-optimization.enabled` | true | Master switch; stock Leaf default is false. | None while false. | n/a |
| `performance.idle-optimization.empty-server-fast-path` | true | Skip `ServerLevel.tick()` at zero players (entities, AI, block entities, lighting, redstone, weather, spawn, random ticks). | Farms and redstone in loaded chunks pause while the server is empty. World time freezes. | first tick after join |
| `performance.idle-optimization.advance-time-when-empty` | false | Time stays frozen while empty. | If true, time advances but other work is still skipped. | n/a |
| `performance.idle-optimization.skip-empty-dimensions` | true | Skip dimensions with no players and no `/forceload` chunks. | End/Nether farms without players or tickets pause. | first tick after a player enters or a chunk is forceloaded |
| `performance.idle-optimization.skip-playerless-chunks` | true | Skip `tickChunk` without nearby players unless the chunk is `/forceload`ed. | Plugin-ticketed farms without players need `/forceload`. | when a player comes within range |
| `performance.idle-optimization.skip-random-ticks-when-empty` | true | No random ticks while zero players. | Crops/copper/ice pause while empty; the gamerule is not mutated so no catch-up burst. | first tick after join |
| `performance.idle-optimization.empty-autosave-interval-ticks` | 12000 | At most one empty-server save per 10 minutes. | Up to 10 minutes of empty-server chunk changes can be lost on a crash. | normal saves resume with a player |
| `performance.idle-optimization.scheduler-throttle-ticks` | 20 | Bukkit scheduler heartbeat once per second while empty. | Plugin tasks can be delayed by up to 19 ticks; they are never cancelled. | normal every-tick heartbeat with a player |
| `performance.idle-optimization.netty-read-timeout-seconds` | 30 | Configurable existing `ReadTimeoutHandler`; 30 is upstream. | Lower values disconnect silent clients sooner. | n/a |

### server.properties (production)

| Key | Value | Why | What it can break |
| --- | --- | --- | --- |
| `view-distance` | 7 | Requested. | Shorter view. |
| `simulation-distance` | 5 | Requested. | Distant farms pause. |
| `max-tick-time` | 120000 | Requested watchdog threshold. | A genuinely hung tick gets longer before a watchdog response. |
| `sync-chunk-writes` | false | Asynchronous region writes, as requested. | A crash can lose the last write window. |
| `network-compression-threshold` | 256 | Requested, and sane for Crystal PvP latency. | Do not raise much. |
| `pause-when-empty-seconds` | -1 | Use the in-core fast path instead of Paper's coarse pause, so task queues and RCON remain alive. | None. |
| `online-mode` | true | Production default. | Offline-mode servers must change this intentionally. |
| `enable-rcon` | false | No insecure remote console by default. | Change only behind a firewall with a strong password. |

## Keys from the brief that do not exist in Leaf/Paper 1.21.11

| Brief key | Reality in 1.21.11 | What was done |
| --- | --- | --- |
| `keep-spawn-loaded: false` | Removed in 1.21.9 together with the spawn-chunk concept (`spawnChunkRadius` is removed by the data converter). | Equivalent false is inherent; no spawn chunks are kept. There is nothing to enable. |
| `mobs-per-chunk` | No such key in Paper/Spigot/Leaf. | Did not lower any per-chunk density; caps are set via spawn-limits. |
| `async-chunks: true` | No literal Paper key; Moonrise is the chunk system. | Enabled Leaf `async-chunk-send` and Paper's async loading defaults remain. |
| `network.max-packet-size` | Not present. | Did not tighten packet limits; avoids breaking Crystal PvP. |
| `tnt-duplication: true` | No literal key. | `unsupported-settings.allow-piston-duplication: true`. |
| `use-faster-eigencraft-redstone: true` | Removed; replaced by `redstone-implementation` enum. | `ALTERNATE_CURRENT`; EIGENCRAFT is still selectable manually. |
| `hopper.disable-when-full: true` | Renamed. | `hopper.cooldown-when-full: true`. |
| `disableRaids: true` | Paper option no longer exists. | Gamerule `raids false` in `gamerules.txt`. |
| `randomTickSpeed: 0` only when empty | A gamerule is static and cannot be conditional. | Code switches random ticks off only when `playerCount == 0`; gamerule remains 3 with players. |
| `max-join-per-tick` | Actual key is `max-joins-per-tick`. | Set 4 in `paper-global.yml`. |
| `disable-thunder` | Exists. | Kept false, as required without an explicit warning. |
| Despawn ranges below 32 | Exists. | Untouched (defaults). |

## Gamerule mapping (1.21.11 names)

| Brief | 1.21.11 command |
| --- | --- |
| `doDaylightCycle false` | `gamerule advance_time false` |
| `doWeatherCycle false` | `gamerule advance_weather false` |
| `doFireTick false` | `gamerule fire_spread_radius_around_player 0` |
| `doPatrolSpawning false` | `gamerule spawn_patrols false` |
| `doTraderSpawning false` | `gamerule spawn_wandering_traders false` |
| `doInsomnia false` | `gamerule spawn_phantoms false` |
| `doVinesSpread false` | `gamerule spread_vines false` |
| `announceAdvancements false` | `gamerule show_advancement_messages false` |
| `spectatorsGenerateChunks false` | `gamerule spectators_generate_chunks false` |
| `disableRaids: true` | `gamerule raids false` |

`gamerules.txt` also sets `random_tick_speed 3` explicitly. Do not change it to 0
permanently: farms depend on random ticks while players are online.

## Conflicts in the brief and the chosen resolution

1. Section 5 requires ambient 2 and water-animals 4, while 6.1 asks for zero
   ambient/water spawn limits. This profile follows the mandatory section 5
   values. For a strict no-ambient/no-water profile set `ambient: 0`,
   `water-animals: 0`, and the corresponding Paper `ambient`/`water_creature`
   limits to 0; this is a gameplay change and must be announced.
2. `keep-spawn-loaded` and `mobs-per-chunk` cannot be set because the options no
   longer exist; see the table above.
3. The brief names both `use-faster-eigencraft-redstone` and
   `redstone-implementation: ALTERNATE_CURRENT`. Only the enum exists today;
   EIGENCRAFT cannot be enabled as a boolean.
4. `optimize-explosions` is deliberately left false until the TNT entity-damage
   test has been run; enabling it unchecked would violate the brief's own
   condition.

## Performance-only gamerules

| Gamerule | Value | Why | Risk / restore |
| --- | --- | --- | --- |
| `locator_bar` | false | The 50-bot JFR profile attributed ~32% inclusive server-thread time to `ServerWaypointManager` while the locator bar was enabled. | Locator bar UI disappears. Restore with `gamerule locator_bar true`; no world data loss. |

## Tick-loop performance switches

These are enabled by default in this profile. They were measured together;
the full data is in `../REPORT-PERF.md`.

| Setting | Effect | Validation / risk |
| --- | --- | --- |
| `async.async-entity-tracker.enabled: true` | Moves entity-tracker work off the main thread. This was the largest win in the 50-bot test: ~6.86 ms to ~1.55 ms median MSPT. | Experimental Leaf feature. 50 bots stayed online and an observer saw 51 players. Test plugin metadata and anti-cheat tracking before production. |
| `performance.optimize-random-tick: true` | Uses Leaf's `RandomTickSystem` instead of visiting every ticking chunk. | Experimental. Crop test reached `age=7` with `random_tick_speed=1000`. Random tick order may differ; compare farm rates. |
| `performance.cache-biome.enabled: true` + `mob-spawning`/`advancements: true` | Caches biome lookups for spawning and advancement predicates. | Small measured gain. Cached biome results rely on Leaf's invalidation; verify after biome-changing plugins. |
| `gamerule locator_bar false` | Removes `ServerWaypointManager` work on every player movement. | The 50-bot JFR profile showed ~32% server-thread inclusive time in waypoints. UI feature is lost; restore with `gamerule locator_bar true`. |

`performance.optimize-mob-spawning` was tested with natural spawning enabled
and regressed on the 50-bot stand (2,98 ms vs 2,65 ms p50), so it stays false.

Code-side no-op removals (no config switch):

- paper/minecraft patch `0357` skips spawn-chunk collection entirely when the
  configured spawn categories are empty (for example with `spawn_mobs false`).
- `0358` computes only the 5-second TPS window for the per-tick lagging check;
  the public four-window TPS API is unchanged.

## Recovery checks after a player joins

Run these after every deployment and after each change to the idle switches:

1. Join and run `/tps`; the world must resume within one tick.
2. Check `/gamerule random_tick_speed` is 3 and that a crop/copper test block
   changes on its normal cadence.
3. Check `/forceload list` and confirm forceloaded chunks still tick while the
   rest of the dimension is idle.
4. Put a hopper line and a redstone clock in a loaded chunk, leave, return, and
   verify the clock stayed running while the player was present.
5. Check that a scheduled plugin task still fires after an empty period; it may
   be delayed by at most `scheduler-throttle-ticks` ticks.
6. Check the server log for `IdleOptimization`, `Exception` and `WARN` after the
   first join. There must be no unhandled exception.


## Movement packet hot path (experimental)

`leaf-global.yml` has `performance.movement-optimization`. Every switch defaults
to **false** in code. This profile enables the safe subset
(`entity-lookup-section-only`, `waypoint-manager-early-exit`,
`cache-collision-per-tick`, `skip-unchanged-fall-damage`,
`skip-player-move-event-without-listeners`, `preallocate-tick-data`).
Coalescing, empty pollTask and the two unimplemented reserved flags stay off.

| Switch | Effect | Risk / restore |
| --- | --- | --- |
| `entity-lookup-section-only` | Skip `EntityLookup.onMove` bookkeeping while the entity stays in the same section. | Section changes still update; no save data change. |
| `waypoint-manager-early-exit` | Return from `updateWaypoint` when the manager tracks no waypoints. | With `locator_bar false` this path is skipped entirely; if the locator bar is re-enabled, this is only a safe empty-set check. |
| `cache-collision-per-tick` | Reuse `hasNewCollision` within one tick if the new box moved less than `1e-7`. | A block/entity change inside the same tick may be missed; anti-cheat test required. |
| `skip-unchanged-fall-damage` | Skip `checkFallDamage` when `onGround` and Y are unchanged. | Fall distance is unchanged; verify with jump/fall tests. |
| `skip-player-move-event-without-listeners` | Skip event construction when the handler list is empty. | Listener cache refreshes once per connection tick; a listener registered mid-tick is seen next tick. |
| `coalesce-move-packets` | Process only the latest position packet per tick; rotation is kept separately. | PlayerMoveEvent frequency changes; intermediate positions are lost. Validate anti-cheat before enabling. |
| `preallocate-tick-data` | Presize Moonrise TickData deque. | None expected. |
| `skip-empty-poll-task` | Avoid BlockableEventLoop polling when the chunk queue is empty. | Measured on 50 bots: **regressed**; leave off. |
| `bounding-box-size-only` | Reserved; not implemented in this pass. | Do not enable. |
| `reuse-location-buffer` | Reserved; not implemented (public `Location` API must return fresh objects). | Do not enable. |

Movement-packet measurements are in `../REPORT-MOVEMENT.md`; the overall 50-bot
MSPT results are in `../REPORT-PERF.md`. Coalescing caused a regression and stays
off. Locator bar is disabled globally in this profile, so the waypoint hot path
is removed rather than merely optimized.
