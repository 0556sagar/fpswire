package com.sagar.fpswire.data.storage

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class GameProfile(
    val packageName: String,
    val label: String,
    val overlayPreset: String = "PILL",
    val autoRecord: Boolean = true
)

data class SessionRecord(
    val id: String,
    val packageName: String,
    val startTimeMs: Long,
    val durationMs: Long,
    val avgFps: Double?,
    val onePercentLow: Double?,
    val stutters: Int,
    val throttleCount: Int,
    val drainPctPerHour: Double?,
    val avgWatts: Double?,
    val avgDisplayFps: Double? = null,
    val zeroPointOnePercentLow: Double? = null,
    val maxTemperatureC: Double? = null
)

object SessionStore {
    private const val PREFS = "fpswire_store"
    private const val KEY_SESSIONS = "sessions_json"
    private const val KEY_PROFILES = "profiles_json"

    fun saveSession(context: Context, session: SessionRecord) {
        val list = loadSessions(context).toMutableList()
        list.add(0, session)
        val arr = JSONArray()
        list.take(200).forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("packageName", s.packageName)
                put("startTimeMs", s.startTimeMs)
                put("durationMs", s.durationMs)
                put("avgFps", s.avgFps ?: JSONObject.NULL)
                put("avgDisplayFps", s.avgDisplayFps ?: JSONObject.NULL)
                put("onePercentLow", s.onePercentLow ?: JSONObject.NULL)
                put("stutters", s.stutters)
                put("throttleCount", s.throttleCount)
                put("drainPctPerHour", s.drainPctPerHour ?: JSONObject.NULL)
                put("avgWatts", s.avgWatts ?: JSONObject.NULL)
                put("zeroPointOnePercentLow", s.zeroPointOnePercentLow ?: JSONObject.NULL)
                put("maxTemperatureC", s.maxTemperatureC ?: JSONObject.NULL)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SESSIONS, arr.toString()).apply()
    }

    fun deleteSession(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = JSONArray(prefs.getString(KEY_SESSIONS, "[]"))
        val kept = JSONArray()
        for (i in 0 until old.length()) {
            val o = old.getJSONObject(i)
            if (o.getString("id") != id) kept.put(o)
        }
        prefs.edit().putString(KEY_SESSIONS, kept.toString()).apply()
    }

    fun toCsv(sessions: List<SessionRecord>): String =
        "package,start_ms,duration_ms,avg_render_ready_fps,avg_display_fps,one_percent_low,zero_point_one_percent_low,max_temperature_c,stutters,throttles,drain_pct_per_hour,avg_watts\n" +
            sessions.joinToString("\n") { s ->
                listOf(
                    s.packageName, s.startTimeMs, s.durationMs, s.avgFps, s.avgDisplayFps, s.onePercentLow,
                    s.zeroPointOnePercentLow, s.maxTemperatureC, s.stutters, s.throttleCount, s.drainPctPerHour, s.avgWatts
                ).joinToString(",") { it?.toString().orEmpty() }
            }

    fun loadSessions(context: Context): List<SessionRecord> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SESSIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SessionRecord(
                    id = o.getString("id"),
                    packageName = o.getString("packageName"),
                    startTimeMs = o.getLong("startTimeMs"),
                    durationMs = o.getLong("durationMs"),
                    avgFps = if (o.isNull("avgFps")) null else o.getDouble("avgFps"),
                    avgDisplayFps = if (o.isNull("avgDisplayFps")) null else o.getDouble("avgDisplayFps"),
                    onePercentLow = if (o.isNull("onePercentLow")) null else o.getDouble("onePercentLow"),
                    stutters = o.optInt("stutters", 0),
                    throttleCount = o.optInt("throttleCount", 0),
                    drainPctPerHour = if (o.isNull("drainPctPerHour")) null else o.getDouble("drainPctPerHour"),
                    avgWatts = if (o.isNull("avgWatts")) null else o.getDouble("avgWatts"),
                    zeroPointOnePercentLow = if (o.isNull("zeroPointOnePercentLow")) null else o.getDouble("zeroPointOnePercentLow"),
                    maxTemperatureC = if (o.isNull("maxTemperatureC")) null else o.getDouble("maxTemperatureC")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun loadProfiles(context: Context): List<GameProfile> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                GameProfile(
                    o.getString("packageName"), o.optString("label"),
                    o.optString("overlayPreset", "PILL").let { preset -> if (preset in setOf("PILL", "SLIM", "STACK", "GLASS", "HUD")) preset else "PILL" }, o.optBoolean("autoRecord", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveProfiles(context: Context, profiles: List<GameProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(JSONObject().put("packageName", p.packageName).put("label", p.label)
                .put("overlayPreset", p.overlayPreset).put("autoRecord", p.autoRecord))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PROFILES, arr.toString()).apply()
    }

    fun exportBackupJson(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return JSONObject().apply {
            put("version", 1)
            put("sessions", JSONArray(prefs.getString(KEY_SESSIONS, "[]")))
            put("profiles", JSONArray(prefs.getString(KEY_PROFILES, "[]")))
        }.toString(2)
    }

    fun importBackupJson(context: Context, json: String): Boolean = runCatching {
        val obj = JSONObject(json)
        val sessions = obj.optJSONArray("sessions")?.toString() ?: "[]"
        val profiles = obj.optJSONArray("profiles")?.toString() ?: "[]"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SESSIONS, sessions)
            .putString(KEY_PROFILES, profiles)
            .apply()
        true
    }.getOrDefault(false)
}
