package io.github.aeroloc.xposed.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.aeroloc.xposed.ui.theme.LocalBackgroundBlurEnabled
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference

@Composable
fun <T> SelectionDropdown(
    title: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    startAction: (@Composable () -> Unit)? = null,
    backdrop: Backdrop? = null,
) {
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val labels = options.map(optionLabel)
    val backgroundBlurEnabled = LocalBackgroundBlurEnabled.current
    if (backdrop != null && backgroundBlurEnabled) {
        GlassDropdownPreference(
            title = title,
            summary = summary,
            items = labels,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = { index ->
                options.getOrNull(index)?.let(onSelect)
            },
            backdrop = backdrop,
            startAction = startAction,
            modifier = modifier,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            summary = summary,
            items = labels,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = { index ->
                options.getOrNull(index)?.let(onSelect)
            },
            startAction = startAction,
            modifier = modifier,
        )
    }
}
