package com.killersparrow1.clashtrackers.notify.festival

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.killersparrow1.clashtrackers.core.festival.FestivalPlanner
import com.killersparrow1.clashtrackers.core.festival.FestivalPrefs
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.festivalStore: DataStore<Preferences> by preferencesDataStore(name = "festival")

/** Festival wishes settings and bookkeeping, and the one-shot confetti flag, in their own DataStore. */
class FestivalStore(context: Context) {
    private val store = context.applicationContext.festivalStore

    private object K {
        val MASTER = booleanPreferencesKey("wishes_master")
        val CULTURAL = booleanPreferencesKey("wishes_cultural")
        val FUN = booleanPreferencesKey("wishes_fun")
        val APP = booleanPreferencesKey("wishes_app")
        val DAY_BEFORE = booleanPreferencesKey("wishes_day_before")
        val SILENT = booleanPreferencesKey("wishes_silent")
        val NOTIFIED = stringSetPreferencesKey("lastNotifiedFestivalIds")
        val LAST_OPEN = longPreferencesKey("lastOpenAt")
        val CATALOG_VERSION = stringPreferencesKey("applied_catalog_version")
        val PENDING_CONFETTI = booleanPreferencesKey("pending_confetti")
    }

    val prefsFlow = store.data.map { it.toPrefs() }

    private fun Preferences.toPrefs() = FestivalPrefs(
        master = this[K.MASTER] ?: false,
        cultural = this[K.CULTURAL] ?: true,
        fun_ = this[K.FUN] ?: true,
        app = this[K.APP] ?: true,
        dayBefore = this[K.DAY_BEFORE] ?: false,
        silent = this[K.SILENT] ?: false,
    )

    suspend fun prefs(): FestivalPrefs = store.data.first().toPrefs()

    suspend fun update(transform: (FestivalPrefs) -> FestivalPrefs) {
        store.edit { p ->
            val n = transform(p.toPrefs())
            p[K.MASTER] = n.master; p[K.CULTURAL] = n.cultural; p[K.FUN] = n.fun_; p[K.APP] = n.app
            p[K.DAY_BEFORE] = n.dayBefore; p[K.SILENT] = n.silent
        }
    }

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

    suspend fun appliedCatalogVersion(): String? = store.data.first()[K.CATALOG_VERSION]
    suspend fun setAppliedCatalogVersion(v: String) { store.edit { it[K.CATALOG_VERSION] = v } }

    suspend fun setPendingConfetti(on: Boolean) { store.edit { if (on) it[K.PENDING_CONFETTI] = true else it.remove(K.PENDING_CONFETTI) } }

    /** Returns the flag and clears it in one step, so the confetti plays once. */
    suspend fun takePendingConfetti(): Boolean {
        var was = false
        store.edit { p -> was = p[K.PENDING_CONFETTI] == true; p.remove(K.PENDING_CONFETTI) }
        return was
    }
}
