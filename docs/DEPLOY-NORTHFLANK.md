# Bonds на Northflank + Upstash + Cloudflare

| Что | Где |
|---|---|
| Backend (Dockerfile из этого репозитория) | Northflank, регион Europe - West (London): Frankfurt только на платном тарифе |
| PostgreSQL | Northflank addon |
| Redis (коды входа, лимиты попыток) | Upstash |
| Фото, видео, голосовые | Cloudflare R2 |
| Звонки (TURN) | Cloudflare Realtime TURN |

Профиль Spring: `cloud` (`src/main/resources/application-cloud.properties`).
Запускать **ровно один** экземпляр backend: WebSocket-брокер живёт в памяти процесса.

## 0. Адрес сервера

`bonds-app.duckdns.org` к Northflank не подключить: ему нужны CNAME и отдельная TXT-запись для
проверки, а DuckDNS управляет только IP-адресом и одной TXT-записью. Варианты:

- **Свой домен** (рекомендуется), например `api.<домен>`: при следующем переезде приложение менять не придётся.
- **Бесплатный адрес** `*.code.run` от Northflank: при смене хостинга снова понадобится обновление приложения.

В обоих случаях нужна **новая версия в Google Play** с новым адресом (шаг 6).

## 1. Cloudflare

**R2:** создать bucket `messenger-files` (location hint: Europe, публичный доступ не включать) →
Manage API tokens → токен **Object Read & Write** только для этого bucket.
Записать Account ID, Access Key ID, Secret Access Key.

**TURN:** Realtime → TURN → создать ключ. Записать Key ID и API token.

## 2. Upstash

Создать Redis-базу в Европе и скопировать адрес для TCP-клиента. Он должен начинаться с **`rediss://`** (две s, TLS).

## 3. Northflank

1. Использовать готовый проект Default (на бесплатном тарифе он один), регион Europe - West (London).
2. Addon → PostgreSQL 15 или новее. Публичный доступ не нужен.
3. Service → **Combined** (сборка + деплой): этот репозиторий, ветка `deploy/northflank` (после слияния - `main`), сборка по `/Dockerfile`.
   - Порт `8080`, HTTP, публичный.
   - План **nf-compute-20** (0,2 ядра, 512 МБ): больше на бесплатном тарифе не дают. Экземпляров: 1.
     Настройки `JAVA_TOOL_OPTIONS` ниже подобраны под него, без них старт в тесте занимал 128 секунд вместо 40.
   - Health check: TCP на порт 8080, начальная задержка 120 секунд.
4. Secret file: содержимое ключа Firebase, путь `/run/secrets/firebase-credentials.json`.
5. Переменные окружения (runtime):

| Переменная | Значение |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `cloud` |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=45 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -Xss512k` |
| `PUBLIC_URL` | `https://<адрес backend>`, без `/` в конце |
| `DB_HOST`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | со страницы Connection details у addon |
| `DB_PORT` | если не 5432 |
| `DB_SSLMODE` | `require`, если у addon включён TLS |
| `REDIS_URL` | `rediss://…` из Upstash |
| `R2_ENDPOINT` | `https://<ACCOUNT_ID>.r2.cloudflarestorage.com` |
| `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY` | из шага 1 |
| `CLOUDFLARE_TURN_KEY_ID`, `CLOUDFLARE_TURN_API_TOKEN` | из шага 1 |
| `JWT_SECRET` | случайная строка от 64 символов |
| `GMAIL_CLIENT_ID`, `GMAIL_CLIENT_SECRET`, `GMAIL_REFRESH_TOKEN`, `GMAIL_SENDER_EMAIL` | прежние |
| `REVIEW_LOGIN_CODE` | необязательно: постоянный код из 6 цифр для аккаунта проверяющих `googlereview`; тот же код указать в Play Console → Учётные данные. Удалить переменную - выключить |

Если обязательной переменной нет, приложение не запустится и назовёт её в логе.

После этого Northflank сам собирает и выкатывает каждый push в выбранную ветку. GitHub Actions (`ci.yml`) только гоняет тесты.

## 4. Свой домен (если выбран)

Northflank → Domains → Add domain: добавить у регистратора показанные TXT и CNAME, затем привязать
поддомен к порту 8080 сервиса. Если DNS в Cloudflare, на время проверки отключить проксирование (серое облако).

## 5. Данные

**С нуля:** таблицы создадутся сами. Зарегистрироваться в приложении, затем один раз выдать себе права:

```sql
UPDATE users SET approved = true, is_superadmin = true WHERE username = '<логин>';
```

**Из бэкапа:**
1. Остановить backend, на странице Backups у addon выбрать Import и загрузить дамп. **Импорт стирает текущую базу addon.**
   После импорта проверить `DB_NAME`: имя базы может быть из дампа.
2. Загрузить файлы MinIO в bucket R2, сохранив папки `images/`, `avatars/`, `voice/`, `videos/`, `files/`.
   Копия папки `/data` самого MinIO не подходит как есть: сначала поднять на ней локальный MinIO и выгрузить через `mc mirror`.
3. Заменить старый адрес в ссылках:

```sql
UPDATE messages SET media_url  = replace(media_url,  'https://bonds-app.duckdns.org/media/', '<PUBLIC_URL>/media/');
UPDATE users    SET avatar_url = replace(avatar_url, 'https://bonds-app.duckdns.org/media/', '<PUBLIC_URL>/media/');
```

## 6. Мобильное приложение

В `family-messenger-mobile` собрать production-версию с `EXPO_PUBLIC_SERVER_URL=<PUBLIC_URL>` и выложить в Google Play.
Политику конфиденциальности дополнить новыми обработчиками данных: Northflank, Upstash, Cloudflare.

## 7. Проверка

- `<PUBLIC_URL>/ws/info` отвечает JSON.
- Вход с кодом из письма, сообщение, фото, видео, голосовое, push.
- Звонок между Wi-Fi и мобильным интернетом: так проверяется TURN.

## 8. Резервные копии базы

- Расписание addon `bonds-db`: дамп каждое воскресенье в 00:00 UTC, хранится 120 дней.
  Ежедневные копии на бесплатном тарифе Northflank недоступны.
- Внеплановая копия (например, перед обновлением): addon → Backups → Create backup → **Native backup (dump)**.
- Восстановление: остановить backend, на странице Backups нажать Restore у нужной копии, затем запустить backend.
  **Восстановление заменяет текущие данные**, поэтому сначала сделать внеплановую копию.
- Копии лежат у самого Northflank. Раз в месяц стоит скачивать одну на свой компьютер.
  В ней личная переписка: не класть её в репозиторий.
- Файлы (фото, видео, голосовые) хранятся в R2 и в эти копии не входят.
