package dem.dev.timeflame.feature.main

import dem.dev.timeflame.feature.main.state.DroneFlightSummary
import org.junit.Assert.*
import org.junit.Test

class DroneFlightSummaryTest {
    private val demo = """{"schema_version":1,"profile":"genesis-drone-flight-summary","source":"demo","duration_seconds":742,"battery_start_pct":96,"battery_end_pct":24,"warning_count":1}"""

    @Test fun demoAndImportedReportsAreDistinct() {
        assertEquals(DroneFlightSummary(true, 742, 96, 24, 1), DroneFlightSummary.parse(demo))
        assertEquals(DroneFlightSummary(false, 742, 96, 24, 1),
            DroneFlightSummary.parse(demo.replace("\"demo\"", "\"file\"")))
    }

    @Test fun malformedOrOutOfRangeReportsAreRejected() {
        for (invalid in listOf(
            "[]", "{", " ".repeat(4097), demo.replace("742", "0"),
            demo.replace("742", "\"742\""), demo.replace("742", "86401"),
            demo.replace("96", "101"), demo.replace("24", "-1"),
            demo.replace("\"warning_count\":1", "\"warning_count\":[]"),
            demo.replace("\"warning_count\":1", "\"warning_count\":-1"),
            demo.replace("\"source\":\"demo\"", "\"source\":\"live\""),
            demo.replace("genesis-drone-flight-summary", "unitree-go2-edu")
        )) assertNull(invalid.take(150), DroneFlightSummary.parse(invalid))
    }
}
