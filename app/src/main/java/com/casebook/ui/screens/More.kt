package com.casebook.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.casebook.BuildConfig
import com.casebook.R
import com.casebook.core.ServerRegion
import com.casebook.core.countdown
import com.casebook.data.GameRepository
import com.casebook.domain.Alerting
import com.casebook.domain.Meter
import com.casebook.domain.MeterState
import com.casebook.domain.Regen
import com.casebook.domain.RedeemCode
import com.casebook.domain.Routes
import com.casebook.domain.Task
import com.casebook.domain.TaskPeriod
import com.casebook.domain.UserState
import com.casebook.ui.components.GildedCard
import com.casebook.ui.components.LocalContainer
import com.casebook.ui.components.Note
import com.casebook.ui.components.NumberField
import com.casebook.ui.components.Pill
import com.casebook.ui.components.PillRow
import com.casebook.ui.components.Rail
import com.casebook.ui.components.ScreenHeader
import com.casebook.ui.components.SectionTitle
import com.casebook.ui.components.SwitchRow
import com.casebook.ui.components.Tag
import com.casebook.ui.components.fieldColors
import com.casebook.ui.components.gameData
import com.casebook.ui.components.localShort
import com.casebook.ui.components.rememberNow
import com.casebook.ui.components.userState
import com.casebook.ui.theme.Caption
import com.casebook.ui.theme.Palace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MoreScreen(go: (String) -> Unit) {
    val data by gameData()
    val u = userState().value ?: UserState()
    val codes = data.activeCodes(Instant.now()).count { it.code.uppercase() !in u.redeemed }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("More", "Casebook") }
        item { MoreRow("Dailies", "Vitality and Free Time timers, daily and weekly checklist") { go(Routes.DAILIES) } }
        item { MoreRow("Redeem codes", if (codes == 0) "Active codes to copy" else "$codes not redeemed yet") { go(Routes.CODES) } }
        item { MoreRow("Odds calculator", "Chance and Reactor Crystals for any banner") { go(Routes.CALC) } }
        item { MoreRow("Settings", "Server, notifications, backup, updates") { go(Routes.SETTINGS) } }
    }
}

@Composable
private fun MoreRow(title: String, body: String, onClick: () -> Unit) {
    GildedCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palace.Ivory)
        Text(body, style = MaterialTheme.typography.bodySmall, color = Palace.Mist)
    }
}

// ---------------------------------------------------------------- Dailies

private val dayClock = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())
private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

fun clockOrDay(at: Instant, now: Instant): String {
    val z = ZoneId.systemDefault()
    return if (at.atZone(z).toLocalDate() == now.atZone(z).toLocalDate()) clock.format(at.atZone(z)) else dayClock.format(at.atZone(z))
}

@Composable
fun DailiesScreen(back: () -> Unit) {
    val c = LocalContainer.current
    val scope = rememberCoroutineScope()
    val u = userState().value ?: UserState()
    val now by rememberNow()
    var editing by remember { mutableStateOf(false) }
    fun update(f: (UserState) -> UserState) { scope.launch { c.user.update(f) } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenHeader("Dailies", "Timers and chores", onBack = back, trailing = {
            TextButton(onClick = { editing = !editing }) { Text(if (editing) "Done" else "Edit", color = Palace.Gold) }
        }) }
        Meter.entries.forEach { m ->
            item(key = m.name) {
                MeterCard(m, u.meter(m), now) { f -> update { it.copy(meters = it.meters + (m to f(it.meter(m)))) } }
            }
        }
        TaskPeriod.entries.forEach { p ->
            item(key = "h$p") {
                val next = if (p == TaskPeriod.DAILY) u.region.nextReset(now) else u.region.nextWeeklyReset(now)
                SectionTitle(if (p == TaskPeriod.DAILY) "Daily" else "Weekly", trailing = {
                    Text("Resets in " + countdown(Duration.between(now, next), false), style = MaterialTheme.typography.labelMedium, color = Palace.Silver)
                })
            }
            item(key = "t$p") {
                TaskCard(u.tasks.filter { it.period == p }, p, u, now, editing,
                    onToggle = { t -> update { it.setDone(t, !it.isDone(t, Instant.now()), Instant.now()) } },
                    onDelete = { t -> update { s -> s.copy(tasks = s.tasks.filterNot { it.id == t.id }, done = s.done - t.id) } },
                    onAdd = { title -> update { s -> s.copy(tasks = s.tasks + Task("c-${System.currentTimeMillis()}", title, p)) } })
            }
        }
        item {
            Note("Resets follow the ${u.region.label} server (${u.region.offsetLabel}): daily at 04:00 and weekly on Monday at 04:00. " +
                "Change the server in Settings.")
        }
        if (editing) item { TextButton(onClick = { update { it.copy(tasks = UserState.DEFAULT_TASKS, done = emptyMap()) } }) { Text("Reset tasks to the defaults", color = Palace.Silver) } }
    }
}

@Composable
private fun MeterCard(m: Meter, s: MeterState, now: Instant, change: ((MeterState) -> MeterState) -> Unit) {
    var setting by remember { mutableStateOf(false) }
    val nowMs = now.toEpochMilli()
    GildedCard(Modifier.fillMaxWidth(), hero = m == Meter.VITALITY && s.enabled, contentPadding = 18.dp) {
        Text(m.title.uppercase(), style = Caption, color = Palace.Gold)
        if (!s.enabled) {
            Note("Enter how much ${m.title} you have now. It refills 1 every ${m.minutesPer} minutes up to ${m.cap}, and you can get a reminder before it caps.",
                Modifier.padding(top = 4.dp), color = Palace.Silver)
            var draft by remember { mutableIntStateOf(0) }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField("${m.title} now", draft, Modifier.weight(1f), maxDigits = 3) { draft = it }
                Button(onClick = { change { Regen.set(m, it, draft, System.currentTimeMillis()) } },
                    colors = ButtonDefaults.buttonColors(containerColor = Palace.Gold, contentColor = Palace.Ink)) { Text("Start") }
            }
        } else {
            val cur = Regen.current(m, s, nowMs)
            val full = cur >= m.cap
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$cur", style = MaterialTheme.typography.displayLarge, color = if (full) Palace.Warn else Palace.GoldHi)
                Text(" / ${m.cap}", style = MaterialTheme.typography.titleMedium, color = Palace.Mist, modifier = Modifier.padding(bottom = 10.dp).weight(1f))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 6.dp)) {
                    if (full) {
                        Text("Full", style = MaterialTheme.typography.titleMedium, color = Palace.Warn)
                        Text("Refill is paused", style = MaterialTheme.typography.labelSmall, color = Palace.Mist)
                    } else {
                        val at = Instant.ofEpochMilli(Regen.reachesAt(m, s))
                        Text("Full in", style = MaterialTheme.typography.labelSmall, color = Palace.Mist)
                        Text(countdown(Duration.between(now, at), false), style = MaterialTheme.typography.titleMedium, color = Palace.Ivory)
                        Text("at " + clockOrDay(at, now), style = MaterialTheme.typography.labelSmall, color = Palace.Silver)
                    }
                }
            }
            Rail(cur, m.cap, color = if (full) Palace.Warn else Palace.Gold, notchEvery = 40)
            Regen.nextInMs(m, s, nowMs)?.let { Note("Next point in " + countdown(Duration.ofMillis(it)), Modifier.padding(top = 4.dp)) }
            Text("Spend or add", style = MaterialTheme.typography.labelMedium, color = Palace.Mist, modifier = Modifier.padding(top = 10.dp))
            PillRow(Modifier.padding(top = 4.dp)) {
                val steps = if (m == Meter.VITALITY) listOf(-20, -40, -60, 60) else listOf(-10, -30, -60)
                steps.forEach { d -> Pill(if (d > 0) "+$d" else "$d", false) { change { Regen.change(m, it, d, System.currentTimeMillis()) } } }
                Pill("Set…", false) { setting = true }
            }
            Text("Remind me at", style = MaterialTheme.typography.labelMedium, color = Palace.Mist, modifier = Modifier.padding(top = 10.dp))
            PillRow(Modifier.padding(top = 4.dp)) {
                m.presets.forEach { n -> Pill(if (n == m.cap) "Full ($n)" else "$n", s.target(m) == n) { change { it.copy(notifyAt = n) } } }
            }
            if (s.count < s.target(m)) Note("Notification at " + clockOrDay(Instant.ofEpochMilli(Regen.reachesAt(m, s, s.target(m))), now) + ".", Modifier.padding(top = 4.dp))
        }
    }
    if (setting) {
        var draft by remember { mutableIntStateOf(Regen.current(m, s, nowMs)) }
        AlertDialog(
            onDismissRequest = { setting = false }, containerColor = Palace.Night,
            title = { Text("${m.title} right now") },
            text = { NumberField(m.title, draft, Modifier.fillMaxWidth(), maxDigits = 3) { draft = it } },
            confirmButton = { TextButton(onClick = { setting = false; change { Regen.set(m, it, draft, System.currentTimeMillis()) } }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { setting = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TaskCard(tasks: List<Task>, p: TaskPeriod, u: UserState, now: Instant, editing: Boolean,
                     onToggle: (Task) -> Unit, onDelete: (Task) -> Unit, onAdd: (String) -> Unit) {
    val done = tasks.count { u.isDone(it, now) }
    GildedCard(Modifier.fillMaxWidth(), contentPadding = 12.dp, accent = if (tasks.isNotEmpty() && done == tasks.size) Palace.Good else null) {
        Text("$done of ${tasks.size} done", style = MaterialTheme.typography.labelMedium,
            color = if (tasks.isNotEmpty() && done == tasks.size) Palace.Good else Palace.Silver, modifier = Modifier.padding(start = 4.dp))
        tasks.forEach { t ->
            val on = u.isDone(t, now)
            Row(Modifier.fillMaxWidth().clickable { onToggle(t) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(on, { onToggle(t) }, colors = CheckboxDefaults.colors(checkedColor = Palace.Gold, uncheckedColor = Palace.Mist, checkmarkColor = Palace.Ink))
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = MaterialTheme.typography.bodyLarge, color = if (on) Palace.Mist else Palace.Ivory,
                        textDecoration = if (on) TextDecoration.LineThrough else null)
                    if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.labelSmall, color = Palace.Fog)
                }
                if (editing) IconButton(onClick = { onDelete(t) }) { Icon(Icons.Outlined.Close, "Remove", tint = Palace.Mist) }
            }
        }
        if (editing) {
            var draft by remember { mutableStateOf("") }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                OutlinedTextField(draft, { draft = it.take(40) }, singleLine = true, modifier = Modifier.weight(1f), colors = fieldColors(),
                    placeholder = { Text(if (p == TaskPeriod.DAILY) "Add a daily task" else "Add a weekly task") })
                IconButton(onClick = { if (draft.isNotBlank()) { onAdd(draft.trim()); draft = "" } }) { Icon(Icons.Outlined.Add, "Add", tint = Palace.Gold) }
            }
        }
    }
}

// ---------------------------------------------------------------- Codes

@Composable
fun CodesScreen(back: () -> Unit) {
    val c = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by gameData()
    val u = userState().value ?: UserState()
    val now = rememberNow(60_000).value
    var showOld by remember { mutableStateOf(false) }
    val active = data.activeCodes(now).sortedBy { it.code.uppercase() in u.redeemed }
    val old = data.codes.filterNot { it.isActive(now) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Redeem codes", "Free Reactor Crystals", onBack = back) }
        item { Note("Redeem in game or on the official Silver Palace site. Rewards arrive in your Mailbox. Each code works once per account.", color = Palace.Silver) }
        if (active.isEmpty()) item { Note("No active codes right now. You'll get a notification when one is added.") }
        items(active, key = { "a" + it.code }) { code ->
            val done = code.code.uppercase() in u.redeemed
            CodeCard(code, done, now, onCopy = { copy(context, code.code) }) { on ->
                scope.launch { c.user.update { s -> s.copy(redeemed = if (on) s.redeemed + code.code.uppercase() else s.redeemed - code.code.uppercase()) } }
            }
        }
        if (old.isNotEmpty()) item {
            SectionTitle("Expired", trailing = { TextButton(onClick = { showOld = !showOld }) { Text(if (showOld) "Hide" else "Show ${old.size}", color = Palace.Silver) } })
        }
        if (showOld) items(old, key = { "e" + it.code }) { code ->
            Column(Modifier.alpha(0.55f)) {
                Text(code.code, fontFamily = FontFamily.Monospace, color = Palace.Mist, textDecoration = TextDecoration.LineThrough)
                if (code.rewards.isNotBlank()) Note(code.rewards)
            }
        }
        item { Note("Codes come from public sources and can stop working early.") }
    }
}

@Composable
private fun CodeCard(code: RedeemCode, done: Boolean, now: Instant, onCopy: () -> Unit, onDone: (Boolean) -> Unit) {
    GildedCard(Modifier.fillMaxWidth().alpha(if (done) 0.6f else 1f), hero = !done, contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(code.code, fontFamily = FontFamily.Monospace, fontSize = 21.sp, letterSpacing = 1.sp,
                color = if (done) Palace.Silver else Palace.GoldHi, modifier = Modifier.weight(1f))
            if (done) Tag("Redeemed", Palace.Good)
        }
        if (code.rewards.isNotBlank()) Text(code.rewards, style = MaterialTheme.typography.bodyMedium, color = Palace.Ivory, modifier = Modifier.padding(top = 4.dp))
        val end = code.endInstant()
        Note(when {
            end == null -> "No expiry announced"
            Duration.between(now, end) < Duration.ofDays(2) -> "Expires in " + countdown(Duration.between(now, end), false)
            else -> "Expires " + localShort(code.expiresAt)
        }, color = if (end != null && Duration.between(now, end) < Duration.ofDays(2)) Palace.Warn else Palace.Mist)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onCopy, colors = ButtonDefaults.buttonColors(containerColor = Palace.Gold, contentColor = Palace.Ink)) {
                Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.padding(end = 6.dp)); Text("Copy")
            }
            TextButton(onClick = { onDone(!done) }) { Text(if (done) "Not redeemed" else "Mark redeemed", color = Palace.Silver) }
        }
    }
}

private fun copy(context: Context, text: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Redeem code", text))
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
}

// ---------------------------------------------------------------- Settings

@Composable
fun SettingsScreen(back: () -> Unit) {
    val c = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val u = userState().value ?: UserState()
    val data by gameData()
    val status by c.game.status.collectAsStateWithLifecycle()
    val update by c.game.update.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    fun change(f: (UserState) -> UserState) { scope.launch { c.user.update(f) } }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                val text = c.user.encode(c.user.current().copy(sent = emptyMap()))
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } ?: error("couldn't open the file") }
                "Backup saved."
            }.getOrElse { "Couldn't save the backup (${it.message})." }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("couldn't open the file") }
                val restored = c.user.decodeBackup(text)
                c.user.update { cur -> restored.copy(sent = cur.sent) }
                "Restored ${restored.sessions.size} pull records and your settings."
            }.getOrElse { it.message ?: "Couldn't restore that file." }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Settings", "Casebook", onBack = back) }
        item { SectionTitle("Server") }
        item {
            GildedCard(Modifier.fillMaxWidth()) {
                PillRow { ServerRegion.entries.forEach { r -> Pill("${r.label} (${r.offsetLabel})", u.region == r) { change { it.copy(server = r.name) } } } }
                Note("Sets when daily and weekly resets happen. Banner and event times are the same everywhere and shown in your time zone.", Modifier.padding(top = 8.dp))
                SwitchRow("Show seconds on countdowns", null, u.showSeconds) { on -> change { it.copy(showSeconds = on) } }
            }
        }
        item { SectionTitle("Notifications") }
        item {
            GildedCard(Modifier.fillMaxWidth()) {
                Alerting.entries.forEach { a -> SwitchRow(a.title, a.body, u.alertOn(a)) { on -> change { it.copy(alerts = it.alerts + (a to on)) } } }
            }
        }
        item { SectionTitle("Data") }
        item {
            GildedCard(Modifier.fillMaxWidth()) {
                Text("Game data from ${data.updated ?: "the bundled file"}", style = MaterialTheme.typography.titleSmall, color = Palace.Ivory)
                Note(status ?: "Checked on launch and twice a day.")
                TextButton(enabled = !refreshing, onClick = { scope.launch { refreshing = true; runCatching { c.refreshAll() }; refreshing = false } }) {
                    Text(if (refreshing) "Refreshing…" else "Refresh now", color = Palace.GoldHi)
                }
            }
        }
        item { SectionTitle("Backup") }
        item {
            GildedCard(Modifier.fillMaxWidth()) {
                Note("Your pull records, counters, timers, checklist and settings in one file. Keep it before reinstalling or changing phones.", color = Palace.Silver)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { save.launch("casebook-backup-${java.time.LocalDate.now()}.json") }) { Text("Save a backup", color = Palace.GoldHi) }
                    TextButton(onClick = { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text("Restore", color = Palace.Silver) }
                }
                message?.let { Note(it, color = Palace.GoldHi) }
                Note("Restoring replaces what's on this phone with the backup.", Modifier.padding(top = 4.dp))
            }
        }
        item { SectionTitle("About") }
        item {
            GildedCard(Modifier.fillMaxWidth()) {
                Text("Casebook ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge, color = Palace.Ivory)
                val r = (update as? GameRepository.UpdateStatus.Available)?.release
                if (r != null) UpdateCard(r, null) else Row(verticalAlignment = Alignment.CenterVertically) {
                    Note(when (val s = update) {
                        is GameRepository.UpdateStatus.Checking -> "Checking for updates…"
                        is GameRepository.UpdateStatus.UpToDate -> "You're on the newest version."
                        is GameRepository.UpdateStatus.Failed -> "Couldn't check (${s.reason})."
                        else -> "Updates are checked on launch and twice a day."
                    }, Modifier.weight(1f))
                    TextButton(onClick = { scope.launch { c.game.checkForUpdate() } }) { Text("Check now", color = Palace.GoldHi) }
                }
                Note(stringResource(R.string.disclaimer), Modifier.padding(top = 8.dp))
                Note("Fonts: Cormorant Garamond and Manrope, SIL Open Font License.", Modifier.padding(top = 4.dp))
            }
        }
    }
}
