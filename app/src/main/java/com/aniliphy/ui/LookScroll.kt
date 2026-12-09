package com.aniliphy.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.Modifier.Node
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/*
 * The scrolling extras, each the look's way (the approved preview, motion.html): the section you're in pinned at the
 * top of the Anime and Manga tabs, what you find when you pull past the end of a list, the trip back to the top when
 * you tap the tab you're on, and covers still loading.
 */

// ——— Tapping the tab you're on ——————————————————————————————————————————————————————————————————————————————————————

/** Counts taps on the tab already open, per tab, so its list can go back to the top. */
internal object TabReselect {
    private val ticks = mutableStateMapOf<Tab, Int>()

    fun fire(tab: Tab) {
        ticks[tab] = (ticks[tab] ?: 0) + 1
    }

    fun tick(tab: Tab): Int = ticks[tab] ?: 0
}

/** Takes [scrollToTop] back to the top when [tab] is tapped again, with the look's flourish over the list. */
@Composable
internal fun BoxScope.LookScrollToTop(tab: Tab, scrollToTop: suspend () -> Unit) {
    val tick = TabReselect.tick(tab)
    // Taps from before this list was shown (another visit to the tab) don't count.
    val start = androidx.compose.runtime.saveable.rememberSaveable { TabReselect.tick(tab) }
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        if (tick <= start) return@LaunchedEffect
        shown = tick
        scrollToTop()
        delay(Motion.ms(700).toLong())
        if (shown == tick) shown = 0
    }
    if (shown == 0 || !entrancesOn) return
    key(shown) { TopFlourish() }
}

@Composable
private fun BoxScope.TopFlourish() {
    val theme = LocalAppTheme.current
    val style = Look.spec.motion
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(Motion.ms(700), easing = LinearEasing)) }
    val fade = Modifier.graphicsLayer { alpha = 1f - (t.value - 0.6f).coerceAtLeast(0f) / 0.4f }
    when (style) {
        UiStyle.Tankobon -> Canvas(Modifier.matchParentSize().then(fade)) {
            // Vertical speed lines.
            var x = 0f
            while (x < size.width) {
                drawLine(theme.ink.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                x += 11.dp.toPx()
            }
        }
        UiStyle.Modern -> Unit
        UiStyle.Genga -> BasicText(
            "↑ frame 001",
            style = androidx.compose.ui.text.TextStyle(color = theme.pencil, fontSize = 26.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold),
            modifier = Modifier.align(Alignment.Center).then(fade),
        )
        UiStyle.Bunko -> BasicText(
            "目次",
            style = TitleStyle(color = theme.foreground, fontSize = 20.sp),
            modifier = Modifier.align(Alignment.Center).then(fade).background(theme.surface).padding(horizontal = 18.dp, vertical = 10.dp),
        )
        UiStyle.Shinya -> {
            Canvas(Modifier.matchParentSize().then(fade)) {
                val shift = t.value * 300.dp.toPx()
                var y = -shift % 18.dp.toPx()
                while (y < size.height) {
                    drawRect(Color.White.copy(alpha = 0.12f), Offset(0f, y), Size(size.width, 2.dp.toPx()))
                    y += 18.dp.toPx()
                }
            }
            TelopText("◀◀ REW", 18.sp, Color.White, Color.Black, modifier = Modifier.align(Alignment.TopStart).padding(14.dp).then(fade))
        }
        UiStyle.Jrpg -> BasicText(
            "▲",
            style = NumberStyle(color = theme.accent, fontSize = 22.sp),
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 20.dp).graphicsLayer {
                // The cursor climbs back up in steps.
                translationY = (1f - (kotlin.math.floor(t.value * 6f) / 6f)) * size.height * 8f
                alpha = 1f - (t.value - 0.7f).coerceAtLeast(0f) / 0.3f
            },
        )
        UiStyle.Eki -> BasicText(
            flapping("◀ FIRST STATION", "top-flourish"),
            style = TitleStyle(color = Color(0xFFFFB000), fontSize = 14.sp),
            modifier = Modifier.align(Alignment.Center).then(fade).clip(RoundedCornerShape(6.dp)).background(Color(0xFF101214)).padding(horizontal = 16.dp, vertical = 8.dp),
        )
        UiStyle.Konbini -> Canvas(Modifier.matchParentSize().then(fade)) {
            // Paper feeding back.
            val shift = t.value * 300.dp.toPx()
            var y = -shift % 23.dp.toPx()
            while (y < size.height) {
                drawLine(theme.paperInk.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                y += 23.dp.toPx()
            }
        }
        UiStyle.Stamp -> Box(Modifier.align(Alignment.Center).lookOpen().then(fade).clip(CircleShape).background(theme.surface.copy(alpha = 0.8f))) {
            StampMark("TOP", theme.pencil, 90.dp, tilt = -10f)
        }
        UiStyle.Glass -> Box(
            Modifier.matchParentSize().graphicsLayer {
                alpha = (1f - t.value) * 0.6f
            }.background(theme.surface.copy(alpha = 0.5f)),
        )
    }
}

// ——— The section pinned at the top ————————————————————————————————————————————————————————————————————————————————

/**
 * The heading of the section you're scrolled into, pinned at the top of the list in the look's compact bar once the
 * heading itself has gone off the top. [headings] are the list indexes of the section headings and their words.
 */
@Composable
internal fun BoxScope.LookPinnedHeading(state: LazyListState, headings: List<Pair<Int, String>>) {
    val title by remember(state, headings) {
        derivedStateOf {
            val first = state.firstVisibleItemIndex
            val at = headings.lastOrNull { it.first <= first } ?: return@derivedStateOf null
            // Its own heading still showing at the top: nothing to pin yet.
            if (at.first == first && state.firstVisibleItemScrollOffset < 8) null else at.second
        }
    }
    val shown = title ?: return
    key(shown) { PinnedBar(shown, Modifier.align(Alignment.TopCenter).fillMaxWidth()) }
}

@Composable
private fun PinnedBar(title: String, modifier: Modifier) {
    val theme = LocalAppTheme.current
    val style = Look.style
    val enter = Modifier.lookOpen(slower = 0.8f)
    val text = TitleStyle(color = theme.foreground, fontSize = 16.sp)
    when (style) {
        UiStyle.Tankobon -> BasicText(
            title, maxLines = 1, style = TitleStyle(color = theme.background, fontSize = 16.sp),
            modifier = modifier.then(enter).clip(CutCornerShape(bottomStart = 16.dp)).background(theme.ink).padding(horizontal = 16.dp, vertical = 10.dp),
        )
        UiStyle.Modern -> BasicText(
            title, maxLines = 1, style = text.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            modifier = modifier.then(enter).background(theme.background.copy(alpha = 0.92f)).padding(vertical = 10.dp),
        )
        UiStyle.Genga -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.then(enter).background(theme.surface).drawBehind {
                drawLine(theme.ink, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx())
            }.padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            BasicText("CUT ·", style = NumberStyle(color = theme.pencil, fontSize = 11.sp, bold = true))
            Spacer(Modifier.width(8.dp))
            BasicText(title, maxLines = 1, style = text)
        }
        UiStyle.Bunko -> BasicText(
            title, maxLines = 1, style = TitleStyle(color = Color(0xFF111111), fontSize = 15.sp).copy(letterSpacing = 3.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            modifier = modifier.then(enter).background(theme.accent).padding(vertical = 9.dp),
        )
        UiStyle.Shinya -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.then(enter).background(theme.error).padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            BasicText(title, maxLines = 1, style = TitleStyle(color = Color.White, fontSize = 16.sp), modifier = Modifier.weight(1f))
            BasicText("LIVE", style = NumberStyle(color = Color.White, fontSize = 12.sp), modifier = Modifier.border(1.5.dp, Color.White).padding(horizontal = 4.dp))
        }
        UiStyle.Jrpg -> Box(modifier.padding(6.dp).then(enter).rpgWindow(theme).padding(horizontal = 12.dp, vertical = 8.dp)) {
            BasicText(title, maxLines = 1, style = text)
        }
        UiStyle.Eki -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.then(enter).background(EkiPlate).drawBehind {
                drawRect(theme.primary, Offset(0f, size.height - 5.dp.toPx()), Size(size.width, 5.dp.toPx()))
            }.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
        ) {
            LineBadge("AN", "01", theme.primary, 26.dp)
            Spacer(Modifier.width(8.dp))
            BasicText(flapping(title.uppercase(), "pinned"), maxLines = 1, style = TitleStyle(color = EkiPlateInk, fontSize = 15.sp))
        }
        UiStyle.Konbini -> BasicText(
            title.uppercase(), maxLines = 1, style = NumberStyle(color = theme.paperInk, fontSize = 13.sp, bold = true).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            modifier = modifier.then(enter).background(theme.paper).drawBehind {
                drawLine(theme.paperInk, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
            }.padding(vertical = 10.dp),
        )
        UiStyle.Stamp -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.then(enter).background(theme.surface).drawBehind {
                drawLine(theme.foreground.copy(alpha = 0.35f), Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
            }.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            BasicText(title, maxLines = 1, style = text, modifier = Modifier.weight(1f))
            StampMark("印", theme.pencil, 30.dp, tilt = -10f)
        }
        UiStyle.Glass -> BasicText(
            title, maxLines = 1, style = text,
            modifier = modifier.then(enter).glass(theme, RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

// ——— Pulling past the end ————————————————————————————————————————————————————————————————————————————————————————

private const val PULL_MAX_DP = 110f

/** The look's edge under the end of a list, when pulled past it. Only the bottom end; the top keeps pull-to-refresh. */
internal class LookOverscrollFactory(private val density: Float) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = LookOverscroll(density)
    override fun equals(other: Any?): Boolean = other is LookOverscrollFactory && other.density == density
    override fun hashCode(): Int = density.hashCode()
}

private class LookOverscroll(private val density: Float) : OverscrollEffect {
    val pull = mutableFloatStateOf(0f)
    private val max = PULL_MAX_DP * density
    private val back = Animatable(0f)

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        if (delta.y == 0f) return performScroll(delta)
        val p = pull.floatValue
        // Pulling back down first takes back what was pulled.
        if (p > 0f && delta.y > 0f) {
            val take = min(delta.y, p)
            pull.floatValue = p - take
            val rest = Offset(delta.x, delta.y - take)
            return Offset(0f, take) + if (rest.y != 0f) performScroll(rest) else Offset.Zero
        }
        val consumed = performScroll(delta)
        val left = delta.y - consumed.y
        if (source == NestedScrollSource.UserInput && left < 0f) {
            // Past the end: give way with growing resistance.
            val room = 1f - p / max
            pull.floatValue = (p + -left * 0.5f * room).coerceAtMost(max)
            return Offset(consumed.x, delta.y)
        }
        return consumed
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        performFling(velocity)
        val from = pull.floatValue
        if (from <= 0f) return
        back.snapTo(from)
        back.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 300f)) { pull.floatValue = value }
    }

    override val isInProgress: Boolean get() = pull.floatValue > 0f

    override val node: DelegatableNode = EdgeNode(this)
}

private class EdgeNode(private val effect: LookOverscroll) : Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var measurer: TextMeasurer? = null

    override fun ContentDrawScope.draw() {
        val pull = effect.pull.floatValue
        if (pull <= 0f) {
            drawContent()
            return
        }
        clipRect {
            translate(top = -pull) { this@draw.drawContent() }
        }
        val m = measurer ?: TextMeasurer(currentValueOf(LocalFontFamilyResolver), currentValueOf(LocalDensity), currentValueOf(LocalLayoutDirection)).also { measurer = it }
        val theme = currentValueOf(LocalAppTheme)
        val strength = (pull / (PULL_MAX_DP * density)).coerceIn(0f, 1f)
        clipRect(top = size.height - pull) {
            translate(top = size.height - pull) { drawEdge(Look.style, theme, m, pull, strength) }
        }
    }
}

/** What's under the end of a list in each look, drawn into a strip [h] high. */
private fun DrawScope.drawEdge(style: UiStyle, theme: AppTheme, m: TextMeasurer, h: Float, a: Float) {
    fun text(s: String, st: androidx.compose.ui.text.TextStyle, y: Float, box: Color? = null, ink: Color? = null) {
        val layout = m.measure(s, st)
        val x = (size.width - layout.size.width) / 2
        val pad = 8.dp.toPx()
        if (box != null) {
            drawRect(box.copy(alpha = box.alpha * a), Offset(x - pad, y - pad / 2), Size(layout.size.width + pad * 2, layout.size.height + pad))
            if (ink != null) drawRect(ink.copy(alpha = a), Offset(x - pad, y - pad / 2), Size(layout.size.width + pad * 2, layout.size.height + pad), style = Stroke(2.dp.toPx()))
        }
        drawText(layout, topLeft = Offset(x, y), alpha = a)
    }
    val mid = h / 2 - 10.dp.toPx()
    when (style) {
        UiStyle.Tankobon -> {
            text("— 完 —", TitleStyle(color = theme.foreground, fontSize = 22.sp), mid - 6.dp.toPx())
            drawLine(theme.ink.copy(alpha = a), Offset(size.width * 0.1f, mid + 30.dp.toPx()), Offset(size.width * 0.9f, mid + 30.dp.toPx()), 2.dp.toPx())
        }
        UiStyle.Modern -> {
            drawCircle(theme.primary.copy(alpha = a), 18.dp.toPx(), Offset(size.width / 2, mid))
            text("✓", TextStyle(color = theme.background, fontSize = 16.sp, fontWeight = FontWeight.Bold), mid - 11.dp.toPx())
            text("That's everything", TextStyle(color = theme.foreground.copy(alpha = 0.7f), fontSize = 12.sp), mid + 24.dp.toPx())
        }
        UiStyle.Genga -> {
            text("END OF SHEET", TitleStyle(color = theme.foreground, fontSize = 13.sp), mid - 12.dp.toPx(), box = theme.surface, ink = theme.ink)
            text("no more frames!", androidx.compose.ui.text.TextStyle(color = theme.pencil, fontSize = 15.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold), mid + 16.dp.toPx())
        }
        UiStyle.Bunko -> {
            text("奥付", TitleStyle(color = theme.foreground, fontSize = 16.sp).copy(letterSpacing = 6.sp), mid - 10.dp.toPx())
            text("The last page of this shelf", TextStyle(color = theme.foreground.copy(alpha = 0.7f), fontSize = 11.sp), mid + 16.dp.toPx())
        }
        UiStyle.Shinya -> {
            val bars = listOf(0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0)
            val w = size.width / bars.size
            bars.forEachIndexed { i, c -> drawRect(Color(c).copy(alpha = a), Offset(i * w, 0f), Size(w + 1, h * 0.55f)) }
            text("本日の放送は終了しました", TitleStyle(color = theme.foreground, fontSize = 12.sp), h * 0.62f)
        }
        UiStyle.Jrpg -> text("There's nothing more here.", NumberStyle(color = theme.foreground, fontSize = 13.sp), mid, box = theme.surface, ink = theme.foreground)
        UiStyle.Eki -> {
            text("終点 · END OF THE LINE", TitleStyle(color = Color(0xFFFFB000), fontSize = 14.sp), mid - 8.dp.toPx(), box = Color(0xFF101214))
            val y = mid + 22.dp.toPx()
            drawLine(Color(0xFF888888).copy(alpha = a), Offset(size.width * 0.15f, y), Offset(size.width * 0.85f, y), 3.dp.toPx())
            drawLine(Color(0xFF888888).copy(alpha = a), Offset(size.width * 0.15f, y - 10.dp.toPx()), Offset(size.width * 0.15f, y), 3.dp.toPx())
            drawLine(Color(0xFF888888).copy(alpha = a), Offset(size.width * 0.85f, y - 10.dp.toPx()), Offset(size.width * 0.85f, y), 3.dp.toPx())
        }
        UiStyle.Konbini -> {
            // The end of the roll, its torn edge.
            val left = size.width * 0.07f
            val right = size.width * 0.93f
            val bottom = h * 0.8f
            val path = Path().apply {
                moveTo(left, 0f); lineTo(right, 0f); lineTo(right, bottom)
                var x = right
                var up = true
                while (x > left) {
                    x -= 6.dp.toPx()
                    lineTo(x.coerceAtLeast(left), if (up) bottom - 6.dp.toPx() else bottom)
                    up = !up
                }
                close()
            }
            drawPath(path, theme.paper.copy(alpha = a))
            text("*** THANK YOU ***", NumberStyle(color = theme.paperInk, fontSize = 12.sp, bold = true), bottom * 0.3f)
        }
        UiStyle.Stamp -> {
            drawCircle(
                theme.foreground.copy(alpha = 0.5f * a), 27.dp.toPx(), Offset(size.width / 2, mid),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
            )
            text("next?", TextStyle(color = theme.foreground.copy(alpha = 0.8f), fontSize = 10.sp), mid - 7.dp.toPx())
        }
        UiStyle.Glass -> drawRect(
            Brush.radialGradient(listOf(theme.accent.copy(alpha = 0.7f * a), Color.Transparent), center = Offset(size.width / 2, h), radius = size.width * 0.45f),
        )
    }
}

/** Lists inside it get the look's edge past their end (vertical lists; rows and the readers keep their own). */
@Composable
internal fun ProvideLookOverscroll(content: @Composable () -> Unit) {
    if (!entrancesOn) {
        content()
        return
    }
    val density = LocalDensity.current.density
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalOverscrollFactory provides remember(density) { LookOverscrollFactory(density) },
        content = content,
    )
}

// ——— Covers still loading ————————————————————————————————————————————————————————————————————————————————————————

/** What sits where a cover is still coming in, in the look's way. */
@Composable
internal fun LookCoverPlaceholder(modifier: Modifier) {
    val theme = LocalAppTheme.current
    val style = Look.style
    val moving = LookPrefs.uiMotion
    val t = if (moving) {
        val loop = rememberInfiniteTransition(label = "cover")
        loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse), label = "cover")
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }
    when (style) {
        UiStyle.Glass -> Box(
            modifier.graphicsLayer { alpha = 0.4f + 0.3f * t.value }
                .background(Brush.linearGradient(listOf(theme.primary.copy(alpha = 0.6f), theme.accent.copy(alpha = 0.6f)))),
        )
        UiStyle.Bunko -> Box(modifier.background(theme.panel), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.layout.Column(Modifier.graphicsLayer { alpha = 0.3f + 0.3f * t.value }) {
                "装丁中".forEach { BasicText(it.toString(), style = TitleStyle(color = theme.foreground, fontSize = 12.sp)) }
            }
        }
        UiStyle.Jrpg -> Box(modifier.background(Color.Black).border(2.dp, Color.White, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            BasicText("Now loading", style = NumberStyle(color = Color.White.copy(alpha = if (t.value > 0.5f) 1f else 0.2f), fontSize = 10.sp))
        }
        UiStyle.Eki -> Box(modifier.background(Color(0xFF101214)), contentAlignment = Alignment.Center) {
            BasicText("- - -", style = NumberStyle(color = Color(0xFFFFB000).copy(alpha = if (t.value > 0.5f) 1f else 0.4f), fontSize = 14.sp, bold = true))
        }
        else -> Canvas(modifier.background(if (style == UiStyle.Konbini) theme.paper else theme.panel)) {
            val v = t.value
            when (style) {
                UiStyle.Tankobon -> {
                    val step = 7.dp.toPx()
                    var y = step / 2
                    while (y < size.height) {
                        var x = step / 2
                        while (x < size.width) { drawCircle(theme.ink.copy(alpha = 0.15f + 0.3f * v), 1.2.dp.toPx(), Offset(x, y)); x += step }
                        y += step
                    }
                }
                UiStyle.Modern -> {
                    val x = size.width * (2f * v - 0.5f)
                    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.18f), Color.Transparent), Offset(x - size.width / 2, 0f), Offset(x + size.width / 2, size.height)))
                }
                UiStyle.Genga -> {
                    val red = theme.pencil.copy(alpha = 0.6f)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))
                    drawRect(red, style = Stroke(1.5.dp.toPx(), pathEffect = dash))
                    drawLine(red, Offset.Zero, Offset(size.width, size.height), 1.dp.toPx())
                    drawLine(red, Offset(size.width, 0f), Offset(0f, size.height), 1.dp.toPx())
                }
                UiStyle.Shinya -> {
                    // Snow on an empty channel.
                    val seed = (v * 1000).toInt()
                    val rnd = java.util.Random(seed.toLong())
                    val cell = 3.dp.toPx()
                    var y = 0f
                    while (y < size.height) {
                        var x = 0f
                        while (x < size.width) {
                            drawRect(Color.White.copy(alpha = rnd.nextFloat() * 0.5f), Offset(x, y), Size(cell, cell))
                            x += cell
                        }
                        y += cell
                    }
                }
                UiStyle.Konbini -> {
                    val printed = size.height * v
                    val step = 5.dp.toPx()
                    var y = step / 2
                    while (y < printed) {
                        var x = step / 2
                        while (x < size.width) { drawCircle(theme.paperInk.copy(alpha = 0.6f), 1.dp.toPx(), Offset(x, y)); x += step }
                        y += step
                    }
                }
                UiStyle.Stamp -> drawCircle(
                    theme.foreground.copy(alpha = 0.4f), size.minDimension * 0.38f, center,
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                )
                else -> Unit
            }
        }
    }
}

