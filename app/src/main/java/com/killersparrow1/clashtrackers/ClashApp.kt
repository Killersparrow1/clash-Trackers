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
        // Optional Shizuku auto-import: reconnects whenever Shizuku (re)starts. A no-op when the user never turned it on.
        runCatching { if (!CrashReporter.isCrashProcess(this)) com.killersparrow1.clashtrackers.shizuku.ShizukuManager.init(this) }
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
        manager.dynamicShortcuts = listOf(shortcut)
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
