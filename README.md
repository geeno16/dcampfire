# Костёр

Android-приложение, в котором можно создавать и находить костры и общаться с их участниками в чате.

## Установка

Скачайте APK из [последнего релиза](https://github.com/geeno16/dcampfire/releases/latest) и откройте его на устройстве с Android 8.0 или новее.

## Разработка

Запустите Docker и установите `APP_ENV=dev` в корневом `.env`.

- Для бэкенда откройте корень проекта в VS Code и выполните `Dev Containers: Reopen in Container`. API будет доступен на `localhost:8000`.
- Для Android откройте папку `android` в Android Studio и запустите конфигурацию **Костёр + бэк**. Gradle поднимет локальный API на порту `8001`.

## Сборка APK

В корневом `.env` задайте `APP_ENV=prod` и укажите публичный HTTPS-адрес API в `API_BASE_URL`. Gradle читает настройки подписи из `~/.config/dcampfire/signing.properties`.

```bash
cd android
./gradlew :app:assembleRelease
```

Готовый APK лежит в `android/app/build/outputs/apk/release/app-release.apk`.

## Модерация

Задайте `MODERATOR_EMAIL` в `.env` сервера и подтвердите эту почту в аккаунте «Костра». В Swagger (`/docs`) получите токен через `/api/v1/auth/login` и используйте его в **Authorize**. Очередь жалоб доступна через `GET /api/v1/moderation/queue`. Решение принимается через `POST /api/v1/moderation/queue/{report_id}/review`.

Публичные правила и политика доступны на `/rules` и `/privacy`.
