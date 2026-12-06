package com.xappuep.familybudget.data.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeletePolicyTest {
    @Test
    fun blocks_when_linked_transaction() {
        val reason =
            AccountDeletePolicy.blockReason(
                accountId = "a1",
                accountCount = 2,
                transactionAccountIds = listOf("a1"),
                transferFromIds = emptyList(),
                transferToIds = emptyList(),
                contributionAccountIds = emptyList(),
            )
        assertEquals(AccountDeletePolicy.BlockReason.LinkedRecords, reason)
        assertTrue(AccountDeletePolicy.messageRu(reason!!).contains("используется"))
    }

    @Test
    fun blocks_when_linked_transfer_or_contribution() {
        assertEquals(
            AccountDeletePolicy.BlockReason.LinkedRecords,
            AccountDeletePolicy.blockReason(
                accountId = "a1",
                accountCount = 3,
                transactionAccountIds = emptyList(),
                transferFromIds = listOf("a1"),
                transferToIds = emptyList(),
                contributionAccountIds = emptyList(),
            ),
        )
        assertEquals(
            AccountDeletePolicy.BlockReason.LinkedRecords,
            AccountDeletePolicy.blockReason(
                accountId = "a1",
                accountCount = 3,
                transactionAccountIds = emptyList(),
                transferFromIds = emptyList(),
                transferToIds = listOf("x"),
                contributionAccountIds = listOf("a1"),
            ),
        )
    }

    @Test
    fun blocks_last_account() {
        val reason =
            AccountDeletePolicy.blockReason(
                accountId = "only",
                accountCount = 1,
                transactionAccountIds = emptyList(),
                transferFromIds = emptyList(),
                transferToIds = emptyList(),
                contributionAccountIds = emptyList(),
            )
        assertEquals(AccountDeletePolicy.BlockReason.LastAccount, reason)
    }

    @Test
    fun allows_when_safe() {
        assertNull(
            AccountDeletePolicy.blockReason(
                accountId = "a2",
                accountCount = 2,
                transactionAccountIds = listOf("a1"),
                transferFromIds = listOf("a1"),
                transferToIds = listOf("a1"),
                contributionAccountIds = listOf("a1"),
            ),
        )
    }
}
