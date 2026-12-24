package io.github.aeroloc.xposed.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.BuildConfig
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.data.BackupScopeSelection
import io.github.aeroloc.xposed.data.ConfigBackup
import io.github.aeroloc.xposed.data.ConfigBackupCodec
import io.github.aeroloc.xposed.engine.RouteSimulator
import io.github.aeroloc.xposed.model.SearchProvider
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.AeroPrimaryButton
import io.github.aeroloc.xposed.ui.components.AeroSecondaryButton
import io.github.aeroloc.xposed.ui.components.AeroTextField
import io.github.aeroloc.xposed.ui.components.AtmosphericBackground
import io.github.aeroloc.xposed.ui.components.GlassCard
import io.github.aeroloc.xposed.ui.components.SelectionDropdown
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.components.StatusPill
import io.github.aeroloc.xposed.ui.navigation.AppRoute
import io.github.aeroloc.xposed.ui.theme.AtmosphericTokens
import io.github.aeroloc.xposed.ui.theme.LocalAeroLocDark
import io.github.aeroloc.xposed.ui.theme.LocalBackgroundBlurEnabled
import io.github.aeroloc.xposed.ui.theme.tabularCompactStyle
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ConnectionSpeed
import top.yukonga.miuix.kmp.icon.symbol.Cycle
import top.yukonga.miuix.kmp.icon.symbol.Data
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.Feedback1
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.MapAlbum
import top.yukonga.miuix.kmp.icon.symbol.Pin
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Router
import top.yukonga.miuix.kmp.icon.symbol.Satellite
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Wallpaper
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PROJECT_GITHUB_URL = "https://github.com/YuleBest/AeroLoc-Fork"
private const val PROJECT_ISSUES_URL = "https://github.com/YuleBest/AeroLoc-Fork/issues"
private const val UPSTREAM_GITHUB_URL = "https://github.com/Tomorisuki2333/AeroLoc"
private const val MIUIX_GITHUB_URL = "https://github.com/compose-miuix-ui/miuix"
private const val LIBXPOSED_GITHUB_URL = "https://github.com/libxposed/api"
private const val OPENSTREETMAP_URL = "https://www.openstreetmap.org/"

private fun Modifier.settingsPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    scrollState: ScrollState
): Modifier = this
    .fillMaxSize()
    .nestedScroll(scrollBehavior.nestedScrollConnection)
    .verticalScroll(scrollState)
    .padding(contentPadding)
    .padding(top = 8.dp, bottom = 20.dp)

@Composable
private fun SettingsItemIcon(symbol: VariableSymbol, endPadding: Dp = 8.dp) {
    Icon(
        imageVector = remember(symbol) { symbol.toImageVector() },
        contentDescription = null,
        modifier = Modifier
            .padding(end = endPadding)
            .size(22.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
    )
}

@Composable
private fun SettingsRoutePage(
    title: String,
    outerPadding: PaddingValues,
    onBack: (() -> Unit)? = null,
    content: @Composable (PaddingValues, Backdrop?, ScrollBehavior) -> Unit
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val routeBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val backgroundBlurEnabled = LocalBackgroundBlurEnabled.current
    val effectiveBackdrop = routeBackdrop.takeIf { backgroundBlurEnabled }
    val scrollBehavior = MiuixScrollBehavior()
    val barrierModifier = if (onBack != null) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Final)
                }
            }
        }
    } else {
        Modifier
    }
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .then(barrierModifier),
        containerColor = pageBackground,
        topBar = {
            if (onBack != null) {
                GlassTopAppBar(
                    title = title,
                    isContentScrolled = true,
                    backdrop = effectiveBackdrop,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = backgroundBlurEnabled,
                    navigationIcon = {
                        GlassIconButton(
                            onClick = onBack,
                            backdrop = effectiveBackdrop
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                contentDescription = "返回",
                                modifier = Modifier.size(28.dp),
                                tint = MiuixTheme.colorScheme.onSurface
                            )
                        }
                    }
                )
            } else {
                GlassTopAppBar(
                    title = title,
                    backdrop = effectiveBackdrop,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = backgroundBlurEnabled
                )
            }
        }
    ) { innerPadding ->
        val pagePadding = remember(innerPadding, outerPadding) {
            object : PaddingValues {
                override fun calculateTopPadding(): Dp = innerPadding.calculateTopPadding()

                override fun calculateBottomPadding(): Dp =
                    maxOf(innerPadding.calculateBottomPadding(), outerPadding.calculateBottomPadding())

                override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
                    maxOf(
                        innerPadding.calculateLeftPadding(layoutDirection),
                        outerPadding.calculateLeftPadding(layoutDirection)
                    )

                override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
                    maxOf(
                        innerPadding.calculateRightPadding(layoutDirection),
                        outerPadding.calculateRightPadding(layoutDirection)
                    )
            }
        }
        AtmosphericBackground(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (backgroundBlurEnabled) Modifier.layerBackdrop(routeBackdrop) else Modifier
                )
        ) {
            content(pagePadding, effectiveBackdrop, scrollBehavior)
        }
    }
}

@Composable
fun SettingsScreen(
    outerPadding: PaddingValues,
    onNavigate: (AppRoute) -> Unit
) {
    SettingsRoutePage(
        title = "设置",
        outerPadding = outerPadding
    ) { pagePadding, _, scrollBehavior ->
        SettingsRootPage(
            contentPadding = pagePadding,
            scrollBehavior = scrollBehavior,
            onNavigate = onNavigate
        )
    }
}

@Composable
fun SettingsEngineScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    SettingsRoutePage(
        title = "引擎",
        outerPadding = outerPadding,
        onBack = onBack
    ) { pagePadding, _, scrollBehavior ->
        EngineDetailPage(
            contentPadding = pagePadding,
            scrollBehavior = scrollBehavior,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
fun SettingsAppearanceScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit
) {
    SettingsRoutePage(
        title = "外观",
        outerPadding = outerPadding,
        onBack = onBack
    ) { pagePadding, routeBackdrop, scrollBehavior ->
        AppearancePage(
            contentPadding = pagePadding,
            backdrop = routeBackdrop,
            scrollBehavior = scrollBehavior
        )
    }
}

@Composable
fun SettingsApiKeyScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit
) {
    SettingsRoutePage(
        title = "图源",
        outerPadding = outerPadding,
        onBack = onBack
    ) { pagePadding, routeBackdrop, scrollBehavior ->
        ApiKeyPage(
            contentPadding = pagePadding,
            backdrop = routeBackdrop,
            scrollBehavior = scrollBehavior
        )
    }
}

@Composable
fun SettingsBackupScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    SettingsRoutePage(
        title = "备份与恢复",
        outerPadding = outerPadding,
        onBack = onBack
    ) { pagePadding, routeBackdrop, scrollBehavior ->
        BackupPage(
            contentPadding = pagePadding,
            backdrop = routeBackdrop,
            scrollBehavior = scrollBehavior,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
fun SettingsAboutScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit
) {
    SettingsRoutePage(
        title = "关于",
        outerPadding = outerPadding,
        onBack = onBack
    ) { pagePadding, _, scrollBehavior ->
        AboutPage(
            contentPadding = pagePadding,
            scrollBehavior = scrollBehavior
        )
    }
}

@Composable
private fun SettingsRootPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onNavigate: (AppRoute) -> Unit
) {
    val config by AeroLocRepository.config.collectAsState()
    val locateOnStartEnabled by AeroLocRepository.locateOnStartEnabled.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Anti-correction switches stay on the top-level settings page
        SectionGroup(
            title = "系统级反纠偏",
            footer = "仅在系统层按调用方包名过滤，不注入目标应用。"
        ) {
            SwitchPreference(
                title = "基站定位反纠偏",
                summary = "拦截基站广播",
                checked = config.blockCellInfo,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockCellInfo = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Router) }
            )
            SwitchPreference(
                title = "Wi-Fi 扫描与连接过滤",
                summary = "防止通过周边或当前路由器 BSSID 反推真实位置",
                checked = config.blockWifiScan,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockWifiScan = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Wlan) }
            )
            SwitchPreference(
                title = "GNSS / NMEA / 卫星状态过滤",
                summary = "防止原始坐标与真实星历泄露",
                checked = config.blockNmea,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(blockNmea = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Satellite) }
            )
            SwitchPreference(
                title = "拟真 GNSS 微扰动",
                summary = "叠加 ±1.5m 自然漂移，避免坐标完全静止触发风控",
                checked = config.jitterEnabled,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(jitterEnabled = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Activity) }
            )
            SwitchPreference(
                title = "融合定位穿透 (GMS / 系统 NLP)",
                summary = "同步伪装 GMS 与系统网络定位数据",
                checked = config.spoofSystemNlp,
                onCheckedChange = { checked ->
                    AeroLocRepository.updateConfig { it.copy(spoofSystemNlp = checked) }
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Data) }
            )
        }

        // 2. Startup behavior
        SectionGroup(title = "启动行为") {
            SwitchPreference(
                title = "启动时定位",
                summary = "打开 AeroLoc 时自动获取一次真实位置并更新当前坐标",
                checked = locateOnStartEnabled,
                onCheckedChange = { checked ->
                    AeroLocRepository.setLocateOnStartEnabled(checked)
                },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Location) }
            )
        }

        // 3. Secondary page entries in the required order
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp)
        ) {
            ArrowPreference(
                title = "引擎",
                summary = "XposedService 状态、运行中的 Hook 进程、热重载与生效作用域",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Processor) },
                onClick = { onNavigate(AppRoute.SettingsEngine) }
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp)
        ) {
            ArrowPreference(
                title = "外观",
                summary = "主题模式、Monet 动态取色、调色板风格与颜色规范",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Theme) },
                onClick = { onNavigate(AppRoute.SettingsAppearance) }
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp)
        ) {
            ArrowPreference(
                title = "图源",
                summary = "地图图源、默认搜索源与自定义 API Key",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Key) },
                onClick = { onNavigate(AppRoute.SettingsApiKey) }
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp)
        ) {
            ArrowPreference(
                title = "备份与恢复",
                summary = "导出或导入配置，支持 JSON 文件与剪贴板",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Data) },
                onClick = { onNavigate(AppRoute.SettingsBackup) }
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            insideMargin = PaddingValues(0.dp)
        ) {
            ArrowPreference(
                title = "关于",
                summary = "版本信息、致谢与项目链接",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Info) },
                onClick = { onNavigate(AppRoute.SettingsAbout) }
            )
        }
    }
}

@Composable
private fun EngineDetailPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onShowMessage: (String) -> Unit
) {
    val isDark = LocalAeroLocDark.current
    val status by AeroLocRepository.engineStatus.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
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
                    style = tabularCompactStyle(),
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
                style = tabularCompactStyle(),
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
                    summary = "激活模块并重启系统后，此处将显示 system 与 com.android.phone。",
                    leading = { SettingsItemIcon(MiuixIcons.Symbol.Info) }
                )
            } else {
                status.runningTargets.forEach { target ->
                    AeroListItem(
                        title = target.processName,
                        titleColor = MiuixTheme.colorScheme.onSurface,
                        leading = { SettingsItemIcon(MiuixIcons.Symbol.Processor) },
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

        // 3. Active Scope Only
        SectionGroup(title = "生效作用域") {
            AeroListItem(
                title = "当前生效作用域",
                summary = if (status.scope.isEmpty()) "未获取到作用域" else status.scope.joinToString(", "),
                summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                leading = { SettingsItemIcon(MiuixIcons.Symbol.Pin) }
            )
        }
    }
}

private fun paletteStyleLabel(style: ThemePaletteStyle): String = when (style) {
    ThemePaletteStyle.TonalSpot -> "默认 (TonalSpot)"
    ThemePaletteStyle.Neutral -> "柔和 (Neutral)"
    ThemePaletteStyle.Vibrant -> "鲜艳 (Vibrant)"
    ThemePaletteStyle.Expressive -> "表现力 (Expressive)"
    ThemePaletteStyle.Rainbow -> "彩虹 (Rainbow)"
    ThemePaletteStyle.FruitSalad -> "果味 (FruitSalad)"
    ThemePaletteStyle.Monochrome -> "单色 (Monochrome)"
    ThemePaletteStyle.Fidelity -> "还原 (Fidelity)"
    ThemePaletteStyle.Content -> "内容 (Content)"
    ThemePaletteStyle.Cmf -> "CMF (Spec 2026)"
}

private fun colorSpecLabel(spec: ThemeColorSpec): String = when (spec) {
    ThemeColorSpec.Spec2021 -> "Material 2021"
    ThemeColorSpec.Spec2025 -> "Material 2025"
}

@Composable
private fun AppearancePage(
    contentPadding: PaddingValues,
    backdrop: Backdrop?,
    scrollBehavior: ScrollBehavior
) {
    val darkModeOverride by AeroLocRepository.darkModeOverride.collectAsState()
    val monetEnabled by AeroLocRepository.monetEnabled.collectAsState()
    val paletteStyle by AeroLocRepository.themePaletteStyle.collectAsState()
    val colorSpec by AeroLocRepository.themeColorSpec.collectAsState()
    val monospaceEnabled by AeroLocRepository.monospaceFontEnabled.collectAsState()
    val frameRateLimitEnabled by AeroLocRepository.mapFrameRateLimitEnabled.collectAsState()
    val backgroundBlurEnabled by AeroLocRepository.backgroundBlurEnabled.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionGroup(title = "主题") {
            SelectionDropdown(
                title = "主题模式",
                summary = "跟随系统、浅色或深色",
                modifier = Modifier.fillMaxWidth(),
                options = listOf(-1, 0, 1),
                selected = darkModeOverride,
                optionLabel = { mode ->
                    when (mode) {
                        -1 -> "跟随系统"
                        0 -> "浅色"
                        else -> "深色"
                    }
                },
                onSelect = { AeroLocRepository.setDarkModeOverride(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Theme) },
                backdrop = backdrop
            )
        }

        SectionGroup(title = "显示与性能") {
            SwitchPreference(
                title = "帧率限制",
                summary = "开启后地图限制为 60 FPS；关闭则跟随屏幕刷新率（腾讯原生地图受 SDK 影响可能仍限 60）",
                checked = frameRateLimitEnabled,
                onCheckedChange = { AeroLocRepository.setMapFrameRateLimitEnabled(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.ConnectionSpeed) }
            )
            SwitchPreference(
                title = "背景模糊",
                summary = "关闭时不显示抽屉、顶栏、底栏与弹窗的背景模糊效果；腾讯原生地图不参与模糊背景采样",
                checked = backgroundBlurEnabled,
                onCheckedChange = { AeroLocRepository.setBackgroundBlurEnabled(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Layers) }
            )
        }

        SectionGroup(
            title = "动态配色",
            footer = "开启后使用系统壁纸颜色（Monet）生成 Miuix 配色；调色板风格与颜色规范仅对动态取色生效。Material 2025 仅支持 TonalSpot、Neutral、Vibrant 与 Expressive，其他风格会自动降级为 Material 2021。"
        ) {
            SwitchPreference(
                title = "Monet 动态取色",
                summary = "根据系统壁纸动态生成主题配色",
                checked = monetEnabled,
                onCheckedChange = { AeroLocRepository.setMonetEnabled(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Wallpaper) }
            )
            SelectionDropdown(
                title = "调色板风格",
                summary = "动态取色使用的 Material 调色板",
                modifier = Modifier.fillMaxWidth(),
                options = ThemePaletteStyle.entries,
                selected = paletteStyle,
                optionLabel = { paletteStyleLabel(it) },
                onSelect = { AeroLocRepository.setThemePaletteStyle(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Theme) },
                backdrop = backdrop
            )
            SelectionDropdown(
                title = "颜色规范",
                summary = "动态取色使用的 Material 颜色规范版本",
                modifier = Modifier.fillMaxWidth(),
                options = ThemeColorSpec.entries,
                selected = colorSpec,
                optionLabel = { colorSpecLabel(it) },
                onSelect = { AeroLocRepository.setThemeColorSpec(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Tune) },
                backdrop = backdrop
            )
        }

        SectionGroup(title = "字体") {
            SwitchPreference(
                title = "使用等宽字体",
                summary = "在坐标、速度、进度、版本与包名等数字/技术信息处使用系统等宽字体",
                checked = monospaceEnabled,
                onCheckedChange = { AeroLocRepository.setMonospaceFontEnabled(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Keyboard) }
            )
        }
    }
}

@Composable
private fun ApiKeyField(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsItemIcon(MiuixIcons.Symbol.Key)
            Text(
                text = title,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontWeight = FontWeight.Medium
            )
        }
        AeroTextField(
            modifier = Modifier.fillMaxWidth(),
            value = value,
            onValueChange = onValueChange,
            label = label
        )
    }
}

@Composable
private fun ApiKeyPage(
    contentPadding: PaddingValues,
    backdrop: Backdrop?,
    scrollBehavior: ScrollBehavior
) {
    val scrollState = rememberScrollState()
    val tileProvider by AeroLocRepository.tileProvider.collectAsState()
    val defaultSearchProvider by AeroLocRepository.defaultSearchProvider.collectAsState()
    val amapApiKey by AeroLocRepository.amapApiKey.collectAsState()
    val tencentApiKey by AeroLocRepository.tencentApiKey.collectAsState()
    val tencentMapSdkKey by AeroLocRepository.tencentMapSdkKey.collectAsState()

    var amapKeyDraft by remember { mutableStateOf(amapApiKey) }
    var tencentKeyDraft by remember { mutableStateOf(tencentApiKey) }
    var tencentSdkKeyDraft by remember { mutableStateOf(tencentMapSdkKey) }

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionGroup(
            title = "地图与搜索源",
            footer = "地图图源在此统一配置，作用于定位页与轨迹页。"
        ) {
            SelectionDropdown(
                title = "地图图源",
                summary = "定位页与轨迹页的底图来源",
                modifier = Modifier.fillMaxWidth(),
                options = TileProvider.entries,
                selected = tileProvider,
                optionLabel = { it.label },
                onSelect = { AeroLocRepository.setTileProvider(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.MapAlbum) },
                backdrop = backdrop
            )
            SelectionDropdown(
                title = "默认搜索源",
                modifier = Modifier.fillMaxWidth(),
                options = SearchProvider.entries.toList(),
                selected = defaultSearchProvider,
                optionLabel = { it.label },
                onSelect = { AeroLocRepository.setDefaultSearchProvider(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Search) },
                backdrop = backdrop
            )
        }

        SectionGroup(
            title = "自定义 API Key",
            footer = "Key 仅保存在本机。百度地图底图无需 Key；腾讯地图底图优先使用 Android 地图 SDK Key（不启用导航 SDK 时无需绑定包名与 SHA1），留空则回退腾讯瓦片地图。搜索使用 WebService Key。"
        ) {
            ApiKeyField(
                title = "高德地图 Key",
                value = amapKeyDraft,
                onValueChange = { value ->
                    amapKeyDraft = value
                    AeroLocRepository.setAmapApiKey(value)
                },
                label = "输入高德地图 Key"
            )
            ApiKeyField(
                title = "腾讯地图搜索 Key",
                value = tencentKeyDraft,
                onValueChange = { value ->
                    tencentKeyDraft = value
                    AeroLocRepository.setTencentApiKey(value)
                },
                label = "输入腾讯地图搜索 Key"
            )
            ApiKeyField(
                title = "腾讯地图 SDK Key",
                value = tencentSdkKeyDraft,
                onValueChange = { value ->
                    tencentSdkKeyDraft = value
                    AeroLocRepository.setTencentMapSdkKey(value)
                },
                label = "输入腾讯地图 SDK Key（留空用瓦片）"
            )
        }
    }
}

private data class PendingBackupImport(
    val backup: ConfigBackup,
    val scopes: BackupScopeSelection,
    val sourceLabel: String,
    val notes: List<String>
)

private fun readBackupTextLimited(input: InputStream, maxChars: Int): String {
    input.reader(StandardCharsets.UTF_8).use { reader ->
        val buffer = CharArray(8192)
        val builder = StringBuilder()
        while (builder.length <= maxChars) {
            val count = reader.read(buffer, 0, minOf(buffer.size, maxChars + 1 - builder.length))
            if (count < 0) break
            builder.append(buffer, 0, count)
        }
        require(builder.length <= maxChars) { "备份文件过大" }
        return builder.toString()
    }
}

private fun backupScopeNames(scopes: BackupScopeSelection): List<String> = buildList {
    if (scopes.favorites) add("收藏")
    if (scopes.apiKeys) add("图源 Key")
    if (scopes.settings) add("设置")
}

@Composable
private fun BackupPage(
    contentPadding: PaddingValues,
    backdrop: Backdrop?,
    scrollBehavior: ScrollBehavior,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val backgroundBlurEnabled = LocalBackgroundBlurEnabled.current
    val scrollState = rememberScrollState()

    var scopes by remember { mutableStateOf(BackupScopeSelection.ALL) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<PendingBackupImport?>(null) }

    fun prepareImport(raw: String?, sourceLabel: String) {
        if (!scopes.isAnySelected) {
            onShowMessage("请至少选择一个导入范围")
            return
        }
        if (RouteSimulator.state.value.isRunning) {
            onShowMessage("轨迹模拟进行中，请先停止轨迹模拟后再导入配置")
            return
        }
        if (raw.isNullOrBlank()) {
            onShowMessage(if (sourceLabel == "剪贴板") "剪贴板为空或没有文本内容" else "备份文件为空")
            return
        }
        coroutineScope.launch {
            val decoded = withContext(Dispatchers.Default) {
                runCatching { ConfigBackupCodec.decode(raw) }
            }
            decoded.onSuccess { backup ->
                val effective = scopes.intersect(backup.availableScopes)
                if (!effective.isAnySelected) {
                    onShowMessage("备份文件中不包含当前勾选范围的数据")
                    return@onSuccess
                }
                val notes = mutableListOf<String>()
                val missingFromFile = scopes.copy(
                    favorites = scopes.favorites && backup.favorites == null,
                    apiKeys = scopes.apiKeys && backup.apiKeys == null,
                    settings = scopes.settings && backup.settings == null
                )
                val fileOnlyUnselected = backup.availableScopes.copy(
                    favorites = backup.favorites != null && !scopes.favorites,
                    apiKeys = backup.apiKeys != null && !scopes.apiKeys,
                    settings = backup.settings != null && !scopes.settings
                )
                if (missingFromFile.isAnySelected) {
                    notes.add("备份文件不包含「${backupScopeNames(missingFromFile).joinToString("、")}」，将自动跳过")
                }
                if (fileOnlyUnselected.isAnySelected) {
                    notes.add("备份中的「${backupScopeNames(fileOnlyUnselected).joinToString("、")}」未勾选，本次不会导入")
                }
                pendingImport = PendingBackupImport(backup, effective, sourceLabel, notes)
            }.onFailure { err ->
                onShowMessage("导入失败：${err.message ?: "配置格式无效"}")
            }
        }
    }

    val createFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            coroutineScope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: error("无法打开目标文件")
                        output.use { it.write(json.toByteArray(StandardCharsets.UTF_8)) }
                        true
                    }.getOrDefault(false)
                }
                onShowMessage(if (saved) "配置已导出到文件" else "导出失败：无法写入所选文件")
            }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("无法打开所选文件")
                        readBackupTextLimited(input, ConfigBackupCodec.MAX_BACKUP_CHARS)
                    }
                }
                readResult.onSuccess { text ->
                    prepareImport(text, "文件")
                }.onFailure { err ->
                    onShowMessage("读取文件失败：${err.message ?: "无法读取"}")
                }
            }
        }
    }

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionGroup(
            title = "范围选择",
            footer = "同时作用于导出与导入，默认全选；导入时仅覆盖勾选范围的数据。未安装的应用包名与收藏也会原样保留。"
        ) {
            SwitchPreference(
                title = "收藏",
                summary = "收藏地点、收藏应用与路线航点",
                checked = scopes.favorites,
                onCheckedChange = { scopes = scopes.copy(favorites = it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Favorites) }
            )
            SwitchPreference(
                title = "图源 Key",
                summary = "高德、腾讯搜索与腾讯地图 SDK Key",
                checked = scopes.apiKeys,
                onCheckedChange = { scopes = scopes.copy(apiKeys = it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Key) }
            )
            SwitchPreference(
                title = "设置",
                summary = "模拟开关与坐标、分流与独立坐标、反纠偏、外观与界面偏好",
                checked = scopes.settings,
                onCheckedChange = { scopes = scopes.copy(settings = it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Tune) }
            )
        }

        SectionGroup(
            title = "导出配置",
            footer = "导出内容为 JSON 格式。若包含图源 Key 请注意保管，避免泄露到公开环境。"
        ) {
            ArrowPreference(
                title = "导出为 JSON 文件",
                summary = "通过系统文件选择器保存备份文件",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Data) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导出范围")
                    } else {
                        pendingExportJson = AeroLocRepository.exportConfigBackup(scopes)
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                        createFileLauncher.launch("aeroloc-backup-$stamp.json")
                    }
                }
            )
            ArrowPreference(
                title = "复制到剪贴板",
                summary = "将所选范围的配置 JSON 复制到系统剪贴板",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Link) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导出范围")
                    } else {
                        val json = AeroLocRepository.exportConfigBackup(scopes)
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        if (clipboard == null) {
                            onShowMessage("无法访问系统剪贴板")
                        } else {
                            clipboard.setPrimaryClip(ClipData.newPlainText("AeroLoc 配置备份", json))
                            onShowMessage("已复制到剪贴板")
                        }
                    }
                }
            )
        }

        SectionGroup(
            title = "导入配置",
            footer = "支持本功能导出的 JSON 文件或剪贴板 JSON。导入前会列出将覆盖的内容并要求确认；轨迹模拟运行期间不可导入。"
        ) {
            ArrowPreference(
                title = "从 JSON 文件导入",
                summary = "选择之前导出的 .json 备份文件",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.MapAlbum) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导入范围")
                    } else if (RouteSimulator.state.value.isRunning) {
                        onShowMessage("轨迹模拟进行中，请先停止轨迹模拟后再导入配置")
                    } else {
                        openFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                }
            )
            ArrowPreference(
                title = "从剪贴板导入",
                summary = "读取剪贴板中的备份 JSON 并校验",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Refresh) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导入范围")
                    } else {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        val clip = clipboard?.primaryClip
                        if (clip == null || clip.itemCount == 0) {
                            onShowMessage("剪贴板为空")
                        } else {
                            val item = clip.getItemAt(0)
                            val text = item.text?.toString()
                                ?: runCatching { item.coerceToText(context).toString() }.getOrNull()
                            prepareImport(text, "剪贴板")
                        }
                    }
                }
            )
        }
    }

    GlassDialog(
        show = pendingImport != null,
        backdrop = backdrop.takeIf { backgroundBlurEnabled },
        title = "确认导入配置",
        summary = pendingImport?.let { "来源：${it.sourceLabel}备份。导入后将覆盖以下勾选范围的数据：" },
        onDismissRequest = { pendingImport = null }
    ) {
        val pending = pendingImport
        if (pending != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pending.backup.exportedAt > 0L) {
                    val timeText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                        .format(Date(pending.backup.exportedAt))
                    Text(
                        text = "导出时间：$timeText",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                pending.backup.favorites?.takeIf { pending.scopes.favorites }?.let { fav ->
                    Text(
                        text = "• 收藏：收藏地点 ${fav.locations.size} 个、收藏应用 ${fav.apps.size} 个、路线航点 ${fav.waypoints.size} 个",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }
                if (pending.backup.apiKeys != null && pending.scopes.apiKeys) {
                    Text(
                        text = "• 图源 Key：覆盖备份中包含的 API Key（空 Key 将清空对应项）",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }
                if (pending.backup.settings != null && pending.scopes.settings) {
                    Text(
                        text = "• 设置：覆盖模拟开关与坐标、分流应用、独立坐标、反纠偏及外观界面设置",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }
                pending.notes.forEach { note ->
                    Text(
                        text = note,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Text(
                    text = if (pending.scopes.favorites) {
                        "路线航点可在导入后通过轨迹页「撤销」恢复，其余范围请谨慎覆盖。"
                    } else {
                        "导入将直接覆盖本机当前对应设置，请谨慎操作。"
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassDialogButton(
                        modifier = Modifier.weight(1f),
                        onClick = { pendingImport = null }
                    ) {
                        Text("取消", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                        onClick = {
                            if (RouteSimulator.state.value.isRunning) {
                                onShowMessage("轨迹模拟进行中，请先停止轨迹模拟后再导入配置")
                            } else {
                                AeroLocRepository.importConfigBackup(pending.backup, pending.scopes)
                                onShowMessage("已导入所选范围的配置")
                            }
                            pendingImport = null
                        }
                    ) {
                        Text("导入", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior
) {
    val uriHandler = LocalUriHandler.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionGroup(title = "版本") {
            AeroListItem(
                title = "版本",
                summary = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                leading = { SettingsItemIcon(MiuixIcons.Symbol.Info) }
            )
        }

        SectionGroup(title = "致谢") {
            ArrowPreference(
                title = "上游 GitHub 仓库",
                summary = "Tomorisuki2333/AeroLoc",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Link) },
                onClick = { uriHandler.openUri(UPSTREAM_GITHUB_URL) }
            )
            ArrowPreference(
                title = "Miuix",
                summary = "HyperOS 风格 Compose UI、玻璃模糊与导航组件",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Favorites) },
                onClick = { uriHandler.openUri(MIUIX_GITHUB_URL) }
            )
            ArrowPreference(
                title = "libxposed API 102",
                summary = "现代 Xposed API 与热重载基础设施",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Processor) },
                onClick = { uriHandler.openUri(LIBXPOSED_GITHUB_URL) }
            )
            ArrowPreference(
                title = "OpenStreetMap / 瓦片数据",
                summary = "开放地图数据与在线瓦片服务",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.MapAlbum) },
                onClick = { uriHandler.openUri(OPENSTREETMAP_URL) }
            )
        }

        SectionGroup(title = "项目链接") {
            ArrowPreference(
                title = "问题反馈",
                summary = "在 GitHub Issues 中反馈问题",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Feedback1) },
                onClick = { uriHandler.openUri(PROJECT_ISSUES_URL) }
            )
            ArrowPreference(
                title = "源代码",
                summary = "YuleBest/AeroLoc-Fork",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Link) },
                onClick = { uriHandler.openUri(PROJECT_GITHUB_URL) }
            )
        }
    }
}
