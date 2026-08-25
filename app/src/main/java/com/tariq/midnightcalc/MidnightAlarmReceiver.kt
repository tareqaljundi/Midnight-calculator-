package com.tariq.midnightcalc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class MidnightAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        if (prefs.notificationsEnabled) {
            NotificationHelper.createChannel(context)
            NotificationHelper.showMidnightNotification(context)
        }
        // Always reschedule for the next night, recalculated fresh (times shift daily).
        AlarmScheduler.scheduleNext(context)
    }
}
