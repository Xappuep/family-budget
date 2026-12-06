package com.xappuep.familybudget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.xappuep.familybudget.data.preferences.ThemeMode

/** Deep blue-graphite / slate finance palette — no Material purple defaults. */
val TealPrimary = Color(0xFF14B8A6)
val TealPrimaryDark = Color(0xFF2DD4BF)
val TealOnPrimary = Color(0xFF042F2E)
val TealContainer = Color(0xFF134E4A)
val OnTealContainer = Color(0xFFCCFBF1)

val BgDark = Color(0xFF0B1220)
val SurfaceDark = Color(0xFF0F172A)
val CardDark = Color(0xFF1E293B)
val OnDark = Color(0xFFE2E8F0)
val OnDarkMuted = Color(0xFF94A3B8)

val BgLight = Color(0xFFF1F5F9)
val SurfaceLight = Color(0xFFF8FAFC)
val CardLight = Color(0xFFFFFFFF)
val OnLight = Color(0xFF0F172A)
val OnLightMuted = Color(0xFF475569)

val IncomeGreen = Color(0xFF22C55E)
val ExpenseRed = Color(0xFFEF4444)
val SavingsAmber = Color(0xFFF59E0B)
val TransferSlate = Color(0xFF64748B)
val SynthBannerBg = Color(0xFF78350F)
val SynthBannerFg = Color(0xFFFFFBEB)

/**
 * Accents and surfaces used by finance screens.
 * Prefer these over Material tertiary / secondary purple leftovers.
 */
object FinanceColors {
    val Income = IncomeGreen
    val Expense = ExpenseRed
    val Savings = SavingsAmber
    val Transfer = TransferSlate
    val Teal = TealPrimary
    val SynthBg = SynthBannerBg
    val SynthFg = SynthBannerFg

    @Composable
    @ReadOnlyComposable
    fun cardBg(): Color {
        val bg = MaterialTheme.colorScheme.background
        // Dark backgrounds are near #0B1220 / #0F172A
        return if (bg.red + bg.green + bg.blue < 1.2f) CardDark else CardLight
    }

    @Composable
    @ReadOnlyComposable
    fun mutedText(): Color = MaterialTheme.colorScheme.onSurfaceVariant

    @Composable
    @ReadOnlyComposable
    fun moneyHighContrast(): Color = MaterialTheme.colorScheme.onSurface
}

fun resolveDarkTheme(
    themeMode: ThemeMode,
    systemDark: Boolean,
): Boolean =
    when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

@Composable
fun isAppDarkTheme(themeMode: ThemeMode): Boolean =
    resolveDarkTheme(themeMode, isSystemInDarkTheme())
