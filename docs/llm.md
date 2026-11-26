# Настройка LLM

Backend вызывает Chat Completions через Spring AI. `AgentHarness` исполняет инструменты чтения и анализа кода, получает ответы модели и проверяет итоговый результат.

## DeepSeek в Docker

1. В [DeepSeek Platform](https://platform.deepseek.com/) создайте API-ключ и пополните баланс API.
2. Откройте Docker Desktop. В PowerShell из корня проекта выполните:

   ```powershell
   if (-not (Test-Path .env)) { Copy-Item .env.example .env }
   notepad .env
   ```

3. В `.env` измените `LLM_PROVIDER` и заполните `DEEPSEEK_API_KEY`. Модель и адрес можно оставить пустыми:

   ```dotenv
   LLM_PROVIDER=deepseek
   DEEPSEEK_API_KEY=ваш_ключ_DeepSeek
   LLM_MODEL=
   LLM_BASE_URL=
   ```

   Приложение выберет `deepseek-flash` и `https://api.deepseek.com`. Если раньше был настроен другой провайдер, проверьте, что старые значения `LLM_MODEL` и `LLM_BASE_URL` очищены. Ключ нужен только в локальном `.env`. Этот файл исключён из Git.

4. Пересоберите и запустите контейнеры:

   ```powershell
   docker compose up -d --build --wait
   Invoke-RestMethod http://127.0.0.1:3000/api/v1/info | Select-Object provider, model
   ```

   В ответе ожидаются `deepseek` и `deepseek-flash`. Этот запрос проверяет выбранный режим без расхода токенов.

5. Откройте http://127.0.0.1:3000. Нажмите «Подключить пример» и «Запустить исследование». При успешном ответе DeepSeek в новом запуске появятся вызовы инструментов и расход токенов. Используйте для исследования исходники, которые можно передавать внешнему провайдеру.

Поддерживаемые модели и цены приведены в [документации DeepSeek](https://api-docs.deepseek.com/quick_start/pricing/).

## DeepSeek без Docker

Установите `LLM_PROVIDER=deepseek` и `DEEPSEEK_API_KEY` в окружении процесса перед запуском `scripts/start-backend.ps1`. Обычный запуск Java не читает `.env`. Для демонстрационного режима выберите `LLM_PROVIDER=demo`.

## Альтернативный провайдер OpenAI

Запустите Docker Desktop. В PowerShell из корня проекта:

```powershell
.\scripts\configure-llm.ps1
```

Вставьте ключ в скрытый ввод и нажмите Enter. Скрипт:

- выполнит один небольшой **платный** запрос к OpenAI и проверит function calling;
- только после успешной проверки сохранит настройки в корневом `.env`, сохранив остальные параметры, включая пароль БД и порты;
- пересоздаст контейнеры при необходимости и дождётся готовности backend и frontend;
- проверит, что `/api/v1/info` сообщает `provider=openai` и выбранную модель.

Если политика PowerShell блокирует локальный скрипт, запустите его отдельным процессом:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\configure-llm.ps1
```

Ключ хранится в `.env` открытым текстом для локального Docker Compose. Файл исключён из Git; ключ передаётся только backend, не включается в образ и frontend. Не отправляйте `.env` вместе с исходниками и не вставляйте ключ в чат или команду терминала.

Для проверки и сохранения без Docker: `.\scripts\configure-llm.ps1 -NoStart`. Для другой совместимой модели: `.\scripts\configure-llm.ps1 -Model <model-id>`; совместимость необходимо проверить отдельно.

## Ошибки DeepSeek

| Код | Что проверить |
|---|---|
| 401 | Правильность и актуальность API-ключа |
| 402 | Баланс API |
| 429 | Частоту запросов |
| Нет HTTP-кода | Сетевой доступ backend к `api.deepseek.com` |
