# Этап 10.3 — Финансовое ядро

**Статус:** DONE (приёмка владельцем **05.12.2026**, с документированными ограничениями)  
**Дата работ:** 05.12.2026  
**Базовый HEAD (после публикации 10.2):** `f42769867c6247a7c792e31ac3ecac636213f65f`  
**Публикация:** `feat(android): complete stage 10.3 financial core`  
**APK приёмки:** Debug **0.1.12** (`versionCode` **13**)  
**R24:** OPEN · **R11:** CLOSED

---

## 1. Цель

Порт money / dates / deposit / credit / balances / summary / categories **без изменения формул PWA 8.2**.  
Критерий: **zero-diff** Long-копейки Kotlin ↔ JS на согласованных fixtures и asOf.

---

## 2. Приёмка Redmi — Debug **0.1.12 (13)** (05.12.2026)

| Проверка | Результат |
|----------|-----------|
| Финансовое ядро (Debug self-check) | **PASS=8, FAIL=0, NOT_TESTED=0** |
| Регрессия импорта JSON | **PASS=6, FAIL=0** |
| Контрольные записи основной БД | **PASS** |
| Unit | **62/62 PASS** |
| CalculationsParityTest | **20/20 PASS** |
| Golden slices JS ↔ Kotlin | **9/9 zero-diff** |
| Debug/Release/R8/Lint | **PASS** |
| Release DEX clean | **PASS** |
| PWA `npm test` | **138/138 PASS** |

payloads `reboot-ctrl@1796402916700` / `upgrade-ctrl@1796402916700` — **сохранены**.

**Примечание:** итоговый счётчик финансовой диагностики **8/8 PASS** подтверждён владельцем; подробности последних четырёх сценариев на скриншотах отсутствовали, но общий результат самопроверки принят.

### Не объявлены выполненными

| | |
|--|--|
| Полный ручной импорт расширенного fixture (27 записей, confirm→БД) | **не подтверждён отдельно** |
| Instrumented 10.2.5–10.2.8 | **NOT TESTED** |
| Process-kill mid-tx | **NOT TESTED** |
| Runtime 16 КБ | **NOT TESTED** |

**Решение владельца:** этап 10.3 принят **с указанными ограничениями** (05.12.2026).

---

## 3. Инвентаризация JS ↔ Kotlin

| JS (PWA) | Kotlin | Примечание |
|--|--|--|
| `money.js` `toPositiveNumber` | `Money.coerceNonNegative` | отрицательные суммы → 0 |
| `Math.round` | `Money.jsRound` | half toward +∞ |
| `dates.js` UTC parse / addUtcMonths | `FinanceDates` | explicit asOf в Kotlin |
| `normalizeGoal` | `GoalNormalizer.normalize(…, today)` | today = asOf в golden |
| `calculateDeposit` | `DepositCalculator.calculate` | day-loop UTC |
| `calculateCreditSchedule` / `getCreditPaymentDates` | `CreditSchedule` | month-end clamp |
| `getGoalCurrentAmount` | `GoalProgress.currentAmount(…, asOf)` | **см. quirk** |
| `getAccountBalance` | `AccountBalance.balance` | **без фильтра по дате** |
| `getAvailableAccountBalanceForContribution` | `AccountBalance.availableForContribution` | |
| `getGoalContributionsTotal` | `ContributionTotals.totalForGoal` | |
| `calculateSummary` | `SummaryCalculator.calculate(…, asOf)` | savings через asOf |
| `calculateCategoryTotals` | `CategoryTotals.calculate` | «Без категории» |
| `isTransactionInDateRange` | `PeriodFilter` | lex ISO inclusive |

---

## 4. Особенности PWA (зафиксированы, **не** исправлять без согласования)

1. **Live today** в отдельных расчётах (`getGoalCurrentAmount` / `calculateSummary.savings` используют `getLocalDateString()`).
2. **Остатки счетов без фильтра asOf** — ledger «на все времена».
3. **Различия обработки пустой категории** — PWA calc допускает; Android-импортёр строже.
4. **Игнорирование `capitalization` в графике кредита** — график всегда аннуитет по ставке.

---

## 5. Golden fixtures + asOf

| ID | Файл |
|--|--|
| A | `SYNTH_budget_basic_v2_for_103.json` |
| B | `SYNTH_extended_v2_for_1029.json` |
| C | `SYNTH_calc_edge_v2_for_103.json` |

**asOf:** `2026-11-01`, `2026-12-05`, `2027-01-01`  
**Эталон JS:** `docs/android/golden/js-expected-103.json` ← `scripts/finance-golden-run.mjs`

---

## 6. APK приёмки (не в Git)

| | |
|--|--|
| version | **0.1.12 (13)** |
| Path | `android/manual-install/app-debug-103-v13.apk` |
| SHA-256 | `929A36D2A4360851F9FBD79D44E6F0022709B377421EDFF778AD90AE1DDE09BA` |

---

## 7. Риски

| ID | Статус |
|----|--------|
| R24 | **OPEN** |
| R11 | **CLOSED** |
| Полный ручной confirm extended 27 записей | → физ. проверка на UI (**10.4**) |
| Instrumented / process-kill / 16KB | NOT TESTED |

---

## 8. Следующий

Этап **10.4** — основной интерфейс (по разрешению владельца).
