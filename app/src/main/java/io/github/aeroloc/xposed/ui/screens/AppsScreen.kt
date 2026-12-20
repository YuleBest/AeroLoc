package io.github.aeroloc.xposed.ui.screens

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.model.AppOverride
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.InstalledAppInfo
import io.github.aeroloc.xposed.ui.components.AeroGlassTextField
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.AeroTextField
import io.github.aeroloc.xposed.ui.components.GroupedCardSegment
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.theme.tabularCompactStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

@Composable
fun AppsScreen(
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    scrollBehavior: ScrollBehavior,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val config by AeroLocRepository.config.collectAsState()

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var isRefreshing by rememberSaveable { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()

    // Persistent per-app coordinate override Dialog state
    var overrideDialogVisible by rememberSaveable { mutableStateOf(false) }
    var editingPkg by rememberSaveable { mutableStateOf("") }
    var editingAppName by rememberSaveable { mutableStateOf("") }
    var latDraft by remember { mutableStateOf("") }
    var lngDraft by remember { mutableStateOf("") }
    var altDraft by remember { mutableStateOf("") }

    // Reload installed apps automatically whenever returning to the app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reloadTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(reloadTrigger) {
        installedApps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val rawApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
            rawApps
                .filter { it.packageName != context.packageName }
                .map { info ->
                    val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    InstalledAppInfo(
                        packageName = info.packageName,
                        appName = pm.getApplicationLabel(info).toString(),
                        isSystem = isSys
                    )
                }
                .sortedWith(
                    compareByDescending<InstalledAppInfo> { config.targetPackages.contains(it.packageName) }
                        .thenBy { it.appName.lowercase(Locale.getDefault()) }
                )
        }
        if (isRefreshing) {
            isRefreshing = false
            onShowMessage("已刷新已安装应用列表")
        }
    }

    val filteredApps = remember(installedApps, searchQuery, showSystemApps, config.targetPackages) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        installedApps
            .filter { app ->
                (showSystemApps || !app.isSystem || config.targetPackages.contains(app.packageName)) &&
                    (q.isEmpty() ||
                        app.appName.lowercase(Locale.getDefault()).contains(q) ||
                        app.packageName.lowercase(Locale.getDefault()).contains(q))
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { config.targetPackages.contains(it.packageName) }
                    .thenBy { it.appName.lowercase(Locale.getDefault()) }
            )
    }

    val listContentPadding = PaddingValues(
        top = contentPadding.calculateTopPadding() + 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 20.dp
    )

    PullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            reloadTrigger++
        },
        modifier = Modifier.fillMaxSize(),
        pullToRefreshState = pullToRefreshState,
        contentPadding = listContentPadding,
        topAppBarScrollBehavior = scrollBehavior,
        refreshTexts = emptyList()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = listContentPadding,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
        // 1. Search, Refresh & System App Toggle
        item(key = "app_filter") {
            SectionGroup(title = "目标应用分流 (${config.targetPackages.size} 已生效)") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AeroTextField(
                        modifier = Modifier.weight(1f),
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "搜索应用名称或包名…"
                    )
                    IconButton(
                        onClick = {
                            isRefreshing = true
                            reloadTrigger++
                        }
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                            contentDescription = "刷新应用列表",
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    }
                }
                SwitchPreference(
                    title = "显示系统应用",
                    checked = showSystemApps,
                    onCheckedChange = { showSystemApps = it }
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        // 2. Installed Apps List Header
        item(key = "apps_list_header") {
            SmallTitle(text = "已安装应用 (${filteredApps.size})")
        }

        if (filteredApps.isEmpty()) {
            item(key = "apps_empty") {
                GroupedCardSegment(
                    isFirst = true,
                    isLast = true,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                ) {
                    AeroListItem(
                        title = "没有匹配的应用",
                        titleColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        } else {
            itemsIndexed(
                items = filteredApps,
                key = { _, app -> app.packageName }
            ) { index, app ->
                val isTargeted = config.targetPackages.contains(app.packageName)
                val override = config.appOverrides[app.packageName]

                GroupedCardSegment(
                    isFirst = index == 0,
                    isLast = index == filteredApps.lastIndex,
                    modifier = Modifier.padding(
                        top = if (index == 0) 4.dp else 0.dp,
                        bottom = if (index == filteredApps.lastIndex) 8.dp else 0.dp
                    )
                ) {
                    AeroListItem(
                        title = app.appName,
                        titleColor = MiuixTheme.colorScheme.onSurface,
                        summaryContent = {
                            Column {
                                Text(
                                    text = app.packageName,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1
                                )
                                if (override != null) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "独立坐标 %.5f, %.5f",
                                            override.latitude,
                                            override.longitude
                                        ),
                                        style = tabularCompactStyle(),
                                        color = MiuixTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingPkg = app.packageName
                                        editingAppName = app.appName
                                        latDraft = String.format(
                                            Locale.US,
                                            "%.6f",
                                            override?.latitude ?: config.latitude
                                        )
                                        lngDraft = String.format(
                                            Locale.US,
                                            "%.6f",
                                            override?.longitude ?: config.longitude
                                        )
                                        altDraft = String.format(
                                            Locale.US,
                                            "%.1f",
                                            override?.altitude ?: config.altitude
                                        )
                                        overrideDialogVisible = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Edit.toImageVector(),
                                        contentDescription = "独立坐标覆盖",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (override != null) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.onSurfaceVariantActions
                                        }
                                    )
                                }
                                Switch(
                                    checked = isTargeted,
                                    onCheckedChange = { checked ->
                                        AeroLocRepository.toggleTargetPackage(app.packageName, checked)
                                    }
                                )
                            }
                        }
                    )
                }
            }
        }
        }
    }

    // Persistent Per-App Coordinate Override Glass Dialog
    GlassDialog(
        show = overrideDialogVisible,
        backdrop = backdrop,
        title = "独立坐标 · $editingAppName",
        summary = "为 $editingPkg 设定专属 WGS-84 坐标（全部留空或清除则跟随全局坐标）。",
        onDismissRequest = { overrideDialogVisible = false }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AeroGlassTextField(
                modifier = Modifier.fillMaxWidth(),
                value = latDraft,
                onValueChange = { latDraft = it },
                label = "纬度 (WGS-84)"
            )
            Spacer(Modifier.height(8.dp))
            AeroGlassTextField(
                modifier = Modifier.fillMaxWidth(),
                value = lngDraft,
                onValueChange = { lngDraft = it },
                label = "经度 (WGS-84)"
            )
            Spacer(Modifier.height(8.dp))
            AeroGlassTextField(
                modifier = Modifier.fillMaxWidth(),
                value = altDraft,
                onValueChange = { altDraft = it },
                label = "海拔 (米)"
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassDialogButton(
                    modifier = Modifier.weight(1f),
                    role = if (config.appOverrides.containsKey(editingPkg)) {
                        GlassDialogButtonRole.Destructive
                    } else {
                        GlassDialogButtonRole.Normal
                    },
                    onClick = {
                        if (config.appOverrides.containsKey(editingPkg)) {
                            AeroLocRepository.removeAppOverride(editingPkg)
                            onShowMessage("已清除 $editingAppName 的独立坐标")
                        }
                        overrideDialogVisible = false
                    }
                ) {
                    Text(
                        text = if (config.appOverrides.containsKey(editingPkg)) "清除覆盖" else "取消",
                        style = MiuixTheme.textStyles.button
                    )
                }
                GlassDialogButton(
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                    onClick = {
                        // All three blank clears override cleanly
                        if (latDraft.isBlank() && lngDraft.isBlank() && altDraft.isBlank()) {
                            AeroLocRepository.removeAppOverride(editingPkg)
                            overrideDialogVisible = false
                            onShowMessage("已清除 $editingAppName 的独立坐标（跟随全局）")
                            return@GlassDialogButton
                        }
                        val lat = CoordValidator.parseFiniteDouble(latDraft)
                        val lng = CoordValidator.parseFiniteDouble(lngDraft)
                        val alt = CoordValidator.parseFiniteDouble(altDraft)
                        if (lat == null || !CoordValidator.isValidLat(lat)) {
                            onShowMessage("请输入有效的纬度 (-90 ~ 90)")
                            return@GlassDialogButton
                        }
                        if (lng == null || !CoordValidator.isValidLng(lng)) {
                            onShowMessage("请输入有效的经度 (-180 ~ 180)")
                            return@GlassDialogButton
                        }
                        if (alt == null || !CoordValidator.isValidAlt(alt)) {
                            onShowMessage("请输入有效的海拔 (-500 ~ 100000 米)")
                            return@GlassDialogButton
                        }
                        AeroLocRepository.setAppOverride(AppOverride(editingPkg, lat, lng, alt))
                        overrideDialogVisible = false
                        onShowMessage("已保存 $editingAppName 的独立坐标")
                    }
                ) {
                    Text("保存覆盖", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}
