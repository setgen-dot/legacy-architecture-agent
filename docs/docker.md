# Запуск приложения в Docker

Требуются Docker Desktop с Linux Engine и Docker Compose v2. Команды выполняются из корня `legacy-architecture-agent`.

## Запуск и проверка

```powershell
docker compose up -d --build --wait --wait-timeout 240
docker compose ps
```

| Сервис | Адрес | Назначение |
|---|---|---|
| Frontend | http://127.0.0.1:3000 | Nginx, интерфейс React и прокси `/api` |
| Backend | http://127.0.0.1:8080 | Spring Boot API |
| PostgreSQL | `database:5432` внутри Compose | База `legacy_architecture` |

PostgreSQL не публикует порт на хосте. Порты интерфейса и API доступны только с локального компьютера. Другие локальные порты можно задать переменными `FRONTEND_PORT` и `BACKEND_PORT` в `.env`, например `FRONTEND_PORT=3001`.

Проверки готовности:

```powershell
Invoke-RestMethod http://127.0.0.1:8080/actuator/health
Invoke-RestMethod http://127.0.0.1:3000/api/v1/info
```

У всех трёх контейнеров есть healthcheck. Backend запускается после готовности БД, frontend — после готовности backend. Dockerfile используют отдельные этапы сборки и запуска: Maven/JDK → JRE для backend, Node/pnpm → Nginx для frontend. Backend работает от UID 10001. Установленный в образе `curl` используется для проверки Spring Actuator.

## Проекты и данные

Каталог `backend/sample-projects` подключается в backend как `/app/sample-projects` только для чтения. На странице проектов указывайте относительный путь к каталогу, например `demo-monolith`.

Постоянные данные находятся в именованных томах:

- `postgres-data` — проекты, запуски, журнал и результаты;
- `snapshots` — снимки исходников и SHA-256-манифесты.

Физические имена томов имеют префикс `legacy-architecture-agent_`. Обычная остановка контейнеров сохраняет данные.

## Модель

Без API-ключа приложение работает в режиме `demo`. Для подключения OpenAI запустите:

```powershell
.\scripts\configure-llm.ps1
```

Скрипт проверит ключ небольшим платным запросом к модели, настроит `.env`, перезапустит backend и frontend и проверит выбранный режим. Подробная инструкция получения ключа: [llm.md](llm.md).

Ключ API передаётся только backend. Он не включается во frontend, Dockerfile или контекст сборки. Файлы локального окружения исключены через `.dockerignore`. Корневой `.env` не входит в Git.

## Управление

```powershell
# Журнал приложения
docker compose logs -f backend frontend

# Остановка с сохранением контейнеров и данных
docker compose stop

# Запуск остановленных контейнеров
docker compose start --wait

# Пересборка после изменения исходников
docker compose up -d --build --wait

# Удаление контейнеров и сети с сохранением томов
docker compose down
```

Команда `docker compose down -v` удаляет постоянные тома и данные. Для обычной остановки она не нужна.

Если контейнер не готов, изучите `docker compose ps` и `docker compose logs --tail=100 <service>`. Образы собираются из исходников; первая сборка требует загрузки зависимостей Maven, pnpm и базовых образов.
