# Stage 10.2.1 — Подготовка среды и проверка совместимости

**Статус подэтапа:** **DONE** (приёмка владельцем **03.12.2026**).
**Базовый коммит этапа 10.1:** `1ae0f82f21e3aff510a83a8a419d892f51a670c9` (`main`).
**Дата приёмки:** 03.12.2026.
**Матрица зависимостей:** **утверждена** владельцем (см. §4).
**Следующий:** 10.2.2 — только по отдельному заданию; в рамках закрытия 10.2.1 **не** начат.
Каталог `android/` в репозитории **не** создавался. Результаты probe относятся к испытательному проекту, **не** к готовому приложению «Семейный бюджет».

Целевое устройство приёмки: Xiaomi Redmi Note 10 Pro, Android 13 (API 33).
Продуктовый `applicationId`: `com.xappuep.familybudget`.
Probe `applicationId`: `com.xappuep.familybudget.stackprobe` (вне репозитория).

---

## Легенда статусов доказательств

| Метка | Значение |
|-------|----------|
| **DOC** | Документально / metadata AAR / официальные таблицы |
| **PROBE** | Практически подтверждено временным проектом вне git |

---

## 1. Окружение Windows (факт + изменение SDK)

| Компонент | Факт |
|-----------|------|
| JDK | Temurin **17.0.20+8** (`JAVA_HOME` задан) |
| Android Studio | 2026.1.3 |
| SDK | `C:\Users\Mikhail\AppData\Local\Android\Sdk` |
| Platforms **до** probe | android-35, android-37.0 |
| Platforms **после** probe | android-35, **android-36**, android-37.0 |
| Build-Tools | 34.0.0, 35.0.0, 36.0.0 |
| Global Gradle | отсутствует (использован Wrapper 8.11.1 в probe) |

### 1.1. Важно: установка Platform 36

Для `compileSdk 36` (требование AAR SQLCipher) отсутствовала `platforms;android-36`.
При первом `:app:checkDebugAarMetadata` **AGP автоматически начал установку** Platform 36 (license accepted). Процесс пытались остановить; в итоге платформа **установилась** (`android-36` присутствует).

Это **не** было отдельным согласованным шагом владельца. Другие Android-проекты не перенастраивались; добавлен только пакет platform.
Глобальные JDK/Studio/cmdline-tools **не** обновлялись намеренно.

---

## 2. AAR metadata (**DOC**, извлечено из AAR)

| Артефакт | minCompileSdk | minAndroidGradlePluginVersion | Примечание |
|----------|---------------|-------------------------------|------------|
| `net.zetetic:sqlcipher-android:4.21.0` | **36** | 1.0.0 | ABI: arm64-v8a, armeabi-v7a, x86, x86_64; manifest minSdk 23 |
| `androidx.room:room-runtime:2.6.1` | 34 | 1.0.0 | |
| `androidx.compose.ui:ui-android:1.9.4` | 35 | **8.6.0** | |
| `androidx.compose.material3:material3-android:1.4.0` | 35 | **8.6.0** | |
| `androidx.sqlite:sqlite:2.7.0` | (см. POM; paired с SQLCipher) | | SQLCipher POM requires **2.7.0** |

**Не путать:** `compileSdk`, с которым **собирали** библиотеку (в release notes SQLCipher: 36/37), и **`minCompileSdk` потребителя** из `aar-metadata.properties`. Для приложения критичен именно **minCompileSdk**.

Следствие: AGP **8.8.x** (max API **35**) **недостаточен** для SQLCipher 4.21.0 без `suppressUnsupportedCompileSdk` (**запрещено**). Нужен AGP с max API ≥36 → **AGP 8.10.x** + `compileSdk 36`.

Источники: локальный разбор AAR; [AGP 8.8](https://developer.android.com/build/releases/agp-8-8-0-release-notes); [AGP 8.10](https://developer.android.com/build/releases/agp-8-10-0-release-notes); [sqlcipher-android releases](https://github.com/sqlcipher/sqlcipher-android/releases).

---

## 3. Сравнительная таблица (итог после AAR + probe)

| Компонент | Было (ревизия Compose/Lint) | **Итоговая** | Причина | Источник |
|-----------|-----------------------------|--------------|---------|----------|
| JDK | 17 | **17** | Без изменений; AGP 8.10 требует 17 | AGP 8.10 notes |
| Gradle Wrapper | 8.10.2 | **8.11.1** | Минимум для AGP 8.10 | About AGP |
| AGP | 8.8.2 | **8.10.1** | max API 36; закрывает SQLCipher minCompileSdk 36 + Compose Lint ≥8.8.2 | AGP 8.10 notes; Compose lint |
| Kotlin / Compose Compiler | 2.2.10 | **2.2.10** | Fully-supported AGP до 8.10.0; Kotlin 2.2 ↔ R8 8.10.21 в таблице Google | [Kotlin configure](https://kotlinlang.org/docs/gradle-configure-project.html), [Kotlin support](https://developer.android.com/build/kotlin-support) |
| KSP | 2.2.10-2.0.2 | **2.2.10-2.0.2** | Совместим с Kotlin 2.2.10 | KSP releases |
| Compose BOM | 2025.10.01 | **2025.10.01** | ui 1.9.4 / material3 1.4.0 | BOM POM |
| Room | 2.6.1 | **2.6.1** + `room.generateKotlin=true` | Не bump «ради новизны»; Java stubs + Kotlin 2.2 suspend → Continuation clash (**PROBE**); Kotlin codegen обязателен | Room 2.6 KSP; probe |
| androidx.sqlite | 2.7.0 | **2.7.0** (разрешён поверх запроса Room 2.4.0) | Conflict resolution → 2.7.0 | **PROBE** dependencyInsight |
| SQLCipher CE | 4.21.0 | **4.21.0** | Security ≥4.19; CE; не 5.0-rc | Zetetic |
| DataStore | 1.1.1 | **1.1.1** | Сохранена | |
| Coroutines | 1.10.1 | **1.10.1** | Сохранена | |
| Lifecycle (declared) | 2.8.7 | **2.8.7** declared | Транзитивно Compose тянет lifecycle **2.9.4** (**PROBE**) | tree |
| Activity Compose | 1.9.3 | **1.9.3** | Сохранена | |
| minSdk | 26 | **26** | Утверждено | |
| targetSdk | 35 | **35** | Sideload / устройство API 33 | |
| compileSdk | 35 | **36** | SQLCipher minCompileSdk=36 | AAR metadata |

---

## 4. Утверждённая матрица зависимостей (приёмка 03.12.2026)

Не менять без обоснованной технической необходимости. Pins для Version Catalog в **10.2.2**.

| Компонент | Утверждённая / проверенная версия |
|-----------|-----------------------------------|
| JDK Temurin | **17.0.20** |
| Gradle Wrapper | **8.11.1** |
| AGP | **8.10.1** |
| Kotlin | **2.2.10** |
| Compose Compiler | **2.2.10** |
| KSP | **2.2.10-2.0.2** |
| Compose BOM | **2025.10.01** |
| Compose UI | **1.9.4** |
| Material 3 | **1.4.0** |
| Room | **2.6.1** |
| SQLCipher CE | **4.21.0** |
| AndroidX SQLite | **2.7.0** |
| DataStore | **1.1.1** |
| Coroutines | **1.10.1** |
| Lifecycle direct / resolved | **2.8.7** / **2.9.4** |
| Activity Compose | **1.9.3** |
| minSdk | **26** |
| targetSdk | **35** |
| compileSdk | **36** |

**Обязательно:** `room.generateKotlin=true`.

**Gradle JVM для успешной Release/R8 (probe):**
`org.gradle.jvmargs=-Xmx4096m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8`

### 4.1. Результаты практической проверки (испытательный проект вне репо)

Probe path: `F:\1\Cursor\fb-stack-probe-10-2-1` · `applicationId` `com.xappuep.familybudget.stackprobe`.
Результаты относятся **только** к stack-probe, **не** к готовому APK «Семейный бюджет».
Работа SQLCipher на физическом устройстве **не** подтверждена.

| Команда / параметр | Результат |
|--------------------|-----------|
| `checkDebugAarMetadata` | **SUCCESS** |
| `assembleDebug` | **SUCCESS** |
| `assembleRelease` | **SUCCESS** |
| `testDebugUnitTest` | **1 pass / 0 fail** |
| `lintDebug` | **0 errors / 14 warnings / 1 hint** |
| R8 `minifyEnabled` | **true** |
| `shrinkResources` | **true** |
| Release signing | тестовый **debug** keystore (не production) |
| Debug APK size | **19 750 410** байт |
| Release APK size | **8 568 830** байт |

APK (локально, вне git):

- `...\apk\debug\app-debug.apk`
- `...\apk\release\app-release.apk`

---

## 5. Временный probe-проект (**PROBE**)

| | |
|--|--|
| Путь | `F:\1\Cursor\fb-stack-probe-10-2-1` (**вне** git `family-budget`) |
| applicationId | `com.xappuep.familybudget.stackprobe` |
| Состав | Kotlin, Compose, Material3, Room+KSP, SQLCipher CE, sqlite, DataStore, Coroutines, Lifecycle, Activity Compose; минимальные Entity/DAO/DB |
| Не включено | финансы, K1, owner, лицензии, production signing (release подписан **debug** keystore только для проверки R8) |
| В git | **нет** |

### 5.1. Выполненные команды

```text
gradlew :app:checkDebugAarMetadata
gradlew :app:dependencies --configuration debugRuntimeClasspath
gradlew :app:dependencyInsight --dependency androidx.sqlite:sqlite --configuration debugRuntimeClasspath
gradlew :app:assembleDebug
gradlew :app:testDebugUnitTest
gradlew :app:lintDebug
gradlew :app:assembleRelease
gradlew :app:checkReleaseAarMetadata
gradlew :app:dependencies --configuration releaseRuntimeClasspath
```

### 5.2. Результаты сборок

| Проверка | Результат |
|----------|-----------|
| Dependency resolution | **OK** |
| `checkDebugAarMetadata` / `checkReleaseAarMetadata` | **OK** (после Platform 36) |
| `assembleDebug` | **OK** → `app-debug.apk` ~19.7 MB |
| `assembleRelease` (minify/R8, debug signing) | **OK** → `app-release.apk` ~8.6 MB |
| `testDebugUnitTest` | **OK** — 1 test, 0 fail (`SmokeTest`) |
| `lintDebug` | **OK** — **0 errors**, 14 warnings, 1 hint (после исправления escape `sdk.dir` в `local.properties`) |

### 5.3. Обнаруженные несовместимости и устранение

| Проблема | Устранение |
|----------|------------|
| SQLCipher `minCompileSdk=36` vs AGP 8.8 max API 35 | Матрица → AGP **8.10.1**, Gradle **8.11.1**, compileSdk **36** |
| Отсутствовал SDK Platform 36 | Установлен AGP auto-download (см. §1.1) |
| Room 2.6.1 Java `*_Impl` + Kotlin 2.2 suspend `Continuation` variance | `ksp { arg("room.generateKotlin", "true") }` |
| Lint `PropertyEscape` на `local.properties` | `sdk.dir=C\:\\Users\\...\\Sdk` |
| R8 OOM при 512m metaspace | `org.gradle.jvmargs=-Xmx4096m -XX:MaxMetaspaceSize=1024m` в probe `gradle.properties` |
| Room запрашивает sqlite 2.4.0 | Conflict resolution → **2.7.0** (явно держать pin 2.7.0) |

### 5.4. Фактическое дерево (ключевое, releaseRuntimeClasspath)

```text
net.zetetic:sqlcipher-android:4.21.0
androidx.sqlite:sqlite:2.7.0
androidx.room:room-runtime:2.6.1
  └── androidx.sqlite:sqlite:2.4.0 -> 2.7.0   (conflict resolution)
androidx.compose:compose-bom:2025.10.01
  ├── androidx.compose.ui:ui:1.9.4
  └── androidx.compose.material3:material3:1.4.0
org.jetbrains.kotlin:kotlin-stdlib:2.2.10
org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1
```

Транзитивно Compose подтягивает `lifecycle-*:2.9.4` несмотря на direct `2.8.7` — зафиксировать при 10.2.2 (либо явно выровнять Lifecycle, либо принять resolution).

Strip warning (не ошибка): `Unable to strip ... libsqlcipher.so` — native libs упакованы as-is.

---

## 6. Что **не** доказано этим probe (остаётся на 10.2.2–10.2.3)

- Открытие/запись/чтение/reopen SQLCipher DB
- Android Keystore wrap DEK / wrong key / fail-closed без wipe
- APK upgrade без потери данных
- 16 KB ELF alignment всех `.so`, `zipalign -c -P 16`
- Runtime на Redmi Note 10 Pro / 16 KB окружении
- Product `applicationId` / production signing

**R24 полностью не закрывать.**

---

## 7. GitHub Pages (R11)

Сохранён согласованный механизм:
**GitHub Actions → allowlist → `upload-pages-artifact` → `deploy-pages`.**
Отдельную `gh-pages` не создавать без необходимости.
Настройки Pages **не** менялись. **R11 открыт.**

---

## 8. Безопасность (требования без ослабления)

Случайный DEK; Keystore + AEAD; нет plaintext DEK на диске; нет ключей/финансов в логах; fail-closed; запрет auto-wipe БД; exclude из cloud/D2D backup; переносимый backup ≠ только Keystore; OSS notices включая SQLCipher CE.

---

## 9. Оставшиеся открытые риски

| ID | Статус |
|----|--------|
| **R24** | Открыт — stack/AAR/сборка probe OK; runtime/Keystore/16KB нет |
| **R11** | Открыт — механизм выбран; публикация не проверялась |
| **R5, R6, R27, R18, R12** | Открыты |

---

## 10. Обязательные мероприятия 10.2.2 (после отдельного задания)

1. Классификация **14** предупреждений Lint и **1** подсказки (не suppress без обоснования).
2. Проверка / явная фиксация разрешённой версии **Lifecycle** (direct 2.8.7 vs resolved 2.9.4).
3. Создание основного Android-проекта `android/` с утверждённой матрицей.
4. Сборка Debug и Release продукта.
5. Установка и запуск на Redmi Note 10 Pro.
6. **R11** — устранить allowlist Pages **до** первого push с `android/`.

Probe-проект **не** включать в git. Production signing keys **не** создавать в 10.2.1.
