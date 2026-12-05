package com.xappuep.familybudget.domain.finance

/**
 * PWA `getAccountBalance` + `getAvailableAccountBalanceForContribution`.
 */
object AccountBalance {
    fun balance(
        account: AccountCalcInput?,
        transactions: List<TransactionRef>,
        transfers: List<TransferRef>,
        contributions: List<ContributionRef>,
    ): Long {
        if (account == null) return 0L
        val accountId = account.id

        var transactionChange = 0L
        for (transaction in transactions) {
            if (transaction.accountId != accountId) continue
            val amount = Money.coerceNonNegative(transaction.amount)
            transactionChange += if (transaction.type == "income") amount else -amount
        }

        var transferChange = 0L
        for (transfer in transfers) {
            val amount = Money.coerceNonNegative(transfer.amount)
            if (transfer.fromAccountId == accountId) transferChange -= amount
            if (transfer.toAccountId == accountId) transferChange += amount
        }

        var contributionChange = 0L
        for (contribution in contributions) {
            if (contribution.accountId == accountId) {
                contributionChange -= Money.coerceNonNegative(contribution.amount)
            }
        }

        // PWA: Number(account.openingBalance || 0) — opening may be negative.
        return account.openingBalance + transactionChange + transferChange + contributionChange
    }

    fun availableForContribution(
        account: AccountCalcInput?,
        transactions: List<TransactionRef>,
        transfers: List<TransferRef>,
        contributions: List<ContributionRef>,
        contributionId: String = "",
    ): Long {
        val accountId = account?.id ?: return 0L
        val existing =
            if (contributionId.isNotEmpty()) {
                contributions.find { it.id == contributionId }
            } else {
                null
            }
        val refundableAmount =
            if (existing?.accountId == accountId) {
                Money.coerceNonNegative(existing.amount)
            } else {
                0L
            }
        return balance(account, transactions, transfers, contributions) + refundableAmount
    }
}
