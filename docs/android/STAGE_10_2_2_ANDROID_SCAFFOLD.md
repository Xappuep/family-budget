# Этап 10.2.2 — Создание базового Android-проекта

**Статус:** **DONE** (приёмка владельцем **03.12.2026**)
**Дата работ / приёмки:** 03.12.2026
**Базовый коммит (main):** `5d38a685df389896e089d86f3e8834173ee30b7d`
**Pages allowlist commit:** `050c9e0fcce722cb1cee8569da92207d9ddf6204`
**Успешный Pages deployment:** https://github.com/Xappuep/family-budget/actions/runs/47206049882
**R11:** **CLOSED** (04.12.2026) после успешного Actions deploy и проверки PWA URL

---

## 1. Цель

Создать самостоятельный Gradle Android-проект в `android/` с утверждённой матрицей 10.2.1, Compose App Shell, темами через DataStore, правилами Auto Backup, OSS notices и подготовкой Pages allowlist (без переключения publishing source).

Не входит: SQLCipher DB (10.2.3), финансовые таблицы (10.2.4), импорт JSON, лицензирование, production signing, изменение PWA.

---

## 2. Структура проекта

```
android/
  settings.gradle.kts
  build.gradle.kts
  gradle.properties
  gradlew / gradlew.bat
  gradle/wrapper/
  gradle/libs.versions.toml
  app/
    build.gradle.kts
    proguard-rules.pro
    src/main/
      AndroidManifest.xml
      assets/open_source_licenses.txt
      java/com/xappuep/familybudget/
        FamilyBudgetApp.kt
        MainActivity.kt
        ui/                 FamilyBudgetAppShell.kt
        ui/theme/           Color, Type, Theme
        ui/navigation/      AppDestination
        ui/screens/         Home/Operations/Goals/More/Licenses stubs
        domain/             .gitkeep (заготовка)
        data/preferences/   ThemeMode + ThemePreferencesRepository (DataStore)
        data/finance/       .gitkeep
        data/migration/     .gitkeep
        data/license/       .gitkeep
        data/backup/        .gitkeep
      res/...               strings (RU), themes, backup/dataExtraction XML, launcher
    src/test/...            ThemeModeTest, ThemePreferencesRepositoryTest
```

Один app-модуль; логическое разделение UI / Domain / Data. Многомодульность не вводилась.

---

## 3. Утверждённые и фактические версии

| Компонент | Утверждено 10.2.1 | Фактически в `android/` |
|-----------|-------------------|-------------------------|
| JDK Temurin | 17.0.20 | 17.0.20 (локальный `JAVA_HOME`) |
| Gradle Wrapper | 8.11.1 | 8.11.1 |
| AGP | 8.10.1 | 8.10.1 |
| Kotlin / Compose Compiler | 2.2.10 | 2.2.10 |
| KSP | 2.2.10-2.0.2 | 2.2.10-2.0.2 |
| Compose BOM | 2025.10.01 | 2025.10.01 → UI **1.9.4**, Material3 **1.4.0** |
| Room | 2.6.1 + `room.generateKotlin=true` | да |
| SQLCipher CE | 4.21.0 | 4.21.0 (зависимость объявлена; DB **не** создаётся) |
| AndroidX SQLite | 2.7.0 | **resolved 2.7.0** (`dependencyInsight`) |
| DataStore | 1.1.1 | 1.1.1 |
| Coroutines | 1.10.1 | 1.10.1 |
| Lifecycle | declared/aligned **2.9.4** | **resolved 2.9.4** (явное выравнивание каталога) |
| Activity Compose | 1.9.3 | 1.9.3 |
| core-ktx | (доп.) | 1.15.0 |
| min / target / compile | 26 / 35 / 36 | 26 / 35 / 36 |
| applicationId / namespace | com.xappuep.familybudget | да |
| versionName / versionCode | 0.1.0 / 1 | да (тех. версия, не PWA 8.2) |
| Gradle JVM | `-Xmx4096m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8` | `gradle.properties` |

### Lifecycle — решение

В probe 10.2.1 direct был 2.8.7, resolved — 2.9.4 (Compose/BOM). В основном проекте Lifecycle **явно** зафиксирован на **2.9.4** в Version Catalog, чтобы каталог совпадал с проверенным resolved. Остальные pins матрицы не менялись.

### androidx.sqlite — dependencyInsight

Room 2.6.1 запрашивает sqlite 2.4.0; принудительное выравнивание каталогом → **2.7.0** для `androidx.sqlite:sqlite` / `sqlite-framework` (согласовано с SQLCipher CE 4.21.0).

---

## 4. Классификация предупреждений Lint (probe 10.2.1)

Источник: `F:\1\Cursor\fb-stack-probe-10-2-1` → `lintDebug` **0 errors / 14 warnings / 1 hint**.

| # | ID | Причина | Критичность | К основному проекту | Действие |
|---|----|---------|-------------|---------------------|----------|
| 1 | OldTargetApi | targetSdk 35 < latest | Низкая | Да | **Сохранить** — утверждён targetSdk 35 |
| 2 | AndroidGradlePluginVersion | Gradle 8.11.1 < newest | Низкая | Да | **Сохранить** — pin матрицы |
| 3–11 | GradleDependency (×9) | activity/lifecycle/datastore/room/sqlite/room-testing newer available | Низкая | Да | **Сохранить** — не менять pins без обоснования |
| 12 | DataExtractionRules | allowBackup без dataExtractionRules | **Средняя (корректность backup)** | Да | **Устранено** в `android/`: `dataExtractionRules` + `fullBackupContent` |
| 13 | UnusedResources | probe `app_name` unused | Низкая | Нет (артефакт probe) | N/A |
| 14 | MissingApplicationIcon | нет icon | Средняя (UX) | Да | **Устранено** — adaptive icon |
| H1 | KtxExtensionAvailable | sqlite без -ktx | Низкая/hint | Опционально | **Отложено** — API sqlite-ktx не требуется на 10.2.2 |

Lint **не** отключался. Baseline / массовый suppress **не** применялись.

### Lint основного проекта

`lintDebug` и повторный `lintRelease` (03.12.2026, после фикса system bars, без новой пересборки APK): **0 errors, 18 warnings**.

| # | ID | Что | Критичность | Решение |
|---|----|-----|-------------|---------|
| 1 | OldTargetApi | targetSdk 35 | Низкая | **Сохранить** — утверждённая матрица |
| 2 | AndroidGradlePluginVersion | Gradle 8.11.1 < newest | Низкая | **Сохранить** — pin 10.2.1 |
| 3 | AndroidGradlePluginVersion | AGP 8.10.1 < newest | Низкая | **Сохранить** — pin 10.2.1 |
| 4 | GradleDependency | compose-bom 2025.10.01 | Низкая | **Сохранить** |
| 5–8 | GradleDependency | room-* 2.6.1 (×4) | Низкая | **Сохранить** |
| 9 | GradleDependency | sqlite 2.7.0 | Низкая | **Сохранить** |
| 10 | GradleDependency | datastore 1.1.1 | Низкая | **Сохранить** |
| 11–13 | GradleDependency | lifecycle-* 2.9.4 (×3) | Низкая | **Сохранить** |
| 14 | GradleDependency | activity-compose 1.9.3 | Низкая | **Сохранить** |
| 15 | GradleDependency | core-ktx 1.15.0 | Низкая | **Сохранить** (доп. зависимость каталога) |
| 16 | GradleDependency | androidx.test junit 1.2.1 | Низкая | **Сохранить** (test-only) |
| 17 | GradleDependency | espresso 3.6.1 | Низкая | **Сохранить** (test-only) |
| 18 | ObsoleteSdkInt | `mipmap-anydpi-v26` | Низкая | **Сохранить** — `mipmap-anydpi` ломает AAPT adaptive icon |

Предупреждений безопасности/корректности в текущем lint **нет** (probe `DataExtractionRules` / `MissingApplicationIcon` устранены ранее). Lint не отключался; baseline/suppress не применялись.

---

## 5. Интерфейс (Compose App Shell)

- Название: **Семейный бюджет**
- Верхняя панель (TopAppBar)
- Нижняя навигация: **Главная | Операции | + | Цели | Ещё** (+ через FAB; не создаёт финансовых записей — диалог-заглушка)
- Переключение экранов; Back: закрытие лицензий/диалога → возврат на Главную с вторичных вкладок
- `enableEdgeToEdge` + `WindowInsets.safeDrawing`
- Русский UI; заглушки явно помечают, что финансы ещё не реализованы
- Темы: системная / светлая / тёмная; выбор в «Ещё»; persist через DataStore `ui_theme_prefs`
- Экран OSS notices из `assets/open_source_licenses.txt`
- Окончательный дизайн **не** утверждался

---

## 6. Auto Backup / data extraction

Manifest:

- `android:allowBackup="false"`
- `android:fullBackupContent="@xml/backup_rules"` (наследие pre-12)
- `android:dataExtractionRules="@xml/data_extraction_rules"` (Android 12+)

Правила: exclude root/file/database/sharedpref/external/device_file для cloud-backup и device-transfer. Покрывает будущие: финансовая БД, DEK, Installation ID, лицензии, habits, чувствительные prefs. minSdk 26 / targetSdk 35 учтены (оба механизма указаны).

---

## 7. Permissions

В манифесте **нет** заявлений `INTERNET`, микрофона, уведомлений, контактов, геолокации, storage, hardware IDs.

В APK badging присутствует только автогенерируемое AndroidX:

- `com.xappuep.familybudget.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (не dangerous)

Аналитика / Firebase / Crashlytics / сторонние серверы **не** подключены.

---

## 8. OSS notices

`android/app/src/main/assets/open_source_licenses.txt` — SQLCipher CE BSD-атрибуция (полный текст условий ZETETIC), AndroidX/Kotlin Apache-2.0, SQLite public domain. Commercial SQLCipher **не** используется. K1 / owner grant / production keys **не** создавались.

---

## 9. Сборки и тесты

Выполнено из `android/`:

| Задача | Результат |
|--------|-----------|
| dependency resolution / `:app:dependencies` | OK |
| dependencyInsight `androidx.sqlite` | → 2.7.0 |
| dependencyInsight Lifecycle | → 2.9.4 |
| checkDebugAarMetadata / checkReleaseAarMetadata | OK |
| assembleDebug | OK |
| assembleRelease | OK (`minifyEnabled=true`, `shrinkResources=true`, R8) |
| testDebugUnitTest | **3 tests, 0 fail** |
| lintDebug | 0 errors / 18 warnings |
| lintRelease | 0 errors / 18 warnings (повторно подтверждено 03.12.2026) |

Release signing: **временный** `signingConfig = debug` только для локальной проверки R8. **Не** production key.

SQLCipher DB **не** объявляется подтверждённой — только наличие зависимости и успешная сборка.

### APK (итоговая сборка после фикса контраста system bars)

| | Debug | Release |
|--|-------|---------|
| Path | `F:\1\Cursor\family-budget\family-budget\android\app\build\outputs\apk\debug\app-debug.apk` | `F:\1\Cursor\family-budget\family-budget\android\app\build\outputs\apk\release\app-release.apk` |
| Size | 27 247 027 bytes (~25.98 MB) | 8 896 091 bytes (~8.48 MB) |
| SHA-256 | `9FF13612DAA29333896261D7ACF53965993BD1983E47A7A6A8892DB080B3F944` | `05087EFDD41A05216D7194905D502817BB1EB53C8416984A9FC54CF22B8600F5` |

native-code: arm64-v8a, armeabi-v7a, x86, x86_64 (SQLCipher .so).

Повторная проверка после фикса: `assembleDebug` / `assembleRelease` / `testDebugUnitTest` (3/0) / `lintDebug` (0 errors / 18 warnings) — OK.

---

## 10. Пользовательские проверки владельцем

Результаты **не смешиваются**: BlueStacks и Redmi — отдельные прогоны.

### 10.1 BlueStacks (ПК) — PASS 14/14 (03.12.2026)

Среда: **BlueStacks на ПК** (не физический Redmi).

1. Установка APK
2. Иконка
3. Название приложения
4. Запуск
5. Нижняя навигация
6. Системная кнопка «Назад»
7. Светлая тема
8. Тёмная тема
9. Системная тема
10. Сохранение темы после перезапуска
11. Системные отступы
12. Работа без интернета
13. Отсутствие неожиданных запросов разрешений
14. Работоспособность PWA и сохранность финансовых данных

### 10.2 Redmi Note 10 Pro — PASS 10/10 (03.12.2026)

Среда: **физический Redmi Note 10 Pro**. Проверка выполнена на итоговом APK после фикса контраста system bars. Повторная пересборка/переустановка после этой приёмки **не** требовалась (код после проверки не менялся).

1. Установка и запуск приложения
2. Иконка и название
3. Нижняя навигация и кнопка «Назад»
4. Светлая, тёмная и системная темы
5. Сохранение темы после перезапуска
6. Читаемость часов и системных значков во всех темах
7. Отсутствие наложения интерфейса на системные панели
8. Работа без интернета
9. Отсутствие лишних запросов разрешений
10. Действующая PWA и её финансовые данные сохранены

### 10.3 Подтверждения владельца

| Утверждение | Статус |
|-------------|--------|
| Пользовательская проверка BlueStacks | **PASS, 14/14** |
| Физическая проверка Redmi Note 10 Pro | **PASS, 10/10** |
| Исправление контрастности системных панелей | **Подтверждено владельцем** (п.6 Redmi) |
| Сохранность данных действующей PWA | **Подтверждена владельцем** (п.14 BlueStacks и п.10 Redmi) |

### 10.4 Исправление контраста системных панелей

**Дефект (обнаружен на скрине BlueStacks):** в тёмной теме приложения значки status bar почти сливались с фоном, если системная тема оставалась светлой — appearance панелей следовал OS, а не `ThemeMode`.

**Исправление:** в `FamilyBudgetTheme` через `WindowInsetsController`:
- тёмная тема приложения → светлые значки status/navigation bar;
- светлая → тёмные значки;
- системная → по фактическому `darkTheme`.

**Подтверждение:** владелец на Redmi (п.6) — читаемость часов и системных значков во всех темах. Окончательный дизайн **не** перерабатывался.

### 10.5 Замечания дизайна → этап 10.4

На 10.2.2 **не** выполнялись (перенесены в `ANDROID_ROADMAP.md` §10.4):

- компактность информационных карточек;
- расположение кнопки добавления операции;
- индивидуальная цветовая гамма;
- компоновка главного экрана.

### 10.6 Merged Manifest (release)

Источник: `android/app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml`.

Проверено:

- `package` / applicationId: `com.xappuep.familybudget`; versionName `0.1.0` / versionCode `1`;
- `minSdkVersion=26`, `targetSdkVersion=35`;
- `allowBackup="false"`;
- `dataExtractionRules` + `fullBackupContent` присутствуют;
- **нет** `INTERNET`, микрофона, уведомлений, контактов, геолокации, storage, hardware ID permissions;
- единственное permission: signature-level `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (AndroidX);
- launcher Activity `MainActivity` exported=true;
- транзитивные компоненты AndroidX (startup, Room MultiInstanceInvalidationService exported=false, ProfileInstallReceiver с `DUMP`) — без опасных пользовательских разрешений.

---

## 11. GitHub Pages — риск R11

### Фактический publishing source (подтверждено)

- Репозиторий: **public** (решение владельца: остаётся публичным до успешного 10.14 и окончательного переноса финансовых данных в Android; возврат к private — только отдельным решением).
- Pages `build_type`: **workflow** (GitHub Actions).
- URL: https://xappuep.github.io/family-budget/
- Workflow: `Deploy PWA to GitHub Pages (allowlist)` (`workflow_dispatch` + `push` на `main`).
- Успешный run: https://github.com/Xappuep/family-budget/actions/runs/47206049882 — build SUCCESS, deploy SUCCESS (commit `050c9e0`).

### Механизм

- Allowlist: `scripts/pages-allowlist.txt` (36 файлов = index + APP_SHELL JS/CSS + manifest + SW + icons + `.nojekyll`)
- Build: `scripts/build-pages-artifact.mjs` → `.pages-artifact/` (только allowlist, без копии всего репо)
- Verify: `scripts/verify-pages-artifact.mjs`

### Локальная проверка артефакта (в т.ч. при наличии `android/` в рабочем дереве)

```text
Built 36 files into .pages-artifact
OK: 36 files match allowlist; no forbidden paths.
```

Повтор после появления `android/`: состав и SHA-256 публикуемых файлов не изменились. На живом сайте `/android/`, docs и plan → **404**.

### Процедура безопасной публикации Pages (выполнять только по отдельному решению владельца)

**Сейчас не выполнять** (в рамках 10.2.2 source не переключается, deploy не запускается, push не делается).

#### A. Подготовка (можно локально, без смены source)

1. Сохранить контрольные значения: PWA URL, origin, SW scope, `APP_DISPLAY_VERSION 8.2`, `RELEASE 20260809-3`, что IndexedDB пользователей на месте.
2. Зафиксировать **текущий** publishing source в GitHub → Settings → Pages (скрин / запись branch+folder или Actions).
3. Локально: `node scripts/build-pages-artifact.mjs` → `node scripts/verify-pages-artifact.mjs` — ожидать OK, 36 файлов, без `android/`/apk/secrets.
4. Убедиться, что в репозиторий попадут workflow + scripts **до** смены source (отдельный согласованный commit/push — не часть этой сессии).

#### B. Cutover

5. Settings → Pages → Source: **GitHub Actions**.
6. Actions → workflow `Deploy PWA to GitHub Pages (allowlist)` → **Run workflow** (`workflow_dispatch` only; `push` всё ещё закомментирован).
7. Дождаться успешного `upload-pages-artifact` + `deploy-pages`.
8. Проверить прод-сайт: shell, иконки, SW scope, версия 8.2, offline shell, IndexedDB без сброса, отсутствие android-артефактов в выдаче.

#### C. Закрепление и откат

9. Только после успешной проверки — раскомментировать `on.push` для `main` в workflow (отдельным изменением).
10. **Rollback:** вернуть Pages Source на прежний (branch `/` или `/docs`); при необходимости отключить workflow; **не** очищать браузерные данные пользователей и **не** требовать переустановки PWA.
11. Закрытие **R11** — только после практического подтверждения нового deployment.

**Важно:** исключение файлов из Pages ≠ приватность в публичном GitHub-репозитории.

**R11 CLOSED** после успешного deployment, доступности PWA по прежнему URL, SW scope `./`, RELEASE `20260809-3`, APP_DISPLAY_VERSION `8.2`, отсутствия android в Pages, и подтверждения владельцем сохранности финансовых данных PWA.

---

## 12. Git / секреты

Обновлены `.gitignore` (корень + `android/`): `.gradle`, `build`, `local.properties`, apk/aab, keystore, signing props, `.pages-artifact`, review-pack.zip. Правила `.local-secrets/` сохранены. Gradle Wrapper включён в дерево проекта. Секреты PWA в Android **не** копировались.

---

## 13. Регрессия PWA

`npm test` из корня: **138 pass / 0 fail**.
Исходники PWA / SW / License Manager / K1 / financial calc **не** изменялись.
Сохранность финансовых данных действующей PWA **подтверждена владельцем** (BlueStacks п.14 и Redmi п.10).

---

## 14. Риски после приёмки 10.2.2

| ID | Статус |
|----|--------|
| **R11** | **CLOSED** (04.12.2026) — Actions Pages allowlist deploy подтверждён |
| **R24** | **OPEN** — SQLCipher runtime/Keystore/16KB → 10.2.3+ |
| **R5, R6, R27, R18, R12** | **OPEN** |

| Проверка | Результат |
|----------|-----------|
| BlueStacks | **PASS 14/14** |
| Redmi Note 10 Pro | **PASS 10/10** |
| Контраст system bars | Подтверждён на Redmi |
| Данные PWA после Pages deploy | Подтверждены владельцем |
| Android unit tests | **3 pass / 0 fail** |
| lintDebug / lintRelease | **0 errors / 18 warnings** |
| npm test | **138 pass / 0 fail** |

---

## 15. Публичность репозитория

Решение владельца: репозиторий остаётся **публичным** до успешного завершения **10.14** и окончательного переноса финансовых данных в Android. Возвращение к private — только по отдельному решению владельца.

---

## 16. Ограничения соблюдены

PWA/RELEASE/SW/LM/K1 не изменялись. Финансовая БД Android не создавалась. Production signing keys не создавались. 10.2.3 в рамках 10.2.2 **не** начинался.
