package io.github.aeroloc.xposed.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.components.SelectionDropdown
import io.github.aeroloc.xposed.ui.theme.label
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ConnectionSpeed
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Wallpaper
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
fun SettingsAppearanceScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit,
) {
    SettingsRoutePage(
        title = "外观",
        outerPadding = outerPadding,
        onBack = onBack,
    ) { pagePadding, routeBackdrop, scrollBehavior ->
        AppearancePage(
            contentPadding = pagePadding,
            backdrop = routeBackdrop,
            scrollBehavior = scrollBehavior,
        )
    }
}

@Composable
private fun AppearancePage(
    contentPadding: PaddingValues,
    backdrop: Backdrop?,
    scrollBehavior: ScrollBehavior,
) {
    val darkModeOverride by AeroLocRepository.darkModeOverride.collectAsStateWithLifecycle()
    val monetEnabled by AeroLocRepository.monetEnabled.collectAsStateWithLifecycle()
    val paletteStyle by AeroLocRepository.themePaletteStyle.collectAsStateWithLifecycle()
    val colorSpec by AeroLocRepository.themeColorSpec.collectAsStateWithLifecycle()
    val monospaceEnabled by AeroLocRepository.monospaceFontEnabled.collectAsStateWithLifecycle()
    val frameRateLimitEnabled by AeroLocRepository.mapFrameRateLimitEnabled.collectAsStateWithLifecycle()
    val backgroundBlurEnabled by AeroLocRepository.backgroundBlurEnabled.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                backdrop = backdrop,
            )
        }

        SectionGroup(title = "显示与性能") {
            SwitchPreference(
                title = "帧率限制",
                summary = "开启后将地图区域限制为 60 FPS；关闭则不限制帧率",
                checked = frameRateLimitEnabled,
                onCheckedChange = AeroLocRepository::setMapFrameRateLimitEnabled,
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.ConnectionSpeed) },
            )
            SwitchPreference(
                title = "背景模糊",
                summary = "关闭时不显示抽屉、顶栏、底栏与弹窗的背景模糊效果",
                checked = backgroundBlurEnabled,
                onCheckedChange = AeroLocRepository::setBackgroundBlurEnabled,
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Layers) },
            )
        }

        SectionGroup(
            title = "动态配色",
            footer = "开启后使用系统壁纸颜色（Monet）生成 Miuix 配色；调色板风格与颜色规范仅对动态取色生效。Material 2025 仅支持 TonalSpot、Neutral、Vibrant 与 Expressive，其他风格会自动降级为 Material 2021。",
        ) {
            SwitchPreference(
                title = "Monet 动态取色",
                summary = "根据系统壁纸动态生成主题配色",
                checked = monetEnabled,
                onCheckedChange = AeroLocRepository::setMonetEnabled,
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Wallpaper) },
            )
            SelectionDropdown(
                title = "调色板风格",
                summary = "动态取色使用的 Material 调色板",
                modifier = Modifier.fillMaxWidth(),
                options = ThemePaletteStyle.entries,
                selected = paletteStyle,
                optionLabel = { it.label() },
                onSelect = { AeroLocRepository.setThemePaletteStyle(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Theme) },
                backdrop = backdrop,
            )
            SelectionDropdown(
                title = "颜色规范",
                summary = "动态取色使用的 Material 颜色规范版本",
                modifier = Modifier.fillMaxWidth(),
                options = ThemeColorSpec.entries,
                selected = colorSpec,
                optionLabel = { it.label() },
                onSelect = { AeroLocRepository.setThemeColorSpec(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Tune) },
                backdrop = backdrop,
            )
        }

        SectionGroup(title = "字体") {
            SwitchPreference(
                title = "使用等宽字体",
                summary = "在坐标、速度、进度、版本与包名等数字/技术信息处使用系统等宽字体",
                checked = monospaceEnabled,
                onCheckedChange = AeroLocRepository::setMonospaceFontEnabled,
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Keyboard) },
            )
        }
    }
}
