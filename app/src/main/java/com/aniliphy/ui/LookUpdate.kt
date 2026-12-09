package com.aniliphy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aniliphy.core.AppRelease
import com.aniliphy.core.AppUpdates
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/*
 * The new-version pop-up, drawn as each look would announce it (the approved preview, index.html): a manga panel
 * with a NEW! burst, a soft sheet, a retake on a key-frame sheet, a paperback with an obi, a late-night bulletin, a
 * party-menu dialogue, a departure board, a receipt, a stamp to collect, frosted glass. The words on the buttons and
 * what they do are the same in all of them.
 */

/** The release notes' lines, without Markdown's bullets, headings and bold. */
private fun noteLines(notes: String): List<String> =
    notes.lines()
        .map { it.trim().trimStart('-', '*', '•', '#', ' ').replace("**", "").replace("__", "").trim() }
        .filter { it.isNotEmpty() }

/** Opens itself once per launch when a newer version is known, as soon as the tabs show (never over a reader). */
@Composable
internal fun UpdateOnOpen() {
    val release = AppUpdate.available
    val locked = AppLock.locked
    LaunchedEffect(release?.version, locked) {
        if (release == null || locked || AppUpdate.laterThisRun) return@LaunchedEffect
        // After the look's intro has played.
        delay(1500)
        if (!AppUpdate.laterThisRun && AppUpdate.available != null && !AppLock.locked) AppUpdate.sheetOpen = true
    }
}

@Composable
internal fun UpdatePopup(release: AppRelease, installed: String) {
    val theme = LocalAppTheme.current
    val context = LocalContext.current
    val style = Look.style
    val notes = remember(release.notes) { noteLines(release.notes) }
    val mb = release.apkBytes.takeIf { it > 0 }?.let { "${AppUpdate.megabytes(it)} MB" }
    val primaryLabel = when {
        AppUpdate.downloading != null -> "Downloading..."
        release.apkUrl == null -> "Open on GitHub"
        style == UiStyle.Eki -> "Board · Download"
        style == UiStyle.Konbini -> "DOWNLOAD & INSTALL"
        else -> "Download and install"
    }
    val actions = UpdateActions(
        install = { AppUpdate.install(context) },
        later = { AppUpdate.later() },
        skip = { AppUpdate.skip(context) },
        github = { context.openLink(release.pageUrl) },
    )
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val main = Modifier.focusRequester(focus)
    when (style) {
        UiStyle.Tankobon -> Box {
            Column(
                Modifier
                    .padding(top = 18.dp)
                    .fillMaxWidth()
                    .clip(CutCornerShape(bottomEnd = 22.dp))
                    .background(theme.ink)
                    .padding(3.dp)
                    .clip(CutCornerShape(bottomEnd = 20.dp))
                    .background(theme.surface)
                    .drawBehind {
                        // Screentone in the top corner.
                        val step = 7.dp.toPx()
                        var y = step / 2
                        while (y < 90.dp.toPx()) {
                            var x = size.width - 120.dp.toPx()
                            while (x < size.width) {
                                val fade = ((x - (size.width - 120.dp.toPx())) / 120.dp.toPx()) * (1f - y / 90.dp.toPx())
                                drawCircle(theme.ink.copy(alpha = 0.2f * fade), 1.2.dp.toPx(), Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                    .padding(18.dp),
            ) {
                BasicText("$installed → ${release.version}", style = NumberStyle(color = theme.accent, fontSize = 12.sp, bold = true))
                BasicText("A new volume\nis out", style = TitleStyle(color = theme.foreground, fontSize = 26.sp, lineHeight = 28.sp))
                Notes(notes, theme.foreground)
                PrimaryButton(primaryLabel, actions.install, main)
                Progress(theme.ink)
                Links(actions, theme.foreground)
            }
            Burst("NEW!", theme.accent, Color(0xFF111111), Modifier.align(Alignment.TopEnd).offset(x = (-10).dp).rotate(8f))
        }
        UiStyle.Modern -> Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(theme.surface).padding(22.dp),
        ) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(theme.primary, theme.accent))),
                contentAlignment = Alignment.Center,
            ) { BasicText("a", style = TitleStyle(color = Color.White, fontSize = 22.sp)) }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText("Version ${release.version}", style = TextStyle(color = theme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                if (mb != null) {
                    Spacer(Modifier.width(6.dp))
                    BasicText(
                        mb,
                        style = TextStyle(color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clip(CircleShape).background(theme.accent.copy(alpha = 0.2f)).padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
            BasicText("Update available", style = TitleStyle(color = theme.foreground, fontSize = 24.sp))
            Notes(notes, theme.foreground)
            PrimaryButton(primaryLabel, actions.install, main)
            Progress(theme.primary)
            Links(actions, theme.foreground, center = true)
        }
        UiStyle.Genga -> Column(Modifier.fillMaxWidth().background(theme.surface).border(1.5.dp, theme.ink)) {
            Row(Modifier.fillMaxWidth().border(1.5.dp, theme.ink)) {
                listOf("CUT 090", "RETAKE").forEach {
                    BasicText(
                        it,
                        style = TitleStyle(color = theme.foreground, fontSize = 11.sp),
                        modifier = Modifier.drawBehind {
                            drawLine(theme.ink, Offset(size.width, 0f), Offset(size.width, size.height), 1.5.dp.toPx())
                        }.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
                BasicText(
                    "$installed → ${release.version}",
                    style = NumberStyle(color = theme.foreground, fontSize = 11.sp).copy(textAlign = TextAlign.End),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
            Column(Modifier.padding(14.dp)) {
                BasicText("New take ready", style = TitleStyle(color = theme.foreground, fontSize = 26.sp))
                BasicText(
                    "← OK to replace!",
                    style = androidx.compose.ui.text.TextStyle(color = theme.pencil, fontSize = 15.sp, fontFamily = Kalam, fontWeight = FontWeight.Bold),
                    modifier = Modifier.rotate(-4f),
                )
                Notes(notes, theme.foreground, mark = "✓", markColor = theme.pencil)
                PrimaryButton(primaryLabel.uppercase(), actions.install, main)
                Progress(theme.pencil)
                Links(actions, theme.foreground)
            }
        }
        UiStyle.Bunko -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)).background(theme.surface)) {
            Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    BasicText("VOL. ${release.version}", style = NumberStyle(color = theme.foreground.copy(alpha = 0.7f), fontSize = 11.sp))
                    BasicText("A new edition", style = TitleStyle(color = theme.foreground, fontSize = 23.sp))
                    Notes(notes, theme.foreground)
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.drawBehind {
                        drawLine(theme.foreground.copy(alpha = 0.4f), Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
                    }.padding(start = 10.dp),
                ) {
                    "新刊".forEach { BasicText(it.toString(), style = TitleStyle(color = theme.primary, fontSize = 22.sp)) }
                }
            }
            Box(Modifier.padding(horizontal = 18.dp)) { Progress(theme.primary) }
            Column(Modifier.fillMaxWidth().background(theme.accent).padding(horizontal = 18.dp, vertical = 10.dp)) {
                BasicText("Out now" + (mb?.let { " · $it" } ?: ""), style = TitleStyle(color = Color(0xFF111111), fontSize = 15.sp))
                BasicText("Replaces $installed", style = TextStyle(color = Color(0xFF111111), fontSize = 11.sp))
                Spacer(Modifier.height(8.dp))
                BasicText(
                    primaryLabel,
                    style = TitleStyle(color = Color(0xFF111111), fontSize = 13.sp).copy(textAlign = TextAlign.Center),
                    modifier = main.fillMaxWidth().border(1.dp, Color(0xFF111111)).clickable(enabled = AppUpdate.downloading == null, onClick = actions.install).padding(8.dp),
                )
            }
            Box(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) { Links(actions, theme.foreground) }
        }
        UiStyle.Shinya -> Column(
            Modifier.fillMaxWidth().background(Color(0xFF05060A)).drawBehind {
                drawLine(theme.error, Offset(0f, 0f), Offset(size.width, 0f), 6.dp.toPx())
                drawLine(theme.error, Offset(0f, size.height), Offset(size.width, size.height), 6.dp.toPx())
                var y = 0f
                while (y < size.height) {
                    drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
                    y += 3.dp.toPx()
                }
            },
        ) {
            Row(Modifier.fillMaxWidth().background(theme.error).padding(horizontal = 12.dp, vertical = 5.dp)) {
                BasicText("臨時ニュース · BULLETIN", style = TitleStyle(color = Color.White, fontSize = 13.sp), modifier = Modifier.weight(1f))
                BasicText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), style = NumberStyle(color = Color.White, fontSize = 13.sp))
            }
            Column(Modifier.padding(16.dp)) {
                BasicText(
                    "ON AIR",
                    style = NumberStyle(color = theme.error, fontSize = 14.sp),
                    modifier = Modifier.border(2.dp, theme.error).padding(horizontal = 6.dp, vertical = 1.dp),
                )
                Spacer(Modifier.height(8.dp))
                TelopText("New version\nnow broadcasting", 22.sp, Color.White, theme.deepPrimary, maxLines = 2)
                BasicText("$installed ▶ ${release.version}", style = NumberStyle(color = Color(0xFFFFD166), fontSize = 15.sp))
                Notes(notes, Color(0xFFDDDDDD))
                PrimaryButton(primaryLabel, actions.install, main)
                Progress(theme.error)
                Links(actions, Color(0xFFBBBBBB))
            }
            BasicText(
                (listOf("aniliphy ${release.version} is out") + listOfNotNull(mb) + notes.take(4)).joinToString("  ·  "),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                style = TitleStyle(color = Color.Black, fontSize = 12.sp),
                modifier = Modifier.fillMaxWidth().background(Color(0xFFFFD166)).padding(horizontal = 8.dp, vertical = 4.dp).lookTicker(),
            )
        }
        UiStyle.Jrpg -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().rpgWindow(theme).padding(14.dp)) {
                BasicText("A new version of aniliphy appeared!", style = TextStyle(color = theme.foreground, fontSize = 14.sp, lineHeight = 21.sp))
                Row {
                    BasicText(release.version, style = NumberStyle(color = theme.accent, fontSize = 14.sp))
                    BasicText(" wants to join your party.", style = TextStyle(color = theme.foreground, fontSize = 14.sp))
                }
                Notes(notes, theme.foreground)
                AppUpdate.downloading?.let { (done, total) ->
                    Row {
                        BasicText("INSTALLING…", style = NumberStyle(color = theme.foreground, fontSize = 13.sp), modifier = Modifier.weight(1f))
                        if (total > 0) BasicText("EXP ${(done * 100 / total)}%", style = NumberStyle(color = theme.foreground, fontSize = 13.sp))
                    }
                }
                Progress(theme.success, showWhen = true)
            }
            Column(Modifier.align(Alignment.End).fillMaxWidth(0.62f).rpgWindow(theme).padding(horizontal = 14.dp, vertical = 10.dp)) {
                var cursor by remember { mutableStateOf(0) }
                listOf(
                    (if (release.apkUrl == null) "GitHub" else "Install") to actions.install,
                    "Later" to actions.later,
                    "Skip" to actions.skip,
                    "GitHub" to actions.github,
                ).distinctBy { it.first }.forEachIndexed { i, (label, act) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = (if (i == 0) main else Modifier).fillMaxWidth().clickable { cursor = i; act() }.padding(vertical = 3.dp),
                    ) {
                        BlinkingCursor(theme.accent, 11.sp, visible = i == cursor)
                        Spacer(Modifier.width(6.dp))
                        BasicText(label, style = TitleStyle(color = theme.foreground.copy(alpha = if (i == cursor) 1f else 0.7f), fontSize = 14.sp))
                    }
                }
            }
            AppUpdate.problem?.let { BasicText(it, style = TextStyle(color = theme.error, fontSize = 13.sp)) }
        }
        UiStyle.Eki -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF101214)).border(1.dp, Color(0xFF333333), RoundedCornerShape(8.dp))) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1D2124)).padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                LineBadge("AN", (release.version.split('.').getOrNull(1) ?: "0").padStart(2, '0'), theme.primary, 34.dp)
                Spacer(Modifier.width(8.dp))
                BasicText("NEXT DEPARTURE", style = TitleStyle(color = Color(0xFFF2F2F2), fontSize = 12.sp), modifier = Modifier.weight(1f))
                BasicText("NOW", style = TitleStyle(color = Color(0xFF5FD068), fontSize = 12.sp), modifier = Modifier.lookBlink())
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                BasicText(
                    flapping(release.version, "update-${release.version}"),
                    style = NumberStyle(color = Color(0xFFFFB000), fontSize = 17.sp, bold = true),
                    modifier = Modifier.clip(RoundedCornerShape(2.dp)).background(Color(0xFF1B1B1B)).padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    BasicText("aniliphy", style = TitleStyle(color = Color(0xFFF2F2F2), fontSize = 20.sp))
                    BasicText(
                        ("FROM $installed" + (mb?.let { " · $it" } ?: "")).uppercase(),
                        style = TextStyle(color = Color(0xFFF2F2F2).copy(alpha = 0.6f), fontSize = 11.sp),
                    )
                }
                BasicText(
                    "GITHUB",
                    style = TitleStyle(color = Color(0xFF111111), fontSize = 11.sp),
                    modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(theme.primary).padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            Column(Modifier.padding(horizontal = 12.dp)) {
                Notes(notes, Color(0xFFCCCCCC), mark = "■", markColor = Color(0xFFFFB000))
                PrimaryButton(primaryLabel.uppercase(), actions.install, main, color = Color(0xFFFFB000))
                Progress(Color(0xFFFFB000))
                Links(actions, Color(0xFFBBBBBB))
            }
        }
        UiStyle.Konbini -> Column(
            Modifier.padding(horizontal = 18.dp).fillMaxWidth().background(theme.paper).padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val ink = theme.paperInk
            BasicText("ANILIPHY MART", style = TitleStyle(color = ink, fontSize = 18.sp))
            BasicText(
                "GitHub branch · " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                style = NumberStyle(color = ink.copy(alpha = 0.7f), fontSize = 10.sp),
            )
            DashedRule(ink, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            ReceiptLine("NEW VERSION", release.version, ink)
            notes.take(5).forEach { ReceiptLine(it.uppercase(), "x1", ink) }
            DashedRule(ink, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            if (mb != null) ReceiptLine("TOTAL", mb, ink, bold = true)
            Barcode(ink, Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp).height(34.dp))
            BasicText("your old one: $installed", style = NumberStyle(color = ink.copy(alpha = 0.7f), fontSize = 10.sp))
            Spacer(Modifier.height(6.dp))
            BasicText(
                primaryLabel,
                style = NumberStyle(color = ink, fontSize = 13.sp, bold = true).copy(textAlign = TextAlign.Center),
                modifier = main.fillMaxWidth().border(2.dp, ink).clickable(enabled = AppUpdate.downloading == null, onClick = actions.install).padding(8.dp),
            )
            Progress(ink)
            Links(actions, ink, center = true)
        }
        UiStyle.Stamp -> Box {
            Column(
                Modifier
                    .padding(top = 30.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(theme.surface)
                    .dashedBorder(theme.foreground.copy(alpha = 0.35f), 22.dp)
                    .padding(18.dp),
            ) {
                BasicText("New stamp to collect", style = TextStyle(color = theme.foreground.copy(alpha = 0.7f), fontSize = 12.sp))
                BasicText("Version ${release.version}", style = TitleStyle(color = theme.foreground, fontSize = 23.sp), modifier = Modifier.fillMaxWidth(0.6f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    listOf(installed to true, release.version to false).forEach { (v, got) ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).then(
                                if (got) Modifier.border(2.dp, theme.pencil, CircleShape) else Modifier.dashedBorder(theme.foreground.copy(alpha = 0.45f), 17.dp),
                            ),
                            contentAlignment = Alignment.Center,
                        ) { BasicText(v, maxLines = 1, style = TextStyle(color = if (got) theme.pencil else theme.foreground.copy(alpha = 0.6f), fontSize = 8.sp, fontWeight = FontWeight.Bold)) }
                    }
                }
                Notes(notes, theme.foreground)
                PrimaryButton(primaryLabel, actions.install, main, color = theme.pencil)
                Progress(theme.pencil)
                Links(actions, theme.foreground)
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(end = 14.dp).stampDown("update-${release.version}").clip(CircleShape).background(theme.surface.copy(alpha = 0.7f)),
            ) { StampMark("新", theme.pencil, 96.dp, tilt = -12f, small = release.version) }
        }
        UiStyle.Glass -> Column(
            Modifier.fillMaxWidth().glass(theme, RoundedCornerShape(30.dp)).padding(22.dp),
        ) {
            BasicText("$installed → ${release.version}" + (mb?.let { " · $it" } ?: ""), style = TextStyle(color = theme.ink.copy(alpha = 0.75f), fontSize = 12.sp))
            BasicText("A new aniliphy", style = TitleStyle(color = theme.ink, fontSize = 25.sp))
            Box(
                Modifier.padding(top = 10.dp).fillMaxWidth().height(70.dp).clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(theme.primary, theme.accent, theme.secondary))),
                contentAlignment = Alignment.BottomStart,
            ) {
                BasicText(release.version.split('.').take(2).joinToString("."), style = TitleStyle(color = Color.White, fontSize = 28.sp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
            Notes(notes, theme.ink)
            PrimaryButton(primaryLabel, actions.install, main)
            Progress(theme.ink)
            Links(actions, theme.ink, center = true)
        }
    }
}

private class UpdateActions(val install: () -> Unit, val later: () -> Unit, val skip: () -> Unit, val github: () -> Unit)

@Composable
private fun ColumnScope.Notes(notes: List<String>, color: Color, mark: String = "·", markColor: Color = color) {
    Column(Modifier.padding(top = 8.dp, bottom = 12.dp).heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
        if (notes.isEmpty()) BasicText("No notes for this version.", style = TextStyle(color = color.copy(alpha = 0.7f), fontSize = 12.5.sp))
        notes.forEach { line ->
            Row {
                BasicText(mark, style = TextStyle(color = markColor, fontSize = 12.5.sp), modifier = Modifier.width(12.dp))
                BasicText(line, style = TextStyle(color = color.copy(alpha = 0.88f), fontSize = 12.5.sp, lineHeight = 18.sp))
            }
        }
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier, color: Color = LocalAppTheme.current.primary) {
    PillButton(label, onClick = onClick, enabled = AppUpdate.downloading == null, modifier = modifier.fillMaxWidth(), color = color)
}

/** The download's progress and any trouble; nothing while idle. */
@Composable
private fun Progress(color: Color, showWhen: Boolean = true) {
    val theme = LocalAppTheme.current
    AppUpdate.downloading?.let { (done, total) ->
        if (!showWhen) return@let
        Column(Modifier.padding(top = 8.dp)) {
            Box(Modifier.fillMaxWidth().height(5.dp).background(theme.foreground.copy(alpha = 0.14f))) {
                if (total > 0) Box(Modifier.fillMaxWidth((done.toFloat() / total).coerceIn(0f, 1f)).height(5.dp).background(color))
            }
            BasicText(
                "${AppUpdate.megabytes(done)} / ${if (total > 0) AppUpdate.megabytes(total) else "?"} MB · then Android asks to install it",
                style = NumberStyle(color = theme.foreground.copy(alpha = 0.65f), fontSize = 10.5.sp),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    AppUpdate.problem?.let {
        BasicText(it, style = TextStyle(color = theme.error, fontSize = 13.sp), modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Links(actions: UpdateActions, color: Color, center: Boolean = false) {
    Row(
        horizontalArrangement = if (center) Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        listOf("Later" to actions.later, "Skip this version" to actions.skip, "GitHub" to actions.github).forEach { (label, act) ->
            BasicText(
                label,
                maxLines = 1,
                style = TextStyle(color = color.copy(alpha = 0.75f), fontSize = 12.5.sp),
                modifier = Modifier.clickable(onClick = act).padding(vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun ReceiptLine(left: String, right: String, ink: Color, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        BasicText(left, maxLines = 1, overflow = TextOverflow.Ellipsis, style = NumberStyle(color = ink, fontSize = if (bold) 14.sp else 11.5.sp, bold = bold), modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        BasicText(right, maxLines = 1, style = NumberStyle(color = ink, fontSize = if (bold) 14.sp else 11.5.sp, bold = bold))
    }
}

@Composable
private fun Barcode(ink: Color, modifier: Modifier) {
    Box(modifier.drawBehind {
        val widths = intArrayOf(2, 1, 1, 3, 1, 2, 2, 1, 3, 1, 1, 2)
        var x = 0f
        var i = 0
        val unit = 1.2.dp.toPx()
        while (x < size.width) {
            val w = widths[i % widths.size] * unit
            if (i % 2 == 0) drawRect(ink, Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height))
            x += w
            i++
        }
    })
}

/** Tankōbon's burst balloon. */
@Composable
private fun Burst(text: String, fill: Color, ink: Color, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(width = 96.dp, height = 56.dp).drawBehind {
            val pts = floatArrayOf(.50f, 0f, .61f, .22f, .85f, .08f, .78f, .34f, 1f, .40f, .80f, .58f, .96f, .82f, .70f, .76f, .60f, 1f, .48f, .78f, .26f, .96f, .28f, .72f, .02f, .76f, .18f, .54f, 0f, .34f, .24f, .30f, .14f, .06f, .38f, .20f)
            val path = Path()
            for (i in pts.indices step 2) {
                val p = Offset(pts[i] * size.width, pts[i + 1] * size.height)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, fill)
            drawPath(path, ink, style = Stroke(2.dp.toPx()))
        },
    ) { BasicText(text, style = TitleStyle(color = ink, fontSize = 15.sp)) }
}

/** A dashed rounded outline (Stamp's cards). */
private fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    val r = radius.toPx()
    drawRoundRect(
        color,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
        style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

/** Eki's NOW lamp, on and off once a second. */
@Composable
private fun Modifier.lookBlink(): Modifier {
    if (!LookPrefs.uiMotion) return this
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "now")
    val phase by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "now",
    )
    return graphicsLayer { alpha = if (phase < 0.5f) 1f else 0.25f }
}

/** Shin'ya's ticker: the line runs right to left under the bulletin. */
private fun Modifier.lookTicker(): Modifier =
    if (!LookPrefs.uiMotion) this else basicMarquee(iterations = Int.MAX_VALUE, velocity = 40.dp)
