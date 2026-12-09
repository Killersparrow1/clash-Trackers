package com.killersparrow1.clashtrackers.online

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.killersparrow1.clashtrackers.MainActivity
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.Bedtime
import com.killersparrow1.clashtrackers.notify.Notifier

/** "You still have attacks left in the war": a nudge about 4 hours and again about 1 hour before battle day ends. */
object WarReminder {
    const val CHANNEL = "war_reminders"
    private const val PREFS = "war_reminder"

    /** Attacks the player has not used yet, or null when the player is not in this war (or it is not battle day). */
    fun attacksLeft(war: CurrentWarResponse, playerTag: String): Int? {
        if (war.state != "inWar") return null
        val me = CocApi.normaliseTag(playerTag) ?: return null
        val member = war.clan?.members?.firstOrNull { CocApi.normaliseTag(it.tag) == me } ?: return null
        val allowed = war.attacksPerMember.takeIf { it > 0 } ?: if (war.cwl) 1 else 2
        return (allowed - (member.attacks?.size ?: 0)).coerceAtLeast(0)
    }

    /**
     * Which reminder (in hours before the end: 4 or 1) is due now, or null. [sent] holds the ones already posted for this war.
     * Close to the end only the last-hour one is sent, never both at once.
     */
    fun due(remainingSec: Long, left: Int, sent: Set<Int>): Int? = when {
        left <= 0 || remainingSec <= 0 -> null
        remainingSec <= 3_600 -> 1.takeIf { it !in sent }
        remainingSec <= 4 * 3_600 -> 4.takeIf { 4 !in sent && 1 !in sent }
        else -> null
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Checks the saved war and posts a reminder when one is due. Called after each background refresh. */
    fun check(c: Context, nowSec: Long = System.currentTimeMillis() / 1000) {
        if (!OnlineKeyStore.enabled(c) || !OnlineKeyStore.warReminder(c)) return
        val war = OnlineData.war ?: return
        val tag = OnlineData.playerTag ?: return
        val left = attacksLeft(war, tag) ?: return
        val end = CocApi.parseTime(war.endTime) ?: return
        val key = "sent_$end"
        val sent = prefs(c).getStringSet(key, emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()
        val which = due(end - nowSec, left, sent) ?: return
        if (post(c, left, end - nowSec)) {
            val marked = if (which == 1) setOf(4, 1) else sent + which
            prefs(c).edit().clear().putStringSet(key, marked.map { it.toString() }.toSet()).apply() // older wars are forgotten
        }
    }

    private fun ensureChannel(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, c.getString(R.string.war_reminder_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun post(c: Context, left: Int, remainingSec: Long): Boolean {
        if (!Notifier.allowed(c)) return false
        ensureChannel(c)
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = c.resources.getQuantityString(R.plurals.war_reminder_body, left, left, Bedtime.durationLabel(remainingSec.coerceAtLeast(60)))
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(c.getString(R.string.war_reminder_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, c.getString(R.string.notif_action_open), Notifier.openIntent(c))
            .build()
        return try { NotificationManagerCompat.from(c).notify(7410, n); true } catch (_: SecurityException) { false }
    }

    /** For the developer test button. */
    fun test(c: Context): Boolean = post(c, 2, 3 * 3_600L + 20 * 60L)
}
