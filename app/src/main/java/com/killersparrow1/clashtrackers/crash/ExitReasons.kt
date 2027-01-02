package com.killersparrow1.clashtrackers.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build

/**
 * Why the app's last runs ended, as Android recorded it (Android 11 and newer). This covers what the crash screen
 * cannot: "app not responding" kills, native crashes and memory kills. Shown in the diagnostic report.
 */
object ExitReasons {
    private const val PREFS = "exit_reasons"
    private const val KEY_LAST = "last_logged"

    private fun name(reason: Int) = when (reason) {
        ApplicationExitInfo.REASON_ANR -> "ANR (app not responding)"
        ApplicationExitInfo.REASON_CRASH -> "crash (Java)"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash (native)"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "killed for low memory"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "killed for resource use"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "initialization failure"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "permission change"
        ApplicationExitInfo.REASON_SIGNALED -> "signal"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "stopped by the user"
        ApplicationExitInfo.REASON_USER_STOPPED -> "stopped by the user"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "dependency died"
        ApplicationExitInfo.REASON_EXIT_SELF -> "exited by itself"
        else -> "other ($reason)"
    }

    private fun importance(i: Int) = when {
        i <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "foreground"
        i <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "visible"
        i <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "service"
        else -> "background"
    }

    private fun recent(context: Context): List<ApplicationExitInfo> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        val am = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
        return runCatching { am.getHistoricalProcessExitReasons(context.packageName, 0, 8) }.getOrDefault(emptyList())
    }

    /** One line per recent exit, newest first; an ANR or native crash adds the first lines of Android's trace. */
    fun lines(context: Context): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return listOf("not available before Android 11")
        val fmt = java.text.SimpleDateFormat("dd.MM.yyyy, HH:mm:ss", java.util.Locale.getDefault())
        val out = ArrayList<String>()
        for (e in recent(context)) {
            out += "${fmt.format(java.util.Date(e.timestamp))}  ${name(e.reason)}  process=${e.processName}  was ${importance(e.importance)}" +
                (e.description?.takeIf { it.isNotBlank() }?.let { "  \"$it\"" } ?: "")
            if (e.reason == ApplicationExitInfo.REASON_ANR || e.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                runCatching {
                    e.traceInputStream?.bufferedReader()?.use { r -> r.lineSequence().take(40).forEach { out += "    $it" } }
                }
            }
        }
        return out.ifEmpty { listOf("none recorded") }
    }

    /** A note for the activity log, and whether the run ended badly (not responding, crash, memory or other kill). */
    data class Found(val text: String, val abnormal: Boolean)

    /** Newest exit that has not been written to the activity log yet (for a start-up note), or null. */
    fun unlogged(context: Context): Found? {
        val newest = recent(context).firstOrNull() ?: return null
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (newest.timestamp <= sp.getLong(KEY_LAST, 0L)) return null
        sp.edit().putLong(KEY_LAST, newest.timestamp).apply()
        val text = "Last run ended: ${name(newest.reason)}, was ${importance(newest.importance)}" +
            (newest.description?.takeIf { it.isNotBlank() }?.let { " (\"$it\")" } ?: "")
        val abnormal = newest.reason in listOf(
            ApplicationExitInfo.REASON_ANR, ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_LOW_MEMORY, ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE, ApplicationExitInfo.REASON_SIGNALED,
        )
        return Found(text, abnormal)
    }
}
