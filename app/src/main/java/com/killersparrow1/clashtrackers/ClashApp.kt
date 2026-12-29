package com.killersparrow1.clashtrackers

import android.app.Application
import android.content.Context
import com.killersparrow1.clashtrackers.crash.CrashReporter
import kotlinx.coroutines.launch

/**
 * Installs the crash catcher as early as possible: `attachBaseContext` runs before any
 * ContentProvider (androidx.startup) and before `onCreate`, so even start-up crashes are caught.
 * The `:crash` process (the crash screen itself) keeps the system handler, so a broken crash
 * screen can never loop.
 */
class ClashApp : Application() {
    override fun onCreate() {
        super.onCreate()
        night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        // Event alerts keep one alarm for the next alert; make sure it exists (it is cleared by force-stop, not by a reboot).
        runCatching { if (!CrashReporter.isCrashProcess(this)) com.killersparrow1.clashtrackers.notify.EventAlerts.schedule(this) }
        runCatching { if (!CrashReporter.isCrashProcess(this)) com.killersparrow1.clashtrackers.notify.HelperAlerts.schedule(this) }
        com.killersparrow1.clashtrackers.widget.WidgetFonts.init(this)
        // Festival wishes: keep the pending jobs in step with the date, the settings and the catalog (a no-op while the switch is off).
        runCatching {
            if (!CrashReporter.isCrashProcess(this)) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                    runCatching { com.killersparrow1.clashtrackers.notify.festival.FestivalScheduler.reschedule(this@ClashApp) }
                }
            }
        }
        // The icon's "Sync" shortcut is published here (not in shortcuts.xml) so its target is built from this app's own package.
        runCatching { if (!CrashReporter.isCrashProcess(this)) publishSyncShortcut() }
        runCatching { com.killersparrow1.clashtrackers.ui.ScrollBlurSetting.init(this) }
        runCatching { com.killersparrow1.clashtrackers.ui.GlassSetting.init(this) }
        // The "app closed unexpectedly" notification was removed; drop its channel if an earlier build created it.
        runCatching { getSystemService(android.app.NotificationManager::class.java)?.deleteNotificationChannel("diagnostics") }
        // A run that ended in a freeze or a kill leaves no crash screen: write Android's reason into the activity log on the next start.
        runCatching {
            if (!CrashReporter.isCrashProcess(this)) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                    runCatching {
                        com.killersparrow1.clashtrackers.crash.ExitReasons.unlogged(this@ClashApp)?.let {
                            com.killersparrow1.clashtrackers.data.StateRepository(this@ClashApp).log("start", null, it.text)
                        }
                    }
                }
            }
        }
        watchWallpaper()
        // Optional Shizuku auto-import: reconnects whenever Shizuku (re)starts. A no-op when the user never turned it on.
        runCatching { if (!CrashReporter.isCrashProcess(this)) com.killersparrow1.clashtrackers.shizuku.ShizukuManager.init(this) }
    }

    private var night: Boolean? = null

    private fun redrawWidgets(source: String) {
        if (CrashReporter.isCrashProcess(this)) return
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            runCatching { com.killersparrow1.clashtrackers.widget.WidgetUpdater.updateAll(this@ClashApp, source) }
            runCatching { com.killersparrow1.clashtrackers.widget.NextWidgetUpdater.updateAll(this@ClashApp) }
            runCatching { com.killersparrow1.clashtrackers.widget.WarWidgetUpdater.updateAll(this@ClashApp) }
            runCatching { com.killersparrow1.clashtrackers.widget.RoadWidgetUpdater.updateAll(this@ClashApp, force = true) }
            runCatching { com.killersparrow1.clashtrackers.widget.RankedWidgetUpdater.updateAll(this@ClashApp) }
        }
    }

    /** The glass widget themes show a blurred copy of the wallpaper; redraw them when the wallpaper changes while the process is alive. */
    private fun watchWallpaper() {
        if (CrashReporter.isCrashProcess(this)) return
        val changed = {
            com.killersparrow1.clashtrackers.widget.WidgetGlass.dropWallpaper()
            if (com.killersparrow1.clashtrackers.widget.WidgetGlass.inUse(this)) redrawWidgets("wallpaper")
        }
        runCatching {
            val filter = android.content.IntentFilter(android.content.Intent.ACTION_WALLPAPER_CHANGED)
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(context: android.content.Context, intent: android.content.Intent) { changed() }
            }
            if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
            else registerReceiver(receiver, filter)
        }
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                android.app.WallpaperManager.getInstance(this).addOnColorsChangedListener(
                    { _, _ -> changed() }, android.os.Handler(android.os.Looper.getMainLooper()),
                )
            }
        }
    }

    /** The glass widget themes follow the system theme; redraw the widgets when it changes while the app process is alive. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val now = (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (night != null && night != now && !CrashReporter.isCrashProcess(this)) {
            redrawWidgets("theme")
        }
        night = now
    }

    private fun publishSyncShortcut() {
        val manager = getSystemService(android.content.pm.ShortcutManager::class.java) ?: return
        val intent = android.content.Intent(this, com.killersparrow1.clashtrackers.sync.SyncActivity::class.java)
            .setAction(android.content.Intent.ACTION_MAIN)
        val shortcut = android.content.pm.ShortcutInfo.Builder(this, "sync_clipboard")
            .setShortLabel(getString(R.string.shortcut_sync_short))
            .setLongLabel(getString(R.string.shortcut_sync_long))
            .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_shortcut_sync))
            .setIntent(intent)
            .build()
        val share = android.content.pm.ShortcutInfo.Builder(this, "share_report")
            .setShortLabel(getString(R.string.shortcut_report_short))
            .setLongLabel(getString(R.string.shortcut_report_long))
            .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_shortcut_sync))
            .setIntent(android.content.Intent(this, com.killersparrow1.clashtrackers.crash.ShareReportActivity::class.java).setAction(android.content.Intent.ACTION_MAIN))
            .build()
        manager.dynamicShortcuts = listOf(shortcut, share)
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // The crash catcher must never be the thing that stops the app from starting.
        try {
            if (!CrashReporter.isCrashProcess(this)) CrashReporter.install(this)
        } catch (_: Throwable) {
        }
    }
}
