@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.killersparrow1.clashtrackers.ui

import androidx.compose.ui.res.stringResource
import com.killersparrow1.clashtrackers.core.formatTimestamp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import com.killersparrow1.clashtrackers.data.MaxDataStore
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.GameIds
import com.killersparrow1.clashtrackers.core.HelperState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.killersparrow1.clashtrackers.core.AccountMeta
import com.killersparrow1.clashtrackers.core.ActiveBoostState
import com.killersparrow1.clashtrackers.core.Countdown
import com.killersparrow1.clashtrackers.core.EventSettings
import com.killersparrow1.clashtrackers.core.RowButton
import com.killersparrow1.clashtrackers.core.RowKind
import com.killersparrow1.clashtrackers.core.VillageExport
import com.killersparrow1.clashtrackers.core.SyncLogEntry
import com.killersparrow1.clashtrackers.core.WidgetModel
import com.killersparrow1.clashtrackers.sync.SyncRunner
import com.killersparrow1.clashtrackers.widget.WidgetIcons

/** Grid items before the first timer card: connect banner, village pager, Gold Pass banner and the heading. */
private const val LIST_START_ITEM = 4

@Composable
fun TimerDashboard(
    model: WidgetModel,
    lastSync: SyncLogEntry?,
    activeBoostState: ActiveBoostState,
    eventSettings: EventSettings,
    accounts: List<AccountMeta>,
    selectedTag: String?,
    now: Long,
    busy: Boolean,
    export: VillageExport? = null,
    onSync: () -> Unit,
    onUpdateBoosts: ((ActiveBoostState) -> ActiveBoostState) -> Unit,
    onUpdateEvents: ((EventSettings) -> EventSettings) -> Unit,
    onSelectAccount: (String) -> Unit,
    onRenameAccount: (String, String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    onPickTheme: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    var filter by rememberSaveable { mutableStateOf(TimerFilter.ALL) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val onlineContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { com.killersparrow1.clashtrackers.online.OnlineData.load(onlineContext) }
    VillageMaxedGate(export, selectedTag, model.playerName)
    val scrollBlur = rememberScrollBlur(gridState)
    // The clock ticks every second and hands this screen a new model; while the list is being scrolled or flung it keeps
    // the last one and catches up the moment it stops, so scrolling is not interrupted by a recomposition of every card.
    val scrolling = gridState.isScrollInProgress
    var settled by remember { mutableStateOf(model to now) }
    LaunchedEffect(model, now, scrolling) { if (!scrolling) settled = model to now }
    val shown = if (scrolling) settled.first else model
    val shownNow = if (scrolling) settled.second else now
    val timers = remember(shown, filter) { shown.timers(filter) }
    // Tapping the "Next finish" bar of a card scrolls the list to that upgrade (the filter is set first, so it is in the list).
    var jumpTo by remember { mutableStateOf<com.killersparrow1.clashtrackers.core.WidgetRow?>(null) }
    LaunchedEffect(jumpTo, timers) {
        val row = jumpTo ?: return@LaunchedEffect
        val index = timers.indexOfFirst { it.row.name == row.name && it.row.finishAt == row.finishAt && it.row.jobKey == row.jobKey }
        if (index >= 0) { jumpTo = null; gridState.animateScrollToItem(LIST_START_ITEM + index) }
    }

    // Filters collapse when the list is pushed up and come back when it is pulled down (or at the very top).
    var filtersVisible by remember { mutableStateOf(true) }
    val atTop by remember { derivedStateOf { gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0 } }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            private var travelled = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy != 0f) {
                    // Direction change resets the distance, so a small wobble never toggles the filters.
                    if (travelled != 0f && (travelled > 0f) != (dy > 0f)) travelled = 0f
                    travelled += dy
                    if (travelled < -12f) filtersVisible = false else if (travelled > 12f) filtersVisible = true
                }
                return Offset.Zero
            }
        }
    }
    val showFilters = filtersVisible || atTop

    Box(modifier.fillMaxSize().nestedScroll(scrollConnection)) {
      CompositionLocalProvider(LocalTopInset provides LocalTopInset.current) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (wide) 2 else 1),
            state = gridState,
            modifier = Modifier.fillMaxSize().scrollBlur(scrollBlur),
            contentPadding = listPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "connect_banner", span = { GridItemSpan(maxLineSpan) }) { ConnectBanner(onOpenSettings) }
            if (com.killersparrow1.clashtrackers.online.OnlineData.on && !shown.hasData) {
                item(key = "profile", span = { GridItemSpan(maxLineSpan) }) { PlayerProfileCard(selectedTag) }
            }
            if (shown.hasData) {
                item(key = "village", span = { GridItemSpan(maxLineSpan) }) {
                    VillagePager(
                        shown, lastSync, busy, onSync, onPickTheme, selectedTag,
                        export?.let { com.killersparrow1.clashtrackers.core.Bedtime.builderHall(it) },
                        onPage = { bb -> filter = if (bb) TimerFilter.BUILDER_BASE else TimerFilter.ALL },
                        export = export,
                        onJump = { row, bb -> calendar = false; filter = if (bb) TimerFilter.BUILDER_BASE else TimerFilter.ALL; jumpTo = row },
                    )
                }
            } else {
                item(key = "welcome", span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard(stringResource(R.string.welcome_title)) {
                        Text(stringResource(R.string.welcome_sub), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.welcome_step1))
                        Text(stringResource(R.string.welcome_step2))
                        Text(stringResource(R.string.welcome_step3))
                        Text(
                            stringResource(R.string.welcome_privacy),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { showHelp = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.help_link)) }
                    }
                }
            }

            if (!shown.hasData) {
                item(key = "sync", span = { GridItemSpan(maxLineSpan) }) { SyncCard(lastSync, busy, onSync) }
            }

            item(key = "gold_pass_banner", span = { GridItemSpan(maxLineSpan) }) { GoldPassBanner(selectedTag, shownNow) }

            if (shown.hasData) {
                item(key = "heading", span = { GridItemSpan(maxLineSpan) }) {
                    UpgradesHeader(filter, { filter = it }, calendar, { calendar = it })
                }
                if (calendar) {
                    item(key = "calendar", span = { GridItemSpan(maxLineSpan) }) { TimerCalendar(shown, export, shownNow, filter) }
                } else if (timers.isEmpty()) {
                    item(key = "empty_filter", span = { GridItemSpan(maxLineSpan) }) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Text(
                                stringResource(R.string.no_timers_in, stringResource(filter.labelRes)),
                                modifier = Modifier.padding(20.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!calendar) items(timers, key = { it.row.jobKey ?: "${it.category}_${it.row.name}" }) { timer ->
                    TimerCard(timer, shown.townHall, export?.let { com.killersparrow1.clashtrackers.core.Bedtime.builderHall(it) })
                }
            }
        }
      }
    }
    if (showHelp) HelpDialog(onDismiss = { showHelp = false })
}

/**
 * Round picture of an account's Town Hall at its level, like a profile photo.
 * Uses `assets/townhall/th_<level>.webp` (384 px, kept apart from `assets/icons` because the CI icon step rewrites that folder at 64 px);
 * until the level is known it shows the plain Town Hall icon. (Extra files placed in assets/icons by hand
 * are deleted by that step, so no new files are needed.)
 */
@Composable
private fun AccountPicture(
    townHall: Int?,
    size: androidx.compose.ui.unit.Dp = 28.dp,
    avatar: String? = null,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    tint: Int? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val raw = remember(townHall, size, avatar) {
        val px = with(density) { size.roundToPx() }
        avatar?.let { AccountAvatar.bitmap(context, it, px * 2) } ?: WidgetIcons.get(context).townHall(townHall, px)
    }
    val bitmap = remember(raw) { raw?.asImageBitmap() }
    // A chosen picture sits on a soft glow of the picked colour (or of its own main colour); the Town Hall keeps the plain backdrop.
    val base = if (avatar != null && raw != null) androidx.compose.ui.graphics.Color(tint ?: remember(raw) { AccountAvatar.dominantColor(raw) }) else null
    val backdrop: Modifier = if (base != null) {
        Modifier.background(
            androidx.compose.ui.graphics.Brush.radialGradient(
                listOf(
                    androidx.compose.ui.graphics.lerp(base, androidx.compose.ui.graphics.Color.White, 0.30f),
                    base,
                    androidx.compose.ui.graphics.lerp(base, androidx.compose.ui.graphics.Color.Black, 0.35f),
                ),
            ),
        )
    } else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.size(size).clip(shape).then(backdrop).padding(if (avatar != null) 4.dp else 2.dp),
        )
    }
}

@Composable
internal fun AccountSwitcherBar(
    accounts: List<AccountMeta>,
    selectedTag: String?,
    onSelect: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val selectedAccount = accounts.firstOrNull { it.tag == selectedTag } ?: accounts.firstOrNull()

    var sheetOpen by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var muted by remember { mutableStateOf(com.killersparrow1.clashtrackers.notify.AccountMute.all(context)) }
    val avatars = remember { mutableStateOf(accounts.associate { it.tag to AccountAvatar.get(context, it.tag) }) }
    val colors = remember { mutableStateOf(accounts.associate { it.tag to AccountAvatar.color(context, it.tag) }) }
    var pickerOpen by remember { mutableStateOf(false) }
    val buttonShape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // Swiping up on the button goes to the next account, down to the previous one (and round again at the ends); the picture
    // slides the same way. Keeps going while the finger keeps travelling, one account per 36 dp.
    var slide by remember { mutableIntStateOf(1) }
    var dragged by remember { mutableFloatStateOf(0f) }
    val stepPx = with(androidx.compose.ui.platform.LocalDensity.current) { 36.dp.toPx() }
    fun step(by: Int) {
        if (accounts.size < 2) return
        val at = accounts.indexOfFirst { it.tag == selectedAccount?.tag }.coerceAtLeast(0)
        slide = by
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
        onSelect(accounts[(at + by).mod(accounts.size)].tag)
    }
    // One profile button on the left: the account's picture in a rounded square. Tapping it opens the Accounts sheet
    // (every account, change picture / Rename / Delete for the current one, how to add another).
    Box {
        Box(
            Modifier.size(HeaderIconSize).clip(buttonShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, buttonShape)
                .pointerInput(accounts, selectedAccount?.tag) {
                    detectVerticalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { dragged = 0f },
                        onDragCancel = { dragged = 0f },
                    ) { change, amount ->
                        change.consume()
                        dragged += amount
                        if (kotlin.math.abs(dragged) >= stepPx) {
                            step(if (dragged < 0) 1 else -1)
                            dragged = 0f
                        }
                    }
                }
                .clickable { sheetOpen = true }
                .semantics { contentDescription = selectedAccount?.displayName ?: "" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = selectedAccount?.tag,
                transitionSpec = {
                    val up = slide > 0
                    (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(stiffness = 600f)) { if (up) it else -it } + fadeIn())
                        .togetherWith(androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.spring(stiffness = 600f)) { if (up) -it else it } + fadeOut())
                },
                label = "accountSwipe",
            ) { tag ->
                val acct = accounts.firstOrNull { it.tag == tag }
                // The button minus the 1 dp rim on each side, with a radius 1 dp smaller, so the picture fills right up to the rim.
                AccountPicture(acct?.townHall, HeaderIconSize - 2.dp, avatars.value[tag], androidx.compose.foundation.shape.RoundedCornerShape(13.dp), colors.value[tag])
            }
        }
        Icon(
            painterResource(R.drawable.ic_dropdown),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp).size(16.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape).padding(2.dp),
        )
    }

    if (sheetOpen) {
        ModalBottomSheet(onDismissRequest = { sheetOpen = false }) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.accounts_title), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.accounts_count, accounts.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.size(8.dp))
                accounts.forEach { acct ->
                    val selected = acct.tag == selectedAccount?.tag
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                            .clickable { sheetOpen = false; onSelect(acct.tag) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) { AccountPicture(acct.townHall, 44.dp, avatars.value[acct.tag], tint = colors.value[acct.tag]) }
                        Column(Modifier.weight(1f)) {
                            Text(acct.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                listOfNotNull(acct.townHall?.let { stringResource(R.string.town_hall, it) }, acct.tag).joinToString(" \u00B7 "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BellToggle(muted = acct.tag in muted) {
                            com.killersparrow1.clashtrackers.notify.AccountMute.set(context, acct.tag, acct.tag !in muted)
                            muted = com.killersparrow1.clashtrackers.notify.AccountMute.all(context)
                        }
                    }
                    if (selected) {
                        Row(Modifier.padding(start = 66.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (AccountAvatar.choices(context).isNotEmpty()) {
                                TextButton(onClick = { pickerOpen = true }) { Text(stringResource(R.string.account_change_picture)) }
                            }
                            TextButton(onClick = { sheetOpen = false; showRenameDialog = true }) { Text(stringResource(R.string.action_rename)) }
                            if (accounts.size > 1) {
                                TextButton(onClick = { sheetOpen = false; showDeleteConfirm = true }) {
                                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.accounts_add), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.accounts_add_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (pickerOpen && selectedAccount != null) {
        val choices = remember { AccountAvatar.choices(context) }
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text(stringResource(R.string.account_choose_picture)) },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    modifier = Modifier.heightIn(max = 280.dp),
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(64.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // The first choice brings back the Town Hall picture.
                    item {
                        PickerTile(selected = avatars.value[selectedAccount.tag] == null, onClick = {
                            AccountAvatar.set(context, selectedAccount.tag, null)
                            avatars.value = avatars.value + (selectedAccount.tag to null)
                            pickerOpen = false
                        }) { AccountPicture(selectedAccount.townHall, 56.dp, null, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) }
                    }
                    items(choices.size) { i ->
                        val name = choices[i]
                        PickerTile(selected = avatars.value[selectedAccount.tag] == name, onClick = {
                            AccountAvatar.set(context, selectedAccount.tag, name)
                            avatars.value = avatars.value + (selectedAccount.tag to name)
                            pickerOpen = false
                        }) { AccountPicture(selectedAccount.townHall, 56.dp, name, androidx.compose.foundation.shape.RoundedCornerShape(14.dp), colors.value[selectedAccount.tag]) }
                    }
                }
            
                Text(stringResource(R.string.account_background), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val current = colors.value[selectedAccount.tag]
                    // First swatch = automatic (tinted from the picture).
                    (listOf<Int?>(null) + AccountAvatar.SWATCHES).forEach { swatch ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape)
                                .background(if (swatch == null) MaterialTheme.colorScheme.surfaceContainerHighest else androidx.compose.ui.graphics.Color(swatch))
                                .then(if (current == swatch) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                .clickable {
                                    AccountAvatar.setColor(context, selectedAccount.tag, swatch)
                                    colors.value = colors.value + (selectedAccount.tag to swatch)
                                },
                            contentAlignment = Alignment.Center,
                        ) { if (swatch == null) Text("A", style = MaterialTheme.typography.labelMedium) }
                    }
                }
              }
            },
            confirmButton = { TextButton(onClick = { pickerOpen = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    if (showRenameDialog && selectedAccount != null) {
        PlayerNameDialog(
            current = selectedAccount.name,
            firstLaunch = false,
            onDone = { newName ->
                onRename(selectedAccount.tag, newName)
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false },
        )
    }

    if (showDeleteConfirm && selectedAccount != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_account_title, selectedAccount.tag)) },
            text = { Text(stringResource(R.string.delete_account_text)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(selectedAccount.tag)
                    showDeleteConfirm = false
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** The sync failure text, the retry button (failed or auto-sync off) and the last-sync line; shared by the village cards. */
@Composable
internal fun SyncFooter(last: SyncLogEntry?, busy: Boolean, onSync: () -> Unit) {
    val context = LocalContext.current
    val autoSync = remember { com.killersparrow1.clashtrackers.sync.ClipboardAutoSync.enabled(context) }
    val failed = last?.ok == false
    var showDetails by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (failed) {
            Text(stringResource(R.string.sync_failed), style = MaterialTheme.typography.titleMedium)
            last?.let { SelectionContainer { Text(SyncRunner.plainText(it.message), style = MaterialTheme.typography.bodyMedium) } }
            Text(stringResource(R.string.sync_retry_hint), style = MaterialTheme.typography.bodyMedium)
        }
        // The village is read from the clipboard automatically, so the button is only for a failed sync or when auto-sync is off.
        if (failed || !autoSync) {
            Button(
                onClick = onSync,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            ) {
                if (busy) {
                    LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Icon(painterResource(R.drawable.ic_sync), contentDescription = null, modifier = Modifier.size(ButtonDefaults.MediumIconSize))
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    stringResource(if (busy) R.string.syncing else if (failed) R.string.sync_retry else R.string.sync_from_clipboard),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                )
            }
        }
        if (last != null && !failed) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sync_last), style = MaterialTheme.typography.labelLarge)
                    Text(formatTimestamp(last.at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { showDetails = !showDetails }) {
                    Text(stringResource(if (showDetails) R.string.hide_details else R.string.sync_details))
                }
            }
            if (showDetails) {
                SelectionContainer { Text(SyncRunner.plainText(last.message), style = MaterialTheme.typography.bodyMedium) }
                Text(stringResource(R.string.sync_copy_hint), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** One card for the village: name, Town Hall (with its picture), the next finish, the sync button and when it last ran. */
@Composable
internal fun VillageOverviewCard(
    model: WidgetModel, last: SyncLogEntry?, busy: Boolean, onSync: () -> Unit, onPickTheme: (String) -> Unit,
    selectedTag: String? = null, modifier: Modifier = Modifier, export: VillageExport? = null,
    onJump: (com.killersparrow1.clashtrackers.core.WidgetRow) -> Unit = {},
) {
    // With the online features on, the official profile is folded into this card (league, clan and the figures).
    val online = rememberOnlineProfile(selectedTag)
    var pickTheme by rememberSaveable { mutableStateOf(false) }
    val failed = last?.ok == false
    val context = LocalContext.current
    val autoSync = remember { com.killersparrow1.clashtrackers.sync.ClipboardAutoSync.enabled(context) }
    val density = LocalDensity.current
    val picture = remember(model.townHall, model.townHallTheme) {
        WidgetIcons.get(context).townHall(model.townHall, with(density) { 96.dp.roundToPx() }, model.townHallTheme)?.asImageBitmap()
    }
    val canPick = model.townHallThemes.size > 1
    // A one-time bubble on the picture tells Town Hall 19 players they can change the theme.
    var hint by remember { mutableStateOf(canPick && !ThemeHint.seen(context)) }
    fun closeHint() { hint = false; ThemeHint.markSeen(context) }
    LaunchedEffect(hint) { if (hint) { kotlinx.coroutines.delay(9_000); closeHint() } }
    Card(
        modifier = modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(
            containerColor = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(model.playerName, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        listOfNotNull(
                            model.townHall?.let { stringResource(R.string.town_hall, it) },
                            if (model.goblinWorking) stringResource(R.string.goblin_working) else null,
                            if (model.showBuilderBase) stringResource(R.string.bb_active) else null,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    online?.let { ProfileLine(it) }
                }
                if (picture != null) {
                    Spacer(Modifier.size(12.dp))
                    Box {
                        Image(
                            bitmap = picture, contentDescription = null,
                            modifier = Modifier.iconTile(96.dp)
                                .then(if (canPick) Modifier.clickable { closeHint(); pickTheme = true } else Modifier),
                        )
                        if (hint) {
                            androidx.compose.ui.window.Popup(
                                alignment = Alignment.TopEnd,
                                offset = androidx.compose.ui.unit.IntOffset(0, with(density) { (-44).dp.roundToPx() }),
                                onDismissRequest = { closeHint() },
                            ) {
                                Surface(
                                    onClick = { closeHint() },
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = MaterialTheme.colorScheme.inverseSurface,
                                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                    shadowElevation = 6.dp,
                                ) {
                                    Text(
                                        stringResource(R.string.th_theme_bubble),
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (pickTheme && canPick) {
                ThemePickerDialog(model.townHall, model.townHallTheme, model.townHallThemes, onPickTheme) { pickTheme = false }
            }
            model.nextRunningTimer()?.let { next ->
                next.row.finishAt?.let {
                    // Highlighted like the completion chip on the timer cards, so the next finish stands out.
                    Text(
                        stringResource(R.string.next_finish, next.row.name, Countdown.text(next.row.remaining, stringResource(R.string.time_day_short))),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { onJump(next.row) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
            // Builders busy, next free builder and next lab live in the card, as on the Builder Base card.
            StatTiles(model, compact = true)
            val roadText = rememberRoadPercent(export, false)
            online?.let { ProfileTiles(it, roadText) }
            if (failed || !autoSync || last != null) SyncFooter(last, busy, onSync)
        }
    }
}

@Composable
private fun SyncCard(last: SyncLogEntry?, busy: Boolean, onSync: () -> Unit) {
    val failed = last?.ok == false
    var showDetails by rememberSaveable { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(
            containerColor = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        stringResource(if (failed) R.string.sync_failed else if (last != null) R.string.sync_last else R.string.sync_village),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    last?.let { Text(formatTimestamp(it.at), style = MaterialTheme.typography.bodySmall) }
                }
                if (last != null && !failed) {
                    TextButton(onClick = { showDetails = !showDetails }) {
                        Text(stringResource(if (showDetails) R.string.hide_details else R.string.sync_details))
                    }
                }
            }
            if (failed) {
                last?.let { SelectionContainer { Text(SyncRunner.plainText(it.message), style = MaterialTheme.typography.bodyMedium) } }
                Text(stringResource(R.string.sync_retry_hint), style = MaterialTheme.typography.bodyMedium)
            }
            if (last == null) {
                Text(stringResource(R.string.sync_clip_hint), style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = onSync,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            ) {
                if (busy) {
                    LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Icon(painterResource(R.drawable.ic_sync), contentDescription = null, modifier = Modifier.size(ButtonDefaults.MediumIconSize))
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    stringResource(if (busy) R.string.syncing else if (failed) R.string.sync_retry else R.string.sync_from_clipboard),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                )
            }
            if (last != null && !failed && showDetails) {
                SelectionContainer { Text(SyncRunner.plainText(last.message), style = MaterialTheme.typography.bodyMedium) }
                Text(stringResource(R.string.sync_copy_hint), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun TimerCard(timer: DashboardTimer, townHall: Int?, builderHall: Int? = null) {
    val row = timer.row
    Card(
        modifier = Modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val categoryLabel = when (timer.category) {
                TimerFilter.BUILDER_BASE -> stringResource(R.string.filter_bb)
                TimerFilter.BUILDERS -> stringResource(if (row.goblin) R.string.cat_goblin_builder else R.string.cat_home_builder)
                TimerFilter.LAB -> stringResource(R.string.cat_lab)
                TimerFilter.PETS -> stringResource(R.string.cat_pets)
                else -> stringResource(timer.category.labelRes)
            }
            Text(
                categoryLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val context = LocalContext.current
            val iconPx = with(LocalDensity.current) { 48.dp.roundToPx() }
            val icon = remember(row.iconIds, row.iconLevel, iconPx, com.killersparrow1.clashtrackers.data.MaxDataStore.version) {
                val icons = WidgetIcons.get(context)
                row.iconIds.firstNotNullOfOrNull { icons.bitmapForLevel(it, row.iconLevel, iconPx) }?.asImageBitmap()
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier.iconTile(48.dp),
                    )
                }
                Text(row.label.replace(" → ", " ➛ "), style = MaterialTheme.typography.titleLargeEmphasized)
            }
            // The highest level this item can reach at your Town Hall, from the game data (home village items only).
            val maxData = remember(MaxDataStore.version) { MaxDataStore.get(context) }
            val maxLevel = remember(row.iconIds, row.iconLevel, row.kind, townHall, builderHall, maxData) {
                val level = row.iconLevel
                // Home village items are capped by the Town Hall, Builder Base items by the Builder Hall.
                val th = if (timer.category == TimerFilter.BUILDER_BASE) builderHall else townHall
                // A free Laboratory / Star Laboratory row only shows the building's picture: there is no upgrade to compare.
                if (level == null || th == null || row.kind == RowKind.IDLE) null
                else row.iconIds.firstNotNullOfOrNull { maxData.items[it] }
                    ?.let { item -> item.steps.indexOfLast { it.townHall <= th } + 1 }
                    ?.takeIf { it > 0 }
            }
            if (maxLevel != null && row.iconLevel != null) {
                Text(
                    stringResource(
                        when {
                            timer.category == TimerFilter.BUILDER_BASE ->
                                if (row.iconLevel >= maxLevel) R.string.timer_reaches_max_bb else R.string.timer_max_level_bb
                            row.iconLevel >= maxLevel -> R.string.timer_reaches_max
                            else -> R.string.timer_max_level
                        },
                        row.iconLevel, maxLevel, (if (timer.category == TimerFilter.BUILDER_BASE) builderHall else townHall) ?: 0,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BasicText(
                if (row.kind == RowKind.RUNNING) Countdown.text(row.remaining, stringResource(R.string.time_day_short)) else row.staticStatus,
                style = MaterialTheme.typography.displaySmallEmphasized.copy(
                    fontFeatureSettings = "tnum",
                    color = MaterialTheme.colorScheme.primary,
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 36.sp),
            )
            if (row.kind != RowKind.IDLE) {
                LinearWavyProgressIndicator(
                    progress = { row.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.percent_complete, (row.progress.coerceIn(0f, 1f) * 100).toInt()), style = MaterialTheme.typography.bodySmall)
            }
            if (row.kind == RowKind.RUNNING) {
                row.finishAt?.let {
                    // Highlighted completion time (same finishAt the countdown uses), so it stands out on the card.
                    Row(
                        Modifier
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.finishes_at, formatTimestamp(it)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                val helper = when (row.button) {
                    RowButton.APPRENTICE -> stringResource(R.string.apprentice_assigned)
                    RowButton.LAB_ASSISTANT -> stringResource(R.string.assistant_assigned)
                    else -> null
                }
                helper?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
            } else {
                Text(
                    stringResource(if (row.kind == RowKind.COMPLETED) R.string.row_completed_hint else R.string.row_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Three quick numbers under the village card: builders busy, when a builder frees up, when the lab is free. */
@Composable
internal fun StatTiles(model: WidgetModel, compact: Boolean = false) {
    val dayUnit = stringResource(R.string.time_day_short)
    val nextFree = if (model.buildersBusy < model.buildersTotal) stringResource(R.string.stat_free_now)
    else model.builderRows.filter { it.kind == RowKind.RUNNING && !it.goblin }.minOfOrNull { it.remaining }
        ?.let { Countdown.text(it, dayUnit) } ?: "—"
    val labRunning = (listOf(model.labRow) + model.extraLabRows).filter { it.kind == RowKind.RUNNING }
    val nextLab = if (labRunning.isEmpty()) stringResource(R.string.stat_free_now)
    else Countdown.text(labRunning.minOf { it.remaining }, dayUnit)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(stringResource(R.string.stat_builders), "${model.buildersBusy} / ${model.buildersTotal}", MaterialTheme.colorScheme.primary, Modifier.weight(1f), compact)
        StatTile(stringResource(R.string.stat_next_free), nextFree, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f), compact)
        StatTile(stringResource(R.string.stat_next_lab), nextLab, MaterialTheme.colorScheme.secondary, Modifier.weight(1f), compact)
    }
}

@Composable
internal fun StatTile(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier, compact: Boolean = false) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        // The compact size is for cards that already carry a lot (the Builder Base card), so it is no taller than the home card.
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, color = accent, maxLines = 1)
        }
    }
}

/** Side of every icon button in the header (account, pass, B.O.B.), so they match. */
internal val HeaderIconSize = 40.dp

/** A square rounded icon button with a thin outline, the common shape of the header icons. */
@Composable
internal fun HeaderIconButton(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    Box(
        Modifier.size(HeaderIconSize).clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The header's village controls on the Timers page: Gold Pass, B.O.B. (until unlocked) and the account button, right-aligned and the same size. */
@Composable
internal fun HeaderVillageActions(
    accounts: List<AccountMeta>,
    selectedTag: String?,
    export: VillageExport?,
    onSelect: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bobPlan = remember(export, MaxDataStore.version) { export?.let { com.killersparrow1.clashtrackers.core.BobPlanner.compute(MaxDataStore.get(context), it) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (selectedTag != null) GoldPassChip(selectedTag)
        if (bobPlan != null && !bobPlan.unlocked) BobChip(bobPlan)
        AccountSwitcherBar(accounts, selectedTag, onSelect, onRename, onDelete)
    }
}

/** The Gold Pass answer as an icon (silver for F2P, gold with the pass); it opens the same popup as the monthly question. */
@Composable
private fun GoldPassChip(tag: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    val answer = remember(tag, com.killersparrow1.clashtrackers.sync.GoldPassStore.version) {
        com.killersparrow1.clashtrackers.sync.GoldPassStore.answer(context, tag)
    }
    HeaderIconButton(stringResource(if (answer.gold) R.string.gold_pass_title_short else R.string.gold_pass_chip_f2p), { open = true }) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(if (answer.gold) R.drawable.gold_pass else R.drawable.silver_pass),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
        )
    }
    if (open) {
        GoldPassDialog(
            initial = answer,
            onSave = { gold, b, r ->
                com.killersparrow1.clashtrackers.sync.GoldPassStore.save(
                    context, tag, com.killersparrow1.clashtrackers.core.GoldPassLogic.seasonKey(System.currentTimeMillis(), com.killersparrow1.clashtrackers.online.OnlineData.seasonStart, com.killersparrow1.clashtrackers.online.OnlineData.seasonEnd), gold, b, r,
                )
                open = false
                scope.launch { com.killersparrow1.clashtrackers.sync.SyncRunner.refreshWidgets(context.applicationContext, "app") }
            },
            onLater = { open = false },
            laterLabel = stringResource(android.R.string.cancel),
        )
    }
}

@Composable
private fun GoldPassBanner(tag: String?, now: Long) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    val month = com.killersparrow1.clashtrackers.core.GoldPassLogic.seasonKey(now, com.killersparrow1.clashtrackers.online.OnlineData.seasonStart, com.killersparrow1.clashtrackers.online.OnlineData.seasonEnd)
    val day = com.killersparrow1.clashtrackers.core.GoldPassLogic.seasonDay(now, com.killersparrow1.clashtrackers.online.OnlineData.seasonStart, com.killersparrow1.clashtrackers.online.OnlineData.seasonEnd)
    val answer = remember(tag, com.killersparrow1.clashtrackers.sync.GoldPassStore.version) {
        com.killersparrow1.clashtrackers.sync.GoldPassStore.answer(context, tag)
    }
    val dismissed = remember(tag, month, com.killersparrow1.clashtrackers.sync.GoldPassStore.version) {
        com.killersparrow1.clashtrackers.sync.GoldPassStore.dismissedTarget(context, tag, month)
    }
    // Only for this month's answer, and only until the player updates it or dismisses this step.
    val target = if (answer.month == month)
        com.killersparrow1.clashtrackers.core.GoldPassLogic.bannerTarget(day, answer.gold, answer.builder)?.takeIf { it > dismissed }
    else null
    if (target == null) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.gold_pass_banner, day, target),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Button(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.gold_pass_banner_update))
                }
                androidx.compose.material3.TextButton(
                    onClick = { com.killersparrow1.clashtrackers.sync.GoldPassStore.dismissBanner(context, tag, month, target) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.gold_pass_banner_dismiss)) }
            }
        }
    }
    if (open) {
        GoldPassDialog(
            initial = answer,
            laterLabel = stringResource(android.R.string.cancel),
            onSave = { gold, b, r ->
                com.killersparrow1.clashtrackers.sync.GoldPassStore.save(context, tag, month, gold, b, r)
                open = false
                scope.launch { com.killersparrow1.clashtrackers.sync.SyncRunner.refreshWidgets(context.applicationContext, "settings") }
            },
            onLater = { open = false },
        )
    }
}

/** Pick which Town Hall 19 theme this account uses (the export lists owned themes but not the one shown). */
@Composable
private fun ThemePickerDialog(townHall: Int?, current: String?, themes: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.th_theme_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.th_theme_hint), style = MaterialTheme.typography.bodyMedium)
                themes.forEach { theme ->
                    val picture = remember(theme) {
                        WidgetIcons.get(context).townHall(townHall, with(density) { 64.dp.roundToPx() }, theme)?.asImageBitmap()
                    }
                    val label = when (theme) {
                        "archer" -> R.string.th_theme_archer
                        "barbarian" -> R.string.th_theme_barbarian
                        else -> R.string.th_theme_wizard
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                            .clickable { onPick(theme); onDismiss() }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (picture != null) Image(bitmap = picture, contentDescription = null, modifier = Modifier.size(48.dp))
                        Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        RadioButton(selected = theme == current, onClick = null)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/** Remembers that the "tap to change theme" bubble was shown, so it appears once. */
private object ThemeHint {
    private const val PREFS = "th_theme_hint"
    fun seen(c: android.content.Context) = runCatching { c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getBoolean("seen", false) }.getOrDefault(true)
    fun markSeen(c: android.content.Context) { runCatching { c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putBoolean("seen", true).apply() } }
}


/** One-time card for players without an API key: explains the online features and opens Settings, where the key goes. */
@Composable
private fun ConnectBanner(onOpenSettings: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var hidden by remember { mutableStateOf(com.killersparrow1.clashtrackers.online.OnlineKeyStore.hasKey(context) || com.killersparrow1.clashtrackers.online.OnlineKeyStore.bannerDismissed(context)) }
    if (hidden || com.killersparrow1.clashtrackers.online.OnlineData.on) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.game_clan_castle), contentDescription = null, modifier = Modifier.size(32.dp))
                Text(stringResource(R.string.connect_banner_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Text(stringResource(R.string.connect_banner_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Button(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.connect_banner_action)) }
                androidx.compose.material3.TextButton(
                    onClick = { com.killersparrow1.clashtrackers.online.OnlineKeyStore.dismissBanner(context); hidden = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.connect_banner_dismiss)) }
            }
        }
    }
}

/** The per-account alert switch: the bell swings when alerts come back on and dips when they are muted, with a soft tick. */
@Composable
private fun BellToggle(muted: Boolean, onToggle: () -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val swing = remember { androidx.compose.animation.core.Animatable(0f) }
    val dip = remember { androidx.compose.animation.core.Animatable(1f) }
    IconButton(onClick = {
        val turningOn = muted
        haptics.performHapticFeedback(
            if (turningOn) androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOn
            else androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOff,
        )
        onToggle()
        scope.launch {
            if (turningOn) {
                for (angle in floatArrayOf(22f, -16f, 10f, -5f, 0f)) {
                    swing.animateTo(angle, androidx.compose.animation.core.tween(90))
                }
            } else {
                dip.animateTo(0.65f, androidx.compose.animation.core.tween(90))
                dip.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f))
            }
        }
    }) {
        androidx.compose.animation.Crossfade(targetState = muted, animationSpec = androidx.compose.animation.core.tween(160), label = "bell") { off ->
            Icon(
                painterResource(if (off) R.drawable.ic_bell_off else R.drawable.ic_bell),
                contentDescription = stringResource(if (off) R.string.account_unmute else R.string.account_mute),
                tint = if (off) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                modifier = Modifier.graphicsLayer {
                    rotationZ = swing.value
                    scaleX = dip.value
                    scaleY = dip.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.1f)
                },
            )
        }
    }
}

@Composable
private fun PickerTile(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    Box(
        Modifier.size(64.dp).clip(shape)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}
