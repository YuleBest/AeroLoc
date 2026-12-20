package io.github.aeroloc.xposed.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference

@Composable
fun <T> SelectionDropdown(
    title: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null
) {
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    OverlayDropdownPreference(
        title = title,
        summary = summary,
        items = options.map(optionLabel),
        selectedIndex = selectedIndex,
        onSelectedIndexChange = { index ->
            options.getOrNull(index)?.let(onSelect)
        },
        modifier = modifier
    )
}
