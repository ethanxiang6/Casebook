package com.casebook.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.casebook.AppContainer
import com.casebook.core.Moment
import com.casebook.core.TimeFormat
import com.casebook.domain.GameData
import com.casebook.domain.UserState
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("No container") }

@Composable
fun gameData(): State<GameData> = LocalContainer.current.game.data.collectAsStateWithLifecycle()

/** The saved state, or null until it has loaded (so screens don't flash defaults). */
@Composable
fun userState(): State<UserState?> = LocalContainer.current.user.state.collectAsState(initial = null)

val Zone: ZoneId get() = ZoneId.systemDefault()

/** Times as Elementa publishes them. */
val Official: ZoneOffset = ZoneOffset.ofHours(8)

private val longFmt = DateTimeFormatter.ofPattern("EEE, MMM d · HH:mm", Locale.getDefault())
private val shortFmt = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())

fun local(m: Moment?): String = when {
    m == null -> "Not announced"
    m.approximate -> TimeFormat.date(m, Zone)
    else -> longFmt.format(m.instant.atZone(Zone))
}

fun localShort(m: Moment?): String = when {
    m == null -> "TBA"
    m.approximate -> TimeFormat.date(m, Zone)
    else -> shortFmt.format(m.instant.atZone(Zone))
}

/** "Dec 14, 11:00 UTC+8"; empty for date-only values or when the device is already on UTC+8. */
fun official(m: Moment?): String {
    if (m == null || m.approximate) return ""
    if (Zone.rules.getOffset(m.instant) == Official) return ""
    return shortFmt.format(m.instant.atZone(Official)) + " UTC+8"
}

fun range(a: Moment?, b: Moment?): String = when {
    a == null && b == null -> "Dates not announced"
    b == null -> "From " + localShort(a)
    a == null -> "Until " + localShort(b)
    else -> localShort(a) + " – " + localShort(b)
}
