# Синтетические JSON для приёмки 10.2 / 10.3 (НЕ реальные данные)

1. `SYNTH_finance_and_voice_habits.json` — валидные финансы + 2 голосовые привычки
2. `SYNTH_finance_without_voice_habits.json` — валидные финансы, ключ voiceHabits отсутствует
3. `SYNTH_corrupt_voice_habits.json` — повреждённый словарь (ожидается отказ)
4. `SYNTH_bad_finance_unknown_account.json` — неизвестный accountId (ожидается отказ)
5. **`SYNTH_extended_v2_for_1029.json`** — расширенный набор (10.2.9 + golden **Fixture B** 10.3). Для мастера импорта.
6. **`SYNTH_extended_v2_for_1029.etalon.json`** — эталон счётчиков/ID/сумм **только для сверки**. **Не импортировать**.
7. **`SYNTH_budget_basic_v2_for_103.json`** — golden **Fixture A** (10.3): счета + I/E + transfers, без целей.
8. **`SYNTH_calc_edge_v2_for_103.json`** — golden **Fixture C** (10.3): edge calc (leap/month-end/same-date/negative opening/large deposits).

Golden JS: `docs/android/golden/js-expected-103.json` (генерация: `node scripts/finance-golden-run.mjs`).  
asOf: `2026-11-01`, `2026-12-05`, `2027-01-01`.

Скопируйте файл п. 5 на телефон и откройте через мастер: **Ещё → Импорт данных из веб-версии**.
Сверяйте итоговый отчёт с эталоном (п. 6), а не только с preview импортёра.

**Ожидаемые счётчики (п. 5):** accounts 4 · transfers 4 · transactions 6 (income 2 / expense 4) · goals 4 · contributions 5 · voiceHabits 4.  
**Суммы (копейки):** income **12350000** · expense **3061689** · transfers **6125000**.
