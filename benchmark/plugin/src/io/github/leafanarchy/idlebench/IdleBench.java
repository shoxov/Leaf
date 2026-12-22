package io.github.leafanarchy.idlebench;

import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Out-of-band sampler for idle-server benchmarks. It intentionally does not use
 * the Bukkit scheduler, so scheduler throttling cannot distort the measurements.
 */
public final class IdleBench extends JavaPlugin implements CommandExecutor {
    private static final long SAMPLE_INTERVAL_NANOS = 5_000_000_000L;
    private static final String HEADER = "timestamp_utc,elapsed_s,tick_count,players,tps_1m,tps_5m,tps_15m,"
        + "mspt_p50,mspt_p95,mspt_p99,mspt_avg,process_cpu_pct,system_cpu_pct,rss_mb,threads,loaded_chunks,"
        + "world_game_time,world_day_time,random_tick_speed,advance_time";

    private volatile boolean running;
    private Thread sampler;
    private volatile Path output;
    private final List<String> pending = new ArrayList<>();
    private volatile long startedNanos;
    private volatile long startEpochMillis;

    @Override
    public void onEnable() {
        if (getCommand("idlebench") != null) {
            getCommand("idlebench").setExecutor(this);
        }
        getLogger().info("IdleBench loaded; use /idlebench start [label] to sample every 5s");
    }

    @Override
    public void onDisable() {
        stopSampling();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("Usage: /idlebench start [label] | stop | status");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                String name = args.length > 1 ? sanitize(args[1]) : "run-" + System.currentTimeMillis();
                startSampling(name);
                sender.sendMessage("IdleBench started -> " + output);
            }
            case "stop" -> {
                Path file = stopSampling();
                sender.sendMessage("IdleBench stopped -> " + file);
            }
            case "status" -> sender.sendMessage("IdleBench running=" + running + " output=" + output);
            case "spawn" -> {
                int count = args.length > 1 ? Integer.parseInt(args[1]) : 500;
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    org.bukkit.Location at = new org.bukkit.Location(world, 50.5, world.getHighestBlockYAt(50, 50) + 2.0, 50.5);
                    for (int i = 0; i < count; i++) {
                        world.spawnEntity(at, org.bukkit.entity.EntityType.ARMOR_STAND);
                    }
                });
                sender.sendMessage("Scheduling " + count + " armor stands");
            }
            case "tnt" -> {
                int count = args.length > 1 ? Integer.parseInt(args[1]) : 200;
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    org.bukkit.Location at = new org.bukkit.Location(world, 50.5, world.getHighestBlockYAt(50, 50) + 2.0, 50.5);
                    for (int i = 0; i < count; i++) {
                        world.spawnEntity(at, org.bukkit.entity.EntityType.TNT);
                    }
                });
                sender.sendMessage("Scheduling " + count + " primed TNT");
            }
            case "crop" -> {
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    int y = world.getHighestBlockYAt(10, 10);
                    world.getBlockAt(10, y, 10).setType(org.bukkit.Material.FARMLAND);
                    org.bukkit.block.Block wheat = world.getBlockAt(10, y + 1, 10);
                    wheat.setType(org.bukkit.Material.WHEAT);
                    if (wheat.getBlockData() instanceof org.bukkit.block.data.Ageable age) {
                        age.setAge(0);
                        wheat.setBlockData(age);
                    }
                });
                sender.sendMessage("Crop rig placed at (10, highest, 10)");
            }
            case "cropcheck" -> Bukkit.getScheduler().runTask(this, () -> {
                World world = Bukkit.getWorlds().get(0);
                org.bukkit.block.Block wheat = world.getBlockAt(10, world.getHighestBlockYAt(10, 10), 10);
                if (wheat.getBlockData() instanceof org.bukkit.block.data.Ageable age) {
                    sender.sendMessage("Crop age=" + age.getAge() + " max=" + age.getMaximumAge());
                } else {
                    sender.sendMessage("Crop block is " + wheat.getType());
                }
            });
            case "hopper" -> {
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    int y = world.getHighestBlockYAt(20, 20);
                    world.getBlockAt(20, y, 20).setType(org.bukkit.Material.CHEST);
                    world.getBlockAt(20, y + 1, 20).setType(org.bukkit.Material.HOPPER);
                    world.getBlockAt(20, y + 2, 20).setType(org.bukkit.Material.CHEST);
                    org.bukkit.block.Chest top = (org.bukkit.block.Chest) world.getBlockAt(20, y + 2, 20).getState();
                    top.getInventory().addItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE, 5));
                });
                sender.sendMessage("Hopper rig placed at (20, highest, 20)");
            }
            case "hoppercheck" -> Bukkit.getScheduler().runTask(this, () -> {
                World world = Bukkit.getWorlds().get(0);
                int y = world.getHighestBlockYAt(20, 20);
                org.bukkit.block.Chest bottom = (org.bukkit.block.Chest) world.getBlockAt(20, y, 20).getState();
                sender.sendMessage("Hopper bottom chest stones=" + bottom.getInventory().all(org.bukkit.Material.STONE).values().stream().mapToInt(org.bukkit.inventory.ItemStack::getAmount).sum());
            });
            case "crystal" -> {
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    int y = world.getHighestBlockYAt(30, 30);
                    org.bukkit.Location base = new org.bukkit.Location(world, 30.5, y + 1, 30.5);
                    world.getBlockAt(30, y, 30).setType(org.bukkit.Material.OBSIDIAN);
                    org.bukkit.entity.ArmorStand stand = (org.bukkit.entity.ArmorStand) world.spawnEntity(new org.bukkit.Location(world, 32.5, y + 1, 30.5), org.bukkit.entity.EntityType.ARMOR_STAND);
                    org.bukkit.entity.EnderCrystal crystal = (org.bukkit.entity.EnderCrystal) world.spawnEntity(base, org.bukkit.entity.EntityType.END_CRYSTAL);
                    double before = stand.getHealth();
                    crystal.remove();
                    Bukkit.getScheduler().runTaskLater(this, () -> sender.sendMessage("Crystal armor-stand health " + before + " -> " + stand.getHealth()), 5L);
                });
                sender.sendMessage("Crystal rig placed at (30, highest, 30)");
            }
            case "minecart" -> {
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    int y = world.getHighestBlockYAt(40, 40);
                    world.getBlockAt(40, y + 1, 40).setType(org.bukkit.Material.RAIL);
                    org.bukkit.entity.Minecart cart = (org.bukkit.entity.Minecart) world.spawnEntity(new org.bukkit.Location(world, 40.5, y + 1, 40.5), org.bukkit.entity.EntityType.MINECART);
                    Bukkit.getScheduler().runTaskLater(this, () -> sender.sendMessage("Minecart valid=" + cart.isValid() + " at " + cart.getLocation().toVector()), 5L);
                });
                sender.sendMessage("Minecart rig placed at (40, highest, 40)");
            }
            case "redstone" -> {
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    int y = world.getHighestBlockYAt(50, 50) + 1;
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            world.getBlockAt(50 + x, y, 50 + z).setType(((x + z) % 5 == 0) ? org.bukkit.Material.REDSTONE_BLOCK : org.bukkit.Material.REDSTONE_WIRE);
                        }
                    }
                });
                sender.sendMessage("Redstone 16x16 rig placed at (50, highest+1, 50)");
            }
            case "crystalboom" -> {
                Bukkit.getScheduler().runTask(this, () -> {
                    World world = Bukkit.getWorlds().get(0);
                    int y = world.getHighestBlockYAt(30, 30);
                    org.bukkit.Location base = new org.bukkit.Location(world, 30.5, y + 1, 30.5);
                    world.getBlockAt(30, y, 30).setType(org.bukkit.Material.OBSIDIAN);
                    org.bukkit.entity.ArmorStand stand = (org.bukkit.entity.ArmorStand) world.spawnEntity(new org.bukkit.Location(world, 32.5, y + 1, 30.5), org.bukkit.entity.EntityType.ARMOR_STAND);
                    org.bukkit.entity.EnderCrystal crystal = (org.bukkit.entity.EnderCrystal) world.spawnEntity(base, org.bukkit.entity.EntityType.END_CRYSTAL);
                    double before = stand.getHealth();
                    try {
                        Object nmsCrystal = crystal.getClass().getMethod("getHandle").invoke(crystal);
                        Object nmsLevel = world.getClass().getMethod("getHandle").invoke(world);
                        Object damageSources = nmsLevel.getClass().getMethod("damageSources").invoke(nmsLevel);
                        Object damageSource = damageSources.getClass().getMethod("generic").invoke(damageSources);
                        nmsCrystal.getClass().getMethod("hurtServer", nmsLevel.getClass(), damageSource.getClass(), float.class)
                            .invoke(nmsCrystal, nmsLevel, damageSource, 1.0F);
                    } catch (Throwable t) {
                        getLogger().warning("crystalboom failed: " + t);
                    }
                    Bukkit.getScheduler().runTaskLater(this, () -> sender.sendMessage("Crystal armor-stand health " + before + " -> " + stand.getHealth()), 10L);
                });
                sender.sendMessage("Crystal explosion rig placed at (30, highest, 30)");
            }            default -> sender.sendMessage("Usage: /idlebench start [label] | stop | status | spawn [n] | tnt [n] | crop | cropcheck | hopper | hoppercheck | crystal | crystalboom | minecart | redstone");
        }
        return true;
    }

    private static String sanitize(String input) {
        return input.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private synchronized void startSampling(String name) {
        stopSampling();
        try {
            Path dir = getDataFolder().toPath().resolve("results");
            Files.createDirectories(dir);
            output = dir.resolve(name + ".csv");
            pending.clear();
            Files.writeString(output, HEADER + System.lineSeparator(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            getLogger().severe("Could not create " + output + ": " + e);
            return;
        }
        startedNanos = System.nanoTime();
        startEpochMillis = System.currentTimeMillis();
        running = true;
        sampler = new Thread(this::sampleLoop, "IdleBench-Sampler");
        sampler.setDaemon(true);
        sampler.start();
    }

    private synchronized Path stopSampling() {
        running = false;
        Thread thread = sampler;
        sampler = null;
        if (thread != null) {
            try {
                thread.join(7_500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        flush();
        return output;
    }

    private void sampleLoop() {
        long next = System.nanoTime() + SAMPLE_INTERVAL_NANOS;
        while (running) {
            long wait = next - System.nanoTime();
            if (wait > 0L) {
                try {
                    Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            next += SAMPLE_INTERVAL_NANOS;
            if (!running) {
                break;
            }
            try {
                pending.add(sample());
                flush();
            } catch (Throwable t) {
                getLogger().warning("Sample failed: " + t);
            }
        }
    }

    private String sample() {
        double elapsed = (System.nanoTime() - startedNanos) / 1_000_000_000.0;
        double[] tps = Bukkit.getTPS();
        long[] tickTimes = tickTimesNanos();
        double[] sorted = new double[tickTimes.length];
        for (int i = 0; i < tickTimes.length; i++) {
            sorted[i] = tickTimes[i] / 1_000_000.0;
        }
        Arrays.sort(sorted);
        double p50 = percentile(sorted, 0.50);
        double p95 = percentile(sorted, 0.95);
        double p99 = percentile(sorted, 0.99);
        double avg = Arrays.stream(sorted).average().orElse(0.0);
        OsMetrics os = osMetrics(tps);
        World world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
        int chunks = world == null ? 0 : world.getLoadedChunks().length;
        long gameTime = world == null ? -1 : world.getGameTime();
        long dayTime = world == null ? -1 : world.getFullTime();
        String randomTick = world == null ? "n/a" : String.valueOf(world.getGameRuleValue(GameRules.RANDOM_TICK_SPEED));
        String advance = world == null ? "n/a" : String.valueOf(world.getGameRuleValue(GameRules.ADVANCE_TIME));
        return String.format(Locale.ROOT,
            "%d,%.3f,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.1f,%d,%d,%d,%d,%s,%s",
            System.currentTimeMillis(), elapsed, tickCount(), Bukkit.getOnlinePlayers().size(),
            tps.length > 0 ? tps[0] : -1, tps.length > 1 ? tps[1] : -1, tps.length > 2 ? tps[2] : -1,
            p50, p95, p99, avg, os.processCpu * 100.0, os.systemCpu * 100.0, os.rssMb,
            ManagementFactory.getThreadMXBean().getThreadCount(), chunks, gameTime, dayTime, randomTick, advance);
    }

    private static double percentile(double[] sorted, double q) {
        if (sorted.length == 0) return 0.0;
        int idx = (int) Math.ceil(q * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
    }

    private long[] tickTimesNanos() {
        try {
            Object craftServer = Bukkit.getServer();
            Object minecraftServer = craftServer.getClass().getMethod("getServer").invoke(craftServer);
            return (long[]) minecraftServer.getClass().getMethod("getTickTimesNanos").invoke(minecraftServer);
        } catch (Throwable t) {
            getLogger().warning("Tick-time reflection failed: " + t);
            return new long[0];
        }
    }

    private int tickCount() {
        try {
            Object craftServer = Bukkit.getServer();
            Object minecraftServer = craftServer.getClass().getMethod("getServer").invoke(craftServer);
            return (int) minecraftServer.getClass().getMethod("getTickCount").invoke(minecraftServer);
        } catch (Throwable t) {
            return -1;
        }
    }

    private record OsMetrics(double processCpu, double systemCpu, double rssMb) {
    }

    private static OsMetrics osMetrics(double[] tps) {
        double processCpu = -1.0;
        double systemCpu = -1.0;
        try {
            OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean sun) {
                processCpu = sun.getProcessCpuLoad();
                systemCpu = sun.getCpuLoad();
            }
        } catch (Throwable ignored) {
        }
        double rss = -1.0;
        try {
            for (String line : Files.readAllLines(Path.of("/proc/self/status"), StandardCharsets.UTF_8)) {
                if (line.startsWith("VmRSS:")) {
                    rss = Double.parseDouble(line.replaceAll("[^0-9]", "")) / 1024.0;
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
        return new OsMetrics(processCpu, systemCpu, rss);
    }

    private synchronized void flush() {
        if (pending.isEmpty() || output == null) {
            return;
        }
        try {
            Files.write(output, pending, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            pending.clear();
        } catch (IOException e) {
            getLogger().warning("Could not append samples: " + e);
        }
    }
}



