@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.killersparrow1.clashtrackers.ui

import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.pager.PagerState
import androidx.compose.animation.core.Spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.AccountMeta
import com.killersparrow1.clashtrackers.core.AppSettings
import com.killersparrow1.clashtrackers.core.AppState
import com.killersparrow1.clashtrackers.core.SyncLog
import com.killersparrow1.clashtrackers.core.WidgetModel

private enum class Destination(@StringRes val labelRes: Int, val icon: Int) {
    TIMERS(R.string.nav_timers, R.drawable.ic_timers),
    PLAN(R.string.nav_plan, R.drawable.ic_plan),
    CLASH(R.string.nav_clash, R.drawable.ic_clash),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings),
}

/** Every swipeable page, in order. The first page of a tab is what its bottom-bar item opens. */
private enum class Page(val dest: Destination, @StringRes val labelRes: Int?) {
    TIMERS(Destination.TIMERS, null),
    PLAN_ROAD(Destination.PLAN, R.string.plan_tab_road),
    PLAN_BEDTIME(Destination.PLAN, R.string.plan_tab_bedtime),
    PLAN_STATS(Destination.PLAN, R.string.plan_tab_stats),
    CLASH_EVENTS(Destination.CLASH, R.string.clash_tab_events),
    CLASH_ROSTER(Destination.CLASH, R.string.clash_tab_roster),
    CLASH_WAR_LOG(Destination.CLASH, R.string.clash_tab_war_log),
    CLASH_CAPITAL(Destination.CLASH, R.string.clash_tab_capital),
    SETTINGS(Destination.SETTINGS, R.string.nav_settings),
    PERSONALIZATION(Destination.SETTINGS, R.string.settings_tab_personalization),
    SUPPORT(Destination.SETTINGS, R.string.nav_support),
}

/** Height of the Plan and Settings sub-tab row (text-only tabs). */
private val SubTabsHeight = 48.dp

/**
 * Slides to [target]. A neighbouring page slides on [spec]. A far page does not sweep past (or flash through) the pages in
 * between: the pager fades out, jumps, and fades back in.
 */
private suspend fun PagerState.goTo(target: Int, spec: AnimationSpec<Float>, fade: Animatable<Float, AnimationVector1D>) {
    val from = currentPage
    if (target == from) return
    if (kotlin.math.abs(target - from) > 1) {
        fade.animateTo(0f, tween(90))
        scrollToPage(target)
        fade.animateTo(1f, tween(160))
    } else {
        animateScrollToPage(target, animationSpec = spec)
    }
}

/** Pages that exist only while Leader mode is on. */
private val LEADER_PAGES = setOf(Page.CLASH_ROSTER, Page.CLASH_WAR_LOG, Page.CLASH_CAPITAL)

/** Pages that exist only while the online features are on. */
private val ONLINE_PAGES = setOf(Page.PLAN_STATS)

private fun Destination.firstPage(pages: List<Page>): Int = pages.indexOfFirst { it.dest == this }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClashTrackersContent(
    state: AppState,
    settings: AppSettings,
    model: WidgetModel,
    log: SyncLog,
    accounts: List<AccountMeta>,
    selectedTag: String?,
    now: Long,
    timesCount: Int,
    busy: Boolean,
    onSync: () -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onStateChange: ((AppState) -> AppState) -> Unit,
    onSelectAccount: (String) -> Unit,
    onRenameAccount: (String, String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() },
) {
    UpdatePrompt()
    val setupContext = androidx.compose.ui.platform.LocalContext.current
    var setupOpen by rememberSaveable { mutableStateOf(!QuickSetupPrefs.done(setupContext) && !model.hasData) }
    // Quick setup already asked about these, so the older reminder dialog waits until the next launch.
    val setupShownThisLaunch = rememberSaveable { setupOpen }
    PermissionPrompt(enabled = !setupOpen && !setupShownThisLaunch)
    if (setupOpen) QuickSetup(onDone = { setupOpen = false })
    EventsAutoRefresh()
    GameDataAutoRefresh()
    var developerOpen by rememberSaveable { mutableStateOf(false) }
    var communityTest by remember { mutableStateOf(false) }
    var maxedTest by remember { mutableStateOf(false) }
    var winterOfferTest by remember { mutableStateOf(false) }
    var passwordAsk by rememberSaveable { mutableStateOf(false) }
    CommunityPrompt(
        blocked = setupOpen || developerOpen || passwordAsk || ScrollBlurAdvice.suggest,
        test = communityTest,
        onTestDone = { communityTest = false },
    )
    WinterThemePrompt(
        blocked = setupOpen || developerOpen || passwordAsk || ScrollBlurAdvice.suggest,
        test = winterOfferTest,
        settings = settings,
        onSettingsChange = onSettingsChange,
        onTestDone = { winterOfferTest = false },
    )
    val tapScope = androidx.compose.runtime.rememberCoroutineScope()
    // One pager holds every page, so swiping follows the finger and tabs and sub-tabs share the same motion.
    // Leader mode adds Roster, War log and Capital to the Clash tab; the bottom bar stays at four tabs.
    val leader = com.killersparrow1.clashtrackers.online.OnlineData.leaderMode
    val online = com.killersparrow1.clashtrackers.online.OnlineData.on
    val pages = remember(leader, online) { Page.entries.filter { (leader || it !in LEADER_PAGES) && (online || it !in ONLINE_PAGES) } }
    val pagesNow by androidx.compose.runtime.rememberUpdatedState(pages)
    val pager = androidx.compose.foundation.pager.rememberPagerState { pages.size }
    // When the page list changes the page the person is on keeps its place: remember it while the list is steady, then
    // move to it once the list has changed.
    val placeKept = remember { arrayOf<Any?>(pages, Page.TIMERS) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { i -> if (placeKept[0] === pagesNow) pagesNow.getOrNull(i)?.let { placeKept[1] = it } }
    }
    LaunchedEffect(pages) {
        if (placeKept[0] !== pages) {
            val keep = placeKept[1] as Page
            placeKept[0] = pages
            val target = pages.indexOf(keep).let { if (it < 0) pages.indexOfFirst { p -> p.dest == keep.dest }.coerceAtLeast(0) else it }
            pager.scrollToPage(target)
        }
    }
    val pagerFade = remember { Animatable(1f) }
    val pagerBlur = rememberScrollBlur(pager)
    // A small tick when the page changes, by tap or swipe: a firmer one for another tab, a lighter one for a sub-tab.
    // It follows the phone's own touch feedback setting.
    val hapticView = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(pager) {
        var last = pager.settledPage
        snapshotFlow { pager.settledPage }.collect { page ->
            if (page == last) return@collect
            val otherTab = (pages.getOrNull(page)?.dest != pages.getOrNull(last)?.dest)
            last = page
            val modern = android.os.Build.VERSION.SDK_INT >= 34
            hapticView.performHapticFeedback(
                when {
                    !modern -> android.view.HapticFeedbackConstants.CLOCK_TICK
                    otherTab -> android.view.HapticFeedbackConstants.SEGMENT_TICK
                    else -> android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                },
            )
        }
    }
    // On Road to max a sideways swipe changes the village (Home <-> Builder Base) before it changes the page.
    val roadSwipeExport by androidx.compose.runtime.rememberUpdatedState(state.export)
    val roadSwipeDensity = androidx.compose.ui.platform.LocalDensity.current
    val roadSwipe = remember(pager) {
        RoadSwipe(
            active = {
                pagesNow.getOrNull(pager.currentPage) == Page.PLAN_ROAD && kotlin.math.abs(pager.currentPageOffsetFraction) < 0.001f &&
                    roadSwipeExport?.let { com.killersparrow1.clashtrackers.core.Bedtime.builderHall(it) } != null
            },
            thresholdPx = with(roadSwipeDensity) { 56.dp.toPx() },
            onSwitched = {
                hapticView.performHapticFeedback(
                    if (android.os.Build.VERSION.SDK_INT >= 34) android.view.HapticFeedbackConstants.SEGMENT_TICK
                    else android.view.HapticFeedbackConstants.CLOCK_TICK,
                )
            },
        )
    }
    var adviceTest by remember { mutableStateOf(false) }
    if (ScrollBlurAdvice.suggest || adviceTest) {
        val adviceContext = LocalContext.current
        // Developer test: look only, nothing is changed or saved.
        val answer = { if (adviceTest) adviceTest = false else ScrollBlurAdvice.answered(adviceContext) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { answer() },
            title = { Text(stringResource(R.string.scroll_blur_advice_title)) },
            text = { Text(stringResource(R.string.scroll_blur_advice_text)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    if (!adviceTest) ScrollBlurSetting.set(adviceContext, ScrollBlurSetting.OFF)
                    answer()
                }) { Text(stringResource(R.string.scroll_blur_advice_off)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { answer() }) {
                    Text(stringResource(R.string.scroll_blur_advice_keep))
                }
            },
        )
    }
    // The clock ticks every second and rebuilds the model; each tick would recompose every page that is on screen or next to it.
    // While a swipe or a slide is running the pages keep the last model and time, and catch up the moment it stops.
    val tabsMoving = pager.isScrollInProgress
    var pageModel by remember { mutableStateOf(model) }
    var pageNow by remember { mutableStateOf(now) }
    LaunchedEffect(model, now, tabsMoving) {
        if (!tabsMoving) {
            pageModel = model
            pageNow = now
        }
    }
    val destination = pages[pager.currentPage.coerceIn(0, pages.size - 1)].dest
    val reduced = rememberReducedMotion()
    // Tabs move on a spring (a short tween when the phone has animations removed).
    val pageSpring = remember(reduced) {
        if (reduced) tween<Float>(180) else spring<Float>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
    }
    val barState = rememberFloatingBarState(pager)
    // The sub-tabs (Plan, Settings) hide and show together with the bottom bar.
    val subHide = remember { Animatable(0f) }
    LaunchedEffect(barState.subVisible, reduced) {
        subHide.animateTo(if (barState.subVisible || reduced) 0f else 1f, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium))
    }
    val floatingOn = settings.floatingTabBar
    // Switching to the docked bar brings everything back.
    LaunchedEffect(floatingOn) { if (!floatingOn) barState.show() }
    val barItems = remember { Destination.entries.map { TabBarItem(it.labelRes, it.icon) } }
    val supportTaps = remember { mutableListOf<Long>() }
    // One pull-down refresh from any page: all online data, and a look for a new app release.
    var pullRefreshing by remember { mutableStateOf(false) }
    val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val pullView = androidx.compose.ui.platform.LocalView.current
    // A tick the moment the pull is far enough to start a refresh (and again if it is let back under).
    androidx.compose.runtime.LaunchedEffect(pullState) {
        var armed = false
        androidx.compose.runtime.snapshotFlow { pullState.distanceFraction >= 1f }.collect { now ->
            if (now && !armed && !pullRefreshing) Haptics.pullReady(pullView)
            armed = now
        }
    }
    val refreshContext = androidx.compose.ui.platform.LocalContext.current
    // The pull-down guide: a fresh install sees it two or three times, on a calm moment of the Timers page.
    var hintOn by remember { mutableStateOf(false) }
    var hintTest by remember { mutableStateOf(false) }
    var hintChecked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (hintChecked) return@LaunchedEffect
        hintChecked = true
        if (reduced || !RefreshHintStore.shouldShow(refreshContext)) return@LaunchedEffect
        kotlinx.coroutines.delay(2500)
        snapshotFlow {
            pages.getOrNull(pager.currentPage)?.dest == Destination.TIMERS && !setupOpen && !developerOpen && !passwordAsk &&
                !ScrollBlurAdvice.suggest && !pullRefreshing
        }.first { it }
        RefreshHintStore.shown(refreshContext)
        hintOn = true
    }
    // One-time tip bubbles under the header for the swipe shortcuts: the account button (on Timers) and the village switch
    // (on Road to max). The account one needs two or more accounts. Each shows once, on a calm moment, and goes after a few seconds or on a tap.
    var accountTipOn by remember { mutableStateOf(false) }
    var accountTipTest by remember { mutableStateOf(false) }
    var villageTipOn by remember { mutableStateOf(false) }
    var villageTipTest by remember { mutableStateOf(false) }
    val calm by androidx.compose.runtime.rememberUpdatedState(!setupOpen && !developerOpen && !passwordAsk && !ScrollBlurAdvice.suggest && !pullRefreshing && !hintOn && !maxedTest)
    val hasBuilderBase by androidx.compose.runtime.rememberUpdatedState(state.export?.let { com.killersparrow1.clashtrackers.core.Bedtime.builderHall(it) } != null)
    val hasSeveralAccounts by androidx.compose.runtime.rememberUpdatedState(accounts.size > 1)
    LaunchedEffect(Unit) {
        if (!SwipeTipStore.shouldShow(refreshContext, SwipeTipStore.ACCOUNT)) return@LaunchedEffect
        // Only with two or more accounts (there is nothing to switch to otherwise); a second account added later starts it then.
        val ready = { pagesNow.getOrNull(pager.currentPage)?.dest == Destination.TIMERS && !pager.isScrollInProgress && calm && hasSeveralAccounts }
        snapshotFlow { hasSeveralAccounts }.first { it }
        kotlinx.coroutines.delay(5000)
        snapshotFlow { ready() }.first { it }
        SwipeTipStore.seen(refreshContext, SwipeTipStore.ACCOUNT)
        accountTipOn = true
    }
    LaunchedEffect(Unit) {
        if (!SwipeTipStore.shouldShow(refreshContext, SwipeTipStore.VILLAGE)) return@LaunchedEffect
        snapshotFlow { pagesNow.getOrNull(pager.currentPage) == Page.PLAN_ROAD && !pager.isScrollInProgress && calm && hasBuilderBase && !accountTipOn }.first { it }
        kotlinx.coroutines.delay(900)
        SwipeTipStore.seen(refreshContext, SwipeTipStore.VILLAGE)
        villageTipOn = true
    }
    // Leaving the page ends the tip.
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { accountTipOn = false; villageTipOn = false }
    }
    // Tap the Settings tab 11 times within 4 seconds to open the hidden developer options.
    fun navigate(entry: Destination) {
        barState.show()
        if (entry != destination) tapScope.launch { pager.goTo(entry.firstPage(pages), pageSpring, pagerFade) }
        if (entry != Destination.SETTINGS || developerOpen || passwordAsk) return
        val t = System.currentTimeMillis()
        supportTaps.add(t)
        supportTaps.removeAll { t - it > 4_000L }
        val left = 11 - supportTaps.size
        when {
            left <= 0 -> {
                supportTaps.clear()
                passwordAsk = true
            }
            left <= 4 -> tapScope.launch {
                snackbarHost.currentSnackbarData?.dismiss()
                snackbarHost.showSnackbar(if (left == 1) "1 more tap to enable developer options" else "$left more taps to enable developer options")
            }
        }
    }
    BackHandler(enabled = pager.currentPage != 0) { tapScope.launch { pager.goTo(0, pageSpring, pagerFade) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val floating = floatingOn && !wide
        // The glass look: the page is also kept as a layer, so the floating bar can show a blurred copy of what is under it.
        val glassOn = floating && GlassSetting.supported && GlassSetting.enabled
        val glassLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
        androidx.compose.runtime.CompositionLocalProvider(LocalGlassSource provides (if (glassOn) glassLayer else null)) {
        Scaffold(
            modifier = Modifier.glassSource(glassLayer, glassOn),
            topBar = {
                TopAppBar(title = {
                    // The title slides the way the tabs moved; it changes when the page passes the middle of a swipe.
                    SlideSwitcher(index = destination.ordinal, reduced = reduced) { i ->
                        val shown = Destination.entries[i]
                        Box {
                            Text(
                                if (shown == Destination.TIMERS) stringResource(R.string.app_name) else stringResource(shown.labelRes),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                modifier = Modifier.titleEasterEgg(),
                            )
                            // Other seasonal decorations on the Home title, each in its own window.
                            if (shown == Destination.TIMERS) {
                                rememberSeasonDecor()?.let { SeasonDecorView(it, reduced) }
                            }
                        }
                    }
                }, actions = {
                    // A fixed-width slot, so the bar never re-lays out when the controls come and go: the Timers page shows the
                    // village controls (Gold Pass, B.O.B., account) here, right-aligned; Road to max shows its village switch; the rest leave it empty.
                    Box(Modifier.width(152.dp).padding(end = 12.dp), contentAlignment = Alignment.CenterEnd) {
                        SlideSwitcher(index = destination.ordinal, reduced = reduced) { i ->
                            if (Destination.entries[i] == Destination.TIMERS && accounts.isNotEmpty()) {
                                HeaderVillageActions(accounts, selectedTag, state.export, onSelectAccount, onRenameAccount, onDeleteAccount)
                            }
                            // The Road to max tab only: the Home Village / Builder Base switch.
                            if (Destination.entries[i] == Destination.PLAN) {
                                RoadVillageSwitch(state.export, visible = pages[pager.currentPage.coerceIn(0, pages.size - 1)] == Page.PLAN_ROAD)
                            }
                        }
                    }
                })
            },
            bottomBar = {
                if (!wide && !floatingOn) {
                    // The tab change has its own tick (see above), so the tap tick stays off for tabs.
                    CompositionLocalProvider(LocalTapHaptic provides false) {
                    ShortNavigationBar(arrangement = ShortNavigationBarArrangement.EqualWeight) {
                        Destination.entries.forEach { entry ->
                            ShortNavigationBarItem(
                                selected = destination == entry,
                                onClick = { navigate(entry) },
                                icon = { Icon(painterResource(entry.icon), contentDescription = null) },
                                label = { Text(stringResource(entry.labelRes)) },
                            )
                        }
                    }
                    }
                }
            },
            snackbarHost = {
                Box(Modifier.padding(bottom = if (floating) FloatingBar.ContentInset - 4.dp else 0.dp)) { SnackbarHost(snackbarHost) }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (wide) {
                    CompositionLocalProvider(LocalTapHaptic provides false) {
                    NavigationRail {
                        Destination.entries.forEach { entry ->
                            NavigationRailItem(
                                selected = destination == entry,
                                onClick = { navigate(entry) },
                                icon = { Icon(painterResource(entry.icon), contentDescription = null) },
                                label = { Text(stringResource(entry.labelRes)) },
                            )
                        }
                    }
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    CompositionLocalProvider(LocalBarInset provides (if (floating) FloatingBar.ContentInset else 0.dp)) {
                    Column(
                        Modifier.widthIn(max = 840.dp).fillMaxSize()
                            .then(if (!floating || reduced) Modifier else Modifier.nestedScroll(barState.connection)),
                    ) {
                        val siblings = pages.filter { it.dest == destination }
                        // The pager always fills the space and never changes size. The sub-tab row floats over its top edge, and the
                        // pages that have one leave room for it in their own padding, so nothing re-lays out while tabs change.
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                            isRefreshing = pullRefreshing,
                            state = pullState,
                            onRefresh = {
                                pullRefreshing = true
                                RefreshHintStore.learned(refreshContext)
                                tapScope.launch {
                                    com.killersparrow1.clashtrackers.update.AppRefresh.run(refreshContext, selectedTag)
                                    pullRefreshing = false
                                    Haptics.pullDone(pullView)
                                }
                            },
                            // The Expressive loading indicator: the shape morphs while it is pulled and while it loads.
                            indicator = {
                                androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.LoadingIndicator(
                                    state = pullState,
                                    isRefreshing = pullRefreshing,
                                    // Pages with sub-tabs have the tab row over their top edge; the indicator starts below it.
                                    modifier = Modifier.align(Alignment.TopCenter).padding(
                                        top = if (pages.getOrNull(pager.currentPage)?.let { cur -> pages.count { it.dest == cur.dest } > 1 } == true) SubTabsHeight else 0.dp,
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                        androidx.compose.foundation.pager.HorizontalPager(
                            state = pager,
                            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = pagerFade.value }.scrollBlur(pagerBlur).nestedScroll(roadSwipe),
                            // The page you are on plus one each side stay composed, so a swipe or a skip never shows a blank page.
                            beyondViewportPageCount = 1,
                            flingBehavior = PagerDefaults.flingBehavior(
                                state = pager,
                                // Half a page is the default; a quarter makes a shorter swipe (or a lighter flick) change the tab.
                                snapPositionalThreshold = 0.25f,
                                snapAnimationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                            ),
                        ) { index ->
                            val pageHasTabs = pages.count { it.dest == pages[index].dest } > 1
                            Box(Modifier.fillMaxSize()) {
                            CompositionLocalProvider(LocalTopInset provides (if (pageHasTabs) SubTabsHeight else 0.dp)) {
                            when (pages[index]) {
                                Page.TIMERS -> TimerDashboard(
                                    model = pageModel,
                                    lastSync = log.lastResult,
                                    activeBoostState = state.activeBoosts,
                                    eventSettings = state.eventSettings,
                                    accounts = accounts,
                                    selectedTag = selectedTag,
                                    now = pageNow,
                                    busy = busy,
                                    export = state.export,
                                    onSync = onSync,
                                    onUpdateBoosts = { transform ->
                                        onStateChange { s -> s.copy(activeBoosts = transform(s.activeBoosts)) }
                                    },
                                    onUpdateEvents = { transform ->
                                        onStateChange { s -> s.copy(eventSettings = transform(s.eventSettings)) }
                                    },
                                    onSelectAccount = onSelectAccount,
                                    onRenameAccount = onRenameAccount,
                                    onDeleteAccount = onDeleteAccount,
                                    wide = wide,
                                    onPickTheme = { theme -> onSettingsChange { it.copy(townHallTheme = theme) } },
                                    onOpenSettings = { navigate(Destination.SETTINGS) },
                                )
                                Page.PLAN_ROAD -> PlanPage(state.export, pageModel, pageNow, 0)
                                Page.PLAN_BEDTIME -> PlanPage(state.export, pageModel, pageNow, 1)
                                Page.PLAN_STATS -> StatsPage(selectedTag)
                                Page.CLASH_EVENTS -> EventsPage(pageNow)
                                Page.CLASH_ROSTER -> RosterPage(pageNow)
                                Page.CLASH_WAR_LOG -> WarLogPage(pageNow)
                                Page.CLASH_CAPITAL -> CapitalPage(pageNow)
                                Page.SETTINGS -> SettingsPage(0, settings, state.export, pageNow, onSettingsChange, selectedTag, state, pageModel, log, timesCount)
                                Page.PERSONALIZATION -> SettingsPage(1, settings, state.export, pageNow, onSettingsChange, selectedTag, state, pageModel, log, timesCount)
                                Page.SUPPORT -> SettingsPage(2, settings, state.export, pageNow, onSettingsChange, selectedTag, state, pageModel, log, timesCount)
                            }
                            }
                            }
                        }
                        }
                        val rowAlpha by androidx.compose.animation.core.animateFloatAsState(
                            if (siblings.size > 1) 1f else 0f, tween(if (reduced) 0 else 160), label = "subTabsAlpha",
                        )
                        // While the row fades out after leaving Plan or Settings it keeps the tabs it had (Timers and Clash have none).
                        val rowTabs = remember { arrayOf(siblings) }
                        if (siblings.size > 1) rowTabs[0] = siblings
                        val tabs = rowTabs[0]
                        if (tabs.size > 1 && (siblings.size > 1 || rowAlpha > 0f)) {
                            val first = pages.indexOf(tabs.first())
                            androidx.compose.material3.PrimaryTabRow(
                                selectedTabIndex = (pager.currentPage - first).coerceIn(0, tabs.size - 1),
                                // Transform and opacity only: the row slides up under the app bar, the layout never changes.
                                modifier = Modifier.align(Alignment.TopCenter).graphicsLayer {
                                    translationY = -SubTabsHeight.toPx() * subHide.value
                                    alpha = (1f - subHide.value) * rowAlpha
                                },
                            ) {
                                CompositionLocalProvider(LocalTapHaptic provides false) {
                                tabs.forEachIndexed { i, p ->
                                    androidx.compose.material3.Tab(
                                        selected = pager.currentPage == first + i,
                                        onClick = { tapScope.launch { pager.goTo(first + i, pageSpring, pagerFade) } },
                                        text = { p.labelRes?.let { FitText(stringResource(it)) } },
                                    )
                                }
                                }
                            }
                        }
                        if (hintOn || hintTest) {
                            val topInset = if (pages.getOrNull(pager.currentPage)?.let { cur -> pages.count { it.dest == cur.dest } > 1 } == true) SubTabsHeight else 0.dp
                            RefreshHint(
                                state = pullState,
                                topInset = topInset,
                                onRefresh = {
                                    pullRefreshing = true
                                    tapScope.launch {
                                        com.killersparrow1.clashtrackers.update.AppRefresh.run(refreshContext, selectedTag)
                                        pullRefreshing = false
                                        Haptics.pullDone(pullView)
                                    }
                                },
                                onDone = { hintOn = false; hintTest = false },
                            )
                        }
                        }
                    }
                    }
                }
            }
        }
        if (floating) {
            CompositionLocalProvider(LocalTapHaptic provides false) {
            FloatingTabBar(
                items = barItems,
                selectedIndex = destination.ordinal,
                onSelect = { navigate(Destination.entries[it]) },
                barState = barState,
                reduced = reduced,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            }
        }
        }
        if (passwordAsk) DeveloperPasswordDialog(
            onUnlocked = {
                passwordAsk = false
                developerOpen = true
                tapScope.launch { snackbarHost.currentSnackbarData?.dismiss(); snackbarHost.showSnackbar("Developer options enabled") }
            },
            onCancel = { passwordAsk = false },
        )
        val tipTop = 52.dp
        SwipeTipBubble(
            visible = accountTipOn || accountTipTest,
            text = stringResource(R.string.swipe_tip_account),
            tailFromEnd = 32.dp,
            vertical = true,
            onDismiss = { accountTipOn = false; accountTipTest = false },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = tipTop, end = 12.dp),
        )
        SwipeTipBubble(
            visible = villageTipOn || villageTipTest,
            text = stringResource(R.string.swipe_tip_village),
            tailFromEnd = 76.dp,
            vertical = false,
            onDismiss = { villageTipOn = false; villageTipTest = false },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = tipTop, end = 12.dp),
        )
        if (maxedTest) {
            // Test with the selected account's own name and Town Hall (a sample name only if none is set up yet).
            val who = accounts.firstOrNull { it.tag == selectedTag }?.displayName?.takeIf { it.isNotBlank() } ?: "Chief"
            VillageMaxedSheet(who, state.export?.townHallLevel ?: 1) { maxedTest = false }
        }
        if (developerOpen) DeveloperOptionsScreen(selectedTag, log, onClose = { developerOpen = false }, onTestCommunity = { communityTest = true }, onTestBlurAdvice = { adviceTest = true }, onTestVillageMaxed = { maxedTest = true }, onTestWinterOffer = { winterOfferTest = true }, onTestRefreshHint = { developerOpen = false; navigate(Destination.TIMERS); hintTest = true }, onTestSwipeTip = { developerOpen = false; navigate(Destination.TIMERS); accountTipTest = true }, onTestVillageTip = { developerOpen = false; navigate(Destination.PLAN); villageTipTest = true })
    }
}
