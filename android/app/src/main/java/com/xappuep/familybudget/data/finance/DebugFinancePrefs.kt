package com.xappuep.familybudget.data.finance

import android.content.Context
import android.content.SharedPreferences
import com.xappuep.familybudget.BuildConfig

/**
 * Debug-only persistence for product-UI synth mode.
 * Release builds never read or write these prefs ([BuildConfig.DEBUG] gate).
 */
class DebugFinancePrefs(
    context: Context,
) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences?
        get() {
            if (!BuildConfig.DEBUG) return null
            return appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

    fun readMode(): FinanceWorkspace.Mode {
        val raw = prefs?.getString(KEY_MODE, MODE_PRODUCTION) ?: MODE_PRODUCTION
        return if (raw == MODE_DEBUG_SYNTH) {
            FinanceWorkspace.Mode.DEBUG_SYNTH
        } else {
            FinanceWorkspace.Mode.PRODUCTION
        }
    }

    fun readSynthNamespace(): String =
        prefs?.getString(KEY_SYNTH_NAMESPACE, DEFAULT_SYNTH_NAMESPACE)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_SYNTH_NAMESPACE

    fun writeMode(mode: FinanceWorkspace.Mode) {
        val p = prefs ?: return
        p.edit()
            .putString(
                KEY_MODE,
                when (mode) {
                    FinanceWorkspace.Mode.DEBUG_SYNTH -> MODE_DEBUG_SYNTH
                    FinanceWorkspace.Mode.PRODUCTION -> MODE_PRODUCTION
                },
            )
            .putString(KEY_SYNTH_NAMESPACE, DEFAULT_SYNTH_NAMESPACE)
            .apply()
    }

    fun clearSynthMode() {
        val p = prefs ?: return
        p.edit()
            .putString(KEY_MODE, MODE_PRODUCTION)
            .putString(KEY_SYNTH_NAMESPACE, DEFAULT_SYNTH_NAMESPACE)
            .apply()
    }

    companion object {
        const val PREFS_NAME: String = "fb_debug_finance_v1"
        const val KEY_MODE: String = "mode"
        const val KEY_SYNTH_NAMESPACE: String = "synthNamespace"
        const val MODE_PRODUCTION: String = "PRODUCTION"
        const val MODE_DEBUG_SYNTH: String = "DEBUG_SYNTH"
        const val DEFAULT_SYNTH_NAMESPACE: String = "debug_ui_synth"
        const val DEFAULT_SYNTH_ALIAS: String = "fb_wiz_debug_ui_synth"
    }
}
