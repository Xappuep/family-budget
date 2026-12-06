# Этап 10.4 — Основной интерфейс

**Статус:** DONE / ACCEPTED (06.12.2026)  
**Базовый HEAD (после публикации 10.3):** `fbcfa82`  
**Принятая сборка:** Debug **0.1.17** (`versionCode` **18**) · `android/manual-install/app-debug-104-v18.apk`  
**SHA-256:** `34106DBAE4F03356E5DDCA2E10E17638585874907CD6E63A261B8639D1E3BE8C`  
**R24:** OPEN · **R11:** CLOSED

---

## 1. Цель

Compose product UI: **Главная | Операции | + | Цели | Ещё** с CRUD-паритетом PWA inventory §1–6.  
Архитектура: Compose → ViewModel → `domain/finance` → `FinanceRepository` → Room/SQLCipher.  
Формулы 10.3 **не** изменялись. Room schema **без** bump. PWA **не** изменялась.

---

## 2. Приёмка владельца (Redmi Note 10 Pro, 06.12.2026)

Заключительный чек-лист: **6/6 PASS**.

Подтверждено:

- основной финансовый интерфейс;
- создание, редактирование и удаление финансовых операций;
- корректность расчётов;
- единая история доходов, расходов, переводов, пополнений вкладов и платежей по кредитам;
- сохранность тестовых данных после перезапуска и восстановление тестового режима;
- плавная прокрутка форм; доступность Cancel/Save при IME;
- возврат к заполненному черновику и выход без сохранения;
- сохранность контрольных записей `reboot-ctrl@1796402916700` / `upgrade-ctrl@1796402916700`.

Автопроверки на момент приёмки: unit **87/87**, npm **138/138**, Release **PASS**, lint **0 Error**.

---

## 3. Ключевые исправления (v14–v18)

| Fix | Содержание |
|-----|------------|
| A | Persist Debug synth (`debug_ui_synth`) без автозагрузки фикстуры |
| B | Unified operations history (`HistoryQuery`) |
| C | Visual: center +, FinanceColors, DatePicker, negatives |
| D | `FormEditorSheet` sticky Отмена/Сохранить + insets |
| E | Scroll overscroll guard + discard lifecycle (`FormDiscardGate`) |

---

## 4. Матрица паритета PWA (inventory §1–6)

| Функция PWA | Android | Статус |
|-------------|---------|--------|
| Nav + center + | `FamilyBudgetAppShell` | PASS |
| Theme | DataStore ThemeMode | PASS |
| Сводка / период / остатки | Home + SummaryCalculator | PASS |
| CRUD счетов / переводов / операций / целей | Screens + Repository | PASS |
| Quick Add + FormEditorSheet | QuickAddSheet | PASS |
| Импорт / financial reset | MoreScreen | PASS |
| Печать | stub entry | deferred → 10.7 |
| Voice | — | **10.5** |

---

## 5. Открытые ограничения (не закрыты приёмкой 10.4)

| | |
|--|--|
| **R24** | OPEN |
| Runtime 16KB page size | **NOT TESTED** |
| Instrumented 10.2.5–10.2.8 | **NOT TESTED** |
| Process-kill mid-transaction | **NOT TESTED** |
| Полный ручной confirm extended JSON 27 | **NOT TESTED** |

---

## 6. Следующий шаг

Этап **10.5** — голосовой ввод и голосовые привычки (по отдельному заданию).
