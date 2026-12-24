package io.github.aeroloc.xposed.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aeroloc.xposed.BuildConfig
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.AeroPrimaryButton
import io.github.aeroloc.xposed.ui.components.AeroSecondaryButton
import io.github.aeroloc.xposed.ui.components.GlassCard
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.components.StatusPill
import io.github.aeroloc.xposed.ui.theme.AtmosphericTokens
import io.github.aeroloc.xposed.ui.theme.LocalAeroLocDark
import io.github.aeroloc.xposed.ui.theme.tabularCompactStyle
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Cycle
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Pin
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsEngineScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    SettingsRoutePage(
        title = "引擎",
        outerPadding = outerPadding,
        onBack = onBack,
    ) { pagePadding, _, scrollBehavior ->
        EngineDetailPage(
            contentPadding = pagePadding,
            scrollBehavior = scrollBehavior,
            onShowMessage = onShowMessage,
        )
    }
}

@Composable
private fun EngineDetailPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onShowMessage: (String) -> Unit,
) {
    val isDark = LocalAeroLocDark.current
    val status by AeroLocRepository.engineStatus.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Live XposedService API 102 Engine Hero Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            elevated = true,
            contentPadding = 16.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = if (status.connected) "XposedService API ${status.apiVersion}" else "模块未激活",
                    dotColor = if (status.connected) {
                        AtmosphericTokens.statusSuccess(isDark)
                    } else {
                        AtmosphericTokens.statusError(isDark)
                    },
                )
                Text(
                    text = "SELinux ${status.selinuxStatus}",
                    style = tabularCompactStyle(),
                    color = if (status.selinuxStatus.startsWith("Enforcing")) {
                        AtmosphericTokens.statusSuccess(isDark)
                    } else {
                        AtmosphericTokens.statusWarning(isDark)
                    },
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = if (status.connected) {
                    "${status.frameworkName} ${status.frameworkVersion} (${status.frameworkVersionCode})"
                } else {
                    "请在 LSPosed 管理器中启用 AeroLoc 并勾选系统框架 (system)"
                },
                style = MiuixTheme.textStyles.title4,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · 远程配置 ${if (status.hasRemoteCap) "就绪" else "未知"}",
                style = tabularCompactStyle(),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )

            status.lastHotReloadMessage?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "最近热重载: $msg",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary,
                )
            }

            if (!status.syncHealthy || status.lastSyncError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "配置同步异常: ${status.lastSyncError ?: "远程通道不可用"}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = AtmosphericTokens.statusError(isDark),
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!status.connected) {
                    AeroPrimaryButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            AeroLocRepository.retryServiceRegistration()
                            onShowMessage("已重试连接 XposedService")
                        },
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("重试连接服务", maxLines = 1)
                    }
                } else {
                    AeroPrimaryButton(
                        modifier = Modifier.weight(1f),
                        enabled = status.runningTargets.isNotEmpty(),
                        onClick = {
                            AeroLocRepository.triggerHotReloadAll { msg ->
                                onShowMessage(msg)
                            }
                        },
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Cycle.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("全部热重载", maxLines = 1)
                    }
                }

                IconButton(
                    onClick = {
                        if (!status.connected) {
                            AeroLocRepository.retryServiceRegistration()
                        } else {
                            AeroLocRepository.refreshEngineStatus()
                        }
                        onShowMessage("已刷新引擎与进程状态")
                    },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                        contentDescription = "刷新",
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // 2. Live Hooked Targets (getRunningTargets)
        SectionGroup(title = "运行中的 Hook 目标进程 (${status.runningTargets.size})") {
            if (status.runningTargets.isEmpty()) {
                AeroListItem(
                    title = "暂无活跃的框架进程",
                    summary = "激活模块并重启系统后，此处将显示 system 与 com.android.phone。",
                    leading = { SettingsItemIcon(MiuixIcons.Symbol.Info) },
                )
            } else {
                status.runningTargets.forEach { target ->
                    AeroListItem(
                        title = target.processName,
                        titleColor = MiuixTheme.colorScheme.onSurface,
                        leading = { SettingsItemIcon(MiuixIcons.Symbol.Processor) },
                        trailing = {
                            AeroSecondaryButton(
                                onClick = {
                                    AeroLocRepository.triggerHotReload(target) { msg ->
                                        onShowMessage(msg)
                                    }
                                },
                            ) {
                                Text("热重载", maxLines = 1)
                            }
                        },
                    )
                }
            }
        }

        // 3. Active Scope Only
        SectionGroup(title = "生效作用域") {
            AeroListItem(
                title = "当前生效作用域",
                summary = if (status.scope.isEmpty()) "未获取到作用域" else status.scope.joinToString(", "),
                summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                leading = { SettingsItemIcon(MiuixIcons.Symbol.Pin) },
            )
        }
    }
}
