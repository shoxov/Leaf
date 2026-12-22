# Anarchy mechanics profile

This profile is run with ten mineflayer bots connected to the anarchy-config
server, plus the IdleBench mechanics commands:

| Check | Command | Pass condition |
| --- | --- | --- |
| 10 bots online | `node benchmark/scripts/bots.js 10 <port>` | `list` shows 10 players; TPS stays near 20 |
| 200 TNT | `/idlebench tnt 200` | TNT entities spawn and explode without exceptions |
| 500 entities | `/idlebench spawn 500` | armor stands spawn; MSPT stays within +10% of baseline |
| crop random tick | `/idlebench crop`, `/gamerule random_tick_speed 1000`, `/idlebench cropcheck`, restore 3 | age increases while a player is online |
| hopper | `/idlebench hopper`, wait, `/idlebench hoppercheck` | bottom chest receives the 5 stone |
| minecart | `/idlebench minecart` | entity is valid and survives the delayed check |
| end crystal damage | `/summon armor_stand 34 -60 30`, `/idlebench crystalboom`, query health | armor stand is damaged/destroyed by the crystal explosion |
| redstone | `/idlebench redstone` | 16x16 rig places and server keeps ticking |
| TNT duplication | config check + 200-TNT test | `allow-piston-duplication: true`; TNT/piston code untouched |
| restore on join | after bots leave, rejoin and run `/tps` | tick, random tick and dimensions resume next tick |

Run the mechanics profile after the 30-minute memory run so the memory test is
not disturbed. The load comparison uses the same bot/TNT sequence against
`leaf-configs` (stock Leaf with the same anarchy YAML) and the fork.
