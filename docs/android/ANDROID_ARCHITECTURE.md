# Android Architecture — Family Budget (проектирование 10.1)

Статус этапа 10.1: **DONE** (03.12.2026).
Этап **10.2** — IN PROGRESS; **10.2.1–10.2.4 DONE** (10.2.4 — 04.12.2026).
Android-проект: каталог `android/` (каркас 10.2.2; encrypted storage 10.2.3; financial schema Room v3 — 10.2.4).
Дата согласования архитектуры: **03.12.2026**.
**Утверждённые pins** (`STAGE_10_2_1_PREFLIGHT.md` §4): JDK Temurin **17.0.20**; Gradle **8.11.1**; AGP **8.10.1**; Kotlin / Compose Compiler **2.2.10**; KSP **2.2.10-2.0.2**; Compose BOM **2025.10.01** (UI **1.9.4**, Material3 **1.4.0**); Room **2.6.1** + `room.generateKotlin=true`; SQLCipher CE **4.21.0**; AndroidX SQLite **2.7.0**; DataStore **1.1.1**; Coroutines **1.10.1**; Lifecycle **2.9.4**; Activity Compose **1.9.3**; minSdk **26** / targetSdk **35** / compileSdk **36**.

Целевое устройство приёмки: **Xiaomi Redmi Note 10 Pro, Android 13 (API 33)**.
Дистрибуция: **прямое распространение APK** (local-first).

---

## 0. Утверждённая архитектура (03.12.2026)

| # | Решение | Статус |
|---|---------|--------|
| 1 | Репозиторий `Xappuep/family-budget` | **Утверждено** |
| 2 | Каталог `android/` | **Утверждено** |
| 3 | Kotlin + Jetpack Compose + Material 3 | **Утверждено** |
| 4 | Room + **SQLCipher Community Edition** | **Утверждено** |
| 5 | Android Keystore для защиты ключа рабочей БД | **Утверждено** |
| 6 | DataStore (theme/UI prefs) | **Утверждено** |
| 7 | Слои UI / Domain / Data | **Утверждено** |
| 8 | `applicationId`: `com.xappuep.familybudget` | **Утверждено** |
| 9 | Приёмка: Redmi Note 10 Pro, Android 13 | **Утверждено** |
| 10 | Деньги: `Long`, целые копейки | **Утверждено** |
| 11 | Прямое распространение APK | **Утверждено** |
| 12 | Local-first; без обязательного backend, регистрации, платных API, телеметрии | **Утверждено** |
| 13 | Сохранить работоспособную PWA 8.2 | **Утверждено** |
| 14 | Все согласованные функции — в первом полноценном Android APK (без silent cut) | **Утверждено** |
| 15 | Этап 9 sync — **OPTIONAL** | **Утверждено** |
| 16 | Import: обязателен PWA `schemaVersion` **2**; legacy v1 **не** в первом APK | **Утверждено** |
| 17 | Owner: **signed owner grant** (не публичный hash в storage) | **Утверждено** |
| 18 | K1 + FB2 совместимость; Android Installation ID; installation-bound; re-issue PWA→Android | **Утверждено** |
| 19 | Trial 7 суток; после trial — просмотр, экспорт, удаление | **Утверждено** |
| 20 | Pages: публикация **только** PWA-артефактов по allowlist | **Утверждено** (внедрение — до первого push `android/`, не в 10.1) |
| 21 | Pins версий зависимостей | **Утверждено 10.2.1** (03.12.2026) — см. `STAGE_10_2_1_PREFLIGHT.md` §4 |

### 0.1. Согласованные исключения из архитектурных запретов (только Android)

Глобальные запреты **действующей PWA** сохраняются. Для каталога `android/` согласовано:

1. Kotlin + Jetpack Compose (не React Native / Expo).
2. Локальная SQLite / Room (+ SQLCipher CE).
3. Android permissions (mic, notifications, biometric) с объяснением и opt-in.
4. Отдельный APK signing keystore ≠ K1.
5. Новые продуктовые сущности Android без ломки PWA financial schemaVersion 2.
6. Исходники в `android/` того же репозитория при изоляции от Pages allowlist.

---

## 1. Цели

- Нативное offline-приложение с паритетом PWA 8.2 и всеми согласованными расширениями первого APK.
- Local-first; без обязательной регистрации и телеметрии разработчика.
- Точность денег: целые копейки (`Long`); формулы PWA без самовольного изменения.

---

## 2. Стек

Утверждённый каркас; **конкретные version pins** — после pre-flight в начале 10.2.

| Слой | Выбор |
|------|-------|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | UI / Domain / Data |
| Async | Coroutines + Flow |
| Presentation | ViewModel |
| DB | Room + SQLCipher Community Edition |
| DB key protection | Android Keystore (обёртка ключа рабочей БД) |
| Prefs | DataStore |
| Speech | SpeechRecognizer (offline не обещать) |
| Biometric | BiometricPrompt |
| Min / target / compile SDK | **26 / 35 / 36** (утверждено 10.2.1) |
| applicationId | `com.xappuep.familybudget` |
| Version pins | AGP **8.10.1**, Gradle **8.11.1**, Kotlin **2.2.10**, SQLCipher CE **4.21.0**, Room **2.6.1**+generateKotlin |

---

## 3. Модульная структура

```
android/
  app/
  core-domain/
  core-data/
```

---

## 4. Хранение и шифрование

| Данные | Где |
|--------|-----|
| Финансы | Room + SQLCipher CE |
| Voice habits | отдельная таблица Room (в той же зашифрованной БД); UI/ASR — этап **10.5** |
| Theme / UI | DataStore; main finance Compose UI — этап **10.4 DONE** (06.12.2026) |
| Installation ID / license proofs | app-private; не в Auto Backup |
| Ключ рабочей БД | генерируется на устройстве; защищается Android Keystore; **не** в исходниках / логах / APK |

### 4.1. Утверждено: Room + SQLCipher CE + Keystore

**Pre-flight в начале 10.2 (до создания/генерации проекта):**

1. Актуальный поддерживаемый SQLCipher Android artifact и лицензионные условия CE.
2. Совместимость версий: Kotlin, Compose, AGP, Gradle, Room, SQLCipher, JDK.
3. Совместимость с Android 13 и **arm64-v8a**.
4. Поддержка **16 KB memory page size** (требования платформы/устройств).
5. Безопасная генерация и хранение ключа БД (Keystore-wrapped).
6. Отсутствие ключей в source / Logcat / APK.
7. Исключение чувствительных данных из Auto Backup и device transfer (`dataExtractionRules` и аналоги) — **с создания проекта**.
8. Поведение при утрате/повреждении ключа: **запрещено** автоматически удалять существующую БД или подменять её пустой; показать ошибку и путь восстановления из резервной копии.
9. Безопасные миграции зашифрованной схемы.
10. Переносимая зашифрованная резервная копия **не** должна зависеть исключительно от Keystore старого устройства (user passphrase / recovery key wraps DEK).

Конкретные version pins фиксируются по результатам этого pre-flight.

### 4.2. Auto Backup / device transfer

С создания Android-проекта исключить: финансовую БД, Installation ID, license material, секреты PIN/ключей.

### 4.3. Financial schema (Room v3, этап 10.2.4)

В той же SQLCipher БД (`MIGRATION_1_2` + `MIGRATION_2_3`): `accounts`, `transfers`, `transactions`, `goals`, `contributions` + `storage_probe`.  
Вклады/кредиты = `goals.type`; категории/члены семьи = free-text. Деньги = `Long` копейки. `sourceIndex` = индекс массива PWA (stable order). FK `NO_ACTION`. Room version ≠ PWA `schemaVersion`. На **10.2.5** обязательны SafeInteger и глобальная уникальность ID. Подробности: `STAGE_10_2_4_FINANCIAL_SCHEMA.md`.

### 4.4. Import JSON

Не автосохранять постоянные plaintext-копии import JSON. До hardening — преимущественно синтетические данные.

---

## 5. Денежная точность и ядро

| Правило | |
|---------|--|
| Тип | `Long` minor (копейки) |
| Порт calc | этап **10.3** |
| Формулы | не менять без согласования |
| Golden | JS ↔ Kotlin на одну asOf-дату |

---

## 6. UI концепция

Навигация: Главная | Операции | + | Цели | Ещё.
Habits: collapsed + count + search.
Печать/PDF — в scope первого APK (roadmap 10.7).

---

## 7. Лицензирование (утверждено)

1. Signed owner grant (не доверие публичному owner hash в storage).
2. K1 сохранить; private key никогда не в APK.
3. FB2: ECDSA P-256/SHA-256, exact payloadSegment, P1363.
4. Отдельный Android Installation ID.
5. User licenses installation-bound.
6. Переоформление PWA→Android.
7. Trial 7×24h; после — view / export / delete.
8. PWA 8.2 реализацию owner/licensing **не менять** без отдельного решения.

License Manager — local `127.0.0.1`.

---

## 8. GitHub Pages (утверждённый принцип)

Публиковать **исключительно** необходимые PWA-артефакты по **allowlist**.

- В 10.1 конфигурацию Pages **не менять**.
- До **первого push** содержимого `android/` — проверить фактическую конфигурацию Pages и обеспечить изоляцию Android-артефактов.
- URL, SW scope (`./`), controlled update и локальные пользовательские данные PWA должны сохраниться.
- APP_SHELL ≠ HTTP ACL: отсутствие файла в SW не скрывает его с Pages root.

Предлагаемые механизмы внедрения (после 10.1 / перед push android): GitHub Action allowlist, отдельная pages branch, или публикация только PWA tree.

---

## 9. Устойчивость APK

- Стабильный `applicationId`.
- Release keystore ≠ K1; не создавать production keys в 10.1.
- Room migrations; запрет destructive migration / auto-wipe encrypted DB в production.
- Preserve data, licenses, installationId across upgrades.

---

## 10. Безопасность

См. `ANDROID_RISK_REGISTER.md`. PIN/биометрия ≠ замена at-rest SQLCipher.

---

## 11. Legal

Legal v3 PWA недостаточен автоматически для коммерческого APK — отдельный draft к 10.14.
