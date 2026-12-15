package com.casebook.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.casebook.core.countdown
import com.casebook.domain.Banner
import com.casebook.domain.BannerKind
import com.casebook.domain.Odds
import com.casebook.domain.Routes
import com.casebook.domain.Status
import com.casebook.domain.UserState
import com.casebook.ui.components.EmptyNote
import com.casebook.ui.components.GildedCard
import com.casebook.ui.components.Note
import com.casebook.ui.components.Rail
import com.casebook.ui.components.ScreenHeader
import com.casebook.ui.components.SectionTitle
import com.casebook.ui.components.Tag
import com.casebook.ui.components.gameData
import com.casebook.ui.components.local
import com.casebook.ui.components.official
import com.casebook.ui.components.range
import com.casebook.ui.components.rememberNow
import com.casebook.ui.components.userState
import com.casebook.ui.theme.Caption
import com.casebook.ui.theme.Palace
import java.time.Duration
import java.time.Instant

@Composable
fun BannersScreen(go: (String) -> Unit) {
    val data by gameData()
    val u = userState().value ?: UserState()
    val now by rememberNow()
    val live = data.liveBanners(now)
    val upcoming = data.upcomingBanners(now)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenHeader("Revelations", "Banners") }
        item { SectionTitle("Live now") }
        if (live.isEmpty()) item { EmptyNote("Nothing live", "Pull to refresh on Home, or check back after the next update.") }
        items(live.filter { it.kind.limited }, key = { it.id }) { BannerCard(it, u, now) { go(Routes.banner(it.id)) } }
        val permanent = live.filterNot { it.kind.limited }
        if (permanent.isNotEmpty()) {
            item { SectionTitle("Permanent pools") }
            items(permanent, key = { it.id }) { BannerCard(it, u, now, compact = true) { go(Routes.banner(it.id)) } }
        }
        if (upcoming.isNotEmpty()) {
            item { SectionTitle("Coming up") }
            items(upcoming, key = { it.id }) { BannerCard(it, u, now) { go(Routes.banner(it.id)) } }
        }
        item { Note("Times are in your time zone. Elementa announces them in UTC+8.") }
    }
}

@Composable
fun BannerCard(b: Banner, u: UserState, now: Instant, compact: Boolean = false, onClick: () -> Unit) {
    val live = b.isLive(now)
    val st = u.stats(b.kind)
    GildedCard(Modifier.fillMaxWidth(), accent = Palace.damage(b.damageType), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.kind.gameName.uppercase(), style = Caption, color = Palace.Gold, modifier = Modifier.weight(1f))
            if (b.status != Status.CONFIRMED) Tag(b.status.name.lowercase().replaceFirstChar { it.uppercase() }, Palace.Warn)
        }
        Text(b.title, style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
            color = if (b.kind.limited) Palace.GoldHi else Palace.Ivory)
        if (b.featured.isNotBlank()) Text(b.name, style = MaterialTheme.typography.bodyMedium, color = Palace.Silver, fontStyle = FontStyle.Italic)
        if (!compact) {
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                b.damageType?.let { Tag(it, Palace.damage(it)) }
                b.role?.let { Tag(it) }
                b.version?.let { v -> Tag("v$v" + (b.phase?.let { " · phase $it" } ?: "")) }
            }
        }
        val end = b.endAt
        val start = b.startAt
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    !live && start != null -> "Starts in " + countdown(Duration.between(now, start.instant), false)
                    end != null -> "Ends in " + countdown(Duration.between(now, end.instant), false)
                    else -> "Always available"
                },
                style = MaterialTheme.typography.titleSmall, color = if (live) Palace.Ivory else Palace.Silver, modifier = Modifier.weight(1f),
            )
            Text("${st.pity}/${b.kind.guarantee}", style = MaterialTheme.typography.titleMedium, color = Palace.GoldHi)
        }
        if (!compact) Note(range(start, end))
    }
}

@Composable
fun BannerDetailScreen(id: String, go: (String) -> Unit, back: () -> Unit) {
    val data by gameData()
    val u = userState().value ?: UserState()
    val now by rememberNow()
    val b = data.banners.firstOrNull { it.id == id }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenHeader(b?.title ?: "Banner", b?.kind?.gameName, onBack = back) }
        if (b == null) {
            item { EmptyNote("Banner not found", "It may have been removed from the data file.") }
            return@LazyColumn
        }
        val k = b.kind
        item {
            GildedCard(Modifier.fillMaxWidth(), hero = true, contentPadding = 20.dp) {
                Text(b.name.uppercase(), style = Caption, color = Palace.Gold)
                Text(b.title, style = MaterialTheme.typography.displayMedium, color = Palace.GoldHi)
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.damageType?.let { Tag(it, Palace.damage(it)) }
                    b.role?.let { Tag(it) }
                    if (k.isMotive) Tag("Motive") else Tag("Character")
                }
                val live = b.isLive(now)
                (if (live) b.endAt else b.startAt)?.let { t ->
                    Text((if (live) "Ends in " else "Starts in ") + countdown(Duration.between(now, t.instant), u.showSeconds),
                        style = MaterialTheme.typography.headlineSmall, color = Palace.Ivory, modifier = Modifier.padding(top = 10.dp))
                }
                Column(Modifier.padding(top = 8.dp)) {
                    TimeRow("Starts", local(b.startAt), official(b.startAt))
                    TimeRow("Ends", if (b.endAt == null && !k.limited) "Permanent" else local(b.endAt), official(b.endAt))
                }
                b.note?.let { Note(it, Modifier.padding(top = 8.dp)) }
            }
        }

        item { SectionTitle("Your counter") }
        item {
            val st = u.stats(k)
            GildedCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${st.pity}", style = MaterialTheme.typography.displaySmall, color = Palace.GoldHi)
                    Text(" of ${k.guarantee}", style = MaterialTheme.typography.titleMedium, color = Palace.Mist, modifier = Modifier.padding(bottom = 6.dp))
                }
                Rail(st.pity, k.guarantee, notchEvery = 10)
                val p = Odds.chance(k, st.pity, 10)
                Note("${st.toGuarantee} pulls to the guaranteed ${k.targetLabel}. Chance in your next 10: ${pct(p)}.", Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { go("pulls/record/${k.name}") }, colors = ButtonDefaults.buttonColors(containerColor = Palace.Gold, contentColor = Palace.Ink)) {
                        Text("Record pulls")
                    }
                    OutlinedButton(onClick = { go("pulls/odds/${k.name}") }) { Text("Odds and cost", color = Palace.GoldHi) }
                }
            }
        }

        item { SectionTitle("Rates and rules") }
        item {
            GildedCard(Modifier.fillMaxWidth()) {
                RuleRow("Costs", "${k.shot.title}, or ${BannerKind.CRYSTALS_PER_PULL} Reactor Crystals")
                RuleRow("Base 5★ rate", pct(k.baseFiveStar, 1))
                if (k.limited) RuleRow("Featured share", "${(k.featuredShare * 100).toInt()}% of 5★ results; ${pct(k.baseTarget, 1)} base")
                RuleRow("Average ${k.targetLabel} rate", pct(k.consolidated, 2) + " including the guarantee")
                if (k.limited) RuleRow("Average 5★ rate", pct(k.anyFive, 2) + ", featured or not")
                RuleRow("Guarantee", "${k.targetLabel.replaceFirstChar { it.uppercase() }} within ${k.guarantee}")
                RuleRow("4★ or better", "Within ${BannerKind.FOUR_STAR_WITHIN}")
                if (k.limited) RuleRow("Rate-up 4★", "Within ${BannerKind.LIMITED_FOUR_STAR_WITHIN}; half of 4★s are rate-up")
                Note(carry(k), Modifier.padding(top = 8.dp))
            }
        }
        if (b.rateUp4.isNotEmpty()) {
            item { SectionTitle("Rate-up 4★") }
            item { GildedCard(Modifier.fillMaxWidth()) { b.rateUp4.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = Palace.Four) } } }
        }
        item { Note("Rates come from launch-day guides and the game's details page; check the in-game Details if they change.") }
    }
}

fun carry(k: BannerKind): String = when (k) {
    BannerKind.LIMITED_CHARACTER -> "The counter carries across every limited character banner (Cinderella, then Red Rose, then Bunsen). Only the featured 5★ resets it; a standard 5★ from this banner doesn't."
    BannerKind.LIMITED_MOTIVE -> "The counter carries to the next limited Monologue. Only the featured Motive resets it."
    BannerKind.STANDARD_CHARACTER -> "The counter carries to future Standard Repertoire pulls. At ${BannerKind.CURATION_AT} Revelations you choose one standard 5★ for free (Opening Act Curation, once per account)."
    BannerKind.STANDARD_MOTIVE -> "The counter carries to future Standard Monologue pulls."
    BannerKind.DEBUT -> "Beginner banner: 10-pulls only, Simulation Shots cost 20% less, and it closes after ${BannerKind.DEBUT_CAP} Revelations."
}

@Composable
private fun TimeRow(label: String, value: String, official: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Palace.Mist, modifier = Modifier.padding(end = 12.dp).weight(0.25f))
        Column(Modifier.weight(0.75f)) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = Palace.Ivory)
            if (official.isNotEmpty()) Text(official, style = MaterialTheme.typography.labelSmall, color = Palace.Mist)
        }
    }
}

@Composable
private fun RuleRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palace.Mist, modifier = Modifier.weight(0.42f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palace.Ivory, modifier = Modifier.weight(0.58f))
    }
}
