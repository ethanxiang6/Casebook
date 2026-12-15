package com.casebook.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A point in time plus whether it is only known to the day. Date-only JSON values ("2026-09-29")
 * become approximate moments at 00:00 UTC; the UI shows them without a clock time and with "≈"
 * on countdowns, so we never display a precision the source didn't give.
 */
data class Moment(val instant: Instant, val approximate: Boolean) : Comparable<Moment> {
    override fun compareTo(other: Moment) = instant.compareTo(other.instant)
    val epochMs: Long get() = instant.toEpochMilli()

    /** Calendar day in [zone]; date-only values keep their stated day (they're anchored at UTC). */
    fun localDate(zone: ZoneId): LocalDate = instant.atZone(if (approximate) ZoneOffset.UTC else zone).toLocalDate()

    companion object {
        fun of(epochMs: Long?, approximate: Boolean): Moment? =
            epochMs?.let { Moment(Instant.ofEpochMilli(it), approximate) }

        /** Accepts ISO instant, offset date-time, local date-time (as UTC), or plain date. */
        fun parse(raw: String?): Moment? {
            val s = raw?.trim().orEmpty()
            if (s.isEmpty()) return null
            runCatching { return Moment(Instant.parse(s), false) }
            runCatching { return Moment(OffsetDateTime.parse(s).toInstant(), false) }
            runCatching { return Moment(LocalDateTime.parse(s).toInstant(ZoneOffset.UTC), false) }
            runCatching { return Moment(LocalDate.parse(s).atStartOfDay(ZoneOffset.UTC).toInstant(), true) }
            return null
        }
    }
}

object TimeFormat {
    private val date = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val dateYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    fun date(m: Moment, zone: ZoneId, withYear: Boolean = false): String {
        // Date-only values are anchored at UTC midnight; format them in UTC so the day doesn't shift.
        val z = if (m.approximate) ZoneOffset.UTC else zone
        return (if (withYear) dateYear else date).format(m.instant.atZone(z))
    }

    fun dateTime(m: Moment, zone: ZoneId): String =
        if (m.approximate) date(m, zone) else "${date.format(m.instant.atZone(zone))}, ${time.format(m.instant.atZone(zone))}"

    fun clock(i: Instant, zone: ZoneId): String = time.format(i.atZone(zone))
}
