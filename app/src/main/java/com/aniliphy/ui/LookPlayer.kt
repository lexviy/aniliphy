package com.aniliphy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The player's small overlays, the look's way (the approved preview, motion.html): the ±10 s you get from a double
 * tap or a remote, the card shown while paused, and the volume and brightness meters while swiping.
 */

private val InkDark = Color(0xFF111111)

/** "+10 s" / "-10 s" from the player, read back as seconds; null for anything else. */
internal fun seekSeconds(flash: String): Int? =
    Regex("^([+-])(\\d+) s$").find(flash.trim())?.let { m ->
        val n = m.groupValues[2].toInt()
        if (m.groupValues[1] == "-") -n else n
    }

private val KANJI_DIGITS = listOf("〇", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")

private fun kanjiSeconds(n: Int): String = when {
    n <= 10 -> KANJI_DIGITS[n]
    n < 20 -> "十" + KANJI_DIGITS[n - 10]
    n % 10 == 0 && n < 100 -> KANJI_DIGITS[n / 10] + "十"
    n < 100 -> KANJI_DIGITS[n / 10] + "十" + KANJI_DIGITS[n % 10]
    else -> n.toString()
}

/** What each look writes for a jump of [seconds]. */
internal fun seekWords(style: UiStyle, seconds: Int): String {
    val n = abs(seconds)
    val sign = if (seconds < 0) "−" else "+"
    return when (style) {
        UiStyle.Tankobon -> "ドン! $sign$n"
        UiStyle.Modern -> "$sign$n s"
        UiStyle.Genga -> "$sign${n * 24} fr"
        UiStyle.Bunko -> kanjiSeconds(n) + if (seconds < 0) "秒前" else "秒後"
        UiStyle.Shinya -> (if (seconds < 0) "◀◀ " else "▶▶ ") + "$sign$n"
        UiStyle.Jrpg -> "$sign$n EXP"
        UiStyle.Eki -> "$sign$n s"
        UiStyle.Konbini -> "$sign$n.00"
        UiStyle.Stamp, UiStyle.Glass -> "$sign$n"
    }
}

/** The jump shown over the picture, on the side it went. */
@Composable
internal fun BoxScope.LookSeekFlash(seconds: Int) {
    val style = Look.style
    val theme = LocalAppTheme.current
    val text = seekWords(style, seconds)
    val side = if (seconds < 0) Alignment.CenterStart else Alignment.CenterEnd
    val place = Modifier.align(side).padding(horizontal = 28.dp).lookOpen(slower = 0.8f)
    when (style) {
        UiStyle.Tankobon -> Box(
            contentAlignment = Alignment.Center,
            modifier = place.size(width = 130.dp, height = 84.dp).drawBehind {
                val pts = floatArrayOf(.50f, 0f, .63f, .18f, .88f, .08f, .80f, .34f, 1f, .42f, .82f, .58f, .96f, .84f, .70f, .76f, .58f, 1f, .46f, .78f, .22f, .96f, .26f, .70f, 0f, .74f, .16f, .52f, 0f, .34f, .24f, .28f, .14f, .04f, .38f, .18f)
                val path = Path()
                for (i in pts.indices step 2) {
                    val p = Offset(pts[i] * size.width, pts[i + 1] * size.height)
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                path.close()
                drawPath(path, Color.White)
                drawPath(path, InkDark, style = Stroke(3.dp.toPx()))
            },
        ) { BasicText(text, style = TitleStyle(color = InkDark, fontSize = 15.sp)) }
        UiStyle.Bunko -> Column(place, horizontalAlignment = Alignment.CenterHorizontally) {
            text.forEach { BasicText(it.toString(), style = TitleStyle(color = Color.White, fontSize = 20.sp)) }
        }
        UiStyle.Stamp -> Box(place.rotate(-10f).clip(CircleShape).background(Color.White.copy(alpha = 0.85f))) {
            StampMark(text, theme.pencil, 74.dp)
        }
        UiStyle.Glass -> Box(
            contentAlignment = Alignment.Center,
            modifier = place.size(80.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
        ) { BasicText(text, style = TitleStyle(color = Color.White, fontSize = 18.sp)) }
        UiStyle.Genga -> BasicText(
            text,
            style = androidx.compose.ui.text.TextStyle(color = theme.pencil, fontSize = 18.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold),
            modifier = place.rotate(-3f).background(Color(0xFFFBFAF3)).border(1.5.dp, InkDark).padding(horizontal = 14.dp, vertical = 8.dp),
        )
        UiStyle.Shinya -> TelopText(
            text, 17.sp, Color.White, Color.Black,
            modifier = place.background(theme.error).padding(horizontal = 14.dp, vertical = 8.dp),
        )
        UiStyle.Jrpg -> BasicText(
            text,
            style = NumberStyle(color = Color(0xFFFFD166), fontSize = 22.sp).copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(3f, 3f))),
            modifier = place,
        )
        UiStyle.Eki -> BasicText(
            flapping(text, "seek"),
            style = NumberStyle(color = Color(0xFFFFB000), fontSize = 20.sp, bold = true),
            modifier = place.clip(RoundedCornerShape(4.dp)).background(Color(0xFF101214)).border(1.dp, Color(0xFF333333), RoundedCornerShape(4.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        )
        UiStyle.Konbini -> BasicText(
            text,
            style = NumberStyle(color = theme.paperInk, fontSize = 15.sp, bold = true),
            modifier = place.background(theme.paper).padding(horizontal = 14.dp, vertical = 8.dp),
        )
        UiStyle.Modern -> BasicText(
            text,
            style = TitleStyle(color = Color.White, fontSize = 16.sp),
            modifier = place.clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** Shown in the middle of the picture while paused and the controls are away. */
@Composable
internal fun BoxScope.LookPauseCard(at: String, total: String) {
    val style = Look.style
    val theme = LocalAppTheme.current
    val left = Modifier.align(Alignment.Center).lookOpen()
    when (style) {
        UiStyle.Tankobon -> Column(left, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clip(CutCornerShape(bottomEnd = 16.dp)).background(theme.ink).padding(3.dp)
                    .clip(CutCornerShape(bottomEnd = 14.dp)).background(theme.surface).padding(horizontal = 26.dp, vertical = 14.dp),
            ) {
                BasicText("間", style = TitleStyle(color = theme.foreground, fontSize = 44.sp))
                BasicText("PAUSE", style = TitleStyle(color = theme.foreground, fontSize = 14.sp))
            }
            BasicText("$at / $total", style = NumberStyle(color = Color.White, fontSize = 12.sp))
        }
        UiStyle.Modern -> Column(left, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
                BasicText("▶", style = TextStyle(color = InkDark, fontSize = 28.sp))
            }
            BasicText(
                "$at / $total",
                style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)).padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        UiStyle.Genga -> Column(left.background(Color(0xFFFBFAF3)).border(1.5.dp, InkDark).padding(horizontal = 16.dp, vertical = 10.dp)) {
            BasicText(
                "HOLD",
                style = androidx.compose.ui.text.TextStyle(color = theme.pencil, fontSize = 28.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold),
                modifier = Modifier.rotate(-6f),
            )
            BasicText("$at · frame ${framesOf(at)}", style = NumberStyle(color = InkDark, fontSize = 12.sp, bold = true))
        }
        UiStyle.Bunko -> {
            Box(
                Modifier.align(Alignment.TopEnd).padding(end = 40.dp).width(26.dp).height(170.dp).lookOpen().drawBehind {
                    val path = Path().apply {
                        moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height)
                        lineTo(size.width / 2, size.height * 0.88f); lineTo(0f, size.height); close()
                    }
                    drawPath(path, theme.error)
                },
            )
            Column(left, horizontalAlignment = Alignment.CenterHorizontally) {
                "栞をはさむ".forEach { BasicText(it.toString(), style = TitleStyle(color = Color.White, fontSize = 22.sp)) }
                Spacer(Modifier.height(6.dp))
                BasicText("Bookmarked at $at", style = TextStyle(color = Color.White, fontSize = 12.sp))
            }
        }
        UiStyle.Shinya -> {
            Row(Modifier.matchParentSize().lookOpen()) {
                listOf(0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0).forEach {
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(it).copy(alpha = 0.9f)))
                }
            }
            Column(left.background(Color.Black).padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText("しばらくお待ちください", style = TitleStyle(color = Color.White, fontSize = 15.sp))
                BasicText("PLEASE STAND BY · $at", style = NumberStyle(color = Color.White, fontSize = 13.sp))
            }
        }
        UiStyle.Jrpg -> Column(left.rpgWindow(theme).padding(horizontal = 18.dp, vertical = 12.dp)) {
            BasicText("PAUSE", style = NumberStyle(color = theme.accent, fontSize = 16.sp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BlinkingCursor(theme.accent, 12.sp)
                Spacer(Modifier.width(6.dp))
                BasicText("Resume", style = TitleStyle(color = theme.foreground, fontSize = 14.sp))
            }
            BasicText("$at / $total", style = NumberStyle(color = theme.foreground.copy(alpha = 0.7f), fontSize = 13.sp), modifier = Modifier.padding(start = 18.dp))
        }
        UiStyle.Eki -> Column(left.clip(RoundedCornerShape(8.dp)).background(Color(0xFF101214)).padding(horizontal = 14.dp, vertical = 10.dp)) {
            BasicText("● STOPPED", style = TitleStyle(color = Color(0xFFFF5D5D), fontSize = 13.sp))
            BasicText(at, style = NumberStyle(color = Color(0xFFFFB000), fontSize = 22.sp, bold = true))
            BasicText("$total terminus · resume ▶", style = TextStyle(color = Color(0xFFEEEEEE).copy(alpha = 0.7f), fontSize = 12.sp))
        }
        UiStyle.Konbini -> Column(left.width(200.dp).background(theme.paper).padding(horizontal = 14.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val ink = theme.paperInk
            BasicText("** ON HOLD **", style = NumberStyle(color = ink, fontSize = 12.sp, bold = true))
            DashedRule(ink, Modifier.fillMaxWidth().padding(vertical = 6.dp))
            Row(Modifier.fillMaxWidth()) {
                BasicText("WATCHED", style = NumberStyle(color = ink, fontSize = 12.sp), modifier = Modifier.weight(1f))
                BasicText(at, style = NumberStyle(color = ink, fontSize = 12.sp))
            }
            Row(Modifier.fillMaxWidth()) {
                BasicText("TOTAL", style = NumberStyle(color = ink, fontSize = 12.sp), modifier = Modifier.weight(1f))
                BasicText(total, style = NumberStyle(color = ink, fontSize = 12.sp))
            }
            BasicText("[ RESUME ]", style = NumberStyle(color = ink, fontSize = 12.sp, bold = true), modifier = Modifier.padding(top = 6.dp))
        }
        UiStyle.Stamp -> Box(left.clip(CircleShape).background(Color.White.copy(alpha = 0.85f))) {
            StampMark("休", theme.pencil, 120.dp, tilt = -10f, small = at)
        }
        UiStyle.Glass -> Column(left, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(78.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)).border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { BasicText("▶", style = TextStyle(color = Color.White, fontSize = 30.sp)) }
            BasicText(at, style = TitleStyle(color = Color.White, fontSize = 13.sp))
        }
    }
}

/** Frames at 24 a second for a "m:ss" or "h:mm:ss" clock. */
private fun framesOf(clock: String): Int =
    clock.split(':').mapNotNull { it.toIntOrNull() }.fold(0) { acc, n -> acc * 60 + n } * 24

/** The volume or brightness while swiping, on the side being swiped. */
@Composable
internal fun BoxScope.LookMeter(volume: Boolean, level: Float) {
    val style = Look.style
    val theme = LocalAppTheme.current
    val n = (level * 100).roundToInt().coerceIn(0, 100)
    val place = Modifier.align(if (volume) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 28.dp).lookOpen(slower = 0.7f)
    val label = if (volume) {
        when (style) {
            UiStyle.Tankobon, UiStyle.Stamp -> "音"
            UiStyle.Bunko -> "音量"
            UiStyle.Shinya -> "VOLUME"
            UiStyle.Jrpg -> "MP"
            UiStyle.Modern, UiStyle.Glass -> "🔊"
            else -> "VOL"
        }
    } else {
        when (style) {
            UiStyle.Tankobon, UiStyle.Stamp -> "光"
            UiStyle.Bunko -> "明"
            UiStyle.Shinya -> "BRIGHT"
            UiStyle.Jrpg -> "HP"
            UiStyle.Genga -> "EXP"
            UiStyle.Modern, UiStyle.Glass -> "☀"
            else -> "LUX"
        }
    }
    when (style) {
        UiStyle.Tankobon -> Column(place, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(34.dp).height(180.dp).border(3.dp, Color.White).background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier.fillMaxWidth().fillMaxHeight(level).background(InkDark).drawBehind {
                        val step = 6.dp.toPx()
                        var y = step / 2
                        while (y < size.height) {
                            var x = step / 2
                            while (x < size.width) { drawCircle(Color.White, 1.4.dp.toPx(), Offset(x, y)); x += step }
                            y += step
                        }
                    },
                )
            }
            BasicText(label, style = TitleStyle(color = Color.White, fontSize = 16.sp), modifier = Modifier.padding(top = 4.dp))
        }
        UiStyle.Modern, UiStyle.Glass -> Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = place.width(46.dp).height(180.dp).clip(CircleShape).background(Color.White.copy(alpha = if (style == UiStyle.Glass) 0.15f else 0.2f)),
        ) {
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(level).background(
                    if (style == UiStyle.Glass) Brush.verticalGradient(listOf(theme.accent, theme.primary)) else Brush.verticalGradient(listOf(Color.White, Color.White)),
                ),
            )
            BasicText(label, style = TextStyle(color = if (style == UiStyle.Glass) Color.White else InkDark, fontSize = 16.sp), modifier = Modifier.padding(bottom = 10.dp))
        }
        UiStyle.Genga -> Column(place.background(Color(0xFFFBFAF3)).border(1.5.dp, InkDark).padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(label, style = NumberStyle(color = InkDark, fontSize = 10.sp, bold = true))
            for (i in 11 downTo 0) {
                Box(Modifier.width(30.dp).height(12.dp).drawBehind {
                    drawLine(InkDark, Offset(0f, 0f), Offset(size.width, 0f), 1f)
                    if (i < level * 12) drawRect(theme.pencil.copy(alpha = 0.7f))
                })
            }
            BasicText("$n", style = androidx.compose.ui.text.TextStyle(color = theme.pencil, fontSize = 12.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold))
        }
        UiStyle.Bunko -> Column(place, horizontalAlignment = Alignment.CenterHorizontally) {
            (label + " " + KANJI_DIGITS[(n / 10).coerceIn(0, 10)]).filter { it != ' ' }.forEach {
                BasicText(it.toString(), style = TitleStyle(color = Color.White, fontSize = 20.sp))
            }
            Box(Modifier.padding(top = 8.dp).width(2.dp).height(120.dp).background(Color.White.copy(alpha = 0.3f)), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.width(2.dp).fillMaxHeight(level).background(Color.White))
            }
        }
        UiStyle.Shinya -> BasicText(
            "$label " + "|".repeat(n / 5) + "·".repeat(20 - n / 5) + " $n",
            style = NumberStyle(color = Color(0xFF33FF33), fontSize = 16.sp).copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF33FF33), Offset.Zero, 12f)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp).lookOpen(slower = 0.7f),
        )
        UiStyle.Jrpg -> Column(place.width(150.dp).rpgWindow(theme).padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row {
                BasicText(label, style = NumberStyle(color = theme.foreground, fontSize = 14.sp), modifier = Modifier.weight(1f))
                BasicText("$n/100", style = NumberStyle(color = theme.foreground, fontSize = 14.sp))
            }
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(8.dp).border(1.dp, theme.foreground)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(level).background(if (volume) Color(0xFF5AA9FF) else theme.success))
            }
        }
        UiStyle.Eki -> Column(place.clip(RoundedCornerShape(6.dp)).background(Color(0xFF101214)).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(label, style = NumberStyle(color = Color(0xFFFFB000), fontSize = 10.sp, bold = true))
            for (i in 9 downTo 0) {
                Box(Modifier.padding(top = 3.dp).width(26.dp).height(9.dp).clip(RoundedCornerShape(1.dp)).background(if (i < level * 10) Color(0xFFFFB000) else Color(0xFF2A2A2A)))
            }
            BasicText("$n", style = NumberStyle(color = Color(0xFFFFB000), fontSize = 10.sp, bold = true))
        }
        UiStyle.Konbini -> Column(place.width(150.dp).background(theme.paper).padding(horizontal = 10.dp, vertical = 8.dp)) {
            val ink = theme.paperInk
            Row {
                BasicText(label, style = NumberStyle(color = ink, fontSize = 12.sp, bold = true), modifier = Modifier.weight(1f))
                BasicText("$n%", style = NumberStyle(color = ink, fontSize = 12.sp))
            }
            BasicText("█".repeat(n / 10) + "░".repeat(10 - n / 10), style = NumberStyle(color = ink, fontSize = 12.sp))
        }
        UiStyle.Stamp -> Column(place, verticalArrangement = Arrangement.spacedBy(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (i in 4 downTo 0) {
                val on = i < level * 5
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(30.dp).clip(CircleShape)
                        .background(if (on) Color.White.copy(alpha = 0.85f) else Color.Transparent)
                        .border(2.dp, if (on) theme.pencil else Color.White.copy(alpha = 0.6f), CircleShape),
                ) { if (on) BasicText(label, style = androidx.compose.ui.text.TextStyle(color = theme.pencil, fontSize = 14.sp, fontFamily = YujiSyuku)) }
            }
        }
    }
}

