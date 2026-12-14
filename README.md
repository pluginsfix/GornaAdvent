# GornaAdvent

30-дневный адвент-календарь для Paper и Folia (Java 21) со взвешенными случайными наградами, Base64-головами, SQL-хранилищем (SQLite / MySQL) и поддержкой Vault и PlaceholderAPI.

## Возможности

- **30-дневный календарь** с двумя режимами работы:
  - `PERSONAL_STREAK` — персональная цепочка дней для каждого игрока.
  - `FIXED_SEASON` — календарь по реальным датам от `season-start-date` с опцией `allow-missed-claim`.
- **Пулы наград**: обычные дни (`NORMAL`), особые дни (`MILESTONE`: 7, 14, 21, 28) и финал (`FINALE`: день 30).
- **Гибкие награды**: предметы, игровая валюта через Vault, консольные команды и глобальные оповещения для редких наград.
- **GUI-меню**: календарь на 30 дней с Base64-головами, окно прогресса и предпросмотр всех возможных наград с точными шансами.
- **Хранение данных**: SQLite (WAL) и MySQL через HikariCP с автоматическими миграциями схемы.
- **Folia-First**: полная поддержка региональной модели потоков Folia и Paper.

## Команды

| Команда | Описание | Право |
|---|---|---|
| `/advent` | Открыть 30-дневный адвент-календарь | `gornaadvent.use` |
| `/advent rewards` | Открыть список наград и шансов | `gornaadvent.use` |
| `/advent reset <игрок>` | Сбросить прогресс игрока | `gornaadvent.admin.reset` |
| `/advent reload` | Перезагрузить `config.yml` и `messages.yml` | `gornaadvent.admin.reload` |

Алиасы: `/calendar`, `/gifts`, `/gornaadvent`.

## Права

- `gornaadvent.use` (`default: true`) — доступ к календарю и предпросмотру наград.
- `gornaadvent.admin.reload` (`default: op`) — перезагрузка конфигурации и сообщений.
- `gornaadvent.admin.reset` (`default: op`) — сброс прогресса игрока.

## Плейсхолдеры PlaceholderAPI

- `%gornaadvent_claimed%` — количество открытых дней.
- `%gornaadvent_total_days%` — общее количество дней календаря.
- `%gornaadvent_available%` — `1`, если есть доступный подарок, иначе `0`.
- `%gornaadvent_current_day%` — текущий доступный или последний открытый день.
- `%gornaadvent_next_time%` — время до следующего подарка.

## Установка

1. Скачайте готовый `GornaAdvent-1.0.0.jar` из раздела **Releases**.
2. Поместите файл в папку `plugins/` вашего сервера (Paper 1.21+ / Folia).
3. Перезапустите сервер для генерации `config.yml` и `messages.yml`.
