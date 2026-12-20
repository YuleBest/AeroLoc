package io.github.aeroloc.xposed.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.BuildConfig
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.model.SearchProvider
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.AeroTextField
import io.github.aeroloc.xposed.ui.components.AeroPrimaryButton
import io.github.aeroloc.xposed.ui.components.AeroSecondaryButton
import io.github.aeroloc.xposed.ui.components.GlassCard
import io.github.aeroloc.xposed.ui.components.SelectionDropdown
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.components.StatusPill
import io.github.aeroloc.xposed.ui.theme.AtmosphericTokens
import io.github.aeroloc.xposed.ui.theme.LocalAeroLocDark
import io.github.aeroloc.xposed.ui.theme.TabularCompactStyle
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Cycle
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun EngineScreen(
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    scrollBehavior: ScrollBehavior,
    onShowMessage: (String) -> Unit
) {
    val isDark = LocalAeroLocDark.current
    val config by AeroLocRepository.config.collectAsState()
    val status by AeroLocRepository.engineStatus.collectAsState()
    val darkModeOverride by AeroLocRepository.darkModeOverride.collectAsState()
    val tileProvider by AeroLocRepository.tileProvider.collectAsState()
    val defaultSearchProvider by AeroLocRepository.defaultSearchProvider.collectAsState()
    val amapApiKey by AeroLocRepository.amapApiKey.collectAsState()
    val tencentApiKey by AeroLocRepository.tencentApiKey.collectAsState()
    val tencentMapSdkKey by AeroLocRepository.tencentMapSdkKey.collectAsState()

    var amapKeyDraft by remember { mutableStateOf(amapApiKey) }
    var tencentKeyDraft by remember { mutableStateOf(tencentApiKey) }
    var tencentSdkKeyDraft by remember { mutableStateOf(tencentMapSdkKey) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Live XposedService API 102 Engine Hero Card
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
                    text = if (status.connected) "XposedService API ${status.apiVersion}" else "模块未激活",
                    dotColor = if (status.connected) {
                        AtmosphericTokens.statusSuccess(isDark)
                    } else {
                        AtmosphericTokens.statusError(isDark)
                    }
                )
                Text(
                    text = "SELinux ${status.selinuxStatus}",
                    style = TabularCompactStyle,
                    color = if (status.selinuxStatus.startsWith("Enforcing")) {
                        AtmosphericTokens.statusSuccess(isDark)
                    } else {
                        AtmosphericTokens.statusWarning(isDark)
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = if (status.connected) {
                    "${status.frameworkName} ${status.frameworkVersion} (${status.frameworkVersionCode})"
                } else {
                    "请在 LSPosed 管理器中启用 AeroLoc 并勾选系统框架 (system)"
                },
                style = MiuixTheme.textStyles.title4,
                color = MiuixTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · 远程配置 ${if (status.hasRemoteCap) "就绪" else "未知"}",
                style = TabularCompactStyle,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )

            status.lastHotReloadMessage?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "最近热重载: $msg",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary
                )
            }

            if (!status.syncHealthy || status.lastSyncError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "配置同步异常: ${status.lastSyncError ?: "远程通道不可用"}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = AtmosphericTokens.statusError(isDark)
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!status.connected) {
                    AeroPrimaryButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            AeroLocRepository.retryServiceRegistration()
                            onShowMessage("已重试连接 XposedService")
                        }
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("重试连接服务", maxLines = 1)
                    }
                } else {
                    AeroPrimaryButton(
                        modifier = Modifier.weight(1f),
                        enabled = status.runningTargets.isNotEmpty(),
                        onClick = {
                            AeroLocRepository.triggerHotReloadAll { msg ->
                                onShowMessage(msg)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Cycle.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("全部热重载", maxLines = 1)
                    }
                }

                IconButton(
                    onClick = {
                        if (!status.connected) {
                            AeroLocRepository.retryServiceRegistration()
                        } else {
                            AeroLocRepository.refreshEngineStatus()
                        }
                        onShowMessage("已刷新引擎与进程状态")
                    }
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                        contentDescription = "刷新",
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 2. Live Hooked Targets (getRunningTargets)
        SectionGroup(title = "运行中的 Hook 目标进程 (${status.runningTargets.size})") {
            if (status.runningTargets.isEmpty()) {
                AeroListItem(
                    title = "暂无活跃的框架进程",
                    summary = "激活模块并重启系统后，此处将显示 system 与 com.android.phone。"
                )
            } else {
                status.runningTargets.forEachIndexed { idx, target ->
                    AeroListItem(
                        title = target.processName,
                        titleColor = MiuixTheme.colorScheme.onSurface,
                        trailing = {
                            AeroSecondaryButton(
                                onClick = {
                                    AeroLocRepository.triggerHotReload(target) { msg ->
                                        onShowMessage(msg)
                                    }
                                }
                            ) {
                                Text("热重载", maxLines = 1)
                            }
                        }
                    )
                }
            }
        }

        // 3. System-Level Anti-Correction Switches
        SectionGroup(
            title = "系统级反纠偏开关",
            footer = "仅在系统层按调用方包名过滤，不注入目标应用。"
        ) {
            SwitchPreference(
                title = "基站定位反纠偏",
                summary = "拦截基站广播",
                checked = config.blockCellInfo,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockCellInfo = checked) }
                }
            )
            SwitchPreference(
                title = "Wi-Fi 扫描与连接过滤",
                summary = "防止通过周边或当前路由器 BSSID 反推真实位置",
                checked = config.blockWifiScan,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockWifiScan = checked) }
                }
            )
            SwitchPreference(
                title = "GNSS / NMEA / 卫星状态过滤",
                summary = "防止原始坐标与真实星历泄露",
                checked = config.blockNmea,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockNmea = checked) }
                }
            )
            SwitchPreference(
                title = "拟真 GNSS 微扰动",
                summary = "叠加 ±1.5m 自然漂移，避免坐标完全静止触发风控",
                checked = config.jitterEnabled,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(jitterEnabled = checked) }
                }
            )
            SwitchPreference(
                title = "融合定位穿透 (GMS / 系统 NLP)",
                summary = "同步伪装 GMS 与系统网络定位数据",
                checked = config.spoofSystemNlp,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(spoofSystemNlp = checked) }
                }
            )
        }

        // 4. Search Provider & Custom API Keys
        SectionGroup(
            title = "地图图源、搜索源与自定义 Key",
            footer = "地图图源在此统一配置，作用于定位页与轨迹页。Key 仅保存在本机。腾讯地图底图优先使用 Android 地图 SDK Key（不启用导航 SDK 时无需绑定包名与 SHA1）；留空则回退腾讯瓦片地图。搜索使用 WebService Key。"
        ) {
            SelectionDropdown(
                title = "地图图源",
                summary = "定位页与轨迹页的底图来源",
                modifier = Modifier.fillMaxWidth(),
                options = TileProvider.entries,
                selected = tileProvider,
                optionLabel = { it.label },
                onSelect = { AeroLocRepository.setTileProvider(it) },
                backdrop = backdrop
            )
            SelectionDropdown(
                title = "默认搜索源",
                modifier = Modifier.fillMaxWidth(),
                options = SearchProvider.entries.toList(),
                selected = defaultSearchProvider,
                optionLabel = { it.label },
                onSelect = { AeroLocRepository.setDefaultSearchProvider(it) },
                backdrop = backdrop
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                AeroTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = amapKeyDraft,
                    onValueChange = { value ->
                        amapKeyDraft = value
                        AeroLocRepository.setAmapApiKey(value)
                    },
                    label = "高德地图 Key"
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                AeroTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = tencentKeyDraft,
                    onValueChange = { value ->
                        tencentKeyDraft = value
                        AeroLocRepository.setTencentApiKey(value)
                    },
                    label = "腾讯地图搜索 Key"
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                AeroTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = tencentSdkKeyDraft,
                    onValueChange = { value ->
                        tencentSdkKeyDraft = value
                        AeroLocRepository.setTencentMapSdkKey(value)
                    },
                    label = "腾讯地图 SDK Key（留空用瓦片）"
                )
            }
        }

        // 5. Appearance Theme Override
        SectionGroup(title = "界面外观") {
            val selectedIdx = when (darkModeOverride) {
                0 -> 1
                1 -> 2
                else -> 0
            }
            GlassSegmentedTabRow(
                tabs = listOf("跟随系统", "浅色", "深色"),
                selectedIndex = selectedIdx,
                onSelect = { idx ->
                    val mode = when (idx) {
                        1 -> 0
                        2 -> 1
                        else -> -1
                    }
                    AeroLocRepository.setDarkModeOverride(mode)
                },
                backdrop = backdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        // 6. Active Scope Only
        SectionGroup(title = "生效作用域") {
            AeroListItem(
                title = "当前生效作用域",
                summary = if (status.scope.isEmpty()) "未获取到作用域" else status.scope.joinToString(", "),
                summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}
