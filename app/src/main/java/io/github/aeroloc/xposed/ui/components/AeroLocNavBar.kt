package io.github.aeroloc.xposed.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppData
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.MapAlbum
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector

enum class AeroLocTab(
    val label: String,
    val symbol: VariableSymbol,
) {
    LOCATION("定位", MiuixIcons.Symbol.Location),
    ROUTE("轨迹", MiuixIcons.Symbol.MapAlbum),
    APPS("应用", MiuixIcons.Symbol.AppData),
    SETTINGS("设置", MiuixIcons.Symbol.AppSettings)
}

@Composable
fun AeroLocBottomBar(
    selectedTab: AeroLocTab,
    onSelectTab: (AeroLocTab) -> Unit,
    backdrop: Backdrop? = null,
) {
    val items = remember {
        AeroLocTab.entries.map { tab ->
            GlassNavigationItem(
                icon = tab.symbol.toImageVector(weight = SymbolWeights.Demibold),
                label = tab.label,
                contentDescription = tab.label,
            )
        }
    }
    GlassNavigationBar(
        items = items,
        selectedIndex = selectedTab.ordinal,
        onSelect = { index ->
            AeroLocTab.entries.getOrNull(index)?.let(onSelectTab)
        },
        backdrop = backdrop,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}
