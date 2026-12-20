package dem.dev.timeflame.feature.main.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dem.dev.timeflame.R

internal enum class RobotSilhouette { DOG, DRONE, HUMANOID }

@Composable
internal fun RobotCategoryCard(
    @StringRes title: Int,
    @StringRes subtitle: Int,
    silhouette: RobotSilhouette,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val stateLabel = stringResource(if (expanded) R.string.robots_expanded else R.string.robots_collapsed)
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { stateDescription = stateLabel },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (expanded) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RobotIllustration(silhouette)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(subtitle), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null,
                modifier = Modifier.size(20.dp).rotate(if (expanded) 180f else 0f))
        }
    }
}

@Composable
private fun RobotIllustration(silhouette: RobotSilhouette) {
    val tile = MaterialTheme.colorScheme.secondaryContainer
    val facing = MaterialTheme.colorScheme.onSecondaryContainer
    Box(
        Modifier.size(width = 84.dp, height = 66.dp).background(tile, RoundedCornerShape(15.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(62.dp, 52.dp)) {
            withTransform({ scale(size.width / 80f, size.height / 66f, pivot = Offset.Zero) }) {
                fun line(x1: Float, y1: Float, x2: Float, y2: Float, alpha: Float = 1f) =
                    drawLine(facing.copy(alpha = alpha), Offset(x1, y1), Offset(x2, y2), 3f, StrokeCap.Round)
                fun body(x: Float, y: Float, w: Float, h: Float, r: Float = 4f) =
                    drawRoundRect(facing, Offset(x, y), Size(w, h), CornerRadius(r))
                when (silhouette) {
                    RobotSilhouette.DOG -> {
                        line(27f, 34f, 34f, 46f, 0.48f)
                        line(34f, 46f, 27f, 57f, 0.48f)
                        line(57f, 34f, 65f, 44f, 0.48f)
                        line(65f, 44f, 60f, 57f, 0.48f)
                        body(17f, 24f, 46f, 17f)
                        body(57f, 23f, 14f, 12f)
                        drawCircle(tile, 1.8f, Offset(67f, 28f))
                        line(23f, 39f, 18f, 49f)
                        line(18f, 49f, 24f, 58f)
                        line(50f, 39f, 45f, 49f)
                        line(45f, 49f, 51f, 58f)
                        line(18f, 28f, 11f, 23f)
                    }
                    RobotSilhouette.DRONE -> {
                        for (x in listOf(16f, 64f)) for (y in listOf(16f, 50f)) {
                            line(40f, 33f, x, y)
                            drawCircle(facing, 8.5f, Offset(x, y), style = Stroke(2.2f))
                            drawCircle(facing, 2.4f, Offset(x, y))
                        }
                        body(29f, 25f, 22f, 16f, 6f)
                        drawCircle(tile, 2.1f, Offset(40f, 30f))
                    }
                    RobotSilhouette.HUMANOID -> {
                        body(32f, 5f, 16f, 16f, 5f)
                        drawLine(tile, Offset(36f, 13f), Offset(44f, 13f), 1.8f, StrokeCap.Round)
                        line(40f, 22f, 40f, 27f)
                        drawPath(Path().apply {
                            moveTo(27f, 26f)
                            lineTo(53f, 26f)
                            lineTo(48f, 44f)
                            lineTo(32f, 44f)
                            close()
                        }, facing)
                        line(27f, 28f, 21f, 38f)
                        line(21f, 38f, 19f, 47f)
                        line(53f, 28f, 59f, 38f)
                        line(59f, 38f, 61f, 47f)
                        line(35f, 43f, 32f, 59f)
                        line(45f, 43f, 48f, 59f)
                        line(28f, 60f, 33f, 60f)
                        line(47f, 60f, 52f, 60f)
                    }
                }
            }
        }
    }
}

@Composable
internal fun RobotMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}
