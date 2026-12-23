# Отчёт: горячий путь пакетов движения

## Ветка и состав

- Ветка: `feat/movement-hotpath` в форке https://github.com/shoxov/Leaf; слита в `ver/1.21.11`.
- База: `ver/1.21.11`, коммит `1a451678` (с зелёным build и idle-оптимизациями).
- Флаги: `leaf-global.yml` → `performance.movement-optimization.*`, в коде все по умолчанию `false`.
  В `config/anarchy/leaf-global.yml` включены только безопасные флаги; coalescing,
  skip-empty-poll-task, bounding-box и reuse-location-buffer выключены.
- Патчи Minecraft: `0350–0356`; Paper-server патч: `0073-Presize-TickData-sample-deque`.

| Патч | Изменение | Флаг |
| --- | --- | --- |
| `0350` | `EntityCallback.onMove` сначала сравнивает секцию и выходит, если она не изменилась. | `entity-lookup-section-only` |
| `0351` | `ServerWaypointManager.updateWaypoint` выходит при пустом наборе waypoint-ов. | `waypoint-manager-early-exit` |
| `0352` | `checkFallDamage` не вызывается, если `onGround` и Y не изменились. | `skip-unchanged-fall-damage` |
| `0353` | `PlayerMoveEvent` не создаётся, если на него нет слушателей; флаг обновляется раз в тик соединения. | `skip-player-move-event-without-listeners` |
| `0354` | `hasNewCollision` кешируется на игрока/тик при сдвиге меньше `1e-7`. | `cache-collision-per-tick` |
| `0355` | Пустая очередь `BlockableEventLoop` больше не опрашивается из `ServerChunkCache.pollTask`; distance-manager/Moonrise-задачи продолжают обрабатываться. | `skip-empty-poll-task` |
| `0356` | Последний Pos/PosRot на игрока за тик, Rot отдельно; промежуточные позиции отбрасываются. | `coalesce-move-packets` |
| `0073` | `TickData.timeData` заранее получает размер очереди. | `preallocate-tick-data` |

`bounding-box-size-only` и `reuse-location-buffer` остались зарезервированными
флагами без реализации. Первый нельзя делать «только при смене размера» без
обновления позиции AABB (это ломает коллизии), а второй конфликтует с публичным
контрактом `CraftEntity.getLocation()` возвращать новый `Location`; плагины могут
сохранять объект после вызова. Оба флага выключены.

## Замеры

Стенд: `eclipse-temurin:21-jdk`, `--cpus=2 --memory=2g`, 50 mineflayer-ботов,
маршрут движения 2 минуты, flat world. Перед прогоном `spawn_mobs=false`.
Метрика — MSPT из IdleBench, 25 сэмплов по 5 секунд. В колонке «до» приведены два
независимых прогона, чтобы показать разброс на shared WSL-хосте.

| Прогон | p50 avg | p95 avg | TPS 1m min | Чанков (min–max) |
| --- | ---: | ---: | ---: | ---: |
| до, прогон 1 | 24,13 мс | 53,59 мс | 18,99 | 1134–1309 |
| до, прогон 2 | 20,20 мс | 41,20 мс | 19,67 | 1828–1972 |
| безопасный набор без coalescing | 17,45 мс | 46,25 мс | 18,61 | 1783–1975 |
| только coalescing (остальные флаги вкл.) | 34,60 мс | 52,69 мс | 19,80 | 1982–2095 |
| coalescing после фикса порядка PosRot/Rot | 34,57 мс | 54,17 мс | 19,22 | 2012–2274 |
| все флаги, включая skip-empty-poll-task | 36,93 мс | 80,31 мс | 18,63 | 608–778 |

Выводы:

- На 2-ядерном стенде 50 ботов уже перегружают сервер: TPS ниже 20 даже в
  baseline, поэтому критерий «TPS не ниже 20» на этом железе не выполняется.
- Безопасный набор (без coalescing и без skip-empty-poll-task) в лучшем случае
  снизил медиану p50 на ~13,6% относительно худшего baseline-прогона, но p95 и
  TPS не улучшились. Целевое снижение доли обработки движения на **60%** не
  подтверждено.
- `coalesce-move-packets` на этом стенде дал регрессию p50 (34,60 против 20,20).
  Флаг оставлен experimental и выключен по умолчанию.
- `skip-empty-poll-task` также дал регрессию и резкое падение числа загруженных
  чанков (608–778 против 1828–1972). Флаг оставлен выключенным.
- Все 50 ботов оставались онлайн, серверных исключений в логе не было.
  Функциональные тесты телепорта, лодок/лошадей, античита и счётчика
  `PlayerMoveEvent` не завершены.

## Spark-профили

- До: https://spark.lucko.me/WJ7kcP4GUl
- После (все флаги): https://spark.lucko.me/TNxefJJrJW

## Что нужно для приёмки

1. Повторить 50-ботовый профиль на целевом железе (не на 2 vCPU / 2 ГБ), где
   baseline держит 20 TPS.
2. Разобрать регрессию coalescing: проверить, не теряются ли позиции/не
   учащаются ли пакеты из-за повторной отправки; отдельно проверить
   `PlayerMoveEvent`-счётчиком.
3. Проверить `skip-empty-poll-task` на реальном chunk load и, вероятно, убрать
   его из набора.
4. Реализовать bounding-box/Location-патчи либо зафиксировать отказ от них.
