package com.casebook.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.casebook.ui.theme.Caption
import com.casebook.ui.theme.Palace
import kotlinx.coroutines.delay
import java.time.Instant

/** A rectangle with scooped (concave) corners, like a Victorian frame or a ticket. */
class ScallopShape(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }.coerceAtMost(minOf(size.width, size.height) / 3f)
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(r, 0f)
            lineTo(w - r, 0f)
            arcTo(Rect(w - r, -r, w + r, r), 180f, -90f, false)
            lineTo(w, h - r)
            arcTo(Rect(w - r, h - r, w + r, h + r), 270f, -90f, false)
            lineTo(r, h)
            arcTo(Rect(-r, h - r, r, h + r), 0f, -90f, false)
            lineTo(0f, r)
            arcTo(Rect(-r, -r, r, r), 90f, -90f, false)
            close()
        }
        return Outline.Generic(p)
    }
}

private val goldEdge = Brush.linearGradient(listOf(Palace.GoldHi, Palace.Gold, Palace.GoldDim, Palace.Gold))

/**
 * The basic panel: navy body, a gold outer edge and a faint inner hairline, with scooped corners.
 * [hero] makes it brighter and fully gilded for the one thing a screen is about.
 */
@Composable
fun GildedCard(
    modifier: Modifier = Modifier,
    hero: Boolean = false,
    accent: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val outer = ScallopShape(if (hero) 14.dp else 10.dp)
    val inner = ScallopShape(if (hero) 10.dp else 7.dp)
    val body = Brush.verticalGradient(
        if (hero) listOf(Palace.CobaltHi, Palace.Cobalt, Palace.Night) else listOf(Palace.Cobalt, Palace.Night)
    )
    Column(
        modifier
            .clip(outer)
            .background(body)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(if (hero) 1.5.dp else 1.dp, if (hero) goldEdge else Brush.linearGradient(listOf(Palace.GoldDim, Palace.Line, Palace.GoldDim)), outer)
            .padding(4.dp)
            .border(0.6.dp, (accent ?: Palace.Gold).copy(alpha = if (hero) 0.45f else 0.22f), inner)
            .padding(contentPadding - 4.dp),
        content = content,
    )
}

/** Thin gold rule with a diamond in the middle. */
@Composable
fun Ornament(modifier: Modifier = Modifier, color: Color = Palace.Gold) {
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val cy = size.height / 2; val cx = size.width / 2; val d = 4.dp.toPx(); val gap = 8.dp.toPx()
        drawLine(Brush.horizontalGradient(listOf(Color.Transparent, color)), Offset(0f, cy), Offset(cx - gap, cy), 1.dp.toPx())
        drawLine(Brush.horizontalGradient(listOf(color, Color.Transparent)), Offset(cx + gap, cy), Offset(size.width, cy), 1.dp.toPx())
        drawPath(Path().apply { moveTo(cx, cy - d); lineTo(cx + d, cy); lineTo(cx, cy + d); lineTo(cx - d, cy); close() }, color)
        drawCircle(color, 1.4.dp.toPx(), Offset(cx - gap + 1.dp.toPx(), cy))
        drawCircle(color, 1.4.dp.toPx(), Offset(cx + gap - 1.dp.toPx(), cy))
    }
}

/** Section heading: a small diamond, engraved capitals, and a hairline running to the edge. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(8.dp)) {
            val c = size.width / 2
            drawPath(Path().apply { moveTo(c, 0f); lineTo(size.width, c); lineTo(c, size.height); lineTo(0f, c); close() }, Palace.Gold)
        }
        Text(text.uppercase(), style = Caption, color = Palace.Gold, modifier = Modifier.padding(start = 8.dp, end = 10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Palace.GoldDim, Color.Transparent))))
        trailing?.invoke(this)
    }
}

/** Screen title block, with an optional back arrow. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = Palace.Gold) }
            Column(Modifier.weight(1f).padding(start = if (onBack == null) 4.dp else 0.dp)) {
                subtitle?.let { Text(it.uppercase(), style = Caption, color = Palace.Mist) }
                Text(title, style = MaterialTheme.typography.headlineLarge, color = Palace.Ivory)
            }
            trailing?.invoke(this)
        }
        Ornament(Modifier.padding(top = 4.dp))
    }
}

/** Small label chip. */
@Composable
fun Tag(text: String, color: Color = Palace.Silver, filled: Boolean = false) {
    Text(
        text, style = MaterialTheme.typography.labelSmall,
        color = if (filled) Palace.Ink else color, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(3.dp))
            .background(if (filled) color else color.copy(alpha = 0.12f))
            .border(0.6.dp, color.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** A round "wax seal" with a short label, for rarity marks. */
@Composable
fun Seal(text: String, color: Color, modifier: Modifier = Modifier, size: Dp = 34.dp) {
    Box(
        modifier.size(size).clip(CircleShape)
            .background(Brush.radialGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.55f))))
            .border(1.5.dp, color.copy(alpha = 0.9f), CircleShape)
            .padding(2.dp).border(0.6.dp, Palace.Ink.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelMedium, color = Palace.Ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

/** Gold rail used for pity and meters, with notches every [notchEvery] units of [max]. */
@Composable
fun Rail(value: Int, max: Int, modifier: Modifier = Modifier, color: Color = Palace.Gold, notchEvery: Int = 0) {
    val f = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palace.Ink).border(0.5.dp, Palace.Line, RoundedCornerShape(3.dp))) {
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color))))
        if (notchEvery > 0 && max > notchEvery) {
            Canvas(Modifier.matchParentSize()) {
                var i = notchEvery
                while (i < max) {
                    val x = size.width * i / max
                    drawLine(Palace.Ink.copy(alpha = 0.7f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    i += notchEvery
                }
            }
        }
    }
}

/** Horizontal row of single-choice pills. */
@Composable
fun PillRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        text, style = MaterialTheme.typography.labelLarge,
        color = if (selected) Palace.Ink else Palace.Silver, maxLines = 1,
        modifier = Modifier.clip(shape)
            .background(if (selected) Brush.verticalGradient(listOf(Palace.GoldHi, Palace.Gold)) else Brush.verticalGradient(listOf(Palace.Cobalt, Palace.Night)))
            .border(0.8.dp, if (selected) Palace.GoldHi else Palace.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** Digits-only field; reports 0 when empty. */
@Composable
fun NumberField(label: String, value: Int, modifier: Modifier = Modifier, maxDigits: Int = 7, onChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(if (value == 0) "" else value.toString()) }
    LaunchedEffect(value) { if ((text.toIntOrNull() ?: 0) != value) text = if (value == 0) "" else value.toString() }
    OutlinedTextField(
        value = text,
        onValueChange = { t -> val d = t.filter { it.isDigit() }.take(maxDigits); text = d; onChange(d.toIntOrNull() ?: 0) },
        label = { Text(label, maxLines = 1) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = fieldColors(),
    )
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Palace.Gold, unfocusedBorderColor = Palace.Line, focusedLabelColor = Palace.Gold,
    unfocusedLabelColor = Palace.Mist, cursorColor = Palace.Gold, focusedTextColor = Palace.Ivory, unfocusedTextColor = Palace.Ivory,
)

@Composable
fun SwitchRow(title: String, body: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palace.Ivory)
            body?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Palace.Mist) }
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(
            checkedTrackColor = Palace.GoldDim, checkedThumbColor = Palace.GoldHi, uncheckedTrackColor = Palace.Night, uncheckedThumbColor = Palace.Mist,
            uncheckedBorderColor = Palace.Line,
        ))
    }
}

/** Label over a value, used for stat rows. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color = Palace.Ivory, sub: String? = null) {
    Column(modifier) {
        Text(label.uppercase(), style = Caption, color = Palace.Mist, maxLines = 1)
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color, maxLines = 1)
        sub?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Palace.Mist, maxLines = 1) }
    }
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = Palace.Mist) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier)
}

@Composable
fun EmptyNote(title: String, body: String) {
    GildedCard(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palace.Ivory)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Palace.Mist, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun HGap(w: Dp) = Spacer(Modifier.width(w))

/** Current time, re-aligned to the wall-clock so every countdown ticks together. */
@Composable
fun rememberNow(periodMs: Long = 1_000): State<Instant> = produceState(Instant.now(), periodMs) {
    while (true) {
        delay(periodMs - System.currentTimeMillis() % periodMs)
        value = Instant.now()
    }
}
