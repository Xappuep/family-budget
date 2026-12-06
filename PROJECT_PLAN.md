# Family Budget — Project Plan

Статус проекта:
локальный браузерный калькулятор семейного бюджета, который постепенно преобразуется в mobile-first приложение.

Главная цель:
создать максимально простой семейный финансовый инструмент, удобный для ежедневного использования со смартфона и практически не требующий эксплуатационных расходов.

---

## Основные принципы

### 3.1. Local-first

По умолчанию данные пользователя хранятся локально.

На текущем этапе сервер, аккаунты пользователей и облачная синхронизация не требуются.

Добавление backend допускается только отдельным будущим решением владельца проекта.

### 3.2. Минимальные эксплуатационные расходы

Архитектура должна по возможности обходиться без:

* платных API;
* обязательного сервера;
* постоянной базы данных в облаке;
* AI API для повседневных операций;
* ежемесячных инфраструктурных расходов.

### 3.3. Mobile-first

Основной будущий сценарий использования — смартфон.

Desktop-версия при этом должна сохраниться и оставаться работоспособной.

Нельзя просто уменьшать desktop UI.

Для смартфона должен существовать отдельный UX, похожий на обычное мобильное приложение.

### 3.4. Сохранение бизнес-логики

Существующие:

* расчёты;
* счета;
* переводы;
* доходы;
* расходы;
* вклады;
* кредиты;
* финансовые цели;
* платежи;
* аналитика;
* резервные копии

не должны переписываться только ради изменения внешнего вида.

UI должен использовать существующую бизнес-логику.

### 3.5. Простота повседневного использования

Самое частое действие пользователя:

добавить расход или доход.

Оно должно выполняться максимально быстро.

Целевой сценарий:

открыть приложение → нажать "+" или микрофон → ввести/сказать операцию → подтвердить → закрыть приложение.

### 3.6. Безопасность изменений

Каждый этап выполняется отдельно.

После каждого этапа:

* запускаются тесты;
* проверяется desktop;
* проверяется mobile;
* составляется отчёт;
* работа останавливается до следующего решения владельца проекта.

### 3.7. Cache-busting frontend assets

Локальные `styles.css` и `*.js` в `index.html` подключаются с единым query-параметром версии (`?v=…`).

Перед публикацией (в т.ч. GitHub Pages) при любом изменении frontend CSS/JS нужно обновить **одно и то же** значение версии у всех локальных assets.

Случайную версию на каждый запрос не использовать. Build pipeline для этого не требуется.

---

## Целевая мобильная навигация

На смартфоне основной интерфейс должен иметь нижнюю фиксированную панель:

Главная | Операции | + | Цели | Ещё

### Главная

Показывает только наиболее важную информацию:

* доступный остаток;
* доходы текущего периода;
* расходы текущего периода;
* накопления;
* количество активных финансовых целей;
* последние операции.

Главная не должна превращаться в длинную аналитическую страницу.

### Операции

Содержит:

* расходы;
* доходы;
* поиск;
* фильтры;
* историю операций.

На мобильном таблицы должны в дальнейшем быть заменены карточками/лентой операций.

### Центральная кнопка "+"

Главное действие приложения.

В конечной архитектуре открывает быстрое добавление операции.

На первом этапе допускается переключение на раздел операций и переход к существующей форме.

### Цели

Содержит:

* накопительные цели;
* вклады;
* кредиты;
* связанные пополнения и платежи.

### Ещё

Содержит редко используемые функции:

* счета;
* переводы;
* аналитика;
* экспорт;
* импорт;
* резервные копии;
* печать;
* настройки;
* выбор темы;
* очистка данных.

---

## Дорожная карта

### Этап 0. Существующая функциональная база — DONE

Уже существуют:

* счета;
* переводы;
* доходы;
* расходы;
* финансовые цели;
* вклады;
* кредиты;
* платежи/пополнения;
* аналитика;
* светлая и тёмная темы;
* импорт;
* экспорт;
* резервная копия;
* локальное хранение;
* автоматические тесты;
* разделение JS на функциональные модули.

### Этап 1. Mobile App Shell — DONE

Цель:

превратить мобильный интерфейс из длинной desktop-страницы в оболочку мобильного приложения.

В рамках этапа:

* компактная мобильная шапка;
* нижняя фиксированная навигация;
* разделы:

  * Главная;
  * Операции;
  * Цели;
  * Ещё;
* центральная кнопка "+";
* скрытие старой верхней навигации на телефоне;
* отображение только активного мобильного раздела;
* сохранение существующего desktop UI;
* сохранение всей существующей функциональности.

Не входит:

* новый дизайн сводки;
* bottom sheet добавления операции;
* голосовой ввод;
* новая лента операций;
* PWA;
* IndexedDB.

### Этап 2. Mobile Dashboard — DONE

Переделка главного экрана смартфона.

Вместо четырёх крупных последовательных карточек:

* один основной баланс;
* компактные показатели доходов/расходов;
* накопления;
* активные цели;
* последние операции.

Цель — наиболее важная финансовая информация должна помещаться примерно на одном мобильном экране.

Пользовательская проверка успешно завершена: newest-first на Главной и во вкладке «Операции», сценарий 100→200→300, сохранение порядка после reload, приоритет финансовой даты над временем создания.

### Этап 3. Быстрое добавление операции — DONE

Создать мобильный bottom sheet / modal:

* расход / доход;
* сумма;
* категория;
* счёт;
* дата;
* дополнительные поля.

Автоматически подставлять:

* сегодняшнюю дату;
* последний используемый счёт;
* при возможности — последние значения.

Редко используемые поля убрать под "Дополнительно".

Пользовательская проверка успешно завершена: Quick Add, валидация, сортировка, несколько счетов, `createdAt` для выбора счёта.

### Этап 4. Mobile Transaction Feed — DONE

На телефоне отказаться от desktop-таблицы операций.

Использовать мобильную ленту карточек.

Пример:

Продукты
Пятёрочка
Основная карта
−2 450 ₽

Desktop-таблицу сохранить для больших экранов.

Пользовательская проверка успешно завершена.

### Этап 5. Mobile Goals & Accounts — DONE

Переработать мобильное представление:

* финансовых целей;
* вкладов;
* кредитов;
* счетов;
* переводов.

Формы не должны постоянно занимать экран.

Создание и редактирование открываются только по запросу пользователя.

Пользовательская проверка успешно завершена: mobile goals/accounts, transient forms, category chips, menu stacking, cache-busting на физическом Android.

### Этап 6. Voice Input v1 — DONE

Добавить голосовой ввод без обязательного AI API.

Целевой сценарий:

пользователь говорит:

"Продукты 2450 рублей с основной карты"

Система преобразует речь в текст и локально разбирает:

* тип операции;
* сумму;
* категорию;
* счёт;
* дату;
* комментарий при наличии.

Перед записью обязательно показать подтверждение.

Никогда автоматически не создавать финансовую операцию только по результату распознавания речи.

Архитектура:

Speech-to-Text
↓
текст
↓
локальный parser
↓
предпросмотр
↓
подтверждение пользователя
↓
сохранение операции

AI API на данном этапе не использовать.

Пользовательская проверка успешно завершена на физическом Android: SpeechRecognition, parser, preview, confirm-only save, Home Voice CTA, Quick Add без autofocus, category disclosure, menu clamp.

### Этап 6.1. Локальный словарь привычек — DONE

Позволить системе запоминать типичные соответствия.

Пример:

Пятёрочка → Продукты
Лента → Продукты
Лукойл → Транспорт
Яндекс Go → Транспорт

Словарь хранить локально.

В дальнейшем возможно автоматическое обучение словаря на исправлениях пользователя.

Пользовательская проверка успешно завершена на физическом Android: локальные голосовые привычки, prompt рядом с Category, create/update/cancel, управление словарём.

### Этап 7. PWA — DONE

Превратить веб-приложение в устанавливаемое Progressive Web App.

Предусмотреть:

* manifest;
* service worker;
* иконку;
* standalone display;
* работу с домашнего экрана телефона;
* базовый offline-режим.

Не переписывать приложение на React Native только ради установки на телефон.

Сначала проверить реальную эксплуатацию PWA.

Пользовательская проверка на физическом Android успешно подтвердила: install через Chrome, standalone, запуск с иконки, offline app shell, операции online/offline, сохранение localStorage, controlled PWA update (включая обновление до PWA 7.1) и сохранность данных после обновления.

### Этап 8. IndexedDB — DONE

После стабилизации интерфейса рассмотреть миграцию основного хранения:

localStorage → IndexedDB.

Причины:

* рост истории операций;
* структурированные данные;
* долгосрочное использование;
* будущая масштабируемость.

Миграция должна быть обратимо и безопасно спроектирована.

Нельзя потерять существующие пользовательские данные.

Пользовательская проверка на физическом Android успешно подтвердила:

* автоматическую миграцию legacy localStorage → IndexedDB;
* сохранность существующих данных после миграции;
* IndexedDB как primary source of truth;
* отображение «Хранилище: IndexedDB»;
* обычные новые операции;
* быстрые последовательные записи;
* persistence queue;
* закрытие и повторный запуск PWA;
* работу IndexedDB offline;
* сохранение offline-операций;
* export JSON;
* import JSON;
* сохранение импортированных данных после перезапуска;
* reset;
* отсутствие повторной legacy migration после reset;
* восстановление из backup;
* исправление race condition между pending save и reset;
* физическую проверку race fix: операция 777 ₽ была создана непосредственно перед «Очистить всё», после перезапуска она НЕ восстановилась.

Автоматические тесты после финальной коррекции: 73 pass / 0 fail.

### Архитектурный статус после Этапа 8

Основное финансовое хранилище: IndexedDB.

* Database: `familyBudgetDB`
* DB version: `1`
* Stores: `appState`, `meta`

Runtime business logic продолжает работать через единый `state`.

Theme: localStorage.

Voice habits: localStorage.

Приложение остаётся:

* local-first;
* offline-capable;
* без backend;
* без обязательной регистрации;
* без облачной БД.

### Этап 8.1. Trial / Licensing / Promo / Legal — DONE

Цель Version 8.1:

* локальный пробный период 7 × 24 часа с первого запуска 8.1;
* soft licensing (не DRM): промокод / owner activation через SHA-256 hash;
* после истечения trial — read-only для финансовых изменений, данные сохраняются;
* блоки Access / Promo / Legal во вкладке «Ещё» и на desktop;
* export с предупреждением о незашифрованном JSON;
* reset финансовых данных не сбрасывает trial/license.

Пользовательская проверка на физическом Android успешно подтвердила:

* PWA успешно обновлена до версии 8.1;
* RELEASE `20260809-1` работает корректно;
* старые IndexedDB финансовые данные сохранились;
* trial отображается корректно;
* новый финансовый write в trial работает;
* данные сохраняются после закрытия и повторного запуска;
* financial reset НЕ запускает trial заново;
* access metadata сохраняется отдельно от financial state;
* export/import продолжают работать;
* правовая информация доступна и корректно отображается;
* light/dark темы работают;
* promo/activation UI работает;
* owner FULL_APP activation успешно подтверждена;
* после financial reset и повторного запуска лицензия сохранилась;
* активированный доступ не возвращается в trial.

Автоматические тесты перед публикацией: 95 pass / 0 fail.

#### Архитектура Version 8.1

* Financial storage: IndexedDB / `familyBudgetDB`
* Financial schemaVersion: `2`
* Access metadata: IndexedDB `meta/access` + localStorage `familyBudgetAccess_v1`
* Trial: 7 × 24 часа
* Access modes: `trial` / `licensed` / `expired`
* Owner installation: `FULL_APP` entitlement
* Promo: local SHA-256 validation
* Raw owner code: НЕ хранится в GitHub
* Legal information: v1 / 09.08.2026
* Application version: `8.1`
* PWA release: `20260809-1`

#### Известные ограничения

* полная ручная очистка всех site data может сбросить local-only trial;
* client-side access control можно обойти модификацией JavaScript;
* это soft licensing, а не DRM;
* более строгая коммерческая лицензия потребует отдельного решения;
* backend без согласования владельца не добавлять;
* будущие theme packs через entitlements пока не реализуются (только CSS-переменные позже, без theme store сейчас).

Не входит:

* Этап 9 / sync;
* backend;
* платные API / AI API;
* store тем оформления.

### Этап 8.2. Offline Signed User Licenses / License Manager — DONE

Цели:

* уникальные пользовательские лицензии;
* offline digital signature (ECDSA P-256 / SHA-256, Web Crypto);
* локальный License Manager владельца (`npm run license-manager` / `LICENSE_MANAGER.cmd`);
* сохранение owner activation Version 8.1 как аварийного/административного способа;
* future entitlement architecture (`FULL_APP`, `THEME_*`, `FEATURE_*`);
* отсутствие backend;
* отсутствие пользовательской регистрации.

Автоматические тесты до физической приёмки Version 8.2: **138 pass / 0 fail**.

Пользовательская проверка на физическом устройстве успешно подтвердила:

* обновление существующей PWA 8.1 → 8.2;
* сохранность существующих финансовых данных;
* сохранность owner activation после обновления;
* отображение `APP_DISPLAY_VERSION` 8.2;
* создание и сохранение случайного Installation ID;
* работу кнопки «Копировать ID»;
* корректное отображение Legal v3;
* light/dark темы;
* обычные финансовые операции после миграции;
* запуск локального License Manager;
* выпуск индивидуальной подписанной FULL_APP license;
* Installation A: signed license успешно активирована;
* Installation B: тот же FB2 token отклонён с installation mismatch;
* подтверждено, что лицензия, выпущенная для Installation A, не активируется на Installation B;
* после financial reset Installation A: финансовые данные очищены; Installation ID сохранился; signed FULL_APP license сохранилась;
* после restart лицензия остаётся действующей.

#### Финальная архитектура Version 8.2

* Application: `8.2`
* PWA RELEASE: `20260809-3`
* PWA cache: `family-budget-shell-20260809-3`
* User license: ECDSA P-256 / SHA-256 signed FB2 token (`FB2.<payloadBase64Url>.<signatureBase64Url>`)
* User FULL_APP license: **installation-bound**
* Installation identity: random UUID (не hardware fingerprint)
* Installation storage: IndexedDB `meta/installation` + localStorage `familyBudgetInstallation_v1`
* Access schema: `v2` (отдельно от financial)
* Financial schemaVersion: `2`
* Signing key: K1 private key — local only / ignored (`.local-secrets/`)
* Application: только K1 public JWK (`LICENSE_PUBLIC_KEYS`)
* Owner activation: отдельный административный доступ, **НЕ** привязан к Installation ID
* User signed license: обязательная привязка к Installation ID
* License Manager: local-only / `127.0.0.1`
* Registry: `.local-secrets/licenses-registry.json` (ignored)
* Runtime `verifiedAccess` пересчитывается при каждом запуске; stored `entitlements` сами по себе НЕ дают доступ
* Legal information: v3 / 09.08.2026

#### Если K1 private key потерян

* ранее выданные K1 licenses продолжат проверяться существующим public key;
* новые K1 licenses выпустить будет невозможно;
* в будущем можно создать K2 и добавить его public key, не удаляя K1 public key.

#### Известные ограничения Version 8.2

* полная ручная очистка ВСЕХ site data удаляет Installation ID;
* после полной очистки site data создаётся новый Installation ID;
* ранее выданная installation-bound license после этого может потребовать перевыпуска;
* client-side JavaScript технически можно модифицировать;
* Version 8.2 не является абсолютным DRM;
* hardware fingerprinting не используется;
* server activation не используется;
* remote revocation отсутствует;
* revocation list обновляется только вместе с новой версией приложения;
* signed license нельзя подделать без private key при штатной проверке приложения.

Итог roadmap на момент закрытия 8.2:

* Этап 8 — DONE
* Этап 8.1 — DONE
* Этап 8.2 — DONE
* Этап 9 — OPTIONAL

Не входит:

* Этап 9 / sync;
* backend / Firebase / Supabase;
* device fingerprint / IMEI / advertising ID;
* theme marketplace;
* remote revocation API;
* payment / Prodamus.

### Этап 9. Синхронизация нескольких устройств — OPTIONAL

Не реализовывать без отдельного решения владельца проекта.

Возможный будущий сценарий:

телефон одного члена семьи
↕
общие семейные данные
↕
телефон другого члена семьи

Такой режим потребует отдельного анализа:

* backend;
* аутентификация;
* база данных;
* безопасность;
* расходы;
* конфликты синхронизации.

До отдельного решения проект остаётся local-first.

### Этап 10. Нативное Android-приложение

Владелец проекта согласовал развитие «Семейный бюджет» как самостоятельного нативного Android-приложения (APK), parallel к сохранённой PWA 8.2.

Документы проектирования:

* `docs/android/ANDROID_ARCHITECTURE.md`
* `docs/android/PWA_FEATURE_INVENTORY.md`
* `docs/android/DATA_MIGRATION_PLAN.md`
* `docs/android/ANDROID_ROADMAP.md`
* `docs/android/ANDROID_RISK_REGISTER.md`

#### Этап 10.1. Аудит и проектирование Android — DONE

Дата приёмки владельцем: **03.12.2026**.

Цель: полная инвентаризация PWA 8.2, архитектура Kotlin/Compose/Room, план миграции JSON, лицензирование FB2 на Android, риски, roadmap 10.2–10.14.

Выполнено:

* независимая проверка документации (owner-review-pack) и устранение замечаний;
* утверждение архитектурных решений владельцем 03.12.2026 (SQLCipher CE + Keystore, signed owner grant, schemaVersion 2 only, полный scope первого APK и др.);
* регрессия PWA на момент планирования: **`npm test` — 138 pass / 0 fail**;
* Android-проект в рамках 10.1 не создавался; код PWA / RELEASE / K1 не изменялись.

Следующий этап: **10.2** «Хранилище и миграция данных» — начат по разрешению владельца после приёмки 10.1.

#### Этап 10.2. Хранилище и миграция данных — DONE (05.12.2026)

Цель: каркас `android/`, Room + SQLCipher CE + Keystore, точный атомарный импорт PWA JSON `schemaVersion` **2** (без порта calc-ядра — это 10.3).

Подэтапы:

| Подэтап | Название | Статус | Критерии готовности / приёмки |
|---------|----------|--------|-------------------------------|
| **10.2.1** | Подготовка среды и проверка совместимости | **DONE** (03.12.2026) | Приёмка владельцем. Утверждённая матрица + внешний stack-probe зафиксированы в `STAGE_10_2_1_PREFLIGHT.md`. Android-проект в репозитории не создавался |
| **10.2.2** | Создание базового Android-проекта | **DONE** (03.12.2026) | Приёмка владельцем. BlueStacks 14/14; Redmi 10/10; unit 3/0; lint 0e/18w; R11 CLOSED (Actions Pages). См. `STAGE_10_2_2_ANDROID_SCAFFOLD.md` |
| **10.2.3** | Room, SQLCipher и Android Keystore | **DONE** (04.12.2026) | Приёмка владельцем. Unit 6/6; emulator instrumented 5/5; Redmi self-check/reboot/Upgrade B/Release R8; тема; npm 138; ELF/zipalign. Runtime 16KB / Upgrade A / androidTest на Redmi — NOT TESTED. R24 OPEN. См. `STAGE_10_2_3_ENCRYPTED_STORAGE.md` |
| **10.2.4** | Структура финансовой базы | **DONE** (04.12.2026) | Приёмка владельцем. Room v3; 5 finance tables; Long-копейки; sourceIndex; MIGRATION_1_2+2_3; emulator 4/4; Redmi 0.1.4(5) 4/0 + markers + v2→v3. SafeInteger/global ID — 10.2.5. См. `STAGE_10_2_4_FINANCIAL_SCHEMA.md` |
| **10.2.5** | Импорт JSON PWA 8.2 | **DONE** (04.12.2026) | Приёмка. schemaVersion 2; Long/SafeInteger; global ID; sourceIndex; FK reject; unit 23/23; Redmi 5/0/1; id/payload fix подтверждён на 10.2.6 (JSON 6/6). См. `STAGE_10_2_5_PWA_JSON_IMPORT.md` |
| **10.2.6** | Перенос голосовых привычек | **DONE** (04.12.2026) | Приёмка. Room v4; атомарный импорт; unit 27/27; Redmi 0.1.8(9) 9/0/0; Release DEX clean. Instrumented/16KB NOT TESTED. См. `STAGE_10_2_6_VOICE_HABITS_MIGRATION.md` |
| **10.2.7** | Мастер импорта и отчёт о переносе | **DONE** (04.12.2026) | Приёмка. SAF→preview→confirm→synth report; Redmi 0.1.10(11); unit 37/37; fix lifecycle ImportWizardService. См. `STAGE_10_2_7_IMPORT_WIZARD.md` |
| **10.2.8** | Целостность, атомарность, повторный импорт | **DONE** (05.12.2026) | Приёмка. Redmi 0.1.11(12) 8/0/0; field compare; negatives; rollback; re-import; unit 40/40. См. `STAGE_10_2_8_IMPORT_INTEGRITY.md` |
| **10.2.9** | Физическая проверка APK и приёмка | **DONE** (05.12.2026) | Приёмка с ограничениями. Preview extended JSON 27 записей; unit 41/41. Полный confirm→БД → с 10.3. См. `STAGE_10_2_9_FINAL_ACCEPTANCE.md` |

Ограничения 10.2: Replace пользовательской БД запрещён до 10.12; только synth/test DB; calc golden — 10.3; этап 9 не начинать.

#### Утверждённая архитектура Android (03.12.2026)

Полный перечень: `docs/android/ANDROID_ARCHITECTURE.md` §0.

Кратко:

* репозиторий `Xappuep/family-budget`, каталог `android/`;
* Kotlin + Jetpack Compose + Material 3; UI/Domain/Data; DataStore;
* Room + **SQLCipher Community Edition**; ключ рабочей БД через **Android Keystore**;
* `applicationId` `com.xappuep.familybudget`; приёмка Redmi Note 10 Pro / Android 13;
* деньги: `Long` копейки; import только PWA **schemaVersion 2** (v1 не в первом APK);
* APK sideload; local-first; без backend/регистрации/платных API/телеметрии;
* PWA 8.2 сохранить; полный согласованный scope первого APK; этап 9 OPTIONAL;
* signed owner grant; K1+FB2; Android Installation ID; installation-bound; re-issue; trial 7d;
* Pages: allowlist только PWA-артефактов (внедрение до первого push `android/`, не в 10.1);
* pins зависимостей — **утверждены приёмкой 10.2.1** (см. `STAGE_10_2_1_PREFLIGHT.md` §4): AGP 8.10.1, Gradle 8.11.1, Kotlin 2.2.10, SQLCipher CE 4.21.0, Room 2.6.1 + `room.generateKotlin=true`, compileSdk 36 / targetSdk 35 / minSdk 26.

#### Утверждённая матрица 10.2.1 (03.12.2026)

| Компонент | Версия |
|-----------|--------|
| JDK Temurin | 17.0.20 |
| Gradle Wrapper | 8.11.1 |
| AGP | 8.10.1 |
| Kotlin / Compose Compiler | 2.2.10 |
| KSP | 2.2.10-2.0.2 |
| Compose BOM / UI / Material3 | 2025.10.01 / 1.9.4 / 1.4.0 |
| Room | 2.6.1 (+ `room.generateKotlin=true`) |
| SQLCipher CE / AndroidX SQLite | 4.21.0 / 2.7.0 |
| DataStore / Coroutines | 1.1.1 / 1.10.1 |
| Lifecycle (каталог / resolved) | **2.9.4** / 2.9.4 (явное выравнивание в 10.2.2) |
| Activity Compose | 1.9.3 |
| minSdk / targetSdk / compileSdk | 26 / 35 / 36 |
| Gradle JVM (успешный Release/R8) | `-Xmx4096m -XX:MaxMetaspaceSize=1024m` |

#### Этап 10.3. Финансовое ядро — DONE (05.12.2026)

Цель: порт calc-ядра PWA без изменения формул; golden JS↔Kotlin; Debug self-check.  
Отчёт: `docs/android/STAGE_10_3_FINANCIAL_CORE.md`. Приёмка: Redmi 0.1.12(13) finance **8/0/0**; import regression **6/0**; unit **62/62**; golden **9/9**. Ограничения: полный confirm extended 27 / instrumented / process-kill / 16KB — NOT TESTED. **R24 OPEN**.

#### Этап 10.4. Основной интерфейс — DONE (06.12.2026)

Compose: Главная \| Операции \| + \| Цели \| Ещё; CRUD; unified history; FormEditorSheet; synth persist.  
Приёмка Redmi Note 10 Pro **06.12.2026**, чек-лист **6/6 PASS**. Debug **0.1.17 (18)** · SHA-256 `34106DBAE4F03356E5DDCA2E10E17638585874907CD6E63A261B8639D1E3BE8C`.  
Отчёт: `docs/android/STAGE_10_4_MAIN_INTERFACE.md`. Ограничения: R24 OPEN; 16KB / instrumented / process-kill / extended confirm 27 — **NOT TESTED**.

#### Этап 10.5. Голосовой ввод — DONE (06.12.2026)

SpeechRecognizer + `VoiceTransactionParse` (копейки, stem категорий, переводы) + habits UI.  
Приёмка Redmi **06.12.2026**. Debug **0.1.19 (20)** · SHA-256 `AC175F4A22580A17B3569246D1B9FC8C2E7744FDFC8F88525000BB3FD38D0A62`.  
Отчёт: `docs/android/STAGE_10_5_VOICE.md`. Системные beeps ASR — вне scope по решению владельца. **R24 OPEN**.

#### Этап 10.6. Лицензирование — DONE (06.12.2026)

FB2 + Android Installation ID + trial 7×24h + signed owner grant; License Manager совместим.  
Приёмка Redmi **06.12.2026**. Debug **0.1.20 (21)** · SHA-256 `D31A746B20D635F9C9AF19496BD6D1757E7E99821299900BAE115A7B3A6E40E2`.  
Отчёт: `docs/android/STAGE_10_6_LICENSING.md`. PWA 8.2 licensing **не** изменялась. **R24 OPEN**.

#### Этапы 10.7–10.14 — PLANNED

Объём этапов **10.7–10.14** не изменяется. См. `docs/android/ANDROID_ROADMAP.md`:

* 10.4 Основной интерфейс — DONE
* 10.5 Голосовой ввод — DONE
* 10.6 Лицензирование — DONE
* 10.7 Расширенная аналитика (+ отчёт/PDF/печать)
* 10.8 Категории и шаблоны
* 10.9 Планирование бюджета
* 10.10 Регулярные операции
* 10.11 Прогноз и сверка
* 10.12 Защита и backup (форматы A/B; user Replace)
* 10.13 Виджеты
* 10.14 Приёмка и APK

Итог статусов:

* Этапы 0–8.2 — DONE
* Этап 9 — OPTIONAL
* Этап 10.1 — DONE (03.12.2026)
* Этап 10.2 — DONE (05.12.2026; приёмка с документированными ограничениями)
* Подэтапы 10.2.1–10.2.9 — DONE
* Этап 10.3 — DONE (05.12.2026; приёмка с документированными ограничениями)
* Этап 10.4 — DONE (06.12.2026; приёмка с документированными ограничениями)
* Этап 10.5 — DONE (06.12.2026; приёмка с документированными ограничениями; commit `5616222`)
* Этап 10.6 — DONE (06.12.2026; приёмка с документированными ограничениями; Debug 0.1.20/21)
* Этапы 10.7–10.14 — PLANNED
* R11 — CLOSED; R24 — OPEN (runtime 16KB page size NOT TESTED); R5/R6/R27/R18/R12 — OPEN
* Репозиторий публичный до 10.14 (решение владельца)

---

## Архитектурные запреты

Без отдельного решения владельца проекта запрещено:

* подключать платные API;
* подключать AI API;
* создавать backend;
* создавать обязательную регистрацию;
* добавлять облачную БД;
* менять формат финансовых данных;
* удалять существующие возможности;
* переписывать расчётные функции;
* повторно менять архитектуру постоянного хранения или выполнять новые миграции без отдельного решения владельца проекта;
* переходить на React/Vue/Angular;
* переходить на React Native/Expo;
* менять архитектуру проекта только ради моды или «современности».

### Согласованные исключения только для каталога `android/` (03.12.2026)

Глобальные запреты для **действующей PWA** сохраняются. Для native Android согласовано:

1. Kotlin + Jetpack Compose + Material 3 (не React Native / Expo).
2. Room + SQLCipher Community Edition (+ Keystore для ключа рабочей БД).
3. Android permissions (микрофон, уведомления, биометрия) с объяснением и opt-in.
4. Отдельный APK signing keystore ≠ K1.
5. Новые продуктовые сущности Android **без** ломки PWA financial schemaVersion 2.
6. Исходники в `android/` того же репозитория; Pages — только PWA allowlist.

Подэтап **10.2.1** принят 03.12.2026. Подэтап **10.2.2** принят 03.12.2026. Подэтап **10.2.3** принят 04.12.2026; отчёт: `docs/android/STAGE_10_2_3_ENCRYPTED_STORAGE.md`. Подэтап **10.2.4** принят 04.12.2026; отчёт: `docs/android/STAGE_10_2_4_FINANCIAL_SCHEMA.md`. Подэтап **10.2.5** принят 04.12.2026; отчёт: `docs/android/STAGE_10_2_5_PWA_JSON_IMPORT.md`. Подэтап **10.2.6** принят 04.12.2026; отчёт: `docs/android/STAGE_10_2_6_VOICE_HABITS_MIGRATION.md`. Подэтап **10.2.7** принят 04.12.2026; отчёт: `docs/android/STAGE_10_2_7_IMPORT_WIZARD.md`. Подэтап **10.2.8** принят 05.12.2026; отчёт: `docs/android/STAGE_10_2_8_IMPORT_INTEGRITY.md`. Подэтап **10.2.9** и весь этап **10.2** приняты 05.12.2026 с ограничениями; отчёт: `docs/android/STAGE_10_2_9_FINAL_ACCEPTANCE.md`. Этап **10.3** принят 05.12.2026 с ограничениями; отчёт: `docs/android/STAGE_10_3_FINANCIAL_CORE.md`. Этап **10.4** принят 06.12.2026 с ограничениями; отчёт: `docs/android/STAGE_10_4_MAIN_INTERFACE.md`. Этап **10.5** принят 06.12.2026 с ограничениями; отчёт: `docs/android/STAGE_10_5_VOICE.md`. Этап **10.6** принят 06.12.2026 с ограничениями; отчёт: `docs/android/STAGE_10_6_LICENSING.md`. R24 OPEN (runtime 16KB NOT TESTED).

---

## Критерии качества

Каждое новое решение должно оцениваться по вопросам:

1. Стало ли пользователю проще?
2. Уменьшилось ли количество действий?
3. Удобно ли пользоваться одной рукой?
4. Не появилась ли новая обязательная стоимость эксплуатации?
5. Сохранилась ли работа без сервера?
6. Не сломана ли существующая бизнес-логика?
7. Работает ли desktop?
8. Работает ли mobile?
9. Сохранены ли существующие данные?
10. Проходят ли тесты?

---

## Будущие улучшения (вне этапов дорожной карты)

* DOM / UI-тесты навигации, форм, фильтров и модальных окон.
* Разделение `styles.css` на базовые стили, компоненты, темы и печать.
* Переход на ES-модули с явными `import` / `export`.

---

## История этапов

| Дата | Этап | Что сделано | Результат проверки |
|------|------|-------------|--------------------|
| 2026-08-08 | Этап 0 | Существующая функциональная база зафиксирована в плане | База принята как DONE |
| 2026-08-08 | Этап 1 | Mobile App Shell: нижняя навигация, вкладки Главная/Операции/Цели/Ещё, кнопка «+», компактная шапка; desktop UI сохранён | `npm test` — 21/21; `node --check app.js`; `node --check ui.js` — OK. Этап 2 не выполнялся |
| 2026-08-08 | Этап 2 | Mobile Dashboard + единая сортировка операций (`date` → `createdAt` → индекс) для Dashboard и вкладки «Операции»; helper в `calculations.js` | Syntax/автотесты OK. Пользовательская проверка успешно завершена (newest-first, 100→200→300, reload, приоритет даты). Этап 3 не выполнялся на момент закрытия Этапа 2 |
| 2026-08-08 | Этап 3 | Quick Add bottom sheet для кнопки «+»: расход/доход, сумма, категория, счёт; дата/член семьи/комментарий в «Дополнительно»; общий helper создания операции (`validateTransactionFields` / `addTransaction`); выбор счёта по `createdAt` | Пользовательская проверка успешно завершена. Этап 4 не выполнялся на момент закрытия Этапа 3 |
| 2026-08-08 | Этап 4 | Mobile Transaction Feed: мобильная лента операций с группировкой по дате; desktop-таблица сохранена; форма добавления скрыта на mobile вне редактирования; корректировка touch targets `⋯` и порядка Desktop UI (форма → фильтры → таблица) | `npm test` — 24/24; `node --check` transactions/ui/app/calculations/dates/formatting — OK. Пользовательская проверка успешно завершена |
| 2026-08-08 | Этап 5 | Mobile Goals & Accounts + UX; menu stacking; Quick Add category chips; cache-busting | Пользовательская проверка успешно завершена. Этап 6 разрешён |
| 2026-08-08 | Этап 6 | Voice Input v1 | Пользовательская проверка на Android успешно завершена |
| 2026-08-08 | Этап 6.1 | Локальный словарь голосовых привычек; UX: learning prompt рядом с Category | Пользовательская проверка на Android успешно завершена |
| 2026-08-08 | Этап 7 | PWA: manifest, icons, SW, install UX, offline shell, controlled update | Пользовательская проверка на Android успешно завершена |
| 2026-08-08 | Этап 8 | IndexedDB primary persistence + auto migration from legacy localStorage; race fix pending save vs reset | Пользовательская проверка на Android успешно завершена. `npm test` — 73/73. Этап 9 не выполнялся |
| 2026-08-09 | Этап 8.1 | Trial / access control / promo / legal: write guards, More+desktop access UI, export warning, reset preserves license | Пользовательская проверка на Android успешно завершена. `npm test` — 95/95. Этап 9 не выполнялся |
| 2026-08-09 | Этап 8.2 | Offline signed user licenses + local License Manager; installation-bound FB2 FULL_APP; owner remains unbound | Физическая приёмка успешно завершена. `npm test` — 138/138 до приёмки. Этап 9 не выполнялся |
| 2026-12-03 | Этап 10.1 | Аудит и проектирование native Android: docs/android/*; независимая проверка документации; устранение замечаний; утверждение архитектуры владельцем (SQLCipher CE + Keystore, signed owner grant, schema v2, полный scope APK) | Приёмка владельцем 03.12.2026 — DONE. `npm test` 138/138. Код PWA не менялся. Этап 9 OPTIONAL. Этап 10.2 не начинался |
| 2026-12-03 | Этап 10.2.1 | Pre-flight: матрица AGP 8.10.1 / Gradle 8.11.1 / Kotlin 2.2.10 / SQLCipher CE 4.21.0 / Room 2.6.1+generateKotlin / compileSdk 36; внешний stack-probe (debug/release/R8/lint/tests); Pages allowlist→deploy-pages | Приёмка владельцем 03.12.2026 — DONE. `npm test` 138/138. Код PWA не менялся. R24/R11 и др. открыты. 10.2.2 не начат |
| 2026-12-03 | Этап 10.2.2 | Базовый Android-проект `android/`: pins 10.2.1, Compose shell, DataStore темы, backup/dataExtraction, OSS notices; Pages allowlist; BlueStacks 14/14; Redmi 10/10 | DONE — приёмка владельцем. R11 CLOSED (Actions deploy 47206049882). Repo public до 10.14. R24 и др. открыты |
| 2026-12-04 | Этап 10.2.3 | Room + SQLCipher CE + Keystore DEK; probe schema; Debug self-check; fail-closed; Redmi reboot/Upgrade B/Release R8; emulator instrumented 5/5; unit 6/6 | DONE — приёмка владельцем. Runtime 16KB / Upgrade A / androidTest на Redmi NOT TESTED. R24 OPEN. `npm test` 138/138 |
| 2026-12-04 | Этап 10.2.4 | Финансовая схема Room v3; 5 tables; Long-копейки; sourceIndex; MIGRATION_1_2+2_3; Redmi 0.1.4(5) 4/0 + markers + v2→v3; emulator 4/4 | DONE — приёмка владельцем. SafeInteger/global ID → 10.2.5. R24 OPEN |
| 2026-12-04 | Этап 10.2.5 | Импорт JSON schemaVersion 2; SafeInteger; global ID; sourceIndex; Redmi 5/0/1; unit 23/23; fix id vs payload в 0.1.6(7) | DONE — приёмка. id/payload + JSON 6/6 подтверждены на Redmi при 10.2.6. Instrumented emulator NOT TESTED. R24 OPEN |
| 2026-12-04 | Этап 10.2.6 | Room v4 voice_habits; атомарный импорт; unit 27/27; Redmi 0.1.8(9) 9/0/0; fix диагностики v8→v9 | DONE — приёмка владельцем. Instrumented/16KB NOT TESTED. R24 OPEN |
| 2026-12-04 | Этап 10.2.7 | Мастер импорта; Redmi 0.1.10(11) PASS; fix lifecycle ImportWizardService; unit 37/37 | DONE — приёмка владельцем. Instrumented/16KB NOT TESTED. R24 OPEN |
| 2026-12-05 | Этап 10.2.8 | Целостность: Redmi 0.1.11(12) 8/0/0; field compare; negatives; rollback; re-import; unit 40/40 | DONE — приёмка владельцем. Instrumented/process-kill/16KB NOT TESTED. R24 OPEN |
| 2026-12-05 | Этап 10.2.9 / 10.2 | Preview extended JSON PASS (27 записей; суммы income/expense/transfers); unit 41/41; fix comment transfers[3] | DONE — приёмка с ограничениями. Confirm→БД extended → 10.3. Instrumented/process-kill/16KB NOT TESTED. R24 OPEN |
| 2026-12-05 | Этап 10.3 | Финансовое ядро: Redmi 0.1.12(13) finance 8/0/0; import 6/0; unit 62/62; golden 9/9; PWA quirks documented | DONE — приёмка с ограничениями. Extended confirm 27 / instrumented / process-kill / 16KB NOT TESTED. R24 OPEN |
| 2026-12-06 | Этап 10.4 | Main UI accepted on Redmi; 0.1.17(18); checklist 6/6 | DONE — приёмка с ограничениями. R24 OPEN. См. `STAGE_10_4_MAIN_INTERFACE.md` |
| 2026-12-06 | Этап 10.5 | Voice input accepted on Redmi; 0.1.19(20); ASR beeps out of scope by owner | DONE — приёмка с ограничениями. R24 OPEN. См. `STAGE_10_5_VOICE.md` |
| 2026-12-06 | Этап 10.6 | Licensing accepted on Redmi; 0.1.20(21); FB2 + owner grant + trial; controls preserved | DONE — приёмка с ограничениями. 7d device expiry NOT TESTED. R24 OPEN. См. `STAGE_10_6_LICENSING.md` |
