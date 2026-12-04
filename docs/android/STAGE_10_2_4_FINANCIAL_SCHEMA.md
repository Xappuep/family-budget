# Этап 10.2.4 — Структура финансовой базы

**Статус:** DONE (приёмка владельцем **04.12.2026**)  
**Дата работ:** 04.12.2026  
**Базовый HEAD:** после публикации 10.2.3 `93aca9dcd81f4e5ab36fd43a6f056b3374427d95`  
**Публикация:** `feat(android): complete stage 10.2.4 financial database schema`

---

## 1. Цель

Room-схема финансовых данных PWA 8.2 (`schemaVersion` **2**) внутри **существующей** SQLCipher БД + Keystore DEK.  
Отдельная незашифрованная финансовая БД **не** создаётся. Импорт JSON — **10.2.5**. Calc — **10.3**.

---

## 2. Сущности и связи

Пять финансовых таблиц: `accounts`, `transfers`, `transactions`, `goals`, `contributions` (+ сохранённый `storage_probe`).

Вклады/кредиты = `goals.type` (`deposit`|`credit`).  
Категории и члены семьи = free-text на `transactions`.

```
accounts 1──* transactions
accounts 1──* transfers (fromAccountId / toAccountId)
accounts 1──* contributions
goals    1──* contributions
```

FK: `ON DELETE/UPDATE NO ACTION`.  
`sourceIndex` — индекс в массиве PWA (stable order при одинаковых `date` и отсутствующем `createdAt`).

---

## 3. Соответствие полей

Полная таблица PWA → Room: см. историю этапа и исходники `data/finance/*Entity.kt`.  
Деньги → `Long` копейки (`*Minor`), без ×100.  
`annualRate` → `Double`.  
`sourceIndex` → `Int` (не поле JSON; индекс массива).

Глобальная уникальность ID и SafeInteger — **обязательны на 10.2.5** (не объявляются реализованными в 10.2.4).

---

## 4. Миграция Room

| | |
|--|--|
| v1 (10.2.3) | `storage_probe` |
| v2 | + finance tables |
| v3 (принятая схема) | + `sourceIndex` |
| Migrations | `MIGRATION_1_2`, `MIGRATION_2_3` |
| Destructive | запрещён |
| DEK/Keystore | без изменений |
| PWA schemaVersion | **2** (независимо) |

Export: `EncryptedDatabase/1.json`, `2.json`, `3.json`.

Instrumented `migrationPreservesProbe_andReopen`: реальная encrypted БД **v1** → цепочка **1→2→3**, probe сохранён.

---

## 5. Результаты приёмки (04.12.2026)

### 5.1 Автоматика

| Проверка | Результат |
|----------|-----------|
| FinancialSchemaInstrumentedTest @ emulator-5554 | **PASS** 4/4 |
| assembleDebug / миграции / schema export v3 | **PASS** |
| Unit/lint (в составе работ этапа) | **PASS** |
| PWA `npm test` | **PASS** 138/138 (регрессия; PWA не менялась) |
| Pages allowlist | **PASS** 36; **R11 CLOSED** |

### 5.2 Redmi Note 10 Pro

| Проверка | Результат |
|----------|-----------|
| Debug **0.1.3 (4)** finance self-check | **PASS=4, FAIL=0** |
| Debug **0.1.4 (5)** finance self-check | **PASS=4, FAIL=0** |
| Миграция Room **v2→v3** на Redmi | **PASS** |
| Актуализированные надписи хранилища / «О приложении» | **PASS** |
| `reboot-ctrl@1796402916700` | **сохранена** |
| `upgrade-ctrl@1796402916700` | **сохранена** |
| Runtime 16KB page size | **NOT TESTED** |
| androidTest APK на Redmi | **NOT TESTED** (MIUI; Debug self-check) |
| Upgrade A (10.2.2→10.2.3) | **NOT TESTED** (ограничение с 10.2.3) |

### 5.3 APK приёмки (не в Git)

| Сборка | version | SHA-256 |
|--------|---------|---------|
| Redmi finance (первая) | 0.1.3 (4) | `26D725DF9A0FB8A0D87256CFAF9B4403ABF415868F11DC6174FC3940159C3885` |
| sourceIndex + labels | 0.1.4 (5) | `29476E6C3AC98E5DC20FAFEAB5FBA80DB73E1EE879132F9FC1F3A648E57C6451` |

---

## 6. Риски

| ID | Статус |
|----|--------|
| **R11** | **CLOSED** |
| **R24** | **OPEN** — runtime 16KB NOT TESTED |
| SafeInteger / global ID | обязательны в **10.2.5**, не закрыты в 10.2.4 |

---

## 7. Ограничения соблюдены

Нет импорта JSON; нет UI финансов; нет calc; PWA не менялась; диагностика только `src/debug`; APK/ключи/БД не в Git.
