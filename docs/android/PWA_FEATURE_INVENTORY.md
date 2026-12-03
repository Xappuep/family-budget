# PWA 8.2 — полная инвентаризация функций

Документ этапа **10.1**. Источник истины: код репозитория `Xappuep/family-budget` (Application `8.2`, PWA RELEASE `20260809-3`).
Ни одна перечисленная функция не должна быть забыта при переносе на Android.

Секреты (private K1, owner raw code, registry tokens) **не** документируются и **не** копируются.

---

## 1. Навигация и оболочка

| Функция | Где | Поведение |
|--------|-----|-----------|
| Mobile App Shell | `index.html`, `ui.js`, `styles.css` | Нижняя навигация: Главная / Операции / **+** / Цели / Ещё |
| Desktop layout | `index.html`, CSS | Боковая/верхняя навигация, полные формы; desktop сохраняется |
| Quick Add sheet | `ui.js`, `transactions.js` | Кнопка «+» → расход/доход, сумма, категория, счёт; доп. поля по запросу |
| Theme toggle | `ui.js`, `THEME_STORAGE_KEY` | Светлая / тёмная; localStorage `familyBudgetTheme_v1` |
| Toast / confirm | `ui.js`, `app.js` | Уведомления и подтверждения опасных действий |
| **Печать финансовых отчётов** | `index.html` `#printButton`, `app.js` → `window.print()`, `styles.css` `@media print` | Desktop-кнопка печати; скрывает навигацию/формы/фильтры/mobile chrome; печатает summary/табличные секции |
| Version display | constants / UI | `APP_DISPLAY_VERSION = "8.2"` |

---

## 2. Счета и переводы

| Функция | Поля / логика | Файлы |
|--------|----------------|-------|
| Счета | `id`, `name`, `openingBalance` (копейки), optional `createdAt` | `accounts.js`, `state.js` |
| Остаток счёта | openingBalance ± income/expense ± transfers ± goal contributions | `calculations.js` → `getAccountBalance` |
| Переводы | `id`, `date`, `fromAccountId`, `toAccountId`, `amount`, `comment`, optional `createdAt` | `accounts.js` |
| Выбор счёта | последний использованный по `createdAt` операций | `getLastUsedTransactionAccountId` |
| CRUD UI | desktop + mobile формы; удаление с проверками связей | `index.html`, `accounts.js` |
| Редактирование / удаление переводов | confirm при удалении | `accounts.js` / UI actions |

---

## 3. Операции (доходы / расходы)

| Функция | Поля | Файлы |
|--------|------|-------|
| Транзакция | `id`, `date` (YYYY-MM-DD), `type` (`income`\|`expense`), `amount` (копейки > 0), `category`, `member`, `comment`, `accountId`, optional `createdAt` | `transactions.js` |
| Сортировка | `date` desc → `createdAt` desc → индекс | `sortTransactionsNewestFirst` |
| Группировка по дате | mobile feed | `groupTransactionsByDate` |
| Фильтры | период / тип / поиск (desktop) | `transactions.js`, UI |
| Редактирование | форма + `updateTransaction` | `editTransaction` / `updateTransaction` |
| Удаление | `window.confirm` → filter out | `deleteTransaction` |
| Write guards | после trial — только просмотр | `requireFinancialWriteAccess` на create/update/delete |

Категории в PWA — **строки на операции**, без отдельной сущности Category. Подсказки Quick Add: `QUICK_ADD_CATEGORIES` в `constants.js`.

**Паритет Android:** фильтры, edit, delete с подтверждением, write guards — обязательны в 10.4 (не только «список операций»).

---

## 4. Цели: вклады и кредиты

| Тип | Ключевые поля | Расчёт |
|-----|---------------|--------|
| `deposit` | `name`, `target`, `initialAmount`, `annualRate` (0–100), `openedAt`, `balanceAsOf`, `capitalization` (`monthly`\|`none`), `deadline`, `comment`, `createdAt` | `calculateDeposit` — % до deadline, UTC-даты, капитализация |
| `credit` | те же каркасные поля; schedule платежей | `calculateCreditSchedule`, `getCreditPaymentDates` |
| Нормализация | `normalizeGoal` | дефолты openedAt/balanceAsOf/capitalization |

Платежи/взносы по целям: сущность **contributions**.

---

## 5. Взносы / платежи по целям (contributions)

| Поле | Тип |
|------|-----|
| `id` | string |
| `goalId` | FK → goal |
| `accountId` | FK → account (списывает остаток) |
| `date` | YYYY-MM-DD |
| `amount` | копейки > 0 |
| `source` | text |
| `comment` | text |
| `createdAt` | optional ISO |

Связь: contribution уменьшает баланс счёта и увеличивает прогресс цели (`getGoalContributionsTotal`).

---

## 6. Аналитика и дашборд

| Функция | Периоды | Файлы |
|--------|---------|-------|
| Summary | month / year / custom / all | `analytics.js`, `calculateSummary` |
| Категории | totals по type + dateRange | `calculateCategoryTotals` |
| Mobile dashboard | остаток основного счёта, recent txs, goals label | `analytics.js` |
| Переводы | **не** считаются income/expense в summary | `calculateSummary` |

**Ограничение PWA 8.2:** нет сравнения периодов, динамики по категориям, drill-down как отдельного продукта — это **новые** требования Android (см. roadmap 10.7).

---

## 7. Быстрое добавление и голосовой ввод

| Функция | Файлы |
|--------|-------|
| Quick Add form | `index.html`, `transactions.js`, `ui.js` |
| Voice capture | `voice.js` — Web Speech API браузера |
| Parser | `voice-parser.js` — сумма, тип, категория, дата, счёт, комментарий |
| Preview + confirm | обязательны до записи |
| Habit learning prompt | рядом с Category в Quick Add |

Offline speech **не гарантируется** (зависит от браузера/ОС).

---

## 8. Словарь голосовых привычек

Хранилище: localStorage `familyBudgetVoiceHabits_v1` (не financial schema).

```json
{
  "version": 1,
  "mappings": [
    {
      "id": "...",
      "phrase": "...",
      "normalizedPhrase": "...",
      "category": "...",
      "createdAt": "ISO",
      "updatedAt": "ISO"
    }
  ]
}
```

CRUD: create/update/delete/clear; нормализация ё/е, регистр; longest match.
Входит в **текущий** financial export как top-level `voiceHabits` (см. `backup.js`).

---

## 9. PWA / offline / install

| Функция | Файлы |
|--------|-------|
| manifest | `manifest.webmanifest` |
| Service Worker | `service-worker.js` — APP_SHELL, RELEASE `20260809-3` |
| Install UX | `pwa.js` — вкладка «Ещё» |
| Controlled update | SKIP_WAITING по подтверждению |
| Offline shell | кэш `family-budget-shell-20260809-3` |

---

## 10. Резервное копирование (PWA)

| Действие | Содержание |
|----------|------------|
| Export | `{ application, version: 2, exportedAt, data: state, voiceHabits? }` |
| Import | validate → confirm → replace financial state + optional voiceHabits |
| Max size | 5 MB |
| Encryption | **нет** (пользователь предупреждается) |

**Не** входит в export: access/license proofs, installationId, theme, trial metadata, owner hash internals, public/private keys.

---

## 11. Trial / лицензирование / Installation ID

| Механизм | Поведение |
|----------|-----------|
| Trial | 7×24h с `firstStartedAt`; `maxSeenAt` против отката часов |
| Expired | read-only финансы; export/reset разрешены |
| Owner code | SHA-256 нормализованного кода vs `OWNER_FULL_APP_CODE_SHA256`; **не** привязан к installationId |
| FB2 license | ECDSA P-256/SHA-256; payload с **обязательным** `installationId` |
| Installation ID | random UUID; IDB `meta/installation` + LS `familyBudgetInstallation_v1` |
| verifiedAccess | runtime-only; stored entitlements не доверяются |
| License Manager | local `127.0.0.1`, не в APP_SHELL |

UI: «Активация и промокоды», Copy Installation ID, Legal.

---

## 12. Правовая информация

Legal **v3** / 09.08.2026 в `index.html` + `legal.js`:

- правообладатель;
- конфиденциальность (local-first, trial/license, Installation ID, GitHub Pages, speech);
- условия использования (trial, activation codes, installation binding);
- сторонние сервисы.

---

## 13. Financial reset («Очистить всё»)

Очищает: financial state, voice habits.
**Не** очищает: access/license proofs, installationId, trial clocks.
Реализация: `backup.js` `resetAllData` + `resetFinancialPersistence` / `clearIndexedDbFinancialState` (только financial meta).
UI: desktop `#resetButton` / mobile reset; **confirm** перед выполнением.
Импорт: confirm «заменит текущие данные».
Экспорт: confirm о незашифрованном файле.

**Паритет Android:** reset + confirms обязательны; лицензия/Installation ID сохраняются.

---

## 14. Валидация и write guards

- Import validation: уникальные ID, даты, суммы в копейках, FK счетов/целей (`storage.js`).
- Mutation guards на transactions/accounts/goals/contributions/backup/voice/ui.
- Money: `rublesToMinor` / `minorToRubles` — хранение в **целых копейках**, без повторного ×100 при schemaVersion 2.

---

## 15. Архитектура хранения PWA

| Данные | Где |
|--------|-----|
| Financial state | IndexedDB `familyBudgetDB` / `appState` (+ legacy LS migration) |
| Access | IDB `meta/access` + LS `familyBudgetAccess_v1` |
| Installation | IDB `meta/installation` + LS `familyBudgetInstallation_v1` |
| Theme | LS only |
| Voice habits | LS only (+ optional in backup JSON) |
| Backend marker | LS `familyBudgetStorageBackend_v1` |

Financial `schemaVersion = 2` ≠ Access record `version = 2`.

---

## 16. Известные ограничения PWA (сохранить в Android-плане)

- Soft licensing / client JS модифицируем.
- Full site data wipe → новый Installation ID → перевыпуск user license.
- Нет hardware fingerprint.
- Нет server activation / remote revocation.
- Voice offline не гарантирован.
- Backup JSON не шифруется.
- Owner hash публичен в исходниках (см. security audit в ANDROID_RISK_REGISTER.md).

---

## 17. Функции, которых ещё нет в PWA (новые Android-требования)

Не путать с «забытыми» — это **расширения** этапа 10.x (все входят в первый полноценный APK, пока владелец явно не исключит):

- историческая аналитика / детализация категорий / сравнение периодов / динамика;
- адаптивные категории + управление (create/rename/merge/pin/hide/restore);
- шаблоны операций;
- месячные бюджеты;
- регулярные операции + напоминания;
- прогноз свободных средств;
- сверка счетов + корректирующая запись;
- сворачиваемые голосовые привычки + счётчик + поиск (UX-усиление);
- PIN / биометрия / скрытие сумм;
- автобэкап + напоминания + encrypted export + preview import + undo удаления;
- Android-виджеты;
- отчёт/PDF/системная печать (развитие PWA print);
- APK install (не PWA).

---

## Чеклист приёмки паритета PWA → Android

Каждая строка разделов 1–15 должна иметь статус: **ported / improved / deferred with owner approval**.
