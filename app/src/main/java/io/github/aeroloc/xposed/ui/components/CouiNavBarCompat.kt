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
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    onSelectTab: (AeroLocTab) -> Unit
) {
    NavigationBar(
        color = MiuixTheme.colorScheme.surface,
        showDivider = true
    ) {
        AeroLocTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                label = tab.label
            )
        }
    }
}
