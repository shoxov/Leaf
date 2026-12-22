package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

/**
 * Idle-server fast path and related switches. Every sub-option is off by
 * default; enabling the master switch alone changes nothing.
 */
public class IdleOptimization extends ConfigModules {

    public static boolean enabled = false;
    public static boolean emptyServerFastPath = false;
    public static boolean advanceTimeWhenEmpty = false;
    public static boolean skipEmptyDimensions = false;
    public static boolean skipPlayerlessChunks = false;
    public static boolean skipRandomTicksWhenEmpty = false;
    public static int emptyAutosaveIntervalTicks = 0;
    public static int schedulerThrottleTicks = 0;
    public static int nettyReadTimeoutSeconds = 30;

    @Override
    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName() + ".idle-optimization";
    }

    @Override
    public void onLoaded() {
        config.addCommentRegionBased(getBasePath(), """
            Options for servers that spend most of their time with zero players.
            All switches default to false; the master switch gates every sub-option.

            empty-server-fast-path skips ServerLevel.tick() (entities, AI, block entities,
            random ticks, lighting, redstone, weather and spawning) while the server has no
            players. World time is frozen unless advance-time-when-empty is true.
            skip-random-ticks-when-empty is a narrower switch for the case where the worlds
            still tick but random block ticks must stop.
            skip-empty-dimensions skips a dimension whose player list is empty and which has
            no /forceload chunks.
            skip-playerless-chunks skips tickChunk for chunks without nearby players unless
            the chunk is explicitly forceloaded.
            empty-autosave-interval-ticks > 0 suppresses incremental and player saves while
            the server is empty, except every N ticks (12000 = 10 minutes at 20 TPS).
            scheduler-throttle-ticks > 0 runs the Bukkit scheduler heartbeat once every N
            ticks while empty; queued tasks are delayed, never cancelled.
            netty-read-timeout-seconds is the existing ReadTimeoutHandler timeout; 30 is
            the upstream default.""", """
            Настройки для серверов, которые большую часть времени работают без игроков.
            Все переключатели по умолчанию выключены; главный переключатель управляет всеми.

            empty-server-fast-path пропускает ServerLevel.tick() (сущности, ИИ, block entities,
            random tick, освещение, редстоун, погоду и спавн) при нуле игроков. Время мира
            не двигается, если не включён advance-time-when-empty.
            skip-random-ticks-when-empty — более узкий переключатель: миры тикают, но random
            tick блоков остановлен.
            skip-empty-dimensions пропускает измерение, в котором нет игроков и нет
            forceload-чанков.
            skip-playerless-chunks пропускает tickChunk для чанков без игроков рядом, кроме
            явно forceload-нутых.
            empty-autosave-interval-ticks > 0 подавляет инкрементальные и player-сохранения
            на пустом сервере, кроме каждого N-го тика (12000 = 10 минут при 20 TPS).
            scheduler-throttle-ticks > 0 запускает heartbeat BukkitScheduler раз в N тиков
            при пустом сервере; задачи задерживаются, но не отменяются.
            netty-read-timeout-seconds — существующий ReadTimeoutHandler; 30 — дефолт апстрима.""");
        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
        emptyServerFastPath = config.getBoolean(getBasePath() + ".empty-server-fast-path", emptyServerFastPath);
        advanceTimeWhenEmpty = config.getBoolean(getBasePath() + ".advance-time-when-empty", advanceTimeWhenEmpty);
        skipEmptyDimensions = config.getBoolean(getBasePath() + ".skip-empty-dimensions", skipEmptyDimensions);
        skipPlayerlessChunks = config.getBoolean(getBasePath() + ".skip-playerless-chunks", skipPlayerlessChunks);
        skipRandomTicksWhenEmpty = config.getBoolean(getBasePath() + ".skip-random-ticks-when-empty", skipRandomTicksWhenEmpty);
        emptyAutosaveIntervalTicks = Math.max(0, config.getInt(getBasePath() + ".empty-autosave-interval-ticks", emptyAutosaveIntervalTicks));
        schedulerThrottleTicks = Math.max(0, config.getInt(getBasePath() + ".scheduler-throttle-ticks", schedulerThrottleTicks));
        nettyReadTimeoutSeconds = Math.max(1, config.getInt(getBasePath() + ".netty-read-timeout-seconds", nettyReadTimeoutSeconds));
    }
}
