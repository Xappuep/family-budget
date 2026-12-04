# Этап 10.2.3 — Room, SQLCipher и Android Keystore

**Статус:** DONE (приёмка владельцем **04.12.2026**)  
**Дата работ:** 04.12.2026  
**Базовый HEAD на старте:** `a5387a6ea235427bf23f7c6f9cec2891725ee546` (`main`)  
**Публикация:** отдельный commit `feat(android): complete stage 10.2.3 encrypted storage`

---

## 1. Цель

Рабочее защищённое хранилище приложения:

- Room 2.6.1 + `room.generateKotlin=true` + exportSchema;
- SQLCipher Community Edition 4.21.0 (`net.zetetic:sqlcipher-android`);
- Android Keystore AES-256-GCM обёртка DEK;
- fail-closed ошибки без wipe;
- синтетический probe-entity (не финансовые таблицы 10.2.4).

---

## 2. Архитектура компонентов

| Компонент | Назначение |
|-----------|------------|
| `SecureStoragePaths` | Пути в `noBackupFilesDir/secure_storage/` (БД + DEK + marker) |
| `DekContainer` | Версионированный бинарный контейнер `FBDEK1` |
| `DekContainerStore` | Атомарная запись контейнера (temp → rename); запрет overwrite |
| `KeystoreAesGcmProtector` | Alias Keystore, wrap/unwrap DEK (AES/GCM/NoPadding) |
| `DatabaseKeyManager` | Генерация 256-bit DEK / восстановление; raw-key форма `x'<hex>'` для SQLCipher |
| `FailClosedOpenHelperFactory` | `SupportOpenHelperFactory` + `System.loadLibrary("sqlcipher")` |
| `EncryptedDatabase` / `StorageProbeDao` / `StorageProbeEntity` | Room schema v1 (только probe) |
| `EncryptedDatabaseProvider` | Потокобезопасный lifecycle, `SecureStorageGateway` |
| `StorageFailure` | Русскоязычные fail-closed сообщения |

UI: статус хранилища на экране «Ещё» + «Повторить открытие».  
Debug-only: `src/debug` — «Проверка защищённого хранилища» (`SecureStorageSelfCheckRunner`).

---

## 3. Жизненный цикл DEK

1. Если нет артефактов → создать Keystore alias → SecureRandom 32 байта DEK → AES-GCM wrap → атомарно записать контейнер → открыть SQLCipher Room с raw-key passphrase → снять init marker.  
2. Если контейнер есть → unwrap DEK → открыть БД.  
3. Если БД/WAL/SHM есть, а контейнера нет → **fail-closed**, новый DEK **не** генерируется.  
4. Если marker незавершённой инициализации при отсутствии валидного контейнера → **fail-closed**.  
5. Ошибки открытия **не** удаляют БД/контейнер и **не** пересоздают ключ.

Открытый DEK не пишется в SharedPreferences/DataStore/файлы/логи/Git. Аппаратный StrongBox **не** заявляется без проверки устройства.

Переносимый backup с passphrase — этап **10.12** (не реализован здесь).

---

## 4. Пути хранения

Под `Context.noBackupFilesDir/secure_storage/`:

- `dek_v1.bin` — контейнер;
- `family_budget_secure.db` (+ `-wal`/`-shm`/`-journal`);
- `init_in_progress.marker`.

Дополнительно: `allowBackup=false`, exclude всех доменов в `backup_rules.xml` / `data_extraction_rules.xml`.

---

## 5. Результаты приёмки (04.12.2026)

### 5.1 Автоматика и сборка

| Проверка | Результат |
|----------|-----------|
| Unit-тесты (`testDebugUnitTest`) | **PASS** — 6/6 |
| Instrumented на `emulator-5554` (`EncryptedStorageInstrumentedTest`) | **PASS** — 5/5 (не зачёт за Redmi) |
| `assembleDebug` / `assembleRelease` + R8 | **PASS** |
| `lintDebug` / `lintRelease` | **PASS** (0 errors) |
| Room schema export `EncryptedDatabase/1.json` | **PASS** |
| Auto Backup / merged manifest | **PASS** |
| zipalign `-c -P 16 4` Debug+Release | **PASS** |
| ELF LOAD ≥16KB arm64-v8a (вкл. `libsqlcipher.so`) | **PASS** |
| `npm test` (PWA regression) | **PASS** — 138/138 |
| Pages allowlist | **PASS** — 36 files; **R11 CLOSED** |

### 5.2 Redmi Note 10 Pro

| Проверка | Результат |
|----------|-----------|
| SQLCipher 4.21.0 + Android Keystore runtime | **PASS** |
| Debug self-check | **PASS** — 12 PASS / 0 FAIL / 2 NOT TESTED (на первичном запуске; reboot/upgrade затем закрыты отдельно) |
| Fail-closed (wrong key / missing container / missing alias) | **PASS** (через Debug self-check на реальных компонентах) |
| Сохранность контрольных записей после reboot | **PASS** (`reboot-ctrl@1796402916700`, `upgrade-ctrl@1796402916700`) |
| Upgrade B (Debug 0.1.0/1 → 0.1.1/2) + те же control markers | **PASS** |
| Release 0.1.2 (3) R8 базовый runtime | **PASS** |
| Диагностика отсутствует в Release | **PASS** (DEX scan) |
| Сохранение выбранной темы при последнем обновлении | **PASS** |
| Instrumented `androidTest` непосредственно на Redmi | **NOT TESTED** — MIUI `INSTALL_FAILED_USER_RESTRICTED` / зависание PackageInstaller; методика заменена на Debug-only self-check |
| Upgrade A (10.2.2 → 10.2.3, тема) | **NOT TESTED** (после инцидента wipe Gradle; clean install ≠ upgrade) |
| Runtime 16KB page size | **NOT TESTED** (нет 16KB окружения; устройство PAGE_SIZE=4096) |
| Полная офлайн-проверка и прочие сценарии без доказательств | **не объявляются PASS** |

### 5.3 Ограничения испытаний / androidTest на Redmi

- USB ADB на целевом Redmi нестабилен (`offline`).  
- Wi-Fi ADB pair/connect работает, но установка APK через ADB часто даёт `INSTALL_FAILED_USER_RESTRICTED`.  
- Ручная установка `androidTest` APK зависает на `PackageInstaller.InstallInstalling`.  
- Cleanup Gradle `connectedDebugAndroidTest` однажды удалил основное приложение (инцидент) — далее androidTest на Redmi не возобновлялся.  
- Приёмка runtime на Redmi выполнена через Debug self-check + Release runtime + reboot/upgrade markers.

### 5.4 Версии APK на приёмке (артефакты не в Git)

| Сборка | version | SHA-256 (локально) |
|--------|---------|---------------------|
| Debug Upgrade B | 0.1.1 (2) | `F2073A25BC50CD2FAC688A22829E430243AAA592C39E1A7EBD505C70191F3B7C` |
| Release runtime | 0.1.2 (3) | `721B513760EC35ADC25288D4867D15C5C066486B9AC78390FDDA8D373BDFD3E7` |

Подпись Release на этапе: временный debug keystore (не production).

---

## 6. Риски

| ID | Статус |
|----|--------|
| **R11** | **CLOSED** |
| **R24** | **OPEN** — см. `ANDROID_RISK_REGISTER.md`: runtime 16KB page size NOT TESTED; остаточные меры на 10.2.4+ / 10.14 |
| Прочие (R5, R6, R27, R18, R12, …) | OPEN по реестру; не закрывались без доказательств |

---

## 7. Ограничения соблюдены

Нет финансовых таблиц 10.2.4 в рамках приёмки 10.2.3; нет импорта JSON; PWA не менялась; диагностика только в `src/debug`; APK/ключи/БД не публикуются в Git.
