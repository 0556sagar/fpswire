package com.sagar.fpswire.data.storage

import android.content.Context
import com.sagar.fpswire.overlay.OverlayStyle
import org.json.JSONArray
import org.json.JSONObject

data class GameProfile(
    val packageName: String,
    val label: String,
    val overlayPreset: String = OverlayStyle.PILL.name,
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
    private const val BACKUP_VERSION = 1
    private const val MAX_SESSIONS = 200

    fun normalizeOverlayPreset(preset: String?): String =
        OverlayStyle.values().firstOrNull { it.name == preset }?.name ?: OverlayStyle.PILL.name

    private fun JSONObject.finiteDouble(name: String): Double? {
        if (isNull(name)) return null
        return optDouble(name, Double.NaN).takeIf { it.isFinite() }
    }

    private fun parseSession(o: JSONObject): SessionRecord? = runCatching {
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@runCatching null
        val packageName = o.optString("packageName").takeIf { it.isNotBlank() } ?: return@runCatching null
        val startTime = o.optLong("startTimeMs", -1L).takeIf { it > 0L } ?: return@runCatching null
        val duration = o.optLong("durationMs", -1L).takeIf { it >= 0L } ?: return@runCatching null
        SessionRecord(
            id = id,
            packageName = packageName,
            startTimeMs = startTime,
            durationMs = duration,
            avgFps = o.finiteDouble("avgFps"),
            avgDisplayFps = o.finiteDouble("avgDisplayFps"),
            onePercentLow = o.finiteDouble("onePercentLow"),
            stutters = o.optInt("stutters", 0).coerceAtLeast(0),
            throttleCount = o.optInt("throttleCount", 0).coerceAtLeast(0),
            drainPctPerHour = o.finiteDouble("drainPctPerHour"),
            avgWatts = o.finiteDouble("avgWatts"),
            zeroPointOnePercentLow = o.finiteDouble("zeroPointOnePercentLow"),
            maxTemperatureC = o.finiteDouble("maxTemperatureC")
        )
    }.getOrNull()

    private fun sessionJson(s: SessionRecord) = JSONObject().apply {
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
    }

    private fun profileJson(p: GameProfile) = JSONObject().apply {
        put("packageName", p.packageName)
        put("label", p.label)
        put("overlayPreset", normalizeOverlayPreset(p.overlayPreset))
        put("autoRecord", p.autoRecord)
    }

    private fun parseProfile(o: JSONObject): GameProfile? {
        val packageName = o.optString("packageName").takeIf { it.isNotBlank() } ?: return null
        return GameProfile(
            packageName = packageName,
            label = o.optString("label", packageName),
            overlayPreset = normalizeOverlayPreset(o.optString("overlayPreset", OverlayStyle.PILL.name)),
            autoRecord = o.optBoolean("autoRecord", true)
        )
    }

    private fun writeSessions(context: Context, sessions: List<SessionRecord>) {
        val array = JSONArray()
        sessions.take(MAX_SESSIONS).forEach { array.put(sessionJson(it)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SESSIONS, array.toString()).apply()
    }

    private fun writeProfiles(context: Context, profiles: List<GameProfile>) {
        val array = JSONArray()
        profiles.distinctBy { it.packageName }.forEach { array.put(profileJson(it)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PROFILES, array.toString()).apply()
    }

    fun saveSession(context: Context, session: SessionRecord) {
        if (session.id.isBlank() || session.packageName.isBlank()) return
        val sessions = loadSessions(context).filterNot { it.id == session.id }
        writeSessions(context, listOf(session) + sessions)
    }

    fun deleteSession(context: Context, id: String) {
        if (id.isBlank()) return
        writeSessions(context, loadSessions(context).filterNot { it.id == id })
    }

    private fun csvCell(value: Any?): String =
        "\"" + value?.toString().orEmpty().replace("\"", "\"\"") + "\""

    fun toCsv(sessions: List<SessionRecord>): String {
        val header = listOf(
            "package", "start_ms", "duration_ms", "avg_render_ready_fps", "avg_display_fps",
            "one_percent_low", "zero_point_one_percent_low", "max_temperature_c",
            "stutters", "throttles", "drain_pct_per_hour", "avg_watts"
        )
        val rows = sessions.joinToString("\n") { s ->
            listOf(
                s.packageName, s.startTimeMs, s.durationMs, s.avgFps, s.avgDisplayFps,
                s.onePercentLow, s.zeroPointOnePercentLow, s.maxTemperatureC,
                s.stutters, s.throttleCount, s.drainPctPerHour, s.avgWatts
            ).joinToString(",") { csvCell(it) }
        }
        return header.joinToString(",") + "\n" + rows
    }

    fun loadSessions(context: Context): List<SessionRecord> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SESSIONS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val record = parseSession(array.optJSONObject(index) ?: continue)
                if (record != null) add(record)
            }
        }.take(MAX_SESSIONS)
    }

    fun loadProfiles(context: Context): List<GameProfile> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val profile = parseProfile(array.optJSONObject(index) ?: continue)
                if (profile != null) add(profile)
            }
        }.distinctBy { it.packageName }
    }

    fun saveProfiles(context: Context, profiles: List<GameProfile>) {
        writeProfiles(context, profiles.filter { it.packageName.isNotBlank() })
    }

    fun exportBackupJson(context: Context): String = JSONObject().apply {
        put("version", BACKUP_VERSION)
        val sessions = JSONArray()
        loadSessions(context).forEach { sessions.put(sessionJson(it)) }
        val profiles = JSONArray()
        loadProfiles(context).forEach { profiles.put(profileJson(it)) }
        put("sessions", sessions)
        put("profiles", profiles)
    }.toString(2)

    fun importBackupJson(context: Context, json: String): Boolean = runCatching {
        require(json.length <= 2_000_000) { "Backup file is too large" }
        val obj = JSONObject(json)
        require(obj.optInt("version", -1) == BACKUP_VERSION) { "Unsupported backup version" }
        val sessionsArray = obj.optJSONArray("sessions") ?: error("Missing sessions array")
        val profilesArray = obj.optJSONArray("profiles") ?: error("Missing profiles array")
        val sessions = buildList {
            for (index in 0 until sessionsArray.length()) {
                val record = parseSession(sessionsArray.optJSONObject(index) ?: continue) ?: continue
                add(record)
            }
        }
        val profiles = buildList {
            for (index in 0 until profilesArray.length()) {
                val profile = parseProfile(profilesArray.optJSONObject(index) ?: continue) ?: continue
                add(profile)
            }
        }
        require(sessionsArray.length() == 0 || sessions.isNotEmpty()) { "No valid sessions found in backup" }
        require(profilesArray.length() == 0 || profiles.isNotEmpty()) { "No valid game profiles found in backup" }
        writeSessions(context, sessions)
        writeProfiles(context, profiles)
        true
    }.getOrDefault(false)
}
