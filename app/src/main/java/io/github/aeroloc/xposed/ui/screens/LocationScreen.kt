package io.github.aeroloc.xposed.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.engine.JoystickOverlayService
import io.github.aeroloc.xposed.model.CoordSystem
import io.github.aeroloc.xposed.model.CoordTransform
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.LatLng
import io.github.aeroloc.xposed.model.PlaceSearchItem
import io.github.aeroloc.xposed.model.PlaceSearchResult
import io.github.aeroloc.xposed.model.PlaceSearcher
import io.github.aeroloc.xposed.model.RealLocationFetcher
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.ui.components.AeroGlassTextField
import io.github.aeroloc.xposed.ui.components.AeroListItem
import io.github.aeroloc.xposed.ui.components.AeroPrimaryButton
import io.github.aeroloc.xposed.ui.components.AeroTextField
import io.github.aeroloc.xposed.ui.components.GlassCard
import io.github.aeroloc.xposed.ui.components.MapPickerWebView
import io.github.aeroloc.xposed.ui.components.MapZoomController
import io.github.aeroloc.xposed.ui.components.SelectionDropdown
import io.github.aeroloc.xposed.ui.components.SectionGroup
import io.github.aeroloc.xposed.ui.components.StatusPill
import io.github.aeroloc.xposed.ui.components.TencentMapView
import io.github.aeroloc.xposed.ui.theme.AtmosphericTokens
import io.github.aeroloc.xposed.ui.theme.LocalAeroLocDark
import io.github.aeroloc.xposed.ui.theme.TabularCompactStyle
import io.github.aeroloc.xposed.ui.theme.TabularDisplayStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale
import kotlin.math.abs

private val SHEET_COLLAPSED_CONTENT_HEIGHT = 92.dp
private val SHEET_MIDDLE_CONTENT_HEIGHT = 226.dp
private val SHEET_MIN_MAP_VISIBLE = 150.dp
private const val SHEET_SNAP_VELOCITY_PX_PER_SEC = 650f

private fun hasLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
}

private fun formatCardinalCoordinates(lat: Double, lng: Double): String {
    val latHem = if (lat >= 0.0) "N" else "S"
    val lngHem = if (lng >= 0.0) "E" else "W"
    return String.format(Locale.US, "%.6f° %s, %.6f° %s", abs(lat), latHem, abs(lng), lngHem)
}

@Composable
fun LocationScreen(
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val isDark = LocalAeroLocDark.current

    val config by AeroLocRepository.config.collectAsState()
    val coordSystem by AeroLocRepository.coordSystem.collectAsState()
    val tileProvider by AeroLocRepository.tileProvider.collectAsState()
    val defaultSearchProvider by AeroLocRepository.defaultSearchProvider.collectAsState()
    val amapApiKey by AeroLocRepository.amapApiKey.collectAsState()
    val tencentApiKey by AeroLocRepository.tencentApiKey.collectAsState()
    val tencentMapSdkKey by AeroLocRepository.tencentMapSdkKey.collectAsState()
    val favorites by AeroLocRepository.favorites.collectAsState()
    val joystickRunning by JoystickOverlayService.isRunning.collectAsState()
    val joystickError by JoystickOverlayService.serviceError.collectAsState()

    // Reconcile overlay service running state safely on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                JoystickOverlayService.reconcileRunningState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(joystickError) {
        joystickError?.let { err ->
            onShowMessage(err)
            JoystickOverlayService.clearError()
        }
    }

    val startJoystickService: (Boolean) -> Unit = { notificationDenied ->
        val result = JoystickOverlayService.start(context)
        result.onSuccess {
            if (notificationDenied) {
                onShowMessage("未授予通知权限，悬浮摇杆已启动（状态栏通知可能不可见）")
            } else {
                onShowMessage("悬浮摇杆已启动")
            }
        }.onFailure { err ->
            onShowMessage("悬浮摇杆启动失败: ${err.message ?: "未知错误"}")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        startJoystickService(!granted)
    }

    val mapZoomController = remember { MapZoomController() }
    var locatingReal by remember { mutableStateOf(false) }

    val performRealLocate: () -> Unit = {
        if (!locatingReal) {
            locatingReal = true
            scope.launch {
                val result = RealLocationFetcher.getCurrentLocation(context)
                locatingReal = false
                result.onSuccess { fix ->
                    AeroLocRepository.updateLiveCoordinates(
                        fix.latitude,
                        fix.longitude,
                        altitude = fix.altitude ?: config.altitude,
                        forceLocalFlush = true
                    )
                    onShowMessage(
                        String.format(
                            Locale.US,
                            "已定位到真实位置: %.5f, %.5f",
                            fix.latitude,
                            fix.longitude
                        )
                    )
                }.onFailure { err ->
                    onShowMessage("获取真实位置失败: ${err.message ?: "未知错误"}")
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            hasLocationPermission(context)
        if (granted) {
            performRealLocate()
        } else {
            onShowMessage("未授予定位权限，无法获取真实位置")
        }
    }

    val toggleJoystick: () -> Unit = {
        if (joystickRunning) {
            JoystickOverlayService.stop(context)
            onShowMessage("悬浮摇杆已关闭")
        } else if (!Settings.canDrawOverlays(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            onShowMessage("请先授予“显示在其他应用上层”权限")
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startJoystickService(false)
        }
    }

    val requestRealLocate: () -> Unit = {
        if (hasLocationPermission(context)) {
            performRealLocate()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val cycleTileProvider: () -> Unit = {
        val entries = TileProvider.entries
        val next = entries[(entries.indexOf(tileProvider) + 1) % entries.size]
        AeroLocRepository.setTileProvider(next)
        onShowMessage("已切换图源: ${next.label}")
    }

    // Display coordinates converted to user's selected CoordSystem
    val displayPt = remember(config.latitude, config.longitude, coordSystem) {
        if (coordSystem == CoordSystem.GCJ02) {
            CoordTransform.wgs84ToGcj02(config.latitude, config.longitude)
        } else {
            LatLng(config.latitude, config.longitude)
        }
    }

    var latInput by remember { mutableStateOf(String.format(Locale.US, "%.6f", displayPt.lat)) }
    var lngInput by remember { mutableStateOf(String.format(Locale.US, "%.6f", displayPt.lng)) }
    var altInput by remember { mutableStateOf(String.format(Locale.US, "%.1f", config.altitude)) }

    var latFocused by remember { mutableStateOf(false) }
    var lngFocused by remember { mutableStateOf(false) }
    var altFocused by remember { mutableStateOf(false) }
    val isEditingCoords = latFocused || lngFocused || altFocused

    // Protect manual coordinate drafts from 500ms live tick overwrites while user is editing
    LaunchedEffect(displayPt.lat, displayPt.lng, config.altitude, isEditingCoords) {
        if (!isEditingCoords) {
            latInput = String.format(Locale.US, "%.6f", displayPt.lat)
            lngInput = String.format(Locale.US, "%.6f", displayPt.lng)
            altInput = String.format(Locale.US, "%.1f", config.altitude)
        }
    }

    // Place search state
    var searchQuery by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<PlaceSearchItem>>(emptyList()) }
    var expandSheetRequest by remember { mutableStateOf(0) }
    val sheetScrollState = rememberScrollState()
    val activeSearchSource = PlaceSearcher.resolveSource(
        tileProvider,
        defaultSearchProvider,
        amapApiKey,
        tencentApiKey
    )

    val performSearch: () -> Unit = {
        if (!searching && searchQuery.isNotBlank()) {
            scope.launch {
                searching = true
                val source = PlaceSearcher.resolveSource(
                    tileProvider,
                    defaultSearchProvider,
                    amapApiKey,
                    tencentApiKey
                )
                val result = PlaceSearcher.search(
                    query = searchQuery,
                    source = source,
                    amapKey = amapApiKey,
                    tencentKey = tencentApiKey,
                    nearLat = config.latitude,
                    nearLng = config.longitude
                )
                searching = false
                when (result) {
                    is PlaceSearchResult.Success -> {
                        searchResults = result.items
                        sheetScrollState.animateScrollTo(0)
                        if (result.items.isNotEmpty()) {
                            expandSheetRequest++
                        } else {
                            onShowMessage("未找到匹配地点")
                        }
                    }
                    is PlaceSearchResult.Error -> {
                        searchResults = emptyList()
                        onShowMessage(result.message)
                    }
                }
            }
        }
    }

    // Persistent Add Favorite Dialog state
    var showFavDialog by rememberSaveable { mutableStateOf(false) }
    var favNameDraft by remember { mutableStateOf("") }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val density = LocalDensity.current
        val mapTopInset = contentPadding.calculateTopPadding()
        val navInset = contentPadding.calculateBottomPadding()
        val collapsedHeight = navInset + SHEET_COLLAPSED_CONTENT_HEIGHT
        val middleHeight = navInset + SHEET_MIDDLE_CONTENT_HEIGHT
        val expandedHeight = (maxHeight - SHEET_MIN_MAP_VISIBLE)
            .coerceAtLeast(middleHeight + 120.dp)
        val collapsedPx = with(density) { collapsedHeight.toPx() }
        val middlePx = with(density) { middleHeight.coerceAtMost(expandedHeight).toPx() }
        val expandedPx = with(density) { expandedHeight.toPx() }
        val snapPoints = listOf(collapsedPx, middlePx, expandedPx)

        var sheetHeightPx by remember { mutableFloatStateOf(collapsedPx) }
        var snapJob by remember { mutableStateOf<Job?>(null) }
        LaunchedEffect(collapsedPx, middlePx, expandedPx) {
            sheetHeightPx = sheetHeightPx.coerceIn(collapsedPx, expandedPx)
        }

        val animateSheetTo: (Float, Float) -> Unit = { target, initialVelocity ->
            snapJob?.cancel()
            snapJob = scope.launch {
                animate(
                    initialValue = sheetHeightPx,
                    targetValue = target,
                    initialVelocity = initialVelocity,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 380f,
                        visibilityThreshold = 0.5f
                    )
                ) { value, _ ->
                    sheetHeightPx = value.coerceIn(collapsedPx, expandedPx)
                }
            }
        }

        LaunchedEffect(expandSheetRequest) {
            if (expandSheetRequest > 0) {
                animateSheetTo(expandedPx, 0f)
            }
        }

        val sheetDragState = rememberDraggableState { delta ->
            snapJob?.cancel()
            sheetHeightPx = (sheetHeightPx - delta).coerceIn(collapsedPx, expandedPx)
        }
        val sheetDragModifier = Modifier.draggable(
            state = sheetDragState,
            orientation = Orientation.Vertical,
            onDragStopped = { velocity ->
                val current = sheetHeightPx
                val target = when {
                    velocity > SHEET_SNAP_VELOCITY_PX_PER_SEC -> {
                        snapPoints.lastOrNull { it < current - 2f } ?: snapPoints.first()
                    }
                    velocity < -SHEET_SNAP_VELOCITY_PX_PER_SEC -> {
                        snapPoints.firstOrNull { it > current + 2f } ?: snapPoints.last()
                    }
                    else -> snapPoints.minByOrNull { abs(it - current) } ?: collapsedPx
                }
                // Sheet height moves opposite to the vertical drag delta.
                animateSheetTo(target, -velocity)
            }
        )
        val sheetHeightDp = with(density) { sheetHeightPx.toDp() }
        val navInsetPx = with(density) { navInset.toPx() }
        val aboveNavHeightDp = with(density) {
            (sheetHeightPx - navInsetPx).coerceAtLeast(0f).toDp()
        }
        val fixedHeaderHeightDp = aboveNavHeightDp.coerceAtMost(SHEET_MIDDLE_CONTENT_HEIGHT)
        val showScrollContent = sheetHeightPx > middlePx + 0.5f
        val mapBackdrop = rememberLayerBackdrop()

        // Full-bleed map behind the bottom sheet (recorded into mapBackdrop for glass sheet blur)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(mapBackdrop)
        ) {
        if (tileProvider == TileProvider.TENCENT_STANDARD && tencentMapSdkKey.isNotBlank()) {
            TencentMapView(
                latitudeWgs84 = config.latitude,
                longitudeWgs84 = config.longitude,
                isDark = isDark,
                mapKey = tencentMapSdkKey,
                bottomInset = sheetHeightDp,
                onMapTapWgs84 = { wgsLat, wgsLng ->
                    AeroLocRepository.updateLiveCoordinates(wgsLat, wgsLng, forceLocalFlush = true)
                },
                zoomController = mapZoomController,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            MapPickerWebView(
                latitudeWgs84 = config.latitude,
                longitudeWgs84 = config.longitude,
                tileProvider = tileProvider,
                isDark = isDark,
                onMapTapWgs84 = { wgsLat, wgsLng ->
                    AeroLocRepository.updateLiveCoordinates(wgsLat, wgsLng, forceLocalFlush = true)
                },
                onCycleTileProvider = cycleTileProvider,
                zoomController = mapZoomController,
                overlayTopPadding = mapTopInset,
                bottomInset = sheetHeightDp,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Floating map controls (glass buttons over the map)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = mapTopInset + 12.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MapControlButton(
                icon = Icons.Filled.Add,
                contentDescription = "放大地图",
                backdrop = mapBackdrop,
                onClick = { mapZoomController.zoomIn() }
            )
            MapControlButton(
                icon = Icons.Filled.Remove,
                contentDescription = "缩小地图",
                backdrop = mapBackdrop,
                onClick = { mapZoomController.zoomOut() }
            )
            MapControlButton(
                icon = Icons.Filled.MyLocation,
                contentDescription = "定位真实位置",
                backdrop = mapBackdrop,
                loading = locatingReal,
                onClick = requestRealLocate
            )
        }
        }

        // Draggable glass bottom sheet: search in the middle, functions below
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sheetHeightDp)
                .glassPanel(
                    backdrop = mapBackdrop,
                    shape = GlassShape(28.dp),
                    style = GlassDefaults.style(isDark),
                    material = GlassMaterials.puredThinGlass(isDark),
                    stroke = GlassEdgeStrokes.forTheme(isDark),
                    shading = false
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fixedHeaderHeightDp)
                        .clipToBounds()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .then(sheetDragModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.outline)
                        )
                    }

                    // Search bar row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroGlassTextField(
                            modifier = Modifier.weight(1f),
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = "查找地点 (${activeSearchSource.label})"
                        )
                        val canSearch = !searching && searchQuery.isNotBlank()
                        IconButton(
                            onClick = performSearch,
                            enabled = canSearch,
                            backgroundColor = if (canSearch) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            },
                            minWidth = 48.dp,
                            minHeight = 48.dp,
                            cornerRadius = 16.dp
                        ) {
                            if (searching) {
                                InfiniteProgressIndicator(
                                    color = MiuixTheme.colorScheme.onPrimary,
                                    size = 20.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "搜索",
                                    modifier = Modifier.size(22.dp),
                                    tint = if (canSearch) {
                                        MiuixTheme.colorScheme.onPrimary
                                    } else {
                                        MiuixTheme.colorScheme.onSurfaceVariantActions
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Fixed quick function grid
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .then(sheetDragModifier)
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        QuickActionItem(
                            label = if (joystickRunning) "关闭摇杆" else "悬浮摇杆",
                            icon = Icons.Filled.Gamepad,
                            accent = MiuixTheme.colorScheme.primary,
                            active = joystickRunning,
                            onClick = toggleJoystick,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionItem(
                            label = "收藏当前点",
                            icon = Icons.Filled.BookmarkAdd,
                            accent = Color(0xFFF59E0B),
                            onClick = {
                                favNameDraft = ""
                                showFavDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionItem(
                            label = if (locatingReal) "定位中…" else "真实位置",
                            icon = Icons.Filled.MyLocation,
                            accent = AtmosphericTokens.statusSuccess(isDark),
                            loading = locatingReal,
                            onClick = requestRealLocate,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionItem(
                            label = "切换图源",
                            icon = Icons.Filled.Layers,
                            accent = Color(0xFF8B5CF6),
                            onClick = cycleTileProvider,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    // Fixed virtual-location master switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .then(sheetDragModifier)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusPill(
                                text = if (config.enabled) "虚拟定位运行中" else "待机",
                                dotColor = if (config.enabled) {
                                    AtmosphericTokens.statusSuccess(isDark)
                                } else {
                                    AtmosphericTokens.statusNeutral(isDark)
                                }
                            )
                            Text(
                                text = "${config.targetPackages.size} 个目标应用",
                                style = TabularCompactStyle,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { enabled ->
                                AeroLocRepository.updateConfig { it.copy(enabled = enabled) }
                                onShowMessage(if (enabled) "虚拟定位总开关已开启" else "虚拟定位总开关已关闭")
                            }
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                }

                if (showScrollContent) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(sheetScrollState)
                            .padding(bottom = navInset + 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (searchResults.isNotEmpty()) {
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                glass = true,
                                contentPadding = 6.dp
                            ) {
                                searchResults.take(4).forEachIndexed { idx, result ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                AeroLocRepository.updateLiveCoordinates(
                                                    result.lat,
                                                    result.lng,
                                                    forceLocalFlush = true
                                                )
                                                searchResults = emptyList()
                                                onShowMessage("已定位至: ${result.displayName.take(24)}")
                                            }
                                            .padding(vertical = 10.dp, horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.MyLocation,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MiuixTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = result.displayName,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (idx < minOf(searchResults.size, 4) - 1) HorizontalDivider()
                                }
                            }
                        }

                        // Current coordinates telemetry (also draggable for sheet control)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .then(sheetDragModifier),
                            glass = true,
                            contentPadding = 16.dp
                        ) {
                            Text(
                                text = formatCardinalCoordinates(displayPt.lat, displayPt.lng),
                                style = TabularDisplayStyle,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "海拔 %.1fm · 精度 %.1fm · %s",
                                    config.altitude,
                                    config.accuracy,
                                    coordSystem.label
                                ),
                                style = TabularCompactStyle,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }

                        // Map source selector
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            glass = true,
                            contentPadding = 10.dp
                        ) {
                            SelectionDropdown(
                                title = "地图图源",
                                summary = "当前搜索源：${activeSearchSource.label}",
                                modifier = Modifier.fillMaxWidth(),
                                options = TileProvider.entries,
                                selected = tileProvider,
                                optionLabel = { it.label },
                                onSelect = { AeroLocRepository.setTileProvider(it) },
                                backdrop = backdrop
                            )
                        }

                        // Manual Coordinate Input + WGS-84 / GCJ-02 Toggle (2+1 layout)
                        SectionGroup(
                            title = "手动精确坐标",
                            footer = "系统底层始终以 WGS-84 注入；选择 GCJ-02 模式时界面自动完成火星坐标互转。",
                            glass = true
                        ) {
                            GlassSegmentedTabRow(
                                tabs = CoordSystem.entries.map { it.label },
                                selectedIndex = coordSystem.ordinal,
                                onSelect = { idx ->
                                    CoordSystem.entries.getOrNull(idx)?.let { AeroLocRepository.setCoordSystem(it) }
                                },
                                backdrop = mapBackdrop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                            HorizontalDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AeroGlassTextField(
                                        modifier = Modifier
                                            .weight(1f)
                                            .onFocusChanged { latFocused = it.isFocused },
                                        value = latInput,
                                        onValueChange = { latInput = it },
                                        label = "纬度"
                                    )
                                    AeroGlassTextField(
                                        modifier = Modifier
                                            .weight(1f)
                                            .onFocusChanged { lngFocused = it.isFocused },
                                        value = lngInput,
                                        onValueChange = { lngInput = it },
                                        label = "经度"
                                    )
                                }
                                AeroGlassTextField(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { altFocused = it.isFocused },
                                    value = altInput,
                                    onValueChange = { altInput = it },
                                    label = "海拔 (米)"
                                )
                            }
                            AeroPrimaryButton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                onClick = {
                                    val parsedLat = CoordValidator.parseFiniteDouble(latInput)
                                    val parsedLng = CoordValidator.parseFiniteDouble(lngInput)
                                    val parsedAlt = CoordValidator.parseFiniteDouble(altInput)
                                    if (parsedLat == null || !CoordValidator.isValidLat(parsedLat)) {
                                        onShowMessage("请输入有效的纬度 (-90 ~ 90)")
                                        return@AeroPrimaryButton
                                    }
                                    if (parsedLng == null || !CoordValidator.isValidLng(parsedLng)) {
                                        onShowMessage("请输入有效的经度 (-180 ~ 180)")
                                        return@AeroPrimaryButton
                                    }
                                    if (parsedAlt == null || !CoordValidator.isValidAlt(parsedAlt)) {
                                        onShowMessage("请输入有效的海拔 (-500 ~ 100000 米)")
                                        return@AeroPrimaryButton
                                    }
                                    val wgs = if (coordSystem == CoordSystem.GCJ02) {
                                        CoordTransform.gcj02ToWgs84(parsedLat, parsedLng)
                                    } else {
                                        LatLng(parsedLat, parsedLng)
                                    }
                                    focusManager.clearFocus()
                                    AeroLocRepository.updateLiveCoordinates(
                                        wgs.lat,
                                        wgs.lng,
                                        parsedAlt,
                                        forceLocalFlush = true
                                    )
                                    onShowMessage("已更新目标坐标")
                                }
                            ) {
                                Text("应用坐标", maxLines = 1)
                            }
                        }

                        // Favorite Locations List
                        SectionGroup(title = "收藏地点 (${favorites.size})", glass = true) {
                            if (favorites.isEmpty()) {
                                AeroListItem(
                                    title = "暂无收藏地点",
                                    summary = "点击上方“收藏当前点”按钮保存常用位置"
                                )
                            } else {
                                favorites.forEachIndexed { idx, fav ->
                                    val favDisplayPt = if (coordSystem == CoordSystem.GCJ02) {
                                        CoordTransform.wgs84ToGcj02(fav.latitude, fav.longitude)
                                    } else {
                                        LatLng(fav.latitude, fav.longitude)
                                    }
                                    AeroListItem(
                                        onClick = {
                                            AeroLocRepository.updateLiveCoordinates(
                                                fav.latitude,
                                                fav.longitude,
                                                fav.altitude,
                                                forceLocalFlush = true
                                            )
                                            onShowMessage("已切换至 ${fav.name}")
                                        },
                                        title = fav.name,
                                        titleColor = MiuixTheme.colorScheme.onSurface,
                                        summaryContent = {
                                            Text(
                                                text = String.format(
                                                    Locale.US,
                                                    "%.5f, %.5f · %.0fm (%s)",
                                                    favDisplayPt.lat,
                                                    favDisplayPt.lng,
                                                    fav.altitude,
                                                    coordSystem.label
                                                ),
                                                style = TabularCompactStyle,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                            )
                                        },
                                        trailing = {
                                            IconButton(
                                                onClick = { AeroLocRepository.removeFavorite(fav.id) }
                                            ) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "删除收藏",
                                                    modifier = Modifier.size(20.dp),
                                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                                                )
                                            }
                                        }
                                    )
                                    if (idx < favorites.lastIndex) HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Persistent Glass Dialog for adding favorite
    GlassDialog(
        show = showFavDialog,
        backdrop = backdrop,
        title = "收藏当前坐标",
        summary = String.format(Locale.US, "%s: %.6f, %.6f", coordSystem.label, displayPt.lat, displayPt.lng),
        onDismissRequest = { showFavDialog = false }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AeroGlassTextField(
                modifier = Modifier.fillMaxWidth(),
                value = favNameDraft,
                onValueChange = { favNameDraft = it },
                label = "输入地点名称，例如 公司 / 东京塔"
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassDialogButton(
                    modifier = Modifier.weight(1f),
                    onClick = { showFavDialog = false }
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                    onClick = {
                        AeroLocRepository.addFavorite(
                            name = favNameDraft.ifBlank { "收藏点" },
                            lat = config.latitude,
                            lng = config.longitude,
                            alt = config.altitude
                        )
                        showFavDialog = false
                        onShowMessage("已添加到收藏列表")
                    }
                ) {
                    Text("保存", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
private fun MapControlButton(
    icon: ImageVector,
    contentDescription: String,
    backdrop: Backdrop,
    onClick: () -> Unit,
    loading: Boolean = false
) {
    GlassIconButton(
        onClick = onClick,
        enabled = !loading,
        backdrop = backdrop,
        size = 44.dp
    ) {
        if (loading) {
            InfiniteProgressIndicator(
                color = MiuixTheme.colorScheme.onSurface,
                size = 18.dp
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp),
                tint = MiuixTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun QuickActionItem(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    loading: Boolean = false
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !loading, onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = if (active) accent else accent.copy(alpha = 0.14f),
            contentColor = if (active) Color.White else accent
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (loading) {
                    InfiniteProgressIndicator(
                        color = accent,
                        size = 20.dp
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
