# Отчёт: общий MSPT и TPS (не только движение)

## Итог

На одинаковом стенде (50 ботов, один и тот же мир и конфиг, 2 vCPU / 2 ГБ)
удалось снизить MSPT с **7,12 мс (stock Leaf)** до **1,39 мс** по медиане,
TPS при этом 20,0. Это примерно в **5,1 раза** меньше MSPT.

Ключевой вывод: основная цена была не в самих пакетах движения, а в
**locator bar / ServerWaypointManager** и в синхронном entity tracker.
Отключение locator bar и перевод трекера на потоки дали основной выигрыш.

## Стенд

- Машина: Docker `eclipse-temurin:21-jdk`, `--cpus=2 --memory=2g`.
- 50 mineflayer-ботов, детерминированный квадратный маршрут (2 секунды на
  сторону), 2 минуты измерения после 65 секунд прогрева.
- Плоский мир, seed `123456789`, `view-distance=7`, `simulation-distance=5`.
- В тесте `gamerule spawn_mobs false` и `gamerule locator_bar false`.
- Мир перед сравнением один и тот же; неигровые сущности удалены.
- Ранние замеры были загрязнены: в старом тестовом мире оставалось 524
  сущности (armor stands/механизмы). Именно из-за них «наш» сервер выглядел
  сильно медленнее stock Leaf. После очистки картина изменилась.

## Замеры

| Конфигурация | MSPT p50 | MSPT p95 | TPS min | Chunks |
| --- | ---: | ---: | ---: | ---: |
| stock Leaf, тот же мир/конфиг | 7,12 мс | 18,91 мс | 20,0 | 457–479 |
| fork, idle+movement флаги | 7,16 мс | 19,68 мс | 20,0 | 481 |
| fork + `locator_bar false` | 5,92 мс | 17,55 мс | 20,0 | 481 |
| fork + async entity tracker | 1,55 мс | 2,30 мс | 19,94 | 478–479 |
| + optimized random tick + biome cache | 1,39 мс | 2,05 мс | 20,0 | 459 |
| итоговый jar (плюс TPS-патч) | **1,39 мс** | 2,34 мс | 20,0 | 478 |
| итоговый jar, `spawn_mobs true` (peaceful, животные) | 2,65 мс | 3,88 мс | 19,80 | 478 |

С включённым естественным спавном (peaceful, животные) p50 вырос до
2,65 мс, но всё ещё в 2,7 раза ниже stock Leaf. `performance.optimize-mob-spawning`
проверялся отдельно: 2,98 мс p50 / 4,25 мс p95, то есть на этом стенде
выигрыша не дал и в профиль не включён.

Важно: без `spawn_mobs` async entity tracker даёт основной эффект:
6,86 мс → 1,55 мс. `optimize-random-tick` и `cache-biome` дают ещё небольшой
выигрыш; `optimize-random-tick` меняет порядок random tick (экспериментально).

## Что изменено

### Конфиг

- `gamerule locator_bar false` — отключает locator bar и горячий путь
  `ServerWaypointManager.updateWaypoint/updatePlayer`.
- `async.async-entity-tracker.enabled: true` — entity tracker вынесен с
  main thread; в тесте 50 ботов оставались онлайн, observer-бот видел 51
  игрока.
- `performance.optimize-random-tick: true` — оптимизированный random tick;
  проверено, что пшеница вырастает до `age=7` при `random_tick_speed=1000`.
- `performance.cache-biome.enabled/mob-spawning/advancements: true` — кеш
  биомов; проверено на 50 ботах, ошибок нет.
- `performance.movement-optimization.*` — безопасные флаги движения,
  coalescing и пустой pollTask оставлены выключенными (регрессия).
- `performance.idle-optimization.*` — idle-набор сохранён; на 50 ботах
  добавляет небольшой выигрыш.

### Патчи

- `0357-Skip-spawn-chunk-collection-when-no-spawn-category-i.patch` —
  если не осталось ни одной категории спавна, не обходить все ticking-чанки
  и не вызывать для них `ChunkMap.isChunkNearPlayer`. Это no-op пропуск:
  спавнить всё равно нечего.
- `0358-Compute-only-the-5s-TPS-window-for-the-per-tick-lagg.patch` — в
  горячем цикле lagging-проверка считает только 5-секундное окно TPS, а не
  все четыре окна (1m/5m/15m) каждый тик. Публичный TPS API не изменён.

## Профиль до/после

JFR до отключения locator bar (`jdk.ExecutionSample`, 50 ботов, 60 секунд):

- `ServerWaypointManager.updateWaypoint` / `createConnection` — ~32%
  inclusive, ~23% exclusive на server thread.
- `ChunkMap.isChunkNearPlayer` — ~8% exclusive (уходит после 0357 при
  отключённом спавне).
- `handleMovePlayer` — ~57% inclusive, из них большая часть — waypoint.

После отключения locator bar и включения трекера main-thread работа
становится меньше; в профиле остаются player tick, chunk ticket/tick,
movement packets, tracker — без доминирующего waypoint-пути.

## Ограничения

- Тестовый стенд не заменяет production: нужен прогон на целевом железе с
  реальными плагинами/античитом.
- `async-entity-tracker` помечен Leaf как экспериментальный. Проверены
  50 ботов и видимость игроков; плагины, кастомные entity metadata и
  античит-проверки трекинга нужно проверить отдельно.
- Основная таблица сделана с `spawn_mobs false`; отдельный прогон с
  `spawn_mobs true` (peaceful) дал 2,65 мс p50. С hostiles и ботами-игроками
  нагрузка будет выше, но выигрыш от locator bar/async tracker сохраняется.
- `optimize-random-tick` экспериментальный; тест роста культуры пройден.
