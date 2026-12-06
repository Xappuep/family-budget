# Android Risk Register — этап 10.1

Дата согласования архитектуры: **03.12.2026**.
Секреты не включаются.

---

## R1. Потеря данных при миграции

**Митигация:** JSON only; atomic fail-closed; scenarios A/B/C; PWA retained.
**Статус:** план обновлён.

## R2. Смешение test / cutover; ops после export

**Митигация:** A/B/C; final export only at C.
**Статус:** ок.

## R3. ×100 / угадывание единиц

**Митигация:** только schemaVersion 2 в первом APK; v1 out of scope.
**Статус:** утверждено.

## R4. JS↔Kotlin calc drift

**Митигация:** golden 10.3; same asOf date; `js-expected-103.json` + `GoldenJsParityTest`; Debug FinanceCoreSelfCheck.
**Статус:** **митигирован для 10.3** (приёмка 05.12.2026): golden 9/9 zero-diff + Redmi finance 8/0/0. Live-today / asOf / empty category / credit capitalization quirks — задокументированы, **не** исправлять без согласования.

## R5. ECDSA P1363 vs DER

**Митигация:** Android `SHA256withECDSAinP1363Format`; unit vectors (P1363 ok / DER rejected); Redmi FB2 activation 06.12.2026.
**Статус:** митигация подтверждена приёмкой 10.6 (остаток — edge DER на device NOT TESTED отдельно).

## R6. Owner hash forge

**Митигация:** **утверждено** signed owner grant на Android (`FEATURE_OWNER_GRANT`); PWA 8.2 owner hash **не** перенесён. Redmi owner grant 06.12.2026.
**Статус:** утверждено 03.12.2026; подтверждено приёмкой 10.6.

## R7. Installation wipe / re-issue

**Митигация:** re-issue FB2; finance wipe не трогает Installation ID / proofs; clear-app-data → новый ID (документировано).
**Статус:** известно; покрыто 10.6 docs.

## R8. K1 / keystore leak

**Митигация:** no private in APK; keystores вне git.
**Статус:** политика.

## R9. Auto Backup

**Митигация:** exclude с создания проекта.
**Статус:** утверждено.

## R10. Keystore-only backup brick

**Митигация:** passphrase/recovery для переносимой копии A.
**Статус:** 10.12 + SQLCipher pre-flight.

## R11. Pages отдаёт android/

**Митигация:** allowlist-only PWA publish. GitHub Actions → allowlist → `upload-pages-artifact` → `deploy-pages`.
**Закрытие:** 04.12.2026. Source = GitHub Actions (`build_type: workflow`). Успешный deploy: https://github.com/Xappuep/family-budget/actions/runs/47206049882 (commit `050c9e0`). PWA URL https://xappuep.github.io/family-budget/ доступен; `/android/` → 404; SW RELEASE `20260809-3`; владелец подтвердил сохранность финансовых данных. Репозиторий public до 10.14 по решению владельца.
**Статус:** **CLOSED**.

## R12. MIUI notifications

**Митигация:** physical tests.
**Статус:** открыт.

## R13. Speech offline

**Митигация:** не обещать.
**Статус:** ок.

## R14. Soft DRM

**Митигация:** Legal.
**Статус:** ок.

## R15. Destructive migration / auto-wipe encrypted DB

**Митигация:** forbid wipe on decrypt failure; show recovery path.
**Статус:** утверждено в ARCHITECTURE §4.1.

## R16. applicationId drift

**Митигация:** `com.xappuep.familybudget` утверждён.
**Статус:** утверждено.

## R17. Dual maintenance / limited reverse export

**Митигация:** форматы A/B; явные ограничения; no sync.
**Статус:** DATA_MIGRATION_PLAN §6.4–6.5.

## R18. Legal APK

**Митигация:** draft к 10.14.
**Статус:** открыт.

## R19. Category merge

**Митигация:** confirm; 10.8.
**Статус:** roadmap.

## R20. Recurring double-post

**Митигация:** dedup; 10.10.
**Статус:** roadmap.

## R21. Потеря voice habits

**Митигация:** atomic `replaceAllFinanceAndHabits`; corrupt→abort all; ABSENT+existing→`IMPORT_CANCELLED` без confirm.
**Статус:** митигация данных подтверждена 10.2.6; UI-предупреждение/мастер подтверждены приёмкой 10.2.7 (Redmi 0.1.10/11). User Replace — 10.12.

## R22. Silent account fallback

**Митигация:** unknown FK → abort **всего** импорта (`PwaFinanceValidator`, без fallback на основной счёт).
**Статус:** подтверждено 10.2.5/10.2.6; мастер 10.2.7 не использует silent fallback. User Replace — 10.12.

## R23. Plaintext import copies

**Митигация:** SAF + in-memory bytes; мастер 10.2.7 не сохраняет постоянную plaintext-копию; запись только в synth.
**Статус:** подтверждено приёмкой 10.2.7 (Redmi).

## R24. SQLCipher CE / 16KB pages / license / version pins

**Митигация (актуально после приёмки 10.2.3, 04.12.2026):**
- Стек 10.2.1 утверждён; SQLCipher CE 4.21.0 + Keystore + Room в продукте.
- `zipalign -c -P 16` Debug/Release **PASS**; ELF LOAD ≥16KB arm64-v8a (вкл. `libsqlcipher.so`) **PASS**.
- Runtime SQLCipher/Keystore на Redmi **PASS** (Debug self-check + Release 0.1.2/3 R8).
- **Остаток:** runtime поведение на устройстве/эмуляторе с **PAGE_SIZE=16KB** — **NOT TESTED** (нет подходящего окружения; Redmi = 4KB).
- **Меры:** при появлении 16KB test device/emulator — smoke open DB + self-check/instrumented; до 10.14 не закрывать R24 без этого доказательства; следить за обновлениями sqlcipher-android/NDK alignment.

**Статус:** **OPEN**. После приёмки 10.6 (06.12.2026, Debug 0.1.20/21): 16KB runtime **не** снят. Instrumented 10.2.5–10.2.8 / process-kill mid-tx / полный ручной confirm extended 27 — NOT TESTED. Не закрывать без runtime 16KB.

## R25. Scope cut

**Митигация:** запрещён без решения владельца.
**Статус:** утверждено.

## R26. Replace без backup

**Митигация:** user Replace запрещён до 10.12 protected backup; 10.2 только synth.
**Статус:** противоречие устранено.

## R27. Корректировки сверки в аварийном экспорте B

**Митигация:** не маскировать под ordinary I/E; warn + keep copy A.
**Статус:** правило на 10.11/10.12.
