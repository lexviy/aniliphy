package com.aniliphy.ui

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/*
 * Turning a page in the manga reader's page mode, the look's way, under the finger (the approved preview, motion.html):
 * the page being turned lifts off on top of the next one, which waits in place underneath. Tankōbon cuts the page away
 * on the diagonal, Modern slides it off small, Genga flips it up off the peg bar, Bunko turns it on the spine, Shin'ya
 * changes channel, the JRPG closes it to black, Eki flips it over like a board, Konbini tears it off upwards, Stamp
 * turns it like a notebook page, Glass dissolves it into blur.
 */

private fun part(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The look's page turn for page [index] of [state]. [rtl] mirrors it for right-to-left series. Modern keeps the
 * plain slide with a little shrink; with the look's animations off every look slides as before.
 */
internal fun Modifier.lookPageTurn(state: PagerState, index: Int, rtl: Boolean, enabled: Boolean = true): Modifier = composed {
    if (!entrancesOn || !enabled) return@composed this
    val style = Look.spec.motion
    // How far this page has gone towards the turned-away side: 0 in place, 1 turned, negative while it waits under.
    // The page being turned on top; the ones waiting further back go further down.
    val layer by remember(state, index) {
        derivedStateOf {
            val o = -state.getOffsetDistanceInPages(index)
            if (o > 0f) 1f else -kotlin.math.abs(o)
        }
    }
    val dir = if (rtl) -1f else 1f
    val ink = LocalAppTheme.current.ink
    this
        .zIndex(layer)
        .graphicsLayer {
            val raw = -state.getOffsetDistanceInPages(index)
            if (raw == 0f) return@graphicsLayer
            val o = raw.coerceAtMost(1f)
            val w = size.width
            // The pager moves every page; each look decides how much of that to keep.
            val pin = o * w * dir
            if (o < 0f) {
                // Waiting underneath: stays put while the page above lifts off (Modern keeps the slide).
                if (style != UiStyle.Modern) translationX = pin
                return@graphicsLayer
            }
            val p = o
            when (style) {
                UiStyle.Modern -> {
                    val s = 1f - 0.08f * p
                    scaleX = s
                    scaleY = s
                    alpha = 1f - 0.6f * p
                }
                UiStyle.Tankobon -> translationX = pin
                UiStyle.Genga -> {
                    translationX = pin
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    cameraDistance = 14f * density
                    rotationX = -100f * p
                    alpha = 1f - 0.3f * p
                }
                UiStyle.Bunko -> {
                    translationX = pin
                    transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                    cameraDistance = 16f * density
                    rotationY = -180f * p * dir
                    // The back of the page isn't drawn once it's past upright.
                    alpha = if (p > 0.5f) 0f else 1f
                }
                UiStyle.Shinya -> {
                    translationX = pin + if (p < 0.3f) 6.dp.toPx() * dir else 0f
                    when {
                        p < 0.3f -> Unit
                        p < 0.6f -> scaleY = 1f - 0.98f * part(p, 0.3f, 0.6f)
                        else -> {
                            scaleY = 0.02f
                            scaleX = (1f - part(p, 0.6f, 1f)).coerceAtLeast(0.001f)
                        }
                    }
                }
                UiStyle.Jrpg -> translationX = pin
                UiStyle.Eki -> {
                    translationX = pin
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    cameraDistance = 14f * density
                    rotationX = 90f * p
                }
                UiStyle.Konbini -> {
                    translationX = pin
                    val lift = part(p, 0.25f, 1f)
                    translationY = if (p < 0.25f) -6.dp.toPx() * (p / 0.25f) else -size.height * 1.15f * lift
                    rotationZ = -7f * p * dir
                }
                UiStyle.Stamp -> {
                    translationX = pin
                    transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0f)
                    cameraDistance = 14f * density
                    rotationY = -110f * p * dir
                    rotationZ = -6f * p * dir
                    alpha = 1f - p
                }
                UiStyle.Glass -> {
                    translationX = pin
                    alpha = 1f - p
                    val s = 1f + 0.06f * p
                    scaleX = s
                    scaleY = s
                    if (android.os.Build.VERSION.SDK_INT >= 31 && p > 0.02f) {
                        val r = 16.dp.toPx() * p
                        renderEffect = BlurEffect(r, r, TileMode.Decal)
                    }
                }
            }
        }
        .drawWithContent {
            val o = (-state.getOffsetDistanceInPages(index)).coerceIn(-1f, 1f)
            when {
                o > 0f && style == UiStyle.Tankobon -> {
                    // Cut away towards the far bottom corner.
                    val left = 1f - o
                    val cx = if (rtl) 0f else size.width
                    val path = Path().apply {
                        moveTo(cx, size.height)
                        lineTo(cx - dir * 2.5f * size.width * left, size.height)
                        lineTo(cx, size.height - 2.5f * size.height * left)
                        close()
                    }
                    clipPath(path) { this@drawWithContent.drawContent() }
                }
                o > 0f && style == UiStyle.Jrpg -> {
                    val half = size.height / 2f * o
                    clipRect(top = half, bottom = size.height - half) { this@drawWithContent.drawContent() }
                }
                o < 0f && style == UiStyle.Jrpg -> {
                    drawContent()
                    // The next page comes out of black.
                    val wait = -o
                    drawRect(Color.Black.copy(alpha = if (wait > 0.4f) 1f else wait / 0.4f))
                }
                o > 0f && style == UiStyle.Shinya && o in 0.3f..0.6f -> {
                    drawContent()
                    drawRect(Color.White.copy(alpha = 0.6f * part(o, 0.3f, 0.6f)))
                }
                o > 0f && style == UiStyle.Bunko -> {
                    drawContent()
                    drawRect(ink.copy(alpha = 0.35f * o))
                }
                else -> drawContent()
            }
        }
}

/** The short name the novel reader's page script knows each look's turn by. */
internal fun pageTurnCode(style: UiStyle): String = when (style) {
    UiStyle.Tankobon -> "tk"
    UiStyle.Modern -> "md"
    UiStyle.Genga -> "gg"
    UiStyle.Bunko -> "bk"
    UiStyle.Shinya -> "sy"
    UiStyle.Jrpg -> "rp"
    UiStyle.Eki -> "ek"
    UiStyle.Konbini -> "kb"
    UiStyle.Stamp -> "st"
    UiStyle.Glass -> "gl"
}
