# JVM flags for the benchmark and for a 2 GB anarchy instance

The benchmark container is limited to two CPUs and 2 GiB
(`--cpus=2 --memory=2g`). A JVM heap equal to the whole container limit is not
safe: metaspace, code cache, direct buffers and the Netty threads need headroom.
The measured profile therefore uses a 1.25 GiB heap:

```bash
java -Xms1280M -Xmx1280M \
  -XX:+UseG1GC \
  -XX:+ParallelRefProcEnabled \
  -XX:MaxGCPauseMillis=200 \
  -XX:+UnlockExperimentalVMOptions \
  -XX:+DisableExplicitGC \
  -XX:+AlwaysPreTouch \
  -XX:G1NewSizePercent=30 \
  -XX:G1MaxNewSizePercent=40 \
  -XX:G1HeapRegionSize=8M \
  -XX:G1ReservePercent=20 \
  -XX:G1HeapWastePercent=5 \
  -XX:G1MixedGCCountTarget=4 \
  -XX:InitiatingHeapOccupancyPercent=15 \
  -XX:G1MixedGCLiveThresholdPercent=90 \
  -XX:G1RSetUpdatingPauseTimePercent=5 \
  -XX:SurvivorRatio=32 \
  -XX:+PerfDisableSharedMem \
  -XX:MaxTenuringThreshold=1 \
  -Dusing.aikars.flags=https://mcflags.emc.gs \
  -Daikars.new.flags=true \
  -jar leaf-paperclip.jar --nogui
```

These are Aikar's G1 flags. They are tuned to keep pause times stable while the
server is busy; on a zero-player server they do not change the tick path. Use
the smaller heap for a 2 GiB container; raise both `-Xms` and `-Xmx` together
when the container limit is larger (leave at least 512 MiB for the JVM and
native allocations). `-XX:+AlwaysPreTouch` makes startup slower in exchange for
fewer page faults later.

Baseline and optimized runs in the report use the same JVM flags
(`-Xms768M -Xmx1536M`, no Aikar GC overrides) so that the comparison isolates
the server patches and configuration. The Aikar variant is measured separately;
see `docs/anarchy-idle.md` for the result and the caveat that the idle-server
improvement is dominated by removing work, not by GC tuning.
