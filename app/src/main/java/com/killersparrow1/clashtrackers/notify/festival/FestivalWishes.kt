package com.killersparrow1.clashtrackers.notify.festival

import android.content.Context
import com.killersparrow1.clashtrackers.core.festival.Composed
import com.killersparrow1.clashtrackers.core.festival.Festival
import com.killersparrow1.clashtrackers.core.festival.FestivalPersonalizer
import com.killersparrow1.clashtrackers.core.festival.StyleBandit
import java.time.LocalDate

/** Picks the text of one wish from the imported village (or the plain template when there is none), avoiding recent lines. */
object FestivalWishes {
    suspend fun compose(c: Context, store: FestivalStore, f: Festival, date: LocalDate, username: String?): Composed {
        val snapshot = runCatching { VillageSnapshotFactory.current(c) }.getOrNull()
        val stats = store.styleStats()
        val last = store.lastStyle()
        return runCatching {
            FestivalPersonalizer.compose(f, date, snapshot, username, recentRules = store.recentRules(), lastStyle = store.lastStyle(), choose = { allowed -> StyleBandit.choose(allowed, stats, last) })
        }.getOrElse { Composed(FestivalPersonalizer.plain(f, date, username), null, null) }
    }
}
