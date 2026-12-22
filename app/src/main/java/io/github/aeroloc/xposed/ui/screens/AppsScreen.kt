package io.github.aeroloc.xposed.ui.screens

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.model.AppOverride
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.InstalledAppInfo
import io.github.aeroloc.xposed.model.PlaceSearchItem
import io.github.aeroloc.xposed.model.PlaceSearchResult
import io.github.aeroloc.xposed.model.PlaceSearcher
import io.github.aeroloc.xposed.ui.components.AeroGlassTextField
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.AeroTextField
import io.github.aeroloc.xposed.ui.components.GroupedCardSegment
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.theme.LocalBackgroundBlurEnabled
import io.github.aeroloc.xposed.ui.theme.tabularCompactStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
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
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppData
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class AppsToolbarActions {
    var enableAll: (() -> Unit)? = null
    var disableAll: (() -> Unit)? = null
    var invertSelection: (() -> Unit)? = null
}

@Composable
fun AppsScreen(
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    scrollBehavior: ScrollBehavior,
    onShowMessage: (String) -> Unit,
    toolbarActions: AppsToolbarActions
) {
    val context = LocalContext.current
    val config by AeroLocRepository.config.collectAsState()
    val favoriteApps by AeroLocRepository.favoriteApps.collectAsState()

    var installedApps by remember {
        mutableStateOf(AeroLocRepository.installedAppsCache.value.orEmpty())
    }
    var appIcons by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var refreshRequest by remember { mutableIntStateOf(0) }
    var refreshByUser by remember { mutableStateOf(false) }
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

    val favorites by AeroLocRepository.favorites.collectAsState()
    val tileProvider by AeroLocRepository.tileProvider.collectAsState()
    val defaultSearchProvider by AeroLocRepository.defaultSearchProvider.collectAsState()
    val amapApiKey by AeroLocRepository.amapApiKey.collectAsState()
    val tencentApiKey by AeroLocRepository.tencentApiKey.collectAsState()
    val scope = rememberCoroutineScope()
    val backgroundBlurEnabled = LocalBackgroundBlurEnabled.current
    val activeSearchSource = PlaceSearcher.resolveSource(
        tileProvider,
        defaultSearchProvider,
        amapApiKey,
        tencentApiKey
    )
    var overrideSearchQuery by remember { mutableStateOf("") }
    var overrideSearching by remember { mutableStateOf(false) }
    var overrideSearchResults by remember { mutableStateOf<List<PlaceSearchItem>>(emptyList()) }

    val performOverrideSearch: () -> Unit = {
        if (!overrideSearching && overrideSearchQuery.isNotBlank()) {
            scope.launch {
                overrideSearching = true
                val source = PlaceSearcher.resolveSource(
                    tileProvider,
                    defaultSearchProvider,
                    amapApiKey,
                    tencentApiKey
                )
                val result = PlaceSearcher.search(
                    query = overrideSearchQuery,
                    source = source,
                    amapKey = amapApiKey,
                    tencentKey = tencentApiKey,
                    nearLat = config.latitude,
                    nearLng = config.longitude
                )
                overrideSearching = false
                when (result) {
                    is PlaceSearchResult.Success -> {
                        overrideSearchResults = result.items
                        if (result.items.isEmpty()) onShowMessage("未找到匹配地点")
                    }
                    is PlaceSearchResult.Error -> {
                        overrideSearchResults = emptyList()
                        onShowMessage(result.message)
                    }
                }
            }
        }
    }

    // First open uses the persisted cache; only explicit refresh rescans installed apps.
    LaunchedEffect(refreshRequest) {
        if (refreshRequest == 0) {
            val cached = AeroLocRepository.installedAppsCache.value
            if (cached != null) {
                installedApps = cached
                appIcons = withContext(Dispatchers.IO) {
                    loadCachedAppIcons(context, cached)
                }
                return@LaunchedEffect
            }
        }
        val previousIcons = appIcons
        val loaded = withContext(Dispatchers.IO) {
            scanInstalledApps(context, previousIcons)
        }
        installedApps = loaded.first
        appIcons = loaded.second
        AeroLocRepository.saveInstalledAppsCache(loaded.first)
        if (refreshByUser) {
            refreshByUser = false
            isRefreshing = false
            onShowMessage("已刷新已安装应用列表")
        }
    }

    val filteredApps = remember(installedApps, searchQuery, showSystemApps, config.targetPackages, favoriteApps) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        installedApps
            .filter { app ->
                (showSystemApps || !app.isSystem || config.targetPackages.contains(app.packageName) ||
                    favoriteApps.contains(app.packageName)) &&
                    (q.isEmpty() ||
                        app.appName.lowercase(Locale.getDefault()).contains(q) ||
                        app.packageName.lowercase(Locale.getDefault()).contains(q))
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { favoriteApps.contains(it.packageName) }
                    .thenByDescending { config.targetPackages.contains(it.packageName) }
                    .thenBy { it.appName.lowercase(Locale.getDefault()) }
            )
    }

    val enabledFilteredCount = filteredApps.count { config.targetPackages.contains(it.packageName) }

    SideEffect {
        toolbarActions.enableAll = {
            val packages = filteredApps.map { it.packageName }.toSet()
            if (packages.isEmpty()) {
                onShowMessage("当前列表没有应用")
            } else {
                val enabledNow = AeroLocRepository.config.value.targetPackages
                val newlyEnabled = packages.count { it !in enabledNow }
                AeroLocRepository.updateConfig { current ->
                    current.copy(targetPackages = current.targetPackages + packages)
                }
                onShowMessage(
                    if (newlyEnabled == 0) "当前列表应用已全部开启" else "已开启 $newlyEnabled 个应用"
                )
            }
        }
        toolbarActions.disableAll = {
            val packages = filteredApps.map { it.packageName }.toSet()
            if (packages.isEmpty()) {
                onShowMessage("当前列表没有应用")
            } else {
                val enabledNow = AeroLocRepository.config.value.targetPackages
                val enabledCount = packages.count { it in enabledNow }
                AeroLocRepository.updateConfig { current ->
                    current.copy(targetPackages = current.targetPackages - packages)
                }
                onShowMessage(
                    if (enabledCount == 0) "当前列表应用已全部关闭" else "已关闭 $enabledCount 个应用"
                )
            }
        }
        toolbarActions.invertSelection = {
            val packages = filteredApps.map { it.packageName }.toSet()
            if (packages.isEmpty()) {
                onShowMessage("当前列表没有应用")
            } else {
                AeroLocRepository.updateConfig { current ->
                    val updated = current.targetPackages.toMutableSet()
                    packages.forEach { pkg ->
                        if (!updated.remove(pkg)) updated.add(pkg)
                    }
                    current.copy(targetPackages = updated)
                }
                onShowMessage("已反选 ${packages.size} 个应用")
            }
        }
    }

    val listContentPadding = PaddingValues(
        top = contentPadding.calculateTopPadding() + 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 20.dp
    )

    PullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            refreshByUser = true
            refreshRequest++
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
                            refreshByUser = true
                            refreshRequest++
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
            SmallTitle(text = "已启用 $enabledFilteredCount / ${filteredApps.size} 个应用")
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
                val isFavorite = favoriteApps.contains(app.packageName)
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
                        leading = {
                            AppListIcon(
                                icon = appIcons[app.packageName],
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        },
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
                                        AeroLocRepository.toggleFavoriteApp(app.packageName)
                                        onShowMessage(
                                            if (isFavorite) {
                                                "已取消收藏 ${app.appName}"
                                            } else {
                                                "已收藏 ${app.appName}"
                                            }
                                        )
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) {
                                            MiuixIcons.Symbol.FavoritesFill.toImageVector()
                                        } else {
                                            MiuixIcons.Symbol.Favorites.toImageVector()
                                        },
                                        contentDescription = if (isFavorite) "取消收藏应用" else "收藏应用",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (isFavorite) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.onSurfaceVariantActions
                                        }
                                    )
                                }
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
                                        overrideSearchQuery = ""
                                        overrideSearchResults = emptyList()
                                        overrideSearching = false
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
        backdrop = backdrop.takeIf { backgroundBlurEnabled },
        title = "独立坐标 · $editingAppName",
        summary = "为 $editingPkg 设定专属 WGS-84 坐标（全部留空或清除则跟随全局坐标）。",
        onDismissRequest = { overrideDialogVisible = false }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            if (favorites.isNotEmpty()) {
                Text(
                    text = "收藏地点",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    favorites.forEach { fav ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    latDraft = String.format(Locale.US, "%.6f", fav.latitude)
                                    lngDraft = String.format(Locale.US, "%.6f", fav.longitude)
                                    altDraft = String.format(Locale.US, "%.1f", fav.altitude)
                                    overrideSearchQuery = ""
                                    overrideSearchResults = emptyList()
                                    onShowMessage("已选择收藏地点: ${fav.name.take(24)}")
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Favorites.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MiuixTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = fav.name,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            val canOverrideSearch = !overrideSearching && overrideSearchQuery.isNotBlank()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AeroGlassTextField(
                    modifier = Modifier.weight(1f),
                    value = overrideSearchQuery,
                    onValueChange = { overrideSearchQuery = it },
                    label = "搜索地点 (${activeSearchSource.label})"
                )
                GlassIconButton(
                    onClick = { if (canOverrideSearch) performOverrideSearch() },
                    backdrop = backdrop.takeIf { backgroundBlurEnabled },
                    size = 48.dp
                ) {
                    if (overrideSearching) {
                        InfiniteProgressIndicator(
                            color = MiuixTheme.colorScheme.primary,
                            size = 20.dp
                        )
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                            contentDescription = "搜索地点",
                            modifier = Modifier.size(22.dp),
                            tint = if (canOverrideSearch) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantActions
                            }
                        )
                    }
                }
            }

            if (overrideSearchResults.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    overrideSearchResults.take(4).forEach { result ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainer)
                                .clickable {
                                    latDraft = String.format(Locale.US, "%.6f", result.lat)
                                    lngDraft = String.format(Locale.US, "%.6f", result.lng)
                                    if (altDraft.isBlank()) {
                                        altDraft = String.format(Locale.US, "%.1f", config.altitude)
                                    }
                                    overrideSearchQuery = result.displayName
                                    overrideSearchResults = emptyList()
                                    onShowMessage("已选择地点: ${result.displayName.take(24)}")
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MiuixTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = result.displayName,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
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

private const val APP_ICON_CACHE_DIR = "app_icons"
private const val APP_ICON_CACHE_PX = 128

private fun appIconCacheDir(context: Context): File =
    File(context.cacheDir, APP_ICON_CACHE_DIR).apply { mkdirs() }

private fun appIconCacheFile(context: Context, packageName: String): File =
    File(appIconCacheDir(context), "$packageName.png")

private fun readCachedAppIcon(context: Context, packageName: String): ImageBitmap? =
    runCatching {
        val file = appIconCacheFile(context, packageName)
        if (!file.isFile) null else BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    }.getOrNull()

private fun writeCachedAppIcon(context: Context, packageName: String, bitmap: Bitmap) {
    runCatching {
        FileOutputStream(appIconCacheFile(context, packageName)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}

private fun loadCachedAppIcons(context: Context, apps: List<InstalledAppInfo>): Map<String, ImageBitmap> {
    val icons = HashMap<String, ImageBitmap>(apps.size)
    val pm = context.packageManager
    apps.forEach { app ->
        val icon = readCachedAppIcon(context, app.packageName) ?: runCatching {
            val bitmap = pm.getApplicationIcon(app.packageName)
                .toBitmap(width = APP_ICON_CACHE_PX, height = APP_ICON_CACHE_PX)
            writeCachedAppIcon(context, app.packageName, bitmap)
            bitmap.asImageBitmap()
        }.getOrNull()
        if (icon != null) icons[app.packageName] = icon
    }
    return icons
}

private fun scanInstalledApps(
    context: Context,
    previousIcons: Map<String, ImageBitmap>
): Pair<List<InstalledAppInfo>, Map<String, ImageBitmap>> {
    val pm = context.packageManager
    val rawApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
    } else {
        @Suppress("DEPRECATION")
        pm.getInstalledApplications(0)
    }
    val icons = HashMap<String, ImageBitmap>(rawApps.size)
    val apps = ArrayList<InstalledAppInfo>(rawApps.size)
    val seenPackages = HashSet<String>(rawApps.size)
    rawApps.forEach { info ->
        val pkg = info.packageName
        if (pkg == context.packageName) return@forEach
        val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val appName = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(pkg)
        val icon = runCatching {
            val bitmap = pm.getApplicationIcon(info)
                .toBitmap(width = APP_ICON_CACHE_PX, height = APP_ICON_CACHE_PX)
            writeCachedAppIcon(context, pkg, bitmap)
            bitmap.asImageBitmap()
        }.getOrNull() ?: previousIcons[pkg] ?: readCachedAppIcon(context, pkg)
        if (icon != null) icons[pkg] = icon
        seenPackages.add(pkg)
        apps.add(InstalledAppInfo(pkg, appName, isSys))
    }
    runCatching {
        appIconCacheDir(context).listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".png") &&
                file.name.removeSuffix(".png") !in seenPackages
            ) {
                file.delete()
            }
        }
    }
    return apps to icons
}

@Composable
private fun AppListIcon(
    icon: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = modifier
                .size(40.dp)
                .clip(shape)
        )
    } else {
        Box(
            modifier = modifier
                .size(40.dp)
                .clip(shape)
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.AppData.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}
