package com.tariq.midnightcalc

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.tariq.midnightcalc.databinding.ActivityMainBinding
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs
    private val zone = ZoneId.of("Asia/Amman")
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            prefs.notificationsEnabled = true
            binding.switchNotifications.isChecked = true
            AlarmScheduler.scheduleNext(this)
        } else {
            binding.switchNotifications.isChecked = false
        }
        refreshDisplay()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs(this)
        NotificationHelper.createChannel(this)

        binding.switchNotifications.isChecked = prefs.notificationsEnabled

        binding.switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                enableNotifications()
            } else {
                prefs.notificationsEnabled = false
                AlarmScheduler.cancel(this)
                refreshDisplay()
            }
        }

        refreshDisplay()

        if (prefs.notificationsEnabled) {
            ensureExactAlarmPermissionThenSchedule()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDisplay()
    }

    private fun enableNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        prefs.notificationsEnabled = true
        ensureExactAlarmPermissionThenSchedule()
        refreshDisplay()
    }

    private fun ensureExactAlarmPermissionThenSchedule() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
        }
        AlarmScheduler.scheduleNext(this)
    }

    private fun refreshDisplay() {
        val today = java.time.ZonedDateTime.now(zone).toLocalDate()
        val night = PrayerTimeCalculator.calculateNight(
            date = today,
            zone = zone,
            maghribOffsetMin = prefs.maghribOffsetMin,
            fajrOffsetMin = prefs.fajrOffsetMin
        )

        binding.textMaghrib.text = getString(R.string.label_maghrib, night.maghrib.format(timeFormatter))
        binding.textFajr.text = getString(R.string.label_fajr, night.fajrNextDay.format(timeFormatter))
        binding.textMidnight.text = getString(R.string.label_midnight, night.midnight.format(timeFormatter))
        binding.textLastThird.text = getString(R.string.label_last_third, night.lastThirdStart.format(timeFormatter))
        binding.textFirstThird.text = getString(R.string.label_first_third, night.firstThirdStart.format(timeFormatter))
    }
}
