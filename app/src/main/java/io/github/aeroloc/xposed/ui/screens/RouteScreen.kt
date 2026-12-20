package io.github.aeroloc.xposed.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.engine.RouteSimulator
import io.github.aeroloc.xposed.model.LoopMode
import io.github.aeroloc.xposed.model.SpeedPreset
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.AeroPrimaryButton
import io.github.aeroloc.xposed.ui.components.AeroSecondaryButton
import io.github.aeroloc.xposed.ui.components.GlassCard
import io.github.aeroloc.xposed.ui.components.MapPickerWebView
import io.github.aeroloc.xposed.ui.components.SelectionDropdown
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.components.StatusPill
import io.github.aeroloc.xposed.ui.theme.AtmosphericTokens
import io.github.aeroloc.xposed.ui.theme.LocalAeroLocDark
import io.github.aeroloc.xposed.ui.theme.TabularCompactStyle
import io.github.aeroloc.xposed.ui.theme.TabularDisplayStyle
import io.github.aeroloc.xposed.ui.theme.TabularMonoStyle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

@Composable
fun RouteScreen(
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    onShowMessage: (String) -> Unit
) {
    val isDark = LocalAeroLocDark.current

    val config by AeroLocRepository.config.collectAsState()
    val tileProvider by AeroLocRepository.tileProvider.collectAsState()
    val waypoints by AeroLocRepository.waypoints.collectAsState()
    val routeSpeed by AeroLocRepository.routeSpeedMps.collectAsState()
    val loopMode by AeroLocRepository.loopMode.collectAsState()
    val routeState by RouteSimulator.state.collectAsState()
    val joystickOpacity by AeroLocRepository.joystickOpacity.collectAsState()
    val joystickSize by AeroLocRepository.joystickSizeDp.collectAsState()

    val isWaypointsLocked = routeState.isRunning

    var speedDraft by remember { mutableFloatStateOf(routeSpeed) }
    LaunchedEffect(routeSpeed) { speedDraft = routeSpeed }

    var opacityDraft by remember { mutableFloatStateOf(joystickOpacity) }
    LaunchedEffect(joystickOpacity) { opacityDraft = joystickOpacity }

    var sizeDraft by remember { mutableFloatStateOf(joystickSize) }
    LaunchedEffect(joystickSize) { sizeDraft = joystickSize }

    val totalMeters = RouteSimulator.computeTotalDistance(waypoints.map { it.latitude to it.longitude })
    val activePresetIndex = SpeedPreset.entries.indexOfFirst { kotlin.math.abs(it.speedMps - speedDraft) < 0.3f }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Route Telemetry Hero Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            elevated = true,
            contentPadding = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = when {
                        routeState.isRunning && !routeState.isPaused -> "轨迹模拟中"
                        routeState.isRunning && routeState.isPaused -> "已暂停"
                        else -> "就绪 · ${waypoints.size} 个航点"
                    },
                    dotColor = when {
                        routeState.isRunning && !routeState.isPaused -> AtmosphericTokens.statusSuccess(isDark)
                        routeState.isRunning -> AtmosphericTokens.statusWarning(isDark)
                        else -> AtmosphericTokens.statusNeutral(isDark)
                    }
                )
                Text(
                    text = String.format(Locale.US, "总长 %.0f m", totalMeters),
                    style = TabularCompactStyle,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = String.format(Locale.US, "%.1f m/s", speedDraft),
                        style = TabularDisplayStyle,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f km/h · %s", speedDraft * 3.6f, loopMode.label),
                        style = TabularCompactStyle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Text(
                    text = "${(routeState.progress * 100).toInt()}%",
                    style = TabularMonoStyle,
                    color = MiuixTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = routeState.progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "轨迹进度" },
                height = 8.dp
            )

            if (isWaypointsLocked) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "轨迹运行中，停止后可编辑航点",
                    style = MiuixTheme.textStyles.footnote1,
                    color = AtmosphericTokens.statusWarning(isDark)
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AeroPrimaryButton(
                    modifier = Modifier.weight(1f),
                    enabled = waypoints.size >= 2,
                    onClick = {
                        val wasRunning = routeState.isRunning
                        val wasPaused = routeState.isPaused
                        RouteSimulator.togglePause()
                        onShowMessage(
                            when {
                                wasRunning && !wasPaused -> "已暂停轨迹模拟"
                                wasRunning && wasPaused -> "继续轨迹模拟"
                                else -> "开始轨迹模拟"
                            }
                        )
                    }
                ) {
                    Icon(
                        imageVector = if (routeState.isRunning && !routeState.isPaused) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            routeState.isRunning && !routeState.isPaused -> "暂停"
                            routeState.isRunning -> "继续"
                            else -> "开始模拟"
                        },
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = {
                        RouteSimulator.stop()
                        onShowMessage("已停止轨迹模拟")
                    },
                    enabled = routeState.isRunning
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = "停止", modifier = Modifier.size(20.dp))
                }

                IconButton(
                    onClick = {
                        AeroLocRepository.addWaypoint(config.latitude, config.longitude)
                        onShowMessage("已将当前坐标加入航点")
                    },
                    enabled = !isWaypointsLocked
                ) {
                    Icon(Icons.Filled.AddLocationAlt, contentDescription = "加入当前点", modifier = Modifier.size(20.dp))
                }
            }
        }

        // 2. Map Route Preview Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentPadding = 10.dp
        ) {
            SelectionDropdown(
                title = "地图图源",
                modifier = Modifier.fillMaxWidth(),
                options = TileProvider.entries.toList(),
                selected = tileProvider,
                optionLabel = { it.label },
                onSelect = { AeroLocRepository.setTileProvider(it) },
                backdrop = backdrop
            )
            Spacer(Modifier.height(8.dp))
            MapPickerWebView(
                latitudeWgs84 = config.latitude,
                longitudeWgs84 = config.longitude,
                tileProvider = tileProvider,
                isDark = isDark,
                waypoints = waypoints,
                routeMode = true,
                onMapTapWgs84 = { lat, lng ->
                    if (isWaypointsLocked) {
                        onShowMessage("轨迹运行中，停止后可编辑航点")
                    } else {
                        AeroLocRepository.addWaypoint(lat, lng)
                        onShowMessage("已添加航点 #${AeroLocRepository.waypoints.value.size}")
                    }
                },
                onCycleTileProvider = {
                    val entries = TileProvider.entries
                    val next = entries[(entries.indexOf(tileProvider) + 1) % entries.size]
                    AeroLocRepository.setTileProvider(next)
                    onShowMessage("已切换图源: ${next.label}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
        }

        // 3. Speed & Loop Mode Controls
        SectionGroup(title = "速度与循环策略", glass = true) {
            GlassSegmentedTabRow(
                tabs = SpeedPreset.entries.map { it.label },
                selectedIndex = activePresetIndex.coerceAtLeast(0),
                onSelect = { idx ->
                    SpeedPreset.entries.getOrNull(idx)?.let {
                        speedDraft = it.speedMps
                        AeroLocRepository.setRouteSpeedMps(it.speedMps)
                    }
                },
                backdrop = backdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
            HorizontalDivider()
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "自定义速度",
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body1
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f m/s (%.1f km/h)", speedDraft, speedDraft * 3.6f),
                        style = TabularCompactStyle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Slider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "自定义速度滑块" },
                    value = speedDraft,
                    onValueChange = { speedDraft = it },
                    onValueChangeFinished = { AeroLocRepository.setRouteSpeedMps(speedDraft) },
                    valueRange = 0.5f..30f
                )
            }
            HorizontalDivider()
            GlassSegmentedTabRow(
                tabs = LoopMode.entries.map { it.label },
                selectedIndex = loopMode.ordinal,
                onSelect = { idx ->
                    LoopMode.entries.getOrNull(idx)?.let { AeroLocRepository.setLoopMode(it) }
                },
                backdrop = backdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        // 4. Waypoints List
        SectionGroup(
            title = "航点列表 (${waypoints.size})",
            glass = true,
            footer = if (isWaypointsLocked) {
                "轨迹运行中，停止后可编辑航点。"
            } else {
                "在上方地图直接点击即可依次追加航点，至少 2 个航点后可启动插值模拟。"
            }
        ) {
            if (waypoints.isEmpty()) {
                AeroListItem(
                    title = "尚未添加航点",
                    summary = "点击上方地图或“+”按钮添加路径节点"
                )
            } else {
                waypoints.forEachIndexed { idx, wp ->
                    AeroListItem(
                        title = "#${idx + 1} ${wp.label}",
                        titleColor = MiuixTheme.colorScheme.onSurface,
                        summaryContent = {
                            Text(
                                String.format(Locale.US, "%.6f, %.6f", wp.latitude, wp.longitude),
                                style = TabularCompactStyle,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        },
                        trailing = {
                            IconButton(
                                onClick = { AeroLocRepository.removeWaypoint(wp.id) },
                                enabled = !isWaypointsLocked
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "删除航点",
                                    modifier = Modifier.size(20.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            }
                        }
                    )
                    if (idx < waypoints.lastIndex) HorizontalDivider()
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    AeroSecondaryButton(
                        enabled = !isWaypointsLocked,
                        onClick = {
                            AeroLocRepository.clearWaypoints()
                            onShowMessage("已清空全部航点")
                        }
                    ) {
                        Text("清空全部航点", maxLines = 1)
                    }
                }
            }
        }

        // 5. Floating Joystick Preferences
        SectionGroup(title = "悬浮摇杆外观", glass = true) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "悬浮窗不透明度",
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body1
                    )
                    Text(
                        text = "${(opacityDraft * 100).toInt()}%",
                        style = TabularCompactStyle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Slider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "悬浮窗不透明度" },
                    value = opacityDraft,
                    onValueChange = { opacityDraft = it },
                    onValueChangeFinished = { AeroLocRepository.setJoystickOpacity(opacityDraft) },
                    valueRange = 0.35f..1.0f
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "摇杆盘尺寸",
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body1
                    )
                    Text(
                        text = "${sizeDraft.toInt()} dp",
                        style = TabularCompactStyle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Slider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "摇杆盘尺寸" },
                    value = sizeDraft,
                    onValueChange = { sizeDraft = it },
                    onValueChangeFinished = { AeroLocRepository.setJoystickSizeDp(sizeDraft) },
                    valueRange = 112f..200f
                )
            }
        }
    }
}
