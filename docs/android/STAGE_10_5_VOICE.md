# Этап 10.5 — Голосовой ввод и голосовые привычки

**Статус:** DONE / ACCEPTED (06.12.2026)  
**Публикация:** commit `561622226637b2a4db0abf1f27f9025e21d1bc7c` · https://github.com/Xappuep/family-budget/commit/561622226637b2a4db0abf1f27f9025e21d1bc7c  
**Базовый HEAD (после публикации 10.4):** `0bf86c0`  
**Принятая сборка:** Debug **0.1.19** (`versionCode` **20**) · `android/manual-install/app-debug-105-v20.apk`  
**SHA-256:** `AC175F4A22580A17B3569246D1B9FC8C2E7744FDFC8F88525000BB3FD38D0A62`  
**R24:** OPEN · **R11:** CLOSED · Pages workflow **#13** SUCCESS (allowlist 36)

---

## 1. Приёмка владельца (Redmi Note 10 Pro, 06.12.2026)

Подтверждено:

- распознавание рублей и копеек;
- доходы и расходы;
- категория «Зарплата» (словоформы);
- голосовые переводы между счетами;
- голосовые привычки;
- остальные пункты чеклиста — без замечаний;
- controls: `reboot-ctrl@1796402916700` / `upgrade-ctrl@1796402916700` сохранены.

**Системный звук ASR/MIUI** снят с контроля решением владельца (сложность безопасного отключения). Не считается технически устранённым; дальнейшая разработка mute системных beeps **не** ведётся и **не** входит в критерии приёмки.

---

## 2. Реализовано

| Область | Содержание |
|---------|------------|
| Parser | `VoiceTransactionParse` — Long копейки, stem категорий, transfer |
| ASR | `SpeechRecognizer` ru-RU; prefer offline + consent; RECORD_AUDIO runtime |
| Habits | match/upsert/UI; learn только после Save |
| UI | mic в Quick Add; Ещё → привычки; настройка звуков приложения (default mute) |

PWA / Room schema / формулы 10.3 **не** изменялись.

---

## 3. Открытые ограничения (не закрыты приёмкой 10.5)

| | |
|--|--|
| **R24** | OPEN |
| Runtime 16KB | **NOT TESTED** |
| Instrumented 10.2.5–10.2.8 | **NOT TESTED** |
| Process-kill mid-tx | **NOT TESTED** |
| Extended confirm JSON 27 | **NOT TESTED** |
| Offline ASR guarantee | **NOT TESTED** / не обещаем |
| Системные beeps ASR | ограничение API; вне scope |

---

## 4. Следующий шаг

Этап **10.6** — лицензирование.
