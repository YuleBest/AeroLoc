package io.github.aeroloc.xposed.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.model.SearchProvider
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.ui.components.AeroTextField
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.components.SelectionDropdown
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.MapAlbum
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsApiKeyScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit,
) {
    SettingsRoutePage(
        title = "图源",
        outerPadding = outerPadding,
        onBack = onBack,
    ) { pagePadding, routeBackdrop, scrollBehavior ->
        ApiKeyPage(
            contentPadding = pagePadding,
            backdrop = routeBackdrop,
            scrollBehavior = scrollBehavior,
        )
    }
}

@Composable
private fun ApiKeyField(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsItemIcon(MiuixIcons.Symbol.Key)
            Text(
                text = title,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontWeight = FontWeight.Medium,
            )
        }
        AeroTextField(
            modifier = Modifier.fillMaxWidth(),
            value = value,
            onValueChange = onValueChange,
            label = label,
        )
    }
}

@Composable
private fun ApiKeyPage(
    contentPadding: PaddingValues,
    backdrop: Backdrop?,
    scrollBehavior: ScrollBehavior,
) {
    val scrollState = rememberScrollState()
    val tileProvider by AeroLocRepository.tileProvider.collectAsStateWithLifecycle()
    val defaultSearchProvider by AeroLocRepository.defaultSearchProvider.collectAsStateWithLifecycle()
    val amapApiKey by AeroLocRepository.amapApiKey.collectAsStateWithLifecycle()
    val tencentApiKey by AeroLocRepository.tencentApiKey.collectAsStateWithLifecycle()
    val tencentMapSdkKey by AeroLocRepository.tencentMapSdkKey.collectAsStateWithLifecycle()

    var amapKeyDraft by remember { mutableStateOf(amapApiKey) }
    var tencentKeyDraft by remember { mutableStateOf(tencentApiKey) }
    var tencentSdkKeyDraft by remember { mutableStateOf(tencentMapSdkKey) }

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionGroup(
            title = "地图与搜索源",
            footer = "地图图源在此统一配置，作用于定位页与轨迹页。",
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
                backdrop = backdrop,
            )
            SelectionDropdown(
                title = "默认搜索源",
                modifier = Modifier.fillMaxWidth(),
                options = SearchProvider.entries.toList(),
                selected = defaultSearchProvider,
                optionLabel = { it.label },
                onSelect = { AeroLocRepository.setDefaultSearchProvider(it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Search) },
                backdrop = backdrop,
            )
        }

        SectionGroup(
            title = "自定义 API Key",
            footer = "Key 仅保存在本机。百度地图底图无需 Key；腾讯地图底图优先使用 Android 地图 SDK Key（不启用导航 SDK 时无需绑定包名与 SHA1），留空则回退腾讯瓦片地图。搜索使用 WebService Key。",
        ) {
            ApiKeyField(
                title = "高德地图 Key",
                value = amapKeyDraft,
                onValueChange = { value ->
                    amapKeyDraft = value
                    AeroLocRepository.setAmapApiKey(value)
                },
                label = "输入高德地图 Key",
            )
            ApiKeyField(
                title = "腾讯地图搜索 Key",
                value = tencentKeyDraft,
                onValueChange = { value ->
                    tencentKeyDraft = value
                    AeroLocRepository.setTencentApiKey(value)
                },
                label = "输入腾讯地图搜索 Key",
            )
            ApiKeyField(
                title = "腾讯地图 SDK Key",
                value = tencentSdkKeyDraft,
                onValueChange = { value ->
                    tencentSdkKeyDraft = value
                    AeroLocRepository.setTencentMapSdkKey(value)
                },
                label = "输入腾讯地图 SDK Key（留空用瓦片）",
            )
        }
    }
}
