package com.xappuep.familybudget.debug

/**
 * Embedded synthetic fixtures + JS-etalon vectors for Debug FinanceCoreSelfCheck (10.3).
 * Not production data. Extended text mirrors docs/android/synth-fixtures/SYNTH_extended_v2_for_1029.json.
 */
object FinanceCoreFixtures {
    const val ASOF_PRIMARY = "2026-12-05"

    /** Subset of tests/calculations.test.js expected vectors. */
    object PwaVectors {
        val DEPOSIT_FULL_YEAR = Triple(10_000_000L, 1_000_000L, 11_000_000L)
        const val DEPOSIT_LEAP_INTEREST = 1_000_000L
        const val DEPOSIT_MID_CONTRIB_INTEREST = 1_501_370L
        const val DEPOSIT_MONTHLY_CAP_INTEREST = 1_047_127L
        const val DEPOSIT_MONTH_RATE_INTEREST = 101_918L
        const val CREDIT_FIRST_INTEREST = 1_000_000L
        val CREDIT_MONTH_ENDS = listOf("2025-02-28", "2025-03-31", "2025-04-30", "2025-05-31")
        const val JS_ROUND_HALF = 2L
        const val JS_ROUND_DOWN = 1L
        const val JS_ROUND_NEG = -1L
    }

    /** Golden B @ 2026-12-05 (from js-expected-103.json). */
    object ExtendedExpected {
        val balances =
            mapOf(
                "acc-ext-cash" to 1_405_100L,
                "acc-ext-card" to 21_143_211L,
                "acc-ext-reserve" to 4_900_000L,
                "acc-ext-joint" to -1_065_000L,
            )
        const val income = 12_350_000L
        const val expense = 3_061_689L
        const val balance = 9_288_311L
        const val savings = 11_710_547L
        val dep1 = Triple(11_500_000L, 160_547L, 11_660_547L)
        val dep2 = Triple(50_000L, 0L, 50_000L)
        const val cred1Current = 8_500_000L
        const val cred2Current = 1_000_000L
        const val cred1Initial = 71_500_000L
        const val cred1Monthly = 2_767_118L
        const val cred1Rows = 30
        const val cred2Initial = 11_000_000L
        const val cred2Rows = 13
    }

    /** Golden A @ 2026-12-05. */
    object BasicExpected {
        val balances =
            mapOf(
                "acc-a-cash" to 938_000L,
                "acc-a-card" to 23_511_000L,
                "acc-a-save" to 1_400_000L,
            )
        const val income = 16_250_000L
        const val expense = 901_000L
    }

    val EXTENDED_V2_JSON: String =
        """
        {
          "application": "Семейный бюджет",
          "version": 2,
          "exportedAt": "2026-12-05T12:00:00.000Z",
          "data": {
            "schemaVersion": 2,
            "accounts": [
              {"id": "acc-ext-cash", "name": "Наличные", "openingBalance": 150000},
              {"id": "acc-ext-card", "name": "Карта", "openingBalance": 25000000, "createdAt": "2025-01-10T08:00:00.000Z"},
              {"id": "acc-ext-reserve", "name": "Резерв", "openingBalance": 0, "createdAt": "2025-06-01T00:00:00.000Z"},
              {"id": "acc-ext-joint", "name": "Совместный", "openingBalance": -5000}
            ],
            "transfers": [
              {"id": "tr-ext-1", "date": "2026-10-15", "fromAccountId": "acc-ext-card", "toAccountId": "acc-ext-cash", "amount": 1000000, "comment": "снятие"},
              {"id": "tr-ext-2", "date": "2026-11-01", "fromAccountId": "acc-ext-card", "toAccountId": "acc-ext-reserve", "amount": 5000000, "comment": "резерв"},
              {"id": "tr-ext-3", "date": "2026-11-01", "fromAccountId": "acc-ext-cash", "toAccountId": "acc-ext-joint", "amount": 25000, "comment": "тот же день без createdAt"},
              {"id": "tr-ext-4", "date": "2026-11-20", "fromAccountId": "acc-ext-reserve", "toAccountId": "acc-ext-card", "amount": 100000, "comment": "", "createdAt": "2026-11-20T09:15:00.000Z"}
            ],
            "transactions": [
              {"id": "tx-ext-in-1", "date": "2026-10-01", "type": "income", "amount": 12000000, "accountId": "acc-ext-card", "category": "Зарплата", "member": "Ирина", "comment": "октябрь"},
              {"id": "tx-ext-in-2", "date": "2026-10-05", "type": "income", "amount": 350000, "accountId": "acc-ext-cash", "category": "Подарки", "member": "Павел", "comment": ""},
              {"id": "tx-ext-ex-1", "date": "2026-10-03", "type": "expense", "amount": 456789, "accountId": "acc-ext-card", "category": "Продукты", "member": "Ирина", "comment": "магазин"},
              {"id": "tx-ext-ex-2", "date": "2026-11-01", "type": "expense", "amount": 19900, "accountId": "acc-ext-cash", "category": "Транспорт", "member": "", "comment": ""},
              {"id": "tx-ext-ex-3", "date": "2026-11-01", "type": "expense", "amount": 85000, "accountId": "acc-ext-joint", "category": "Коммунальные", "member": "Ирина", "comment": "тот же день"},
              {"id": "tx-ext-ex-4", "date": "2026-11-15", "type": "expense", "amount": 2500000, "accountId": "acc-ext-card", "category": "Здоровье", "member": "Павел", "comment": "клиника", "createdAt": "2026-11-15T14:30:00.000Z"}
            ],
            "goals": [
              {"id": "g-ext-dep-1", "type": "deposit", "name": "Вклад накопительный", "target": 50000000, "initialAmount": 10000000, "deadline": "2028-01-01", "comment": "банк А", "openedAt": "2025-01-15", "balanceAsOf": "2026-11-01", "capitalization": "monthly", "annualRate": 15.5},
              {"id": "g-ext-dep-2", "type": "deposit", "name": "Вклад без капитализации", "target": 2000000, "initialAmount": 0, "deadline": "", "comment": "", "openedAt": "2026-03-01", "balanceAsOf": "2026-03-01", "capitalization": "none", "annualRate": 0},
              {"id": "g-ext-cred-1", "type": "credit", "name": "Кредит авто", "target": 80000000, "initialAmount": 5000000, "deadline": "2029-06-01", "comment": "банк Б", "openedAt": "2024-06-01", "balanceAsOf": "2026-11-01", "capitalization": "monthly", "annualRate": 11.9},
              {"id": "g-ext-cred-2", "type": "credit", "name": "Рассрочка", "target": 12000000, "initialAmount": 0, "deadline": "2027-12-31", "comment": "магазин", "openedAt": "2026-01-01", "balanceAsOf": "", "capitalization": "none", "annualRate": 0}
            ],
            "contributions": [
              {"id": "c-ext-1", "goalId": "g-ext-dep-1", "accountId": "acc-ext-card", "date": "2026-10-10", "amount": 2000000, "source": "премия", "comment": "пополнение вклада"},
              {"id": "c-ext-2", "goalId": "g-ext-dep-1", "accountId": "acc-ext-card", "date": "2026-11-10", "amount": 1500000, "source": "", "comment": ""},
              {"id": "c-ext-3", "goalId": "g-ext-dep-2", "accountId": "acc-ext-cash", "date": "2026-11-01", "amount": 50000, "source": "мелочь", "comment": "пополнение"},
              {"id": "c-ext-4", "goalId": "g-ext-cred-1", "accountId": "acc-ext-card", "date": "2026-11-05", "amount": 3500000, "source": "", "comment": "платёж по кредиту"},
              {"id": "c-ext-5", "goalId": "g-ext-cred-2", "accountId": "acc-ext-joint", "date": "2026-11-01", "amount": 1000000, "source": "совместный", "comment": "платёж рассрочки", "createdAt": "2026-11-01T18:00:00.000Z"}
            ]
          },
          "voiceHabits": {
            "version": 1,
            "mappings": [
              {"id": "habit-ext-1", "phrase": "Пятёрочка", "normalizedPhrase": "пятерочка", "category": "Продукты", "createdAt": "2026-01-10T10:00:00.000Z", "updatedAt": "2026-01-10T10:00:00.000Z"},
              {"id": "habit-ext-2", "phrase": "Метро", "normalizedPhrase": "метро", "category": "Транспорт", "createdAt": "2026-02-01T12:00:00.000Z", "updatedAt": "2026-02-15T12:00:00.000Z"},
              {"id": "habit-ext-3", "phrase": "Аптека 36.6", "normalizedPhrase": "аптека 36 6", "category": "Здоровье", "createdAt": "2026-03-01T08:00:00.000Z", "updatedAt": "2026-03-01T08:00:00.000Z"},
              {"id": "habit-ext-4", "phrase": "ЖКХ", "normalizedPhrase": "жкх", "category": "Коммунальные", "createdAt": "2026-04-01T09:00:00.000Z", "updatedAt": "2026-05-01T09:00:00.000Z"}
            ]
          }
        }
        """.trimIndent()

    val BASIC_V2_JSON: String =
        """
        {
          "application": "Семейный бюджет",
          "version": 2,
          "exportedAt": "2026-12-05T15:00:00.000Z",
          "data": {
            "schemaVersion": 2,
            "accounts": [
              {"id": "acc-a-cash", "name": "Наличные A", "openingBalance": 500000},
              {"id": "acc-a-card", "name": "Карта A", "openingBalance": 10000000, "createdAt": "2026-01-01T10:00:00.000Z"},
              {"id": "acc-a-save", "name": "Копилка A", "openingBalance": 0, "createdAt": "2026-06-01T00:00:00.000Z"}
            ],
            "transfers": [
              {"id": "tr-a-1", "date": "2026-10-10", "fromAccountId": "acc-a-card", "toAccountId": "acc-a-cash", "amount": 200000, "comment": "снятие"},
              {"id": "tr-a-2", "date": "2026-11-05", "fromAccountId": "acc-a-card", "toAccountId": "acc-a-save", "amount": 1500000, "comment": "отложить"},
              {"id": "tr-a-3", "date": "2026-12-01", "fromAccountId": "acc-a-save", "toAccountId": "acc-a-card", "amount": 100000, "comment": "вернуть"}
            ],
            "transactions": [
              {"id": "tx-a-in-1", "date": "2026-10-01", "type": "income", "amount": 8000000, "accountId": "acc-a-card", "category": "Зарплата", "member": "Анна", "comment": "октябрь"},
              {"id": "tx-a-in-2", "date": "2026-11-01", "type": "income", "amount": 8000000, "accountId": "acc-a-card", "category": "Зарплата", "member": "Анна", "comment": "ноябрь"},
              {"id": "tx-a-in-3", "date": "2026-12-01", "type": "income", "amount": 250000, "accountId": "acc-a-cash", "category": "Подарки", "member": "Борис", "comment": ""},
              {"id": "tx-a-ex-1", "date": "2026-10-15", "type": "expense", "amount": 450000, "accountId": "acc-a-card", "category": "Продукты", "member": "Анна", "comment": "магазин"},
              {"id": "tx-a-ex-2", "date": "2026-11-01", "type": "expense", "amount": 12000, "accountId": "acc-a-cash", "category": "Транспорт", "member": "", "comment": ""},
              {"id": "tx-a-ex-3", "date": "2026-11-20", "type": "expense", "amount": 89000, "accountId": "acc-a-card", "category": "Продукты", "member": "Борис", "comment": ""},
              {"id": "tx-a-ex-4", "date": "2026-12-03", "type": "expense", "amount": 350000, "accountId": "acc-a-card", "category": "Коммунальные", "member": "Анна", "comment": "декабрь"}
            ],
            "goals": [],
            "contributions": []
          }
        }
        """.trimIndent()
}
