package io.github.aeroloc.xposed.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Route
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

enum class AeroLocTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LOCATION("定位", Icons.Filled.LocationOn, Icons.Outlined.LocationOn),
    ROUTE("轨迹", Icons.Filled.Route, Icons.Outlined.Route),
    APPS("应用", Icons.Filled.Apps, Icons.Outlined.Apps),
    ENGINE("引擎", Icons.Filled.Memory, Icons.Outlined.Memory)
}

@Composable
fun AeroLocBottomBar(
    selectedTab: AeroLocTab,
    onSelectTab: (AeroLocTab) -> Unit,
    backdrop: Backdrop? = null
) {
    val items = remember {
        AeroLocTab.entries.map { tab ->
            GlassNavigationItem(
                icon = tab.selectedIcon,
                label = tab.label,
                contentDescription = tab.label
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
        modifier = Modifier.padding(horizontal = 24.dp)
    )
}
