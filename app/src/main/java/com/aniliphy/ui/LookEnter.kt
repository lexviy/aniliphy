package com.aniliphy.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/*
 * How things arrive in each look: cards scrolling into view, dialogs and sheets opening, the readers' and player's
 * bars, the little overlays (±10 s, volume). One set of moves per look, as the approved preview (motion.html) has them:
 * Tankōbon cuts the panel in on the diagonal, Modern rises softly, Genga settles a pencilled ghost into place, Bunko
 * prints, Shin'ya opens like a tube, the JRPG window unfolds from a line, Eki's flap turns down, Konbini prints from
 * the top, Stamp comes down, Glass comes into focus.
 *
 * Everything is read while drawing (graphicsLayer, drawWithContent), so a running entrance doesn't recompose. It all
 * follows Appearance › Look animations, which the phone's "remove animations" also turns off.
 */

/** When cards play their entrance while scrolling. */
enum class EnterMode(val label: String) {
    Once("First time"),
    Always("Always"),
    Off("Off"),
}

internal object LookEnter {
    var mode by mutableStateOf(EnterMode.Once)

    /** A fast fling is under way: cards it brings in just appear. */
    @Volatile var fast = false

    private var lastStart = 0L
    private var run = 0

    /** How many cards started just before this one, so a screenful comes in one after the other (at most six). */
    fun stagger(): Int {
        val now = SystemClock.uptimeMillis()
        run = if (now - lastStart < 90) run + 1 else 0
        lastStart = now
        return min(run, 5)
    }

    /** Set on the tabs' root: notes a fast fling while it lasts. */
    val flingWatch = object : NestedScrollConnection {
        override suspend fun onPreFling(available: Velocity): Velocity {
            fast = abs(available.y) > 5500f || abs(available.x) > 5500f
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            fast = false
            return Velocity.Zero
        }

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            // A finger back on the list ends the fling.
            if (source == NestedScrollSource.UserInput && fast) fast = false
            return Offset.Zero
        }
    }
}

/** How long each look's entrance takes, at normal speed, and how it eases. */
internal fun enterTiming(style: UiStyle): Pair<Int, Easing> = when (style) {
    UiStyle.Tankobon -> 420 to CubicBezierEasing(0.7f, 0f, 0.2f, 1f)
    UiStyle.Modern -> 500 to CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.25f)
    UiStyle.Genga -> 550 to CubicBezierEasing(0f, 0f, 0.58f, 1f)
    UiStyle.Bunko -> 700 to CubicBezierEasing(0f, 0f, 0.58f, 1f)
    UiStyle.Shinya -> 380 to CubicBezierEasing(0f, 0f, 0.58f, 1f)
    UiStyle.Jrpg -> 340 to LinearEasing
    UiStyle.Eki -> 400 to CubicBezierEasing(0.3f, 1.4f, 0.6f, 1f)
    UiStyle.Konbini -> 450 to LinearEasing
    UiStyle.Stamp -> 450 to CubicBezierEasing(0f, 0f, 0.58f, 1f)
    UiStyle.Glass -> 600 to CubicBezierEasing(0f, 0f, 0.58f, 1f)
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun part(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/** Glass and Bunko soften while arriving; only Android 12 and later can blur a layer, older phones just skip it. */
private fun GraphicsLayerScope.soften(radiusPx: Float) {
    if (android.os.Build.VERSION.SDK_INT >= 31 && radiusPx > 0.5f) renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Decal)
}

/** The look's entrance at [p] (0 hidden, 1 in place): the moving part. */
internal fun GraphicsLayerScope.enterLayer(style: UiStyle, p: Float) {
    if (p >= 1f) return
    val q = 1f - p
    when (style) {
        UiStyle.Tankobon -> Unit // a diagonal cut, drawn in enterDraw
        UiStyle.Modern -> {
            alpha = p.coerceIn(0f, 1f)
            translationY = q * 16.dp.toPx()
            val s = lerp(0.97f, 1f, p)
            scaleX = s
            scaleY = s
        }
        UiStyle.Genga -> {
            alpha = min(1f, p * 1.6f)
            translationX = -12.dp.toPx() * q
            translationY = -9.dp.toPx() * q
        }
        UiStyle.Bunko -> {
            alpha = p
            translationX = 10.dp.toPx() * q
            soften(2.dp.toPx() * q)
        }
        UiStyle.Shinya -> {
            val open = part(p, 0f, 0.45f)
            scaleY = if (p < 0.45f) lerp(0.02f, 1.06f, open) else lerp(1.06f, 1f, part(p, 0.45f, 1f))
            translationX = if (p in 0.3f..0.6f) 3.dp.toPx() else 0f
        }
        UiStyle.Jrpg -> {
            if (p < 0.5f) {
                scaleX = (p * 2f).coerceAtLeast(0.001f)
                scaleY = 0.05f
            } else {
                scaleY = lerp(0.05f, 1f, part(p, 0.5f, 1f))
            }
        }
        UiStyle.Eki -> {
            transformOrigin = TransformOrigin(0.5f, 0f)
            cameraDistance = 12f * density
            rotationX = -92f * q
        }
        UiStyle.Konbini -> translationY = -6.dp.toPx() * q
        UiStyle.Stamp -> {
            if (p < 0.6f) {
                val t = part(p, 0f, 0.6f)
                alpha = t
                val s = lerp(1.35f, 0.95f, t)
                scaleX = s
                scaleY = s
                rotationZ = lerp(-9f, 1f, t)
            } else {
                val t = part(p, 0.6f, 1f)
                val s = lerp(0.95f, 1f, t)
                scaleX = s
                scaleY = s
                rotationZ = lerp(1f, 0f, t)
            }
        }
        UiStyle.Glass -> {
            alpha = p
            val s = lerp(1.04f, 1f, p)
            scaleX = s
            scaleY = s
            soften(14.dp.toPx() * q)
        }
    }
}

/** The look's entrance at [p]: what is cut away or drawn over while it arrives. */
internal fun ContentDrawScope.enterDraw(style: UiStyle, p: Float, ink: Color) {
    if (p >= 1f) {
        drawContent()
        return
    }
    when (style) {
        UiStyle.Tankobon -> {
            // The panel is cut in along the diagonal from its top-left corner.
            val reach = 2.5f * p
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width * reach, 0f)
                lineTo(0f, size.height * reach)
                close()
            }
            clipPath(path) { this@enterDraw.drawContent() }
        }
        UiStyle.Konbini -> {
            // Printed from the top, a line at a time.
            val shown = floor(p * 7f) / 7f
            clipRect(bottom = size.height * shown) { this@enterDraw.drawContent() }
        }
        UiStyle.Genga -> {
            drawContent()
            // The red pencil outline of the drawing before it's inked, fading as it settles.
            val a = (1f - part(p, 0.3f, 0.8f))
            if (a > 0f) {
                drawRect(
                    ink.copy(alpha = a),
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))),
                )
            }
        }
        UiStyle.Shinya -> {
            drawContent()
            // The tube's flash as it warms up.
            val flash = (1f - part(p, 0f, 0.6f)) * 0.55f
            if (flash > 0f) drawRect(Color.White.copy(alpha = flash))
        }
        else -> drawContent()
    }
}

/** Draws this element the look's way at entrance progress [progress] (read while drawing). */
internal fun Modifier.lookEntering(style: UiStyle, ink: Color, progress: () -> Float): Modifier =
    graphicsLayer { enterLayer(style, progress()) }
        .drawWithContent { enterDraw(style, progress(), ink) }

/** Whether entrances play at all. */
internal val entrancesOn: Boolean get() = LookPrefs.uiMotion

/**
 * Plays the look's entrance once, when this first shows: dialogs, sheets, menus, small overlays. [slower] stretches it
 * a little for big panels.
 */
internal fun Modifier.lookOpen(slower: Float = 1.1f): Modifier = composed {
    if (!entrancesOn) return@composed this
    val style = Look.spec.motion
    val ink = LocalAppTheme.current.error
    val progress = remember { Animatable(0f) }
    val done by remember { derivedStateOf { progress.value >= 1f } }
    LaunchedEffect(Unit) {
        val (ms, easing) = enterTiming(style)
        progress.animateTo(1f, tween(Motion.ms((ms * slower).toInt()), easing = easing))
    }
    if (done) this else lookEntering(style, ink) { progress.value }
}

/**
 * A card or row arriving in a list: the look's entrance the first time it scrolls into view (or every time, or never,
 * by Appearance › Moving around). Cards that come in together follow one another; a fast fling skips it.
 */
internal fun Modifier.lookEnter(): Modifier = composed {
    val mode = LookEnter.mode
    if (mode == EnterMode.Off || !entrancesOn) return@composed this
    // Saved with the list item, so "First time" holds while the card is scrolled away and back.
    var entered by rememberSaveable { mutableStateOf(false) }
    if (mode == EnterMode.Once && entered) return@composed this
    val style = Look.spec.motion
    val ink = LocalAppTheme.current.error
    val progress = remember { Animatable(0f) }
    val done by remember { derivedStateOf { progress.value >= 1f } }
    LaunchedEffect(Unit) {
        if (LookEnter.fast) {
            progress.snapTo(1f)
        } else {
            val (ms, easing) = enterTiming(style)
            delay(Motion.ms(70 * LookEnter.stagger()).toLong())
            progress.animateTo(1f, tween(Motion.ms(ms), easing = easing))
        }
        entered = true
    }
    if (done) this else lookEntering(style, ink) { progress.value }
}

/**
 * A dialog that opens the look's way. Only the opening is animated: closing is immediate, as before. The window's
 * own fade is turned off so the two don't stack.
 */
@Composable
internal fun LookDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        if (entrancesOn) {
            val view = LocalView.current
            SideEffect { (view.parent as? DialogWindowProvider)?.window?.setWindowAnimations(0) }
            Box(Modifier.lookOpen()) { content() }
        } else {
            content()
        }
    }
}

/** A card held down long enough: the look marks it (Style.kt's pressable drives [mark] from 0 to 1). */
internal fun Modifier.lookHeld(mark: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>): Modifier = composed {
    if (!entrancesOn) return@composed this
    val style = Look.spec.motion
    val theme = LocalAppTheme.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    this
        .graphicsLayer {
            val h = mark.value
            if (h <= 0f) return@graphicsLayer
            when (style) {
                UiStyle.Tankobon -> { rotationZ = -2f * h; scaleX = 1f + 0.06f * h; scaleY = scaleX }
                UiStyle.Modern -> { scaleX = 1f + 0.07f * h; scaleY = scaleX; shadowElevation = 16.dp.toPx() * h }
                UiStyle.Genga -> { translationX = -3.dp.toPx() * h; translationY = -3.dp.toPx() * h }
                UiStyle.Bunko -> translationY = -6.dp.toPx() * h
                UiStyle.Shinya -> { scaleX = 1f + 0.04f * h; scaleY = scaleX }
                UiStyle.Eki -> { scaleX = 1f + 0.05f * h; scaleY = scaleX }
                UiStyle.Konbini -> translationY = -4.dp.toPx() * h
                UiStyle.Glass -> { scaleX = 1f + 0.06f * h; scaleY = scaleX }
                UiStyle.Jrpg, UiStyle.Stamp -> Unit
            }
        }
        .drawWithContent {
            drawContent()
            val h = mark.value
            if (h <= 0f) return@drawWithContent
            val w = size.width
            val ht = size.height
            when (style) {
                UiStyle.Tankobon -> drawRect(theme.ink.copy(alpha = h), style = Stroke(4.dp.toPx()))
                UiStyle.Genga -> drawRect(
                    theme.error.copy(alpha = h),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))),
                )
                UiStyle.Bunko -> drawRect(theme.accent, Offset(0f, ht * 0.62f), Size(w * h, ht * 0.2f))
                UiStyle.Shinya -> {
                    drawRect(Color(0xFFFF00FF).copy(alpha = 0.6f * h), Offset(-3.dp.toPx(), 0f), size, style = Stroke(2.dp.toPx()))
                    drawRect(Color(0xFF00FFFF).copy(alpha = 0.6f * h), Offset(3.dp.toPx(), 0f), size, style = Stroke(2.dp.toPx()))
                }
                UiStyle.Jrpg -> {
                    drawRect(theme.foreground.copy(alpha = h), style = Stroke(2.dp.toPx()))
                    drawRect(theme.foreground.copy(alpha = h), Offset(4.dp.toPx(), 4.dp.toPx()), Size(w - 8.dp.toPx(), ht - 8.dp.toPx()), style = Stroke(1.dp.toPx()))
                    val y = ht * 0.4f
                    val tri = Path().apply { moveTo(6.dp.toPx(), y); lineTo(16.dp.toPx(), y + 7.dp.toPx()); lineTo(6.dp.toPx(), y + 14.dp.toPx()); close() }
                    drawPath(tri, theme.accent.copy(alpha = h))
                }
                UiStyle.Eki -> {
                    val bar = 16.dp.toPx()
                    drawRect(Color(0xFF101214).copy(alpha = h), Offset(0f, ht - bar), Size(w, bar))
                    val t = measurer.measure("▶ NOW", NumberStyle(color = Color(0xFFFFB000), fontSize = 10.sp, bold = true))
                    drawText(t, topLeft = Offset((w - t.size.width) / 2, ht - bar + (bar - t.size.height) / 2), alpha = h)
                }
                UiStyle.Konbini -> {
                    val t = measurer.measure("¥ ♡", NumberStyle(color = theme.paperInk, fontSize = 10.sp, bold = true))
                    val pad = 5.dp.toPx()
                    val tagW = t.size.width + pad * 2
                    val tagH = t.size.height + pad
                    val x = w - tagW + 4.dp.toPx()
                    val y = 6.dp.toPx() - (1f - h) * 20.dp.toPx()
                    drawRect(theme.paper.copy(alpha = h), Offset(x, y), Size(tagW, tagH))
                    drawRect(theme.paperInk.copy(alpha = h), Offset(x, y), Size(tagW, tagH), style = Stroke(1.5.dp.toPx()))
                    drawText(t, topLeft = Offset(x + pad, y + pad / 2), alpha = h)
                }
                UiStyle.Stamp -> {
                    val r = min(w, ht) * 0.36f * (1.3f - 0.3f * h)
                    val c = Offset(w / 2, ht * 0.42f)
                    drawCircle(Color.White.copy(alpha = 0.35f * h), r, c)
                    drawCircle(theme.error.copy(alpha = h), r, c, style = Stroke(3.dp.toPx()))
                    val t = measurer.measure("済", androidx.compose.ui.text.TextStyle(color = theme.error, fontSize = 28.sp, fontFamily = YujiSyuku))
                    drawText(t, topLeft = Offset(c.x - t.size.width / 2, c.y - t.size.height / 2), alpha = h)
                }
                UiStyle.Glass -> drawRoundRect(
                    theme.accent.copy(alpha = 0.8f * h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                    style = Stroke(3.dp.toPx()),
                )
                UiStyle.Modern -> Unit
            }
        }
}
