package com.example.trackmate.data.local

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getActiveUserId(): String? = prefs.getString(KEY_ACTIVE_USER_ID, null)

    fun setActiveUserId(userId: String?) {
        prefs.edit().apply {
            if (userId.isNullOrBlank()) {
                remove(KEY_ACTIVE_USER_ID)
            } else {
                putString(KEY_ACTIVE_USER_ID, userId)
            }
        }.apply()
    }

    fun isBackgroundTrackingEnabled(): Boolean =
        prefs.getBoolean(KEY_TRACKING_ENABLED, true)

    fun setBackgroundTrackingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TRACKING_ENABLED, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "trackmate_session"
        private const val KEY_ACTIVE_USER_ID = "active_user_id"
        private const val KEY_TRACKING_ENABLED = "background_tracking_enabled"
    }
}

