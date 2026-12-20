package dem.dev.timeflame.feature.main

import dem.dev.timeflame.feature.main.state.G1Diagnostics
import org.junit.Assert.*
import org.junit.Test

class G1DiagnosticsTest {
    private val demo = """{"schema_version":1,"profile":"unitree-g1-edu-diagnostics","source":"demo","battery_pct":83,"max_joint_temperature_c":57.5,"warnings":["joint_overtemperature"]}"""

    @Test fun demoAndImportedDataStayDistinct() {
        assertEquals(G1Diagnostics(true, 83, 57.5, 1, true), G1Diagnostics.parse(demo))
        assertEquals(G1Diagnostics(false, 83, 57.5, 1, true),
            G1Diagnostics.parse(demo.replace("\"demo\"", "\"file\"")))
    }

    @Test fun suggestionNeedsAnExplicitReportedWarning() {
        assertEquals(G1Diagnostics(true, 83, 57.5, 0, false),
            G1Diagnostics.parse(demo.replace("\"joint_overtemperature\"", "")))
        assertEquals(G1Diagnostics(true, 83, 57.5, 1, false),
            G1Diagnostics.parse(demo.replace("joint_overtemperature", "other_warning")))
    }

    @Test fun invalidReportsAreRejected() {
        listOf("[]", "{", " ".repeat(4097), demo.replace("83", "101"), demo.replace("57.5", "1e90"),
            demo.replace("57.5", "\"57.5\""), demo.replace("\"demo\"", "\"live\""),
            demo.replace("unitree-g1-edu-diagnostics", "unitree-go2-edu"),
            demo.replace("\"joint_overtemperature\"", "123"),
            demo.replace("\"joint_overtemperature\"", "\"not a code\"")
        ).forEach { assertNull(it.take(150), G1Diagnostics.parse(it)) }
    }
}
