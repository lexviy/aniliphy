package com.aniliphy.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.filter

internal data class CoverStyle(val corners: CoverCorners, val layout: CoverLayout)

internal val LocalCoverStyle = compositionLocalOf { CoverStyle(CoverCorners.Rounded, CoverLayout.Grid) }

@Composable
internal fun ProvideCoverStyle(appearance: AppearanceState, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalCoverStyle provides CoverStyle(appearance.coverCorners, appearance.coverLayout),
        content = content,
    )
}

internal fun Context.showToast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

internal fun Context.openLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        showToast("No browser found")
    }
}

@Composable
internal fun Cover(
    url: String?,
    modifier: Modifier = Modifier,
    /** Whether this cover flies between the tapped card and the media page (Tankōbon). */
    shared: Boolean = false,
) {
    val shape = when {
        LocalCoverStyle.current.corners != CoverCorners.Rounded -> RectangleShape
        else -> coverShape()
    }
    // While it loads, the look's placeholder; when it arrives from the network or disk (not the memory cache, which
    // would replay it on every scroll back), the look's entrance.
    var loading by remember(url) { androidx.compose.runtime.mutableStateOf(false) }
    val arrive = remember(url) { androidx.compose.animation.core.Animatable(1f) }
    val style = Look.spec.motion
    val ink = LocalAppTheme.current.error
    val coverArrivals = androidx.compose.runtime.rememberCoroutineScope()
    Box(modifier.sharedCover(shared).clip(shape).background(LocalAppTheme.current.panel)) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onState = { state ->
                loading = state is coil3.compose.AsyncImagePainter.State.Loading
                if (state is coil3.compose.AsyncImagePainter.State.Success && entrancesOn && LookEnter.mode != EnterMode.Off &&
                    state.result.dataSource != coil3.decode.DataSource.MEMORY_CACHE && state.result.dataSource != coil3.decode.DataSource.MEMORY
                ) {
                    coverArrivals.launch {
                        arrive.snapTo(0f)
                        val (ms, easing) = enterTiming(style)
                        arrive.animateTo(1f, androidx.compose.animation.core.tween(Motion.ms(ms), easing = easing))
                    }
                }
            },
            modifier = Modifier.matchParentSize().lookEntering(style, ink) { arrive.value },
        )
        if (loading) LookCoverPlaceholder(Modifier.matchParentSize())
    }
}


@Composable
internal fun CoverCard(
    title: String,
    subtitle: String?,
    url: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = LocalCoverStyle.current.layout == CoverLayout.List,
    detail: String? = null,
    repeats: Int = 0,
    /** Holding the card, when it does something else than tapping it. */
    onLongClick: (() -> Unit)? = null,
    /** Whether holding opens a page (so the cover flies there) or only shows something over this one, like a menu. */
    holdOpensPage: Boolean = true,
    /** The AniList title shown, so the cover can mark whether it's on your list and how far along you are. */
    mediaId: Int? = null,
    /** A short notice in the cover's corner, like "New volume". */
    badge: String? = null,
    /** Time until the next episode. Tankōbon prints it on the cover; Classic shows it as [detail]. */
    countdown: String? = null,
    /** Something under the text, like Genga's timing-sheet strip. */
    footer: (@Composable () -> Unit)? = null,
    /** The title whose favourite star to show; your own list passes it without [mediaId], having no list marks. */
    favouriteOf: Int? = mediaId,
) {
    val theme = LocalAppTheme.current
    val onList = mediaId?.let { LocalAniList.current.entryFor(it) }
    val favourite = favouriteOf?.let { LocalAniList.current.onList.isFavourite(it) } == true
    val titleStyle = TextStyle(color = theme.foreground, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    val subtitleStyle = TextStyle(color = theme.foreground.copy(alpha = 0.72f), fontSize = 11.sp)
    val detailStyle = NumberStyle(color = theme.primary, fontSize = 11.sp, bold = true)
    val card = remember { Any() }
    val flies = SharedCover.card === card
    val insidePages = LocalPageScope.current != null
    val tap = {
        SharedCover.take(card, url, acrossTabs = false)
        onClick()
    }
    // Holding a card on the Anime, Manga and Light Novel tabs opens it on AniList, so the cover flies there too.
    val hold = onLongClick?.let { open ->
        {
            if (holdOpensPage) SharedCover.take(card, url, acrossTabs = !insidePages)
            open()
        }
    }
    val shownDetail = if (Look.countdownOnCover || countdown == null) detail else listOfNotNull(detail, countdown).joinToString(" · ")
    if (wide) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth()
                .pressableClipped(lookShape(10.dp), tap, hold)
                .background(theme.surface.copy(alpha = 0.72f), lookShape(10.dp))
                .padding(8.dp),
        ) {
            Box(Modifier.width(56.dp).height(80.dp)) {
                Cover(url, Modifier.fillMaxSize(), shared = flies)
                if (repeats > 0) RepeatBadge(repeats, Modifier.align(Alignment.TopStart).padding(3.dp), 18.dp)
                badge?.let { NewBadge(it, Modifier.align(Alignment.TopEnd).padding(3.dp), fontSize = 8.sp) }
                if (favourite) FavouriteMark(compact = true, belowBadge = badge != null)
                if (Look.countdownOnCover && countdown != null) CoverCountdown(countdown, compact = true)
                onList?.let { ListMark(it, compact = true) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BasicText(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = titleStyle)
                if (!subtitle.isNullOrEmpty()) BasicText(subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis, style = subtitleStyle)
                if (!shownDetail.isNullOrEmpty()) BasicText(shownDetail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = detailStyle)
            }
        }
    } else {
        Column(modifier.pressableClipped(RoundedCornerShape(14.dp), tap, hold)) {
            Box(Modifier.fillMaxWidth().aspectRatio(0.7f)) {
                Cover(url, Modifier.fillMaxSize(), shared = flies)
                if (repeats > 0) RepeatBadge(repeats, Modifier.align(Alignment.TopStart).padding(5.dp))
                badge?.let { NewBadge(it, Modifier.align(Alignment.TopEnd).padding(5.dp)) }
                if (favourite) FavouriteMark(compact = false, belowBadge = badge != null)
                if (Look.countdownOnCover && countdown != null) CoverCountdown(countdown, compact = false)
                onList?.let { ListMark(it, compact = false) }
            }
            Spacer(Modifier.height(5.dp))
            BasicText(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = titleStyle)
            if (!subtitle.isNullOrEmpty()) BasicText(subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis, style = subtitleStyle)
            if (!shownDetail.isNullOrEmpty()) BasicText(shownDetail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = detailStyle)
            footer?.invoke()
        }
    }
}

/** A cover on the Anime and Manga tabs: where you are, how far through, and whether something new came out. */
@Composable
internal fun ProgressCard(
    title: String,
    cover: String?,
    place: String,
    percent: Int?,
    newLabel: String?,
    repeats: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    /** The AniList title, for the favourite star. */
    mediaId: Int? = null,
) {
    val theme = LocalAppTheme.current
    val tankobon = Look.tankobon
    val favourite = mediaId?.let { LocalAniList.current.onList.isFavourite(it) } == true
    val card = remember { Any() }
    val hold = {
        SharedCover.take(card, cover, acrossTabs = true)
        onLongClick()
    }
    Column(Modifier.pressableClipped(RoundedCornerShape(14.dp), onClick, hold)) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.7f)) {
            Cover(cover, Modifier.fillMaxSize(), shared = SharedCover.card === card)
            if (repeats > 0) RepeatBadge(repeats, Modifier.align(Alignment.TopStart).padding(5.dp))
            val badgeStart = tankobon && repeats == 0
            newLabel?.let { NewBadge(it, Modifier.align(if (badgeStart) Alignment.TopStart else Alignment.TopEnd).padding(if (badgeStart) 7.dp else 5.dp)) }
            if (favourite) FavouriteMark(compact = false, belowBadge = newLabel != null && !badgeStart)
            if (percent != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(if (tankobon) 8.dp else 4.dp)
                        .background(Color.Black.copy(alpha = 0.55f)),
                ) {
                    val fill = fillOnShow(percent / 100f)
                    Box(
                        Modifier
                            .fillMaxWidth(fill)
                            .fillMaxHeight()
                            .background(theme.primary)
                            .then(if (tankobon) Modifier.screentone(theme.background.copy(alpha = 0.55f), spacing = 4.dp, radius = 0.8.dp) else Modifier),
                    )
                }
            }
        }
        Spacer(Modifier.height(if (tankobon) 6.dp else 5.dp))
        BasicText(
            title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(color = if (tankobon) theme.ink else theme.foreground, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        )
        if (!Look.modern) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                BasicText(place, maxLines = 1, overflow = TextOverflow.Ellipsis, style = NumberStyle(color = theme.foreground.copy(alpha = 0.72f), fontSize = 11.sp), modifier = Modifier.weight(1f))
                if (percent != null) BasicText("$percent%", maxLines = 1, style = NumberStyle(color = theme.primary, fontSize = 11.sp, bold = true))
            }
        } else {
            if (place.isNotEmpty()) {
                BasicText(place, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = theme.foreground.copy(alpha = 0.72f), fontSize = 11.sp))
            }
            if (percent != null) {
                BasicText("$percent% complete", maxLines = 1, style = TextStyle(color = theme.primary, fontSize = 11.sp, fontWeight = FontWeight.Medium))
            }
        }
    }
}

/** Tankōbon's countdown printed on a cover's lower edge, like a caption box. */
@Composable
internal fun CountdownTag(text: String, modifier: Modifier = Modifier, fontSize: TextUnit = 11.sp) {
    val theme = LocalAppTheme.current
    // Shrinks rather than cutting the hours off when the text size is Large.
    BasicText(
        text,
        maxLines = 1,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = fontSize),
        style = NumberStyle(color = theme.background, fontSize = fontSize, bold = true),
        modifier = modifier
            .clip(CutCornerShape(topEnd = 0.dp, bottomEnd = 6.dp))
            .background(theme.primary)
            .padding(start = 6.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
    )
}

/**
 * The notice in a cover's corner, like "New chapter" on the manga tab: a tilted red label under Tankōbon, a slanted
 * sticker in the theme's accent under Modern.
 */
@Composable
internal fun NewBadge(text: String, modifier: Modifier = Modifier, fontSize: TextUnit = 10.sp) {
    val theme = LocalAppTheme.current
    if (Look.tankobon) {
        BasicText(
            text.uppercase(),
            style = NumberStyle(color = Color.White, fontSize = fontSize * 0.9f, bold = true),
            modifier = modifier
                .rotate(-4f)
                .background(theme.error)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    } else if (Look.modern) {
        BasicText(
            text.uppercase(),
            style = TitleStyle(color = theme.background, fontSize = fontSize * 0.95f),
            modifier = modifier
                .clip(SkewShape)
                .background(theme.accent)
                .padding(horizontal = 9.dp, vertical = 2.dp),
        )
    } else {
        StyledNewBadge(text, modifier, fontSize)
    }
}

@Composable
internal fun RepeatBadge(count: Int, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(size)
            .clip(RoundedCornerShape(percent = 50))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(start = size * 0.12f, end = size * 0.3f)
            .semantics { contentDescription = if (count == 1) "Repeated once" else "Repeated $count times" },
    ) {
        Canvas(Modifier.size(size * 0.72f)) {
            val stroke = this.size.minDimension * 0.14f
            val radius = this.size.minDimension / 2f - stroke * 1.4f
            val center = this.center
            drawArc(
                color = Color.White,
                startAngle = -60f,
                sweepAngle = 300f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = StrokeCap.Round),
            )
            val angle = Math.toRadians(240.0)
            val out = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            val along = Offset(-out.y, out.x)
            val end = center + out * radius
            val head = stroke * 1.9f
            val arrow = androidx.compose.ui.graphics.Path().apply {
                moveTo((end + along * head).x, (end + along * head).y)
                lineTo((end + out * head).x, (end + out * head).y)
                lineTo((end - out * head).x, (end - out * head).y)
                close()
            }
            drawPath(arrow, Color.White)
        }
        Spacer(Modifier.width(size * 0.08f))
        BasicText(
            count.toString(),
            style = TextStyle(color = Color.White, fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
internal fun <T> CoverRow(
    title: String,
    items: List<T>,
    key: (T) -> Any,
    state: LazyListState = rememberLazyListState(),
    number: Int? = null,
    card: @Composable (T) -> Unit,
) {
    SectionTitle(title, number)
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(items.distinctBy(key), key = { _, item -> key(item) }) { index, item ->
            Box(Modifier.width(RowCardWidth)) { card(item) }
        }
    }
}

internal val RowCardWidth: Dp = 112.dp

@Composable
internal fun MenuButton(onClick: () -> Unit) {
    val color = LocalAppTheme.current.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(buttonShape())
            .background(LocalAppTheme.current.surface)
            .clickable(role = Role.Button, onClickLabel = "Open sections", onClick = onClick),
    ) {
        Canvas(Modifier.size(24.dp)) {
            val u = size.minDimension / 24f
            listOf(6f, 12f, 18f).forEach { y ->
                drawLine(color, Offset(3.5f * u, y * u), Offset(20.5f * u, y * u), 2f * u, StrokeCap.Round)
            }
        }
    }
}

@Composable
internal fun SearchField(
    text: String,
    onText: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    /** Shown at the end while the field is empty, like the picture search on Home. */
    idle: (@Composable () -> Unit)? = null,
) {
    val theme = LocalAppTheme.current
    InputBox(text, onText, hint, modifier.height(44.dp), leading = { SearchLead(text.isNotEmpty()) }, trailing = {
        if (text.isEmpty()) idle?.invoke()
        if (text.isNotEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Clear search") { onText("") },
            ) {
                Canvas(Modifier.size(14.dp)) {
                    val end = size.minDimension
                    drawLine(theme.foreground, Offset.Zero, Offset(end, end), 1.8.dp.toPx(), StrokeCap.Round)
                    drawLine(theme.foreground, Offset(end, 0f), Offset(0f, end), 1.8.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    })
}

@Composable
internal fun InputBox(
    text: String,
    onText: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    background: Color = LocalAppTheme.current.surface,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    /** More than one line, for longer text like notes; the box grows up to [maxLines]. */
    maxLines: Int = 1,
) {
    val theme = LocalAppTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(lookShape(12.dp))
            .background(background)
            .padding(start = 14.dp, end = 4.dp),
    ) {
        leading()
        Box(Modifier.weight(1f).padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) {
                BasicText(hint, maxLines = 1, style = TextStyle(color = theme.foreground.copy(alpha = 0.55f), fontSize = 14.sp))
            }
            BasicTextField(
                value = text,
                onValueChange = onText,
                singleLine = maxLines == 1,
                maxLines = maxLines,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = visualTransformation,
                textStyle = TextStyle(color = theme.foreground, fontSize = 14.sp),
                cursorBrush = SolidColor(theme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        trailing()
    }
}

@Composable
internal fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
    /** A number after the label, like "ep 13" on Watch, in the number face. */
    extra: String? = null,
    /** The button's colour; the theme's primary when not given. */
    color: Color = LocalAppTheme.current.primary,
    /** The look's small motion on it (LookAlive.kt): for the page's main button only. */
    alive: Boolean = false,
) {
    val theme = LocalAppTheme.current
    val style = Look.style
    // Shin'ya puts white captions on a darkened primary, so they always read.
    val fill = if (style == UiStyle.Shinya && color == theme.primary) theme.deepPrimary else color
    val outlined = !filled && style in OUTLINED_BUTTONS
    val background = when {
        filled -> fill
        outlined -> theme.background
        style == UiStyle.Glass -> theme.glassPanel
        else -> androidx.compose.ui.graphics.lerp(theme.surface, color, 0.18f)
    }
    val text = when {
        filled && style == UiStyle.Shinya -> Color.White
        filled -> theme.background
        style == UiStyle.Glass -> theme.ink
        else -> color
    }
    val shape = if (Look.tankobon) lookShape(10.dp) else buttonShape()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (style == UiStyle.Jrpg && !filled) Modifier.rpgWindow(theme) else Modifier.clip(shape).background(background))
            .then(if (outlined) Modifier.border(1.5.dp, color, shape) else Modifier)
            .lookAlive(Alive.Button, active = alive)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        if (style == UiStyle.Jrpg && filled) {
            BasicText("▶", style = NumberStyle(color = text, fontSize = 12.sp))
            Spacer(Modifier.width(8.dp))
        }
        BasicText(
            if (style == UiStyle.Konbini) "[ ${label.uppercase()} ]" else label,
            maxLines = 1,
            style = TextStyle(color = text, fontSize = 14.sp, fontWeight = FontWeight.Bold),
        )
        if (extra != null) {
            Spacer(Modifier.width(8.dp))
            BasicText(extra, maxLines = 1, style = NumberStyle(color = text.copy(alpha = 0.8f), fontSize = 12.sp))
        }
    }
}

/** Looks whose unfilled buttons are an outline on the page rather than a tinted fill. */
private val OUTLINED_BUTTONS = setOf(UiStyle.Genga, UiStyle.Bunko, UiStyle.Konbini)

@Composable
internal fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val theme = LocalAppTheme.current
    Box(
        Modifier
            .clip(lookShape(10.dp))
            .background(if (selected) theme.primary else theme.surface)
            .lookAlive(Alive.Button, active = selected)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        BasicText(
            label,
            maxLines = 1,
            style = TextStyle(
                color = if (selected) theme.background else theme.foreground,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            ),
        )
    }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier, color: Color = LocalAppTheme.current.foreground.copy(alpha = 0.7f)) {
    BasicText(text, style = TextStyle(color = color, fontSize = 14.sp), modifier = modifier.padding(horizontal = 20.dp, vertical = 12.dp))
}

/** Something still loading: ghost covers with a light sweeping across, in screentone under Tankōbon. */
@Composable
internal fun Loading(modifier: Modifier = Modifier) {
    if (!Look.tankobon && !Look.modern) {
        StyledLoading(modifier)
        return
    }
    val tankobon = Look.tankobon
    val theme = LocalAppTheme.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .semantics { contentDescription = "Loading" },
    ) {
        repeat(3) {
            Column(Modifier.width(RowCardWidth)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.7f)
                        .clip(if (tankobon) CutCornerShape(bottomEnd = 14.dp) else RoundedCornerShape(14.dp))
                        .background(theme.surface)
                        .then(if (tankobon) Modifier.screentone(theme.rule) else Modifier)
                        .shimmer(theme.foreground.copy(alpha = 0.08f)),
                )
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(0.8f).height(10.dp).clip(RoundedCornerShape(if (tankobon) 0.dp else 5.dp)).background(theme.surface))
            }
        }
    }
}

@Composable
internal fun ErrorRow(message: String, onRetry: () -> Unit) {
    val theme = LocalAppTheme.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        LookErrorMark()
        BasicText(message, style = TextStyle(color = theme.error, fontSize = 14.sp))
        Spacer(Modifier.height(8.dp))
        PillButton("Try again", onRetry, filled = false)
    }
}

@Composable
internal fun StaleNotice(stale: Boolean) {
    if (stale) {
        Hint("Can't reach AniList, so this is a saved copy", color = LocalAppTheme.current.warning)
    }
}

@Composable
internal fun LoadMoreEffect(state: LazyGridState, paged: PagedState<*>) {
    LaunchedEffect(state, paged) {
        snapshotFlow {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            (last >= info.totalItemsCount - LOAD_AHEAD) to paged.items.size
        }
            .distinctUntilChanged()
            .filter { it.first }
            .collect { paged.loadMore() }
    }
}

@Composable
internal fun LoadMoreEffect(state: LazyListState, paged: PagedState<*>) {
    LaunchedEffect(state, paged) {
        snapshotFlow {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            (last >= info.totalItemsCount - LOAD_AHEAD) to paged.items.size
        }
            .distinctUntilChanged()
            .filter { it.first }
            .collect { paged.loadMore() }
    }
}

private const val LOAD_AHEAD = 6

/**
 * A card's tap and hold. The card isn't clipped: a cut or rounded corner would bite into the last line of text, and
 * the cover already carries the shape. [rounded] is kept for the ripple's outline.
 */
private fun Modifier.pressableClipped(rounded: androidx.compose.ui.graphics.Shape, onClick: () -> Unit, onLongClick: (() -> Unit)?): Modifier =
    lookEnter().pressable(onClick, onLongClick)



/** A star in the cover's top corner for your favourites; under the "New" notice when that has the corner. */
@Composable
internal fun androidx.compose.foundation.layout.BoxScope.FavouriteMark(compact: Boolean, belowBadge: Boolean) {
    val theme = LocalAppTheme.current
    val size = if (compact) 16.dp else 22.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = if (compact) 3.dp else 5.dp, top = (if (compact) 3.dp else 5.dp) + (if (belowBadge) size + 4.dp else 0.dp))
            .size(size)
            .clip(lookShape(size / 2))
            .background(Color.Black.copy(alpha = 0.62f))
            .semantics { contentDescription = "Favourite" },
    ) {
        BasicText("★", style = TextStyle(color = theme.accent, fontSize = if (compact) 10.sp else 13.sp, fontWeight = FontWeight.Bold))
    }
}

