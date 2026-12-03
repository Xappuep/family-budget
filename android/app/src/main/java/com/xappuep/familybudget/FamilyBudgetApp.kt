package com.xappuep.familybudget

import android.app.Application
import com.xappuep.familybudget.data.preferences.ThemePreferencesRepository

class FamilyBudgetApp : Application() {
    lateinit var themePreferencesRepository: ThemePreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        themePreferencesRepository = ThemePreferencesRepository(this)
    }
}
