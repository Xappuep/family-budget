package com.xappuep.familybudget.data.importdata

/**
 * Synthetic PWA 8.2 export fixtures (not real family data).
 */
object PwaImportFixtures {
    /** Canonical valid export: same dates, missing createdAt, deposit+credit, RU comments. */
    val VALID_V2: String =
        """
        {
          "application": "Семейный бюджет",
          "version": 2,
          "exportedAt": "2026-12-04T18:00:00.000Z",
          "data": {
            "schemaVersion": 2,
            "accounts": [
              {"id": "acc-main", "name": "Основной", "openingBalance": 100000},
              {"id": "acc-save", "name": "Накопления", "openingBalance": 0, "createdAt": "2026-01-01T00:00:00.000Z"}
            ],
            "transfers": [
              {"id": "tr-1", "date": "2026-11-01", "fromAccountId": "acc-main", "toAccountId": "acc-save", "amount": 50000, "comment": "перевод"},
              {"id": "tr-2", "date": "2026-11-01", "fromAccountId": "acc-main", "toAccountId": "acc-save", "amount": 1000, "comment": "тот же день без createdAt"}
            ],
            "transactions": [
              {"id": "tx-in", "date": "2026-11-01", "type": "income", "amount": 200000, "accountId": "acc-main", "category": "Зарплата", "member": "Анна", "comment": "ноябрь"},
              {"id": "tx-ex", "date": "2026-11-01", "type": "expense", "amount": 25050, "accountId": "acc-main", "category": "Продукты", "member": "", "comment": ""}
            ],
            "goals": [
              {"id": "g-dep", "type": "deposit", "name": "Вклад", "target": 1000000, "initialAmount": 100000, "deadline": "2027-12-01", "comment": "банк", "openedAt": "2026-01-01", "balanceAsOf": "2026-11-01", "capitalization": "monthly", "annualRate": 12.5},
              {"id": "g-cred", "type": "credit", "name": "Кредит", "target": 500000, "initialAmount": 0, "deadline": "", "comment": "", "openedAt": "2026-06-01", "balanceAsOf": "2026-06-01", "capitalization": "none", "annualRate": 9}
            ],
            "contributions": [
              {"id": "c-1", "goalId": "g-dep", "accountId": "acc-main", "date": "2026-11-01", "amount": 10000, "source": "премия", "comment": "пополнение"},
              {"id": "c-2", "goalId": "g-cred", "accountId": "acc-main", "date": "2026-11-01", "amount": 15000, "source": "", "comment": "платёж"}
            ]
          }
        }
        """.trimIndent()

    val VALID_WITH_EMPTY_VOICE_HABITS: String =
        VALID_V2.replace(
            "\n}",
            ",\n  \"voiceHabits\": { \"version\": 1, \"mappings\": [] }\n}",
        )

    val VALID_WITH_VOICE_HABITS: String =
        VALID_V2.replace(
            "\n}",
            """,
  "voiceHabits": {
    "version": 1,
    "mappings": [
      {
        "id": "habit-1",
        "phrase": "Лента",
        "normalizedPhrase": "лента",
        "category": "Продукты",
        "createdAt": "2026-01-15T10:00:00.000Z",
        "updatedAt": "2026-01-15T10:00:00.000Z"
      },
      {
        "id": "habit-2",
        "phrase": "Яндекс Такси",
        "normalizedPhrase": "яндекс такси",
        "category": "Транспорт",
        "createdAt": "2026-02-01T12:00:00.000Z",
        "updatedAt": "2026-03-01T12:00:00.000Z"
      }
    ]
  }
}
""",
        )

    fun withCorruptVoiceHabits(): String =
        VALID_V2.replace(
            "\n}",
            ",\n  \"voiceHabits\": { \"version\": 1, \"mappings\": [{\"id\":\"h1\"}] }\n}",
        )

    fun withVoiceHabitsNull(): String =
        VALID_V2.replace("\n}", ",\n  \"voiceHabits\": null\n}")

    fun withDuplicateHabitNormalized(): String =
        VALID_WITH_VOICE_HABITS.replace(
            "\"id\": \"habit-2\"",
            "\"id\": \"habit-2\"",
        ).replace(
            "\"normalizedPhrase\": \"яндекс такси\"",
            "\"normalizedPhrase\": \"лента\"",
        ).replace(
            "\"phrase\": \"Яндекс Такси\"",
            "\"phrase\": \"Лента\"",
        )

    fun withVersion(version: Int): String =
        VALID_V2.replace("\"version\": 2", "\"version\": $version")

    fun withSchemaVersion(schema: Int): String =
        VALID_V2.replace("\"schemaVersion\": 2", "\"schemaVersion\": $schema")

    fun withVersionSchemaMismatch(): String =
        VALID_V2
            .replace("\"version\": 2", "\"version\": 2")
            .replace("\"schemaVersion\": 2", "\"schemaVersion\": 1")

    fun withFractionalAmount(): String =
        VALID_V2.replace(
            "\"id\": \"tx-ex\", \"date\": \"2026-11-01\", \"type\": \"expense\", \"amount\": 25050",
            "\"id\": \"tx-ex\", \"date\": \"2026-11-01\", \"type\": \"expense\", \"amount\": 250.50",
        )

    fun withSafeIntegerOverflow(): String =
        VALID_V2.replace(
            "\"id\": \"tx-in\", \"date\": \"2026-11-01\", \"type\": \"income\", \"amount\": 200000",
            "\"id\": \"tx-in\", \"date\": \"2026-11-01\", \"type\": \"income\", \"amount\": 9007199254740992",
        )

    fun withDuplicateIdInSection(): String =
        VALID_V2.replace("\"id\": \"tx-ex\"", "\"id\": \"tx-in\"")

    fun withCrossTableDuplicateId(): String =
        VALID_V2.replace("\"id\": \"tr-1\"", "\"id\": \"acc-main\"")

    fun withUnknownAccount(): String =
        VALID_V2.replace(
            "\"id\": \"tx-ex\", \"date\": \"2026-11-01\", \"type\": \"expense\", \"amount\": 25050, \"accountId\": \"acc-main\"",
            "\"id\": \"tx-ex\", \"date\": \"2026-11-01\", \"type\": \"expense\", \"amount\": 25050, \"accountId\": \"missing\"",
        )

    fun withUnknownGoal(): String =
        VALID_V2.replace("\"goalId\": \"g-dep\"", "\"goalId\": \"missing-goal\"")

    fun withSameAccountTransfer(): String =
        VALID_V2.replace(
            "\"id\": \"tr-1\", \"date\": \"2026-11-01\", \"fromAccountId\": \"acc-main\", \"toAccountId\": \"acc-save\", \"amount\": 50000",
            "\"id\": \"tr-1\", \"date\": \"2026-11-01\", \"fromAccountId\": \"acc-main\", \"toAccountId\": \"acc-main\", \"amount\": 50000",
        )

    fun withBadDate(): String =
        VALID_V2.replace(
            "\"id\": \"tx-in\", \"date\": \"2026-11-01\"",
            "\"id\": \"tx-in\", \"date\": \"2026-13-40\"",
        )

    fun withCorruptMiddleTransaction(): String =
        VALID_V2.replace(
            "\"id\": \"tx-ex\", \"date\": \"2026-11-01\", \"type\": \"expense\", \"amount\": 25050",
            "\"id\": \"tx-ex\", \"date\": \"2026-11-01\", \"type\": \"expense\", \"amount\": \"oops\"",
        )

    fun withDuplicateJsonKey(): String =
        """{"application":"x","application":"y","version":2,"exportedAt":"2026-12-04T18:00:00.000Z","data":{"schemaVersion":2,"accounts":[{"id":"a","name":"A","openingBalance":0}],"transfers":[],"transactions":[],"goals":[],"contributions":[]}}"""

    fun withNotJson(): String = "{not-json"

    fun withEmptyAccounts(): String =
        VALID_V2.replaceFirst(
            Regex(""""accounts"\s*:\s*\[[\s\S]*?\],"""),
            """"accounts": [],""",
        )

    fun withDuplicateHabitId(): String =
        VALID_WITH_VOICE_HABITS.replace("\"id\": \"habit-2\"", "\"id\": \"habit-1\"")

    fun withUnknownVoiceDictionaryVersion(): String =
        VALID_WITH_VOICE_HABITS.replace(
            "\"voiceHabits\": {\n    \"version\": 1",
            "\"voiceHabits\": {\n    \"version\": 99",
        )

    /** Alternate valid export B for re-import matrix (different ids / one habit). */
    val VALID_V2_ALT_B: String =
        """
        {
          "application": "Семейный бюджет",
          "version": 2,
          "exportedAt": "2026-12-04T19:00:00.000Z",
          "data": {
            "schemaVersion": 2,
            "accounts": [
              {"id": "acc-b1", "name": "Карта B", "openingBalance": 50000}
            ],
            "transfers": [],
            "transactions": [
              {"id": "tx-b-in", "date": "2026-11-02", "type": "income", "amount": 10000, "accountId": "acc-b1", "category": "Прочее", "member": "", "comment": "B"}
            ],
            "goals": [],
            "contributions": []
          },
          "voiceHabits": {
            "version": 1,
            "mappings": [
              {
                "id": "habit-b",
                "phrase": "Аптека",
                "normalizedPhrase": "аптека",
                "category": "Здоровье",
                "createdAt": "2026-01-01T00:00:00.000Z",
                "updatedAt": "2026-01-01T00:00:00.000Z"
              }
            ]
          }
        }
        """.trimIndent()
}
