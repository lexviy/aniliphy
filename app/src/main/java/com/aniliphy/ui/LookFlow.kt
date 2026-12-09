package com.aniliphy.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/*
 * The second round of motion, each the look's way (the approved preview, motion2.html): the wait before the next
 * episode, the skip button running out, the time while dragging the seek bar, zooming into a page, numbers changing,
 * the score marks, things loading, switches, errors, the TV focus, download progress and the inbox count. Every one
 * falls back to the plain version with the look's animations off.
 */

private val KANJI = listOf("〇", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")

/** A number written the Bunko way, 119 as 百十九. */
internal fun kanjiNumber(n: Int): String {
    if (n !in 0..999) return n.toString()
    if (n == 0) return KANJI[0]
    val h = n / 100
    val t = n % 100 / 10
    val o = n % 10
    return (if (h > 0) (if (h > 1) KANJI[h] else "") + "百" else "") +
        (if (t > 0) (if (t > 1) KANJI[t] else "") + "十" else "") +
        (if (o > 0) KANJI[o] else "")
}

// ——— 2 · The wait before the next episode ——————————————————————————————————————————————————————————————————————————

/** The box shown while the next episode counts down, with the look's big number on top of [content]. */
@Composable
internal fun LookCountdownBox(left: Int, total: Int, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val theme = LocalAppTheme.current
    val style = Look.style
    val plain = !entrancesOn
    val shell = when {
        plain || style == UiStyle.Modern -> Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.75f))
        style == UiStyle.Tankobon -> Modifier.clip(CutCornerShape(bottomEnd = 18.dp)).background(theme.ink).padding(3.dp).clip(CutCornerShape(bottomEnd = 16.dp)).background(Color(0xE6000000))
        style == UiStyle.Jrpg -> Modifier.rpgWindow(theme).background(Color(0xE60E1446))
        style == UiStyle.Eki -> Modifier.clip(RoundedCornerShape(8.dp)).background(EkiBoard)
        style == UiStyle.Konbini -> Modifier.background(theme.paper)
        style == UiStyle.Glass -> Modifier.clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = 0.45f)).border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
        style == UiStyle.Genga -> Modifier.background(Color(0xFFFBFAF3)).border(1.5.dp, Color(0xFF111111))
        else -> Modifier.clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.78f))
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.lookOpen().then(shell).padding(20.dp),
    ) {
        if (!plain) key(left) { CountdownNumber(left, total, style, theme) }
        content()
    }
}

@Composable
private fun CountdownNumber(left: Int, total: Int, style: UiStyle, theme: AppTheme) {
    val pop = Modifier.lookOpen(slower = 0.6f)
    val white = Color.White
    when (style) {
        UiStyle.Tankobon -> BasicText("$left", style = TitleStyle(color = white, fontSize = 46.sp), modifier = pop)
        UiStyle.Modern, UiStyle.Glass -> Box(contentAlignment = Alignment.Center, modifier = Modifier.size(76.dp)) {
            val sweep = if (total > 0) left / total.toFloat() else 0f
            Canvas(Modifier.matchParentSize()) {
                drawCircle(white.copy(alpha = 0.2f), style = Stroke(5.dp.toPx()))
                drawArc(
                    if (style == UiStyle.Glass) theme.accent else theme.primary, -90f, 360f * sweep, false,
                    topLeft = Offset(2.5.dp.toPx(), 2.5.dp.toPx()), size = Size(size.width - 5.dp.toPx(), size.height - 5.dp.toPx()),
                    style = Stroke(5.dp.toPx()),
                )
            }
            BasicText("$left", style = TitleStyle(color = white, fontSize = 30.sp))
        }
        UiStyle.Genga -> BasicText(
            "${left * 24} fr",
            style = TextStyle(color = theme.pencil, fontSize = 30.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold),
            modifier = pop,
        )
        UiStyle.Bunko -> BasicText(kanjiNumber(left), style = TitleStyle(color = white, fontSize = 36.sp), modifier = pop)
        UiStyle.Shinya -> Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color(0xFF222222))
                drawCircle(white, style = Stroke(2.dp.toPx()))
                drawLine(white, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
                drawLine(white, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.dp.toPx())
            }
            BasicText("$left", style = NumberStyle(color = white, fontSize = 40.sp))
        }
        UiStyle.Jrpg -> Column(Modifier.width(180.dp)) {
            Row {
                BasicText("NEXT EP", style = NumberStyle(color = theme.foreground, fontSize = 13.sp), modifier = Modifier.weight(1f))
                BasicText("$left/$total", style = NumberStyle(color = theme.foreground, fontSize = 13.sp))
            }
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(9.dp).border(1.dp, theme.foreground)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(if (total > 0) left / total.toFloat() else 0f).background(if (left * 2 > total) theme.success else theme.error))
            }
        }
        UiStyle.Eki -> BasicText(flapping("00:%02d".format(left), "countdown"), style = NumberStyle(color = EkiFlap, fontSize = 32.sp, bold = true))
        UiStyle.Konbini -> BasicText("00:%02d".format(left), style = NumberStyle(color = theme.paperInk, fontSize = 30.sp, bold = true), modifier = pop)
        UiStyle.Stamp -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val stamped = (total - left).coerceIn(0, total)
            for (i in 1..total.coerceAtMost(8)) {
                if (i <= stamped) StampMark("済", theme.pencil, 32.dp, tilt = -10f)
                else Box(Modifier.size(32.dp).border(2.dp, white.copy(alpha = 0.4f), CircleShape))
            }
        }
    }
}

/** Text colour inside [LookCountdownBox] for the look (dark on the paper ones). */
@Composable
internal fun countdownInk(): Color = when {
    !entrancesOn -> Color.White
    Look.style == UiStyle.Konbini -> LocalAppTheme.current.paperInk
    Look.style == UiStyle.Genga -> Color(0xFF111111)
    Look.style == UiStyle.Jrpg -> LocalAppTheme.current.foreground
    else -> Color.White
}

// ——— 3 · The skip button running out ———————————————————————————————————————————————————————————————————————————————

/** "Skip intro" with the look's fill emptying as the segment runs out ([left] from 1 to 0). */
@Composable
internal fun LookSkipButton(text: String, left: Float, onClick: () -> Unit, modifier: Modifier) {
    if (!entrancesOn) {
        PillButton(text, onClick = onClick, modifier = modifier)
        return
    }
    val theme = LocalAppTheme.current
    val style = Look.style
    val f = left.coerceIn(0f, 1f)
    val (bg, fg, shape) = when (style) {
        UiStyle.Tankobon -> Triple(Color.White, Color(0xFF111111), CutCornerShape(bottomEnd = 10.dp))
        UiStyle.Modern -> Triple(Color.White.copy(alpha = 0.92f), Color(0xFF111111), CircleShape)
        UiStyle.Genga -> Triple(Color(0xFFFBFAF3), Color(0xFF111111), RoundedCornerShape(0.dp))
        UiStyle.Bunko -> Triple(theme.accent, Color(0xFF111111), RoundedCornerShape(0.dp))
        UiStyle.Shinya -> Triple(theme.error, Color.White, RoundedCornerShape(0.dp))
        UiStyle.Jrpg -> Triple(Color(0xE60E1446), Color.White, RoundedCornerShape(8.dp))
        UiStyle.Eki -> Triple(EkiBoard, EkiFlap, RoundedCornerShape(6.dp))
        UiStyle.Konbini -> Triple(theme.paper, theme.paperInk, RoundedCornerShape(0.dp))
        UiStyle.Stamp -> Triple(Color.White.copy(alpha = 0.92f), theme.pencil, CircleShape)
        UiStyle.Glass -> Triple(Color.White.copy(alpha = 0.18f), Color.White, RoundedCornerShape(16.dp))
    }
    val fill = when (style) {
        UiStyle.Jrpg -> theme.success
        UiStyle.Eki -> EkiFlap
        UiStyle.Genga -> theme.pencil
        UiStyle.Stamp -> theme.pencil.copy(alpha = 0.2f)
        UiStyle.Modern -> theme.primary
        UiStyle.Glass -> theme.accent
        else -> fg.copy(alpha = 0.25f)
    }
    val bar = style in setOf(UiStyle.Modern, UiStyle.Genga, UiStyle.Jrpg, UiStyle.Eki)
    val label = when (style) {
        UiStyle.Eki -> flapping(text.uppercase(), "skip")
        UiStyle.Jrpg -> "▶ $text"
        else -> text
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .lookOpen()
            .clip(shape)
            .background(bg)
            .then(if (style == UiStyle.Tankobon) Modifier.border(3.dp, Color(0xFF111111), shape) else if (style == UiStyle.Stamp) Modifier.border(2.dp, theme.pencil, shape) else Modifier)
            .drawBehind {
                // Konbini counts down in steps, like a printer.
                val shown = if (style == UiStyle.Konbini) kotlin.math.ceil(f * 12f) / 12f else f
                if (bar) {
                    drawRect(fill, Offset(0f, size.height - 3.dp.toPx()), Size(size.width * shown, 3.dp.toPx()))
                } else {
                    drawRect(fill, size = Size(size.width * shown, size.height))
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
    ) {
        BasicText(label, style = TitleStyle(color = fg, fontSize = 14.sp))
    }
}

// ——— 4 · The time while dragging the seek bar ——————————————————————————————————————————————————————————————————————

/** The bubble over the seek bar's thumb while dragging, in the look's frame. */
@Composable
internal fun LookScrubBubble(ms: Long, modifier: Modifier) {
    val theme = LocalAppTheme.current
    val style = if (entrancesOn) Look.style else UiStyle.Modern
    val seconds = (ms / 1000).toInt()
    val text = when (style) {
        UiStyle.Genga -> "fr ${seconds * 24}"
        UiStyle.Bunko -> "${seconds / 60}分${seconds % 60}秒"
        else -> clock(ms)
    }
    val (bg, fg) = when (style) {
        UiStyle.Eki -> EkiBoard to EkiFlap
        UiStyle.Konbini -> theme.paper to theme.paperInk
        UiStyle.Genga -> Color(0xFFFBFAF3) to theme.pencil
        UiStyle.Tankobon -> Color.White to Color(0xFF111111)
        UiStyle.Shinya -> Color.Black to Color(0xFF33FF33)
        UiStyle.Bunko -> theme.accent to Color(0xFF111111)
        UiStyle.Stamp -> Color.White to theme.pencil
        else -> Color.Black.copy(alpha = 0.7f) to Color.White
    }
    val shape = when (style) {
        UiStyle.Tankobon -> CutCornerShape(bottomEnd = 8.dp)
        UiStyle.Modern, UiStyle.Glass, UiStyle.Stamp -> CircleShape
        UiStyle.Jrpg, UiStyle.Eki -> RoundedCornerShape(6.dp)
        else -> RoundedCornerShape(0.dp)
    }
    BasicText(
        text,
        style = NumberStyle(color = fg, fontSize = 13.sp, bold = true),
        modifier = modifier
            .lookOpen(slower = 0.6f)
            .clip(shape)
            .background(bg)
            .then(
                when (style) {
                    UiStyle.Tankobon -> Modifier.border(2.dp, Color(0xFF111111), shape)
                    UiStyle.Jrpg -> Modifier.rpgWindow(theme, 6.dp)
                    UiStyle.Stamp -> Modifier.border(2.dp, theme.pencil, shape)
                    UiStyle.Glass -> Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                    else -> Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** Places [LookScrubBubble] over a seek bar [width] px wide at [fraction]. */
@Composable
internal fun BoxScope.ScrubBubbleAt(fraction: Float, width: Int, ms: Long) {
    // A popup, so the reader bar's frame (clipped in the floating looks) doesn't cut it off.
    var w by remember { mutableStateOf(0) }
    val up = with(androidx.compose.ui.platform.LocalDensity.current) { 40.dp.roundToPx() }
    val x = (fraction.coerceIn(0f, 1f) * width - w / 2f).roundToInt().coerceIn(0, (width - w).coerceAtLeast(0))
    androidx.compose.ui.window.Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(x, -up),
        properties = androidx.compose.ui.window.PopupProperties(focusable = false, clippingEnabled = false),
    ) {
        Box(Modifier.onSizeChanged { w = it.width }) { LookScrubBubble(ms, Modifier) }
    }
}

// ——— 5 · Zooming into a page ——————————————————————————————————————————————————————————————————————————————————————

/** The look's mark where a page was double-tapped to zoom in. [tick] changes on every zoom in. */
@Composable
internal fun BoxScope.LookZoomMark(at: Offset?, tick: Int) {
    if (at == null || tick == 0 || !entrancesOn) return
    key(tick) {
        val theme = LocalAppTheme.current
        val style = Look.style
        val t = remember { Animatable(0f) }
        LaunchedEffect(Unit) { t.animateTo(1f, tween(Motion.ms(520), easing = LinearEasing)) }
        val measurer = rememberTextMeasurer()
        if (t.value < 1f) Canvas(Modifier.matchParentSize()) {
            val p = t.value
            val a = 1f - p
            when (style) {
                UiStyle.Tankobon -> for (i in 0 until 24) {
                    val ang = i * Math.PI * 2 / 24
                    val r0 = 60.dp.toPx() + 90.dp.toPx() * p
                    val r1 = r0 + 70.dp.toPx()
                    drawLine(theme.ink.copy(alpha = a), at + Offset((kotlin.math.cos(ang) * r0).toFloat(), (kotlin.math.sin(ang) * r0).toFloat()), at + Offset((kotlin.math.cos(ang) * r1).toFloat(), (kotlin.math.sin(ang) * r1).toFloat()), (if (i % 2 == 0) 3f else 1.5f).dp.toPx())
                }
                UiStyle.Genga -> drawRect(theme.pencil.copy(alpha = a), at - Offset(70.dp.toPx(), 50.dp.toPx()), Size(140.dp.toPx(), 100.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                UiStyle.Shinya -> {
                    var y = 0f
                    while (y < size.height) { drawRect(Color.White.copy(alpha = 0.2f * a), Offset(0f, y), Size(size.width, 2.dp.toPx())); y += 5.dp.toPx() }
                }
                UiStyle.Jrpg -> if ((p * 6).toInt() % 2 == 0) {
                    val l = measurer.measure("✚", NumberStyle(color = theme.accent, fontSize = 22.sp))
                    drawText(l, topLeft = at - Offset(l.size.width / 2f, l.size.height / 2f))
                }
                UiStyle.Eki -> drawCircle(EkiFlap.copy(alpha = a), 60.dp.toPx(), at, style = Stroke(3.dp.toPx()))
                UiStyle.Konbini -> drawRect(Color.Red.copy(alpha = 0.8f * a), Offset(0f, size.height * p), Size(size.width, 3.dp.toPx()))
                UiStyle.Stamp -> {
                    drawCircle(theme.pencil.copy(alpha = a), 40.dp.toPx() * (1.4f - 0.4f * kotlin.math.min(1f, p * 3)), at, style = Stroke(3.dp.toPx()))
                    val l = measurer.measure("拡", TextStyle(color = theme.pencil, fontSize = 24.sp, fontFamily = YujiSyuku))
                    drawText(l, topLeft = at - Offset(l.size.width / 2f, l.size.height / 2f), alpha = a)
                }
                UiStyle.Glass -> drawCircle(Color.White.copy(alpha = 0.6f * a), 90.dp.toPx(), at, style = Stroke(1.5.dp.toPx()))
                UiStyle.Bunko -> drawRect(Color.Black.copy(alpha = 0.25f * a))
                UiStyle.Modern -> Unit
            }
        }
    }
}

// ——— 7 · A number changing ———————————————————————————————————————————————————————————————————————————————————————

/** [text] that changes the look's way (a pop, a flap, a stamp...) when it changes, not when it first shows. */
@Composable
internal fun LookNumber(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    var first by remember { mutableStateOf(text) }
    if (!entrancesOn || text == first) {
        BasicText(text, style = style, modifier = modifier)
        return
    }
    key(text) {
        val shown = if (Look.style == UiStyle.Eki) flapping(text, null) else text
        BasicText(shown, style = style, modifier = modifier.lookOpen(slower = 0.8f))
    }
}

// ——— 10 · Score marks —————————————————————————————————————————————————————————————————————————————————————————————

/** Five marks for a score out of 10, two points each, drawn and set the look's way. */
@Composable
internal fun LookScoreMarks(score: Float, onScore: (Int) -> Unit) {
    val theme = LocalAppTheme.current
    val style = Look.style
    val lit = (score / 2f).roundToInt().coerceIn(0, 5)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp).semantics { contentDescription = "Score ${lit * 2} out of 10" }) {
        for (i in 1..5) {
            val on = i <= lit
            val glyph = when (style) {
                UiStyle.Bunko -> KANJI[i * 2]
                UiStyle.Genga -> "○"
                UiStyle.Shinya -> "▮"
                UiStyle.Jrpg -> "♥"
                UiStyle.Eki -> "●"
                UiStyle.Konbini -> "█"
                UiStyle.Stamp -> "印"
                else -> "★"
            }
            val color = when (style) {
                UiStyle.Genga, UiStyle.Stamp, UiStyle.Jrpg -> theme.pencil
                UiStyle.Eki -> EkiFlap
                UiStyle.Shinya -> Color(0xFF33FF33)
                else -> theme.foreground
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onScore(if (lit == i) 0 else i * 2) },
            ) {
                key(on) {
                    BasicText(
                        glyph,
                        style = TextStyle(color = color.copy(alpha = if (on) 1f else 0.25f), fontSize = if (style == UiStyle.Bunko || style == UiStyle.Stamp) 18.sp else 24.sp, fontFamily = if (style == UiStyle.Stamp) YujiSyuku else null),
                        modifier = if (on && entrancesOn) Modifier.lookOpen(slower = 0.7f) else Modifier,
                    )
                }
            }
        }
    }
}

// ——— 11 · Loading ————————————————————————————————————————————————————————————————————————————————————————————————

/** A wait with words ("Searching...", "Updating AniList..."), with the look's moving mark in front. */
@Composable
internal fun LookBusy(text: String, modifier: Modifier = Modifier) {
    if (!LookPrefs.uiMotion) {
        Hint(text, modifier)
        return
    }
    val theme = LocalAppTheme.current
    val style = Look.style
    val t = rememberLoop(Motion.ms(1200))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.padding(start = 20.dp)) {
        Canvas(Modifier.size(22.dp)) {
            val c = center
            val r = size.minDimension / 2
            when (style) {
                UiStyle.Tankobon -> for (i in 0 until 8) {
                    if ((t * 8).toInt() % 8 == i) continue
                    val a = i * Math.PI / 4
                    drawLine(theme.ink, c + Offset((kotlin.math.cos(a) * r * 0.4f).toFloat(), (kotlin.math.sin(a) * r * 0.4f).toFloat()), c + Offset((kotlin.math.cos(a) * r).toFloat(), (kotlin.math.sin(a) * r).toFloat()), 2.dp.toPx())
                }
                UiStyle.Genga -> drawArc(theme.pencil, kotlin.math.floor(t * 12) * 30f, 250f, false, style = Stroke(2.dp.toPx()))
                UiStyle.Bunko, UiStyle.Jrpg -> for (i in 0 until 3) {
                    val on = (t * 3).toInt() % 3 >= i
                    drawRect(theme.foreground.copy(alpha = if (on) 1f else 0.25f), Offset(i * r * 0.75f, c.y - 2.dp.toPx()), Size(4.dp.toPx(), 4.dp.toPx()))
                }
                UiStyle.Shinya -> {
                    val rnd = java.util.Random((t * 20).toInt().toLong())
                    var y = 0f
                    while (y < size.height) { var x = 0f; while (x < size.width) { drawRect(theme.foreground.copy(alpha = rnd.nextFloat()), Offset(x, y), Size(3f, 3f)); x += 3f }; y += 3f }
                }
                UiStyle.Eki -> drawRoundRect(EkiFlap.copy(alpha = if (t < 0.5f) 1f else 0.3f), cornerRadius = CornerRadius(3.dp.toPx()))
                UiStyle.Konbini -> drawRect(theme.foreground, size = Size(size.width, size.height * t))
                UiStyle.Stamp -> drawCircle(theme.pencil, r * (0.7f + 0.3f * kotlin.math.abs(kotlin.math.sin(t * Math.PI.toFloat()))), style = Stroke(2.dp.toPx()))
                UiStyle.Glass -> drawCircle(Brush.sweepGradient(listOf(theme.primary, theme.accent, theme.primary)), r, alpha = 0.6f + 0.4f * t)
                UiStyle.Modern -> drawArc(theme.primary, t * 360f, 270f, false, style = Stroke(2.5.dp.toPx()))
            }
        }
        Hint(text)
    }
}

/** A 0 to 1 value that loops every [ms]. */
@Composable
private fun rememberLoop(ms: Int): Float {
    val loop = androidx.compose.animation.core.rememberInfiniteTransition(label = "busy")
    val v by loop.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(ms, easing = LinearEasing)), label = "busy")
    return v
}

// ——— 12 · Switches —————————————————————————————————————————————————————————————————————————————————————————————————

/** A switch the look's way: ON!/OFF in ink, a pencil tick, 有/無, ON AIR, a menu cursor, a flap, [X], a stamp. */
@Composable
internal fun LookSwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean) {
    val theme = LocalAppTheme.current
    val style = Look.style
    if (!entrancesOn || style == UiStyle.Modern || style == UiStyle.Glass) {
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = theme.background,
                checkedTrackColor = if (style == UiStyle.Glass) theme.accent else theme.primary,
                checkedBorderColor = if (style == UiStyle.Glass) theme.accent else theme.primary,
                uncheckedThumbColor = theme.foreground.copy(alpha = 0.7f),
                uncheckedTrackColor = theme.surface,
                uncheckedBorderColor = theme.panel,
            ),
        )
        return
    }
    val alpha = if (enabled) 1f else 0.4f
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(RoundedCornerShape(4.dp))
            .toggleable(value = checked, enabled = enabled, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange)
            .padding(4.dp),
    ) {
        key(checked) {
            val pop = Modifier.lookOpen(slower = 0.6f)
            when (style) {
                UiStyle.Tankobon -> BasicText(
                    if (checked) "ON!" else "OFF",
                    style = TitleStyle(color = if (checked) theme.background else theme.foreground, fontSize = 13.sp),
                    modifier = pop.border(3.dp, theme.ink).background(if (checked) theme.ink else Color.Transparent).padding(horizontal = 8.dp, vertical = 2.dp),
                )
                UiStyle.Genga -> Box(pop.size(26.dp).border(1.5.dp, theme.foreground), contentAlignment = Alignment.Center) {
                    if (checked) BasicText("✓", style = TextStyle(color = theme.pencil, fontSize = 20.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold))
                }
                UiStyle.Bunko -> BasicText(
                    if (checked) "有" else "無",
                    style = TitleStyle(color = if (checked) Color(0xFF111111) else theme.foreground, fontSize = 16.sp),
                    modifier = pop.border(1.dp, theme.foreground).background(if (checked) theme.accent else Color.Transparent).padding(horizontal = 7.dp, vertical = 1.dp),
                )
                UiStyle.Shinya -> BasicText(
                    if (checked) "ON AIR" else "OFF",
                    style = NumberStyle(color = if (checked) Color.White else theme.foreground.copy(alpha = 0.5f), fontSize = 13.sp),
                    modifier = pop.border(2.dp, if (checked) theme.error else theme.foreground.copy(alpha = 0.3f)).background(if (checked) theme.error else Color.Transparent).padding(horizontal = 7.dp, vertical = 1.dp),
                )
                UiStyle.Jrpg -> Row(pop) {
                    BasicText((if (checked) "▶" else "  ") + "ON ", style = NumberStyle(color = theme.foreground.copy(alpha = if (checked) 1f else 0.4f), fontSize = 13.sp))
                    BasicText((if (checked) "  " else "▶") + "OFF", style = NumberStyle(color = theme.foreground.copy(alpha = if (checked) 0.4f else 1f), fontSize = 13.sp))
                }
                UiStyle.Eki -> BasicText(
                    flapping(if (checked) " ON" else "OFF", null),
                    style = NumberStyle(color = EkiFlap, fontSize = 13.sp, bold = true),
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(EkiBoard).padding(horizontal = 8.dp, vertical = 3.dp),
                )
                UiStyle.Konbini -> BasicText(if (checked) "[X]" else "[ ]", style = NumberStyle(color = theme.foreground, fontSize = 15.sp, bold = true), modifier = pop)
                UiStyle.Stamp -> Box(Modifier.size(34.dp).border(2.dp, theme.foreground.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
                    if (checked) Box(pop) { StampMark("可", theme.pencil, 34.dp, tilt = -10f) }
                }
                else -> Unit
            }
        }
    }
}

// ——— 14 · Errors ——————————————————————————————————————————————————————————————————————————————————————————————————

/** The look's heading over an error: 圏外, NG, 休刊, colour bars, GAME OVER, a suspended service, ERROR E-01, 不在. */
@Composable
internal fun LookErrorMark() {
    if (!entrancesOn) return
    val theme = LocalAppTheme.current
    val m = Modifier.lookOpen().padding(bottom = 6.dp)
    when (Look.style) {
        UiStyle.Tankobon -> BasicText("圏外", style = TitleStyle(color = theme.foreground, fontSize = 26.sp), modifier = m)
        UiStyle.Genga -> BasicText("NG", style = TextStyle(color = theme.pencil, fontSize = 28.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold), modifier = m.rotate(-6f))
        UiStyle.Bunko -> BasicText("休刊", style = TitleStyle(color = theme.foreground, fontSize = 22.sp).copy(letterSpacing = 6.sp), modifier = m)
        UiStyle.Shinya -> Row(m.height(14.dp).width(140.dp)) {
            listOf(0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0).forEach {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(it)))
            }
        }
        UiStyle.Jrpg -> BasicText("GAME OVER", style = NumberStyle(color = theme.error, fontSize = 22.sp), modifier = m)
        UiStyle.Eki -> BasicText(flapping("SERVICE SUSPENDED", "error"), style = NumberStyle(color = EkiFlap, fontSize = 14.sp, bold = true), modifier = m.clip(RoundedCornerShape(4.dp)).background(EkiBoard).padding(horizontal = 8.dp, vertical = 4.dp))
        UiStyle.Konbini -> BasicText("** ERROR E-01 **", style = NumberStyle(color = theme.foreground, fontSize = 13.sp, bold = true), modifier = m)
        UiStyle.Stamp -> Box(m) { StampMark("不在", theme.pencil, 56.dp, tilt = -10f) }
        UiStyle.Glass, UiStyle.Modern -> Unit
    }
}

// ——— 16 · TV focus ————————————————————————————————————————————————————————————————————————————————————————————————

/** The look's frame round a card that has the remote's or keyboard's focus. */
internal fun Modifier.lookFocusRing(): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val p = remember { Animatable(0f) }
    LaunchedEffect(focused) {
        if (focused) {
            p.snapTo(0f)
            val (ms, easing) = enterTiming(Look.spec.motion)
            p.animateTo(1f, tween(Motion.ms(ms), easing = easing))
        } else {
            p.snapTo(0f)
        }
    }
    val theme = LocalAppTheme.current
    val style = Look.style
    this
        .onFocusChanged { focused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (!focused) return@drawWithContent
            val v = if (entrancesOn) p.value else 1f
            val w = 3.dp.toPx()
            when (style) {
                UiStyle.Tankobon -> drawRect(theme.ink, style = Stroke(w * 1.4f), alpha = v)
                UiStyle.Modern -> drawRoundRect(theme.primary, cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(w), alpha = v)
                UiStyle.Genga -> drawRect(theme.pencil, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))), alpha = v)
                UiStyle.Bunko -> drawRect(theme.error, size = Size(size.width * v, 5.dp.toPx()))
                UiStyle.Shinya -> drawRect(Color.White, style = Stroke(w), alpha = if (v < 0.5f) 1f else v)
                UiStyle.Jrpg -> drawRoundRect(theme.foreground, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(w), alpha = if (v < 1f) kotlin.math.floor(v * 3) / 3 else 1f)
                UiStyle.Eki -> drawRoundRect(EkiFlap, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(w), alpha = v)
                UiStyle.Konbini -> drawRect(Color.Red, Offset(0f, size.height * (1f - v)), Size(size.width, 2.dp.toPx()))
                UiStyle.Stamp -> drawRoundRect(theme.pencil, cornerRadius = CornerRadius(size.minDimension / 2), style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))), alpha = v)
                UiStyle.Glass -> drawRoundRect(theme.accent, cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(w), alpha = v)
            }
        }
}

// ——— 17 · Download progress ——————————————————————————————————————————————————————————————————————————————————————

/** A download's progress, the look's way: screentone, pencil cells, pages, REC, ATB, a train between stations... */
@Composable
internal fun LookProgress(fraction: Float, modifier: Modifier = Modifier) {
    val theme = LocalAppTheme.current
    val style = if (entrancesOn) Look.style else UiStyle.Modern
    val f = fraction.coerceIn(0f, 1f)
    val pct = (f * 100).roundToInt()
    when (style) {
        UiStyle.Bunko -> BasicText("${KANJI[(pct / 10).coerceIn(0, 10)]}割", style = TitleStyle(color = theme.foreground, fontSize = 13.sp), modifier = modifier)
        UiStyle.Shinya -> BasicText("● REC  $pct%", style = NumberStyle(color = theme.error, fontSize = 13.sp), modifier = modifier)
        UiStyle.Konbini -> BasicText("#".repeat(pct / 10) + ".".repeat(10 - pct / 10) + " $pct%", style = NumberStyle(color = theme.foreground, fontSize = 12.sp), modifier = modifier)
        UiStyle.Stamp -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0 until 5) {
                val on = i < (f * 5).toInt()
                Box(Modifier.size(20.dp).border(2.dp, if (on) theme.pencil else theme.foreground.copy(alpha = 0.3f), CircleShape), contentAlignment = Alignment.Center) {
                    if (on) BasicText("済", style = TextStyle(color = theme.pencil, fontSize = 10.sp, fontFamily = YujiSyuku))
                }
            }
        }
        else -> Canvas(modifier.fillMaxWidth().height(if (style == UiStyle.Eki) 18.dp else 10.dp)) {
            val h = size.height
            when (style) {
                UiStyle.Tankobon -> {
                    drawRect(theme.ink, style = Stroke(2.dp.toPx()))
                    val step = 5.dp.toPx()
                    var x = step / 2
                    while (x < size.width * f) { var y = step / 2; while (y < h) { drawCircle(theme.ink, 1.2.dp.toPx(), Offset(x, y)); y += step }; x += step }
                }
                UiStyle.Genga -> {
                    val cells = 12
                    val cw = size.width / cells
                    for (i in 0 until cells) {
                        if (i < f * cells) drawRect(theme.pencil.copy(alpha = 0.6f), Offset(i * cw, 0f), Size(cw - 2f, h))
                        drawRect(theme.foreground, Offset(i * cw, 0f), Size(cw - 2f, h), style = Stroke(1f))
                    }
                }
                UiStyle.Jrpg -> {
                    drawRect(theme.foreground, style = Stroke(1.dp.toPx()))
                    drawRect(if (f >= 1f) Color(0xFFFFD166) else theme.success, size = Size(size.width * f, h))
                }
                UiStyle.Eki -> {
                    val y = h / 2
                    drawLine(Color(0xFF555555), Offset(0f, y), Offset(size.width, y), 3.dp.toPx())
                    for (s in listOf(0f, 0.33f, 0.66f, 1f)) drawCircle(if (f >= s) EkiFlap else Color(0xFF333333), 5.dp.toPx(), Offset(s * size.width, y))
                    drawRoundRect(theme.foreground, Offset(size.width * f - 9.dp.toPx(), y - 6.dp.toPx()), Size(18.dp.toPx(), 12.dp.toPx()), CornerRadius(3.dp.toPx()))
                }
                UiStyle.Glass -> {
                    drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = CornerRadius(h / 2))
                    drawRoundRect(Brush.horizontalGradient(listOf(theme.primary, theme.accent)), size = Size(size.width * f, h), cornerRadius = CornerRadius(h / 2))
                }
                else -> {
                    drawRoundRect(theme.foreground.copy(alpha = 0.2f), cornerRadius = CornerRadius(h / 2))
                    drawRoundRect(theme.primary, size = Size(size.width * f, h), cornerRadius = CornerRadius(h / 2))
                }
            }
        }
    }
}

// ——— 15 · The inbox count ——————————————————————————————————————————————————————————————————————————————————————

/** The number of unread notifications on a tab, the look's way, landing anew each time it changes. */
@Composable
internal fun BoxScope.LookCountBadge(count: Int) {
    if (count <= 0) return
    val theme = LocalAppTheme.current
    val style = Look.style
    val text = when (style) {
        UiStyle.Bunko -> kanjiNumber(count.coerceAtMost(99))
        UiStyle.Eki -> "%02d".format(count.coerceAtMost(99))
        UiStyle.Konbini -> "¥$count"
        else -> if (count > 99) "99+" else "$count"
    }
    val (bg, fg) = when (style) {
        UiStyle.Tankobon -> Color.White to Color(0xFF111111)
        UiStyle.Eki -> EkiBoard to EkiFlap
        UiStyle.Konbini -> theme.paper to theme.paperInk
        UiStyle.Genga, UiStyle.Stamp -> Color.White to theme.pencil
        UiStyle.Bunko -> theme.accent to Color(0xFF111111)
        else -> theme.error to Color.White
    }
    val shape = when (style) {
        UiStyle.Tankobon, UiStyle.Bunko, UiStyle.Konbini, UiStyle.Shinya -> RoundedCornerShape(0.dp)
        UiStyle.Eki, UiStyle.Jrpg -> RoundedCornerShape(4.dp)
        else -> CircleShape
    }
    key(count) {
        BasicText(
            text,
            style = NumberStyle(color = fg, fontSize = 9.sp, bold = true),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 8.dp, y = (-4).dp)
                .then(if (entrancesOn) Modifier.lookOpen(slower = 0.7f) else Modifier)
                .clip(shape)
                .background(bg)
                .then(if (style == UiStyle.Tankobon || style == UiStyle.Konbini) Modifier.border(1.5.dp, Color(0xFF111111), shape) else if (style == UiStyle.Genga || style == UiStyle.Stamp) Modifier.border(1.5.dp, theme.pencil, shape) else Modifier)
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

// ——— 1 · The end of a chapter ——————————————————————————————————————————————————————————————————————————————————————

/**
 * The look's heading at the end of a chapter, when the reader asks before going on (Next chapter: Ask first):
 * つづく, END OF SHEET, 完, 次回予告, CHAPTER CLEAR!, the next station, a receipt, a stamp.
 */
@Composable
internal fun LookChapterEndMark(done: String, next: String?, ink: Color) {
    if (!entrancesOn) return
    val theme = LocalAppTheme.current
    val m = Modifier.lookOpen()
    when (Look.style) {
        UiStyle.Tankobon -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = m.clip(CutCornerShape(bottomEnd = 16.dp)).background(theme.ink).padding(3.dp).clip(CutCornerShape(bottomEnd = 14.dp)).background(theme.surface).screentone(theme.rule).padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            BasicText("つづく", style = TitleStyle(color = theme.foreground, fontSize = 38.sp))
            BasicText("TO BE CONTINUED", style = NumberStyle(color = theme.foreground, fontSize = 11.sp))
        }
        UiStyle.Modern -> BasicText("$done done", style = TitleStyle(color = ink, fontSize = 20.sp), modifier = m)
        UiStyle.Genga -> Column(m.background(Color(0xFFFBFAF3)).border(1.5.dp, Color(0xFF111111)).padding(horizontal = 16.dp, vertical = 10.dp)) {
            BasicText("END OF SHEET · $done", style = NumberStyle(color = Color(0xFF111111), fontSize = 12.sp, bold = true))
            BasicText("OK! next →", style = TextStyle(color = theme.pencil, fontSize = 22.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold), modifier = Modifier.rotate(-4f))
        }
        UiStyle.Bunko -> Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
            "完".forEach { BasicText(it.toString(), style = TitleStyle(color = ink, fontSize = 40.sp)) }
            if (next != null) BasicText("次へ · $next", style = TitleStyle(color = Color(0xFF111111), fontSize = 13.sp), modifier = Modifier.padding(top = 8.dp).background(theme.accent).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        UiStyle.Shinya -> Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText("次回予告", style = TitleStyle(color = Color.White, fontSize = 22.sp).copy(letterSpacing = 5.sp), modifier = Modifier.background(theme.error).padding(horizontal = 16.dp, vertical = 6.dp))
            if (next != null) BasicText("NEXT · $next", style = NumberStyle(color = Color.White, fontSize = 13.sp), modifier = Modifier.background(Color.Black).padding(horizontal = 12.dp, vertical = 5.dp))
        }
        UiStyle.Jrpg -> Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText("CHAPTER CLEAR!", style = TitleStyle(color = Color(0xFFFFD166), fontSize = 24.sp).copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(3f, 3f))))
            BasicText("EXP +1 · $done", style = NumberStyle(color = theme.accent, fontSize = 14.sp), modifier = Modifier.padding(top = 6.dp).rpgWindow(theme).padding(horizontal = 12.dp, vertical = 6.dp))
        }
        UiStyle.Eki -> Column(m.clip(RoundedCornerShape(8.dp)).background(EkiBoard).padding(horizontal = 16.dp, vertical = 10.dp)) {
            BasicText("次は · NEXT", style = TitleStyle(color = Color(0xFFEEEEEE), fontSize = 12.sp))
            BasicText(flapping((next ?: "TERMINUS").uppercase().take(18), "chapter-end"), style = NumberStyle(color = EkiFlap, fontSize = 20.sp, bold = true))
        }
        UiStyle.Konbini -> Column(m.width(220.dp).background(theme.paper).padding(horizontal = 14.dp, vertical = 10.dp)) {
            val pi = theme.paperInk
            BasicText("ANILIPHY MART", style = NumberStyle(color = pi, fontSize = 12.sp, bold = true), modifier = Modifier.align(Alignment.CenterHorizontally))
            DashedRule(pi, Modifier.fillMaxWidth().padding(vertical = 5.dp))
            Row { BasicText(done.uppercase().take(16), style = NumberStyle(color = pi, fontSize = 12.sp), modifier = Modifier.weight(1f)); BasicText("DONE", style = NumberStyle(color = pi, fontSize = 12.sp)) }
            if (next != null) Row { BasicText("NEXT", style = NumberStyle(color = pi, fontSize = 12.sp, bold = true), modifier = Modifier.weight(1f)); BasicText(next.uppercase().take(12), style = NumberStyle(color = pi, fontSize = 12.sp, bold = true)) }
        }
        UiStyle.Stamp -> StampMark("済", theme.pencil, 84.dp, tilt = -10f, small = done.take(14))
        UiStyle.Glass -> BasicText("$done finished", style = TitleStyle(color = ink, fontSize = 18.sp), modifier = m.glass(theme, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 12.dp))
    }
}

// ——— 9 · Swiping to remove ———————————————————————————————————————————————————————————————————————————————————————

/**
 * Swipe a row to the left to remove it: the look's word shows underneath (削除!, NG ✕, VOID, 運休...) and, past the
 * line, [onRemove] runs (which still asks first, as before). The row springs back either way.
 */
internal fun Modifier.lookSwipeToRemove(onRemove: () -> Unit): Modifier = composed {
    val theme = LocalAppTheme.current
    val style = Look.style
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val dx = remember { Animatable(0f) }
    val measurer = rememberTextMeasurer()
    val word = when (style) {
        UiStyle.Tankobon -> "削除!"
        UiStyle.Genga -> "NG ✕"
        UiStyle.Bunko -> "取り下げ"
        UiStyle.Shinya -> "放送中止"
        UiStyle.Jrpg -> "Discard?"
        UiStyle.Eki -> "運休"
        UiStyle.Konbini -> "VOID"
        UiStyle.Stamp -> "削除"
        else -> "Remove"
    }
    val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 110.dp.toPx() }
    this
        .drawBehind {
            if (dx.value >= 0f) return@drawBehind
            val reveal = -dx.value
            drawRect(theme.error, Offset(size.width - reveal, 0f), Size(reveal, size.height))
            val l = measurer.measure(word, TitleStyle(color = Color.White, fontSize = 14.sp))
            drawText(l, topLeft = Offset(size.width - minOf(reveal, l.size.width + 40f) + 20f, (size.height - l.size.height) / 2), alpha = (reveal / threshold).coerceIn(0f, 1f))
        }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val past = dx.value < -threshold
                    scope.launch { dx.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.75f)) }
                    if (past) onRemove()
                },
                onDragCancel = { scope.launch { dx.animateTo(0f) } },
            ) { change, amount ->
                change.consume()
                scope.launch { dx.snapTo((dx.value + amount).coerceIn(-size.width * 0.6f, 0f)) }
            }
        }
        .graphicsLayer { translationX = dx.value }
}
