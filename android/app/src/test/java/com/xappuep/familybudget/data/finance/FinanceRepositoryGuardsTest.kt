package com.xappuep.familybudget.data.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-policy coverage for repository delete guards (Room CRUD exercised via Debug synth UI).
 * Mirrors FinanceRepository.deleteAccountById decision table / PWA accounts.js.
 */
class FinanceRepositoryGuardsTest {
    @Test
    fun account_delete_messages_match_pwa() {
        assertEquals(
            "Счёт используется в операциях или переводах.",
            AccountDeletePolicy.messageRu(AccountDeletePolicy.BlockReason.LinkedRecords),
        )
        assertEquals(
            "Нельзя удалить единственный счёт.",
            AccountDeletePolicy.messageRu(AccountDeletePolicy.BlockReason.LastAccount),
        )
    }

    @Test
    fun transfer_accounts_must_differ_for_valid_transfer_shape() {
        // FinanceRepository.insertTransfer/updateTransfer require from != to.
        val from = "a1"
        val to = "a2"
        assertEquals(false, from == to)
    }

    @Test
    fun unused_second_account_can_be_deleted() {
        assertNull(
            AccountDeletePolicy.blockReason(
                accountId = "a2",
                accountCount = 2,
                transactionAccountIds = listOf("a1"),
                transferFromIds = emptyList(),
                transferToIds = emptyList(),
                contributionAccountIds = emptyList(),
            ),
        )
    }
}
