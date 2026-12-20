package dem.dev.timeflame.feature.main

import dem.dev.timeflame.feature.main.state.Go2Snapshot
import dem.dev.timeflame.feature.main.state.readRobotReport
import org.junit.Assert.*
import org.junit.Test

class Go2SnapshotTest {
    private val demo = """{"schema_version":1,"profile":"unitree-go2-edu","source":"demo","power":{"voltage_v":28.1,"current_a":1.2}}"""

    @Test
    fun demoAndDeviceReportsRemainDistinct() {
        assertTrue(requireNotNull(Go2Snapshot.parse(demo)).synthetic)
        val device = demo.replace("\"demo\"", "\"device\"").replace("\"power\":", "\"captured_at\":\"2026-12-20T08:30:00Z\",\"power\":")
        val snapshot = requireNotNull(Go2Snapshot.parse(device))
        assertFalse(snapshot.synthetic)
        assertEquals("2026-12-20T08:30:00Z", snapshot.capturedAt.toString())
    }

    @Test
    fun rejectsWrongProfilesUnsupportedSourcesAndOversizedInput() {
        assertNull(Go2Snapshot.parse(demo.replace("unitree-go2-edu", "unknown")))
        assertNull(Go2Snapshot.parse(demo.replace("\"demo\"", "\"live\"")))
        assertNull(Go2Snapshot.parse(demo.replace("28.1", "1e999")))
        assertNull(Go2Snapshot.parse("{}"))
        assertNull(readRobotReport(ByteArray(4097).inputStream()))
        assertEquals(demo, readRobotReport(demo.byteInputStream()))
    }
}
