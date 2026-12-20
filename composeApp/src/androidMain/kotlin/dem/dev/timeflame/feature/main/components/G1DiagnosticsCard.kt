package dem.dev.timeflame.feature.main.components

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dem.dev.timeflame.R
import dem.dev.timeflame.feature.main.state.G1Diagnostics
import dem.dev.timeflame.feature.main.state.readRobotReport
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun G1DiagnosticsCard(canOpenTaskDraft: Boolean, onOpenTaskDraft: (String) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val stateLabel = stringResource(if (expanded) R.string.robots_expanded else R.string.robots_collapsed)
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .semantics { stateDescription = stateLabel }
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.robots_g1_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.robots_g1_subtitle), style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null,
                modifier = Modifier.rotate(if (expanded) 180f else 0f))
        }
        if (expanded) G1ReportDetails(canOpenTaskDraft, onOpenTaskDraft)
    }
}

@Composable
private fun G1ReportDetails(canOpenTaskDraft: Boolean, onOpenTaskDraft: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var demo by remember { mutableStateOf<G1Diagnostics?>(null) }
    var demoLoaded by remember { mutableStateOf(false) }
    var importedJson by rememberSaveable { mutableStateOf<String?>(null) }
    val imported = remember(importedJson) { importedJson?.let { G1Diagnostics.parse(it) } }
    var importing by remember { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            importing = true
            failed = false
            scope.launch {
                val json = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { readRobotReport(it) }
                    } catch (_: IOException) {
                        null
                    } catch (_: SecurityException) {
                        null
                    }
                }
                if (json != null && G1Diagnostics.parse(json) != null) importedJson = json
                else failed = true
                importing = false
            }
        }
    }
    LaunchedEffect(context) {
        demo = withContext(Dispatchers.IO) {
            try {
                context.assets.open("robot_programs/unitree_g1_edu_demo.json")
                    .use { readRobotReport(it) }?.let { G1Diagnostics.parse(it) }?.takeIf { it.synthetic }
            } catch (_: IOException) {
                null
            }
        }
        demoLoaded = true
    }
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.robots_g1_info), style = MaterialTheme.typography.bodySmall)
        val report = imported ?: demo
        if (report != null) {
            Text(stringResource(if (report.synthetic) R.string.robots_flight_demo else R.string.robots_flight_file),
                style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RobotMetric(stringResource(R.string.robots_metric_battery),
                    stringResource(R.string.robots_metric_battery_value, report.batteryPercent), Modifier.weight(1f))
                RobotMetric(stringResource(R.string.robots_metric_joint_temp),
                    stringResource(R.string.robots_metric_temp_value, report.maxJointTemperatureC), Modifier.weight(1f))
            }
            if (report.warningCount == 0) {
                Text(stringResource(R.string.robots_flight_warnings, 0), style = MaterialTheme.typography.bodySmall)
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.robots_flight_warnings, report.warningCount),
                            style = MaterialTheme.typography.labelLarge)
                        if (report.jointOvertemperatureReported) {
                            Text(stringResource(R.string.robots_g1_warning), style = MaterialTheme.typography.bodyMedium)
                            val draft = stringResource(
                                if (report.synthetic) R.string.robots_g1_demo_task else R.string.robots_g1_review_task
                            )
                            OutlinedButton(enabled = canOpenTaskDraft && !importing,
                                onClick = { onOpenTaskDraft(draft) }) {
                                Text(stringResource(R.string.robots_g1_task_button))
                            }
                        }
                    }
                }
            }
        } else if (demoLoaded) {
            Text(stringResource(R.string.robots_read_failed), style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(enabled = !importing, onClick = {
            try {
                importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            } catch (_: ActivityNotFoundException) {
                failed = true
            }
        }) { Text(stringResource(R.string.robots_go2_import)) }
        if (imported != null) TextButton(onClick = { importedJson = null; failed = false }) {
            Text(stringResource(R.string.robots_go2_restore_demo))
        }
        if (failed) Text(stringResource(R.string.robots_g1_import_error),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}
