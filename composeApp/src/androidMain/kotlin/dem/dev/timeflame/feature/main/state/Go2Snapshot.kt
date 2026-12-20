package dem.dev.timeflame.feature.main.state

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal const val MAX_ROBOT_REPORT_BYTES = 4096

/** Read a bounded report; documents are treated as data only. */
internal fun readRobotReport(input: InputStream): String? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(1024)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) return null
        if (count > MAX_ROBOT_REPORT_BYTES - output.size()) return null
        output.write(buffer, 0, count)
    }
    return output.toByteArray().decodeToString().removePrefix("\uFEFF")
}

internal data class Go2Snapshot(
    val synthetic: Boolean,
    val volts: Double,
    val amps: Double,
    val capturedAt: Instant?
) {
    companion object {
        fun parse(json: String): Go2Snapshot? {
            if (json.length > MAX_ROBOT_REPORT_BYTES) return null
            return try {
                val payload = Json.parseToJsonElement(json).jsonObject
                if (payload["schema_version"]?.jsonPrimitive?.intOrNull != 1 ||
                    payload["profile"]?.jsonPrimitive?.content != "unitree-go2-edu") return null
                val demo = when (payload["source"]?.jsonPrimitive?.content) {
                    "demo" -> true
                    "device" -> false
                    else -> return null
                }
                val power = payload["power"]?.jsonObject ?: return null
                val volts = power["voltage_v"]?.jsonPrimitive?.doubleOrNull ?: return null
                val amps = power["current_a"]?.jsonPrimitive?.doubleOrNull ?: return null
                if (!volts.isFinite() || volts < 0.0 || !amps.isFinite()) return null
                val stamp = if (demo) null else payload["captured_at"]?.jsonPrimitive?.content?.let(Instant::parse)
                if (stamp != null && stamp.epochSecond !in 946684800L..7258118400L) return null
                Go2Snapshot(demo, volts, amps, stamp)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }
}
