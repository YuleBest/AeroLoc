package io.github.aeroloc.xposed.ui.screens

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.BuildConfig
import io.github.aeroloc.xposed.data.AeroLocRepository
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
                summary = "开启后将地图区域限制为 60 FPS；关闭则不限制帧率",
                checked = frameRateLimitEnabled,
                onCheckedChange = { AeroLocRepository.setMapFrameRateLimitEnabled(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.ConnectionSpeed) }
            )
            SwitchPreference(
                title = "背景模糊",
                summary = "关闭时不显示抽屉、顶栏、底栏与弹窗的背景模糊效果",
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
