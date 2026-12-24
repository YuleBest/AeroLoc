package io.github.aeroloc.xposed.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.ui.components.AtmosphericBackground
import io.github.aeroloc.xposed.ui.theme.LocalBackgroundBlurEnabled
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
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun Modifier.settingsPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    scrollState: ScrollState,
): Modifier = this
    .fillMaxSize()
    .nestedScroll(scrollBehavior.nestedScrollConnection)
    .verticalScroll(scrollState)
    .padding(contentPadding)
    .padding(top = 8.dp, bottom = 20.dp)

@Composable
internal fun SettingsItemIcon(symbol: VariableSymbol, endPadding: Dp = 8.dp) {
    Icon(
        imageVector = remember(symbol) { symbol.toImageVector() },
        contentDescription = null,
        modifier = Modifier
            .padding(end = endPadding)
            .size(22.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
internal fun SettingsRoutePage(
    title: String,
    outerPadding: PaddingValues,
    onBack: (() -> Unit)? = null,
    content: @Composable (PaddingValues, Backdrop?, ScrollBehavior) -> Unit,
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
                            backdrop = effectiveBackdrop,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                contentDescription = "返回",
                                modifier = Modifier.size(28.dp),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
            } else {
                GlassTopAppBar(
                    title = title,
                    backdrop = effectiveBackdrop,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = backgroundBlurEnabled,
                )
            }
        },
    ) { innerPadding ->
        val pagePadding = remember(innerPadding, outerPadding) {
            object : PaddingValues {
                override fun calculateTopPadding(): Dp = innerPadding.calculateTopPadding()

                override fun calculateBottomPadding(): Dp =
                    maxOf(innerPadding.calculateBottomPadding(), outerPadding.calculateBottomPadding())

                override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
                    maxOf(
                        innerPadding.calculateLeftPadding(layoutDirection),
                        outerPadding.calculateLeftPadding(layoutDirection),
                    )

                override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
                    maxOf(
                        innerPadding.calculateRightPadding(layoutDirection),
                        outerPadding.calculateRightPadding(layoutDirection),
                    )
            }
        }
        AtmosphericBackground(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (backgroundBlurEnabled) Modifier.layerBackdrop(routeBackdrop) else Modifier,
                ),
        ) {
            content(pagePadding, effectiveBackdrop, scrollBehavior)
        }
    }
}
