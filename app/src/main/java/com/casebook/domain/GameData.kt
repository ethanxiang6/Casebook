package com.casebook.domain

import com.casebook.core.Moment
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant

@Serializable
enum class Status { CONFIRMED, LEAKED, PREDICTED }

@Serializable
data class Version(
    val number: String,
    val name: String = "",
    val start: String? = null,
    val end: String? = null,
    val status: Status = Status.CONFIRMED,
    val note: String? = null,
) {
    val startAt: Moment? get() = Moment.parse(start)
    val endAt: Moment? get() = Moment.parse(end)
}

@Serializable
data class Banner(
    val id: String,
    /** The banner's in-game title, e.g. "The Ant's Revenge". */
    val name: String,
    val kind: BannerKind,
    /** Featured 5★ (limited pools); empty for permanent pools. */
    val featured: String = "",
    val damageType: String? = null,
    val role: String? = null,
    val rateUp4: List<String> = emptyList(),
    val start: String? = null,
    val end: String? = null,
    val version: String? = null,
    val phase: Int? = null,
    val status: Status = Status.CONFIRMED,
    val note: String? = null,
) {
    val startAt: Moment? get() = Moment.parse(start)
    val endAt: Moment? get() = Moment.parse(end)
    val permanent: Boolean get() = end == null && !kind.limited
    fun isLive(now: Instant) = startAt?.instant?.isAfter(now) != true && endAt?.instant?.isAfter(now) != false
    fun isUpcoming(now: Instant) = startAt?.instant?.isAfter(now) == true
    val title: String get() = featured.ifBlank { name }
}

@Serializable
enum class EventType(val label: String) {
    LIMITED("Event"), LOGIN("Login"), BATTLE_PASS("Pass"), ENDGAME("Endgame"), STORY("Story"),
    PERMANENT("Permanent"), WEB("Web event"), CODE("Code"), SHOP("Shop")
}

@Serializable
data class GameEvent(
    val id: String,
    val name: String,
    val type: EventType = EventType.LIMITED,
    val start: String? = null,
    val end: String? = null,
    val rewards: String = "",
    val note: String? = null,
    val version: String? = null,
    val status: Status = Status.CONFIRMED,
) {
    val startAt: Moment? get() = Moment.parse(start)
    val endAt: Moment? get() = Moment.parse(end)
    fun isLive(now: Instant) = startAt?.instant?.isAfter(now) != true && endAt?.instant?.isAfter(now) != false
    fun isUpcoming(now: Instant) = startAt?.instant?.isAfter(now) == true
    fun isOver(now: Instant) = endAt?.instant?.isAfter(now) == false
}

@Serializable
data class RedeemCode(
    val code: String,
    val rewards: String = "",
    val added: String? = null,
    val expires: String? = null,
    val expired: Boolean = false,
    val note: String? = null,
) {
    val expiresAt: Moment? get() = Moment.parse(expires)
    fun endInstant(): Instant? = expiresAt?.let { if (it.approximate) it.instant.plus(Duration.ofDays(1)) else it.instant }
    fun isActive(now: Instant) = !expired && (endInstant()?.isAfter(now) ?: true)
}

/** Everything the app shows about the game, from casebook.json. */
@Serializable
data class GameData(
    val updated: String? = null,
    val versions: List<Version> = emptyList(),
    val banners: List<Banner> = emptyList(),
    val events: List<GameEvent> = emptyList(),
    val codes: List<RedeemCode> = emptyList(),
) {
    fun liveBanners(now: Instant) = banners.filter { it.isLive(now) }
        .sortedWith(compareBy({ !it.kind.limited }, { it.kind.ordinal }, { it.endAt?.instant ?: Instant.MAX }))
    fun upcomingBanners(now: Instant) = banners.filter { it.isUpcoming(now) }.sortedBy { it.startAt?.instant ?: Instant.MAX }
    fun currentLimited(now: Instant, kind: BannerKind = BannerKind.LIMITED_CHARACTER) =
        banners.filter { it.kind == kind && it.isLive(now) }.minByOrNull { it.endAt?.instant ?: Instant.MAX }
    fun nextLimited(now: Instant, kind: BannerKind = BannerKind.LIMITED_CHARACTER) =
        banners.filter { it.kind == kind && it.isUpcoming(now) }.minByOrNull { it.startAt?.instant ?: Instant.MAX }
    fun currentVersion(now: Instant) = versions.filter { it.startAt?.instant?.isAfter(now) == false }.maxByOrNull { it.startAt!!.instant }
    fun nextVersion(now: Instant) = versions.filter { it.startAt?.instant?.isAfter(now) == true }.minByOrNull { it.startAt!!.instant }
    fun activeCodes(now: Instant) = codes.filter { it.isActive(now) }
    fun newCodesIn(fresh: GameData, now: Instant): List<RedeemCode> {
        val known = codes.map { it.code.uppercase() }.toSet()
        return fresh.activeCodes(now).filter { it.code.uppercase() !in known }
    }
}
