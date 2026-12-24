package io.github.aeroloc.xposed.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tencent.tencentmap.mapsdk.maps.CameraUpdateFactory
import com.tencent.tencentmap.mapsdk.maps.TencentMap
import com.tencent.tencentmap.mapsdk.maps.TencentMapOptions
import com.tencent.tencentmap.mapsdk.maps.TextureMapView
import com.tencent.tencentmap.mapsdk.maps.model.BitmapDescriptorFactory
import com.tencent.tencentmap.mapsdk.maps.model.LatLng as TencentLatLng
import com.tencent.tencentmap.mapsdk.maps.model.Marker
import com.tencent.tencentmap.mapsdk.maps.model.MarkerOptions
import com.tencent.tencentmap.mapsdk.maps.model.SimpleMapGestureListener
import com.tencent.tencentmap.mapsdk.maps.model.TencentMapGestureListener
import io.github.aeroloc.xposed.model.CoordTransform
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.LatLng
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val MAP_SINGLE_TAP_DELAY_MS = 350L
private const val MAP_DOUBLE_TAP_SUPPRESS_MS = 350L
private const val MAP_FRAME_RATE_LIMITED_FPS = 60f
private const val MAP_FRAME_RATE_FALLBACK_HIGH_FPS = 120f

private class TencentMapHolder {
    var map: TencentMap? = null
    var marker: Marker? = null
    var lastCenteredWgs: LatLng? = null
    var lastDark: Boolean? = null
    var pendingTapRunnable: Runnable? = null
    var suppressTapUntil: Long = 0L
    var gestureListener: TencentMapGestureListener? = null
    var lastFrameRate: Float? = null
    var lastGesturesEnabled: Boolean? = null
}

private tailrec fun findActivityContext(context: Context?): Activity? {
    return when (context) {
        is Activity -> context
        is ContextWrapper -> {
            val base = context.baseContext
            if (base === context) null else findActivityContext(base)
        }
        else -> null
    }
}

private fun resolveDisplay(context: Context): Display? {
    val activityDisplay = runCatching { findActivityContext(context)?.display }.getOrNull()
    if (activityDisplay != null) return activityDisplay
    return runCatching {
        (context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
    }.getOrNull()
}

/**
 * The SDK only uses this value as the sleep target of its Java GL thread (1000 / fps),
 * so use the panel's real refresh rate instead of an artificial busy-loop value like 1000.
 */
private fun resolveTargetFrameRate(context: Context, limitEnabled: Boolean): Float {
    if (limitEnabled) return MAP_FRAME_RATE_LIMITED_FPS
    val display = resolveDisplay(context)
    val currentRate = runCatching { display?.refreshRate ?: 0f }.getOrDefault(0f)
    val maxSupportedRate = runCatching {
        display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
    }.getOrDefault(0f)
    val best = maxOf(currentRate, maxSupportedRate)
    return if (best.isFinite() && best >= MAP_FRAME_RATE_LIMITED_FPS) {
        best
    } else {
        MAP_FRAME_RATE_FALLBACK_HIGH_FPS
    }
}

private fun applyMapFrameRate(
    map: TencentMap?,
    mapOptions: TencentMapOptions,
    target: Float
) {
    runCatching { mapOptions.setMapFrameRate(target) }
    map?.let { runCatching { it.setMapFrameRate(target) } }
}

private fun centerProportion(mapHeightPx: Int, bottomInsetPx: Int): Float {
    if (mapHeightPx <= 0) return 0.5f
    val visibleHeight = (mapHeightPx - bottomInsetPx).coerceAtLeast(1)
    return (visibleHeight / 2f / mapHeightPx).coerceIn(0.08f, 0.5f)
}

private fun TencentMap.updateLogoAboveInset(bottomMarginPx: Int, leftMarginPx: Int) {
    runCatching {
        uiSettings.setLogoPosition(
            TencentMapOptions.LOGO_POSITION_BOTTOM_LEFT,
            intArrayOf(bottomMarginPx, leftMarginPx)
        )
    }
}

@Composable
fun TencentMapView(
    latitudeWgs84: Double,
    longitudeWgs84: Double,
    isDark: Boolean,
    mapKey: String,
    bottomInset: Dp,
    frameRateLimitEnabled: Boolean = false,
    interactionEnabled: Boolean = true,
    onMapLongPressWgs84: ((Double, Double) -> Unit)? = null,
    onMapTapWgs84: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
    zoomController: MapZoomController? = null
) {
    if (mapKey.isBlank()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "请先在「引擎」页填写腾讯地图 SDK Key",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(24.dp)
            )
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val bottomInsetPx = with(density) { bottomInset.roundToPx() }
    val logoBottomGapPx = with(density) { 8.dp.roundToPx() }
    val logoLeftMarginPx = with(density) { 12.dp.roundToPx() }
    val latestOnMapTap by rememberUpdatedState(onMapTapWgs84)
    val latestOnMapLongPress by rememberUpdatedState(onMapLongPressWgs84)
    val latestBottomInsetPx by rememberUpdatedState(bottomInsetPx)
    val latestLatWgs by rememberUpdatedState(latitudeWgs84)
    val latestLngWgs by rememberUpdatedState(longitudeWgs84)
    val latestIsDark by rememberUpdatedState(isDark)
    val latestFrameRateLimitEnabled by rememberUpdatedState(frameRateLimitEnabled)
    val latestInteractionEnabled by rememberUpdatedState(interactionEnabled)

    val holder = remember { TencentMapHolder() }
    var authError by remember { mutableStateOf<String?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // TextureMapView renders into the normal Compose view hierarchy (unlike GLSurfaceView/MapView),
    // avoiding black/blank surfaces when embedded under Compose overlays.
    val mapOptions = remember(mapKey) {
        TencentMapOptions()
            .setMapKey(mapKey)
            .setForceHttps(true)
            .setMapFrameRate(resolveTargetFrameRate(context, latestFrameRateLimitEnabled))
            .setOnAuthCallback(object : TencentMap.OnAuthResultCallback {
                override fun onAuthFail(code: Int, message: String?) {
                    mainHandler.post {
                        authError = "地图鉴权失败($code): ${message ?: "请检查腾讯地图 SDK Key"}"
                    }
                }

                override fun onAuthSuccess() {
                    mainHandler.post { authError = null }
                }
            })
    }
    val mapView = remember(mapKey) {
        TextureMapView(context, mapOptions).apply {
            setBackgroundColor(
                if (isDark) AndroidColor.parseColor("#161618")
                else AndroidColor.parseColor("#F8F9FB")
            )
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> mapView.onStart()
                    Lifecycle.Event.ON_RESUME -> {
                        mapView.onResume()
                        mapView.post {
                            applyMapFrameRate(
                                holder.map,
                                mapOptions,
                                resolveTargetFrameRate(context, latestFrameRateLimitEnabled)
                            )
                        }
                    }
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    Lifecycle.Event.ON_STOP -> mapView.onStop()
                    else -> Unit
                }
            }
        }
        lifecycle.addObserver(observer)
        runCatching {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        }
        onDispose {
            lifecycle.removeObserver(observer)
            holder.pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
            holder.pendingTapRunnable = null
            holder.gestureListener?.let { listener ->
                runCatching { holder.map?.removeTencentMapGestureListener(listener) }
            }
            holder.gestureListener = null
            runCatching { mapView.onPause() }
            runCatching { mapView.onStop() }
            runCatching { mapView.onDestroy() }
            zoomController?.attachNative(null, null)
            holder.map = null
            holder.marker = null
        }
    }

    // Update map center anchor and logo clearance whenever the bottom sheet height changes
    DisposableEffect(bottomInsetPx, mapView) {
        val map = holder.map
        if (map != null) {
            map.updateLogoAboveInset(bottomInsetPx + logoBottomGapPx, logoLeftMarginPx)
            if (mapView.height > 0) {
                runCatching {
                    map.setCameraCenterProportion(
                        0.5f,
                        centerProportion(mapView.height, bottomInsetPx)
                    )
                }
            }
        }
        onDispose { }
    }

    // Re-apply frame rate on setting changes and once after the view attaches.
    DisposableEffect(mapView, frameRateLimitEnabled) {
        val target = resolveTargetFrameRate(context, frameRateLimitEnabled)
        holder.lastFrameRate = target
        val currentMap = holder.map ?: runCatching { mapView.map }.getOrNull()
        applyMapFrameRate(currentMap, mapOptions, target)
        mapView.post { applyMapFrameRate(holder.map ?: currentMap, mapOptions, target) }
        onDispose { }
    }

    // Ask SurfaceFlinger for the panel's highest matching-resolution refresh mode when unlimited.
    DisposableEffect(context, frameRateLimitEnabled) {
        val window = findActivityContext(context)?.window
        val previousModeId = window?.attributes?.preferredDisplayModeId ?: 0
        val previousRefreshRate = window?.attributes?.preferredRefreshRate ?: 0f
        if (window != null && !frameRateLimitEnabled) {
            runCatching {
                val display = resolveDisplay(context)
                val currentMode = display?.mode
                val bestMode = display?.supportedModes
                    ?.filter { mode ->
                        currentMode == null ||
                            (mode.physicalWidth == currentMode.physicalWidth &&
                                mode.physicalHeight == currentMode.physicalHeight)
                    }
                    ?.maxByOrNull { it.refreshRate }
                val attrs = window.attributes
                if (bestMode != null) {
                    attrs.preferredDisplayModeId = bestMode.modeId
                    attrs.preferredRefreshRate = bestMode.refreshRate
                } else {
                    attrs.preferredRefreshRate = resolveTargetFrameRate(context, false)
                }
                window.attributes = attrs
            }
        }
        onDispose {
            if (window != null) {
                runCatching {
                    val attrs = window.attributes
                    attrs.preferredDisplayModeId = previousModeId
                    attrs.preferredRefreshRate = previousRefreshRate
                    window.attributes = attrs
                }
            }
        }
    }

    DisposableEffect(mapView, interactionEnabled) {
        holder.map?.let { map ->
            holder.lastGesturesEnabled = interactionEnabled
            runCatching { map.uiSettings.setAllGesturesEnabled(interactionEnabled) }
        }
        onDispose { }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                val map = mapView.map
                holder.map = map
                holder.lastDark = latestIsDark
                val targetFrameRate = resolveTargetFrameRate(context, latestFrameRateLimitEnabled)
                holder.lastFrameRate = targetFrameRate
                applyMapFrameRate(map, mapOptions, targetFrameRate)
                holder.lastGesturesEnabled = latestInteractionEnabled

                map.uiSettings.apply {
                    setZoomControlsEnabled(false)
                    setCompassEnabled(false)
                    setMyLocationButtonEnabled(false)
                    setScaleViewEnabled(false)
                    setRotateGesturesEnabled(false)
                    setTiltGesturesEnabled(false)
                    setAllGesturesEnabled(latestInteractionEnabled)
                }
                map.updateLogoAboveInset(bottomInsetPx + logoBottomGapPx, logoLeftMarginPx)
                map.setMapType(
                    if (latestIsDark) TencentMap.MAP_TYPE_DARK else TencentMap.MAP_TYPE_NORMAL
                )

                val initialWgs = LatLng(latestLatWgs, latestLngWgs)
                val initialGcj = CoordTransform.wgs84ToGcj02(initialWgs.lat, initialWgs.lng)
                val initialLatLng = TencentLatLng(initialGcj.lat, initialGcj.lng)
                holder.marker = map.addMarker(
                    MarkerOptions(initialLatLng)
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
                        .anchor(0.5f, 1f)
                )
                holder.lastCenteredWgs = initialWgs
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(initialLatLng, 13f))
                map.setCameraCenterProportion(
                    0.5f,
                    centerProportion(mapView.height, latestBottomInsetPx)
                )
                map.addOnMapLoadedCallback {
                    val target = resolveTargetFrameRate(context, latestFrameRateLimitEnabled)
                    holder.lastFrameRate = target
                    applyMapFrameRate(map, mapOptions, target)
                }

                // Tencent SDK reports the first tap immediately even when it becomes a double tap.
                // Delay single-tap confirmation and cancel it on a second tap / double tap.
                val gestureListener = object : SimpleMapGestureListener() {
                    override fun onDown(x: Float, y: Float): Boolean {
                        // Any new touch down means a pending single-tap confirmation is no longer final.
                        holder.pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
                        holder.pendingTapRunnable = null
                        return false
                    }

                    override fun onDoubleTap(x: Float, y: Float): Boolean {
                        holder.suppressTapUntil =
                            SystemClock.uptimeMillis() + MAP_DOUBLE_TAP_SUPPRESS_MS
                        holder.pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
                        holder.pendingTapRunnable = null
                        // Return false so the SDK keeps its native double-tap zoom behavior.
                        return false
                    }
                }
                holder.gestureListener = gestureListener
                map.addTencentMapGestureListener(gestureListener)

                map.setOnMapClickListener { latLng ->
                    if (!latestInteractionEnabled) {
                        return@setOnMapClickListener
                    }
                    if (SystemClock.uptimeMillis() < holder.suppressTapUntil) {
                        return@setOnMapClickListener
                    }
                    val wgs = CoordTransform.gcj02ToWgs84(latLng.latitude, latLng.longitude)
                    if (CoordValidator.isValidLat(wgs.lat) && CoordValidator.isValidLng(wgs.lng)) {
                        holder.pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
                        val runnable = Runnable {
                            holder.pendingTapRunnable = null
                            if (latestInteractionEnabled &&
                                SystemClock.uptimeMillis() >= holder.suppressTapUntil
                            ) {
                                latestOnMapTap(wgs.lat, wgs.lng)
                            }
                        }
                        holder.pendingTapRunnable = runnable
                        mainHandler.postDelayed(runnable, MAP_SINGLE_TAP_DELAY_MS)
                    }
                }

                map.setOnMapLongClickListener { latLng ->
                    if (!latestInteractionEnabled) {
                        return@setOnMapLongClickListener
                    }
                    holder.pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
                    holder.pendingTapRunnable = null
                    holder.suppressTapUntil =
                        SystemClock.uptimeMillis() + MAP_SINGLE_TAP_DELAY_MS
                    val wgs = CoordTransform.gcj02ToWgs84(latLng.latitude, latLng.longitude)
                    if (CoordValidator.isValidLat(wgs.lat) && CoordValidator.isValidLng(wgs.lng)) {
                        latestOnMapLongPress?.invoke(wgs.lat, wgs.lng)
                    }
                }

                zoomController?.attachNative(
                    onZoomIn = { map.animateCamera(CameraUpdateFactory.zoomIn()) },
                    onZoomOut = { map.animateCamera(CameraUpdateFactory.zoomOut()) },
                    onAnimateToWgs84 = { latWgs, lngWgs ->
                        val gcj = CoordTransform.wgs84ToGcj02(latWgs, lngWgs)
                        holder.lastCenteredWgs = LatLng(latWgs, lngWgs)
                        map.animateCamera(
                            CameraUpdateFactory.newLatLng(TencentLatLng(gcj.lat, gcj.lng))
                        )
                    }
                )

                mapView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    val h = mapView.height
                    if (h > 0) {
                        runCatching {
                            map.setCameraCenterProportion(
                                0.5f,
                                centerProportion(h, latestBottomInsetPx)
                            )
                        }
                    }
                }

                mapView
            },
            update = {
                val map = holder.map ?: return@AndroidView
                val targetFrameRate = resolveTargetFrameRate(context, latestFrameRateLimitEnabled)
                if (holder.lastFrameRate != targetFrameRate) {
                    holder.lastFrameRate = targetFrameRate
                    applyMapFrameRate(map, mapOptions, targetFrameRate)
                }
                if (holder.lastGesturesEnabled != latestInteractionEnabled) {
                    holder.lastGesturesEnabled = latestInteractionEnabled
                    runCatching { map.uiSettings.setAllGesturesEnabled(latestInteractionEnabled) }
                }
                val wgsLat = latestLatWgs
                val wgsLng = latestLngWgs
                val gcj = CoordTransform.wgs84ToGcj02(wgsLat, wgsLng)
                val target = TencentLatLng(gcj.lat, gcj.lng)
                holder.marker?.setPosition(target)

                if (holder.lastDark != latestIsDark) {
                    holder.lastDark = latestIsDark
                    runCatching {
                        map.setMapType(
                            if (latestIsDark) TencentMap.MAP_TYPE_DARK
                            else TencentMap.MAP_TYPE_NORMAL
                        )
                    }
                }

                val lastCentered = holder.lastCenteredWgs
                val movedFar = lastCentered == null ||
                    CoordTransform.haversineMeters(
                        lastCentered.lat,
                        lastCentered.lng,
                        wgsLat,
                        wgsLng
                    ) > 1500.0
                if (movedFar) {
                    val currentZoom = runCatching { map.cameraPosition.zoom }
                        .getOrNull()
                        ?.takeIf { it >= 3f }
                        ?: 13f
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, currentZoom))
                    holder.lastCenteredWgs = LatLng(wgsLat, wgsLng)
                }

                val h = mapView.height
                if (h > 0) {
                    runCatching {
                        map.setCameraCenterProportion(
                            0.5f,
                            centerProportion(h, latestBottomInsetPx)
                        )
                    }
                }
            }
        )

        authError?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = err,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error
                )
            }
        }
    }
}
