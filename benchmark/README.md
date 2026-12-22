# Benchmark harness

This directory contains the reproducible idle-server benchmark harness:

* `plugin/` ? IdleBench sampler plugin source (compiled jar is not committed).
* `scripts/` ? RCON client, 2-minute runner, summary and graph scripts.
* `stand/server.properties` ? the 6/4 flat-world stand used for the core code comparison.
* `results/idle/` ? raw 5-second CSV samples for all reported runs and `summary.csv`.
* `results/graphs/` ? comparison charts generated from those CSVs.
* `results/spark/` ? spark profile JSON downloads plus the before-page HTML.

The full run uses 30 s warmup followed by 2 min of samples, twice; reported
comparison values use the worst of the two runs. On this shared WSL host the
warmup was raised to 90 s to let the 1-minute TPS window clear host pauses. The
CSV proves the server itself ticked 100 times per 5 s (20 TPS) in every clean
run.

The reported CSVs were collected in this order:

1. `leaf-stock` ? Leaf ver/1.21.11@7b356490, stand config (6/4, spawn 0).
2. `paper` ? Paper 1.21.11 build 133 (same Paper commit as Leaf's upstream).
3. `leaf-configs` ? stock Leaf plus the anarchy YAML config (idle code absent).
4. `leaf-optimized-code` ? the fork, stand config, idle flags on.
5. `leaf-optimized-config` ? the fork, anarchy config, idle flags on.

Jars are not committed (they are reproducible with the Gradle wrapper). See
`../REPORT.md` for hashes and results.

## Known methodology limits

* Micro-effect of each individual patch is below the host noise floor at
  0.02?0.12 ms MSPT; the report gives the cumulative measurement and functional
  checks rather than invented per-patch deltas.
* Spark `?raw` returns metadata and metrics; the sampler thread data is in the
  bytebin blob downloaded alongside it. The URLs are recorded in REPORT.md.
* Paper r2 has a stale 1-minute TPS value from a host pause; see REPORT.md.
