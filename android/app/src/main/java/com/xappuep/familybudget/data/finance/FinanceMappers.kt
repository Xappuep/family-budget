package com.xappuep.familybudget.data.finance

import com.xappuep.familybudget.domain.finance.AccountCalcInput
import com.xappuep.familybudget.domain.finance.ContributionRef
import com.xappuep.familybudget.domain.finance.GoalCalcInput
import com.xappuep.familybudget.domain.finance.TransactionRef
import com.xappuep.familybudget.domain.finance.TransferRef

fun AccountEntity.toCalcInput() =
    AccountCalcInput(id = id, openingBalance = openingBalanceMinor)

fun TransactionEntity.toRef() =
    TransactionRef(
        accountId = accountId,
        type = type,
        amount = amountMinor,
        date = date,
        category = category,
    )

fun TransferEntity.toRef() =
    TransferRef(
        fromAccountId = fromAccountId,
        toAccountId = toAccountId,
        amount = amountMinor,
    )

fun ContributionEntity.toRef() =
    ContributionRef(
        goalId = goalId,
        amount = amountMinor,
        date = date,
        accountId = accountId,
        id = id,
    )

fun GoalEntity.toCalcInput() =
    GoalCalcInput(
        id = id,
        type = type,
        initialAmount = initialAmountMinor,
        target = targetMinor,
        annualRate = annualRate,
        openedAt = openedAt,
        balanceAsOf = balanceAsOf,
        capitalization = capitalization,
        deadline = deadline,
        createdAt = createdAt,
    )
