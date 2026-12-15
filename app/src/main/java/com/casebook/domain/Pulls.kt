package com.casebook.domain

import kotlinx.serialization.Serializable

/** One recorded draw: [size] Revelations on one pool, with the 4★ and 5★ results in it. */
@Serializable
data class Session(
    val id: Long,
    val kind: BannerKind,
    val atMs: Long,
    val size: Int,
    val hits: List<Hit> = emptyList(),
    val bannerId: String? = null,
    /** A counter correction instead of pulls: from this point the pool's counter is this value. */
    val setCounter: Int? = null,
)

/** A 4★ or 5★ at position [index] (1-based) in its session. */
@Serializable
data class Hit(val index: Int, val rarity: Int, val name: String = "", val featured: Boolean = false)

data class FiveStar(val name: String, val pity: Int, val featured: Boolean, val atMs: Long, val kind: BannerKind)

data class KindStats(
    val kind: BannerKind,
    val pulls: Int,
    /** Pulls since the last 5★ of any kind. */
    val since5: Int,
    /** Pulls since the last target (featured 5★ on limited pools, any 5★ otherwise): the pity that matters. */
    val pity: Int,
    val since4: Int,
    val fives: List<FiveStar>,
    val fours: Int,
) {
    val featuredWon: Int get() = fives.count { it.featured }
    val offBanner: Int get() = fives.count { !it.featured }
    val fiveRate: Double? get() = if (pulls == 0) null else fives.size.toDouble() / pulls
    val averagePity: Double? get() = fives.takeIf { it.isNotEmpty() }?.map { it.pity }?.average()
    val crystals: Long get() = pulls.toLong() * BannerKind.CRYSTALS_PER_PULL
    val toGuarantee: Int get() = (kind.guarantee - pity).coerceAtLeast(0)
}

object PullLog {
    /**
     * Walks the sessions in order. [startPity] is the counter each pool had before the first
     * recorded session (for pulls made before the app was installed).
     */
    fun stats(kind: BannerKind, sessions: List<Session>, startPity: Int = 0): KindStats {
        var since5 = startPity; var pity = startPity; var since4 = 0; var pulls = 0; var fours = 0
        val fives = mutableListOf<FiveStar>()
        sessions.filter { it.kind == kind }.sortedWith(compareBy({ it.atMs }, { it.id })).forEach { s ->
            s.setCounter?.let { v -> pity = v; since5 = v; since4 = 0; return@forEach }
            val byIndex = s.hits.associateBy { it.index }
            for (i in 1..s.size) {
                pulls++; since5++; pity++; since4++
                val h = byIndex[i] ?: continue
                when {
                    h.rarity >= 5 -> {
                        val featured = !kind.limited || h.featured
                        fives += FiveStar(h.name.ifBlank { if (featured && kind.limited) "Featured 5★" else "5★" },
                            if (kind.limited) pity else since5, featured, s.atMs, kind)
                        since5 = 0; since4 = 0
                        if (featured) pity = 0
                    }
                    h.rarity == 4 -> { fours++; since4 = 0 }
                }
            }
        }
        return KindStats(kind, pulls, since5, pity.coerceAtMost(kind.guarantee - 1), since4, fives.asReversed(), fours)
    }

    fun all(sessions: List<Session>, startPity: Map<BannerKind, Int>): Map<BannerKind, KindStats> =
        BannerKind.entries.associateWith { stats(it, sessions, startPity[it] ?: 0) }

    /** 5★ count by pity in buckets of [bucket] up to the guarantee. */
    fun pityBuckets(fives: List<FiveStar>, guarantee: Int, bucket: Int = 10): List<Int> {
        val n = (guarantee + bucket - 1) / bucket
        val out = IntArray(n)
        fives.forEach { out[((it.pity - 1) / bucket).coerceIn(0, n - 1)]++ }
        return out.toList()
    }
}
