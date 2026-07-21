package com.ruptr.app.data

import android.content.Context

/** Persists only whether the introductory flow has been acknowledged. */
object OnboardingPreferences {
    private const val PREFERENCES_NAME = "ruptr_onboarding"
    private const val KEY_COMPLETED = "completed"

    fun isComplete(context: Context): Boolean = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_COMPLETED, false)

    fun markComplete(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_COMPLETED, true)
            .apply()
    }
}
