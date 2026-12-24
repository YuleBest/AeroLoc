package io.github.aeroloc.xposed.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.data.BackupScopeSelection
import io.github.aeroloc.xposed.data.ConfigBackup
import io.github.aeroloc.xposed.data.ConfigBackupCodec
import io.github.aeroloc.xposed.engine.RouteSimulator
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.theme.LocalBackgroundBlurEnabled
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Data
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.MapAlbum
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsBackupScreen(
    outerPadding: PaddingValues,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    SettingsRoutePage(
        title = "备份与恢复",
        outerPadding = outerPadding,
        onBack = onBack,
    ) { pagePadding, routeBackdrop, scrollBehavior ->
        BackupPage(
            contentPadding = pagePadding,
            backdrop = routeBackdrop,
            scrollBehavior = scrollBehavior,
            onShowMessage = onShowMessage,
        )
    }
}

private data class PendingBackupImport(
    val backup: ConfigBackup,
    val scopes: BackupScopeSelection,
    val sourceLabel: String,
    val notes: List<String>
)

private fun readBackupTextLimited(input: InputStream, maxChars: Int): String {
    input.reader(StandardCharsets.UTF_8).use { reader ->
        val buffer = CharArray(8192)
        val builder = StringBuilder()
        while (builder.length <= maxChars) {
            val count = reader.read(buffer, 0, minOf(buffer.size, maxChars + 1 - builder.length))
            if (count < 0) break
            builder.append(buffer, 0, count)
        }
        require(builder.length <= maxChars) { "备份文件过大" }
        return builder.toString()
    }
}

private fun backupScopeNames(scopes: BackupScopeSelection): List<String> = buildList {
    if (scopes.favorites) add("收藏")
    if (scopes.apiKeys) add("图源 Key")
    if (scopes.settings) add("设置")
}

@Composable
private fun BackupPage(
    contentPadding: PaddingValues,
    backdrop: Backdrop?,
    scrollBehavior: ScrollBehavior,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val backgroundBlurEnabled = LocalBackgroundBlurEnabled.current
    val scrollState = rememberScrollState()

    var scopes by remember { mutableStateOf(BackupScopeSelection.ALL) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<PendingBackupImport?>(null) }

    fun prepareImport(raw: String?, sourceLabel: String) {
        if (!scopes.isAnySelected) {
            onShowMessage("请至少选择一个导入范围")
            return
        }
        if (RouteSimulator.state.value.isRunning) {
            onShowMessage("轨迹模拟进行中，请先停止轨迹模拟后再导入配置")
            return
        }
        if (raw.isNullOrBlank()) {
            onShowMessage(if (sourceLabel == "剪贴板") "剪贴板为空或没有文本内容" else "备份文件为空")
            return
        }
        coroutineScope.launch {
            val decoded = withContext(Dispatchers.Default) {
                runCatching { ConfigBackupCodec.decode(raw) }
            }
            decoded.onSuccess { backup ->
                val effective = scopes.intersect(backup.availableScopes)
                if (!effective.isAnySelected) {
                    onShowMessage("备份文件中不包含当前勾选范围的数据")
                    return@onSuccess
                }
                val notes = mutableListOf<String>()
                val missingFromFile = scopes.copy(
                    favorites = scopes.favorites && backup.favorites == null,
                    apiKeys = scopes.apiKeys && backup.apiKeys == null,
                    settings = scopes.settings && backup.settings == null,
                )
                val fileOnlyUnselected = backup.availableScopes.copy(
                    favorites = backup.favorites != null && !scopes.favorites,
                    apiKeys = backup.apiKeys != null && !scopes.apiKeys,
                    settings = backup.settings != null && !scopes.settings,
                )
                if (missingFromFile.isAnySelected) {
                    notes.add("备份文件不包含「${backupScopeNames(missingFromFile).joinToString("、")}」，将自动跳过")
                }
                if (fileOnlyUnselected.isAnySelected) {
                    notes.add("备份中的「${backupScopeNames(fileOnlyUnselected).joinToString("、")}」未勾选，本次不会导入")
                }
                pendingImport = PendingBackupImport(backup, effective, sourceLabel, notes)
            }.onFailure { err ->
                onShowMessage("导入失败：${err.message ?: "配置格式无效"}")
            }
        }
    }

    val createFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            coroutineScope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: error("无法打开目标文件")
                        output.use { it.write(json.toByteArray(StandardCharsets.UTF_8)) }
                        true
                    }.getOrDefault(false)
                }
                onShowMessage(if (saved) "配置已导出到文件" else "导出失败：无法写入所选文件")
            }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("无法打开所选文件")
                        readBackupTextLimited(input, ConfigBackupCodec.MAX_BACKUP_CHARS)
                    }
                }
                readResult.onSuccess { text ->
                    prepareImport(text, "文件")
                }.onFailure { err ->
                    onShowMessage("读取文件失败：${err.message ?: "无法读取"}")
                }
            }
        }
    }

    Column(
        modifier = Modifier.settingsPage(contentPadding, scrollBehavior, scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionGroup(
            title = "范围选择",
            footer = "同时作用于导出与导入，默认全选；导入时仅覆盖勾选范围的数据。未安装的应用包名与收藏也会原样保留。",
        ) {
            SwitchPreference(
                title = "收藏",
                summary = "收藏地点、收藏应用与路线航点",
                checked = scopes.favorites,
                onCheckedChange = { scopes = scopes.copy(favorites = it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Favorites) },
            )
            SwitchPreference(
                title = "图源 Key",
                summary = "高德、腾讯搜索与腾讯地图 SDK Key",
                checked = scopes.apiKeys,
                onCheckedChange = { scopes = scopes.copy(apiKeys = it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Key) },
            )
            SwitchPreference(
                title = "设置",
                summary = "模拟开关与坐标、分流与独立坐标、反纠偏、外观与界面偏好",
                checked = scopes.settings,
                onCheckedChange = { scopes = scopes.copy(settings = it) },
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Tune) },
            )
        }

        SectionGroup(
            title = "导出配置",
            footer = "导出内容为 JSON 格式。若包含图源 Key 请注意保管，避免泄露到公开环境。",
        ) {
            ArrowPreference(
                title = "导出为 JSON 文件",
                summary = "通过系统文件选择器保存备份文件",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Data) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导出范围")
                    } else {
                        pendingExportJson = AeroLocRepository.exportConfigBackup(scopes)
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                        createFileLauncher.launch("aeroloc-backup-$stamp.json")
                    }
                },
            )
            ArrowPreference(
                title = "复制到剪贴板",
                summary = "将所选范围的配置 JSON 复制到系统剪贴板",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Link) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导出范围")
                    } else {
                        val json = AeroLocRepository.exportConfigBackup(scopes)
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        if (clipboard == null) {
                            onShowMessage("无法访问系统剪贴板")
                        } else {
                            clipboard.setPrimaryClip(ClipData.newPlainText("AeroLoc 配置备份", json))
                            onShowMessage("已复制到剪贴板")
                        }
                    }
                },
            )
        }

        SectionGroup(
            title = "导入配置",
            footer = "支持本功能导出的 JSON 文件或剪贴板 JSON。导入前会列出将覆盖的内容并要求确认；轨迹模拟运行期间不可导入。",
        ) {
            ArrowPreference(
                title = "从 JSON 文件导入",
                summary = "选择之前导出的 .json 备份文件",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.MapAlbum) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导入范围")
                    } else if (RouteSimulator.state.value.isRunning) {
                        onShowMessage("轨迹模拟进行中，请先停止轨迹模拟后再导入配置")
                    } else {
                        openFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                },
            )
            ArrowPreference(
                title = "从剪贴板导入",
                summary = "读取剪贴板中的备份 JSON 并校验",
                startAction = { SettingsItemIcon(MiuixIcons.Symbol.Refresh) },
                onClick = {
                    if (!scopes.isAnySelected) {
                        onShowMessage("请至少选择一个导入范围")
                    } else {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        val clip = clipboard?.primaryClip
                        if (clip == null || clip.itemCount == 0) {
                            onShowMessage("剪贴板为空")
                        } else {
                            val item = clip.getItemAt(0)
                            val text = item.text?.toString()
                                ?: runCatching { item.coerceToText(context).toString() }.getOrNull()
                            prepareImport(text, "剪贴板")
                        }
                    }
                },
            )
        }
    }

    GlassDialog(
        show = pendingImport != null,
        backdrop = backdrop.takeIf { backgroundBlurEnabled },
        title = "确认导入配置",
        summary = pendingImport?.let { "来源：${it.sourceLabel}备份。导入后将覆盖以下勾选范围的数据：" },
        onDismissRequest = { pendingImport = null },
    ) {
        val pending = pendingImport
        if (pending != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (pending.backup.exportedAt > 0L) {
                    val timeText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                        .format(Date(pending.backup.exportedAt))
                    Text(
                        text = "导出时间：$timeText",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                pending.backup.favorites?.takeIf { pending.scopes.favorites }?.let { fav ->
                    Text(
                        text = "• 收藏：收藏地点 ${fav.locations.size} 个、收藏应用 ${fav.apps.size} 个、路线航点 ${fav.waypoints.size} 个",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                if (pending.backup.apiKeys != null && pending.scopes.apiKeys) {
                    Text(
                        text = "• 图源 Key：覆盖备份中包含的 API Key（空 Key 将清空对应项）",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                if (pending.backup.settings != null && pending.scopes.settings) {
                    Text(
                        text = "• 设置：覆盖模拟开关与坐标、分流应用、独立坐标、反纠偏及外观界面设置",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                pending.notes.forEach { note ->
                    Text(
                        text = note,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Text(
                    text = if (pending.scopes.favorites) {
                        "路线航点可在导入后通过轨迹页「撤销」恢复，其余范围请谨慎覆盖。"
                    } else {
                        "导入将直接覆盖本机当前对应设置，请谨慎操作。"
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassDialogButton(
                        modifier = Modifier.weight(1f),
                        onClick = { pendingImport = null },
                    ) {
                        Text("取消", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                        onClick = {
                            if (RouteSimulator.state.value.isRunning) {
                                onShowMessage("轨迹模拟进行中，请先停止轨迹模拟后再导入配置")
                            } else {
                                AeroLocRepository.importConfigBackup(pending.backup, pending.scopes)
                                onShowMessage("已导入所选范围的配置")
                            }
                            pendingImport = null
                        },
                    ) {
                        Text("导入", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}
