package com.killersparrow1.clashtrackers.crash

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.notify.Notifier

/** After a run that ended badly (see [ExitReasons]): a quiet notification that shares the diagnostic report when tapped. */
object ShareReportPrompt {
    private const val CHANNEL = "diagnostics"
    private const val ID = 7301

    fun post(context: Context) {
        if (!Notifier.allowed(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.report_prompt_channel), NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(
            context, ID, Intent(context, ShareReportActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(context.getString(R.string.report_prompt_title))
            .setContentText(context.getString(R.string.report_prompt_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        runCatching { nm.notify(ID, n) }
    }
}
