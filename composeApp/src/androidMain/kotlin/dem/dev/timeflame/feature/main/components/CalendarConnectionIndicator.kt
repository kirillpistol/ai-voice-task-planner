package dem.dev.timeflame.feature.main.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dem.dev.timeflame.R
import dem.dev.timeflame.feature.main.CALENDAR_SLOW_RESPONSE_MS
import dem.dev.timeflame.feature.main.state.CalendarLoadStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

private fun validatedInternet(context: Context) = callbackFlow<Boolean?> {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    if (manager == null) {
        trySend(null)
        close()
        return@callbackFlow
    }
    fun publishActiveNetwork() {
        val active = manager.activeNetwork
        trySend(active?.let(manager::getNetworkCapabilities)?.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_VALIDATED
        ) == true)
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        }

        override fun onLost(network: Network) {
            publishActiveNetwork()
        }
    }
    try {
        manager.registerDefaultNetworkCallback(callback)
    } catch (_: RuntimeException) {
        trySend(null)
        close()
        return@callbackFlow
    }
    publishActiveNetwork()
    awaitClose { manager.unregisterNetworkCallback(callback) }
}.distinctUntilChanged()

@Composable
internal fun CalendarConnectionIndicator(
    offline: Boolean,
    loading: Boolean,
    status: CalendarLoadStatus,
    onRetry: () -> Unit
) {
    if (offline && status != CalendarLoadStatus.FAILED) {
        Text(
            text = stringResource(R.string.offline_calendar_label),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val networkValidated: Boolean? = if (offline) {
        null
    } else {
        val appContext = LocalContext.current.applicationContext
        val networkFlow = remember(appContext) { validatedInternet(appContext) }
        val value by networkFlow.collectAsStateWithLifecycle(initialValue = null)
        value
    }
    var waitingTooLong by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        waitingTooLong = false
        if (loading) {
            delay(CALENDAR_SLOW_RESPONSE_MS)
            waitingTooLong = true
        }
    }

    val label = when {
        offline -> R.string.calendar_local_load_failed
        networkValidated == false -> R.string.calendar_no_internet
        loading && waitingTooLong -> R.string.calendar_connection_slow
        loading -> R.string.calendar_connection_checking
        status == CalendarLoadStatus.FAILED && networkValidated == true -> R.string.calendar_server_load_failed
        status == CalendarLoadStatus.FAILED -> R.string.calendar_connection_unknown
        status == CalendarLoadStatus.SLOW -> R.string.calendar_connection_slow
        status == CalendarLoadStatus.LOADED -> R.string.calendar_connection_ok
        else -> R.string.calendar_connection_checking
    }
    val canRetry = status == CalendarLoadStatus.FAILED || networkValidated == false
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(label),
            modifier = Modifier.weight(1f, fill = false),
            color = if (canRetry) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        if (canRetry) {
            TextButton(onClick = onRetry, enabled = !loading) {
                Text(stringResource(R.string.calendar_connection_retry))
            }
        }
    }
}
