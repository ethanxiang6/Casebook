package com.casebook.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.casebook.domain.BannerKind
import com.casebook.domain.Hit
import com.casebook.domain.KindStats
import com.casebook.domain.PullLog
import com.casebook.domain.Session
import com.casebook.domain.UserState
import com.casebook.ui.components.EmptyNote
import com.casebook.ui.components.GildedCard
import com.casebook.ui.components.LocalContainer
import com.casebook.ui.components.Note
import com.casebook.ui.components.NumberField
import com.casebook.ui.components.Pill
import com.casebook.ui.components.PillRow
import com.casebook.ui.components.Rail
import com.casebook.ui.components.ScreenHeader
import com.casebook.ui.components.Seal
import com.casebook.ui.components.SectionTitle
import com.casebook.ui.components.Stat
import com.casebook.ui.components.fieldColors
import com.casebook.ui.components.gameData
import com.casebook.ui.components.userState
import com.casebook.ui.theme.Caption
import com.casebook.ui.theme.Palace
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class PullsTab(val label: String) { PITY("Counters"), HISTORY("History"), ODDS("Odds") }

@Composable
fun PullsScreen(initial: PullsTab, recordKind: BannerKind?, oddsKind: BannerKind? = null) {
    val c = LocalContainer.current
    val scope = rememberCoroutineScope()
    val u = userState().value ?: UserState()
    var tab by rememberSaveable { mutableStateOf(initial) }
    var recording by rememberSaveable { mutableStateOf(recordKind) }
    var editingStart by remember { mutableStateOf<BannerKind?>(null) }
    var editingSession by remember { mutableStateOf<Session?>(null) }
    var resetting by remember { mutableStateOf<BannerKind?>(null) }
    var clearingAll by remember { mutableStateOf(false) }
    fun update(f: (UserState) -> UserState) { scope.launch { c.user.update(f) } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            ScreenHeader("Your Revelations", "Pull tracker", trailing = {
                Button(onClick = { recording = BannerKind.LIMITED_CHARACTER },
                    colors = ButtonDefaults.buttonColors(containerColor = Palace.Gold, contentColor = Palace.Ink)) { Text("Record") }
            })
        }
        item { PillRow { PullsTab.entries.forEach { t -> Pill(t.label, tab == t) { tab = t } } } }
        when (tab) {
            PullsTab.PITY -> {
                items(BannerKind.entries, key = { "k-" + it.name }) { k ->
                    CounterCard(u.stats(k), onRecord = { recording = k }, onEdit = { editingStart = k }, onReset = { resetting = k })
                }
                item { SectionTitle("Insights") }
                item { InsightsCard(u) }
            }
            PullsTab.HISTORY -> {
                val list = u.sessions.sortedByDescending { it.atMs }
                if (list.isEmpty()) item { EmptyNote("No pulls recorded", "Tap Record after a Revelation and mark where your 4★ and 5★ landed.") }
                else item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Note("Tap Edit on a record to fix it.", Modifier.weight(1f))
                        TextButton(onClick = { clearingAll = true }) { Text("Clear all", color = Palace.Warn) }
                    }
                }
                items(list, key = { "s-" + it.id }) { s ->
                    SessionRow(s, onEdit = { editingSession = s }, onDelete = { update { st -> st.copy(sessions = st.sessions.filterNot { it.id == s.id }) } })
                }
            }
            PullsTab.ODDS -> item { Calculator(u, oddsKind ?: BannerKind.LIMITED_CHARACTER) { w -> update { it.copy(wallet = w) } } }
        }
    }

    recording?.let { k ->
        RecordSheet(k, onDismiss = { recording = null }, onSave = { s -> update { it.copy(sessions = it.sessions + s) }; recording = null; tab = PullsTab.PITY })
    }
    editingSession?.let { old ->
        RecordSheet(old.kind, existing = old, onDismiss = { editingSession = null }, onSave = { s ->
            update { st -> st.copy(sessions = st.sessions.map { if (it.id == old.id) s else it }) }; editingSession = null
        })
    }
    resetting?.let { k ->
        AlertDialog(
            onDismissRequest = { resetting = null }, containerColor = Palace.Night,
            title = { Text("Reset ${k.gameName}?") },
            text = { Text("Deletes every pull recorded on this pool and sets its counter back to 0. Other pools aren't touched.") },
            confirmButton = { TextButton(onClick = {
                update { st -> st.copy(sessions = st.sessions.filterNot { it.kind == k }, startPity = st.startPity - k) }; resetting = null
            }) { Text("Reset", color = Palace.Warn) } },
            dismissButton = { TextButton(onClick = { resetting = null }) { Text("Cancel") } },
        )
    }
    if (clearingAll) AlertDialog(
        onDismissRequest = { clearingAll = false }, containerColor = Palace.Night,
        title = { Text("Clear all pulls?") },
        text = { Text("Deletes every recorded pull on every pool and sets all counters to 0. Save a backup in Settings first if you might want them back.") },
        confirmButton = { TextButton(onClick = { update { it.copy(sessions = emptyList(), startPity = emptyMap()) }; clearingAll = false }) { Text("Clear all", color = Palace.Warn) } },
        dismissButton = { TextButton(onClick = { clearingAll = false }) { Text("Cancel") } },
    )
    editingStart?.let { k ->
        val current = u.stats(k).pity
        val hasPulls = u.sessions.any { it.kind == k && it.setCounter == null }
        var v by remember(k) { mutableIntStateOf(current) }
        AlertDialog(
            onDismissRequest = { editingStart = null }, containerColor = Palace.Night,
            title = { Text("Edit counter: ${k.gameName}") },
            text = {
                Column {
                    Note("Set it to what the game shows now: pulls since your last ${k.targetLabel} (check the in-game history). Pulls you record after this count up from here.")
                    NumberField("Current counter (0 to ${k.guarantee - 1})", v, Modifier.fillMaxWidth().padding(top = 8.dp), maxDigits = 3) { v = it.coerceAtMost(k.guarantee - 1) }
                }
            },
            confirmButton = { TextButton(onClick = {
                update { st ->
                    if (!hasPulls) st.copy(startPity = st.startPity + (k to v), sessions = st.sessions.filterNot { it.kind == k })
                    else {
                        val t = System.currentTimeMillis()
                        st.copy(sessions = st.sessions + Session(id = t, kind = k, atMs = t, size = 0, setCounter = v))
                    }
                }
                editingStart = null
            }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editingStart = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CounterCard(st: KindStats, onRecord: () -> Unit, onEdit: () -> Unit, onReset: () -> Unit) {
    val k = st.kind
    GildedCard(Modifier.fillMaxWidth(), hero = k == BannerKind.LIMITED_CHARACTER) {
        Text(k.gameName.uppercase(), style = Caption, color = Palace.Gold)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${st.pity}", style = MaterialTheme.typography.displayMedium, color = Palace.GoldHi, modifier = Modifier.clickable(onClick = onEdit))
            Text(" / ${k.guarantee}", style = MaterialTheme.typography.titleMedium, color = Palace.Mist, modifier = Modifier.padding(bottom = 8.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("${st.toGuarantee} to the guarantee", style = MaterialTheme.typography.labelMedium, color = Palace.Silver)
                Text("4★ due within ${(BannerKind.FOUR_STAR_WITHIN - st.since4).coerceAtLeast(1)}", style = MaterialTheme.typography.labelSmall, color = Palace.Four)
            }
        }
        Rail(st.pity, k.guarantee, notchEvery = 10)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Stat("Pulls", st.pulls.grouped(), Modifier.weight(1f))
            Stat("5★", "${st.fives.size}", Modifier.weight(0.7f), color = Palace.Five)
            Stat("4★", "${st.fours}", Modifier.weight(0.7f), color = Palace.Four)
            Stat("Avg pity", st.averagePity?.let { "%.0f".format(it) } ?: "–", Modifier.weight(1f))
        }
        val extra = buildList {
            st.fiveRate?.let { add("Your 5★ rate ${pct(it, 2)} (published average ${pct(k.anyFive, 2)})") }
            if (k.limited && st.fives.isNotEmpty()) add("Featured ${st.featuredWon}, off-banner ${st.offBanner}")
            if (k == BannerKind.STANDARD_CHARACTER) add("Opening Act Curation: ${st.pulls.coerceAtMost(BannerKind.CURATION_AT)} of ${BannerKind.CURATION_AT} Revelations")
            if (k == BannerKind.DEBUT) add("Debut closes at ${BannerKind.DEBUT_CAP}: ${(BannerKind.DEBUT_CAP - st.pulls).coerceAtLeast(0)} left")
            if (st.pulls > 0) add("About ${st.crystals.grouped()} Reactor Crystals' worth")
        }
        extra.forEach { Note(it, Modifier.padding(top = 4.dp)) }
        st.fives.firstOrNull()?.let { f ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Seal("${f.pity}", Palace.Five, size = 30.dp)
                Text("Last 5★: ${f.name}" + if (k.limited && !f.featured) " (off-banner)" else "",
                    style = MaterialTheme.typography.bodyMedium, color = Palace.Ivory, modifier = Modifier.padding(start = 10.dp))
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            TextButton(onClick = onRecord) { Text("Record", color = Palace.GoldHi) }
            TextButton(onClick = onEdit) { Text("Edit counter", color = Palace.Silver) }
            TextButton(onClick = onReset) { Text("Reset", color = Palace.Mist) }
        }
    }
}

@Composable
private fun InsightsCard(u: UserState) {
    val chars = listOf(BannerKind.LIMITED_CHARACTER, BannerKind.STANDARD_CHARACTER, BannerKind.DEBUT).map { u.stats(it) }
    val fives = chars.flatMap { it.fives }
    val all = BannerKind.entries.map { u.stats(it) }
    val pulls = all.sumOf { it.pulls }
    GildedCard(Modifier.fillMaxWidth()) {
        Row {
            Stat("All pulls", pulls.grouped(), Modifier.weight(1f))
            Stat("5★ total", "${all.sumOf { it.fives.size }}", Modifier.weight(1f), color = Palace.Five)
            Stat("Crystals", (pulls.toLong() * BannerKind.CRYSTALS_PER_PULL).let { if (it >= 10_000) "${it / 1000}k" else it.grouped() }, Modifier.weight(1f))
        }
        Text("Where your character 5★s landed", style = MaterialTheme.typography.titleMedium, color = Palace.Ivory, modifier = Modifier.padding(top = 14.dp))
        Note("Count of 5★ by pity, in groups of 10", Modifier.padding(bottom = 6.dp))
        if (fives.isEmpty()) Note("Nothing yet. Your 5★s will show here once you record them.")
        else {
            val buckets = PullLog.pityBuckets(fives, BannerKind.LIMITED_CHARACTER.guarantee)
            BarChart(buckets, buckets.indices.map { "${(it + 1) * 10}" }, Palace.Gold) { i -> "${buckets[i]} × 5★ at pity ${i * 10 + 1}–${(i + 1) * 10}" }
        }
        val limited = u.stats(BannerKind.LIMITED_CHARACTER)
        if (limited.fives.isNotEmpty()) {
            Text("Limited 5★ results", style = MaterialTheme.typography.titleMedium, color = Palace.Ivory, modifier = Modifier.padding(top = 14.dp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Stat("Featured", "${limited.featuredWon}", Modifier.weight(1f), color = Palace.Good)
                Stat("Off-banner", "${limited.offBanner}", Modifier.weight(1f), color = Palace.Warn)
                Stat("Win rate", pct(limited.featuredWon.toDouble() / limited.fives.size), Modifier.weight(1f))
            }
        }
    }
}

private val sessionTime = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())

@Composable
private fun SessionRow(s: Session, onEdit: () -> Unit, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    GildedCard(Modifier.fillMaxWidth(), contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.kind.gameName, style = MaterialTheme.typography.titleSmall, color = Palace.Ivory)
                val what = when { s.setCounter != null -> "Counter set to ${s.setCounter}"; s.size == 1 -> "Single"; else -> "${s.size}-pull" }
                Text("$what · " + sessionTime.format(Instant.ofEpochMilli(s.atMs).atZone(ZoneId.systemDefault())),
                    style = MaterialTheme.typography.labelSmall, color = Palace.Mist)
            }
            if (s.setCounter == null) TextButton(onClick = onEdit) { Text("Edit", color = Palace.GoldHi) }
            TextButton(onClick = { confirm = true }) { Text("Remove", color = Palace.Mist) }
        }
        val hits = s.hits.sortedByDescending { it.rarity }
        if (s.setCounter != null) Unit
        else if (hits.isEmpty()) Note("All 3★") else Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            hits.forEach { h ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Seal("${h.rarity}★", Palace.rarity(h.rarity), size = 28.dp)
                    Text(h.name.ifBlank { "${h.rarity}★" } + (if (h.rarity >= 5 && s.kind.limited) (if (h.featured) " · featured" else " · off-banner") else "") + " · pull ${h.index}",
                        style = MaterialTheme.typography.bodyMedium, color = Palace.Ivory, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false }, containerColor = Palace.Night,
        title = { Text("Remove this record?") }, text = { Text("Your counters are worked out again without it.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep") } },
    )
}

/** Slot states while recording: 3, 4 or 5 stars, plus name and featured flag for hits. */
private class Slot(rarity: Int = 3) {
    var rarity by mutableIntStateOf(rarity)
    var name by mutableStateOf("")
    var featured by mutableStateOf(true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordSheet(initial: BannerKind, onDismiss: () -> Unit, onSave: (Session) -> Unit, existing: Session? = null) {
    val data by gameData()
    val now = existing?.let { Instant.ofEpochMilli(it.atMs) } ?: Instant.now()
    var kind by remember { mutableStateOf(existing?.kind ?: initial) }
    var size by remember { mutableIntStateOf(existing?.size?.takeIf { it == 1 } ?: 10) }
    val slots = remember {
        mutableStateListOf<Slot>().apply {
            repeat(size) { i ->
                val h = existing?.hits?.firstOrNull { it.index == i + 1 }
                add(Slot(h?.rarity ?: 3).also { sl -> if (h != null) { sl.name = h.name; sl.featured = h.featured } })
            }
        }
    }
    val banner = existing?.bannerId?.let { id -> data.banners.firstOrNull { it.id == id && it.kind == kind } }
        ?: data.banners.filter { it.kind == kind && it.isLive(now) }.minByOrNull { it.endAt?.instant ?: Instant.MAX }
    val featuredName = banner?.featured.orEmpty()
    fun resize(n: Int) { size = n; while (slots.size < n) slots.add(Slot()); while (slots.size > n) slots.removeAt(slots.lastIndex) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Palace.Night) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (existing != null) "Edit record" else "Record a Revelation", style = MaterialTheme.typography.headlineMedium, color = Palace.Ivory)
            PillRow { BannerKind.entries.forEach { k -> Pill(k.title, kind == k) { kind = k } } }
            banner?.let { Note("On ${it.title}" + if (it.featured.isNotBlank()) " (${it.name})" else "", color = Palace.Silver) }
            PillRow {
                Pill("Reveal 1", size == 1) { resize(1) }
                Pill("Reveal 10", size == 10) { resize(10) }
            }
            Text("Tap a slot to mark a 4★ or 5★ (tap again to change it).", style = MaterialTheme.typography.bodySmall, color = Palace.Mist)
            slots.chunked(5).forEachIndexed { row, chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chunk.forEachIndexed { i, slot ->
                        val n = row * 5 + i + 1
                        val color = Palace.rarity(slot.rarity)
                        Box(
                            Modifier.weight(1f).aspectRatio(0.8f).clip(RoundedCornerShape(6.dp))
                                .background(if (slot.rarity >= 4) color.copy(alpha = 0.22f) else Palace.Cobalt)
                                .border(if (slot.rarity >= 4) 1.5.dp else 0.8.dp, if (slot.rarity >= 4) color else Palace.Line, RoundedCornerShape(6.dp))
                                .clickable {
                                    slot.rarity = when (slot.rarity) { 3 -> 4; 4 -> 5; else -> 3 }
                                    if (slot.rarity == 5 && slot.name.isBlank() && kind.limited) slot.name = featuredName
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$n", style = MaterialTheme.typography.labelSmall, color = Palace.Mist)
                                Text("${slot.rarity}★", style = MaterialTheme.typography.titleMedium, color = if (slot.rarity >= 4) color else Palace.Fog, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    repeat(5 - chunk.size) { Box(Modifier.weight(1f)) }
                }
            }
            slots.forEachIndexed { i, slot ->
                if (slot.rarity < 4) return@forEachIndexed
                Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text("Pull ${i + 1} · ${slot.rarity}★", style = Caption, color = Palace.rarity(slot.rarity))
                    OutlinedTextField(slot.name, { slot.name = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Name (optional)") }, colors = fieldColors())
                    if (slot.rarity == 5 && kind.limited) {
                        PillRow(Modifier.padding(top = 6.dp)) {
                            Pill("Featured" + if (featuredName.isNotBlank()) " ($featuredName)" else "", slot.featured) {
                                slot.featured = true; if (slot.name.isBlank()) slot.name = featuredName
                            }
                            Pill("Off-banner", !slot.featured) { slot.featured = false; if (slot.name == featuredName) slot.name = "" }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Button(onClick = {
                    val t = System.currentTimeMillis()
                    onSave(Session(
                        id = existing?.id ?: t, kind = kind, atMs = existing?.atMs ?: t, size = size, bannerId = banner?.id,
                        hits = slots.take(size).mapIndexedNotNull { i, s ->
                            if (s.rarity < 4) null else Hit(i + 1, s.rarity, s.name.trim(), featured = s.rarity >= 5 && (!kind.limited || s.featured))
                        },
                    ))
                }, colors = ButtonDefaults.buttonColors(containerColor = Palace.Gold, contentColor = Palace.Ink)) { Text("Save $size pull${if (size == 1) "" else "s"}") }
                OutlinedButton(onClick = onDismiss) { Text("Cancel", color = Palace.Silver) }
            }
        }
    }
}
