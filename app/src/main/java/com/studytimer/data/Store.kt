package com.studytimer.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.store by preferencesDataStore("study_timer")
object Keys {
    val theme = stringPreferencesKey("theme"); val setup = booleanPreferencesKey("setup"); val autoRotate = booleanPreferencesKey("auto_rotate")
    val timerDefault = intPreferencesKey("timer_default"); val studyDefault = intPreferencesKey("study_default")
    val sound = booleanPreferencesKey("sound"); val vibrate = booleanPreferencesKey("vibrate")
    val running = booleanPreferencesKey("running"); val end = longPreferencesKey("end"); val remaining = longPreferencesKey("remaining")
    val duration = longPreferencesKey("duration"); val study = booleanPreferencesKey("study"); val label = stringPreferencesKey("label")
    val boot = longPreferencesKey("boot"); val history = stringPreferencesKey("history")
    val swRunning = booleanPreferencesKey("sw_running"); val swBase = longPreferencesKey("sw_base"); val swAccum = longPreferencesKey("sw_accum"); val swBoot = longPreferencesKey("sw_boot"); val laps = stringPreferencesKey("laps")
}
class Store(private val context: Context) {
    val data = context.store.data
    suspend fun get() = data.first()
    suspend fun edit(block: (MutablePreferences) -> Unit) { context.store.edit { block(it) } }
    suspend fun reset() { context.store.edit { it.clear() } }
    companion object {
        fun bootId() = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        fun sameBoot(saved: Long) = kotlin.math.abs(saved - bootId()) < 120_000L
        fun remaining(p: Preferences): Long = if (p[Keys.running] == true && sameBoot(p[Keys.boot] ?: 0)) ((p[Keys.end] ?: 0) - SystemClock.elapsedRealtime()).coerceAtLeast(0) else (p[Keys.remaining] ?: 0)
        fun elapsed(p: Preferences): Long = (p[Keys.swAccum] ?: 0) + if (p[Keys.swRunning] == true && sameBoot(p[Keys.swBoot] ?: 0)) (SystemClock.elapsedRealtime() - (p[Keys.swBase] ?: SystemClock.elapsedRealtime())).coerceAtLeast(0) else 0
        fun appendHistory(p: MutablePreferences, duration: Long, completed: Boolean) {
            if (duration <= 0) return
            val array = try { JSONArray(p[Keys.history] ?: "[]") } catch (_: Exception) { JSONArray() }
            array.put(JSONObject().put("id", java.util.UUID.randomUUID().toString()).put("date", System.currentTimeMillis()).put("duration", duration).put("label", p[Keys.label] ?: "").put("completed", completed))
            p[Keys.history] = array.toString()
        }
    }
}
