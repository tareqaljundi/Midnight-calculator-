package com.tariq.midnightcalc

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.*

/**
 * Computes Maghrib (sunset) and Fajr times from first principles using standard
 * solar-position astronomy (the same underlying math used by every prayer-time
 * calculator: solar declination + equation of time + hour angle for a given
 * depression angle below the horizon).
 *
 * Default angle: Fajr = 18 degrees, which matches Jordan's Ministry of Awqaf &
 * Islamic Affairs method for Amman. Maghrib uses the standard sunset depression
 * angle (0.833 degrees, accounting for atmospheric refraction + solar radius).
 *
 * Small calibration offsets (in minutes) are exposed so the times can be nudged
 * to match the official Awqaf timetable exactly if there's ever a minor drift.
 */
object PrayerTimeCalculator {

    // Fixed coordinates for Zarqa, Jordan
    const val ZARQA_LAT = 32.0728
    const val ZARQA_LNG = 36.0876

    const val FAJR_ANGLE = 18.0
    const val SUNSET_ANGLE = 0.833

    data class NightTimes(
        val maghrib: ZonedDateTime,
        val fajrNextDay: ZonedDateTime,
        val midnight: ZonedDateTime,
        val firstThirdStart: ZonedDateTime,
        val lastThirdStart: ZonedDateTime
    )

    /**
     * Returns Maghrib for [date] and Fajr for the following day, plus the
     * derived midnight / thirds of the night between them.
     *
     * [maghribOffsetMin] / [fajrOffsetMin] let the user calibrate a couple of
     * minutes against the official Awqaf calendar if desired (default 0).
     */
    fun calculateNight(
        date: LocalDate,
        zone: ZoneId = ZoneId.of("Asia/Amman"),
        lat: Double = ZARQA_LAT,
        lng: Double = ZARQA_LNG,
        maghribOffsetMin: Int = 0,
        fajrOffsetMin: Int = 0
    ): NightTimes {
        val maghrib = sunEvent(date, zone, lat, lng, SUNSET_ANGLE, isMorning = false)
            .plusMinutes(maghribOffsetMin.toLong())
        val fajrNextDay = sunEvent(date.plusDays(1), zone, lat, lng, FAJR_ANGLE, isMorning = true)
            .plusMinutes(fajrOffsetMin.toLong())

        val nightSeconds = java.time.Duration.between(maghrib, fajrNextDay).seconds
        val midnight = maghrib.plusSeconds(nightSeconds / 2)
        val firstThirdStart = maghrib.plusSeconds(nightSeconds / 3)
        val lastThirdStart = maghrib.plusSeconds(nightSeconds * 2 / 3)

        return NightTimes(maghrib, fajrNextDay, midnight, firstThirdStart, lastThirdStart)
    }

    /**
     * Core solar event calculation: returns the local date-time at which the
     * sun is [angle] degrees below the horizon, either before sunrise
     * ([isMorning] = true, e.g. Fajr) or after sunset ([isMorning] = false, e.g. Maghrib).
     */
    private fun sunEvent(
        date: LocalDate,
        zone: ZoneId,
        lat: Double,
        lng: Double,
        angle: Double,
        isMorning: Boolean
    ): ZonedDateTime {
        val jd = julianDay(date)
        val d = jd - 2451545.0 // days since J2000.0

        val g = normalizeDeg(357.529 + 0.98560028 * d)       // mean anomaly
        val q = normalizeDeg(280.459 + 0.98564736 * d)       // mean longitude
        val l = normalizeDeg(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g)) // apparent longitude
        val e = 23.439 - 0.00000036 * d                       // obliquity of the ecliptic

        val ra = normalizeDeg(atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l))) / 15.0 // right ascension in hours
        val decl = asin(sinDeg(e) * sinDeg(l)) // radians

        // Equation of time in hours
        var eqTime = q / 15.0 - fixHour(ra)
        eqTime = fixHourSigned(eqTime)

        val latRad = Math.toRadians(lat)
        val cosHa = (-sinDeg(angle) - sin(latRad) * sin(decl)) / (cos(latRad) * cos(decl))
        val haClamped = cosHa.coerceIn(-1.0, 1.0)
        val hourAngle = Math.toDegrees(acos(haClamped)) / 15.0 // hours

        // UTC offset for the zone on this date, in decimal hours
        val zoneOffsetHours = zone.rules.getOffset(date.atStartOfDay(zone).toInstant()).totalSeconds / 3600.0

        val solarNoon = 12.0 + zoneOffsetHours - lng / 15.0 - eqTime
        val eventHour = if (isMorning) solarNoon - hourAngle else solarNoon + hourAngle

        return hoursToZonedDateTime(date, eventHour, zone)
    }

    private fun julianDay(date: LocalDate): Double {
        var y = date.year
        var m = date.monthValue
        val dayOfMonth = date.dayOfMonth
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + dayOfMonth + b - 1524.5
    }

    private fun hoursToZonedDateTime(date: LocalDate, hours: Double, zone: ZoneId): ZonedDateTime {
        var h = hours
        var d = date
        // Normalize into [0, 24) and roll the date over if needed
        while (h < 0) { h += 24.0; d = d.minusDays(1) }
        while (h >= 24.0) { h -= 24.0; d = d.plusDays(1) }

        val totalSeconds = (h * 3600.0).roundToLong()
        val hh = (totalSeconds / 3600).toInt()
        val mm = ((totalSeconds % 3600) / 60).toInt()
        val ss = (totalSeconds % 60).toInt()

        return ZonedDateTime.of(LocalDateTime.of(d, java.time.LocalTime.of(hh, mm, ss)), zone)
    }

    private fun normalizeDeg(x: Double): Double {
        var v = x % 360.0
        if (v < 0) v += 360.0
        return v
    }

    private fun fixHour(x: Double): Double {
        var v = x % 24.0
        if (v < 0) v += 24.0
        return v
    }

    private fun fixHourSigned(x: Double): Double {
        var v = x
        while (v > 12) v -= 24.0
        while (v < -12) v += 24.0
        return v
    }

    private fun sinDeg(deg: Double) = sin(Math.toRadians(deg))
    private fun cosDeg(deg: Double) = cos(Math.toRadians(deg))
    private fun atan2Deg(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
}
