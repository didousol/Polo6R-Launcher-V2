package com.polo6r.launcher

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

enum class PrayerMethod(
    val id: String,
    val displayName: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutesAfterMaghrib: Double? = null
) {
    ALGERIA("ALGERIA", "Algérie (Min. Affaires Religieuses 18° / 17°)", 18.0, 17.0),
    MWL("MWL", "Muslim World League (18° / 17°)", 18.0, 17.0),
    UOIF("UOIF", "UOIF France (12° / 12°)", 12.0, 12.0),
    EGYPT("EGYPT", "Égypte (19.5° / 17.5°)", 19.5, 17.5),
    UMM_AL_QURA("UMM_AL_QURA", "Umm al-Qura Makkah (18.5° / +90 min)", 18.5, 0.0, 90.0),
    ISNA("ISNA", "ISNA Amérique du Nord (15° / 15°)", 15.0, 15.0),
    DIYANET("DIYANET", "Diyanet Turquie (18° / 17°)", 18.0, 17.0);

    companion object {
        fun fromId(id: String?): PrayerMethod =
            entries.firstOrNull { it.id == id } ?: ALGERIA
    }
}

data class PrayerEntry(
    val name: String,
    val timeText: String,
    val minutesOfDay: Int
)

data class PrayerSchedule(
    val fajr: PrayerEntry,
    val sunrise: PrayerEntry,
    val dhuhr: PrayerEntry,
    val asr: PrayerEntry,
    val maghrib: PrayerEntry,
    val isha: PrayerEntry,
    val nextPrayerName: String,
    val nextPrayerTime: String,
    val countdownLabel: String
) {
    val mainFive: List<PrayerEntry>
        get() = listOf(fajr, dhuhr, asr, maghrib, isha)
}

object PrayerTimesCalculator {

    fun calculate(
        latitude: Double,
        longitude: Double,
        timeZoneId: String,
        method: PrayerMethod,
        useHanafiAsr: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        lang: AppLanguage = AppLanguage.FR
    ): PrayerSchedule {
        val tz = TimeZone.getTimeZone(timeZoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzOffsetHours = tz.getOffset(nowMillis) / 3600000.0
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val jd = julianDate(year, month, day) - longitude / (15.0 * 24.0)

        var fajrT = 5.0 / 24.0
        var sunriseT = 6.0 / 24.0
        var dhuhrT = 12.0 / 24.0
        var asrT = 13.0 / 24.0
        var maghribT = 18.0 / 24.0
        var ishaT = 18.0 / 24.0

        val asrFactor = if (useHanafiAsr) 2.0 else 1.0

        // Two-iteration solar convergence for high accuracy
        repeat(2) {
            fajrT = sunAngleTime(jd + fajrT, latitude, method.fajrAngle, ccw = true) / 24.0
            sunriseT = sunAngleTime(jd + sunriseT, latitude, 0.833, ccw = true) / 24.0
            dhuhrT = midDay(jd + dhuhrT) / 24.0
            asrT = asrTime(jd + asrT, latitude, asrFactor) / 24.0
            maghribT = sunAngleTime(jd + maghribT, latitude, 0.833, ccw = false) / 24.0
            ishaT = sunAngleTime(jd + ishaT, latitude, method.ishaAngle, ccw = false) / 24.0
        }

        val shift = tzOffsetHours - longitude / 15.0
        val fajrH = fixHour(fajrT * 24.0 + shift)
        val sunriseH = fixHour(sunriseT * 24.0 + shift)
        val dhuhrH = fixHour(dhuhrT * 24.0 + shift + 2.0 / 60.0) // +2 min safety ihtiyat
        val asrH = fixHour(asrT * 24.0 + shift)
        val maghribH = fixHour(maghribT * 24.0 + shift + 2.0 / 60.0)
        val ishaH = if (method.ishaMinutesAfterMaghrib != null) {
            fixHour(maghribH + method.ishaMinutesAfterMaghrib / 60.0)
        } else {
            fixHour(ishaT * 24.0 + shift)
        }

        val fajr = toEntry("Fajr", fajrH)
        val sunrise = toEntry("Shuruq", sunriseH)
        val dhuhr = toEntry("Dhuhr", dhuhrH)
        val asr = toEntry("Asr", asrH)
        val maghrib = toEntry("Maghrib", maghribH)
        val isha = toEntry("Isha", ishaH)

        val ordered = listOf(fajr, dhuhr, asr, maghrib, isha)
        val next = ordered.firstOrNull { it.minutesOfDay > currentMinutes } ?: fajr
        val diffMin = if (next.minutesOfDay > currentMinutes) {
            next.minutesOfDay - currentMinutes
        } else {
            (24 * 60 - currentMinutes) + next.minutesOfDay
        }
        val h = diffMin / 60
        val m = diffMin % 60
        val countdown = AppStrings.countdownIn(lang, h, m)

        return PrayerSchedule(
            fajr = fajr,
            sunrise = sunrise,
            dhuhr = dhuhr,
            asr = asr,
            maghrib = maghrib,
            isha = isha,
            nextPrayerName = next.name,
            nextPrayerTime = next.timeText,
            countdownLabel = countdown
        )
    }

    private fun toEntry(name: String, hours: Double): PrayerEntry {
        val totalMin = ((hours * 60.0).roundToInt() % (24 * 60) + 24 * 60) % (24 * 60)
        val hh = totalMin / 60
        val mm = totalMin % 60
        return PrayerEntry(
            name = name,
            timeText = String.format(Locale.US, "%02d:%02d", hh, mm),
            minutesOfDay = totalMin
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunDeclination(jd: Double): Double {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2.0 * g))
        val e = 23.439 - 0.00000036 * d
        return darcsin(dsin(e) * dsin(l))
    }

    private fun equationOfTime(jd: Double): Double {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2.0 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0
        return q / 15.0 - fixHour(ra)
    }

    private fun midDay(jd: Double): Double {
        return fixHour(12.0 - equationOfTime(jd))
    }

    private fun sunAngleTime(jd: Double, lat: Double, angleDeg: Double, ccw: Boolean): Double {
        val decl = sunDeclination(jd)
        val noon = midDay(jd)
        val numerator = -dsin(angleDeg) - dsin(decl) * dsin(lat)
        val denominator = dcos(decl) * dcos(lat)
        val cosHa = (numerator / denominator).coerceIn(-1.0, 1.0)
        val ha = darccos(cosHa) / 15.0
        return noon + if (ccw) -ha else ha
    }

    private fun asrTime(jd: Double, lat: Double, factor: Double): Double {
        val decl = sunDeclination(jd)
        val angle = -darccot(factor + dtan(abs(lat - decl)))
        return sunAngleTime(jd, lat, angle, ccw = false)
    }

    private fun dsin(d: Double) = sin(d * PI / 180.0)
    private fun dcos(d: Double) = cos(d * PI / 180.0)
    private fun dtan(d: Double) = tan(d * PI / 180.0)
    private fun darcsin(x: Double) = asin(x.coerceIn(-1.0, 1.0)) * 180.0 / PI
    private fun darccos(x: Double) = acos(x.coerceIn(-1.0, 1.0)) * 180.0 / PI
    private fun darccot(x: Double) = atan(1.0 / x) * 180.0 / PI
    private fun darctan2(y: Double, x: Double) = atan2(y, x) * 180.0 / PI

    private fun fixAngle(a: Double): Double {
        val r = a - 360.0 * floor(a / 360.0)
        return if (r < 0) r + 360.0 else r
    }

    private fun fixHour(h: Double): Double {
        val r = h - 24.0 * floor(h / 24.0)
        return if (r < 0) r + 24.0 else r
    }
}
