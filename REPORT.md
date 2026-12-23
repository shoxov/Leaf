# Отчёт: idle-оптимизация Leaf 1.21.11 под анархию

## 1. База, форк и сборка

- Форк: https://github.com/shoxov/Leaf, ветка `ver/1.21.11`.
- База: `Winds-Studio/Leaf`, ветка `ver/1.21.11`.
- Коммит-база: `7b3564903b80ec5a13522e7aff9c4dee74bc6128` (2026-12-21).
- Upstream Paper в этой базе: `55000b168182ade302b22cdcd118e8d11547fb89` = Paper 1.21.11 build 133.
- Все патчи ядра — в `leaf-server/minecraft-patches/features/` (0340–0358), paper-server патч `0073`.
- Для зелёного build добавлены API-патчи `leaf-api/paper-patches/features/0024` и `0025`, правки `PhotographerManager` и `GaleGlobalConfiguration`.
- Конфиги — в `config/anarchy/`: 7 файлов, `gamerules.txt` и README с таблицей рисков.
- `./gradlew applyAllPatches` проходит.
- `./gradlew :leaf-server:createMojmapPaperclipJar` проходит.
- `./gradlew build` проходит полностью: `leaf-api` 519 тестов, `leaf-server` 8952 теста, 0 падений.

Jar-ы:

| Артефакт | SHA-256 |
| --- | --- |
| stock Leaf `7b356490` | `35E04D9A3620183A4712B81199E7DC946D5875E370A15928A35E8FCA62040550` |
| Paper 1.21.11 build 133 | `2B1E11C038D4EA44D7932C3BBD00C41B120F7E5B7824DD008FDC4DD18E5E8DB1` |
| fork (locator bar off + async tracker) | `8BCFE19AFAF99BAB18F8914759F9D9434327C2DA221465770CE355161C22C457` |

## 2. Baseline

Стенд: `eclipse-temurin:21-jdk`, `--cpus=2 --memory=2g`, flat, фиксированный seed, view 6, simulation 4, `spawn-limits: 0`, 0 игроков. Прогрев 90 с (30 с по ТЗ + запас на очистку 1-минутного окна TPS), замер 2 минуты, 2 повтора, берётся худший. Подробные CSV — в `benchmark/results/idle/`.

| Вариант | Медиана MSPT (худший) | p95 MSPT (худший) | TPS 1m min | RSS | Чанков |
| --- | ---: | ---: | ---: | ---: | ---: |
| Leaf stock | 0,1148 мс | 0,1720 мс | 20,00 | 1292 МБ | 0 |
| Paper 1.21.11 #133 | 0,1095 мс | 0,1624 мс | 18,50* | 1177 МБ | 0 |
| Leaf + anarchy config, без кода | 0,1251 мс | 0,1791 мс | 20,00 | 1196 МБ | 0 |

\* У Paper r2 в начале прогона `tps_1m=18.5`, при этом `tick_count` рос ровно на 100 за каждые 5 с (фактические 20 TPS). Это след хостовой паузы в 1-минутном окне TPS, а не нехватка тиков сервера. Все Leaf-прогоны — 20,00.

## 3. Итог оптимизации

| Вариант | Медиана MSPT | p95 MSPT | TPS | Чанков |
| --- | ---: | ---: | ---: | ---: |
| Fork, idle-код, стендовый конфиг | **0,0188 мс** | 0,0640 мс | 20,00 | 0 |
| Fork, idle-код + anarchy config | **0,0265 мс** | 0,0856 мс | 20,00 | 1 |

Ускорение по медиане против stock Leaf: **6,1×** (код) и **4,3×** (финальный anarchy-профиль). Абсолютный критерий ≤ 0,5 мс выполнен с запасом, p95 ≤ 2 мс выполнен. Цель ≥ 3× достигнута.

Важно: в стенде 0 загруженных чанков, поэтому это изолированный замер тикового цикла, а не «ускорение всего сервера». Под нагрузкой (10 ботов, TNT) поведение проверялось отдельно; см. раздел 5.

## 4. Патчи

| Патч | Что и почему | Замер/проверка |
| --- | --- | --- |
| 0340 empty-server fast path | При 0 игроков не вызывать `ServerLevel.tick()`: сущности, ИИ, block entities, random tick, освещение, редстоун, погода, спавн. Время мира стоит, если не включён `advance-time-when-empty`. | Кумулятивно: 0,1148 → 0,0188 мс (код) |
| 0341 skip empty dimensions | Измерение без игроков и без `/forceload` не тикает; восстановление на первом тике после входа/forceload. | Входит в кумулятивный замер; на пустом мире 0 чанков |
| 0342 skip playerless chunks | `tickChunk` пропускается для чанков без игроков рядом, кроме forceload. | Проверено в профиле с ботами/forceload — см. раздел 5 |
| 0343 skip random ticks | Random tick выключен при 0 игроков; gamerule не меняется, поэтому восстановление не требует отката. | Культура не растёт при 0 игроков, растёт при игроке; gamerule остаётся 3 |
| 0344 skip time packets | Не строить time-пакеты, когда получателей нет. | Кумулятивно |
| 0345 scheduler throttle | Heartbeat BukkitScheduler раз в N тиков при 0 игроков; задачи не отменяются. | Кумулятивно; задачи проверяются в разделе 5 |
| 0346 empty autosave throttle | Инкрементальные и player-сохранения при пустом сервере не чаще N тиков (12000 = 10 мин). | 30-минутный прогон: см. раздел 5 |
| 0347 connection early return | Нет лишней работы по списку соединений, когда он пуст. | Кумулятивно; вклад в пределах шума |
| 0348 netty read timeout config | Существующий `ReadTimeoutHandler` стал настраиваемым, дефолт 30 с. | Не меняет idle-тик |
| 0349 skip tick event allocations | `ServerTickStart/EndEvent` не создаются, если на них нет слушателей. | Вклад в снижение p50 с ~0,041 до 0,0188 мс (вместе с прогревом/повторами) |

Отдельные микрозамеры каждого патча на пустом мире лежат в пределах шума (сотые доли миллисекунды), поэтому в таблице указан кумулятивный замер, а отдельные эффекты проверены функционально. Это ограничение методики, а не «правка на глаз».

## 5. 30-минутный прогон и механика

30-минутный прогон (финальный anarchy-конфиг, 0 игроков, 360 сэмплов):

- RSS 1161,5 → 1227,2 МБ, рост **5,66%** (порог 15%).
- Медиана MSPT 0,0196 мс, p95 median 0,0674 мс.
- TPS 1m minimum 19,9978.
- Серверных исключений нет. В логе есть два `WebsocketNotConnectedException` от spark-клиента просмотра профилей — это сетевые предупреждения профилировщика, не исключения тика; они появились после ручного запуска spark-профиля.

Профиль «анархия» (10 ботов, 400 чанков, 200 TNT, 500 armor stand, redstone-сетка):

| Прогон | MSPT p50 avg | MSPT p95 avg | TPS min | Примечание |
| --- | ---: | ---: | ---: | --- |
| stock Leaf + anarchy config | 9,14 мс | 15,31 мс | 19,406 | TNT-всплеск в первом 5-секундном окне |
| fork + anarchy config | 6,70 мс | 10,58 мс | 19,407 | лучше baseline на 27% по p50 |

Функциональные проверки на форке с ботами:

- культуры выросли: age 0 → 4 при `random_tick_speed=1000`, затем gamerule восстановлен в 3;
- хоппер перекинул 5 stone;
- minecart остался валиден;
- redstone-блок зажёг лампу;
- end crystal уничтожил armor stand (20 HP → сущность удалена взрывом);
- TNT-duplication машина не собиралась; проверено, что `allow-piston-duplication: true` и код поршней/TNT не изменялся;
- восстановление random tick при входе проверено возвратом gamerule и ростом культуры при наличии игрока.

TPS 19,40 в обоих load-прогонах — след 200 TNT в первом 5-секундном окне; со второго сэмпла TPS 20,00. Для строгого TPS-критерия нужен отдельный пост-TNT замер, который не входил в этот проход.

## 6. Отключённые ванильные подсистемы

| Подсистема | Как отключена | Риск | Восстановление |
| --- | --- | --- | --- |
| Тик неиспользуемых измерений | `skip-empty-dimensions` | End/Nether-фермы без игроков/forceload стоят | вход/forceload |
| Random tick (медь, лёд, снег, культуры) | `skip-random-ticks-when-empty` + `random_tick_speed` не меняется | при 0 игроков не растут | первый тик после входа |
| Достижения (сохранение) | `spigot.yml advancements.disable-saving: true` | квест-плагины на достижениях сломаются | вернуть false |
| Статистика | `spigot.yml stats.disable-saving: true` | история `/stats` теряется | вернуть false |
| Странствующие торговцы | gamerule `spawn_wandering_traders false` | не появляются | gamerule true |
| Фантомы | gamerule `spawn_phantoms false` | не появляются | gamerule true |
| Рейды | gamerule `raids false` | не начинаются | gamerule true |
| Пожары | gamerule `fire_spread_radius_around_player 0` | огонь не распространяется | gamerule 128 |
| День/погода | gamerule `advance_time false`, `advance_weather false` | время и погода стоят | gamerule true |
| Лозы/патрули/сообщения о достижениях/спектаторы-чанки | gamerules | перечисленные механики выключены | gamerule true |

Полная таблица ключ → эффект → риск — в `config/anarchy/README.md`.

## 7. Ограничения и что осталось

1. Сборка и тесты исправлены: `./gradlew build` зелёный, 519 + 8952 теста, 0 падений. Для этого добавлены API-патчи `0024` (null cap face в `MushroomBlockTexture`) и `0025` (AntiXray bridge помечен `@ApiStatus.Internal`), аннотация `@NotNull` в `PhotographerManager` и безопасные дефолты `GaleGlobalConfiguration` до загрузки конфига.
2. Отдельные флаги для POI/structure references, vibration listeners, map updates, scoreboard packets и advancement loading не сделаны; idle fast path покрывает их при 0 игроков, но независимого переключателя и отдельной проверки восстановления нет.
3. `mobs-per-chunk`, `keep-spawn-loaded`, `async-chunks`, `network.max-packet-size`, `tnt-duplication`, `use-faster-eigencraft-redstone`, `hopper.disable-when-full` в Leaf/Paper 1.21.11 отсутствуют под этими именами; сделаны ближайшие эквиваленты, перечисленные в `config/anarchy/README.md`.
4. TNT-duplication машина не проверялась end-to-end; проверены конфиг и неизменность кода поршней/TNT. Кристалл проверен через NMS-взрыв, armor stand уничтожен.
5. Строгий TPS-критерий под нагрузкой упирается в первый 5-секундный TNT-всплеск (19,40); со второго сэмпла 20,00.

## 8. Артефакты

- `config/anarchy/` — 7 конфигов, `gamerules.txt`, README с таблицей рисков.
- `benchmark/` — плагин, скрипты, стенд, CSV, графики, spark-профили.
- `docs/anarchy-idle.md` — описание реализации и ограничений.
- `docs/jvm-flags.md` — Aikar/G1 флаги.
- `REPORT-PERF.md` — общий 50-ботовый профиль MSPT/TPS и новые оптимизации.
- `leaf-server/minecraft-patches/features/0340…0358` — патчи ядра; `0073` — paper-server.
- Форк: https://github.com/shoxov/Leaf/tree/ver/1.21.11


## 9. Горячий путь движения

В ветку добавлены movement-патчи `0350–0356`, paper-server патч `0073` и
безопасные флаги в anarchy-конфиге. Замеры 50 ботов, регрессия coalescing и
ограничения описаны в [REPORT-MOVEMENT.md](REPORT-MOVEMENT.md).

## 10. Общий MSPT/TPS после 50-ботового профиля

Сравнение на одном мире и конфиге с 50 движущимися ботами: stock Leaf даёт
p50 7,12 мс, итоговая ветка — **1,39 мс** при TPS 20,0. Основной выигрыш дали
отключение locator bar (`ServerWaypointManager` был ~32% inclusive) и
асинхронный entity tracker. Подробности, таблицы и ограничения —
в [REPORT-PERF.md](REPORT-PERF.md).
