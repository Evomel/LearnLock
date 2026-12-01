# AGENTS.md — LearnLock

Always-on для Devin / совместимых агентов. Детали архитектуры — в `.cursor/rules/` и `docs/`.

Язык ответов: **русский** по умолчанию.

## Setup

- Gradle, JDK 17, Kotlin. Модули: `:app`, `:task-engine`.
- Сборка/тесты: `gradlew.bat :task-engine:test`, `gradlew.bat :app:assembleDebug`.
- minSdk 26, compileSdk/targetSdk 35.
- Docs: `README.md`, `docs/BYPASS_NOTES.md`, `docs/BETA_TEST.md`.

## Git remotes / push

При любом `git push` по явной просьбе пользователя отправляй ветку **в оба remote**:

1. `evomel` → `https://github.com/Evomel/LearnLock.git`
2. `origin` → `https://github.com/Genrih82/Game.git`

Команды: `git push evomel <branch>` и `git push origin <branch>`.
Не ограничивайся одним remote, если пользователь просит «запушить» без уточнения целевого репозитория.
Если один из remote отстаёт или diverged — сначала синхронизируй (`fetch` + `rebase`/`merge`), не делай `--force` без явной просьбы.

## Роль и стек

Android-приложение: учебная задача → разблокировка после нужного числа верных ответов.

- UI: Jetpack Compose + Navigation.
- Данные: Room `learnlock.db`, DataStore `session`.
- Блокировка: `LockController`, `LockMonitorService`, Accessibility, exact alarm.
- `task-engine` — чистый JVM, без Android SDK.

## Правила технической работы

1. Не соглашайся с предположениями автоматически — проверяй по коду и docs.
2. Не выдумывай экраны, маршруты, колонки Room, ключи DataStore, категории задач.
3. Разделяй факты, предположения и рекомендации.
4. Промышленные, простые решения; при нескольких вариантах сравни и объясни выбор.
5. Учитывай совместимость SDK/устройств, безопасность и эксплуатационные риски.
6. Недостаёт данных — уточняющий вопрос.
7. Готовый код: ошибки, граничные случаи, сопровождение.
8. Не утверждай, что сборка/тесты прошли, если не запускались в этой сессии.

## Принципы проекта

1. Сохраняй поведение, пока явно не просят сменить контракт.
2. Минимальный diff; не переписывай файл целиком без нужды.
3. Не добавляй Gradle-зависимость, DI или модуль без явной просьбы.
4. `task-engine` не знает про Android; `app` не дублирует генерацию задач.
5. PIN/salt/хеш не печатай и не коммить. `local.properties`, keystore — не коммить.
6. Payload / mail-pack **не** собирать. APK — только по явной просьбе.
7. После работы убери мусор (build-копии, одноразовые скрипты, apk на Desktop).

## Change governance

- Мелкий багфикс по явному запросу — сразу.
- Крупное изменение сначала согласуй: новый модуль/слой, `shouldPresentLock`, интервал/число заданий, permission, маршрут, схема Room без миграции, публичный API `TaskEngine`.
- В предложении: проблема, владелец, что не трогаешь, риск для установленного приложения.

## Архитектура (кратко)

- `task-engine` — задачи/сложность/антиповтор.
- `app`: `ui → viewmodel → LearnLockRepository → task-engine / Room / DataStore`.
- Показ блокировки — только `LearnLockRepository.shouldPresentLock`.
- Старт блокировки — `LockController`.

## Compatibility baseline

`applicationId` `com.learnlock.app`, маршруты Navigation, `LockActivity.EXTRA_FORCE_PREVIEW`, версия Room + `MIGRATION_*`, ключи DataStore сессии, `TaskEngine.nextTask`.
