package com.ruptr.app.data

import android.content.Context

/** Optional, local-only support details used only when a user asks for a second intervention. */
object RecoveryPreferences {
    private const val PREFERENCES_NAME = "ruptr_recovery"
    private const val KEY_FRIEND_NAME = "trusted_friend_name"
    private const val KEY_FRIEND_PHONE = "trusted_friend_phone"
    private const val KEY_PERSONAL_REMINDER = "personal_reminder"
    private const val KEY_PERSONAL_GOAL = "personal_goal"

    fun supportPlan(context: Context): SupportPlan {
        val preferences = preferences(context)
        return SupportPlan(
            friendName = preferences.getString(KEY_FRIEND_NAME, "").orEmpty(),
            friendPhone = preferences.getString(KEY_FRIEND_PHONE, "").orEmpty(),
            personalReminder = preferences.getString(KEY_PERSONAL_REMINDER, "").orEmpty(),
            personalGoal = preferences.getString(KEY_PERSONAL_GOAL, "").orEmpty(),
        )
    }

    fun saveSupportPlan(context: Context, plan: SupportPlan) {
        preferences(context).edit()
            .putString(KEY_FRIEND_NAME, plan.friendName.trim().take(MAX_FRIEND_NAME_LENGTH))
            .putString(KEY_FRIEND_PHONE, plan.friendPhone.trim().take(MAX_PHONE_LENGTH))
            .putString(KEY_PERSONAL_REMINDER, plan.personalReminder.trim().take(MAX_REMINDER_LENGTH))
            .putString(KEY_PERSONAL_GOAL, plan.personalGoal.trim().take(MAX_GOAL_LENGTH))
            .apply()
    }

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private const val MAX_FRIEND_NAME_LENGTH = 48
    private const val MAX_PHONE_LENGTH = 32
    private const val MAX_REMINDER_LENGTH = 280
    private const val MAX_GOAL_LENGTH = 180
}

data class SupportPlan(
    val friendName: String = "",
    val friendPhone: String = "",
    val personalReminder: String = "",
    val personalGoal: String = "",
) {
    val hasTrustedFriend: Boolean get() = friendName.isNotBlank() && friendPhone.isNotBlank()
    val hasPersonalReminder: Boolean get() = personalReminder.isNotBlank()
}
