package com.tariq.midnightcalc

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("midnight_calc_prefs", Context.MODE_PRIVATE)

    var notificationsEnabled: Boolean
        get() = sp.getBoolean("notifications_enabled", true)
        set(value) = sp.edit().putBoolean("notifications_enabled", value).apply()

    var nextMidnightMillis: Long
        get() = sp.getLong("next_midnight_millis", 0L)
        set(value) = sp.edit().putLong("next_midnight_millis", value).apply()

    // Optional calibration in minutes, in case you ever want to align exactly
    // with the printed Awqaf calendar (default 0 = pure astronomical calculation).
    var maghribOffsetMin: Int
        get() = sp.getInt("maghrib_offset_min", 0)
        set(value) = sp.edit().putInt("maghrib_offset_min", value).apply()

    var fajrOffsetMin: Int
        get() = sp.getInt("fajr_offset_min", 0)
        set(value) = sp.edit().putInt("fajr_offset_min", value).apply()
}
