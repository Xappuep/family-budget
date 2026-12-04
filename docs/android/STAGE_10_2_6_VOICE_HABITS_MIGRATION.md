# Этап 10.2.6 — Перенос голосовых привычек

**Статус:** DONE (приёмка владельцем **04.12.2026**)  
**Дата работ:** 04.12.2026  
**Базовый HEAD:** после публикации 10.2.5 `9572e3fe931101590217a07d6834ad26ac4dd09c`  
**Публикация:** `feat(android): complete stage 10.2.6 voice habits migration`

---

## 1. Цель

Таблица `voice_habits` в той же SQLCipher Room БД + атомарный импорт с финансами.  
Dictionary `version: 1` ≠ financial `schemaVersion` ≠ Room version. Без UI редактора / speech (10.5) / мастера (10.2.7).

---

## 2. Приёмка (04.12.2026)

| Проверка | Результат |
|----------|-----------|
| Room v4 — таблица `voice_habits` | **PASS** |
| Миграция v3 → v4 | **PASS** |
| Сохранение финансовых данных и контрольных записей | **PASS** |
| Совместная транзакция импорта финансов и голосовых привычек | **PASS** |
| Unit-тесты | **PASS** 27/27 |
| Debug/Release/R8/Lint | **PASS** |
| Отсутствие Debug-диагностики в Release | **PASS** |
| PWA regression | **PASS** 138/138 |
| Pages allowlist | **PASS** 36 |
| Redmi Debug **0.1.8 (9)** voice self-check | **PASS=9, FAIL=0, NOT_TESTED=0** |
| Instrumented emulator 10.2.5 / 10.2.6 | **NOT TESTED** |
| Runtime 16 КБ | **NOT TESTED** |
| Два независимых прогона исправленной самопроверки | **не подтверждены отдельно** |

### Успешные сценарии Redmi 0.1.8 (9)

1. Совместный импорт финансов и словаря  
2. ABSENT на пустом словаре  
3. EMPTY mappings  
4. CORRUPT — состояние БД до и после без изменений  
5. Rollback общей транзакции при ошибке записи привычки  
6. ABSENT + existing без подтверждения — отмена  
7. ABSENT + existing с подтверждением — очистка  
8. Сохранность probe изолированной БД  
9. Сохранность контрольных записей основной БД  

payloads `reboot-ctrl@1796402916700` / `upgrade-ctrl@1796402916700` — **сохранены**.

### Исправление диагностики 0.1.7 (8)

Первичная сборка Redmi: Voice **5 PASS / 2 FAIL** — дефект **диагностики** (утечка состояния между сценариями; CORRUPT требовал пустую БД).  
Продуктовая политика ABSENT/CORRUPT была корректна.  
Исправлено в **0.1.8 (9)**: изоляция сценариев; сравнение до/после; rollback mid-tx; cancel/confirm раздельно; сообщения «ожидалось / фактически».

---

## 3. VoiceHabitEntity

| PWA field | Room | Тип |
|-----------|------|-----|
| id | id | TEXT PK (исходный) |
| phrase | phrase | TEXT |
| normalizedPhrase | normalizedPhrase | TEXT UNIQUE |
| category | category | TEXT |
| createdAt | createdAt | TEXT |
| updatedAt | updatedAt | TEXT |
| *(array index)* | sourceIndex | INTEGER |

Порядок mappings через `sourceIndex` (tie-break равной длины в PWA longest-match).

---

## 4. Миграция Room

| | |
|--|--|
| v3 → v4 | `MIGRATION_3_4` CREATE `voice_habits` + indexes |
| Цепочка | 1→2→3→4 сохранена |
| Destructive | запрещён |
| DEK / probe / finance | без изменений |
| Schema export | `EncryptedDatabase/4.json` |

---

## 5. Валидация ABSENT / EMPTY / PRESENT / CORRUPT

| Состояние | Правило |
|-----------|---------|
| ABSENT | ключ отсутствует |
| EMPTY | version=1, mappings=[] |
| PRESENT | непустой валидный массив |
| CORRUPT | ключ есть, но битый (вкл. `null`) → abort всего импорта |

Строго: не генерировать id/даты; не silently skip; normalizedPhrase ≡ PWA normalizer; unique id и unique normalizedPhrase внутри словаря.  
Глобальная уникальность с финансовыми ID **не** требуется (как в PWA).

---

## 6. Атомарность

`FinanceRepository.replaceAllFinanceAndHabits` — одна Room transaction (финансы + привычки).  
Ошибка любой записи → полный rollback.  
`PRESENT_NOT_IMPORTED` больше не успешный итог полного импорта.

| Сценарий | Исход |
|----------|--------|
| Пустая БД + ABSENT | финансы OK, словарь пуст → `ABSENT` |
| EMPTY | clear habits → `EMPTY` |
| PRESENT | import N → `IMPORTED` |
| ABSENT + existing без confirm | cancel до записи → `IMPORT_CANCELLED` |
| ABSENT + existing + confirm | clear → `ABSENT_WITH_EXISTING_CLEARED` |
| CORRUPT | reject, БД не меняется |

User Replace непустой production DB запрещён до 10.12 (только synth).

---

## 7. Debug APK приёмки (не в Git)

| | |
|--|--|
| version | **0.1.8 (9)** |
| Path | `android/manual-install/app-debug-1026-v9.apk` (локально) |
| SHA-256 | `E148ED0057B595DF7AE10DA37157642A9E142317E1E7D86117228DA120266E17` |

---

## 8. Риски

| ID | Статус |
|----|--------|
| R24 | **OPEN** |
| R11 | **CLOSED** |
| voice UI / speech | 10.5 |
| Import wizard | → 10.2.7 |
| User Replace | до 10.12 запрещён |
| Instrumented emulator | NOT TESTED |

---

## 9. Ограничения соблюдены

PWA не менялась; реальный JSON не запрашивался; мастер UI — 10.2.7.
