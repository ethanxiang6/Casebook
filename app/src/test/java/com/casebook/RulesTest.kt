package com.casebook

import com.casebook.core.ServerRegion
import com.casebook.data.CaseJson
import com.casebook.domain.AlertPlanner
import com.casebook.domain.Alerting
import com.casebook.domain.BannerKind
import com.casebook.domain.GameData
import com.casebook.domain.Hit
import com.casebook.domain.Meter
import com.casebook.domain.MeterState
import com.casebook.domain.Odds
import com.casebook.domain.PullLog
import com.casebook.domain.Regen
import com.casebook.domain.Session
import com.casebook.domain.TaskPeriod
import com.casebook.domain.UserState
import com.casebook.widget.WidgetContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import kotlin.math.abs

class RulesTest {
    private val data: GameData by lazy { CaseJson.decodeFromString(GameData.serializer(), File("src/main/assets/casebook.json").readText()) }

    @Test fun calibratedModelMatchesThePublishedAverage() {
        for (k in BannerKind.entries) {
            val h = Odds.hazards(k)
            val avg = 1 / Odds.expectedPulls(k)
            // Where the base rate alone already beats the published average, no soft pity is added.
            assertTrue("$k: $avg vs ${k.consolidated}", abs(avg - k.consolidated) / k.consolidated < 0.06)
            assertEquals(k.baseTarget, h[0], 1e-12)
            assertEquals(1.0, h[k.guarantee - 1], 0.0)
            for (c in 1 until k.guarantee) assertTrue(h[c] >= h[c - 1])
        }
        assertTrue(abs(1 / Odds.expectedPulls(BannerKind.LIMITED_CHARACTER) - 0.014) < 1e-6)
    }

    @Test fun guaranteeAlwaysHolds() {
        val k = BannerKind.LIMITED_CHARACTER
        assertEquals(1.0, Odds.chance(k, 0, 100), 1e-9)
        assertEquals(1.0, Odds.chance(k, 90, 10), 1e-9)
        assertTrue(Odds.chance(k, 90, 9) < 1.0)
        assertEquals(10, Odds.worstCase(k, 90, 1))
        assertEquals(210, Odds.worstCase(k, 90, 3))
        assertEquals(1.0, Odds.chance(k, 0, 300, copies = 3), 1e-9)
    }

    @Test fun chanceRisesWithPullsAndCurveMatchesChance() {
        val k = BannerKind.LIMITED_CHARACTER
        val curve = Odds.curve(k, 20, 200, 2)
        for (n in listOf(0, 1, 30, 79, 80, 150, 180)) assertEquals("n=$n", Odds.chance(k, 20, n, 2), curve[n], 1e-9)
        for (n in 1..200) assertTrue(curve[n] >= curve[n - 1] - 1e-12)
        val half = Odds.pullsFor(k, 0, 1, 0.5)
        assertTrue(Odds.chance(k, 0, half) >= 0.5 && Odds.chance(k, 0, half - 1) < 0.5)
    }

    private fun s(id: Long, kind: BannerKind, size: Int, vararg hits: Hit) = Session(id, kind, id, size, hits.toList())

    @Test fun limitedCounterOnlyResetsOnFeatured() {
        val k = BannerKind.LIMITED_CHARACTER
        val log = listOf(
            s(1, k, 10, Hit(3, 4), Hit(7, 5, "Gratia", featured = false)),  // off-banner at 7
            s(2, k, 10, Hit(5, 5, "Cinderella", featured = true)),          // featured at 15
            s(3, k, 10),
        )
        val st = PullLog.stats(k, log)
        assertEquals(30, st.pulls)
        assertEquals(15, st.pity)          // 5 left in session 2 + 10
        assertEquals(15, st.since5)
        assertEquals(listOf(15, 7), st.fives.map { it.pity })
        assertEquals(1, st.featuredWon); assertEquals(1, st.offBanner)
        assertEquals(1, st.fours)
    }

    @Test fun standardCounterResetsOnAny5AndStartPityCounts() {
        val k = BannerKind.STANDARD_CHARACTER
        val st = PullLog.stats(k, listOf(s(1, k, 10, Hit(4, 5, "Rex"))), startPity = 70)
        assertEquals(74, st.fives.single().pity)
        assertEquals(6, st.pity)
        assertTrue(st.fives.single().featured)
    }

    @Test fun metersRegenAndCap() {
        val m = Meter.VITALITY
        val s = MeterState(200, 0, enabled = true)
        assertEquals(200, Regen.current(m, s, 5 * 60_000))
        assertEquals(201, Regen.current(m, s, 6 * 60_000))
        assertEquals(240, Regen.current(m, s, 1_000_000_000))
        assertEquals(40 * 6 * 60_000L, Regen.reachesAt(m, s))
        val ft = Meter.FREE_TIME
        assertEquals(24 * 60_000L, ft.msPer)
        val spent = Regen.change(m, s, -60, 9 * 60_000)        // 201 then -60, 3 min of progress kept
        assertEquals(141, Regen.current(m, spent, 9 * 60_000))
        assertEquals(142, Regen.current(m, spent, 12 * 60_000))
    }

    @Test fun dailyTicksClearAtFourServerTime() {
        val u0 = UserState(server = ServerRegion.ASIA.name)
        val t = u0.tasks.first { it.period == TaskPeriod.DAILY }
        val before = Instant.parse("2026-12-14T19:00:00Z")   // 03:00 UTC+8
        val u = u0.setDone(t, true, before)
        assertTrue(u.isDone(t, before))
        assertFalse(u.isDone(t, Instant.parse("2026-12-14T20:01:00Z")))
        assertEquals(Instant.parse("2026-12-20T20:00:00Z"), ServerRegion.ASIA.nextWeeklyReset(Instant.parse("2026-12-16T00:00:00Z")))
    }

    @Test fun bundledDataParsesAndHasALaunchLineup() {
        assertTrue(data.banners.size >= 5)
        assertTrue(data.banners.map { it.id }.distinct().size == data.banners.size)
        assertTrue(data.events.map { it.id }.distinct().size == data.events.size)
        assertTrue(data.banners.all { it.id.matches(Regex("[a-z0-9-]+")) })
        val launch = Instant.parse("2026-12-15T00:00:00Z")
        assertEquals("Cinderella", data.currentLimited(launch)?.featured)
        assertEquals("Red Rose", data.nextLimited(launch)?.featured)
        assertTrue(data.banners.all { it.startAt != null })
        assertTrue(data.events.all { it.startAt != null })
        assertEquals("1.0", data.currentVersion(launch)?.number)
    }

    @Test fun alertsForBannerEndingAndMeters() {
        val nearEnd = Instant.parse("2027-01-03T20:00:00Z")    // Jan 4 04:00 UTC+8, 8h before Cinderella ends
        val alerts = AlertPlanner.plan(data, UserState(), nearEnd)
        assertTrue(alerts.any { it.kind == Alerting.BANNER_ENDING && it.key == "end:cinderella-1-0:24" })
        val now = Instant.parse("2026-12-15T00:00:00Z").toEpochMilli()
        val u = UserState(meters = mapOf(Meter.VITALITY to MeterState(230, now - 61 * 60_000, enabled = true)))
        assertTrue(AlertPlanner.plan(data, u, Instant.ofEpochMilli(now)).any { it.kind == Alerting.VITALITY })
        val off = u.copy(alerts = mapOf(Alerting.VITALITY to false))
        assertTrue(AlertPlanner.plan(data, off, Instant.ofEpochMilli(now)).none { it.kind == Alerting.VITALITY })
    }

    @Test fun stateRoundTripsWithEnumMaps() {
        val u = UserState(
            sessions = listOf(Session(1, BannerKind.DEBUT, 1, 10, listOf(Hit(10, 5, "Rex")))),
            startPity = mapOf(BannerKind.LIMITED_CHARACTER to 12),
            meters = mapOf(Meter.FREE_TIME to MeterState(100, 5, enabled = true)),
            alerts = mapOf(Alerting.CODES to false),
        )
        val back = CaseJson.decodeFromString(UserState.serializer(), CaseJson.encodeToString(UserState.serializer(), u))
        assertEquals(u, back)
        assertEquals(UserState.DEFAULT_TASKS, CaseJson.decodeFromString(UserState.serializer(), "{}").tasks)
    }

    @Test fun widgetShowsTheLiveBanner() {
        val w = WidgetContent.build(data, UserState(), Instant.parse("2026-12-20T00:00:00Z"))
        assertTrue(w.label.startsWith("CINDERELLA"))
        assertEquals("Limited pity 0/100", w.pity)
    }

    @Test fun counterCorrectionSetsPityFromThatPoint() {
        val k = BannerKind.LIMITED_CHARACTER
        val sessions = listOf(
            Session(1, k, 1000, 10),
            Session(2, k, 2000, 0, setCounter = 42),
            Session(3, k, 3000, 10, hits = listOf(Hit(4, 4))),
        )
        val st = PullLog.stats(k, sessions)
        assertEquals(52, st.pity)
        assertEquals(20, st.pulls)
        assertEquals(6, st.since4)
        // Corrections on another pool don't leak.
        assertEquals(0, PullLog.stats(BannerKind.LIMITED_MOTIVE, sessions).pity)
    }
}
