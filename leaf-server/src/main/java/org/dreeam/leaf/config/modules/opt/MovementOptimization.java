package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

/**
 * Movement packet hot-path switches. Every option defaults to false so the
 * vanilla/Paper packet order and semantics are unchanged unless explicitly
 * enabled.
 */
public class MovementOptimization extends ConfigModules {

    public static boolean entityLookupSectionOnly = false;
    public static boolean waypointManagerEarlyExit = false;
    public static boolean boundingBoxSizeOnly = false;
    public static boolean cacheCollisionPerTick = false;
    public static boolean skipUnchangedFallDamage = false;
    public static boolean skipPlayerMoveEventWithoutListeners = false;
    public static boolean coalesceMovePackets = false;
    public static boolean reuseLocationBuffer = false;
    public static boolean preallocateTickData = false;
    public static boolean skipEmptyPollTask = false;

    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName() + ".movement-optimization";
    }

    @Override
    public void onLoaded() {
        config.addCommentRegionBased(getBasePath(), """
            Movement packet hot path. All flags are off by default.

            entity-lookup-section-only skips Moonrise's EntityLookup.onMove work when the
            entity remains in the same section.
            waypoint-manager-early-exit returns from updateWaypoint when the manager has no
            tracked waypoints.
            bounding-box-size-only is reserved for the bounding-box fast path.
            cache-collision-per-tick reuses the hasNewCollision result within one server tick
            while the player has moved less than the configured epsilon.
            skip-unchanged-fall-damage avoids checkFallDamage when onGround and Y did not change.
            skip-player-move-event-without-listeners avoids constructing PlayerMoveEvent when no
            plugin has registered a listener.
            coalesce-move-packets processes only the latest Pos/PosRot per player per tick and
            keeps Rot packets separate. It changes PlayerMoveEvent frequency; validate anti-cheat
            plugins before enabling.
            reuse-location-buffer is reserved for the per-player Location buffer path.
            preallocate-tick-data presizes TickData's deque.
            skip-empty-poll-task skips chunk-source poll work when the task queue is empty.""", """
            Горячий путь пакетов движения. Все флаги по умолчанию выключены.

            entity-lookup-section-only пропускает работу EntityLookup.onMove, если сущность
            осталась в той же секции.
            waypoint-manager-early-exit выходит из updateWaypoint, если у менеджера нет
            отслеживаемых waypoint-ов.
            bounding-box-size-only зарезервирован под быстрый путь bounding box.
            cache-collision-per-tick переиспользует результат hasNewCollision в пределах одного
            тика, пока игрок сдвинулся меньше заданной эпсилон-дистанции.
            skip-unchanged-fall-damage не вызывает checkFallDamage, если onGround и Y не менялись.
            skip-player-move-event-without-listeners не создаёт PlayerMoveEvent, если на него
            никто не подписан.
            coalesce-move-packets обрабатывает только последний Pos/PosRot на игрока за тик,
            Rot обрабатывает отдельно. Меняет частоту PlayerMoveEvent — проверяйте античиты.
            reuse-location-buffer зарезервирован под буфер Location на игрока.
            preallocate-tick-data заранее задаёт размер очереди TickData.
            skip-empty-poll-task пропускает pollTask при пустой очереди задач.""");
        entityLookupSectionOnly = config.getBoolean(getBasePath() + ".entity-lookup-section-only", entityLookupSectionOnly);
        waypointManagerEarlyExit = config.getBoolean(getBasePath() + ".waypoint-manager-early-exit", waypointManagerEarlyExit);
        boundingBoxSizeOnly = config.getBoolean(getBasePath() + ".bounding-box-size-only", boundingBoxSizeOnly);
        cacheCollisionPerTick = config.getBoolean(getBasePath() + ".cache-collision-per-tick", cacheCollisionPerTick);
        skipUnchangedFallDamage = config.getBoolean(getBasePath() + ".skip-unchanged-fall-damage", skipUnchangedFallDamage);
        skipPlayerMoveEventWithoutListeners = config.getBoolean(getBasePath() + ".skip-player-move-event-without-listeners", skipPlayerMoveEventWithoutListeners);
        coalesceMovePackets = config.getBoolean(getBasePath() + ".coalesce-move-packets", coalesceMovePackets);
        reuseLocationBuffer = config.getBoolean(getBasePath() + ".reuse-location-buffer", reuseLocationBuffer);
        preallocateTickData = config.getBoolean(getBasePath() + ".preallocate-tick-data", preallocateTickData);
        skipEmptyPollTask = config.getBoolean(getBasePath() + ".skip-empty-poll-task", skipEmptyPollTask);
    }
}
