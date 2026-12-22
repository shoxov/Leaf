# Run the final fork jar in a fresh copy of the anarchy config and
# reproduce the key acceptance checks.

## 1. 30-minute empty memory run
# The memory CSV is results/idle/memory-30m.csv. Expected: players=0,
# RSS growth <= 15%, no server exceptions.

## 2. Mechanics with 10 bots
# node scripts/bots.js 10 <port>
# rcon: idlebench start mechanics-bots
# rcon: idlebench tnt 200; idlebench spawn 500; idlebench redstone
# wait 120 s; idlebench stop

## 3. Random tick restore
# rcon: idlebench crop
# rcon: gamerule random_tick_speed 1000
# wait 5 s; rcon: idlebench cropcheck
# rcon: gamerule random_tick_speed 3
# Expected: crop age increases; gamerule restored to 3.

## 4. Hopper, minecart, crystal
# rcon: idlebench hopper; wait 5 s; idlebench hoppercheck
# rcon: idlebench minecart; idlebench crystal
# Expected: stones arrive in the bottom chest; minecart is valid; armor
# stand health drops after the crystal explodes.

## 5. Restore after join/leave
# Stop bots, confirm 0 players, wait 30 s, reconnect one bot.
# Check /tps, /forceload list, crop age, and a scheduled plugin task.
