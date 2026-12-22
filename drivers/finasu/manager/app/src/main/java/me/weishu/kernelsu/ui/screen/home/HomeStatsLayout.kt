package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.icons.CouiIcons
import kotlin.math.roundToInt
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.HomeMetrics
import me.weishu.kernelsu.ui.component.MorphDigits
import me.weishu.kernelsu.ui.component.chart.ModulePieChart
import me.weishu.kernelsu.ui.component.chart.PieSlice
import me.weishu.kernelsu.ui.component.chart.WaveChart
import me.weishu.kernelsu.ui.component.material.LocalWallpaperSupportingColor
import me.weishu.kernelsu.ui.theme.FolkType

/**
 * StatsUI: the status card over the two counters read as figures, then the system facts.
 *
 * The monitoring charts this layout was modelled on are not part of this batch, so the counters are
 * what carries the layout until they arrive.
 */
@Composable
internal fun StatsHomeContent(
    state: HomeUiState,
    actions: HomeActions,
    superuserCount: Int,
    moduleEnabledCount: Int,
    pluginEnabledCount: Int,
    metrics: HomeMetrics,
) {
    if (isWideLayout(withOrientation = false)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TileSpacing),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TileSpacing),
            ) {
                StatsStatusSection(state, actions, superuserCount, moduleEnabledCount)
                StatsMonitorTile(metrics = metrics)
                SupportLinks(onOpenUrl = actions.onOpenUrl)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TileSpacing),
            ) {
                StatsModuleTile(
                    superuserCount = superuserCount,
                    moduleEnabledCount = moduleEnabledCount,
                    pluginEnabledCount = pluginEnabledCount,
                )
                HomeFactsTile(
                    state = state,
                    onSusfs = actions.onSusfs,
                    title = stringResource(R.string.home_tile_system),
                    icon = if (isCouiHomeSkin()) CouiIcons.Filled.Info else Icons.Outlined.Info,
                )
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(TileSpacing)) {
        StatsStatusSection(state, actions, superuserCount, moduleEnabledCount)
        StatsMonitorTile(metrics = metrics)
        StatsModuleTile(
            superuserCount = superuserCount,
            moduleEnabledCount = moduleEnabledCount,
            pluginEnabledCount = pluginEnabledCount,
        )
        HomeFactsTile(
            state = state,
            onSusfs = actions.onSusfs,
            title = stringResource(R.string.home_tile_system),
            icon = if (isCouiHomeSkin()) CouiIcons.Filled.Info else Icons.Outlined.Info,
        )
    }
}

/** One metric that has no track to fill: its name against the left, its value against the right. */
@Composable
private fun StatValueRow(label: String, value: String) {
    val supportingColor = LocalHomeTileCardContentColor.current?.copy(alpha = 0.8f)
        ?: LocalWallpaperSupportingColor.current
        ?: MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = FolkType.Summary,
            color = supportingColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = FolkType.Summary,
            color = LocalHomeTileCardContentColor.current ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun StatsStatusSection(state: HomeUiState, actions: HomeActions, superuserCount: Int, moduleEnabledCount: Int) {
    if (rememberHomeThemeSettings().statsTopLayout == "grid") {
        GridHomeContent(state, actions, superuserCount, moduleEnabledCount)
    } else {
        StatusCard(state, actions)
    }
}

/** The live metrics the stats board is built around: CPU, battery and memory. */
@Composable
private fun StatsMonitorTile(
    metrics: HomeMetrics,
    modifier: Modifier = Modifier,
) {
    val device = metrics.device
    val storage = metrics.storage
    val history = metrics.history
    val cpuTemperature = device?.cpuTemperatureC
    val batteryLevel = device?.batteryLevelPercent
    val cpuFrequencies = device?.cpuFrequencies.orEmpty()
    val clusters = remember(cpuFrequencies) { cpuClusters(cpuFrequencies) }

    HomeTileCard(
        title = stringResource(R.string.home_tile_monitor),
        icon = if (isCouiHomeSkin()) CouiIcons.Filled.GridSliders else Icons.Outlined.Speed,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (isCouiHomeSkin()) {
            StatValueRow(
                label = stringResource(R.string.home_metric_cpu_temperature),
                value = cpuTemperature?.let { "${it.roundToInt()}°C" } ?: DEFAULT_METRIC,
            )
            StatValueRow(
                label = stringResource(R.string.home_metric_storage_ram),
                value = storage?.ramUsedFraction?.let { "${(it * 100f).roundToInt()}%" } ?: DEFAULT_METRIC,
            )
        } else {
            WaveChart(
                label = stringResource(R.string.home_metric_cpu_temperature),
                value = cpuTemperature?.let { "${it.roundToInt()}°C" } ?: DEFAULT_METRIC,
                samples = history.cpuTemperature,
                color = MaterialTheme.colorScheme.secondary,
            )
            WaveChart(
                label = stringResource(R.string.home_metric_storage_ram),
                value = storage?.ramUsedFraction?.let { "${(it * 100f).roundToInt()}%" } ?: DEFAULT_METRIC,
                samples = history.memoryUsage,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (clusters.isNotEmpty()) {
            Text(
                text = stringResource(R.string.home_metric_cpu_frequency),
                style = FolkType.Caption,
                color = LocalWallpaperSupportingColor.current
                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
            clusters.forEach { cluster ->
                MetricBar(
                    label = cluster.label,
                    value = formatFrequency(cluster.averageFreqKHz),
                    progress = cluster.usedFraction,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        MetricBar(
            label = stringResource(R.string.home_metric_battery_level),
            value = batteryLevel?.let { "$it%" } ?: DEFAULT_METRIC,
            progress = batteryLevel?.let { it / 100f } ?: 0f,
            color = when {
                batteryLevel == null -> MaterialTheme.colorScheme.primary
                batteryLevel <= 20 -> MaterialTheme.colorScheme.error
                batteryLevel <= 50 -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            },
        )
        if ((storage?.zramTotalBytes ?: 0L) > 0L) {
            StorageBar(
                label = stringResource(R.string.home_metric_storage_zram),
                usedBytes = storage?.zramUsedBytes ?: 0L,
                totalBytes = storage?.zramTotalBytes ?: 0L,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        if ((storage?.swapTotalBytes ?: 0L) > 0L) {
            StorageBar(
                label = stringResource(R.string.home_metric_storage_swap),
                usedBytes = storage?.swapUsedBytes ?: 0L,
                totalBytes = storage?.swapTotalBytes ?: 0L,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** The counts of the stats board as a donut: modules, superusers and plugins. */
@Composable
private fun StatsModuleTile(
    superuserCount: Int,
    moduleEnabledCount: Int,
    pluginEnabledCount: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val moduleLabel = stringResource(R.string.module)
    val superuserLabel = stringResource(R.string.superuser)
    val pluginLabel = stringResource(R.string.plugin)
    val slices = remember(moduleEnabledCount, superuserCount, pluginEnabledCount, colors) {
        listOf(
            PieSlice(value = moduleEnabledCount, color = colors.primary),
            PieSlice(value = superuserCount, color = colors.tertiary),
            PieSlice(value = pluginEnabledCount, color = colors.secondary),
        )
    }

    HomeTileCard(
        title = stringResource(R.string.home_tile_stats),
        icon = if (isCouiHomeSkin()) CouiIcons.Filled.Grid else Icons.Outlined.PieChart,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (isCouiHomeSkin()) {
            val total = (superuserCount + moduleEnabledCount + pluginEnabledCount).coerceAtLeast(0)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                StatsCountRow(label = moduleLabel, count = moduleEnabledCount, total = total, color = colors.primary)
                StatsCountRow(label = superuserLabel, count = superuserCount, total = total, color = colors.tertiary)
                StatsCountRow(label = pluginLabel, count = pluginEnabledCount, total = total, color = colors.secondary)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModulePieChart(
                    slices = slices,
                    centerLabel = (superuserCount + moduleEnabledCount + pluginEnabledCount).toString(),
                    modifier = Modifier.size(140.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ChartLegend(label = moduleLabel, count = moduleEnabledCount, color = colors.primary)
                    ChartLegend(label = superuserLabel, count = superuserCount, color = colors.tertiary)
                    ChartLegend(label = pluginLabel, count = pluginEnabledCount, color = colors.secondary)
                }
            }
        }
    }
}

/** One count as a COUI row: its name over a capsule share bar, the figure against the right edge. */
@Composable
private fun StatsCountRow(
    label: String,
    count: Int,
    total: Int,
    color: Color,
) {
    val supportingColor = LocalHomeTileCardContentColor.current?.copy(alpha = 0.8f)
        ?: LocalWallpaperSupportingColor.current
        ?: MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = FolkType.Summary,
                color = supportingColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MorphDigits(
                value = count.toString(),
                style = FolkType.Title,
                color = LocalHomeTileCardContentColor.current ?: MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (total > 0) (count.toFloat() / total).coerceIn(0f, 1f) else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = color.copy(alpha = 0.15f),
            drawStopIndicator = {},
        )
    }
}

/** One donut legend line: the slice colour, its name and its count. */
@Composable
private fun ChartLegend(
    label: String,
    count: Int,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = FolkType.Summary,
            color = LocalWallpaperSupportingColor.current
                ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MorphDigits(
            value = count.toString(),
            style = FolkType.Summary.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
