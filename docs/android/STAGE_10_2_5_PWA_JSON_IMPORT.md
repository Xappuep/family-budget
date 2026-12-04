# Этап 10.2.5 — Импорт JSON PWA 8.2

**Статус:** DONE (приёмка владельцем **04.12.2026**)  
**Дата работ:** 04.12.2026  
**Базовый HEAD:** после публикации 10.2.4 `f4925218b83c3db5f742bb28464a47d27fda835b`  
**Публикация:** `feat(android): complete stage 10.2.5 PWA JSON import`

---

## 1. Цель

Чтение, строгая проверка и атомарный перенос **финансовой** части JSON schemaVersion **2** в существующую SQLCipher Room БД.  
Только синтетика / изолированные test DB. Без мастера UI, без voiceHabits write, без calc.

---

## 2. Приёмка (04.12.2026)

| Проверка | Результат |
|----------|-----------|
| Импорт PWA schemaVersion 2 | **PASS** |
| Сохранение финансовых полей | **PASS** |
| Long-копейки без ×100 | **PASS** |
| SafeInteger | **PASS** |
| Глобальная уникальность финансовых ID | **PASS** |
| Порядок через sourceIndex | **PASS** |
| Отказ при неизвестных FK | **PASS** |
| Unit-тесты | **PASS** 23/23 |
| Redmi Debug **0.1.5 (6)** import self-check | **PASS=5, FAIL=0, NOT_TESTED=1** |
| Отдельная проверка контрольных записей | **PASS** |
| payloads `reboot-ctrl@1796402916700` / `upgrade-ctrl@1796402916700` | **сохранены** |
| Debug/Release/R8/Lint | **PASS** |
| PWA regression | **PASS** 138/138 |
| Pages allowlist | **PASS** 36 |
| Instrumented import @ emulator | **NOT TESTED** — выполнить при доступности окружения (совместные испытания) |

### Ложный NOT_TESTED=1

Диагностика `imp_prod_controls` сравнивала **id** с `reboot-ctrl@…` / `upgrade-ctrl@…`, тогда как это значения **payload**; id = `ctrl_reboot_v1` / `ctrl_upgrade_v1`.  
Исправление в Debug **0.1.6 (7)** реализовано; отдельная установка v7 на Redmi **не** проводилась по решению владельца.  
**Подтверждено на Redmi при приёмке 10.2.6** (Debug 0.1.8 / 9): диагностика id vs payload — **PASS**; импорт JSON self-check — **6/6 PASS**.

---

## 3. Компоненты

`PwaStrictJson`, `PwaFinanceValidator`, `PwaMoneyParse`, `PwaFinanceImporter`, `PwaImportReport`, Debug fixtures + `FinanceImportSelfCheck`.

voiceHabits на 10.2.5: только статус `ABSENT` / `PRESENT_NOT_IMPORTED` (полный перенос — 10.2.6).

---

## 4. APK приёмки (не в Git)

| Сборка | version | SHA-256 |
|--------|---------|---------|
| Redmi | 0.1.5 (6) | `3A34FB76251E01F5819CE73343CBD0CB12EEADDA4D11711091F0EA94A599869A` |
| fix diagnostic (не проверялся на Redmi) | 0.1.6 (7) | `35F702585E8F2692328F23C7A0ECDCC8089DEB7A4CE75DF6BC145DD25F4243D1` |

---

## 5. Риски

| ID | Статус |
|----|--------|
| **R11** | **CLOSED** |
| **R24** | **OPEN** |
| voiceHabits write | **DONE** на 10.2.6 |
| id/payload diagnostic | **PASS** на Redmi при 10.2.6 (JSON import 6/6) |
| Instrumented import emulator | **NOT TESTED** → следующие совместные испытания |

---

## 6. Ограничения соблюдены

PWA не менялась; нет user wizard; нет calc; реальный JSON не запрашивался.
