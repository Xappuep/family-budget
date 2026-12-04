package com.xappuep.familybudget.data.finance

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Room schema version is independent of PWA backup schemaVersion 2.
 * v1 = probe only (10.2.3); v2 = + financial tables (10.2.4 initial);
 * v3 = + sourceIndex for PWA array order (10.2.4 acceptance fix).
 * Does not drop `storage_probe` or touch DEK/Keystore.
 */
object FinanceMigrations {
    val MIGRATION_1_2: Migration =
        object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `accounts` (
                      `id` TEXT NOT NULL,
                      `name` TEXT NOT NULL,
                      `openingBalanceMinor` INTEGER NOT NULL,
                      `createdAt` TEXT,
                      PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_accounts_name` ON `accounts` (`name`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goals` (
                      `id` TEXT NOT NULL,
                      `type` TEXT NOT NULL,
                      `name` TEXT NOT NULL,
                      `targetMinor` INTEGER NOT NULL,
                      `initialAmountMinor` INTEGER NOT NULL,
                      `deadline` TEXT NOT NULL,
                      `comment` TEXT NOT NULL,
                      `openedAt` TEXT NOT NULL,
                      `balanceAsOf` TEXT NOT NULL,
                      `capitalization` TEXT NOT NULL,
                      `annualRate` REAL NOT NULL,
                      `createdAt` TEXT,
                      PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_goals_type` ON `goals` (`type`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_goals_openedAt` ON `goals` (`openedAt`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transfers` (
                      `id` TEXT NOT NULL,
                      `date` TEXT NOT NULL,
                      `fromAccountId` TEXT NOT NULL,
                      `toAccountId` TEXT NOT NULL,
                      `amountMinor` INTEGER NOT NULL,
                      `comment` TEXT NOT NULL,
                      `createdAt` TEXT,
                      PRIMARY KEY(`id`),
                      FOREIGN KEY(`fromAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION,
                      FOREIGN KEY(`toAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transfers_fromAccountId` ON `transfers` (`fromAccountId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transfers_toAccountId` ON `transfers` (`toAccountId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transfers_date` ON `transfers` (`date`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transactions` (
                      `id` TEXT NOT NULL,
                      `date` TEXT NOT NULL,
                      `type` TEXT NOT NULL,
                      `amountMinor` INTEGER NOT NULL,
                      `accountId` TEXT NOT NULL,
                      `category` TEXT NOT NULL,
                      `member` TEXT NOT NULL,
                      `comment` TEXT NOT NULL,
                      `createdAt` TEXT,
                      PRIMARY KEY(`id`),
                      FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_date` ON `transactions` (`date`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `contributions` (
                      `id` TEXT NOT NULL,
                      `goalId` TEXT NOT NULL,
                      `accountId` TEXT NOT NULL,
                      `date` TEXT NOT NULL,
                      `amountMinor` INTEGER NOT NULL,
                      `source` TEXT NOT NULL,
                      `comment` TEXT NOT NULL,
                      `createdAt` TEXT,
                      PRIMARY KEY(`id`),
                      FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION,
                      FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_contributions_goalId` ON `contributions` (`goalId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_contributions_accountId` ON `contributions` (`accountId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_contributions_date` ON `contributions` (`date`)",
                )
            }
        }

    /**
     * Devices already on Room v2 (Redmi Debug 0.1.3/4) receive sourceIndex here.
     * Fresh installs open at v3 with the column present from entity DDL.
     */
    val MIGRATION_2_3: Migration =
        object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `accounts` ADD COLUMN `sourceIndex` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_accounts_sourceIndex` ON `accounts` (`sourceIndex`)",
                )

                db.execSQL(
                    "ALTER TABLE `goals` ADD COLUMN `sourceIndex` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_goals_sourceIndex` ON `goals` (`sourceIndex`)",
                )

                db.execSQL(
                    "ALTER TABLE `transfers` ADD COLUMN `sourceIndex` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transfers_sourceIndex` ON `transfers` (`sourceIndex`)",
                )

                db.execSQL(
                    "ALTER TABLE `transactions` ADD COLUMN `sourceIndex` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_sourceIndex` ON `transactions` (`sourceIndex`)",
                )

                db.execSQL(
                    "ALTER TABLE `contributions` ADD COLUMN `sourceIndex` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_contributions_sourceIndex` ON `contributions` (`sourceIndex`)",
                )
            }
        }

    /** 10.2.6: voice_habits table (dictionary version 1 ≠ PWA schemaVersion / Room). */
    val MIGRATION_3_4: Migration =
        object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_habits` (
                      `id` TEXT NOT NULL,
                      `phrase` TEXT NOT NULL,
                      `normalizedPhrase` TEXT NOT NULL,
                      `category` TEXT NOT NULL,
                      `createdAt` TEXT NOT NULL,
                      `updatedAt` TEXT NOT NULL,
                      `sourceIndex` INTEGER NOT NULL,
                      PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_voice_habits_normalizedPhrase` " +
                        "ON `voice_habits` (`normalizedPhrase`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_voice_habits_sourceIndex` " +
                        "ON `voice_habits` (`sourceIndex`)",
                )
            }
        }
}
