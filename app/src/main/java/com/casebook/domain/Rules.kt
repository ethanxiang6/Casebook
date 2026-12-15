package com.casebook.domain

import kotlinx.serialization.Serializable
import kotlin.math.pow

/**
 * The five kinds of Revelation pool. Each keeps its own pity counter, and the counter carries to
 * the next banner of the same kind. Figures are from launch-day guides (Dec 14, 2026).
 * EDIT HERE if Elementa publishes different numbers.
 */
@Serializable
enum class BannerKind(
    val title: String,
    val gameName: String,
    val shot: Shot,
    /** Pulls within which the target is guaranteed. */
    val guarantee: Int,
    /** Published average rate for the target (featured 5★ on limited pools, any 5★ otherwise). */
    val consolidated: Double,
    val baseFiveStar: Double,
    /** Limited pools: only the featured 5★ resets the counter. */
    val limited: Boolean,
    val isMotive: Boolean,
) {
    LIMITED_CHARACTER("Limited character", "Limited-Time Repertoire", Shot.JUDGEMENT, 100, 0.014, 0.008, true, false),
    LIMITED_MOTIVE("Limited Motive", "Limited-Time Monologue", Shot.DEDUCTION, 80, 0.015, 0.008, true, true),
    STANDARD_CHARACTER("Standard character", "Standard Repertoire", Shot.SIMULATION, 80, 0.018, 0.008, false, false),
    STANDARD_MOTIVE("Standard Motive", "Standard Monologue", Shot.SIMULATION, 80, 0.018, 0.008, false, true),
    DEBUT("Debut", "Debut Performance", Shot.SIMULATION, 50, 0.024, 0.008, false, false);

    val targetLabel: String get() = if (limited) "featured 5★" else "5★"

    companion object {
        const val FOUR_STAR_WITHIN = 10
        const val LIMITED_FOUR_STAR_WITHIN = 20
        const val BASE_FOUR_STAR = 0.06
        const val CRYSTALS_PER_PULL = 160
        /** Standard Repertoire: pick a free standard 5★ after this many Revelations. */
        const val CURATION_AT = 200
        /** Debut Performance closes after this many Revelations. */
        const val DEBUT_CAP = 50
    }
}

@Serializable
enum class Shot(val title: String) { JUDGEMENT("Judgement Shot"), DEDUCTION("Deduction Shot"), SIMULATION("Simulation Shot") }

/** Pull odds with a flat per-pull rate and a hard guarantee. */
object Odds {
    /**
     * Flat rate that gives the published average with this guarantee. The real game may raise
     * rates near the guarantee instead; the averages, and so the expected spend, come out the same.
     */
    fun flatRate(kind: BannerKind): Double = calibrate(kind.consolidated, kind.guarantee)

    fun calibrate(consolidated: Double, guarantee: Int): Double {
        val target = 1.0 / consolidated
        var lo = 1e-6; var hi = 1.0
        repeat(80) {
            val mid = (lo + hi) / 2
            if (expectedPulls(mid, guarantee) > target) lo = mid else hi = mid
        }
        return (lo + hi) / 2
    }

    /** Expected pulls to the target from a fresh counter. */
    fun expectedPulls(p: Double, guarantee: Int): Double = (1 - (1 - p).pow(guarantee)) / p

    /**
     * Chance of at least [copies] targets within [pulls], starting [pity] pulls into the counter.
     */
    fun chance(kind: BannerKind, pity: Int, pulls: Int, copies: Int = 1, p: Double = flatRate(kind)): Double {
        if (copies <= 0) return 1.0
        if (pulls <= 0) return 0.0
        val g = kind.guarantee
        // dist[c][k]: probability of counter c with k copies so far (k == copies is absorbing).
        var dist = Array(g) { DoubleArray(copies + 1) }
        dist[pity.coerceIn(0, g - 1)][0] = 1.0
        repeat(pulls) {
            val next = Array(g) { DoubleArray(copies + 1) }
            for (c in 0 until g) for (k in 0..copies) {
                val pr = dist[c][k]
                if (pr == 0.0) continue
                if (k == copies) { next[0][k] += pr; continue }
                val hit = if (c + 1 >= g) 1.0 else p
                next[0][k + 1] += pr * hit
                if (hit < 1.0) next[c + 1][k] += pr * (1 - hit)
            }
            dist = next
        }
        return dist.sumOf { it[copies] }.coerceIn(0.0, 1.0)
    }

    /** curve[n] = chance of at least [copies] within n pulls, for n in 0..[maxPulls]. One pass. */
    fun curve(kind: BannerKind, pity: Int, maxPulls: Int, copies: Int = 1, p: Double = flatRate(kind)): DoubleArray {
        val out = DoubleArray(maxPulls + 1)
        if (copies <= 0) { out.fill(1.0); return out }
        val g = kind.guarantee
        var dist = Array(g) { DoubleArray(copies + 1) }
        dist[pity.coerceIn(0, g - 1)][0] = 1.0
        for (n in 1..maxPulls) {
            val next = Array(g) { DoubleArray(copies + 1) }
            for (c in 0 until g) for (k in 0..copies) {
                val pr = dist[c][k]
                if (pr == 0.0) continue
                if (k == copies) { next[0][k] += pr; continue }
                val hit = if (c + 1 >= g) 1.0 else p
                next[0][k + 1] += pr * hit
                if (hit < 1.0) next[c + 1][k] += pr * (1 - hit)
            }
            dist = next
            out[n] = dist.sumOf { it[copies] }.coerceIn(0.0, 1.0)
        }
        return out
    }

    /** Fewest pulls for at least [prob] chance of [copies]; the guaranteed count for prob 1. */
    fun pullsFor(kind: BannerKind, pity: Int, copies: Int, prob: Double): Int {
        val worst = worstCase(kind, pity, copies)
        if (prob >= 1.0) return worst
        val c = curve(kind, pity, worst, copies)
        return c.indexOfFirst { it >= prob }.let { if (it < 0) worst else it }
    }

    fun worstCase(kind: BannerKind, pity: Int, copies: Int): Int =
        if (copies <= 0) 0 else (kind.guarantee - pity.coerceIn(0, kind.guarantee - 1)) + (copies - 1) * kind.guarantee
}
