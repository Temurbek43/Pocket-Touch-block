package com.temurbek.pockettouchlock.data

import android.content.Context
import android.content.SharedPreferences

enum class UnlockMode(val key: String) {
    DOUBLE_TAP("double_tap"),
    LONG_PRESS("long_press");

    companion object {
        fun fromKey(value: String?): UnlockMode =
            entries.firstOrNull { it.key == value } ?: DOUBLE_TAP
    }
}

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var unlockMode: UnlockMode
        get() = UnlockMode.fromKey(prefs.getString(KEY_UNLOCK_MODE, UnlockMode.DOUBLE_TAP.key))
        set(value) = prefs.edit().putString(KEY_UNLOCK_MODE, value.key).apply()

    var dimBrightness: Boolean
        get() = prefs.getBoolean(KEY_DIM_BRIGHTNESS, true)
        set(value) = prefs.edit().putBoolean(KEY_DIM_BRIGHTNESS, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()

    var showClockOnTouch: Boolean
        get() = prefs.getBoolean(KEY_SHOW_CLOCK_ON_TOUCH, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_CLOCK_ON_TOUCH, value).apply()

    var autoUnlockOnCall: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UNLOCK_ON_CALL, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_UNLOCK_ON_CALL, value).apply()

    companion object {
        private const val PREFS_NAME = "pocket_touch_lock_prefs"
        private const val KEY_UNLOCK_MODE = "unlock_mode"
        private const val KEY_DIM_BRIGHTNESS = "dim_brightness"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_SHOW_CLOCK_ON_TOUCH = "show_clock_on_touch"
        private const val KEY_AUTO_UNLOCK_ON_CALL = "auto_unlock_on_call"
    }
}
