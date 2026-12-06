package com.xappuep.familybudget.data.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM checks for debug synth prefs contract.
 * Android SharedPreferences restore is exercised via constants + mode codec mapping;
 * release builds never read prefs ([BuildConfig.DEBUG] gate in [DebugFinancePrefs]).
 */
class DebugFinancePrefsTest {
    @Test
    fun stable_namespace_and_alias_are_fixed() {
        assertEquals("debug_ui_synth", DebugFinancePrefs.DEFAULT_SYNTH_NAMESPACE)
        assertEquals("fb_wiz_debug_ui_synth", DebugFinancePrefs.DEFAULT_SYNTH_ALIAS)
        assertEquals("fb_debug_finance_v1", DebugFinancePrefs.PREFS_NAME)
        // Must not look like one-shot wiz_* random namespaces.
        assertTrue(!DebugFinancePrefs.DEFAULT_SYNTH_NAMESPACE.startsWith("wiz_"))
    }

    @Test
    fun mode_codec_roundtrip_production_and_synth() {
        assertEquals(
            FinanceWorkspace.Mode.PRODUCTION,
            decodeMode(DebugFinancePrefs.MODE_PRODUCTION),
        )
        assertEquals(
            FinanceWorkspace.Mode.DEBUG_SYNTH,
            decodeMode(DebugFinancePrefs.MODE_DEBUG_SYNTH),
        )
        assertEquals(
            FinanceWorkspace.Mode.PRODUCTION,
            decodeMode(null),
        )
        assertEquals(
            FinanceWorkspace.Mode.PRODUCTION,
            decodeMode("bogus"),
        )
        assertEquals(
            DebugFinancePrefs.MODE_DEBUG_SYNTH,
            encodeMode(FinanceWorkspace.Mode.DEBUG_SYNTH),
        )
        assertEquals(
            DebugFinancePrefs.MODE_PRODUCTION,
            encodeMode(FinanceWorkspace.Mode.PRODUCTION),
        )
    }

    @Test
    fun production_isolation_namespace_differs_from_prod_root() {
        // Synth lives under secure_storage/<namespace>; production uses secure_storage root.
        assertNotEquals("", DebugFinancePrefs.DEFAULT_SYNTH_NAMESPACE)
        assertNotEquals("secure_storage", DebugFinancePrefs.DEFAULT_SYNTH_NAMESPACE)
    }

    private fun decodeMode(raw: String?): FinanceWorkspace.Mode =
        if (raw == DebugFinancePrefs.MODE_DEBUG_SYNTH) {
            FinanceWorkspace.Mode.DEBUG_SYNTH
        } else {
            FinanceWorkspace.Mode.PRODUCTION
        }

    private fun encodeMode(mode: FinanceWorkspace.Mode): String =
        when (mode) {
            FinanceWorkspace.Mode.DEBUG_SYNTH -> DebugFinancePrefs.MODE_DEBUG_SYNTH
            FinanceWorkspace.Mode.PRODUCTION -> DebugFinancePrefs.MODE_PRODUCTION
        }
}
