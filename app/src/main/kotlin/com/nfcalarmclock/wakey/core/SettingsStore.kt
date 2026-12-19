package com.nfcalarmclock.wakey.core

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** How many wake times can be starred at once. */
const val MAX_FAVORITES = 8

data class WakeySettings(
    val cycleMinutes: Int,
    val latencyMinutes: Int,
    /** Preferred sleep length; shown starred among the results. */
    val sleepMinutes: Int,
    /** Starred wake times, oldest first. Only a wake-at search can be saved. */
    val favorites: List<LocalTime>,
) {
    companion object {
        val DEFAULT = WakeySettings(
            cycleMinutes = SleepMath.DEFAULT_CYCLE_MINUTES,
            latencyMinutes = SleepMath.DEFAULT_LATENCY_MINUTES,
            sleepMinutes = SleepMath.DEFAULT_SLEEP_MINUTES,
            favorites = emptyList(),
        )
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wakey",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val CYCLE = intPreferencesKey("cycle_minutes")
        val LATENCY = intPreferencesKey("latency_minutes")
        val SLEEP = intPreferencesKey("sleep_minutes")
        val FAVORITES = stringPreferencesKey("favorites")
    }

    val settings: Flow<WakeySettings> = context.dataStore.data.map { prefs ->
        WakeySettings(
            cycleMinutes = (prefs[Keys.CYCLE] ?: SleepMath.DEFAULT_CYCLE_MINUTES)
                .coerceIn(SleepMath.MIN_CYCLE_MINUTES, SleepMath.MAX_CYCLE_MINUTES),
            latencyMinutes = (prefs[Keys.LATENCY] ?: SleepMath.DEFAULT_LATENCY_MINUTES)
                .coerceIn(SleepMath.MIN_LATENCY_MINUTES, SleepMath.MAX_LATENCY_MINUTES),
            sleepMinutes = (prefs[Keys.SLEEP] ?: SleepMath.DEFAULT_SLEEP_MINUTES)
                .coerceIn(SleepMath.MIN_SLEEP_MINUTES, SleepMath.MAX_SLEEP_MINUTES),
            favorites = prefs[Keys.FAVORITES]
                ?.split("|")
                ?.mapNotNull { raw -> raw.toIntOrNull()?.takeIf { it in 0 until 86_400 } }
                ?.map { LocalTime.ofSecondOfDay(it.toLong()) }
                ?.distinct()
                ?.take(MAX_FAVORITES)
                .orEmpty(),
        )
    }
        .catch { cause ->
            if (cause is CorruptionException || cause is java.io.IOException) {
                emit(WakeySettings.DEFAULT)
            } else {
                throw cause
            }
        }

    suspend fun setCycleMinutes(value: Int) {
        val clamped = value.coerceIn(SleepMath.MIN_CYCLE_MINUTES, SleepMath.MAX_CYCLE_MINUTES)
        context.dataStore.edit { it[Keys.CYCLE] = clamped }
    }

    suspend fun setLatencyMinutes(value: Int) {
        val clamped = value.coerceIn(SleepMath.MIN_LATENCY_MINUTES, SleepMath.MAX_LATENCY_MINUTES)
        context.dataStore.edit { it[Keys.LATENCY] = clamped }
    }

    suspend fun setSleepMinutes(value: Int) {
        val clamped = value.coerceIn(SleepMath.MIN_SLEEP_MINUTES, SleepMath.MAX_SLEEP_MINUTES)
        context.dataStore.edit { it[Keys.SLEEP] = clamped }
    }

    /** Adds the wake time if it is not saved, removes it if it is. Oldest drops at the cap. */
    suspend fun toggleFavorite(wakeTime: LocalTime) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES]
                ?.split("|")
                ?.mapNotNull { it.toIntOrNull() }
                ?.map { LocalTime.ofSecondOfDay(it.toLong()) }
                .orEmpty()
            val next = if (wakeTime in current) {
                current - wakeTime
            } else {
                (current + wakeTime).takeLast(MAX_FAVORITES)
            }
            if (next.isEmpty()) {
                prefs.remove(Keys.FAVORITES)
            } else {
                prefs[Keys.FAVORITES] = next.joinToString("|") { it.toSecondOfDay().toString() }
            }
        }
    }
}
