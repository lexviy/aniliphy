package com.aniliphy.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aniliphy.anilist.MediaKind
import com.aniliphy.anilist.SessionState
import kotlinx.coroutines.launch

@Composable
internal fun AniListScreen(
    appearance: AppearanceState,
    ui: AniListUi,
    /** A tab that always shows this one section (Profile), with no sections menu. */
    fixed: Section? = null,
) {
    val state = ui.session.state
    LaunchedEffect(Unit) { ui.session.restore() }
    // Pages opened inside this tab go on this tab's own stack (Profile and Social have their own).
    androidx.compose.runtime.CompositionLocalProvider(LocalAniList provides ui) {
    ProvideCoverStyle(appearance) {
        when (state) {
            SessionState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { LookBusy("Loading...") }
            SessionState.LoggedOut -> {
                LaunchedEffect(Unit) { ui.navigator.reset() }
                LoginScreen(ui.session)
            }
            SessionState.Guest, is SessionState.LoggedIn -> Sections(ui, fixed)
        }
    }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Sections(ui: AniListUi, fixed: Section?) {
    val navigator = ui.navigator
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val theme = LocalAppTheme.current
    val top = navigator.stack.lastOrNull()

    HoldTabSwipe(drawer.isOpen || drawer.isAnimationRunning || top != null)
    BackHandler(enabled = drawer.isOpen || top != null || (fixed == null && navigator.section != Section.Home)) {
        when {
            drawer.isOpen -> scope.launch { drawer.close() }
            navigator.back() -> Unit
            else -> navigator.select(Section.Home)
        }
    }

    @Composable
    fun Root() {
        when (fixed) {
            Section.Profile -> ProfileSection(navigator.retained(fixed), onMenu = null)
            Section.Social -> SocialSection(navigator.retained(fixed))
            Section.Forum -> ForumSection(navigator.retained(fixed))
            Section.Inbox -> InboxSection(navigator.retained(fixed))
            else -> SectionsDrawer(ui, drawer)
        }
    }

    // A wide screen keeps the list on the left and opens pages on the right; Back closes the right side first.
    if (LocalWindowLayout.current.twoPanes) {
        TwoPanes(top, root = { Root() })
        return
    }

    // Opening a page slides it in from the right over the list, going back slides it out; the tapped cover flies
    // between the two. The back gesture drives the same transition, so the page follows the finger and can be let go
    // halfway to stay.
    val depths = remember { mutableMapOf<Page?, Int>(null to 0) }
    navigator.stack.forEachIndexed { index, page -> depths[page] = index + 1 }
    val pages = remember { SeekableTransitionState(top) }
    LaunchedEffect(top) { pages.animateTo(top) }
    PredictiveBackHandler(enabled = top != null && !drawer.isOpen) { progress ->
        val previous = navigator.stack.getOrNull(navigator.stack.lastIndex - 1)
        try {
            progress.collect { event -> pages.seekTo(event.progress, previous) }
            navigator.back()
        } catch (cancelled: CancellationException) {
            pages.animateTo(navigator.stack.lastOrNull())
            throw cancelled
        }
    }
    val transition = rememberTransition(pages, label = "pages")
    run {
        transition.AnimatedContent(
            transitionSpec = {
                val forward = (depths[targetState] ?: 0) > (depths[initialState] ?: 0)
                val move = tween<IntOffset>(Motion.ms(380), easing = FastOutSlowInEasing)
                val fade = tween<Float>(Motion.ms(300))
                if (forward) {
                    (slideInHorizontally(move) { it / 3 } + fadeIn(fade)) togetherWith
                        (slideOutHorizontally(move) { -it / 10 } + fadeOut(fade))
                } else {
                    (slideInHorizontally(move) { -it / 10 } + fadeIn(fade)) togetherWith
                        (slideOutHorizontally(move) { it / 3 } + fadeOut(fade))
                }
            },
        ) { page ->
            CompositionLocalProvider(LocalPageScope provides this@AnimatedContent) {
                if (page != null) key(page) { PageContent(page) } else Root()
            }
        }
    }
}

/** The list on the left and the page opened from it on the right. */
@Composable
private fun TwoPanes(top: Page?, root: @Composable () -> Unit) {
    val theme = LocalAppTheme.current
    // Both sides stay on screen, so the cover doesn't fly: a matched pair would hide one of its ends.
    CompositionLocalProvider(LocalSharedScope provides null) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.46f).fillMaxHeight()) { root() }
            Box(Modifier.width(1.dp).fillMaxHeight().background(theme.hairline))
            Box(Modifier.weight(0.54f).fillMaxHeight()) {
                androidx.compose.animation.AnimatedContent(
                    targetState = top,
                    transitionSpec = {
                        (fadeIn(tween(Motion.ms(260))) + slideInHorizontally(tween(Motion.ms(300))) { it / 12 }) togetherWith
                            fadeOut(tween(Motion.ms(180)))
                    },
                    label = "pane",
                ) { page ->
                    CompositionLocalProvider(LocalPageScope provides this@AnimatedContent) {
                        if (page != null) {
                            key(page) { PageContent(page) }
                        } else {
                            Box(Modifier.fillMaxSize(), Alignment.Center) { Empty(LookWords.pickOne(wordStyle)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionsDrawer(ui: AniListUi, drawer: DrawerState) {
    val navigator = ui.navigator
    val scope = rememberCoroutineScope()
    val theme = LocalAppTheme.current
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = theme.surface,
                drawerShape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
                modifier = Modifier.width(290.dp),
            ) {
                DrawerContent(
                    ui = ui,
                    onSelect = { section ->
                        navigator.select(section)
                        scope.launch { drawer.close() }
                    },
                )
            }
        },
    ) {
        val openMenu = { scope.launch { drawer.open() }; Unit }
        val retained = navigator.retained(navigator.section)
        key(navigator.section) {
            when (navigator.section) {
                Section.Home -> HomeSection(retained, openMenu)
                Section.Anime -> ListSection(MediaKind.Anime, Section.Anime, retained, openMenu)
                Section.Manga -> ListSection(MediaKind.Manga, Section.Manga, retained, openMenu)
                Section.LightNovel -> ListSection(MediaKind.LightNovel, Section.LightNovel, retained, openMenu)
                Section.Characters -> CharactersSection(retained, openMenu)
                Section.Staff -> StaffSection(retained, openMenu)
                Section.Studios -> StudiosSection(retained, openMenu)
                Section.Calendar -> CalendarSection(retained, openMenu)
                Section.Seasons -> SeasonsSection(retained, openMenu)
                Section.Profile, Section.Social, Section.Forum, Section.Inbox -> HomeSection(retained, openMenu)
            }
        }
    }
}

@Composable
private fun PageContent(page: Page) {
    when (val route = page.route) {
        is Route.Media -> MediaPage(route.id, page.retained)
        is Route.Character -> CharacterPage(route.id, page.retained)
        is Route.Staff -> StaffPage(route.id, page.retained)
        is Route.Studio -> StudioPage(route.id, page.retained)
        is Route.Franchise -> FranchisePage(route.id, page.retained)
        is Route.User -> UserPage(route, page.retained)
        is Route.Thread -> ThreadPage(route, page.retained)
        is Route.NewThread -> NewThreadPage(route.mediaId, page.retained)
        is Route.MediaThreads -> MediaThreadsPage(route.mediaId, page.retained)
        is Route.Activity -> ActivityPage(route.id, page.retained)
        is Route.Roulette -> RoulettePage(route.kind, page.retained)
        Route.ThemeRadio -> ThemeRadioPage(page.retained)
        Route.ThemeQuiz -> ThemeQuizPage(page.retained)
        Route.Filters -> FiltersPage(page.retained)
        Route.Backlog -> BacklogPage(page.retained)
        is Route.Review -> ReviewPage(route.id, page.retained)
        is Route.Discover -> DiscoverPage(route.kind, page.retained)
    }
}

@Composable
internal fun SectionBar(section: Section, onMenu: (() -> Unit)?, text: String = "", onText: (String) -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
    ) {
        if (onMenu != null) {
            MenuButton(onMenu)
            Spacer(Modifier.width(6.dp))
        } else {
            Spacer(Modifier.width(12.dp))
        }
        val hint = section.searchHint
        if (hint != null) {
            SearchField(text, onText, hint, Modifier.weight(1f), idle = if (section == Section.Home) ({ PictureSearchButton() }) else null)
            if (section == Section.Home) {
                Spacer(Modifier.width(8.dp))
                val nav = LocalAniList.current.navigator
                PillButton(
                    "Filters",
                    onClick = {
                        AdvancedSearch.draft = AdvancedSearch.applied ?: AdvancedSearch.draft
                        nav.open(Route.Filters)
                    },
                    filled = AdvancedSearch.applied != null,
                )
            }
        } else {
            BasicText(
                section.label,
                style = TextStyle(color = LocalAppTheme.current.foreground, fontSize = 20.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun DrawerContent(ui: AniListUi, onSelect: (Section) -> Unit) {
    val theme = LocalAppTheme.current
    val session = ui.session
    val scope = rememberCoroutineScope()
    var confirmLogout by remember { mutableStateOf(false) }
    val viewer = (session.state as? SessionState.LoggedIn)?.viewer

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            if (viewer != null) {
                coil3.compose.AsyncImage(
                    model = viewer.avatar?.best,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(theme.panel),
                )
                Spacer(Modifier.width(12.dp))
            }
            BasicText(
                viewer?.name ?: "Guest",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = theme.foreground, fontSize = 17.sp, fontWeight = FontWeight.Bold),
            )
        }
        Spacer(Modifier.height(6.dp))
        val context = androidx.compose.ui.platform.LocalContext.current
        SwitchRow(
            "Incognito",
            com.aniliphy.core.Incognito.on,
            { com.aniliphy.core.Incognito.set(context, it) },
            description = "Nothing you watch or read is kept or sent",
        )
        Section.entries.filter { it !in TAB_SECTIONS }.forEach { section ->
            DrawerRow(section, selected = section == ui.navigator.section) { onSelect(section) }
        }
        Spacer(Modifier.height(10.dp))
        if (viewer != null) {
            ActionRow("Log out", onClick = { confirmLogout = true }, color = theme.error)
        } else {
            ActionRow("Log in", onClick = { scope.launch { session.logout() } }, color = theme.primary)
        }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = "Log out?",
            message = "This removes your AniList token from this phone. Your lists stay on AniList.",
            confirmLabel = "Log out",
            onConfirm = {
                confirmLogout = false
                scope.launch { session.logout() }
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Composable
private fun DrawerRow(section: Section, selected: Boolean, onClick: () -> Unit) {
    val theme = LocalAppTheme.current
    val color = if (selected) theme.primary else theme.foreground
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) theme.panel else theme.surface)
            .lookAlive(Alive.Button, active = selected)
            .clickable(role = Role.Tab, onClick = onClick)
            .height(50.dp)
            .padding(horizontal = 12.dp),
    ) {
        Canvas(Modifier.size(24.dp)) {
            section.icon(this, IconPaint(color, cutout = if (selected) theme.panel else theme.surface, filled = selected))
        }
        Spacer(Modifier.width(16.dp))
        BasicText(
            section.label,
            style = TextStyle(color = color, fontSize = 15.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
        )
    }
}

@Composable
internal fun LoginInvite(message: String) {
    val session = LocalAniList.current.session
    val scope = rememberCoroutineScope()
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().padding(24.dp),
    ) {
        Hint(message)
        PillButton("Log in", onClick = { scope.launch { session.logout() } })
    }
}
