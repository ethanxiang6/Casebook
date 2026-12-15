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
    /** Published average rate for any 5★, featured or not. */
    val anyFive: Double,
    val baseFiveStar: Double,
    /** Share of 5★ results that are the featured one (1 on permanent pools). */
    val featuredShare: Double,
    /** Limited pools: only the featured 5★ resets the counter. */
    val limited: Boolean,
    val isMotive: Boolean,
) {
    LIMITED_CHARACTER("Limited character", "Limited-Time Repertoire", Shot.JUDGEMENT, 100, 0.014, 0.0163, 0.008, 0.5, true, false),
    LIMITED_MOTIVE("Limited Motive", "Limited-Time Monologue", Shot.DEDUCTION, 80, 0.015, 0.0175, 0.008, 0.75, true, true),
    STANDARD_CHARACTER("Standard character", "Standard Repertoire", Shot.SIMULATION, 80, 0.018, 0.018, 0.008, 1.0, false, false),
    STANDARD_MOTIVE("Standard Motive", "Standard Monologue", Shot.SIMULATION, 80, 0.018, 0.018, 0.008, 1.0, false, true),
    DEBUT("Debut", "Debut Performance", Shot.SIMULATION, 50, 0.024, 0.024, 0.008, 1.0, false, false);

    val targetLabel: String get() = if (limited) "featured 5★" else "5★"
    val baseTarget: Double get() = baseFiveStar * featuredShare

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

/**
 * Pull odds. Each pull hits the target at the base rate until the soft-pity point (70% of the way
 * to the guarantee), then the rate climbs by a fixed step each pull, and the guarantee always
 * hits. The step is set so the long-run average equals the published rate. Elementa hasn't
 * published its soft-pity curve, so the middle of the curve is an estimate; the averages and the
 * guarantee are not.
 */
object Odds {
    private val cache = HashMap<BannerKind, DoubleArray>()

    fun softStart(k: BannerKind): Int = (k.guarantee * 0.7).toInt()

    /** hazards(k)[c]: chance the next pull hits when the counter is at c. */
    @Synchronized
    fun hazards(k: BannerKind): DoubleArray = cache.getOrPut(k) { calibrate(k.baseTarget, k.consolidated, k.guarantee, softStart(k)) }

    fun build(base: Double, step: Double, guarantee: Int, soft: Int) = DoubleArray(guarantee) { c ->
        if (c + 1 >= guarantee) 1.0 else (base + if (c >= soft) step * (c - soft + 1) else 0.0).coerceAtMost(1.0)
    }

    /** Expected pulls to the target from a fresh counter. */
    fun expectedPulls(h: DoubleArray): Double {
        var survive = 1.0; var e = 0.0
        for (c in h.indices) { e += survive; survive *= (1 - h[c]) }
        return e
    }

    fun expectedPulls(k: BannerKind) = expectedPulls(hazards(k))

    fun calibrate(base: Double, consolidated: Double, guarantee: Int, soft: Int): DoubleArray {
        val target = 1.0 / consolidated
        if (expectedPulls(build(base, 0.0, guarantee, soft)) <= target) return build(base, 0.0, guarantee, soft)
        var lo = 0.0; var hi = 0.5
        repeat(80) {
            val mid = (lo + hi) / 2
            if (expectedPulls(build(base, mid, guarantee, soft)) > target) lo = mid else hi = mid
        }
        return build(base, (lo + hi) / 2, guarantee, soft)
    }

    /** curve[n] = chance of at least [copies] within n pulls, for n in 0..[maxPulls]. One pass. */
    fun curve(kind: BannerKind, pity: Int, maxPulls: Int, copies: Int = 1): DoubleArray {
        val h = hazards(kind)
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
                val hit = h[c]
                next[0][k + 1] += pr * hit
                if (hit < 1.0) next[c + 1][k] += pr * (1 - hit)
            }
            dist = next
            out[n] = dist.sumOf { it[copies] }.coerceIn(0.0, 1.0)
        }
        return out
    }

    /** Chance of at least [copies] targets within [pulls], starting [pity] pulls into the counter. */
    fun chance(kind: BannerKind, pity: Int, pulls: Int, copies: Int = 1): Double =
        if (copies <= 0) 1.0 else if (pulls <= 0) 0.0 else curve(kind, pity, pulls, copies)[pulls]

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
