package com.casebook.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.casebook.domain.BannerKind
import com.casebook.domain.Odds
import com.casebook.domain.Shot
import com.casebook.domain.UserState
import com.casebook.domain.Wallet
import com.casebook.ui.components.GildedCard
import com.casebook.ui.components.Note
import com.casebook.ui.components.NumberField
import com.casebook.ui.components.Pill
import com.casebook.ui.components.PillRow
import com.casebook.ui.components.SectionTitle
import com.casebook.ui.components.Stat
import com.casebook.ui.components.gameData
import com.casebook.ui.components.localShort
import com.casebook.ui.theme.Caption
import com.casebook.ui.theme.Palace
import java.time.Duration
import java.time.Instant
import kotlin.math.floor

@Composable
fun Calculator(u: UserState, initial: BannerKind, onWallet: (Wallet) -> Unit) {
    val data by gameData()
    var kind by rememberSaveable { mutableStateOf(initial) }
    var copies by rememberSaveable { mutableIntStateOf(1) }
    val logged = u.stats(kind).pity
    var pity by remember(kind, logged) { mutableIntStateOf(logged) }
    val w = u.wallet
    val shot = kind.shot

    val available = w.pullsFor(kind)
    val chance = remember(kind, pity, available, copies) { Odds.chance(kind, pity, available, copies) }
    val need50 = remember(kind, pity, copies) { Odds.pullsFor(kind, pity, copies, 0.5) }
    val need90 = remember(kind, pity, copies) { Odds.pullsFor(kind, pity, copies, 0.9) }
    val worst = Odds.worstCase(kind, pity, copies)

    val now = Instant.now()
    val deadline = data.currentLimited(now, kind)?.endAt ?: data.nextLimited(now, kind)?.endAt
    val days = deadline?.let { Duration.between(now, it.instant).toMinutes() / 1440.0 }?.coerceAtLeast(0.0)
    val atDeadline = days?.let { available + floor(w.crystalsPerDay * it / BannerKind.CRYSTALS_PER_PULL).toInt() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PillRow {
            listOf(BannerKind.LIMITED_CHARACTER, BannerKind.LIMITED_MOTIVE, BannerKind.STANDARD_CHARACTER, BannerKind.STANDARD_MOTIVE).forEach { k ->
                Pill(k.title, kind == k) { kind = k; if (!k.limited) copies = copies.coerceAtMost(3) }
            }
        }

        GildedCard(Modifier.fillMaxWidth(), hero = true, contentPadding = 20.dp) {
            Text("CHANCE WITH WHAT YOU HAVE", style = Caption, color = Palace.Gold)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(pct(chance), style = MaterialTheme.typography.displayLarge, color = if (chance >= 0.9) Palace.Good else Palace.GoldHi)
                Text("  for ${copiesLabel(kind, copies)}", style = MaterialTheme.typography.titleMedium, color = Palace.Silver, modifier = Modifier.padding(bottom = 12.dp))
            }
            Text("$available pulls available: ${w.crystals / BannerKind.CRYSTALS_PER_PULL} from Reactor Crystals, ${w.shots(shot)} ${shot.title}s.",
                style = MaterialTheme.typography.bodySmall, color = Palace.Silver)
            ChanceCurve(kind, pity, copies, available, worst, Modifier.padding(top = 12.dp))
        }

        GildedCard(Modifier.fillMaxWidth()) {
            Text("What it takes", style = MaterialTheme.typography.titleLarge, color = Palace.Ivory)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Stat("50%", "$need50", Modifier.weight(1f), sub = crystalsShort(need50, available))
                Stat("90%", "$need90", Modifier.weight(1f), sub = crystalsShort(need90, available))
                Stat("Guaranteed", "$worst", Modifier.weight(1f), color = Palace.GoldHi, sub = crystalsShort(worst, available))
            }
            Note("Pulls needed from a counter of $pity. Below each: Reactor Crystals still needed after what you hold.", Modifier.padding(top = 6.dp))
            if (deadline != null && atDeadline != null) {
                val p2 = Odds.chance(kind, pity, atDeadline, copies)
                Text("By ${localShort(deadline)}, at ${w.crystalsPerDay} crystals a day: about $atDeadline pulls, ${pct(p2)} chance.",
                    style = MaterialTheme.typography.bodyMedium, color = Palace.Ivory, modifier = Modifier.padding(top = 10.dp))
            }
        }

        SectionTitle("Inputs")
        GildedCard(Modifier.fillMaxWidth()) {
            Text(if (kind.limited) "Copies of the featured ${if (kind.isMotive) "Motive" else "character"}" else "5★ pulls wanted",
                style = MaterialTheme.typography.labelMedium, color = Palace.Mist)
            PillRow(Modifier.padding(top = 6.dp)) {
                (1..(if (kind.limited) 7 else 3)).forEach { n -> Pill(copiesShort(kind, n), copies == n) { copies = n } }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField("Current counter", pity, Modifier.weight(1f), maxDigits = 3) { pity = it.coerceAtMost(kind.guarantee - 1) }
                NumberField("Reactor Crystals", w.crystals, Modifier.weight(1.2f)) { onWallet(w.copy(crystals = it)) }
            }
            if (pity != logged) Note("Your recorded counter is $logged; this calculation uses $pity.", Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField(shot.title + "s", w.shots(shot), Modifier.weight(1f), maxDigits = 4) {
                    onWallet(when (shot) { Shot.JUDGEMENT -> w.copy(judgement = it); Shot.DEDUCTION -> w.copy(deduction = it); Shot.SIMULATION -> w.copy(simulation = it) })
                }
                NumberField("Crystals a day", w.crystalsPerDay, Modifier.weight(1f), maxDigits = 5) { onWallet(w.copy(crystalsPerDay = it)) }
            }
            Note("Crystals a day is your own estimate: dailies, the Warrant, events and codes, spread out.", Modifier.padding(top = 6.dp))
        }

        Note(
            "How this is worked out: the ${kind.targetLabel} comes at the base ${pct(kind.baseTarget, 1)} a pull until pull ${Odds.softStart(kind)}, " +
                "then the chance climbs each pull so the average matches the published ${pct(kind.consolidated, 2)}, and the guarantee at ${kind.guarantee} always holds. " +
                "Elementa hasn't published where its soft pity starts, so the middle of the curve is an estimate.",
        )
    }
}

private fun copiesShort(k: BannerKind, n: Int) = if (k.limited && !k.isMotive) (if (n == 1) "S0" else "S${n - 1}") else "×$n"

private fun copiesLabel(k: BannerKind, n: Int) = when {
    k.limited && !k.isMotive -> if (n == 1) "the featured 5★" else "$n copies (S${n - 1})"
    k.limited -> if (n == 1) "the featured Motive" else "$n copies"
    else -> if (n == 1) "a 5★" else "$n 5★s"
}

private fun crystalsShort(pulls: Int, have: Int): String {
    val more = (pulls - have).coerceAtLeast(0) * BannerKind.CRYSTALS_PER_PULL
    return if (more == 0) "covered" else "+${more.grouped()}"
}

/** Cumulative chance against pulls, with your available pulls marked. Tap to read a point. */
@Composable
private fun ChanceCurve(kind: BannerKind, pity: Int, copies: Int, available: Int, worst: Int, modifier: Modifier = Modifier) {
    val maxX = maxOf(worst, available, 10)
    val curve = remember(kind, pity, copies, maxX) { Odds.curve(kind, pity, maxX, copies) }
    val points = remember(curve) {
        val step = maxOf(1, maxX / 80)
        (0..maxX step step).map { it to curve[it] } + (maxX to curve[maxX])
    }
    var probe by remember(points) { mutableStateOf<Pair<Int, Double>?>(null) }
    LaunchedEffect(available) { probe = null }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = Palace.Mist)
    val markStyle = MaterialTheme.typography.labelMedium.copy(color = Palace.Ivory)
    Column(modifier) {
        Text(probe?.let { (x, y) -> "$x pulls: ${pct(y)}" } ?: "Chance by pulls spent. Tap the curve to read it.",
            style = MaterialTheme.typography.bodySmall, color = if (probe != null) Palace.Ivory else Palace.Mist)
        Canvas(
            Modifier.fillMaxWidth().height(150.dp).padding(top = 6.dp).pointerInput(curve) {
                detectTapGestures { o ->
                    val x = ((o.x / size.width) * maxX).toInt().coerceIn(0, maxX)
                    probe = x to curve[x]
                }
            }
        ) {
            val bottom = size.height - 16.dp.toPx()
            fun px(x: Int) = size.width * x / maxX
            fun py(y: Double) = (bottom - (bottom - 6.dp.toPx()) * y).toFloat()
            listOf(0.5, 0.9).forEach { g ->
                drawLine(Palace.Line, Offset(0f, py(g)), Offset(size.width, py(g)), 1.dp.toPx())
                drawText(measurer.measure("${(g * 100).toInt()}%", labelStyle), topLeft = Offset(2.dp.toPx(), py(g) - 14.dp.toPx()))
            }
            val path = Path()
            val fill = Path()
            points.forEachIndexed { i, (x, y) ->
                if (i == 0) { path.moveTo(px(x), py(y)); fill.moveTo(px(x), bottom); fill.lineTo(px(x), py(y)) }
                else { path.lineTo(px(x), py(y)); fill.lineTo(px(x), py(y)) }
            }
            fill.lineTo(px(maxX), bottom); fill.close()
            drawPath(fill, Brush.verticalGradient(listOf(Palace.Gold.copy(alpha = 0.28f), Color.Transparent), endY = bottom))
            drawPath(path, Palace.GoldHi, style = Stroke(2.dp.toPx()))
            drawLine(Palace.Fog, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
            // Your available pulls.
            val ax = px(available.coerceAtMost(maxX))
            drawLine(Palace.Silver, Offset(ax, 6.dp.toPx()), Offset(ax, bottom), 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            val l = measurer.measure("you: $available", markStyle)
            val gap = 4.dp.toPx()
            val lx = if (ax + gap + l.size.width <= size.width) ax + gap else (ax - gap - l.size.width).coerceAtLeast(0f)
            drawText(l, topLeft = Offset(lx, 0f))
            drawText(measurer.measure("0", labelStyle), topLeft = Offset(0f, bottom + 2.dp.toPx()))
            val end = measurer.measure("$maxX", labelStyle)
            drawText(end, topLeft = Offset(size.width - end.size.width, bottom + 2.dp.toPx()))
            probe?.let { (x, y) -> drawCircle(Palace.Ivory, 4.dp.toPx(), Offset(px(x), py(y))) }
        }
    }
}

/** Single-series bars with rounded tops; tap a bar to describe it. */
@Composable
fun BarChart(values: List<Int>, labels: List<String>, color: Color, describe: (Int) -> String) {
    var selected by remember(values) { mutableStateOf<Int?>(null) }
    val measurer = rememberTextMeasurer()
    val valueStyle = MaterialTheme.typography.labelMedium.copy(color = Palace.Ivory)
    val maxIndex = values.indices.maxByOrNull { values[it] } ?: -1
    Column(Modifier.fillMaxWidth()) {
        Text(selected?.let(describe) ?: "Tap a bar for details", style = MaterialTheme.typography.bodySmall,
            color = if (selected != null) Palace.Ivory else Palace.Mist)
        Canvas(
            Modifier.fillMaxWidth().height(130.dp).padding(top = 4.dp).pointerInput(values) {
                detectTapGestures { o ->
                    if (values.isEmpty()) return@detectTapGestures
                    val i = (o.x / (size.width.toFloat() / values.size)).toInt().coerceIn(0, values.lastIndex)
                    selected = if (selected == i) null else i
                }
            }
        ) {
            if (values.isEmpty()) return@Canvas
            val slot = size.width / values.size
            val plotH = size.height - 20.dp.toPx()
            val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
            val r = CornerRadius(4.dp.toPx())
            values.forEachIndexed { i, v ->
                val bw = (slot * 0.6f).coerceAtMost(26.dp.toPx())
                val x = slot * i + (slot - bw) / 2f
                val h = if (v == 0) 0f else (plotH * v / max).coerceAtLeast(3.dp.toPx())
                val top = size.height - h
                if (h > 0f) {
                    drawPath(Path().apply { addRoundRect(RoundRect(Rect(x, top, x + bw, size.height), topLeft = r, topRight = r)) },
                        if (selected == null || selected == i) color else color.copy(alpha = 0.4f))
                }
                if (v > 0 && (selected == i || (selected == null && i == maxIndex))) {
                    val l = measurer.measure("$v", valueStyle)
                    drawText(l, topLeft = Offset(x + bw / 2f - l.size.width / 2f, top - l.size.height - 2.dp.toPx()))
                }
            }
            drawLine(Palace.Line, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            labels.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = Palace.Mist, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f)) }
        }
    }
}

