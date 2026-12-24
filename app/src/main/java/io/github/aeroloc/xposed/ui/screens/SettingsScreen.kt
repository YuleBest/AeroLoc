package io.github.aeroloc.xposed.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.navigation.AppRoute
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.Data
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Router
import top.yukonga.miuix.kmp.icon.symbol.Satellite
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
fun SettingsScreen(
    outerPadding: PaddingValues,
    onNavigate: (AppRoute) -> Unit,
    onShowMessage: (String) -> Unit = {},
) {
    SettingsRoutePage(
        title = "设置",
        outerPadding = outerPadding,
    ) { pagePadding, _, scrollBehavior ->
        SettingsRootPage(
            contentPadding = pagePadding,
            scrollBehavior = scrollBehavior,
            onNavigate = onNavigate,
            onShowMessage = onShowMessage,
        )
    }
}

@Composable
private fun SettingsRootPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onNavigate: (AppRoute) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val config by AeroLocRepository.config.collectAsStateWithLifecycle()
    val locateOnStartEnabled by AeroLocRepository.locateOnStartEnabled.collectAsStateWithLifecycle()
    val persistentNotificationEnabled by
        AeroLocRepository.persistentNotificationEnabled.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val notificationManager = NotificationManagerCompat.from(context)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && notificationManager.areNotificationsEnabled()) {
            AeroLocRepository.setPersistentNotificationEnabled(true)
        } else {
            onShowMessage("未获得通知权限，常驻通知未开启")
        }
    }

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Anti-correction switches stay on the top-level settings page
        SectionGroup(
            title = "系统级反纠偏",
            footer = "仅在系统层按调用方包名过滤，不注入目标应用。",
        ) {
            SwitchPreference(
                title = "基站定位反纠偏",
                summary = "拦截基站广播",
                checked = config.blockCellInfo,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockCellInfo = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Router) },
            )
            SwitchPreference(
                title = "Wi-Fi 扫描与连接过滤",
                summary = "防止通过周边或当前路由器 BSSID 反推真实位置",
                checked = config.blockWifiScan,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockWifiScan = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Wlan) },
            )
            SwitchPreference(
                title = "GNSS / NMEA / 卫星状态过滤",
                summary = "防止原始坐标与真实星历泄露",
                checked = config.blockNmea,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockNmea = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Satellite) },
            )
            SwitchPreference(
                title = "拟真 GNSS 微扰动",
                summary = "叠加 ±1.5m 自然漂移，避免坐标完全静止触发风控",
                checked = config.jitterEnabled,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(jitterEnabled = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Activity) },
            )
            SwitchPreference(
                title = "融合定位穿透 (GMS / 系统 NLP)",
                summary = "同步伪装 GMS 与系统网络定位数据",
                checked = config.spoofSystemNlp,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(spoofSystemNlp = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Data) },
            )
        }

        SectionGroup(title = "启动行为") {
            SwitchPreference(
                title = "启动时定位",
                summary = "打开 AeroLoc 时自动获取一次真实位置并更新当前坐标",
                checked = locateOnStartEnabled,
                onCheckedChange = { checked ->
                    AeroLocRepository.setLocateOnStartEnabled(checked)
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Location) },
            )
        }

        SectionGroup(title = "通知") {
            SwitchPreference(
                title = "常驻通知",
                summary = "虚拟定位生效（总开关开启且有分流应用）时显示运行状态通知，停止生效后自动移除",
                checked = persistentNotificationEnabled,
                onCheckedChange = { checked ->
                    if (!checked) {
                        AeroLocRepository.setPersistentNotificationEnabled(false)
                    } else if (notificationManager.areNotificationsEnabled()) {
                        val hasRuntimePerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                        if (hasRuntimePerm) {
                            AeroLocRepository.setPersistentNotificationEnabled(true)
                        } else {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        onShowMessage("系统通知权限已关闭，请先在系统设置中允许 AeroLoc 通知")
                    }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Notifications) },
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp),
        ) {
            ArrowPreference(
                title = "引擎",
                summary = "XposedService 状态、运行中的 Hook 进程、热重载与生效作用域",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Processor) },
                onClick = { onNavigate(AppRoute.SettingsEngine) },
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp),
        ) {
            ArrowPreference(
                title = "外观",
                summary = "主题模式、Monet 动态取色、调色板风格与颜色规范",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Theme) },
                onClick = { onNavigate(AppRoute.SettingsAppearance) },
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp),
        ) {
            ArrowPreference(
                title = "图源",
                summary = "地图图源、默认搜索源与自定义 API Key",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Key) },
                onClick = { onNavigate(AppRoute.SettingsApiKey) },
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp),
        ) {
            ArrowPreference(
                title = "备份与恢复",
                summary = "导出或导入配置，支持 JSON 文件与剪贴板",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Data) },
                onClick = { onNavigate(AppRoute.SettingsBackup) },
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp),
        ) {
            ArrowPreference(
                title = "关于",
                summary = "版本信息、致谢与项目链接",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Info) },
                onClick = { onNavigate(AppRoute.SettingsAbout) },
            )
        }
    }
}
