package com.xappuep.familybudget.data.finance

/**
 * PWA `accounts.js` `deleteAccount` guards (without confirm UI).
 */
object AccountDeletePolicy {
    sealed class BlockReason {
        data object LinkedRecords : BlockReason()

        data object LastAccount : BlockReason()
    }

    fun blockReason(
        accountId: String,
        accountCount: Int,
        transactionAccountIds: Collection<String>,
        transferFromIds: Collection<String>,
        transferToIds: Collection<String>,
        contributionAccountIds: Collection<String>,
    ): BlockReason? {
        val used =
            transactionAccountIds.any { it == accountId } ||
                transferFromIds.any { it == accountId } ||
                transferToIds.any { it == accountId } ||
                contributionAccountIds.any { it == accountId }
        if (used) return BlockReason.LinkedRecords
        if (accountCount <= 1) return BlockReason.LastAccount
        return null
    }

    fun messageRu(reason: BlockReason): String =
        when (reason) {
            BlockReason.LinkedRecords -> "Счёт используется в операциях или переводах."
            BlockReason.LastAccount -> "Нельзя удалить единственный счёт."
        }
}
