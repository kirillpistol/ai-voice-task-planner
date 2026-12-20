package dem.dev.timeflame.feature.main.state

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

internal data class G1Diagnostics(
    val synthetic: Boolean,
    val batteryPercent: Int,
    val maxJointTemperatureC: Double,
    val warningCount: Int,
    val jointOvertemperatureReported: Boolean
) {
    companion object {
        fun parse(json: String): G1Diagnostics? {
            if (json.length > MAX_ROBOT_REPORT_BYTES) return null
            val obj = try { Json.parseToJsonElement(json) as? JsonObject }
                catch (_: SerializationException) { null } ?: return null
            fun number(key: String) = (obj[key] as? JsonPrimitive)?.takeUnless { it.isString }
            fun label(key: String) = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (number("schema_version")?.intOrNull != 1 || label("profile") != "unitree-g1-edu-diagnostics") return null
            val demo = when (label("source")) {
                "demo" -> true
                "file" -> false
                else -> return null
            }
            val battery = number("battery_pct")?.intOrNull?.takeIf { it in 0..100 } ?: return null
            // Plausible input bounds only, not hardware operating limits.
            val temperature = number("max_joint_temperature_c")?.doubleOrNull
                ?.takeIf { it.isFinite() && it in -100.0..300.0 } ?: return null
            val warnings = obj["warnings"] as? JsonArray ?: return null
            if (warnings.size > 32) return null
            val codes = warnings.map {
                (it as? JsonPrimitive)?.takeIf { item -> item.isString }?.content
                    ?.takeIf { code -> code.length in 1..48 && code.all { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' } }
                    ?: return null
            }.toSet()
            return G1Diagnostics(demo, battery, temperature, codes.size, "joint_overtemperature" in codes)
        }
    }
}
