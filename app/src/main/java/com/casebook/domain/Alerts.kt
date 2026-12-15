package com.casebook.domain

import com.casebook.core.shortDuration
import java.time.Duration
import java.time.Instant

data class Alert(val kind: Alerting, val key: String, val title: String, val text: String, val route: String)

/** Works out which alerts are due. Pure; the sent-keys map keeps each one from repeating. */
object AlertPlanner {
    private val STALE = Duration.ofHours(6)

    fun plan(data: GameData, u: UserState, now: Instant): List<Alert> = buildList {
        val nowMs = now.toEpochMilli()

        for (m in Meter.entries) {
            val s = u.meter(m)
            val kind = if (m == Meter.VITALITY) Alerting.VITALITY else Alerting.FREE_TIME
            val target = s.target(m)
            if (!s.enabled || s.count >= target) continue
            val at = Regen.reachesAt(m, s, target)
            if (at <= nowMs && nowMs - at <= STALE.toMillis()) {
                val full = target >= m.cap
                add(Alert(kind, "${m.name}:$at", if (full) "${m.title} is full" else "${m.title} at $target",
                    "${Regen.current(m, s, nowMs)} of ${m.cap}." + if (full) " Spend some so it doesn't go to waste." else "", Routes.DAILIES))
            }
        }

        for (b in data.banners.filter { it.kind.limited }) {
            val start = b.startAt?.instant
            if (start != null && !start.isAfter(now) && Duration.between(start, now) <= STALE) {
                add(Alert(Alerting.BANNER_STARTING, "start:${b.id}", "${b.title} is live",
                    "${b.name} · ${b.kind.gameName}. Your counter carries over.", Routes.banner(b.id)))
            }
            val end = b.endAt?.instant ?: continue
            if (!b.isLive(now)) continue
            val left = Duration.between(now, end)
            val lead = listOf(Duration.ofHours(3), Duration.ofHours(24)).firstOrNull { left <= it } ?: continue
            add(Alert(Alerting.BANNER_ENDING, "end:${b.id}:${lead.toHours()}",
                if (lead.toHours() <= 3) "Last chance: ${b.title}" else "${b.title} ends in ${shortDuration(left)}",
                "${b.name} closes soon.", Routes.banner(b.id)))
        }

        for (e in data.events) {
            if (e.id in u.eventsDone || !e.isLive(now)) continue
            if (e.type == EventType.PERMANENT || e.type == EventType.STORY) continue
            val end = e.endAt?.instant ?: continue
            val left = Duration.between(now, end)
            if (left <= Duration.ofHours(24)) {
                add(Alert(Alerting.EVENT_ENDING, "event:${e.id}", "${e.name} ends in ${shortDuration(left)}",
                    e.rewards.ifBlank { "Tick it off in Events once you're done." }, Routes.EVENTS))
            }
        }

        val next = u.region.nextReset(now)
        val open = u.tasks.filter { it.period == TaskPeriod.DAILY && !u.isDone(it, now) }
        if (open.isNotEmpty() && Duration.between(now, next) <= Duration.ofHours(2)) {
            add(Alert(Alerting.DAILY_NUDGE, "daily:${next.toEpochMilli()}", "Daily reset in ${shortDuration(Duration.between(now, next))}",
                "Still open: " + open.joinToString(", ") { it.title } + ".", Routes.DAILIES))
        }
    }.filter { u.alertOn(it.kind) && it.key !in u.sent }
}

object Routes {
    const val HOME = "home"
    const val BANNERS = "banners"
    const val BANNER = "banner/{id}"
    const val PULLS = "pulls"
    const val CALC = "pulls/calc"
    const val EVENTS = "events"
    const val MORE = "more"
    const val DAILIES = "more/dailies"
    const val CODES = "more/codes"
    const val SETTINGS = "more/settings"
    /** Banner ids are slugs (letters, digits, dashes), so they need no escaping. */
    fun banner(id: String) = "banner/$id"
}
