package io.github.aeroloc.xposed.ui.theme

import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

// 外观枚举到用户可见名称的唯一映射，避免多处 when 漂移
internal fun ThemePaletteStyle.label(): String = when (this) {
    ThemePaletteStyle.TonalSpot -> "默认 (TonalSpot)"
    ThemePaletteStyle.Neutral -> "柔和 (Neutral)"
    ThemePaletteStyle.Vibrant -> "鲜艳 (Vibrant)"
    ThemePaletteStyle.Expressive -> "表现力 (Expressive)"
    ThemePaletteStyle.Rainbow -> "彩虹 (Rainbow)"
    ThemePaletteStyle.FruitSalad -> "果味 (FruitSalad)"
    ThemePaletteStyle.Monochrome -> "单色 (Monochrome)"
    ThemePaletteStyle.Fidelity -> "还原 (Fidelity)"
    ThemePaletteStyle.Content -> "内容 (Content)"
    ThemePaletteStyle.Cmf -> "CMF (Spec 2026)"
}

internal fun ThemeColorSpec.label(): String = when (this) {
    ThemeColorSpec.Spec2021 -> "Material 2021"
    ThemeColorSpec.Spec2025 -> "Material 2025"
}
