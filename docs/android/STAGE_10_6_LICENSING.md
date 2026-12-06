# Этап 10.6 — Лицензирование (Android)

**Статус:** DONE / ACCEPTED (06.12.2026)  
**Базовый HEAD (после публикации 10.5):** `5616222`  
**Принятая сборка:** Debug **0.1.20** (`versionCode` **21**) · `android/manual-install/app-debug-106-v21.apk`  
**SHA-256:** `D31A746B20D635F9C9AF19496BD6D1757E7E99821299900BAE115A7B3A6E40E2`  
**R24:** OPEN · **R11:** CLOSED  
**Replace основной БД:** запрещён до **10.12**

---

## 1. Приёмка владельца (Redmi Note 10 Pro, 06.12.2026)

Подтверждено:

- запуск пробного периода;
- отказ в активации лицензии для другой установки;
- активация корректной пользовательской лицензии FB2;
- сохранение лицензии после перезапуска;
- независимость лицензирования от сброса финансовых данных;
- активация подписанного доступа владельца;
- сохранность идентификатора установки;
- controls: `reboot-ctrl@1796402916700` / `upgrade-ctrl@1796402916700` (не пересоздавались).

Автоматические проверки (агент, до приёмки): unit **132/132**; npm **138/138**; Debug / Release+R8 / lint — **PASS**.

---

## 2. Реализовано

| Область | Содержание |
|---------|------------|
| Installation ID | UUID в `noBackupFilesDir/license_storage/`; не IMEI/MAC; переживает restart/upgrade/finance reset |
| Trial | `firstStartedAt` / `maxSeenAt`; effectiveNow = max(wall, maxSeenAt); 7 суток |
| FB2 | Публичный K1 only; exact payloadSegment; P1363; binding к Installation ID |
| Owner | FB2 + `FULL_APP` + `FEATURE_OWNER_GRANT`; LM кнопка выпуска |
| Gates | `FinancialWriteGate` в `FinanceRepository` (finance/habits/import); clear finance allowed after expiry |
| UI | Ещё → Лицензия: статус, trial, срок, ID, copy, ввод, активация |
| LM | User license + Android owner grant; PWA licenses совместимы по формату |

PWA `access-control.js` / owner hash / FB2 schema **не** менялись. Публичный K1 **не** менялся.

---

## 3. Хранение

| Данные | Место |
|--------|--------|
| Installation ID | `license_storage/installation_id.txt` (noBackup) |
| Access record | `license_storage/access_record.json` (trial clocks + raw FB2 proofs) |
| Finance DB | SQLCipher — **отдельно**; wipe finance **не** трогает license_storage |

Stored entitlements **не** доверяются: proofs перепроверяются при каждом `evaluate` / cold start.

---

## 4. Матрица испытаний

| # | Сценарий | Результат |
|---|----------|-----------|
| 1 | Первый запуск / старт trial | **PASS** (unit + Redmi) |
| 2 | Истечение 7 суток (управляемые часы) | **PASS** (unit) |
| 2b | Фактическое истечение 7 суток на Redmi | **NOT TESTED** |
| 3 | Сохранение после restart | **PASS** (unit + Redmi) |
| 4 | Ограничение записи после expiry | **PASS** (unit + repository gate) |
| 5 | Просмотр / экспорт / удаление после expiry | **PASS** (логика) |
| 6 | Активация корректной лицензии на A | **PASS** (unit + Redmi) |
| 7 | Отказ той же лицензии на B | **PASS** (unit + Redmi) |
| 8 | Повреждённая подпись / unknown kid / expired | **PASS** (unit) |
| 9 | Signed owner grant | **PASS** (unit + Redmi) |
| 10 | Подмена локального статуса без proof | **PASS** (unit) |
| 11 | Лицензия после финансового сброса | **PASS** (unit + Redmi) |
| 12 | FB2 совместимость LM ↔ Android | **PASS** (Redmi live K1) |
| 13 | Нет test bypass в Release | **PASS** (R8 Release assemble) |
| 14 | Регрессия 10.2–10.5 (авто) | **PASS** (unit + builds) |
| 15 | Controls reboot/upgrade | **PASS** (Redmi; markers сохранены) |
| — | Runtime 16KB / instrumented / process-kill / extended 27 | **NOT TESTED** (R24 OPEN) |

---

## 5. Сборки и проверки (агент)

| Проверка | Результат |
|----------|-----------|
| Unit tests | **PASS** 132/132 |
| lintDebug | **PASS** |
| assembleDebug | **PASS** |
| assembleRelease + R8 | **PASS** |
| instrumented | **NOT TESTED** |
| npm test | **PASS** 138/138 |
| Pages allowlist | **PASS** 36 files |

---

## 6. Ограничения автономной защиты

- Откат системных часов назад митигируется `maxSeenAt`, но **не** является полной защитой от манипуляций временем.
- Полная очистка данных приложения создаёт новый Installation ID и может заново открыть trial.
- Фактическое истечение семидневного trial на физическом устройстве отдельно **не** подтверждено (unit с управляемыми часами — PASS).

---

## 7. Следующий шаг

Этап **10.7** — аналитика, печать и PDF.
