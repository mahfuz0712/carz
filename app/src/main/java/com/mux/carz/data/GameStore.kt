package com.mux.carz.data

import android.content.Context

data class Record(val bestScore: Int, val bestTime: Float?)

data class Settings(val music: Boolean, val effects: Boolean, val autoThrottle: Boolean)

/** Settings and per-track records, kept in SharedPreferences. */
class GameStore(context: Context) {
    private val prefs = context.getSharedPreferences("carz", Context.MODE_PRIVATE)

    var settings: Settings
        get() = Settings(
            prefs.getBoolean("music", true),
            prefs.getBoolean("effects", true),
            prefs.getBoolean("autoThrottle", false)
        )
        set(value) {
            prefs.edit()
                .putBoolean("music", value.music)
                .putBoolean("effects", value.effects)
                .putBoolean("autoThrottle", value.autoThrottle)
                .apply()
        }

    var carId: String
        get() = prefs.getString("car", "vector") ?: "vector"
        set(value) = prefs.edit().putString("car", value).apply()

    var trackId: String
        get() = prefs.getString("track", "neon") ?: "neon"
        set(value) = prefs.edit().putString("track", value).apply()

    fun record(trackId: String): Record = Record(
        prefs.getInt("score_$trackId", 0),
        prefs.getFloat("time_$trackId", 0f).takeIf { it > 0f }
    )

    /** Saves any improvement and returns true for a new best score. */
    fun submit(trackId: String, score: Int, time: Float): Boolean {
        val old = record(trackId)
        val edit = prefs.edit()
        val newBest = score > old.bestScore
        if (newBest) edit.putInt("score_$trackId", score)
        if (old.bestTime == null || time < old.bestTime) edit.putFloat("time_$trackId", time)
        edit.apply()
        return newBest
    }

    fun clearRecords() {
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("score_") || it.startsWith("time_") }.forEach { edit.remove(it) }
        edit.apply()
    }
}
