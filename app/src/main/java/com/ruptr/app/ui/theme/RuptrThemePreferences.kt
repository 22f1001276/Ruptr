package com.ruptr.app.ui.theme

import android.content.Context
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class RuptrThemeMode { SYSTEM, LIGHT, DARK }

object RuptrThemePreferences {
    private const val PREFERENCES_NAME = "ruptr_theme"
    private const val KEY_MODE = "mode"

    fun current(context: Context): RuptrThemeMode = runCatching {
        RuptrThemeMode.valueOf(preferences(context).getString(KEY_MODE, RuptrThemeMode.SYSTEM.name).orEmpty())
    }.getOrDefault(RuptrThemeMode.SYSTEM)

    fun save(context: Context, mode: RuptrThemeMode) {
        preferences(context).edit().putString(KEY_MODE, mode.name).apply()
    }

    fun observe(context: Context): Flow<RuptrThemeMode> = callbackFlow {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_MODE) trySend(current(context))
        }
        val preferences = preferences(context)
        trySend(current(context))
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
