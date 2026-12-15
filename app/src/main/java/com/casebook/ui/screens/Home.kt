package com.casebook.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.casebook.R
import com.casebook.core.countdown
import com.casebook.data.GameRepository
import com.casebook.domain.Banner
import com.casebook.domain.BannerKind
import com.casebook.domain.EventType
import com.casebook.domain.Meter
import com.casebook.domain.Regen
import com.casebook.domain.Routes
import com.casebook.domain.TaskPeriod
import com.casebook.domain.UserState
import com.casebook.ui.components.GildedCard
import com.casebook.ui.components.LocalContainer
import com.casebook.ui.components.Note
import com.casebook.ui.components.Ornament
import com.casebook.ui.components.Rail
import com.casebook.ui.components.SectionTitle
import com.casebook.ui.components.Tag
import com.casebook.ui.components.gameData
import com.casebook.ui.components.localShort
import com.casebook.ui.components.official
import com.casebook.ui.components.rememberNow
import com.casebook.ui.components.userState
import com.casebook.ui.theme.Caption
import com.casebook.ui.theme.Palace
import java.time.Duration
import java.time.Instant
import java.time.LocalTime

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val data by gameData()
    val user by userState()
    val u = user ?: UserState()
    val now by rememberNow()
    val update by LocalContainer.current.game.update.collectAsStateWithLifecycle()
    var hiddenUpdate by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Greeting(data.currentVersion(now)?.let { "${it.number} · ${it.name}" }) }

        (update as? GameRepository.UpdateStatus.Available)?.release?.takeIf { it.versionName != hiddenUpdate }?.let { r ->
            item { UpdateCard(r, onLater = { hiddenUpdate = r.versionName }) }
        }

        item {
            val b = data.currentLimited(now)
            val next = data.nextLimited(now)
            if (b != null) LimitedHero(b, next, u, now, go)
            else if (next != null) LimitedHero(next, null, u, now, go)
        }

        item { SectionTitle("Your counters") }
        item {
            GildedCard(Modifier.fillMaxWidth(), onClick = { go(Routes.PULLS) }) {
                listOf(BannerKind.LIMITED_MOTIVE, BannerKind.STANDARD_CHARACTER, BannerKind.STANDARD_MOTIVE).forEachIndexed { i, k ->
                    val st = u.stats(k)
                    Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(k.gameName, style = MaterialTheme.typography.titleSmall, color = Palace.Ivory, modifier = Modifier.weight(1f))
                        Text("${st.pity}", style = MaterialTheme.typography.titleLarge, color = Palace.GoldHi)
                        Text(" / ${k.guarantee}", style = MaterialTheme.typography.labelMedium, color = Palace.Mist)
                    }
                    Rail(st.pity, k.guarantee, Modifier.padding(top = 4.dp), notchEvery = 10)
                }
                Note("Tap to record pulls or see your rates.", Modifier.padding(top = 10.dp))
            }
        }

        item { SectionTitle("Today", trailing = {
            Text("Reset in " + countdown(Duration.between(now, u.region.nextReset(now)), seconds = false),
                style = MaterialTheme.typography.labelMedium, color = Palace.Silver)
        }) }
        item { TodayCard(u, now) { go(Routes.DAILIES) } }

        val ending = data.events.filter { it.isLive(now) && it.id !in u.eventsDone && it.type != EventType.PERMANENT && it.type != EventType.STORY && it.endAt != null }
            .filter { Duration.between(now, it.endAt!!.instant) <= Duration.ofDays(7) }
            .sortedBy { it.endAt!!.instant }.take(4)
        val upcoming = data.events.filter { it.isUpcoming(now) && Duration.between(now, it.startAt!!.instant) <= Duration.ofDays(10) }
            .sortedBy { it.startAt!!.instant }.take(3)
        if (ending.isNotEmpty() || upcoming.isNotEmpty()) {
            item { SectionTitle("On the calendar") }
            item {
                GildedCard(Modifier.fillMaxWidth(), onClick = { go(Routes.EVENTS) }) {
                    ending.forEach { e -> CalendarLine(e.name, "Ends in " + countdown(Duration.between(now, e.endAt!!.instant), false), Palace.Warn) }
                    upcoming.forEach { e -> CalendarLine(e.name, "Starts " + localShort(e.startAt), Palace.Silver) }
                }
            }
        }

        val codes = data.activeCodes(now).count { it.code.uppercase() !in u.redeemed }
        if (codes > 0) {
            item {
                GildedCard(Modifier.fillMaxWidth(), accent = Palace.GoldHi, onClick = { go(Routes.CODES) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("REDEEM CODES", style = Caption, color = Palace.Gold)
                            Text("$codes code${if (codes == 1) "" else "s"} to redeem", style = MaterialTheme.typography.titleLarge, color = Palace.Ivory)
                        }
                        Text("Open", style = MaterialTheme.typography.labelLarge, color = Palace.GoldHi)
                    }
                }
            }
        }

        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Ornament(Modifier.padding(horizontal = 64.dp))
                Note("Game data from ${data.updated ?: "the bundled file"}. Unofficial fan app.", Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun Greeting(version: String?) {
    val hour = LocalTime.now().hour
    val greet = when (hour) { in 5..11 -> "Good morning"; in 12..17 -> "Good afternoon"; else -> "Good evening" }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.munin_portrait), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(CircleShape).border(1.5.dp, Palace.Gold, CircleShape),
        )
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text("SILVER PALACE · CASEBOOK", style = Caption, color = Palace.Gold)
            Text("$greet, Detective", style = MaterialTheme.typography.headlineMedium, color = Palace.Ivory)
            version?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = Palace.Mist, fontStyle = FontStyle.Italic) }
        }
    }
}

@Composable
private fun LimitedHero(b: Banner, next: Banner?, u: UserState, now: Instant, go: (String) -> Unit) {
    val live = b.isLive(now)
    val st = u.stats(b.kind)
    GildedCard(Modifier.fillMaxWidth(), hero = true, onClick = { go(Routes.banner(b.id)) }, contentPadding = 20.dp) {
        Text((b.kind.gameName + if (live) " · ends in" else " · starts in").uppercase(), style = Caption, color = Palace.Gold)
        Text(b.title, style = MaterialTheme.typography.displayMedium, color = Palace.GoldHi)
        Text(b.name, style = MaterialTheme.typography.titleMedium, color = Palace.Silver, fontStyle = FontStyle.Italic)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            b.damageType?.let { Tag(it, Palace.damage(it)) }
            b.role?.let { Tag(it, Palace.Silver) }
            Tag("5★", Palace.Gold)
        }
        val target = if (live) b.endAt else b.startAt
        target?.let { t ->
            Text(countdown(Duration.between(now, t.instant), u.showSeconds), style = MaterialTheme.typography.displaySmall, color = Palace.Ivory,
                modifier = Modifier.padding(top = 10.dp))
            Text((if (live) "Ends " else "Starts ") + localShort(t) + official(t).let { if (it.isEmpty()) "" else " ($it)" },
                style = MaterialTheme.typography.bodySmall, color = Palace.Mist)
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Bottom) {
            Text("Your counter", style = MaterialTheme.typography.labelMedium, color = Palace.Silver, modifier = Modifier.weight(1f))
            Text("${st.pity}", style = MaterialTheme.typography.headlineMedium, color = Palace.GoldHi)
            Text(" / ${b.kind.guarantee}", style = MaterialTheme.typography.labelMedium, color = Palace.Mist, modifier = Modifier.padding(bottom = 4.dp))
        }
        Rail(st.pity, b.kind.guarantee, Modifier.padding(top = 4.dp), notchEvery = 10)
        Note("${st.toGuarantee} more to the guarantee. The counter carries to the next limited banner.", Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { go("pulls/record/${b.kind.name}") },
                colors = ButtonDefaults.buttonColors(containerColor = Palace.Gold, contentColor = Palace.Ink)) { Text("Record pulls") }
            OutlinedButton(onClick = { go("pulls/odds/${b.kind.name}") }) { Text("Odds", color = Palace.GoldHi) }
        }
        next?.let { n ->
            Ornament(Modifier.padding(top = 14.dp, bottom = 6.dp), color = Palace.GoldDim)
            Text("Next: ${n.title} · ${localShort(n.startAt)}", style = MaterialTheme.typography.bodySmall, color = Palace.Silver)
        }
    }
}

@Composable
private fun TodayCard(u: UserState, now: Instant, onOpen: () -> Unit) {
    val nowMs = now.toEpochMilli()
    GildedCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Row {
            Meter.entries.forEach { m ->
                val s = u.meter(m)
                Column(Modifier.weight(1f)) {
                    Text(m.title.uppercase(), style = Caption, color = Palace.Mist)
                    if (s.enabled) {
                        val cur = Regen.current(m, s, nowMs)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("$cur", style = MaterialTheme.typography.headlineMedium, color = if (cur >= m.cap) Palace.Warn else Palace.GoldHi)
                            Text("/${m.cap}", style = MaterialTheme.typography.labelSmall, color = Palace.Mist, modifier = Modifier.padding(bottom = 5.dp))
                        }
                        Text(if (cur >= m.cap) "Full now" else "Full in " + countdown(Duration.ofMillis(Regen.reachesAt(m, s) - nowMs), false),
                            style = MaterialTheme.typography.labelSmall, color = Palace.Silver)
                    } else {
                        Text("Set up", style = MaterialTheme.typography.headlineMedium, color = Palace.Fog)
                        Text("Tap to start", style = MaterialTheme.typography.labelSmall, color = Palace.Mist)
                    }
                }
            }
            Column(Modifier.weight(0.8f)) {
                val daily = u.tasks.filter { it.period == TaskPeriod.DAILY }
                val d = daily.count { u.isDone(it, now) }
                Text("DAILIES", style = Caption, color = Palace.Mist)
                Text("$d/${daily.size}", style = MaterialTheme.typography.headlineMedium,
                    color = if (daily.isNotEmpty() && d == daily.size) Palace.Good else Palace.Ivory)
                Text("ticked", style = MaterialTheme.typography.labelSmall, color = Palace.Silver)
            }
        }
    }
}

@Composable
private fun CalendarLine(name: String, right: String, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = Palace.Ivory, modifier = Modifier.weight(1f), maxLines = 1)
        Text(right, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
fun UpdateCard(r: com.casebook.domain.AppRelease, onLater: (() -> Unit)?) {
    val context = LocalContext.current
    GildedCard(Modifier.fillMaxWidth(), hero = true) {
        Text("UPDATE AVAILABLE", style = Caption, color = Palace.Gold)
        Text("Casebook ${r.versionName}", style = MaterialTheme.typography.headlineSmall, color = Palace.Ivory)
        if (r.notes.isNotBlank()) Note(r.notes, color = Palace.Silver)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(r.url))) } },
                colors = ButtonDefaults.buttonColors(containerColor = Palace.Gold, contentColor = Palace.Ink)) { Text("Download") }
            onLater?.let { TextButton(onClick = it) { Text("Later", color = Palace.Silver) } }
        }
        Note("Opens the GitHub release. Install the .apk over this one; your data stays.", Modifier.padding(top = 4.dp))
    }
}
