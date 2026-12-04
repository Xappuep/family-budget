package com.xappuep.familybudget.data.importdata

import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.data.voice.VoiceHabitEntity

data class ValidatedPwaFinance(
    val application: String?,
    val exportedAt: String?,
    val formatVersion: Int,
    val schemaVersion: Int,
    val accounts: List<AccountEntity>,
    val transfers: List<TransferEntity>,
    val transactions: List<TransactionEntity>,
    val goals: List<GoalEntity>,
    val contributions: List<ContributionEntity>,
    val voiceHabits: VoiceHabitsParseResult,
    val defaultsApplied: List<String>,
    val moneySums: PwaImportMoneySums,
)
