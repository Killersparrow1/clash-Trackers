package com.killersparrow1.clashtrackers.update

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.killersparrow1.clashtrackers.notify.EventAlerts
import com.killersparrow1.clashtrackers.online.OnlineData

/** One pull-down refresh for the whole app: everything that comes from online, and a look for a newer app release. */
object AppRefresh {
    /** Raised on each pull; the update dialog watches it and looks for a new release. */
    var updateTick by mutableIntStateOf(0)
        private set

    suspend fun run(context: Context, selectedTag: String?) {
        val c = context.applicationContext
        updateTick++
        runCatching { DataUpdater.refreshIfDue(c, force = true) }
        runCatching { SeasonConfigUpdater.refreshIfDue(c) }
        runCatching { FestivalCatalogUpdater.refresh(c) }
        runCatching { EventsStore.refresh(c) }
        runCatching { ClashKingDatesStore.refresh(c) }
        if (OnlineData.on) {
            selectedTag?.let { runCatching { OnlineData.refreshPlayer(c, it, force = true) } }
            selectedTag?.let { runCatching { OnlineData.refreshBattleLog(c, it, force = true) } }
            runCatching { OnlineData.refreshGoldPass(c, force = true) }
            runCatching { OnlineData.refreshWar(c) }
            runCatching { OnlineData.refreshClan(c, force = true) }
        }
        runCatching { com.killersparrow1.clashtrackers.widget.RankedWidgetUpdater.updateAll(c) }
        runCatching { com.killersparrow1.clashtrackers.widget.WarWidgetUpdater.updateAll(c) }
        runCatching { EventAlerts.schedule(c) }
    }
}
