package com.xappuep.familybudget.domain.finance

/**
 * PWA `GOAL_TYPE` / `getGoalType` — non-credit → deposit.
 */
enum class GoalType(val value: String) {
    DEPOSIT("deposit"),
    CREDIT("credit");

    companion object {
        fun of(type: String?): GoalType =
            if (type == CREDIT.value) CREDIT else DEPOSIT
    }
}
