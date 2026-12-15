package com.casebook.domain

import com.casebook.core.ServerRegion
import kotlinx.serialization.Serializable
import java.time.Instant

enum class TaskPeriod { DAILY, WEEKLY }

@Serializable
data class Task(val id: String, val title: String, val period: TaskPeriod = TaskPeriod.DAILY, val note: String = "")

/** Currency on hand, for the calculator. */
@Serializable
data class Wallet(
    val crystals: Int = 0,
    val judgement: Int = 0,
    val deduction: Int = 0,
    val simulation: Int = 0,
    /** The player's own estimate of Reactor Crystals earned per day. */
    val crystalsPerDay: Int = 70,
) {
    fun shots(s: Shot) = when (s) { Shot.JUDGEMENT -> judgement; Shot.DEDUCTION -> deduction; Shot.SIMULATION -> simulation }
    fun pullsFor(kind: BannerKind) = crystals / BannerKind.CRYSTALS_PER_PULL + shots(kind.shot)
}

@Serializable
enum class Alerting(val title: String, val body: String) {
    VITALITY("Vitality", "When Vitality reaches the level you picked"),
    FREE_TIME("Free Time", "When Free Time reaches the level you picked"),
    BANNER_ENDING("Banners ending", "24 hours and 3 hours before a limited banner ends"),
    BANNER_STARTING("New banners", "When a new limited banner goes live"),
    EVENT_ENDING("Events ending", "24 hours before an event you haven't ticked ends"),
    DAILY_NUDGE("Daily reminder", "2 hours before daily reset if daily tasks are unticked"),
    CODES("New codes", "When a new redeem code is added"),
    UPDATE("App updates", "When a new version of Casebook is out"),
}

@Serializable
data class UserState(
    val sessions: List<Session> = emptyList(),
    /** Counter each pool had before the first recorded session. */
    val startPity: Map<BannerKind, Int> = emptyMap(),
    val meters: Map<Meter, MeterState> = emptyMap(),
    val tasks: List<Task> = DEFAULT_TASKS,
    /** Task id -> start of the reset period it was ticked in. */
    val done: Map<String, Long> = emptyMap(),
    val eventsDone: Set<String> = emptySet(),
    val redeemed: Set<String> = emptySet(),
    val wallet: Wallet = Wallet(),
    val server: String = ServerRegion.ASIA.name,
    val alerts: Map<Alerting, Boolean> = emptyMap(),
    /** Alert keys already posted, with when, so nothing repeats. Pruned to 60 days. */
    val sent: Map<String, Long> = emptyMap(),
    val showSeconds: Boolean = true,
) {
    val region: ServerRegion get() = ServerRegion.fromName(server)
    fun meter(m: Meter) = meters[m] ?: MeterState()
    fun alertOn(a: Alerting) = alerts[a] != false

    fun periodStart(p: TaskPeriod, now: Instant): Long =
        (if (p == TaskPeriod.DAILY) region.lastReset(now) else region.lastWeeklyReset(now)).toEpochMilli()

    fun isDone(t: Task, now: Instant) = done[t.id] == periodStart(t.period, now)

    fun setDone(t: Task, on: Boolean, now: Instant) =
        copy(done = if (on) done + (t.id to periodStart(t.period, now)) else done - t.id)

    companion object {
        val DEFAULT_TASKS = listOf(
            Task("d-warrant", "Truthfinder's Warrant dailies", TaskPeriod.DAILY, "Reactor Crystals and pass XP"),
            Task("d-vitality", "Spend Vitality", TaskPeriod.DAILY, "Don't let it cap"),
            Task("d-freetime", "Spend Free Time", TaskPeriod.DAILY, "City activities pay Ounces"),
            Task("d-login", "Event check-ins", TaskPeriod.DAILY, "Opening Sign In, Fortnight of Deduction"),
            Task("w-warrant", "Warrant weeklies", TaskPeriod.WEEKLY),
            Task("w-brainstorm", "Brainstorm", TaskPeriod.WEEKLY, "Endgame rotation"),
            Task("w-shop", "Weekly shop", TaskPeriod.WEEKLY),
        )
    }
}
