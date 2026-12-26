package com.killersparrow1.clashtrackers.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.killersparrow1.clashtrackers.core.AccountSettings
import com.killersparrow1.clashtrackers.core.AppSettings
import com.killersparrow1.clashtrackers.core.Finish
import com.killersparrow1.clashtrackers.core.FinishNotices
import com.killersparrow1.clashtrackers.sync.GoldPassStore
import com.killersparrow1.clashtrackers.core.WidgetActions
import com.killersparrow1.clashtrackers.core.WidgetModelBuilder
import com.killersparrow1.clashtrackers.core.WidgetSchedule
import com.killersparrow1.clashtrackers.data.Names
import com.killersparrow1.clashtrackers.data.StateRepository
import com.killersparrow1.clashtrackers.data.Times
import com.killersparrow1.clashtrackers.data.WidgetTexts
import com.killersparrow1.clashtrackers.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The home-screen widget, drawn with plain RemoteViews (not Glance) so it can use the Lilita One
 * font, Chronometer countdowns, progress bars and the design's drawables.
 * The class name is unchanged from the Glance version so a placed widget keeps working.
 *
 * Also the app's single broadcast entry point: widget button taps (step 5), the redraw and
 * finish alarms, and boot / app update / clock change, which all end in [WidgetUpdater.updateAll].
 */
class ClashWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context, "widget")

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context, "widget")

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        runAsync {
            val repo = StateRepository(context.applicationContext)
            for (id in appWidgetIds) {
                WidgetGlass.forget(context, id)
                WidgetStack.forget(context, id)
                repo.removeWidgetAccount(id)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TICK -> refresh(context, "widget")
            ACTION_FINISH -> refresh(context, "alarm")
            ACTION_TAP -> tap(context, intent)
            ACTION_STACK -> {
                // The account name was tapped on a stacked widget: show the next account.
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) WidgetStack.step(context, id)
                refresh(context, "widget")
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, ACTION_QUICKBOOT,
            -> refresh(context, "system")
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDisabled(context: Context) = WidgetAlarm.cancelRedraw(context)

    private fun refresh(context: Context, source: String) = runAsync { WidgetUpdater.updateAll(context, source) }

    /** A widget button: `clashtracker://tap/<action>/<arg>?account=<tag>`. Saved, logged, then redrawn at once. */
    private fun tap(context: Context, intent: Intent) {
        val segments = intent.data?.pathSegments.orEmpty()
        val action = segments.getOrNull(0) ?: return
        val arg = segments.getOrNull(1) ?: return
        val accountTag = intent.data?.getQueryParameter("account")
        runAsync {
            val app = context.applicationContext
            val repo = StateRepository(app)
            try {
                val accounts = repo.accounts.first()
                val selected = repo.selectedAccountTag.first()
                val tag = accountTag ?: selected ?: accounts.firstOrNull()?.tag ?: return@runAsync
                val settings = repo.getAccountSettings(tag)
                val now = System.currentTimeMillis() / 1000
                repo.updateAccountState(tag) { before ->
                    WidgetActions.apply(before, action, arg, now, settings.boosts)
                }
                repo.log("tap", null, "Tap on $tag: $action/$arg")
            } catch (t: Throwable) {
                repo.log("tap", false, "Tap failed: ${t.javaClass.simpleName}: ${t.message}")
            }
            WidgetUpdater.updateAll(app, "tap")
        }
    }

    private fun runAsync(block: suspend () -> Unit) {
        val pending = goAsync()
        scope.launch {
            try {
                block()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TICK = "com.killersparrow1.clashtrackers.WIDGET_TICK"
        const val ACTION_FINISH = "com.killersparrow1.clashtrackers.JOB_FINISH"
        const val ACTION_TAP = "com.killersparrow1.clashtrackers.WIDGET_TAP"
        const val ACTION_STACK = "com.killersparrow1.clashtrackers.WIDGET_STACK"
        /** Some ROMs send this instead of BOOT_COMPLETED after a fast reboot. */
        const val ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

object WidgetUpdater {

    /** The model one placed widget shows right now (also used by the scrolling list's service), or null with no data. */
    suspend fun modelFor(context: Context, id: Int, tagOverride: String? = null): Pair<com.killersparrow1.clashtrackers.core.WidgetModel, Boolean> {
        val app = context.applicationContext
        val repo = StateRepository(app)
        val accounts = repo.accounts.first()
        val tag = tagOverride ?: WidgetStack.tagFor(app, id, repo.getWidgetAccount(id) ?: repo.selectedAccountTag.first() ?: accounts.firstOrNull()?.tag, accounts)
        val state = if (tag != null) repo.getAccountState(tag) else repo.currentState()
        val acctSettings = if (tag != null) repo.getAccountSettings(tag) else AccountSettings()
        val global = repo.currentSettings()
        val settings = AppSettings(
            totalBuildersOverride = acctSettings.totalBuildersOverride,
            boosts = acctSettings.boosts,
            notificationsEnabled = global.notificationsEnabled,
            liveCountdown = global.liveCountdown,
            playerName = acctSettings.playerName,
        )
        val model = WidgetModelBuilder.build(
            state, settings, Names.get(app), Times.get(app), System.currentTimeMillis() / 1000, tag ?: "",
            repo.getWidgetTheme(id), WidgetTexts.get(app), GoldPassStore.reduction(app, tag),
        )
        return model to settings.liveCountdown
    }

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, ClashWidgetReceiver::class.java))

    /**
     * Everything that follows a change or an alarm: posts "… free" notifications for jobs that just
     * finished across all accounts, re-renders every placed widget with its account's state, and schedules alarms.
     */
    suspend fun updateAll(context: Context, source: String): Int {
        val app = context.applicationContext
        val repo = StateRepository(app)
        return try {
            val names = Names.get(app)
            val widgetText = WidgetTexts.get(app)
            val nowMs = System.currentTimeMillis()
            val now = nowMs / 1000

            val accounts = repo.accounts.first()
            val selectedTag = repo.selectedAccountTag.first()
            val globalSettings = repo.currentSettings()

            val allFinishTimes = mutableListOf<Long>()
            val helperReady = mutableListOf<com.killersparrow1.clashtrackers.notify.HelperAlerts.Entry>()
            val ctAlert = com.killersparrow1.clashtrackers.sync.ClockTowerTracking.alertEnabled(app)
            val idleAfter = com.killersparrow1.clashtrackers.sync.IdleAlert.afterSec(app)
            for (acct in accounts) {
                val state = repo.getAccountState(acct.tag)
                val acctSettings = repo.getAccountSettings(acct.tag)
                val settings = AppSettings(
                    totalBuildersOverride = acctSettings.totalBuildersOverride,
                    boosts = acctSettings.boosts,
                    notificationsEnabled = globalSettings.notificationsEnabled,
                    liveCountdown = globalSettings.liveCountdown,
                    playerName = acctSettings.playerName,
                )
                try {
                    val r = FinishNotices.check(
                        state, settings, names, now, ctAlert, idleAfter,
                        homeAlerts = Notifier.homeAlerts(app), builderBaseAlerts = Notifier.builderBaseAlerts(app),
                    )
                    val fresh = withSuggestions(app, state, names, now, r.notices.filter { it.jobKey !in state.notified })
                    repo.updateAccountState(acct.tag) { st ->
                        st.copy(notified = r.notified)
                    }
                    if (fresh.isNotEmpty()) {
                        if (globalSettings.notificationsEnabled && !com.killersparrow1.clashtrackers.notify.AccountMute.isMuted(app, acct.tag)) {
                            val posted = Notifier.post(
                                app, fresh, acct.displayName, acct.tag, accounts.size > 1,
                                labLevel = state.export?.labLevel,
                                petHouseLevel = state.export?.ownedLevels?.get(1000068)?.maxOrNull(),
                            )
                            repo.log(source, null, if (posted) "Notified (${acct.tag}): " + fresh.joinToString("; ") { it.title }
                                else "Not notified (notifications are blocked for the app): " + fresh.joinToString("; ") { it.title })
                        } else {
                            repo.log(source, null, "Finished (${acct.tag}, notifications off or account muted): " + fresh.joinToString("; ") { it.title })
                        }
                    }
                } catch (t: Throwable) {
                    repo.log(source, false, "Notification failed (${acct.tag}): ${t.javaClass.simpleName}: ${t.message}")
                }

                FinishNotices.alarmAt(state, settings, now, ctAlert, idleAfter)?.let { allFinishTimes.add(it) }
                if (!com.killersparrow1.clashtrackers.notify.AccountMute.isMuted(app, acct.tag)) helperReady += com.killersparrow1.clashtrackers.notify.HelperAlerts.upcoming(state.export, acct.tag, acct.displayName, now)
            }
            runCatching { com.killersparrow1.clashtrackers.notify.HelperAlerts.plan(app, helperReady) }

            WidgetAlarm.scheduleFinish(app, allFinishTimes.minOrNull()?.times(1000))
            runCatching {
                val liveModel = if (com.killersparrow1.clashtrackers.notify.LiveStatus.enabled(app)) modelFor(app, -1).first else null
                com.killersparrow1.clashtrackers.notify.LiveStatus.update(app, liveModel)
            }

            val manager = AppWidgetManager.getInstance(app)
            // The Road to max widget only changes with the data, so it is redrawn here and needs no alarm.
            val roadCount = RoadWidgetUpdater.updateAll(app) + NextWidgetUpdater.updateAll(app) + WarWidgetUpdater.updateAll(app) + RankedWidgetUpdater.updateAll(app)
            val ids = widgetIds(app)
            if (ids.isEmpty()) {
                // Next up widgets show the short countdown when Live seconds is off: redraw them when it changes.
                NextWidgetUpdater.pendingEdge?.let { WidgetAlarm.scheduleRedraw(app, it) } ?: WidgetAlarm.cancelRedraw(app)
                return roadCount
            }

            val renderer = WidgetRenderer(app)
            val nextUpdates = mutableListOf<Long>()
            val fallbackTag = selectedTag ?: accounts.firstOrNull()?.tag

            for (id in ids) {
                val tag = WidgetStack.tagFor(app, id, repo.getWidgetAccount(id) ?: fallbackTag, accounts)
                val state = if (tag != null) repo.getAccountState(tag) else repo.currentState()
                val acctSettings = if (tag != null) repo.getAccountSettings(tag) else AccountSettings()
                val settings = AppSettings(
                    totalBuildersOverride = acctSettings.totalBuildersOverride,
                    boosts = acctSettings.boosts,
                    notificationsEnabled = globalSettings.notificationsEnabled,
                    liveCountdown = globalSettings.liveCountdown,
                    playerName = acctSettings.playerName,
                )

                val theme = repo.getWidgetTheme(id)
                val model = WidgetModelBuilder.build(state, settings, names, Times.get(app), now, tag ?: "", theme, widgetText, GoldPassStore.reduction(app, tag))
                val style = repo.getWidgetStyle(id)
                try {
                    manager.updateAppWidget(id, renderer.render(model, settings.liveCountdown, manager.getAppWidgetOptions(id), style, id))
                } catch (e: RuntimeException) {
                    // Rows embedded in the widget (Android 17) were too big to send: use the list service instead.
                    if (!renderer.embedItems) throw e
                    renderer.embedItems = false
                    repo.log(source, false, "Embedded widget rows failed (${e.javaClass.simpleName}); using the list service")
                    manager.updateAppWidget(id, renderer.render(model, settings.liveCountdown, manager.getAppWidgetOptions(id), style, id))
                }
                WidgetRenderer.lastDrawn[id] = System.currentTimeMillis()
                manager.notifyAppWidgetViewDataChanged(id, com.killersparrow1.clashtrackers.R.id.list)

                WidgetSchedule.nextUpdateMs(model, nowMs, settings.liveCountdown)?.let { nextUpdates.add(it) }
            }
            NextWidgetUpdater.pendingEdge?.let { nextUpdates.add(it) }
            WidgetAlarm.scheduleRedraw(app, nextUpdates.minOrNull())
            if (source == "font") repo.log(source, true, "Font changed: redrew ${ids.size} widget(s) with ${com.killersparrow1.clashtrackers.ui.theme.AppFontStore.get(app).key}")
            ids.size + roadCount
        } catch (t: Throwable) {
            repo.log(source, false, "Widget refresh failed: ${t.javaClass.simpleName}: ${t.message}")
            -1
        }
    }
}

object WidgetAlarm {
    private const val SLACK_MS = 250L
    private const val MIN_DELAY_MS = 1_000L

    private fun intent(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code,
        Intent(context, ClashWidgetReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    fun scheduleRedraw(context: Context, atMs: Long?) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = intent(context, ClashWidgetReceiver.ACTION_TICK, 1)
        if (atMs == null) return am.cancel(pi)
        val at = maxOf(atMs + SLACK_MS, System.currentTimeMillis() + MIN_DELAY_MS)
        // Wake-capable and allowed in Doze: a plain RTC alarm is held back for hours while the phone
        // idles, and the chronometers (which cannot stop themselves) then count past their finish.
        try {
            if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun scheduleFinish(context: Context, atMs: Long?) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = intent(context, ClashWidgetReceiver.ACTION_FINISH, 2)
        if (atMs == null) return am.cancel(pi)
        val at = maxOf(atMs + SLACK_MS, System.currentTimeMillis() + MIN_DELAY_MS)
        try {
            if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancelRedraw(context: Context) = scheduleRedraw(context, null)
}

/** Adds "Suggestion: ..." to the "free" alerts (not the "still free" reminders or the Goblin Builder). */
private fun withSuggestions(
    app: Context, state: com.killersparrow1.clashtrackers.core.AppState, names: com.killersparrow1.clashtrackers.core.NameMap,
    now: Long, notices: List<com.killersparrow1.clashtrackers.core.FinishNotice>,
): List<com.killersparrow1.clashtrackers.core.FinishNotice> {
    val export = state.export ?: return notices
    if (notices.isEmpty() || !Notifier.suggestions(app)) return notices
    return runCatching {
        val data = com.killersparrow1.clashtrackers.data.MaxDataStore.get(app)
        val window = com.killersparrow1.clashtrackers.sync.SleepStore.get(app)
        val zone = java.time.ZoneId.systemDefault()
        val fmt = java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT)
        notices.map { n ->
            val job = export.jobs.firstOrNull { it.key == n.jobKey } ?: return@map n
            if (job.isGoblin) return@map n
            val slot = com.killersparrow1.clashtrackers.core.UpgradeSuggester.slotFor(job.category) ?: return@map n
            val s = com.killersparrow1.clashtrackers.core.UpgradeSuggester.suggest(data, export, slot, now, window, zone) ?: return@map n
            val ends = java.time.Instant.ofEpochSecond(s.finishAt).atZone(zone)
            val day = if (ends.toLocalDate() == java.time.Instant.ofEpochSecond(now).atZone(zone).toLocalDate()) "" else " " + ends.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
            val line = "Suggestion: ${names.name(s.id)} to level ${s.level}, " +
                "${com.killersparrow1.clashtrackers.core.Bedtime.durationLabel(s.seconds)} (ends$day ${fmt.format(ends)})."
            n.copy(text = n.text + "\n" + line)
        }
    }.getOrDefault(notices)
}
