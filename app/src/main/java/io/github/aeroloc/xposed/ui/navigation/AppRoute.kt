package io.github.aeroloc.xposed.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Main : AppRoute

    @Serializable
    data object SettingsEngine : AppRoute

    @Serializable
    data object SettingsAppearance : AppRoute

    @Serializable
    data object SettingsApiKey : AppRoute

    @Serializable
    data object SettingsBackup : AppRoute

    @Serializable
    data object SettingsAbout : AppRoute
}
