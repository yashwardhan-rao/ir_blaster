package dev.irblaster.data

import android.content.Context
import dev.irblaster.ac.AcMode
import dev.irblaster.ac.AcState
import dev.irblaster.ac.FanSpeed
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** One physical AC: its name, the IR format it speaks, and what we last told it. */
data class AcProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val protocolId: String,
    val state: AcState = AcState(power = false),
)

/** Persists profiles in SharedPreferences as JSON. Small data; no database needed. */
class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("irblaster", Context.MODE_PRIVATE)

    fun load(): List<AcProfile> {
        val json = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun save(profiles: List<AcProfile>) {
        val arr = JSONArray().apply { profiles.forEach { put(toJson(it)) } }
        prefs.edit().putString(KEY_PROFILES, arr.toString()).apply()
    }

    var lastUsedId: String?
        get() = prefs.getString(KEY_LAST, null)
        set(v) { prefs.edit().putString(KEY_LAST, v).apply() }

    /** Format confirmed by the old test-fire screen, used as the default for new ACs. */
    val detectedProtocolId: String? get() = prefs.getString(KEY_FOUND, null)

    fun setDetectedProtocol(id: String) { prefs.edit().putString(KEY_FOUND, id).apply() }

    private fun toJson(p: AcProfile) = JSONObject().apply {
        put("id", p.id); put("name", p.name); put("protocol", p.protocolId)
        val s = p.state
        put("power", s.power); put("mode", s.mode.name); put("temp", s.tempC); put("fan", s.fan.name)
        put("swingV", s.swingV); put("swingH", s.swingH); put("powerful", s.powerful); put("econo", s.econo)
    }

    private fun fromJson(o: JSONObject) = AcProfile(
        id = o.getString("id"),
        name = o.getString("name"),
        protocolId = o.getString("protocol"),
        state = AcState(
            power = o.optBoolean("power", false),
            mode = enumOr(o.optString("mode"), AcMode.COOL),
            tempC = o.optInt("temp", 24),
            fan = enumOr(o.optString("fan"), FanSpeed.AUTO),
            swingV = o.optBoolean("swingV"),
            swingH = o.optBoolean("swingH"),
            powerful = o.optBoolean("powerful"),
            econo = o.optBoolean("econo"),
        ),
    )

    private inline fun <reified E : Enum<E>> enumOr(name: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val KEY_PROFILES = "profiles"
        const val KEY_LAST = "last_profile"
        const val KEY_FOUND = "found_protocol"
    }
}
