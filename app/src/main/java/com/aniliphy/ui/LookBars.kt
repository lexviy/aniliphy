package com.aniliphy.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/*
 * The bars over the readers and the player, coming and going the look's way (the approved preview, motion.html):
 * Tankōbon's panels slide in on the diagonal with a flash of speed lines, Modern's float in, Genga's sheets drop
 * onto the peg bar, Bunko's cover flap opens and its obi slides across, Shin'ya wipes a telop in and cuts out like a
 * CRT, the JRPG windows unfold, Eki's boards flip down, Konbini's receipt comes out of the slot, Stamp's bars come
 * down, Glass mists over.
 */

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun part(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/** How long a bar takes to come in, by look; going out is a little quicker. */
private fun barMs(style: UiStyle): Int = when (style) {
    UiStyle.Bunko -> 520
    UiStyle.Glass -> 450
    UiStyle.Shinya -> 350
    UiStyle.Jrpg -> 320
    else -> 380
}

private fun GraphicsLayerScope.barLayer(style: UiStyle, top: Boolean, p: Float, leaving: Boolean) {
    if (p >= 1f) return
    val q = 1f - p
    val sign = if (top) -1f else 1f
    val h = size.height
    when (style) {
        UiStyle.Tankobon -> {
            translationX = sign * 0.3f * size.width * q
            translationY = sign * 1.1f * h * q
        }
        UiStyle.Modern -> {
            alpha = p
            translationY = sign * 26.dp.toPx() * q
            val s = lerp(0.94f, 1f, p)
            scaleX = s
            scaleY = s
        }
        UiStyle.Genga -> {
            translationY = sign * 1.15f * h * q
            rotationZ = (if (top) -2f else 1.5f) * q
        }
        UiStyle.Bunko -> if (top) {
            transformOrigin = TransformOrigin(0.5f, 0f)
            cameraDistance = 12f * density
            rotationX = -90f * q
        } else {
            translationX = -size.width * q
        }
        UiStyle.Shinya -> if (leaving) {
            // Switched off like an old set: the picture folds to a line, then to a dot.
            val e = q
            if (e < 0.6f) {
                scaleY = lerp(1f, 0.03f, e / 0.6f)
            } else {
                scaleY = 0.03f
                scaleX = lerp(1f, 0f, (e - 0.6f) / 0.4f).coerceAtLeast(0.001f)
            }
        }
        UiStyle.Jrpg -> if (p < 0.5f) {
            scaleX = (p * 2f).coerceAtLeast(0.001f)
            scaleY = 0.06f
        } else {
            scaleY = lerp(0.06f, 1f, part(p, 0.5f, 1f))
        }
        UiStyle.Eki -> {
            transformOrigin = TransformOrigin(0.5f, if (top) 0f else 1f)
            cameraDistance = 12f * density
            rotationX = (if (top) 90f else -90f) * q
        }
        UiStyle.Konbini -> if (top) {
            // A price label dropping in and settling.
            if (p < 0.7f) {
                val t = part(p, 0f, 0.7f)
                translationY = lerp(-1.2f * h, 5.dp.toPx(), t)
                rotationZ = lerp(-5f, 1f, t)
            } else {
                val t = part(p, 0.7f, 1f)
                translationY = lerp(5.dp.toPx(), 0f, t)
                rotationZ = lerp(1f, 0f, t)
            }
        } else {
            // Fed out of the printer's slot in steps.
            translationY = h * (1f - floor(p * 6f) / 6f)
        }
        UiStyle.Stamp -> {
            if (p < 0.6f) {
                val t = part(p, 0f, 0.6f)
                alpha = t
                val s = lerp(1.25f, 0.96f, t)
                scaleX = s
                scaleY = s
                rotationZ = (if (top) -3f else 3f) * (1f - t)
            } else {
                val s = lerp(0.96f, 1f, part(p, 0.6f, 1f))
                scaleX = s
                scaleY = s
            }
        }
        UiStyle.Glass -> {
            alpha = p
            translationY = sign * 8.dp.toPx() * q
            if (android.os.Build.VERSION.SDK_INT >= 31 && q > 0.02f) {
                val r = 14.dp.toPx() * q
                renderEffect = BlurEffect(r, r, TileMode.Decal)
            }
        }
    }
}

private fun ContentDrawScope.barDraw(style: UiStyle, p: Float, leaving: Boolean) {
    if (p >= 1f || style != UiStyle.Shinya) {
        drawContent()
        return
    }
    if (!leaving) {
        // The telop band wipes in from the left.
        clipRect(right = size.width * p) { this@barDraw.drawContent() }
    } else {
        drawContent()
        drawRect(Color.White.copy(alpha = (1f - p) * 0.8f))
    }
}

/**
 * Holds one bar of a reader or the player: [visible] brings it in and takes it away the look's way, keeping it on
 * screen while it leaves. With the look's animations off it simply shows and hides, as before.
 */
@Composable
internal fun LookBarSlot(visible: Boolean, top: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    if (!entrancesOn) {
        if (visible) Box(modifier) { content() }
        return
    }
    val style = Look.spec.motion
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    var present by remember { mutableStateOf(visible) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        val ms = barMs(style)
        if (visible) {
            leaving = false
            present = true
            // Genga's second sheet and Eki's second board follow a beat behind the first.
            if (!top && progress.value == 0f && (style == UiStyle.Genga || style == UiStyle.Eki)) delay(Motion.ms(85).toLong())
            val (_, easing) = enterTiming(style)
            progress.animateTo(1f, tween(Motion.ms(ms), easing = easing))
        } else {
            leaving = true
            progress.animateTo(0f, tween(Motion.ms((ms * 0.8f).toInt()), easing = androidx.compose.animation.core.FastOutLinearInEasing))
            present = false
            leaving = false
        }
    }
    if (!present) return
    Box(
        modifier
            .graphicsLayer { barLayer(style, top, progress.value, leaving) }
            .drawWithContent { barDraw(style, progress.value, leaving) },
    ) { content() }
}

/** Tankōbon: a flash of speed lines round the edge of the page as the bars come in. */
@Composable
internal fun LookBarFlash(visible: Boolean, modifier: Modifier, ink: Color) {
    if (!entrancesOn || Look.spec.motion != UiStyle.Tankobon) return
    val flash = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(visible) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (!visible) return@LaunchedEffect
        flash.snapTo(1f)
        flash.animateTo(0f, tween(Motion.ms(350)))
    }
    if (flash.value <= 0f) return
    Canvas(modifier) {
        val a = flash.value * 0.55f
        val center = Offset(size.width / 2, size.height / 2)
        val far = max(size.width, size.height)
        val inner = far * 0.38f
        val lines = 44
        for (i in 0 until lines) {
            val angle = (i * 2 * PI / lines + (i % 3) * 0.03).toFloat()
            val start = inner + (i % 5) * far * 0.03f
            drawLine(
                ink.copy(alpha = a),
                Offset(center.x + cos(angle) * start, center.y + sin(angle) * start),
                Offset(center.x + cos(angle) * far, center.y + sin(angle) * far),
                strokeWidth = (2 + i % 3).dp.toPx(),
            )
        }
    }
}

/** A bar (the tab bar hiding on scroll) moving the look's way by [p] from 0 (away) to 1 (shown). */
internal fun Modifier.lookBarMotion(top: Boolean, p: () -> Float, leaving: () -> Boolean): Modifier = composed {
    if (!entrancesOn) return@composed this
    val style = Look.spec.motion
    graphicsLayer { barLayer(style, top, p(), leaving()) }
        .drawWithContent { barDraw(style, p(), leaving()) }
}
