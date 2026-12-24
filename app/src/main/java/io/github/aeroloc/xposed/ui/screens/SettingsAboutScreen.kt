package io.github.aeroloc.xposed.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.BuildConfig
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.SectionGroup
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.Feedback1
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.MapAlbum
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.preference.ArrowPreference

private const val PROJECT_GITHUB_URL = "https://github.com/YuleBest/AeroLoc-Fork"

private const val PROJECT_ISSUES_URL = "https://github.com/YuleBest/AeroLoc-Fork/issues"

private const val UPSTREAM_GITHUB_URL = "https://github.com/Tomorisuki2333/AeroLoc"

private const val MIUIX_GITHUB_URL = "https://github.com/compose-miuix-ui/miuix"

private const val LIBXPOSED_GITHUB_URL = "https://github.com/libxposed/api"

private const val OPENSTREETMAP_URL = "https://www.openstreetmap.org/"

@Composable
fun SettingsAboutScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit,
) {
    SettingsRoutePage(
        title = "关于",
        outerPadding = outerPadding,
        onBack = onBack,
    ) { pagePadding, _, scrollBehavior ->
        AboutPage(
            contentPadding = pagePadding,
            scrollBehavior = scrollBehavior,
        )
    }
}

@Composable
private fun AboutPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
) {
    val uriHandler = LocalUriHandler.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionGroup(title = "版本") {
            AeroListItem(
                title = "版本",
                summary = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                leading = { SettingsItemIcon(MiuixIcons.Symbol.Info) },
            )
        }

        SectionGroup(title = "致谢") {
            ArrowPreference(
                title = "上游 GitHub 仓库",
                summary = "Tomorisuki2333/AeroLoc",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Link) },
                onClick = { uriHandler.openUri(UPSTREAM_GITHUB_URL) },
            )
            ArrowPreference(
                title = "Miuix",
                summary = "HyperOS 风格 Compose UI、玻璃模糊与导航组件",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Favorites) },
                onClick = { uriHandler.openUri(MIUIX_GITHUB_URL) },
            )
            ArrowPreference(
                title = "libxposed API 102",
                summary = "现代 Xposed API 与热重载基础设施",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Processor) },
                onClick = { uriHandler.openUri(LIBXPOSED_GITHUB_URL) },
            )
            ArrowPreference(
                title = "OpenStreetMap / 瓦片数据",
                summary = "开放地图数据与在线瓦片服务",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.MapAlbum) },
                onClick = { uriHandler.openUri(OPENSTREETMAP_URL) },
            )
        }

        SectionGroup(title = "项目链接") {
            ArrowPreference(
                title = "问题反馈",
                summary = "在 GitHub Issues 中反馈问题",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Feedback1) },
                onClick = { uriHandler.openUri(PROJECT_ISSUES_URL) },
            )
            ArrowPreference(
                title = "源代码",
                summary = "YuleBest/AeroLoc-Fork",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Link) },
                onClick = { uriHandler.openUri(PROJECT_GITHUB_URL) },
            )
        }
    }
}
