package com.casebook.domain

import kotlinx.serialization.Serializable

/** Which regenerating bar. EDIT HERE if caps or rates change. */
@Serializable
enum class Meter(val title: String, val cap: Int, val minutesPer: Long, val presets: List<Int>) {
    VITALITY("Vitality", 240, 6, listOf(160, 200, 220, 240)),
    FREE_TIME("Free Time", 300, 24, listOf(200, 260, 300));

    val msPer: Long get() = minutesPer * 60_000L
    val maxEntered: Int get() = cap * 2
}

/** The count as entered and when; the current value is worked out from the regen rate. */
@Serializable
data class MeterState(val count: Int = 0, val setAtMs: Long = 0, val notifyAt: Int = -1, val enabled: Boolean = false) {
    fun target(m: Meter) = if (notifyAt <= 0) m.cap else notifyAt.coerceAtMost(m.cap)
}

object Regen {
    fun current(m: Meter, s: MeterState, now: Long): Int {
        if (s.count >= m.cap) return s.count
        return (s.count + ((now - s.setAtMs).coerceAtLeast(0) / m.msPer).toInt()).coerceAtMost(m.cap)
    }

    fun reachesAt(m: Meter, s: MeterState, target: Int = m.cap): Long {
        val t = target.coerceIn(0, m.cap)
        return if (s.count >= t) s.setAtMs else s.setAtMs + (t - s.count) * m.msPer
    }

    fun nextInMs(m: Meter, s: MeterState, now: Long): Long? =
        if (current(m, s, now) >= m.cap) null else m.msPer - ((now - s.setAtMs).coerceAtLeast(0) % m.msPer)

    fun set(m: Meter, s: MeterState, count: Int, now: Long) = s.copy(count = count.coerceIn(0, m.maxEntered), setAtMs = now, enabled = true)

    /** Keeps progress toward the next point while below the cap, as the game does. */
    fun change(m: Meter, s: MeterState, delta: Int, now: Long): MeterState {
        val cur = current(m, s, now)
        val next = (cur + delta).coerceIn(0, m.maxEntered)
        val partial = if (cur < m.cap && next < m.cap) (now - s.setAtMs).coerceAtLeast(0) % m.msPer else 0L
        return s.copy(count = next, setAtMs = now - partial, enabled = true)
    }
}
