package com.xappuep.familybudget.data.importdata

/**
 * Limits aligned with PWA 8.2 (`backup.js` 5 MB; `storage.js` SafeInteger / field lengths).
 */
object PwaImportLimits {
    const val MAX_BYTES: Int = 5 * 1024 * 1024
    const val SCHEMA_VERSION: Int = 2

    /** JavaScript Number.MAX_SAFE_INTEGER / MIN_SAFE_INTEGER */
    const val SAFE_INTEGER_MAX: Long = 9_007_199_254_740_991L
    const val SAFE_INTEGER_MIN: Long = -9_007_199_254_740_991L

    const val ID_MAX: Int = 200
    const val ACCOUNT_NAME_MAX: Int = 80
    const val CATEGORY_MAX: Int = 200
    const val MEMBER_MAX: Int = 200
    const val TX_COMMENT_MAX: Int = 2000
    const val TRANSFER_COMMENT_MAX: Int = 300
    const val GOAL_NAME_MAX: Int = 200
    const val GOAL_COMMENT_MAX: Int = 2000
    const val CONTRIB_SOURCE_MAX: Int = 200
    const val CONTRIB_COMMENT_MAX: Int = 2000

    const val ANNUAL_RATE_MIN: Double = 0.0
    const val ANNUAL_RATE_MAX: Double = 100.0
}
