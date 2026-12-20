package io.github.aeroloc.xposed.ui

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.ui.components.AeroLocBottomBar
import io.github.aeroloc.xposed.ui.components.AeroLocTab
import io.github.aeroloc.xposed.ui.components.AtmosphericBackground
import io.github.aeroloc.xposed.ui.screens.AppsScreen
import io.github.aeroloc.xposed.ui.screens.EngineScreen
import io.github.aeroloc.xposed.ui.screens.LocationScreen
import io.github.aeroloc.xposed.ui.screens.RouteScreen
import io.github.aeroloc.xposed.ui.theme.AeroLocTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
fun AeroLocApp() {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val darkModeOverride by AeroLocRepository.darkModeOverride.collectAsState()
    var selectedTab by rememberSaveable { mutableStateOf(AeroLocTab.LOCATION) }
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

    AeroLocTheme(darkModeOverride = darkModeOverride) {
        val pageBackground = MiuixTheme.colorScheme.surface
        val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
        val routeScrollBehavior = MiuixScrollBehavior()
        val appsScrollBehavior = MiuixScrollBehavior()
        val engineScrollBehavior = MiuixScrollBehavior()
        val selectedScrollBehavior = when (selectedTab) {
            AeroLocTab.ROUTE -> routeScrollBehavior
            AeroLocTab.APPS -> appsScrollBehavior
            AeroLocTab.ENGINE -> engineScrollBehavior
            else -> null
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                .imePadding()
        ) {
            Scaffold(
                containerColor = pageBackground,
                topBar = {
                    if (selectedTab != AeroLocTab.LOCATION) {
                        GlassTopAppBar(
                            title = when (selectedTab) {
                                AeroLocTab.ROUTE -> "轨迹与摇杆"
                                AeroLocTab.APPS -> "目标应用分流"
                                AeroLocTab.ENGINE -> "API 102 引擎"
                                else -> "AeroLoc"
                            },
                            backdrop = backdrop,
                            scrollBehavior = selectedScrollBehavior
                        )
                    }
                },
                bottomBar = {
                    AeroLocBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = selectTab,
                        backdrop = backdrop
                    )
                }
            ) { contentPadding ->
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
                        Box(modifier = Modifier.fillMaxSize()) {
                            AtmosphericBackground(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (active) Modifier.layerBackdrop(backdrop) else Modifier)
                            ) {
                                when (tab) {
                                    AeroLocTab.LOCATION -> LocationScreen(
                                        contentPadding = contentPadding,
                                        backdrop = backdrop,
                                        onShowMessage = showMessage
                                    )
                                    AeroLocTab.ROUTE -> RouteScreen(
                                        contentPadding = contentPadding,
                                        backdrop = backdrop,
                                        scrollBehavior = routeScrollBehavior,
                                        onShowMessage = showMessage
                                    )
                                    AeroLocTab.APPS -> AppsScreen(
                                        contentPadding = contentPadding,
                                        backdrop = backdrop,
                                        scrollBehavior = appsScrollBehavior,
                                        onShowMessage = showMessage
                                    )
                                    AeroLocTab.ENGINE -> EngineScreen(
                                        contentPadding = contentPadding,
                                        backdrop = backdrop,
                                        scrollBehavior = engineScrollBehavior,
                                        onShowMessage = showMessage
                                    )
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
