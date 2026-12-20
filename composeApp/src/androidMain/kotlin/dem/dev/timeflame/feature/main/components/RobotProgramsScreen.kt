package dem.dev.timeflame.feature.main.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dem.dev.timeflame.R
import java.io.IOException
import dem.dev.timeflame.feature.main.state.Go2Snapshot
import dem.dev.timeflame.feature.main.state.DroneFlightSummary
import dem.dev.timeflame.feature.main.state.readRobotReport
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class DemoProgram(
    val file: String,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    @StringRes val compatibility: Int = R.string.robots_demo_tag
) {
    LIGHTS("companion_led_demo.py", R.string.robots_lights_title, R.string.robots_lights_summary),
    STATUS("companion_status_demo.py", R.string.robots_status_title, R.string.robots_status_summary),
    GO2("unitree_go2_telemetry.py", R.string.robots_go2_program_title, R.string.robots_go2_summary, R.string.robots_go2_tag);

    val asset: String get() = "robot_programs/$file"
}

private enum class RobotGroup(
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    val programs: List<DemoProgram>
) {
    GO2(R.string.robots_go2_title, R.string.robots_group_go2, listOf(DemoProgram.GO2)),
    SIMULATOR(R.string.robots_group_sim_title, R.string.robots_group_sim_subtitle,
        listOf(DemoProgram.LIGHTS, DemoProgram.STATUS))
}

private enum class RobotCategory(
    @StringRes val title: Int,
    @StringRes val emptyMessage: Int? = null,
    val groups: List<RobotGroup> = emptyList()
) {
    DOGS(R.string.robots_category_dogs, groups = RobotGroup.entries),
    DRONES(R.string.robots_category_drones),
    HUMANOIDS(R.string.robots_category_humanoids)
}

@Composable
internal fun RobotProgramsScreen(
    modifier: Modifier = Modifier,
    canOpenTaskDraft: Boolean,
    onOpenTaskDraft: (String) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var expandedCategory by rememberSaveable { mutableStateOf<String?>(RobotCategory.DOGS.name) }
    var expandedGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFile by rememberSaveable { mutableStateOf<String?>(null) }
    var exportInProgress by remember { mutableStateOf(false) }
    var exportMessage by rememberSaveable { mutableStateOf<Int?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-python")) { uri: Uri? ->
        val program = DemoProgram.entries.firstOrNull { it.file == pendingFile }
        pendingFile = null
        if (program != null && uri != null) {
            exportInProgress = true
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    try {
                        context.assets.open(program.asset).use { source ->
                            context.contentResolver.openOutputStream(uri, "wt")?.use { target ->
                                source.copyTo(target)
                            } != null
                        }
                    } catch (_: IOException) {
                        false
                    } catch (_: SecurityException) {
                        false
                    }
                }
                exportMessage = if (saved) R.string.robots_saved else R.string.robots_save_failed
                exportInProgress = false
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 56.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(stringResource(R.string.tab_robots), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.robots_intro), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        for (category in RobotCategory.entries) {
            item(key = "category-" + category.name) {
                val expanded = expandedCategory == category.name
                val label = stringResource(if (expanded) R.string.robots_expanded else R.string.robots_collapsed)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .semantics { stateDescription = label }
                        .clickable(role = Role.Button) {
                            expandedCategory = if (expanded) null else category.name
                            expandedGroup = null
                        }
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(category.title), style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f))
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null,
                        modifier = Modifier.rotate(if (expanded) 180f else 0f))
                }
            }
            if (expandedCategory == category.name) {
                if (category == RobotCategory.DRONES) {
                    item(key = "drone-flight-summary") { DroneReportCard() }
                } else if (category == RobotCategory.HUMANOIDS) {
                    item(key = "g1-diagnostics") { G1DiagnosticsCard(canOpenTaskDraft, onOpenTaskDraft) }
                } else if (category.groups.isEmpty()) {
                    item(key = "empty-" + category.name) {
                        Text(
                            text = stringResource(requireNotNull(category.emptyMessage)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                }
                items(category.groups, key = { "group-" + it.name }) { group ->
                    val expanded = expandedGroup == group.name
                    val stateLabel = stringResource(if (expanded) R.string.robots_expanded else R.string.robots_collapsed)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .semantics { stateDescription = stateLabel }
                                .clickable(role = Role.Button) { expandedGroup = if (expanded) null else group.name }
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(stringResource(group.title), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(group.subtitle), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null,
                                modifier = Modifier.rotate(if (expanded) 180f else 0f))
                        }
                        if (expanded) {
                            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (group == RobotGroup.GO2) {
                                    Text(stringResource(R.string.robots_go2_info), style = MaterialTheme.typography.bodyMedium)
                                    Go2DemoStatus()
                                }
                                HorizontalDivider()
                                Text(stringResource(R.string.robots_programs_title), style = MaterialTheme.typography.titleSmall)
                                for (program in group.programs) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(stringResource(program.title), style = MaterialTheme.typography.titleSmall)
                                        Text(stringResource(program.summary), style = MaterialTheme.typography.bodySmall)
                                        Text(stringResource(program.compatibility), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { preview = program.file }) {
                                                Text(stringResource(R.string.robots_preview))
                                            }
                                            OutlinedButton(
                                                enabled = pendingFile == null && !exportInProgress,
                                                onClick = {
                                                    exportMessage = null
                                                    pendingFile = program.file
                                                    try {
                                                        export.launch(program.file)
                                                    } catch (_: android.content.ActivityNotFoundException) {
                                                        pendingFile = null
                                                        exportMessage = R.string.robots_save_failed
                                                    }
                                                }
                                            ) { Text(stringResource(R.string.robots_save)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        exportMessage?.let { message ->
            item { Text(stringResource(message), style = MaterialTheme.typography.bodyMedium) }
        }
    }
    DemoProgram.entries.firstOrNull { it.file == preview }?.let { program ->
        var code by remember(program) { mutableStateOf<String?>(null) }
        LaunchedEffect(program) {
            code = withContext(Dispatchers.IO) {
                try { context.assets.open(program.asset).bufferedReader().use { it.readText() } }
                catch (_: IOException) { "" }
            }
        }
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(stringResource(program.title)) },
            text = {
                Text(
                    code?.takeIf { it.isNotBlank() } ?: stringResource(
                        if (code == null) R.string.robots_loading else R.string.robots_read_failed
                    ),
                    modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                    fontFamily = FontFamily.Monospace
                )
            },
            confirmButton = { TextButton(onClick = { preview = null }) { Text(stringResource(R.string.robots_close)) } }
        )
    }
}

@Composable
private fun Go2DemoStatus() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var demo by remember { mutableStateOf<Go2Snapshot?>(null) }
    var demoRead by remember { mutableStateOf(false) }
    var importedJson by rememberSaveable { mutableStateOf<String?>(null) }
    val imported = remember(importedJson) { importedJson?.let { Go2Snapshot.parse(it) } }
    var importError by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            importing = true
            importError = false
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
                if (json != null && Go2Snapshot.parse(json) != null) importedJson = json
                else importError = true
                importing = false
            }
        }
    }
    LaunchedEffect(context) {
        demo = withContext(Dispatchers.IO) {
            try {
                context.assets.open("robot_programs/unitree_go2_demo.json")
                    .use { readRobotReport(it) }?.let { Go2Snapshot.parse(it) }?.takeIf { it.synthetic }
            } catch (_: IOException) {
                null
            }
        }
        demoRead = true
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.robots_go2_not_connected), style = MaterialTheme.typography.labelLarge)
        val snapshot = imported ?: demo
        if (snapshot != null) {
            val label = when {
                imported == null -> R.string.robots_go2_demo_power
                snapshot.synthetic -> R.string.robots_go2_imported_demo
                else -> R.string.robots_go2_imported_power
            }
            Text(stringResource(label, snapshot.volts, snapshot.amps),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (imported != null && !snapshot.synthetic) {
                val captured = snapshot.capturedAt?.let {
                    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()).format(it)
                }
                Text(
                    if (captured != null) stringResource(R.string.robots_go2_import_time, captured)
                    else stringResource(R.string.robots_go2_import_no_time),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            Text(stringResource(if (demoRead) R.string.robots_read_failed else R.string.robots_loading),
                style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = !importing,
                onClick = {
                    try {
                        importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    } catch (_: android.content.ActivityNotFoundException) {
                        importError = true
                    }
                }
            ) { Text(stringResource(R.string.robots_go2_import)) }
            if (imported != null) TextButton(onClick = { importedJson = null; importError = false }) {
                Text(stringResource(R.string.robots_go2_restore_demo))
            }
        }
        if (importError) Text(stringResource(R.string.robots_go2_import_error),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun DroneReportCard() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var demo by remember { mutableStateOf<DroneFlightSummary?>(null) }
    var demoLoaded by remember { mutableStateOf(false) }
    var importedJson by rememberSaveable { mutableStateOf<String?>(null) }
    val imported = remember(importedJson) { importedJson?.let { DroneFlightSummary.parse(it) } }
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
                if (json != null && DroneFlightSummary.parse(json) != null) importedJson = json
                else failed = true
                importing = false
            }
        }
    }
    LaunchedEffect(context) {
        demo = withContext(Dispatchers.IO) {
            try {
                context.assets.open("robot_programs/drone_flight_demo.json")
                    .use { readRobotReport(it) }?.let { DroneFlightSummary.parse(it) }?.takeIf { it.synthetic }
            } catch (_: IOException) {
                null
            }
        }
        demoLoaded = true
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.robots_flight_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.robots_flight_info), style = MaterialTheme.typography.bodySmall)
            val summary = imported ?: demo
            if (summary != null) {
                Text(stringResource(if (summary.synthetic) R.string.robots_flight_demo else R.string.robots_flight_file),
                    style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.robots_flight_duration, summary.durationSeconds / 60, summary.durationSeconds % 60))
                Text(stringResource(R.string.robots_flight_battery, summary.batteryStart, summary.batteryEnd))
                Text(stringResource(R.string.robots_flight_warnings, summary.warningCount))
                if (summary.warningCount > 0) Text(stringResource(R.string.robots_flight_review),
                    style = MaterialTheme.typography.bodySmall)
            } else if (demoLoaded) {
                Text(stringResource(R.string.robots_read_failed), style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(enabled = !importing, onClick = {
                try {
                    importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                } catch (_: android.content.ActivityNotFoundException) {
                    failed = true
                }
            }) { Text(stringResource(R.string.robots_go2_import)) }
            if (imported != null) TextButton(onClick = { importedJson = null; failed = false }) {
                Text(stringResource(R.string.robots_go2_restore_demo))
            }
            if (failed) Text(stringResource(R.string.robots_flight_error),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
