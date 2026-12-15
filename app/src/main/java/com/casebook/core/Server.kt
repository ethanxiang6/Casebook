package com.casebook.core

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

/**
 * Silver Palace resets at 04:00 server time every day and on Monday for weekly content. Event
 * and banner times are published in UTC+8. EDIT HERE if other regions turn out to use other offsets.
 */
enum class ServerRegion(val label: String, val offset: ZoneOffset) {
    ASIA("Asia", ZoneOffset.ofHours(8)),
    AMERICA("America", ZoneOffset.ofHours(-5)),
    EUROPE("Europe", ZoneOffset.ofHours(1));

    val offsetLabel: String get() = "UTC" + offset.id.replace("Z", "+0").replace(":00", "")

    fun nextReset(now: Instant = Instant.now()): Instant {
        var r = now.atZone(offset).with(RESET)
        if (!r.toInstant().isAfter(now)) r = r.plusDays(1)
        return r.toInstant()
    }

    fun lastReset(now: Instant = Instant.now()): Instant = nextReset(now).minus(Duration.ofDays(1))

    fun nextWeeklyReset(now: Instant = Instant.now()): Instant {
        var r = now.atZone(offset).with(RESET).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (!r.toInstant().isAfter(now)) r = r.plusWeeks(1)
        return r.toInstant()
    }

    fun lastWeeklyReset(now: Instant = Instant.now()): Instant = nextWeeklyReset(now).minus(Duration.ofDays(7))

    companion object {
        val RESET: LocalTime = LocalTime.of(4, 0)
        fun fromName(n: String?) = entries.firstOrNull { it.name == n } ?: ASIA
    }
}

/** "3d 04h", "5h 12m", "12m"; "Now" when past. */
fun shortDuration(d: Duration): String {
    if (d.isNegative || d.isZero) return "Now"
    val days = d.toDays(); val h = d.toHours() % 24; val m = d.toMinutes() % 60
    return when {
        days > 0 -> "%dd %02dh".format(days, h)
        h > 0 -> "%dh %02dm".format(h, m)
        else -> "${m.coerceAtLeast(1)}m"
    }
}

/** Live-ticking form: "2d 03h 10m" or "03:10:22". */
fun countdown(d: Duration, seconds: Boolean = true): String {
    if (d.isNegative || d.isZero) return "Now"
    val days = d.toDays(); val h = d.toHours() % 24; val m = d.toMinutes() % 60; val s = d.seconds % 60
    return when {
        days > 0 -> "%dd %02dh %02dm".format(days, h, m)
        seconds -> "%02d:%02d:%02d".format(h, m, s)
        else -> "%02dh %02dm".format(h, m)
    }
}
