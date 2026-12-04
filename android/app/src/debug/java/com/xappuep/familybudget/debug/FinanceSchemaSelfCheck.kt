package com.xappuep.familybudget.debug

import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Debug-only smoke for financial tables on the production encrypted DB.
 * Uses isolated synth IDs prefixed with `diag_fin_` and deletes them after success.
 * Does not wipe user data or DEK.
 */
class FinanceSchemaSelfCheck(
    private val productionStorage: SecureStorageGateway,
) {
    suspend fun run(): List<SecureStorageCheckResult> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<SecureStorageCheckResult>()
            val provider = productionStorage as? EncryptedDatabaseProvider
            if (provider == null || !productionStorage.isAvailable()) {
                return@withContext listOf(
                    SecureStorageCheckResult(
                        id = "finance_unavailable",
                        titleRu = "Финансовая схема",
                        status = SecureStorageCheckResult.Status.FAIL,
                        detail = "Production storage недоступно",
                    ),
                )
            }

            suspend fun case(
                id: String,
                title: String,
                block: suspend () -> String,
            ): SecureStorageCheckResult =
                try {
                    SecureStorageCheckResult(id, title, SecureStorageCheckResult.Status.PASS, block())
                } catch (t: Throwable) {
                    SecureStorageCheckResult(
                        id,
                        title,
                        SecureStorageCheckResult.Status.FAIL,
                        (t.message ?: t::class.java.simpleName).take(400),
                    )
                }

            val finance = provider.financeRepositoryOrNull()
            results +=
                case("finance_repo", "Доступ к FinanceRepository") {
                    require(finance != null) { "financeRepositoryOrNull() == null" }
                    "ok"
                }
            if (finance == null) return@withContext results

            val prefix = "diag_fin_${System.currentTimeMillis()}"
            val acc1 = "${prefix}_a1"
            val acc2 = "${prefix}_a2"
            val tx = "${prefix}_tx"
            val tr = "${prefix}_tr"
            val goal = "${prefix}_g"
            val contrib = "${prefix}_c"
            val probeId = "${prefix}_probe"

            results +=
                case("finance_crud", "CRUD синтетических финансовых сущностей") {
                    finance.insertAccount(AccountEntity(acc1, "Diag A", 100L, null, 0))
                    finance.insertAccount(AccountEntity(acc2, "Diag B", 0L, null, 1))
                    finance.insertTransaction(
                        TransactionEntity(
                            tx,
                            "2026-12-04",
                            "expense",
                            10L,
                            acc1,
                            "Тест",
                            "",
                            "",
                            null,
                            0,
                        ),
                    )
                    finance.insertTransfer(
                        TransferEntity(tr, "2026-12-04", acc1, acc2, 5L, "", null, 0),
                    )
                    finance.insertGoal(
                        GoalEntity(
                            goal,
                            "deposit",
                            "Diag Goal",
                            1000L,
                            0L,
                            "2027-01-01",
                            "",
                            "2026-01-01",
                            "2026-12-01",
                            "none",
                            1.5,
                            null,
                            0,
                        ),
                    )
                    finance.insertContribution(
                        ContributionEntity(
                            contrib,
                            goal,
                            acc1,
                            "2026-12-04",
                            5L,
                            "",
                            "",
                            null,
                            0,
                        ),
                    )
                    require(finance.getAccount(acc1)?.openingBalanceMinor == 100L)
                    require(finance.getAccount(acc1)?.sourceIndex == 0)
                    require(finance.getTransaction(tx)?.amountMinor == 10L)
                    require(finance.getTransfer(tr)?.amountMinor == 5L)
                    require(finance.getGoal(goal)?.annualRate == 1.5)
                    require(finance.getContribution(contrib)?.goalId == goal)
                    "копейки Long; sourceIndex; annualRate Double; связи OK"
                }

            results +=
                case("finance_probe_intact", "Контрольный probe после finance write") {
                    productionStorage.withDatabase { db ->
                        db.storageProbeDao().upsert(
                            StorageProbeEntity(probeId, "DIAG_FIN", "tmp", System.currentTimeMillis()),
                        )
                    }
                    val row =
                        productionStorage.withDatabase {
                            it.storageProbeDao().getById(probeId)
                        }
                    require(row?.marker == "DIAG_FIN")
                    productionStorage.withDatabase {
                        it.openHelper.writableDatabase.execSQL(
                            "DELETE FROM storage_probe WHERE id = ?",
                            arrayOf(probeId),
                        )
                    }
                    "probe read/write OK"
                }

            results +=
                case("finance_cleanup", "Удаление диагностических finance-строк") {
                    productionStorage.withDatabase { db ->
                        val sql = db.openHelper.writableDatabase
                        sql.execSQL("DELETE FROM contributions WHERE id = ?", arrayOf(contrib))
                        sql.execSQL("DELETE FROM transfers WHERE id = ?", arrayOf(tr))
                        sql.execSQL("DELETE FROM transactions WHERE id = ?", arrayOf(tx))
                        sql.execSQL("DELETE FROM goals WHERE id = ?", arrayOf(goal))
                        sql.execSQL("DELETE FROM accounts WHERE id IN (?, ?)", arrayOf(acc1, acc2))
                    }
                    require(finance.getAccount(acc1) == null)
                    "очищено"
                }

            results
        }
}
