package io.github.aeroloc.xposed.ui

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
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
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.ui.components.AeroLocBottomBar
import io.github.aeroloc.xposed.ui.components.AeroLocTab
import io.github.aeroloc.xposed.ui.components.AtmosphericBackground
import io.github.aeroloc.xposed.ui.screens.AppsScreen
import io.github.aeroloc.xposed.ui.screens.LocationScreen
import io.github.aeroloc.xposed.ui.screens.RouteScreen
import io.github.aeroloc.xposed.ui.screens.SettingsPage
import io.github.aeroloc.xposed.ui.screens.SettingsScreen
import io.github.aeroloc.xposed.ui.theme.AeroLocTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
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
    onBack: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            GlassTopAppBar(
                title = title,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                progressiveBlur = true,
                navigationIcon = {
                    if (onBack != null) {
                        GlassIconButton(onClick = onBack) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                contentDescription = "返回",
                                tint = MiuixTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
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
    var selectedTab by rememberSaveable { mutableStateOf(AeroLocTab.LOCATION) }
    var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.ROOT) }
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
        if (tab == AeroLocTab.SETTINGS && selectedTab == AeroLocTab.SETTINGS &&
            settingsPage != SettingsPage.ROOT
        ) {
            settingsPage = SettingsPage.ROOT
        }
        if (tab !in visitedTabs) visitedTabs.add(tab)
        if (tab != selectedTab) {
            selectedTab = tab
            pagerJob?.cancel()
            pagerJob = coroutineScope.launch {
                pagerState.springAnimateToPage(tab.ordinal)
            }
        }
    }

    BackHandler(enabled = selectedTab == AeroLocTab.SETTINGS && settingsPage != SettingsPage.ROOT) {
        settingsPage = SettingsPage.ROOT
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

    AeroLocTheme(
        darkModeOverride = darkModeOverride,
        monetEnabled = monetEnabled,
        paletteStyle = themePaletteStyle,
        colorSpec = themeColorSpec
    ) {
        val pageBackground = MiuixTheme.colorScheme.surface
        val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
        val routeScrollBehavior = MiuixScrollBehavior()
        val appsScrollBehavior = MiuixScrollBehavior()
        val settingsRootScrollBehavior = MiuixScrollBehavior()
        val settingsEngineScrollBehavior = MiuixScrollBehavior()
        val settingsAppearanceScrollBehavior = MiuixScrollBehavior()
        val settingsApiKeyScrollBehavior = MiuixScrollBehavior()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                .imePadding()
        ) {
            Scaffold(
                containerColor = pageBackground,
                bottomBar = {
                    AeroLocBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = selectTab,
                        backdrop = backdrop
                    )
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
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (active) Modifier.layerBackdrop(backdrop) else Modifier)
                        ) {
                            if (tab == AeroLocTab.LOCATION) {
                                AtmosphericBackground(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .layerBackdrop(pageBackdrop)
                                ) {
                                    LocationScreen(
                                        contentPadding = outerPadding,
                                        backdrop = pageBackdrop,
                                        onShowMessage = showMessage
                                    )
                                }
                            } else {
                                val isSettingsTab = tab == AeroLocTab.SETTINGS
                                val settingsScrollBehavior = when (settingsPage) {
                                    SettingsPage.ROOT -> settingsRootScrollBehavior
                                    SettingsPage.ENGINE -> settingsEngineScrollBehavior
                                    SettingsPage.APPEARANCE -> settingsAppearanceScrollBehavior
                                    SettingsPage.API_KEY -> settingsApiKeyScrollBehavior
                                }
                                val scrollBehavior = when (tab) {
                                    AeroLocTab.ROUTE -> routeScrollBehavior
                                    AeroLocTab.APPS -> appsScrollBehavior
                                    else -> settingsScrollBehavior
                                }
                                val title = if (isSettingsTab) settingsPage.title else tab.topBarTitle()
                                TabPageScaffold(
                                    title = title,
                                    backdrop = pageBackdrop,
                                    scrollBehavior = scrollBehavior,
                                    outerPadding = outerPadding,
                                    onBack = if (isSettingsTab && settingsPage != SettingsPage.ROOT) {
                                        { settingsPage = SettingsPage.ROOT }
                                    } else {
                                        null
                                    }
                                ) { pagePadding ->
                                    AtmosphericBackground(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .layerBackdrop(pageBackdrop)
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
                                                onShowMessage = showMessage
                                            )
                                            AeroLocTab.SETTINGS -> SettingsScreen(
                                                page = settingsPage,
                                                contentPadding = pagePadding,
                                                backdrop = pageBackdrop,
                                                scrollBehavior = settingsScrollBehavior,
                                                onNavigate = { settingsPage = it },
                                                onShowMessage = showMessage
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
    }
}
