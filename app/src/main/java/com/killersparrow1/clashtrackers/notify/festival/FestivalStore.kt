package com.killersparrow1.clashtrackers.notify.festival

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
    companion object { const val KEEP_RULES = 8 }

    private val store = context.applicationContext.festivalStore

    private object K {
        val NOTIFIED = stringSetPreferencesKey("lastNotifiedFestivalIds")
        val LAST_OPEN = longPreferencesKey("lastOpenAt")
        val RECENT_RULES = stringPreferencesKey("recentWishRules")
        val LAST_STYLE = stringPreferencesKey("lastWishStyle")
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

    /** The wish rules used most recently (newest first, at most [KEEP_RULES]), so the same line is not repeated. */
    suspend fun recentRules(): List<String> = (store.data.first()[K.RECENT_RULES] ?: "").split(',').filter { it.isNotEmpty() }

    suspend fun lastStyle(): com.killersparrow1.clashtrackers.core.festival.WishStyle? =
        com.killersparrow1.clashtrackers.core.festival.WishStyle.of(store.data.first()[K.LAST_STYLE])

    suspend fun recordWish(ruleId: String, style: com.killersparrow1.clashtrackers.core.festival.WishStyle) {
        store.edit { p ->
            val old = (p[K.RECENT_RULES] ?: "").split(',').filter { it.isNotEmpty() && it != ruleId }
            p[K.RECENT_RULES] = (listOf(ruleId) + old).take(KEEP_RULES).joinToString(",")
            p[K.LAST_STYLE] = style.key
        }
    }

    suspend fun lastOpenAt(): Long = store.data.first()[K.LAST_OPEN] ?: 0L
    suspend fun touchOpened(now: Long = System.currentTimeMillis()) { store.edit { it[K.LAST_OPEN] = now } }

}
