package io.github.aeroloc.xposed.ui.components

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.tencent.tencentmap.mapsdk.maps.MapView
import com.tencent.tencentmap.mapsdk.maps.TencentMap
import com.tencent.tencentmap.mapsdk.maps.TencentMapInitializer
import com.tencent.tencentmap.mapsdk.maps.TencentMapOptions
import com.tencent.tencentmap.mapsdk.maps.model.BitmapDescriptorFactory
import com.tencent.tencentmap.mapsdk.maps.model.LatLng as TencentLatLng
import com.tencent.tencentmap.mapsdk.maps.model.Marker
import com.tencent.tencentmap.mapsdk.maps.model.MarkerOptions
import io.github.aeroloc.xposed.model.CoordTransform
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.LatLng
import kotlin.math.roundToInt

private class TencentMapHolder {
    var map: TencentMap? = null
    var marker: Marker? = null
    var lastCenteredWgs: LatLng? = null
    var lastDark: Boolean? = null
    var lastMapKey: String? = null
}

private fun centerProportion(mapHeightPx: Int, bottomInsetPx: Int): Float {
    if (mapHeightPx <= 0) return 0.5f
    val visibleHeight = (mapHeightPx - bottomInsetPx).coerceAtLeast(1)
    return (visibleHeight / 2f / mapHeightPx).coerceIn(0.08f, 0.5f)
}

@Composable
fun TencentMapView(
    latitudeWgs84: Double,
    longitudeWgs84: Double,
    isDark: Boolean,
    mapKey: String,
    bottomInset: Dp,
    onMapTapWgs84: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
    zoomController: MapZoomController? = null
) {
    if (mapKey.isBlank()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "请先在「引擎」页填写腾讯地图 SDK Key",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp)
            )
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val bottomInsetPx = with(density) { bottomInset.roundToPx() }
    val latestOnMapTap by rememberUpdatedState(onMapTapWgs84)
    val latestBottomInsetPx by rememberUpdatedState(bottomInsetPx)
    val latestLatWgs by rememberUpdatedState(latitudeWgs84)
    val latestLngWgs by rememberUpdatedState(longitudeWgs84)
    val latestIsDark by rememberUpdatedState(isDark)
    val latestMapKey by rememberUpdatedState(mapKey)

    val holder = remember { TencentMapHolder() }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // Manage MapView lifecycle together with the host Activity lifecycle
    DisposableEffect(lifecycleOwner, mapViewInstance) {
        val mv = mapViewInstance
        if (mv == null) {
            return@DisposableEffect onDispose { }
        }
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> mv.onStart()
                    Lifecycle.Event.ON_RESUME -> mv.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv.onPause()
                    Lifecycle.Event.ON_STOP -> mv.onStop()
                    Lifecycle.Event.ON_RESTART -> mv.onRestart()
                    else -> Unit
                }
            }
        }
        lifecycle.addObserver(observer)
        runCatching {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mv.onStart()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mv.onResume()
        }
        onDispose {
            lifecycle.removeObserver(observer)
            runCatching { mv.onPause() }
            runCatching { mv.onStop() }
            runCatching { mv.onDestroy() }
            zoomController?.attachNative(null, null)
            holder.map = null
            holder.marker = null
        }
    }

    // Update map center anchor whenever the bottom sheet height changes
    DisposableEffect(bottomInsetPx, mapViewInstance) {
        val mv = mapViewInstance
        val map = holder.map
        if (mv != null && map != null && mv.height > 0) {
            runCatching {
                map.setCameraCenterProportion(
                    0.5f,
                    centerProportion(mv.height, bottomInsetPx)
                )
            }
        }
        onDispose { }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TencentMapInitializer.setAgreePrivacy(ctx.applicationContext, true)
                val options = TencentMapOptions()
                    .setMapKey(latestMapKey)
                    .setOnAuthCallback(object : TencentMap.OnAuthResultCallback {
                        override fun onAuthFail(code: Int, message: String?) {
                            mainHandler.post {
                                authError = "地图鉴权失败($code): ${message ?: "请检查 SDK Key、包名与 SHA1"}"
                            }
                        }

                        override fun onAuthSuccess() {
                            mainHandler.post { authError = null }
                        }
                    })
                val mv = MapView(ctx, options)
                val map = mv.map
                holder.map = map
                holder.lastMapKey = latestMapKey
                holder.lastDark = latestIsDark

                map.uiSettings.apply {
                    setZoomControlsEnabled(false)
                    setCompassEnabled(false)
                    setMyLocationButtonEnabled(false)
                    setScaleViewEnabled(false)
                    setRotateGesturesEnabled(false)
                    setTiltGesturesEnabled(false)
                    setLogoPosition(TencentMapOptions.LOGO_POSITION_TOP_LEFT)
                }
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
                    centerProportion(mv.height, latestBottomInsetPx)
                )

                map.setOnMapClickListener { latLng ->
                    val wgs = CoordTransform.gcj02ToWgs84(latLng.latitude, latLng.longitude)
                    if (CoordValidator.isValidLat(wgs.lat) && CoordValidator.isValidLng(wgs.lng)) {
                        latestOnMapTap(wgs.lat, wgs.lng)
                    }
                }

                zoomController?.attachNative(
                    onZoomIn = { map.animateCamera(CameraUpdateFactory.zoomIn()) },
                    onZoomOut = { map.animateCamera(CameraUpdateFactory.zoomOut()) }
                )

                mv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    val h = mv.height
                    if (h > 0) {
                        runCatching {
                            map.setCameraCenterProportion(
                                0.5f,
                                centerProportion(h, latestBottomInsetPx)
                            )
                        }
                    }
                }

                mapViewInstance = mv
                mv
            },
            update = { mv ->
                val map = holder.map ?: return@AndroidView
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

                val h = mv.height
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
