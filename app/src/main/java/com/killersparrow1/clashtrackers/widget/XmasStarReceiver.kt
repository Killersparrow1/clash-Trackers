package com.killersparrow1.clashtrackers.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.killersparrow1.clashtrackers.notify.festival.FestivalStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The star on the Winter Village tree: a tap leaves a one-shot confetti for the next time the app comes to the front. */
class XmasStarReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_XMAS_STAR_TAPPED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (WinterVillageGate.active(context)) FestivalStore(context).setPendingConfetti(true)
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_XMAS_STAR_TAPPED = "com.killersparrow1.clashtrackers.ACTION_XMAS_STAR_TAPPED"
    }
}
