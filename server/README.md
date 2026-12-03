# KotlinProject: лабораторные 2 и 3

Продолжение первой лабораторной: существующие комнаты, зоны, задачи, правила и планирование разделены на независимые сервисы.
Алгоритм планирования сохранён: приоритет, срок, ID; учёт уже запланированного времени; перенос даты только у выбранных правил.

| Сервис | Ответственность | Хранилище |
|---|---|---|
| home-service | Комнаты, зоны, проверка зоны через gRPC | home |
| cleaning-service | Задачи, правила, генерация плана, выполнение, outbox | cleaning |
| history-service | История выполненных уборок и статистика | history |

Nginx предоставляет REST по одному адресу. Синхронный вызов cleaning → home использует gRPC.
События выполнения cleaning → history передаются через Kafka.
Каждый сервис обращается только к своей базе, общие межбазовые внешние ключи отсутствуют.
platform содержит технические средства, ошибки и валидацию; contracts — protobuf-контракт и формат события.
Бизнес-логика находится в application, модели — в core, реализации портов — в infrastructure, HTTP/gRPC — в presentation.

## Запуск

Нужны Docker Desktop с Linux containers и Docker Compose с поддержкой `!override` для тестового Compose.
Для локальной сборки нужен JDK 21 или новее; байткод сервисов рассчитан на Java 21.

```powershell
cd C:\Users\t2809\kotlin-frolova\server
docker compose up --build -d
docker compose ps -a
Invoke-RestMethod http://localhost:8080/health/home
Invoke-RestMethod http://localhost:8080/health/cleaning
Invoke-RestMethod http://localhost:8080/health/history
```

Три проверки должны вернуть UP. Контейнеры миграций и kafka-init должны завершиться с кодом 0.
Swagger: http://localhost:8080/swagger
Диагностика: `docker compose logs --tail=100 home-service cleaning-service history-service`.
Остановка: `docker compose down`. Данные сохраняются. `down -v` удаляет данные текущего проекта.

Новый Compose использует проект kotlin-cleaning, отдельные volume lab23_pgdata и kafka_data.
Volume первой лабораторной не изменяется. Новые базы изначально пустые.
Исходная папка src первой лабы сохранена для сравнения и не входит в новую сборку.
Dockerfile каждого сервиса находится в его папке. Корневой Dockerfile также собирает cleaning-service.

## База и миграции

Запросы сервисов выполняются через R2DBC PostgreSQL и пул r2dbc-pool; Hibernate, JPA, HikariCP и JDBC-драйвер в сервисах не используются.
Flyway запускается отдельными контейнерами и использует JDBC только для управления схемой.
SQL каждой базы находится в `<service>/src/main/resources/db/migration`.
Доменные классы и value objects перенесены из первой лабы; мапперы реализованы extension-функциями.

## REST

| Метод | Путь | Назначение |
|---|---|---|
| GET, POST | /api/rooms | Комнаты |
| GET | /api/rooms/{roomId} | Одна комната |
| GET, POST | /api/rooms/{roomId}/zones | Зоны комнаты |
| GET | /api/rooms/{roomId}/zones/{zoneId} | Одна зона |
| POST | /api/tasks | Создать задачу |
| GET | /api/tasks?date=YYYY-MM-DD | План на дату |
| GET | /api/tasks/{taskId} | Одна задача |
| PATCH | /api/tasks/{taskId}/complete | Выполнить задачу |
| GET, POST | /api/rules | Правила |
| GET | /api/rules/{ruleId} | Одно правило |
| POST | /api/plans/generate | Сгенерировать план |
| GET | /api/history?from=YYYY-MM-DD&to=YYYY-MM-DD&limit=50&offset=0 | История |
| GET | /api/statistics?from=YYYY-MM-DD&to=YYYY-MM-DD | Статистика |

from и to включительно, дни определяются по UTC. Без параметров история и статистика возвращаются за текущий день.
Статистика содержит completedTasks и scheduledMinutesCompleted: количество выполненных задач и сумму их оценочной длительности, а не измеренное время уборки.
limit допускает 1..100, offset — неотрицательное число.

Создание возвращает 201 и Location; успешное чтение и выполнение — 200.
Ошибки: 400 — валидация, 404 — объект отсутствует, 409 — конфликт, 503 — зависимость недоступна, 504 — таймаут, 500 — неожиданная ошибка.
Формат ошибки: `{"code":"NOT_FOUND","message":"..."}`.

## Корутины, события и транзакции

R2DBC и gRPC используют suspend-функции. Отправка outbox и обработка Kafka работают в управляемых фоновых корутинах.
Kafka poll выполняется в IO-контексте. В обработчиках запросов нет runBlocking.
Завершение задачи и создание TaskCompleted в outbox выполняются в одной транзакции.
При недоступности Kafka выполнение задачи остаётся сохранённым, событие ожидает отправки.
Отправка повторяется с задержкой; после подтверждения Kafka outbox помечается отправленным.
После сбоя между отправкой и отметкой возможна повторная доставка.
История защищена уникальными event_id и task_id; offset подтверждается после сохранения.
Невалидные события отправляются в task-completed-dlq, после чего обработка продолжается.
История и статистика обновляются асинхронно, с небольшой задержкой.
Генерация плана выполняется в одной транзакции с блокировкой конкурентного планирования.
Обновление PLANNED → DONE условное: только один конкурентный запрос может успешно выполнить задачу.

gRPC-проверка зоны имеет deadline на попытку и ограниченное число попыток только для UNAVAILABLE.
NOT_FOUND и ошибки валидации не повторяются. Таймаут преобразуется в 504, недоступность — в 503.
На остановке сервис прекращает приём запросов, ждёт активные запросы, отменяет фоновые задачи и закрывает клиенты и пул БД.
Compose предоставляет 35 секунд на остановку. Неотправленные события остаются в БД для следующего запуска.

## Конфигурация

Все значения окружения передаются через Compose. Значения по умолчанию предназначены для локальной лабораторной.
Для другого окружения задайте .env, который не добавляется в Git.

| Переменная | Назначение |
|---|---|
| PORT | Внешний REST-порт, по умолчанию 8080 |
| POSTGRES_PASSWORD | Пароль администратора локальной БД |
| HOME_DB_PASSWORD, CLEANING_DB_PASSWORD, HISTORY_DB_PASSWORD | Раздельные пароли сервисов |
| GRPC_TIMEOUT_MS | Deadline одной gRPC-попытки, 1200 мс |
| GRPC_ATTEMPTS | Максимальное число попыток проверки зоны, 2 |

Compose передаёт сервисам DATABASE_URL в формате r2dbc, DATABASE_USER, DATABASE_PASSWORD, HOME_GRPC_TARGET,
KAFKA_BOOTSTRAP_SERVERS, TASK_COMPLETED_TOPIC и TASK_COMPLETED_DLQ.
Диагностические порты доступны только локально: сервисы 8081–8083, PostgreSQL 5433, Kafka 9094.

## Тесты и стиль

```powershell
.\gradlew.bat test
.\gradlew.bat ktlintFormat
.\gradlew.bat build ktlintCheck
.\gradlew.bat integrationTest
```

integrationTest требует запущенный Docker Desktop и предварительно собранные образы (`docker compose build`).
Тесты поднимают отдельный Compose-проект с отдельными volume и портами 18080–18083, 15433 и 19094.
После завершения удаляются только данные этого временного тестового проекта. Рабочие базы не очищаются.
Основная сборка не запускает интеграционные тесты автоматически.

Проверяются правила планирования первой лабы, валидация, выполнение один раз, HTTP-ответы,
gRPC retry и deadline, сквозной сценарий с Kafka, недоступность home-service и Kafka,
восстановление, повторное событие, конкурентные запросы, rollback и dead-letter обработка.
KtLint подключён к каждому Kotlin-модулю и входит в check/build; сгенерированный protobuf-код не форматируется.

## Ручная проверка

```powershell
$base = "http://localhost:8080"
$room = Invoke-RestMethod -Method Post "$base/api/rooms" -ContentType "application/json" -Body ('{"name":"Kitchen-' + [guid]::NewGuid().ToString() + '"}')
$zone = Invoke-RestMethod -Method Post "$base/api/rooms/$($room.id)/zones" -ContentType "application/json" -Body '{"name":"Table"}'
$body = @{zoneId=$zone.id; title="Wipe table"; plannedDate="2035-06-01"; estimatedMinutes=15} | ConvertTo-Json
$task = Invoke-RestMethod -Method Post "$base/api/tasks" -ContentType "application/json" -Body $body
Invoke-RestMethod -Method Patch "$base/api/tasks/$($task.id)/complete"
Invoke-RestMethod "$base/api/history"
Invoke-RestMethod "$base/api/statistics"
```

История использует дату фактического выполнения, даже если plannedDate задачи находится в будущем.
Комнаты, зоны и планирование продолжают сценарии первой лабы. История и статистика добавлены для обработки результатов через Kafka.
Пользователи, авторизация, AI и внешние календари в этот серверный сценарий не входят.
