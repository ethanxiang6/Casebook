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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.casebook.core.countdown
import com.casebook.domain.EventType
import com.casebook.domain.GameEvent
import com.casebook.domain.Status
import com.casebook.domain.UserState
import com.casebook.ui.components.EmptyNote
import com.casebook.ui.components.GildedCard
import com.casebook.ui.components.LocalContainer
import com.casebook.ui.components.Note
import com.casebook.ui.components.Pill
import com.casebook.ui.components.PillRow
import com.casebook.ui.components.ScreenHeader
import com.casebook.ui.components.Tag
import com.casebook.ui.components.gameData
import com.casebook.ui.components.official
import com.casebook.ui.components.range
import com.casebook.ui.components.rememberNow
import com.casebook.ui.components.userState
import com.casebook.ui.theme.Palace
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

private enum class EventTab(val label: String) { NOW("Now"), SOON("Coming up"), ALWAYS("Permanent"), PAST("Ended") }

@Composable
fun EventsScreen() {
    val c = LocalContainer.current
    val scope = rememberCoroutineScope()
    val data by gameData()
    val u = userState().value ?: UserState()
    val now by rememberNow(30_000)
    var tab by rememberSaveable { mutableStateOf(EventTab.NOW) }

    val timed = { e: GameEvent -> e.type != EventType.PERMANENT && e.type != EventType.STORY }
    val list = when (tab) {
        EventTab.NOW -> data.events.filter { it.isLive(now) && timed(it) }.sortedWith(compareBy({ it.id in u.eventsDone }, { it.endAt?.instant ?: Instant.MAX }))
        EventTab.SOON -> data.events.filter { it.isUpcoming(now) }.sortedBy { it.startAt?.instant ?: Instant.MAX }
        EventTab.ALWAYS -> data.events.filter { !timed(it) && !it.isUpcoming(now) }.sortedBy { it.startAt?.instant ?: Instant.MIN }
        EventTab.PAST -> data.events.filter { it.isOver(now) }.sortedByDescending { it.endAt?.instant ?: Instant.MIN }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Events", "Calendar") }
        item { PillRow { EventTab.entries.forEach { t -> Pill(t.label, tab == t) { tab = t } } } }
        if (list.isEmpty()) item { EmptyNote("Nothing here", "Events appear once they're in the data file, usually ahead of each phase.") }
        items(list, key = { it.id }) { e ->
            val done = e.id in u.eventsDone
            EventCard(e, now, done, canTick = tab == EventTab.NOW) { on ->
                scope.launch { c.user.update { it.copy(eventsDone = if (on) it.eventsDone + e.id else it.eventsDone - e.id) } }
            }
        }
        item { Note("Tick an event once you've finished it, and its ending reminder won't come. Times are in your time zone.") }
    }
}

@Composable
private fun EventCard(e: GameEvent, now: Instant, done: Boolean, canTick: Boolean, onDone: (Boolean) -> Unit) {
    GildedCard(Modifier.fillMaxWidth().alpha(if (done) 0.6f else 1f), contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(e.type.label, if (e.type == EventType.LIMITED) Palace.Gold else Palace.Silver)
                    e.version?.let { Tag("v$it") }
                    if (e.status != Status.CONFIRMED) Tag(e.status.name.lowercase(), Palace.Warn)
                }
                Text(e.name, style = MaterialTheme.typography.titleLarge, color = if (done) Palace.Silver else Palace.Ivory, modifier = Modifier.padding(top = 4.dp))
            }
            if (canTick) Checkbox(done, onDone, colors = CheckboxDefaults.colors(checkedColor = Palace.Gold, uncheckedColor = Palace.Mist, checkmarkColor = Palace.Ink))
        }
        val end = e.endAt; val start = e.startAt
        val headline = when {
            e.isUpcoming(now) && start != null -> "Starts in " + countdown(Duration.between(now, start.instant), false)
            e.isOver(now) -> "Ended"
            end != null -> "Ends in " + countdown(Duration.between(now, end.instant), false)
            else -> "No end date"
        }
        val soon = end != null && e.isLive(now) && Duration.between(now, end.instant) <= Duration.ofDays(2)
        Text(headline, style = MaterialTheme.typography.titleSmall, color = if (soon && !done) Palace.Warn else Palace.GoldHi, modifier = Modifier.padding(top = 4.dp))
        Note(range(start, end) + official(end).let { if (it.isEmpty()) "" else " · ends $it" })
        if (e.rewards.isNotBlank()) Text(e.rewards, style = MaterialTheme.typography.bodyMedium, color = Palace.Silver, modifier = Modifier.padding(top = 6.dp))
        e.note?.let { Note(it, Modifier.padding(top = 4.dp)) }
    }
}
