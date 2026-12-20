package dem.dev.timeflame.feature.main.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dem.dev.timeflame.R
import java.io.IOException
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
    GO2("unitree_go2_telemetry.py", R.string.robots_go2_title, R.string.robots_go2_summary, R.string.robots_go2_tag);

    val asset: String get() = "robot_programs/$file"
}

@Composable
internal fun RobotProgramsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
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
        items(DemoProgram.entries, key = { it.file }) { program ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(program.title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(program.summary), style = MaterialTheme.typography.bodyMedium)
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
