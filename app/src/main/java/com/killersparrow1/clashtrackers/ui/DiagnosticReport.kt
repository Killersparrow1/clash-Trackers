package com.killersparrow1.clashtrackers.ui

import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.killersparrow1.clashtrackers.core.AppState
import com.killersparrow1.clashtrackers.core.SyncLog
import com.killersparrow1.clashtrackers.core.WidgetModel
import com.killersparrow1.clashtrackers.core.formatTimestamp
import com.killersparrow1.clashtrackers.crash.CrashReporter
import com.killersparrow1.clashtrackers.notify.Notifier
import com.killersparrow1.clashtrackers.sync.ClockTowerTracking
import com.killersparrow1.clashtrackers.widget.WidgetAlarm
import com.killersparrow1.clashtrackers.widget.WidgetIcons
import com.killersparrow1.clashtrackers.widget.WidgetUpdater

/** One row of the health checklist: a short label and whether it is fine. */
data class HealthCheck(val label: String, val ok: Boolean, val detail: String = "")

object DiagnosticReport {
    private const val LOG_LINES = 30
    private const val CRASH_LINES = 40


    /** Phone state that decides whether timers, alerts and widgets keep running (memory, storage, power, network, locale). */
    private fun deviceReport(context: Context): List<String> {
        val out = mutableListOf<String>()
        runCatching {
            val am = context.getSystemService(android.app.ActivityManager::class.java)
            val mi = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            out += "Memory: ${mi.availMem shr 20} MB free of ${mi.totalMem shr 20} MB, low memory: ${mi.lowMemory}, app limit ${am.memoryClass} MB"
            out += "Background restricted: ${am.isBackgroundRestricted}"
        }
        runCatching {
            val st = android.os.StatFs(context.filesDir.path)
            out += "Storage free: ${(st.availableBytes shr 20)} MB"
        }
        runCatching {
            val pm = context.getSystemService(PowerManager::class.java)
            out += "Battery saver: ${pm.isPowerSaveMode}; idle mode: ${pm.isDeviceIdleMode}; ignoring optimisations: ${pm.isIgnoringBatteryOptimizations(context.packageName)}"
        }
        runCatching {
            val um = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
            val bucket = when (um.appStandbyBucket) {
                android.app.usage.UsageStatsManager.STANDBY_BUCKET_ACTIVE -> "active"
                android.app.usage.UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> "working set"
                android.app.usage.UsageStatsManager.STANDBY_BUCKET_FREQUENT -> "frequent"
                android.app.usage.UsageStatsManager.STANDBY_BUCKET_RARE -> "rare"
                android.app.usage.UsageStatsManager.STANDBY_BUCKET_RESTRICTED -> "restricted"
                else -> "other (${um.appStandbyBucket})"
            }
            out += "Standby bucket: $bucket"
        }
        runCatching {
            val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
            val net = cm.activeNetwork
            val caps = net?.let { cm.getNetworkCapabilities(it) }
            val kind = when {
                caps == null -> "none"
                caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile data"
                else -> "other"
            }
            val ok = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            val saver = when (cm.restrictBackgroundStatus) {
                android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> "on (app restricted)"
                android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> "on (app allowed)"
                else -> "off"
            }
            out += "Network: $kind, internet verified: $ok, metered: ${cm.isActiveNetworkMetered}, data saver: $saver"
        }
        runCatching {
            val c = context.resources.configuration
            val dm = context.resources.displayMetrics
            out += "Locale: ${c.locales[0]}, time zone: ${java.util.TimeZone.getDefault().id}, 24-hour: ${android.text.format.DateFormat.is24HourFormat(context)}"
            out += "Screen: ${dm.widthPixels}x${dm.heightPixels} px, density ${dm.density}, font scale ${c.fontScale}, dark: ${(c.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES}"
        }
        runCatching {
            val cr = context.contentResolver
            fun scale(name: String) = android.provider.Settings.Global.getFloat(cr, name, 1f)
            out += "Animation scales: window ${scale(android.provider.Settings.Global.WINDOW_ANIMATION_SCALE)}, animator ${scale(android.provider.Settings.Global.ANIMATOR_DURATION_SCALE)}"
        }
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            out += "Installed: ${formatTimestamp(info.firstInstallTime / 1000)}, updated ${formatTimestamp(info.lastUpdateTime / 1000)}; installer ${context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName ?: "none"}"
        }
        return out
    }

    /** What decides whether a widget keeps its pictures: screen size, the launcher's picture budget, and the icon files. */
    private fun widgetEnvReport(context: Context): List<String> {
        val out = mutableListOf<String>()
        val manager = android.appwidget.AppWidgetManager.getInstance(context)
        val dm = context.resources.displayMetrics
        // Android refuses a widget update whose pictures take more than about 1.5 screens of memory.
        val budgetMb = (dm.widthPixels.toLong() * dm.heightPixels * 4 * 3 / 2) shr 20
        out += "Picture budget per update: about $budgetMb MB"
        val providers = listOf(
            "Timer" to com.killersparrow1.clashtrackers.widget.ClashWidgetReceiver::class.java,
            "Road to max" to com.killersparrow1.clashtrackers.widget.RoadWidgetReceiver::class.java,
            "Next up" to com.killersparrow1.clashtrackers.widget.NextWidgetReceiver::class.java,
            "Next up stack" to com.killersparrow1.clashtrackers.widget.NextStackReceiver::class.java,
            "Clan war" to com.killersparrow1.clashtrackers.widget.WarWidgetReceiver::class.java,
            "Trophies" to com.killersparrow1.clashtrackers.widget.RankedWidgetReceiver::class.java,
        )
        out += "Placed: " + providers.joinToString(", ") { (n, c) ->
            "$n ${runCatching { manager.getAppWidgetIds(android.content.ComponentName(context, c)).size }.getOrDefault(-1)}"
        }
        runCatching {
            val icons = WidgetIcons.get(context)
            val remote = java.io.File(context.filesDir, "remote_icons").list()?.size ?: 0
            out += "Icon files: ${icons.available.size} available, $remote downloaded"
        }
        runCatching {
            val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
            bmp.recycle()
            out += "Bitmap test: ok"
        }.onFailure { out += "Bitmap test: FAILED (${it.javaClass.simpleName})" }
        return out
    }

    /** Settings that commonly stop timers and alerts, checked right now. */
    fun health(context: Context, state: AppState): List<HealthCheck> {
        val iconCount = runCatching { WidgetIcons.get(context).available.size }.getOrDefault(0)
        val battery = runCatching {
            context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
        return listOf(
            HealthCheck("Saved village", state.export != null, if (state.export == null) "paste your export first" else ""),
            HealthCheck("Notifications allowed", Notifier.allowed(context), "finish alerts need this"),
            HealthCheck("Exact alarms allowed", WidgetAlarm.canScheduleExact(context), "alerts may be late without it"),
            HealthCheck("Battery: not restricted", battery, "restricted apps can stop updating"),
            HealthCheck("Icons bundled", iconCount > 0, "$iconCount files"),
        )
    }

    /** A plain-text summary for a GitHub issue. It never includes the player tag or name. */
    fun build(context: Context, state: AppState, model: WidgetModel, log: SyncLog, now: Long): String = buildString {
        appendLine("Clash Trackers diagnostic report")
        appendLine("App: ${appVersion(context)}")
        appendLine("Font: ${com.killersparrow1.clashtrackers.ui.theme.AppFontStore.get(context).key}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("System: ${Build.DISPLAY}")
        runCatching {
            val home = context.packageManager.resolveActivity(
                android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME),
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY,
            )?.activityInfo?.packageName
            if (home != null) appendLine("Launcher: $home")
        }
        appendLine("Time: ${formatTimestamp(now)}")
        appendLine()
        runCatching { deviceReport(context) }.getOrNull()?.let { lines ->
            appendLine("Device state")
            lines.forEach { appendLine("  $it") }
            appendLine()
        }
        appendLine("Health")
        health(context, state).forEach { appendLine("  ${if (it.ok) "OK  " else "FAIL"} ${it.label}${if (it.detail.isNotEmpty() && !it.ok) " (${it.detail})" else ""}") }
        appendLine("  Clock Tower chip: ${if (ClockTowerTracking.enabled(context)) "on" else "off"}, alert: ${if (ClockTowerTracking.alertEnabled(context)) "on" else "off"}")
        appendLine()
        appendLine("Widgets")
        val count = runCatching { WidgetUpdater.widgetIds(context).size + com.killersparrow1.clashtrackers.widget.RoadWidgetUpdater.ids(context).size }.getOrDefault(-1)
        appendLine("  placed: $count")
        runCatching { widgetEnvReport(context) }.getOrNull()?.forEach { appendLine("  $it") }
        runCatching { widgetSizeReport(context, state) }.getOrNull()?.lines()?.filter { it.isNotBlank() }?.forEach { appendLine("  $it") }
        runCatching {
            val fmt = java.text.SimpleDateFormat("dd.MM.yyyy, HH:mm:ss", java.util.Locale.getDefault())
            WidgetUpdater.widgetIds(context).forEach { id ->
                val drawn = com.killersparrow1.clashtrackers.widget.WidgetRenderer.lastDrawn[id]?.let { fmt.format(java.util.Date(it)) } ?: "not since the app started"
                val path = com.killersparrow1.clashtrackers.widget.WidgetRenderer.listPaths[id] ?: "unknown"
                val loaded = com.killersparrow1.clashtrackers.widget.WidgetListService.lastLoads[id]?.let { fmt.format(java.util.Date(it)) } ?: "not since the app started"
                appendLine("  Widget #$id: last drawn $drawn · $path · list last loaded by the launcher $loaded")
            }
        }
        appendLine()
        runCatching {
            // Where the game lives and what the clipboard holds right now (length and first character only, never the text).
            val game = try {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo("com.supercell.clashofclans", 0).versionName
            } catch (_: Throwable) { null }
            val userId = android.os.Process.myUid() / 100000
            val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
            appendLine("Clash of Clans")
            appendLine("  Game: ${game?.let { "installed ($it)" } ?: "not visible to this app"}; this app runs as user $userId" + if (userId != 0) " (not the main user)" else "")
            appendLine("  Clipboard now: " + when {
                clip == null -> "empty or not readable from here"
                else -> "${clip.length} characters, " + if (clip.trimStart().startsWith("{")) "starts like a village export" else "does not start like a village export"
            })
            appendLine()
        }
        runCatching { com.killersparrow1.clashtrackers.shizuku.ShizukuManager.report(context) }.getOrNull()?.let { lines ->
            appendLine("Shizuku")
            lines.forEach { appendLine("  $it") }
            appendLine()
        }
        runCatching { com.killersparrow1.clashtrackers.notify.Notifier.report(context) }.getOrNull()?.let { lines ->
            appendLine("Notifications")
            lines.forEach { appendLine("  $it") }
            appendLine()
        }
        appendLine("Village")
        val e = state.export
        if (e == null) appendLine("  none saved") else {
            appendLine("  Town Hall: ${e.townHallLevel ?: "?"}, jobs: ${e.jobs.size}, copied: ${formatTimestamp(e.timestamp)}")
            val boosts = listOfNotNull(
                e.builderBoostRemaining?.let { "builder potion ${it}s" },
                e.labBoostRemaining?.let { "research potion ${it}s" },
                e.petBoostRemaining?.let { "pet potion ${it}s" },
                e.builderBiteRemaining?.let { "builder bite ${it}s" },
                e.studySoupRemaining?.let { "study soup ${it}s" },
                e.clockTowerLevel?.let { "clock tower L$it" },
                e.clockTowerBoostRemaining?.let { "clock tower boost ${it}s" },
                e.clockTowerCooldownRemaining?.let { "clock tower cooldown ${it}s" },
            )
            appendLine("  Detected: ${if (boosts.isEmpty()) "no boosts" else boosts.joinToString(", ")}")
        }
        appendLine()
        appendLine("Row icons (name -> data ids, level -> file)")
        val icons = WidgetIcons.get(context)
        (model.builderRows + model.labRows + listOf(model.petRow) + model.bbRows + listOfNotNull(model.starLabRow)).forEach { r ->
            val decoded = runCatching { r.iconIds.firstNotNullOfOrNull { icons.bitmapForLevel(it, r.iconLevel, 48) } != null }.getOrDefault(false)
            appendLine("  ${r.name}: ${r.iconIds} L${r.iconLevel ?: "-"} -> ${icons.fileFor(r.iconIds, r.iconLevel) ?: "none"}, drawn: ${if (decoded) "yes" else "NO"}")
        }
        appendLine()
        appendLine("Widget text")
        widgetPreview(model).lines().forEach { appendLine("  $it") }
        appendLine()
        appendLine("Recent activity (newest first)")
        if (log.entries.isEmpty()) appendLine("  none")
        log.entries.take(LOG_LINES).forEach { appendLine("  ${it.line()}") }
        appendLine()
        appendLine("How the last runs ended (Android's own record)")
        runCatching { com.killersparrow1.clashtrackers.crash.ExitReasons.lines(context) }.getOrDefault(listOf("unreadable")).forEach { appendLine("  $it") }
        appendLine()
        appendLine("Last crash")
        val crash = CrashReporter.lastReport(context)
        if (crash == null) appendLine("  none saved") else crash.lines().take(CRASH_LINES).forEach { appendLine("  $it") }
    }
}
