package dem.dev.timeflame.feature.main.components

import android.animation.ValueAnimator
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dem.dev.timeflame.R
import dem.dev.timeflame.feature.main.CALENDAR_SLOW_RESPONSE_MS
import dem.dev.timeflame.feature.main.state.CalendarLoadStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

internal fun validatedInternet(context: Context) = callbackFlow<Boolean?> {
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
    onRetry: () -> Unit,
    onOpenOffline: (() -> Unit)? = null
) {
    if (offline && status != CalendarLoadStatus.FAILED) return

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
        // Do not mirror the OS status bar when no task load has been affected.
        networkValidated == false ->
            if ((loading && waitingTooLong) || (!loading && status == CalendarLoadStatus.FAILED)) {
                R.string.calendar_no_internet
            } else {
                null
            }
        loading && waitingTooLong -> R.string.calendar_connection_slow
        loading -> null
        status == CalendarLoadStatus.FAILED && networkValidated == true -> R.string.calendar_server_load_failed
        status == CalendarLoadStatus.FAILED -> R.string.calendar_connection_unknown
        status == CalendarLoadStatus.SLOW -> R.string.calendar_connection_slow
        else -> null
    } ?: return

    val slow = label == R.string.calendar_connection_slow
    var expanded by remember { mutableStateOf(false) }
    var dimmed by remember { mutableStateOf(false) }
    LaunchedEffect(slow) {
        dimmed = false
        if (slow && ValueAnimator.areAnimatorsEnabled()) {
            while (true) {
                delay(850)
                dimmed = !dimmed
            }
        }
    }
    val opacity by animateFloatAsState(
        targetValue = if (slow && dimmed) 0.65f else 1f,
        animationSpec = tween(700),
        label = "connection indicator"
    )
    val amber = if (isSystemInDarkTheme()) Color(0xFFFFC46B) else Color(0xFF805100)
    val color = if (slow) amber else MaterialTheme.colorScheme.error
    val reason = stringResource(label)
    Box {
        IconButton(onClick = { expanded = true }) {
            Canvas(
                modifier = Modifier.size(20.dp).semantics { contentDescription = reason }
            ) {
                val ink = color.copy(alpha = opacity)
                val width = 1.65.dp.toPx()
                drawCircle(ink, radius = size.minDimension / 2f - width / 2f, style = Stroke(width))
                val x = center.x
                drawLine(
                    color = ink,
                    start = Offset(x, size.height * 0.28f),
                    end = Offset(x, size.height * 0.53f),
                    strokeWidth = width,
                    cap = StrokeCap.Round
                )
                drawCircle(ink, radius = width * 0.57f, center = Offset(x, size.height * 0.69f))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Text(
                text = reason,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurface
            )
            DropdownMenuItem(
                enabled = !loading,
                onClick = {
                    expanded = false
                    onRetry()
                }
            ) {
                Text(stringResource(R.string.calendar_connection_retry))
            }
            if (onOpenOffline != null) {
                DropdownMenuItem(onClick = {
                    expanded = false
                    onOpenOffline()
                }) {
                    Text(stringResource(R.string.calendar_open_local))
                }
            }
        }
    }
}
