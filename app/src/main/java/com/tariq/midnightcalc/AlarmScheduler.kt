package com.tariq.midnightcalc

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.ZoneId

/**
 * Schedules the next "1 hour before midnight-of-the-night" alarm. Because
 * Fajr/Maghrib shift a little every day, this recalculates from scratch each
 * time it runs and the receiver reschedules itself right after firing (and
 * again on boot), so the notification always uses today's freshly computed
 * time — no stored/stale data.
 */
object AlarmScheduler {

    private const val REQUEST_CODE = 1001
    const val LEAD_TIME_MINUTES = 60L

    fun scheduleNext(context: Context) {
        val prefs = Prefs(context)
        val zone = ZoneId.of("Asia/Amman")
        val now = java.time.ZonedDateTime.now(zone)

        // Midnight for "tonight" is computed from today's Maghrib -> tomorrow's Fajr;
        // the alarm itself fires LEAD_TIME_MINUTES earlier than that.
        var night = PrayerTimeCalculator.calculateNight(
            date = now.toLocalDate(),
            zone = zone,
            maghribOffsetMin = prefs.maghribOffsetMin,
            fajrOffsetMin = prefs.fajrOffsetMin
        )
        var notifyAt = night.midnight.minusMinutes(LEAD_TIME_MINUTES)

        // If tonight's notify time has already passed, schedule tomorrow night's instead.
        var targetDate: LocalDate = now.toLocalDate()
        if (!notifyAt.isAfter(now)) {
            targetDate = targetDate.plusDays(1)
            night = PrayerTimeCalculator.calculateNight(
                date = targetDate,
                zone = zone,
                maghribOffsetMin = prefs.maghribOffsetMin,
                fajrOffsetMin = prefs.fajrOffsetMin
            )
            notifyAt = night.midnight.minusMinutes(LEAD_TIME_MINUTES)
        }

        prefs.nextMidnightMillis = night.midnight.toInstant().toEpochMilli()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MidnightAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerAt = notifyAt.toInstant().toEpochMilli()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                // Falls back to an inexact alarm if the user hasn't granted the
                // "Alarms & reminders" permission; still fires close to on time.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MidnightAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }
}
