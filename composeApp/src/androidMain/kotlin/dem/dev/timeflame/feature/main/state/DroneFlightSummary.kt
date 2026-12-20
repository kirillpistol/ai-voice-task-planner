package dem.dev.timeflame.feature.main.state

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

internal data class DroneFlightSummary(
    val synthetic: Boolean,
    val durationSeconds: Int,
    val batteryStart: Int,
    val batteryEnd: Int,
    val warningCount: Int
) {
    companion object {
        fun parse(json: String): DroneFlightSummary? {
            if (json.length > MAX_ROBOT_REPORT_BYTES) return null
            val obj = try { Json.parseToJsonElement(json) as? JsonObject }
                catch (_: SerializationException) { null } ?: return null
            fun number(key: String, allowed: IntRange): Int? =
                (obj[key] as? JsonPrimitive)?.takeUnless { it.isString }
                    ?.intOrNull?.takeIf { it in allowed }
            fun label(key: String): String? =
                (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (number("schema_version", 1..1) == null ||
                label("profile") != "genesis-drone-flight-summary") return null
            val demo = when (label("source")) {
                "demo" -> true
                "file" -> false
                else -> return null
            }
            return DroneFlightSummary(
                demo,
                number("duration_seconds", 1..86400) ?: return null,
                number("battery_start_pct", 0..100) ?: return null,
                number("battery_end_pct", 0..100) ?: return null,
                number("warning_count", 0..1000000) ?: return null
            )
        }
    }
}
