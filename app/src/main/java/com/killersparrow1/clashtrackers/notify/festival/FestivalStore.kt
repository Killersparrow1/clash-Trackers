package com.killersparrow1.clashtrackers.notify.festival

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.killersparrow1.clashtrackers.core.festival.FestivalPlanner
import com.killersparrow1.clashtrackers.core.festival.FestivalPrefs
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

private val Context.festivalStore: DataStore<Preferences> by preferencesDataStore(name = "festival")

/** Festival wishes settings and bookkeeping, in their own DataStore. */
class FestivalStore(context: Context) {
    private val store = context.applicationContext.festivalStore

    private object K {
        val NOTIFIED = stringSetPreferencesKey("lastNotifiedFestivalIds")
        val LAST_OPEN = longPreferencesKey("lastOpenAt")
    }

    /** There are no festival settings: wishes are always on (they only show while notifications are allowed). */
    val prefsFlow: Flow<FestivalPrefs> = flowOf(FestivalPrefs())

    fun prefs(): FestivalPrefs = FestivalPrefs()

    suspend fun notified(): Set<String> = store.data.first()[K.NOTIFIED] ?: emptySet()

    /** Adds [keys] to the sent list (written after the notification is posted). */
    suspend fun markNotified(keys: Collection<String>) {
        store.edit { it[K.NOTIFIED] = (it[K.NOTIFIED] ?: emptySet()) + keys }
    }

    suspend fun prune(today: LocalDate) {
        store.edit { p ->
            val old = p[K.NOTIFIED] ?: return@edit
            val kept = FestivalPlanner.prune(old, today)
            if (kept.size != old.size) p[K.NOTIFIED] = kept
        }
    }

    suspend fun lastOpenAt(): Long = store.data.first()[K.LAST_OPEN] ?: 0L
    suspend fun touchOpened(now: Long = System.currentTimeMillis()) { store.edit { it[K.LAST_OPEN] = now } }

}
