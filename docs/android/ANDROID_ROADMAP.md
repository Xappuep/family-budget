# Android Roadmap — этапы 10.1 … 10.14

**10.1 DONE** (03.12.2026).
**10.2 DONE** (05.12.2026) · **10.2.1–10.2.9 DONE** · **10.3 DONE** (05.12.2026) · **10.4 DONE** (06.12.2026) · **10.5 DONE** (06.12.2026) · **10.6 DONE** (06.12.2026) · **10.7–10.14 PLANNED**.
**Этап 9 OPTIONAL**. PWA **0–8.2 DONE**. **R11 CLOSED**. **R24 OPEN**.
Архитектура утверждена **03.12.2026**. Матрица стека — **10.2.1**. Каркас — `STAGE_10_2_2_ANDROID_SCAFFOLD.md`.

### Scope первого полноценного APK (утверждено)

В первый полноценный APK входят **все** согласованные функции ниже (10.2–10.13), включая расширения относительно PWA.
**Автоматическое сокращение scope запрещено.** Любое исключение — только отдельным решением владельца.

---

## 10.1 — Аудит и проектирование — DONE (03.12.2026)

| | |
|--|--|
| **Цель** | Документы, архитектура, миграция, риски |
| **Не входит** | Android-проект, правки PWA |
| **Приёмка** | Принято владельцем 03.12.2026 после независимой проверки и устранения замечаний |
| **Следующий** | 10.2 — только по отдельному заданию |

---

## 10.2 — Хранилище и миграция данных — DONE (05.12.2026)

| | |
|--|--|
| **Цель** | Каркас `android/`, Room+SQLCipher CE, **точный импорт** PWA JSON schemaVersion **2** |
| **Зависимости** | Приёмка 10.1 |
| **Не входит** | Порт финансового ядра; golden calc; UI продукта; пользовательский Replace реальных данных |
| **Replace** | До 10.12 — **запрещён** на пользовательской БД; в 10.2 только synth/test DB |
| **Приёмка 10.2** | Владелец 05.12.2026 с ограничениями (см. 10.2.9); полный confirm extended → 10.3 |

**Явно не требовать** в 10.2: calc parity — **10.3**. Объём **10.3–10.14** не меняется.

### Подэтапы 10.2

#### 10.2.1 — Подготовка среды и проверка совместимости — DONE (03.12.2026)

| | |
|--|--|
| **Готовность** | Утверждённая матрица; внешний stack-probe (AAR/debug/release/R8/lint/tests) |
| **Приёмка** | Владелец 03.12.2026 |
| **Следующий** | 10.2.2 — только по отдельному заданию |

#### 10.2.2 — Создание базового Android-проекта — DONE (03.12.2026)

| | |
|--|--|
| **Готовность** | `android/` + pins 10.2.1; Lint классифицирован; Lifecycle **2.9.4**; Debug/Release/R8/lint/tests OK; merged manifest; Auto Backup rules; OSS notices |
| **Проверки владельца** | BlueStacks **PASS 14/14**; Redmi **PASS 10/10**; system bars OK; данные PWA OK после Pages deploy |
| **Pages / R11** | Actions allowlist deploy SUCCESS ([run 47206049882](https://github.com/Xappuep/family-budget/actions/runs/47206049882)); R11 **CLOSED** |
| **Отчёт** | `docs/android/STAGE_10_2_2_ANDROID_SCAFFOLD.md` |
| **Приёмка** | Владелец 03.12.2026. Следующий: 10.2.3 только по отдельному заданию. R24 и др. открыты |

#### 10.2.3 — Room, SQLCipher и Android Keystore — DONE (04.12.2026)

| | |
|--|--|
| **Готовность** | Unit 6/6; emulator instrumented 5/5; Redmi self-check 12/0/2; SQLCipher+Keystore; fail-closed; reboot/Upgrade B markers; Release 0.1.2 (3) R8 runtime; тема при update; npm 138; ELF/zipalign 16KB APK **PASS**. Runtime 16KB / Upgrade A / androidTest на Redmi — **NOT TESTED** |
| **Отчёт** | `docs/android/STAGE_10_2_3_ENCRYPTED_STORAGE.md` |
| **Приёмка** | Владелец 04.12.2026. **R24 OPEN** (runtime 16KB). Следующий: 10.2.4 только по разрешению |

#### 10.2.4 — Структура финансовой базы — DONE (04.12.2026)

| | |
|--|--|
| **Готовность** | Room v3; 5 finance tables; Long-копейки; `sourceIndex`; `MIGRATION_1_2`+`2_3`; emulator 4/4; Redmi 0.1.4(5) finance **4/0**, v2→v3 PASS, labels PASS, markers сохранены |
| **Отчёт** | `docs/android/STAGE_10_2_4_FINANCIAL_SCHEMA.md` |
| **Приёмка** | Владелец 04.12.2026. **R24 OPEN**. SafeInteger + global ID — на **10.2.5**. Следующий: 10.2.5 по разрешению |

#### 10.2.5 — Импорт JSON PWA 8.2 — DONE (04.12.2026)

| | |
|--|--|
| **Готовность** | schemaVersion 2; Long/SafeInteger; global ID; sourceIndex; FK reject; unit 23/23; Redmi 0.1.5(6) 5/0/1; controls PASS; npm 138; Pages 36 |
| **Отчёт** | `docs/android/STAGE_10_2_5_PWA_JSON_IMPORT.md` |
| **Приёмка** | Владелец 04.12.2026. Ложный NOT_TESTED (id vs payload) — fix в 0.1.6(7); **подтверждён на Redmi при 10.2.6** (JSON 6/6). Instrumented emulator NOT TESTED. **R24 OPEN** |

#### 10.2.6 — Перенос голосовых привычек — DONE (04.12.2026)

| | |
|--|--|
| **Готовность** | Room v4 `voice_habits`; MIGRATION_3_4; атомарный импорт; ABSENT/EMPTY/PRESENT/CORRUPT; unit 27/27; Redmi 0.1.8(9) **9/0/0**; Release DEX clean; npm 138; Pages 36 |
| **Отчёт** | `docs/android/STAGE_10_2_6_VOICE_HABITS_MIGRATION.md` |
| **Приёмка** | Владелец 04.12.2026. Instrumented emulator / runtime 16KB — **NOT TESTED**. **R24 OPEN**. Следующий: 10.2.7 по разрешению |

#### 10.2.7 — Мастер импорта и отчёт о переносе — DONE (04.12.2026)

| | |
|--|--|
| **Готовность** | SAF→preview→confirm→synth report; Redmi 0.1.10(11) PASS; lifecycle fix; unit 37/37; Release DEX clean |
| **Отчёт** | `docs/android/STAGE_10_2_7_IMPORT_WIZARD.md` |
| **Приёмка** | Владелец 04.12.2026. Instrumented / runtime 16KB — **NOT TESTED**. **R24 OPEN**. Следующий: 10.2.8 по разрешению |

#### 10.2.8 — Целостность, атомарность, повторный импорт — DONE (05.12.2026)

| | |
|--|--|
| **Готовность** | Redmi 0.1.11(12) integrity **8/0/0**; field compare; negatives; rollback; re-import; unit 40/40; Release DEX clean |
| **Отчёт** | `docs/android/STAGE_10_2_8_IMPORT_INTEGRITY.md` |
| **Приёмка** | Владелец 05.12.2026. Instrumented / process-kill mid-tx / 16KB — **NOT TESTED**. **R24 OPEN**. Следующий: 10.2.9 по разрешению |

#### 10.2.9 — Физическая проверка APK и приёмка — DONE (05.12.2026)

| | |
|--|--|
| **Готовность** | Redmi Debug 0.1.11(12); исправленный extended JSON; preview **27** записей; суммы income/expense/transfers; unit **41/41** |
| **Отчёт** | `docs/android/STAGE_10_2_9_FINAL_ACCEPTANCE.md` |
| **Приёмка** | Владелец 05.12.2026 **с ограничениями**: полный confirm→БД extended + controls после него → физ. приёмка **10.3**. Instrumented/process-kill/16KB — **NOT TESTED**. **R24 OPEN**. Этап **10.2 DONE** |

---

## 10.3 — Финансовое ядро — DONE (05.12.2026)

| | |
|--|--|
| **Цель** | Порт money/dates/deposit/credit/balances/summary **без изменения формул** |
| **Объём** | golden fixtures A/B/C; сравнение JS и Kotlin на asOf `2026-11-01` / `2026-12-05` / `2027-01-01`; остатки; вклады; кредиты; капитализация; округление; summary/categories |
| **Зависимости** | 10.2 (модели данных) |
| **Не входит** | Compose product UI; бюджеты |
| **Готовность** | Redmi Debug **0.1.12 (13)** finance **8/0/0**; import regression **6/0**; unit **62/62**; parity **20/20**; golden **9/9** zero-diff |
| **Автотесты** | Kotlin ↔ Node/JS golden (`scripts/finance-golden-run.mjs`) |
| **Отчёт** | `docs/android/STAGE_10_3_FINANCIAL_CORE.md` |
| **Приёмка** | Владелец 05.12.2026 **с ограничениями**: extended confirm 27 / instrumented / process-kill / 16KB — **NOT TESTED**. PWA quirks documented, not fixed. **R24 OPEN**. Следующий: **10.4** по разрешению |

---

## 10.4 — Основной интерфейс — DONE (06.12.2026)

| | |
|--|--|
| **Цель** | Compose: Главная \| Операции \| + \| Цели \| Ещё; CRUD паритет PWA |
| **Объём** | фильтры; CRUD с confirm; financial reset; light/dark; FormEditorSheet; unified history; synth persist |
| **Зависимости** | 10.3 |
| **Принятая сборка** | Debug **0.1.17 (18)** · SHA-256 `34106DBAE4F03356E5DDCA2E10E17638585874907CD6E63A261B8639D1E3BE8C` |
| **Отчёт** | `docs/android/STAGE_10_4_MAIN_INTERFACE.md` |
| **Приёмка** | Владелец Redmi Note 10 Pro **06.12.2026**, чек-лист **6/6 PASS**. unit 87/87 · npm 138/138 · Release PASS |
| **Ограничения** | R24 OPEN; 16KB / instrumented / process-kill / extended confirm 27 — **NOT TESTED** |
| **R24** | **OPEN** |

---

## 10.5 — Голосовой ввод и привычки — DONE (06.12.2026)

| | |
|--|--|
| **Цель** | Speech + parser parity + словарь привычек |
| **Объём** | preview/confirm; habits UI свёрнут + счётчик; search/edit/delete/clear; voice transfer; Long копейки |
| **Зависимости** | 10.4 |
| **Принятая сборка** | Debug **0.1.19 (20)** · SHA-256 `AC175F4A22580A17B3569246D1B9FC8C2E7744FDFC8F88525000BB3FD38D0A62` |
| **Отчёт** | `docs/android/STAGE_10_5_VOICE.md` |
| **Приёмка** | Владелец Redmi **06.12.2026**. ASR/MIUI system beeps — out of acceptance scope by owner decision |
| **Ограничения** | R24 OPEN; 16KB / instrumented / process-kill / extended 27 / offline ASR — **NOT TESTED** |
| **R24** | **OPEN** |

---

## 10.6 — Лицензирование — DONE (06.12.2026)

| | |
|--|--|
| **Цель** | FB2 + installation binding + trial + signed owner grant (по утверждению) |
| **Объём** | public K1 only; Android Installation ID; re-issue flow; License Manager совместим |
| **Зависимости** | 10.2 (install id storage), 10.4 (UI) |
| **Сборка** | Debug **0.1.20 (21)** · SHA-256 `D31A746B20D635F9C9AF19496BD6D1757E7E99821299900BAE115A7B3A6E40E2` |
| **Отчёт** | `docs/android/STAGE_10_6_LICENSING.md` |
| **Ограничения** | R24 OPEN; 7d trial на устройстве **NOT TESTED**; 16KB / instrumented / process-kill / extended 27 — **NOT TESTED** |
| **R24** | **OPEN** |
| **Приёмка** | Владелец 06.12.2026 на Redmi: trial start; A/B binding; FB2 user + owner grant; persist after reboot/finance reset; Installation ID; controls сохранены |

---

## 10.7 — Расширенная аналитика и отчёты

| Функция | Критерий приёмки |
|---------|------------------|
| Историческая аналитика | месяц / год / произвольный / вся история |
| Prev/next периоды | переключение работает |
| Детализация категорий | drill-down операций в категории |
| Сравнение периодов | сопоставимые интервалы для незавершённых периодов |
| Динамика доходов/расходов | отображение трендов |
| Динамика по категориям | изменение расходов по категории |
| Переводы | не в income/expense |
| Отчёт / PDF / системная печать | формирование отчёта + share/print (расширение PWA print) |

---

## 10.8 — Категории и шаблоны

| Функция | Критерий приёмки |
|---------|------------------|
| Адаптивные подсказки | частота общая + 90 дней + last used; поиск при вводе |
| Нормализация дублей регистра/пробелов | без порчи исходных строк истории без confirm |
| Управление | create / rename / merge / pin / hide / restore |
| Hide/delete из подсказок | **не** удаляет операции |
| Rename/merge | только после confirm |
| Шаблоны | название, тип, категория, счёт, комментарий, сумма optional; confirm перед записью |

---

## 10.9 — Планирование бюджета

| Функция | Критерий приёмки |
|---------|------------------|
| Добровольность | без лимитов app не ограничен |
| Общий месячный лимит | факт / остаток / near / over |
| Лимиты категорий | то же |
| История месяцев | доступна |

---

## 10.10 — Регулярные операции

| Функция | Критерий приёмки |
|---------|------------------|
| Recurring income/expense/payments | периодичность; фикс/уточняемая сумма |
| Календарь | предстоящие |
| Уведомления / reminders | вклады/кредиты; privacy when locked |
| Confirm / skip / reschedule | planned ≠ actual до confirm |
| Dedup | нет двойного создания одного платежа |

---

## 10.11 — Прогноз и сверка счетов

| Функция | Критерий приёмки |
|---------|------------------|
| Прогноз свободных средств | остатки + ожидаемые доходы − плановые расходы/обязательства/накопления; без double-count; пояснение источников |
| Сверка | расчётный vs факт vs разница |
| Корректировка | отдельная запись; не rewrite истории; не портит ordinary I/E analytics |

---

## 10.12 — Защита и резервное копирование

| Функция | Критерий приёмки |
|---------|------------------|
| PIN | opt-in |
| Биометрия | opt-in |
| Скрытие сумм | работает |
| Auto Backup exclude | finance/install/license/secrets (с 10.2 + verify здесь) |
| Автобэкап | на выбранное пользователем хранилище |
| Напоминания о бэкапе | |
| Зашифрованный экспорт **формат A** | полная Android-копия; passphrase; restore на новом устройстве без Keystore-only brick |
| Совместимый аварийный экспорт **формат B** | PWA schemaVersion 2 subset; ID/связи/порядок/копейки; тесты vs PWA 8.2 import |
| Неперенесённые Android-сущности / корректировки | явные предупреждения; не silent drop; корректировки ≠ ordinary I/E без правила |
| Предпросмотр импорта | |
| Отмена случайного удаления | undo / trash policy |
| Пользовательский Replace непустой БД | разрешён только после protected backup |
| Portable policy | license/installId/secrets по умолчанию не в ordinary portable backup |

---

## 10.13 — Android-виджеты

| Функция | Критерий приёмки |
|---------|------------------|
| Доступный остаток / доходы месяца / расходы месяца | |
| Shortcuts | расход / доход / голос |
| Lock | не обходят PIN/биометрию; не светят суммы при lock |

---

## 10.14 — Комплексная приёмка и выпуск APK

| | |
|--|--|
| **Цель** | E2E приёмка; signed APK; Legal update; сценарии A/B; подготовка к cutover C |
| **Зависимости** | 10.2–10.13 без вырезок scope |
| **Не входит** | этап 9; удаление PWA |
| **Приёмка** | протокол владельца; PWA сохранена; аварийный возврат: формат B → PWA import (test); доказано, что post-cutover Android ops не восстанавливаются из старого PWA JSON; формат A сохранён |

---

## Критический путь

`10.1 DONE → 10.2.1 (pre-flight) → 10.2.2…10.2.9 → 10.3 → … → 10.14`
Параллелить 10.5+ после 10.4 можно по ресурсам; scope APK не сокращать молча.

