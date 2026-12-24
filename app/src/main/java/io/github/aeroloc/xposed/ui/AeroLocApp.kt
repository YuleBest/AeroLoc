package io.github.aeroloc.xposed.ui

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.ui.components.AeroLocBottomBar
import io.github.aeroloc.xposed.ui.components.AeroLocTab
import io.github.aeroloc.xposed.ui.components.AtmosphericBackground
import io.github.aeroloc.xposed.ui.navigation.AppRoute
import io.github.aeroloc.xposed.ui.screens.AppsScreen
import io.github.aeroloc.xposed.ui.screens.AppsToolbarActions
import io.github.aeroloc.xposed.ui.screens.LocationScreen
import io.github.aeroloc.xposed.ui.screens.RouteScreen
import io.github.aeroloc.xposed.ui.screens.SettingsAboutScreen
import io.github.aeroloc.xposed.ui.screens.SettingsApiKeyScreen
import io.github.aeroloc.xposed.ui.screens.SettingsAppearanceScreen
import io.github.aeroloc.xposed.ui.screens.SettingsBackupScreen
import io.github.aeroloc.xposed.ui.screens.SettingsEngineScreen
import io.github.aeroloc.xposed.ui.screens.SettingsScreen
import io.github.aeroloc.xposed.ui.theme.AeroLocTheme
import io.github.aeroloc.xposed.ui.theme.LocalBackgroundBlurEnabled
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.springAnimateToPage

private fun AeroLocTab.topBarTitle(): String = when (this) {
    AeroLocTab.ROUTE -> "轨迹与摇杆"
    AeroLocTab.APPS -> "目标应用分流"
    AeroLocTab.SETTINGS -> "设置"
    else -> "AeroLoc"
}

@Composable
private fun TabPageScaffold(
    title: String,
    backdrop: Backdrop,
    scrollBehavior: ScrollBehavior,
    outerPadding: PaddingValues,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val backgroundBlurEnabled = LocalBackgroundBlurEnabled.current
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            GlassTopAppBar(
                title = title,
                backdrop = backdrop.takeIf { backgroundBlurEnabled },
                scrollBehavior = scrollBehavior,
                progressiveBlur = backgroundBlurEnabled,
                actions = actions
            )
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
        content(pagePadding)
    }
}

@Composable
fun AeroLocApp() {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val darkModeOverride by AeroLocRepository.darkModeOverride.collectAsState()
    val monetEnabled by AeroLocRepository.monetEnabled.collectAsState()
    val themePaletteStyle by AeroLocRepository.themePaletteStyle.collectAsState()
    val themeColorSpec by AeroLocRepository.themeColorSpec.collectAsState()
    val monospaceFontEnabled by AeroLocRepository.monospaceFontEnabled.collectAsState()
    val backgroundBlurEnabled by AeroLocRepository.backgroundBlurEnabled.collectAsState()
    val tileProvider by AeroLocRepository.tileProvider.collectAsState()
    val tencentMapSdkKey by AeroLocRepository.tencentMapSdkKey.collectAsState()
    val appsToolbarActions = remember { AppsToolbarActions() }
    val appsMoreAnchor = rememberGlassPopupAnchor()
    var appsMoreMenuExpanded by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(AeroLocTab.LOCATION) }
    LaunchedEffect(selectedTab) {
        if (selectedTab != AeroLocTab.APPS) appsMoreMenuExpanded = false
    }
    // Keep every visited tab composed so scroll positions, maps, search state and
    // the installed-app list are preserved across tab switches (no reload on return).
    val visitedTabs = remember { mutableStateListOf(AeroLocTab.LOCATION) }
    LaunchedEffect(selectedTab) {
        if (selectedTab !in visitedTabs) visitedTabs.add(selectedTab)
    }
    val pagerState = rememberPagerState(
        initialPage = selectedTab.ordinal,
        pageCount = { AeroLocTab.entries.size }
    )
    val coroutineScope = rememberCoroutineScope()
    var pagerJob by remember { mutableStateOf<Job?>(null) }
    val selectTab: (AeroLocTab) -> Unit = { tab ->
        if (tab !in visitedTabs) visitedTabs.add(tab)
        if (tab != selectedTab) {
            selectedTab = tab
            pagerJob?.cancel()
            pagerJob = coroutineScope.launch {
                pagerState.springAnimateToPage(tab.ordinal)
            }
        }
    }
    val rootBackStack = rememberNavBackStack<AppRoute>(AppRoute.Main)
    val navigateBack: () -> Unit = {
        if (rootBackStack.size > 1) {
            rootBackStack.removeAt(rootBackStack.lastIndex)
        }
    }

    // Always guard Toast execution onto the Main Looper
    val showMessage: (String) -> Unit = remember(context) {
        { msg ->
            if (Looper.myLooper() == Looper.getMainLooper()) {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } else {
                mainHandler.post {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    CompositionLocalProvider(LocalBackgroundBlurEnabled provides backgroundBlurEnabled) {
        AeroLocTheme(
            darkModeOverride = darkModeOverride,
            monetEnabled = monetEnabled,
            paletteStyle = themePaletteStyle,
            colorSpec = themeColorSpec,
            monospaceFont = monospaceFontEnabled
        ) {
            val pageBackground = MiuixTheme.colorScheme.surface
            val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
            val routeScrollBehavior = MiuixScrollBehavior()
            val appsScrollBehavior = MiuixScrollBehavior()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                .imePadding()
        ) {
            NavDisplay(
                backStack = rootBackStack,
                modifier = Modifier.fillMaxSize(),
                onBack = navigateBack,
                transition = NavTransitions.MiuixDefault,
                effects = NavDisplayEffects(
                    cornerClipRadius = rememberNavSystemCornerRadius(),
                    blockInputDuringTransition = true
                )
            ) {
                entry<AppRoute.Main> {
                    val mainActive = rootBackStack.lastOrNull() == AppRoute.Main
                    Scaffold(
                        containerColor = pageBackground,
                        bottomBar = {
                            Box {
                                AeroLocBottomBar(
                                    selectedTab = selectedTab,
                                    onSelectTab = { tab ->
                                        if (rootBackStack.lastOrNull() == AppRoute.Main) {
                                            selectTab(tab)
                                        }
                                    },
                                    backdrop = if (backgroundBlurEnabled) backdrop else null
                                )
                                if (!mainActive) {
                                    // The bottom navigation sits below secondary pages and must not
                                    // receive touches while a secondary page is on top.
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent(PointerEventPass.Initial)
                                                            .changes
                                                            .forEach { it.consume() }
                                                    }
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    ) { outerPadding ->
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            beyondViewportPageCount = 3,
                            userScrollEnabled = false
                        ) { page ->
                            val tab = AeroLocTab.entries[page]
                            if (tab !in visitedTabs) {
                                Box(modifier = Modifier.fillMaxSize().background(pageBackground))
                            } else {
                                val active = tab == selectedTab
                                val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
                                val nativeMapBypassBlur = tab == AeroLocTab.LOCATION &&
                                    tileProvider == TileProvider.TENCENT_STANDARD &&
                                    tencentMapSdkKey.isNotBlank()
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (active && backgroundBlurEnabled && !nativeMapBypassBlur) {
                                                Modifier.layerBackdrop(backdrop)
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    if (nativeMapBypassBlur && active && backgroundBlurEnabled) {
                                        Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .layerBackdrop(pageBackdrop)
                                                    .background(pageBackground)
                                            )
                                        }
                                    }
                                    if (tab == AeroLocTab.LOCATION) {
                                        AtmosphericBackground(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .then(
                                                    if (backgroundBlurEnabled && !nativeMapBypassBlur) {
                                                        Modifier.layerBackdrop(pageBackdrop)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            LocationScreen(
                                                contentPadding = outerPadding,
                                                backdrop = pageBackdrop,
                                                onShowMessage = showMessage
                                            )
                                        }
                                    } else if (tab == AeroLocTab.SETTINGS) {
                                        SettingsScreen(
                                            outerPadding = outerPadding,
                                            onNavigate = { route ->
                                                if (route !in rootBackStack) rootBackStack.add(route)
                                            }
                                        )
                                    } else {
                                        val scrollBehavior = when (tab) {
                                            AeroLocTab.ROUTE -> routeScrollBehavior
                                            else -> appsScrollBehavior
                                        }
                                        TabPageScaffold(
                                            title = tab.topBarTitle(),
                                            backdrop = pageBackdrop,
                                            scrollBehavior = scrollBehavior,
                                            outerPadding = outerPadding,
                                            actions = {
                                                if (tab == AeroLocTab.APPS) {
                                                    GlassIconButton(
                                                        onClick = {
                                                            appsMoreMenuExpanded = !appsMoreMenuExpanded
                                                        },
                                                        modifier = Modifier.glassPopupAnchor(
                                                            anchor = appsMoreAnchor,
                                                            cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                                            floating = true
                                                        )
                                                    ) {
                                                        Icon(
                                                            imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                                            contentDescription = "更多操作",
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .glassPopupAnchorContent(appsMoreAnchor)
                                                        )
                                                    }
                                                }
                                            }
                                        ) { pagePadding ->
                                            AtmosphericBackground(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .then(
                                                        if (backgroundBlurEnabled) {
                                                            Modifier.layerBackdrop(pageBackdrop)
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                            ) {
                                                when (tab) {
                                                    AeroLocTab.ROUTE -> RouteScreen(
                                                        contentPadding = pagePadding,
                                                        backdrop = pageBackdrop,
                                                        scrollBehavior = routeScrollBehavior,
                                                        onShowMessage = showMessage
                                                    )
                                                    AeroLocTab.APPS -> AppsScreen(
                                                        contentPadding = pagePadding,
                                                        backdrop = pageBackdrop,
                                                        scrollBehavior = appsScrollBehavior,
                                                        onShowMessage = showMessage,
                                                        toolbarActions = appsToolbarActions
                                                    )
                                                    else -> Unit
                                                }
                                            }
                                        }
                                    }
                                    if (!active) {
                                        // Inactive tabs stay alive in the pager, but must not receive touches.
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .pointerInput(Unit) {
                                                    awaitPointerEventScope {
                                                        while (true) {
                                                            awaitPointerEvent(PointerEventPass.Initial)
                                                                .changes
                                                                .forEach { it.consume() }
                                                        }
                                                    }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                entry<AppRoute.SettingsEngine> {
                    SettingsEngineScreen(
                        outerPadding = PaddingValues(0.dp),
                        onBack = navigateBack,
                        onShowMessage = showMessage
                    )
                }
                entry<AppRoute.SettingsAppearance> {
                    SettingsAppearanceScreen(
                        outerPadding = PaddingValues(0.dp),
                        onBack = navigateBack
                    )
                }
                entry<AppRoute.SettingsApiKey> {
                    SettingsApiKeyScreen(
                        outerPadding = PaddingValues(0.dp),
                        onBack = navigateBack
                    )
                }
                entry<AppRoute.SettingsBackup> {
                    SettingsBackupScreen(
                        outerPadding = PaddingValues(0.dp),
                        onBack = navigateBack,
                        onShowMessage = showMessage
                    )
                }
                entry<AppRoute.SettingsAbout> {
                    SettingsAboutScreen(
                        outerPadding = PaddingValues(0.dp),
                        onBack = navigateBack
                    )
                }
            }
            if (selectedTab == AeroLocTab.APPS && rootBackStack.lastOrNull() == AppRoute.Main) {
                GlassIconDropdownMenu(
                    show = appsMoreMenuExpanded,
                    onDismissRequest = { appsMoreMenuExpanded = false },
                    anchor = appsMoreAnchor,
                    anchorContent = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.More.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                    },
                    entries = listOf(
                        DropdownEntry(
                            items = listOf(
                                DropdownItem(
                                    text = "全部开启",
                                    onClick = { appsToolbarActions.enableAll?.invoke() }
                                ),
                                DropdownItem(
                                    text = "全部关闭",
                                    onClick = { appsToolbarActions.disableAll?.invoke() }
                                ),
                                DropdownItem(
                                    text = "反选",
                                    onClick = { appsToolbarActions.invertSelection?.invoke() }
                                )
                            )
                        )
                    ),
                    backdrop = backdrop.takeIf { backgroundBlurEnabled }
                )
            }
        }
    }
    }
}
