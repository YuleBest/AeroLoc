package io.github.aeroloc.xposed.ui.components

import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aeroloc.xposed.model.CoordTransform
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.LatLng
import io.github.aeroloc.xposed.model.MapProjection
import io.github.aeroloc.xposed.model.RouteWaypoint
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.model.WorldPoint
import io.github.aeroloc.xposed.ui.theme.AtmosphericTokens
import io.github.aeroloc.xposed.ui.theme.LocalAeroLocDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

private const val MAP_SINGLE_TAP_DELAY_MS = 280L
private const val MAP_DOUBLE_TAP_SLOP_DP = 48f
private const val MAP_PAN_ANIMATION_MS = 450L
private const val MAP_ZOOM_ANIMATION_MS = 200L
private const val MAP_RECENTER_DISTANCE_METERS = 1500.0
private const val MAP_FLING_DECAY_PER_MS = 0.0035f
private const val MAP_MIN_FLING_VELOCITY_PX_PER_MS = 0.06f
private const val MAP_MAX_FLING_VELOCITY_PX_PER_MS = 4f
private const val FRAME_INTERVAL_60_NANOS = 1_000_000_000L / 60L

private fun frameSlot60(elapsedNanos: Long): Long = elapsedNanos / FRAME_INTERVAL_60_NANOS

class MapZoomController {
    private var nativeZoomIn: (() -> Unit)? = null
    private var nativeZoomOut: (() -> Unit)? = null
    private var nativeAnimateToWgs84: ((Double, Double) -> Unit)? = null
    private var canvasZoomIn: (() -> Unit)? = null
    private var canvasZoomOut: (() -> Unit)? = null
    private var canvasAnimateToWgs84: ((Double, Double) -> Unit)? = null

    internal fun attachNative(
        onZoomIn: (() -> Unit)?,
        onZoomOut: (() -> Unit)?,
        onAnimateToWgs84: ((Double, Double) -> Unit)? = null
    ) {
        nativeZoomIn = onZoomIn
        nativeZoomOut = onZoomOut
        nativeAnimateToWgs84 = onAnimateToWgs84
    }

    internal fun attachCanvas(
        onZoomIn: (() -> Unit)?,
        onZoomOut: (() -> Unit)?,
        onAnimateToWgs84: ((Double, Double) -> Unit)? = null
    ) {
        canvasZoomIn = onZoomIn
        canvasZoomOut = onZoomOut
        canvasAnimateToWgs84 = onAnimateToWgs84
    }

    fun zoomIn() {
        nativeZoomIn?.invoke() ?: canvasZoomIn?.invoke()
    }

    fun zoomOut() {
        nativeZoomOut?.invoke() ?: canvasZoomOut?.invoke()
    }

    fun animateTo(latitudeWgs84: Double, longitudeWgs84: Double) {
        (nativeAnimateToWgs84 ?: canvasAnimateToWgs84)?.invoke(latitudeWgs84, longitudeWgs84)
    }
}

/**
 * Shared in-memory LRU tile cache + bounded IO fetcher used across LocationScreen and RouteScreen.
 */
private object MapTileStore {
    private const val USER_AGENT = "AeroLoc/1.0 (Android Location Tool)"
    private const val MAX_CACHE_KB = 32 * 1024
    private const val MAX_CONCURRENT_FETCHES = 6
    private const val RETRY_COOLDOWN_MS = 8_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchPermits = Semaphore(MAX_CONCURRENT_FETCHES)
    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
                .coerceAtLeast(1)
    }
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val failedAtMs = ConcurrentHashMap<String, Long>()
    private val consecutiveErrors = ConcurrentHashMap<TileProvider, AtomicInteger>()

    val revision = mutableIntStateOf(0)
    val providerHasError = mutableStateOf<Map<TileProvider, Boolean>>(emptyMap())

    private fun tileKey(provider: TileProvider, z: Int, tx: Int, ty: Int): String {
        val normX = if (provider.usesBd09) tx else Math.floorMod(tx, 1 shl z)
        return "${provider.id}/$z/$normX/$ty"
    }

    fun getCached(provider: TileProvider, z: Int, tx: Int, ty: Int): ImageBitmap? {
        return synchronized(cache) {
            cache.get(tileKey(provider, z, tx, ty))
        }
    }

    fun requestTile(provider: TileProvider, z: Int, tx: Int, ty: Int) {
        val url = MapProjection.buildTileUrl(provider, z, tx, ty) ?: return
        val key = tileKey(provider, z, tx, ty)
        if (getCached(provider, z, tx, ty) != null) return
        val lastFail = failedAtMs[key]
        if (lastFail != null && System.currentTimeMillis() - lastFail < RETRY_COOLDOWN_MS) return
        if (!inFlight.add(key)) return

        scope.launch {
            try {
                val bmp = fetchPermits.withPermit { downloadTile(url) }
                if (bmp != null) {
                    synchronized(cache) { cache.put(key, bmp) }
                    failedAtMs.remove(key)
                    consecutiveErrors.computeIfAbsent(provider) { AtomicInteger(0) }.set(0)
                    updateErrorFlag(provider, false)
                    scope.launch(Dispatchers.Main.immediate) {
                        revision.intValue = revision.intValue + 1
                    }
                } else {
                    failedAtMs[key] = System.currentTimeMillis()
                    val count = consecutiveErrors
                        .computeIfAbsent(provider) { AtomicInteger(0) }
                        .incrementAndGet()
                    if (count >= 3) updateErrorFlag(provider, true)
                }
            } finally {
                inFlight.remove(key)
            }
        }
    }

    private fun updateErrorFlag(provider: TileProvider, hasError: Boolean) {
        if (providerHasError.value[provider] == hasError) return
        scope.launch(Dispatchers.Main.immediate) {
            val current = providerHasError.value
            if (current[provider] != hasError) {
                providerHasError.value = current + (provider to hasError)
            }
        }
    }

    private fun downloadTile(urlString: String): ImageBitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "image/png,image/webp,image/*;q=0.9,*/*;q=0.8")
            }
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}

private class MapGestureState {
    var animationJob: Job? = null
    var flingJob: Job? = null
    var pendingTapJob: Job? = null
    var pendingLongPressJob: Job? = null
    var lastTapUpMs: Long = 0L
    var lastTapPos: Offset = Offset.Zero

    fun cancelAnimations() {
        animationJob?.cancel()
        animationJob = null
        flingJob?.cancel()
        flingJob = null
    }

    fun cancelPendingTap() {
        pendingTapJob?.cancel()
        pendingTapJob = null
    }

    fun cancelPendingLongPress() {
        pendingLongPressJob?.cancel()
        pendingLongPressJob = null
    }
}

/**
 * Native Jetpack Compose GPU Canvas interactive tile map picker.
 * Supports AMap (GCJ-02), Tencent (GCJ-02 TMS), Baidu (BD-09), and OSM (WGS-84),
 * with drag panning, fling inertia, pinch-to-zoom, delayed single-tap picking,
 * double-tap zoom, animated recentering, route overlays and shared cross-tab tile cache.
 */
@Composable
fun TileMapView(
    latitudeWgs84: Double,
    longitudeWgs84: Double,
    tileProvider: TileProvider,
    isDark: Boolean,
    frameRateLimitEnabled: Boolean = false,
    interactionEnabled: Boolean = true,
    onMapLongPressWgs84: ((Double, Double) -> Unit)? = null,
    waypoints: List<RouteWaypoint> = emptyList(),
    routeMode: Boolean = false,
    onMapTapWgs84: (Double, Double) -> Unit,
    zoomController: MapZoomController? = null,
    overlayTopPadding: Dp = 0.dp,
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val safeLat = CoordValidator.sanitizeLat(latitudeWgs84)
    val safeLng = CoordValidator.sanitizeLng(longitudeWgs84)

    var centerLat by remember { mutableDoubleStateOf(safeLat) }
    var centerLng by remember { mutableDoubleStateOf(safeLng) }
    var zoom by remember { mutableDoubleStateOf(13.0) }
    var hasInitializedCenter by remember { mutableStateOf(false) }
    var centeredTarget by remember { mutableStateOf<LatLng?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val latestTileProvider by rememberUpdatedState(tileProvider)
    val latestOnMapTap by rememberUpdatedState(onMapTapWgs84)
    val latestOnMapLongPress by rememberUpdatedState(onMapLongPressWgs84)
    val latestFrameRateLimitEnabled by rememberUpdatedState(frameRateLimitEnabled)
    val latestInteractionEnabled by rememberUpdatedState(interactionEnabled)
    val latestBottomInsetCss by rememberUpdatedState(bottomInset.value.toDouble())

    val gestureState = remember { MapGestureState() }
    val scope = rememberCoroutineScope()

    suspend fun animateMapProgress(
        durationMs: Long,
        easing: (Float) -> Float,
        onUpdate: (Float) -> Unit
    ) {
        val durationNanos = (durationMs.coerceAtLeast(1L) * 1_000_000.0)
        val startNanos = withFrameNanos { it }
        var lastSlot = -1L
        while (true) {
            val now = withFrameNanos { it }
            val progress = ((now - startNanos) / durationNanos).toFloat().coerceIn(0f, 1f)
            val slot = frameSlot60(now - startNanos)
            if (latestFrameRateLimitEnabled && progress < 1f && slot == lastSlot) {
                continue
            }
            lastSlot = slot
            onUpdate(easing(progress))
            if (progress >= 1f) break
        }
    }

    fun clampZoomFor(provider: TileProvider, value: Double): Double =
        value.coerceIn(
            MapProjection.minZoom(provider).toDouble(),
            MapProjection.maxZoom(provider).toDouble()
        )

    fun centerOnTarget(targetLat: Double, targetLng: Double) {
        val provider = latestTileProvider
        val z = clampZoomFor(provider, zoom)
        if (z != zoom) zoom = z
        val targetWorld = MapProjection.wgs84ToWorldCss(targetLat, targetLng, z, provider)
        val focusCenter = MapProjection.worldCssToWgs84(
            targetWorld.x,
            targetWorld.y + latestBottomInsetCss / 2.0,
            z,
            provider
        )
        if (CoordValidator.isValidLat(focusCenter.lat) && CoordValidator.isValidLng(focusCenter.lng)) {
            centerLat = focusCenter.lat
            centerLng = focusCenter.lng
        }
    }

    fun startPanToWgs84(targetLat: Double, targetLng: Double) {
        if (!latestInteractionEnabled) return
        val provider = latestTileProvider
        val z = clampZoomFor(provider, zoom)
        if (z != zoom) zoom = z
        val targetWorld = MapProjection.wgs84ToWorldCss(targetLat, targetLng, z, provider)
        val targetCenter = WorldPoint(
            targetWorld.x,
            targetWorld.y + latestBottomInsetCss / 2.0
        )
        val startCenter = MapProjection.wgs84ToWorldCss(centerLat, centerLng, z, provider)
        gestureState.cancelAnimations()
        gestureState.cancelPendingTap()
        centeredTarget = LatLng(targetLat, targetLng)
        hasInitializedCenter = true

        gestureState.animationJob = scope.launch {
            animateMapProgress(
                durationMs = MAP_PAN_ANIMATION_MS,
                easing = { t -> FastOutSlowInEasing.transform(t) }
            ) { progress ->
                val cx = startCenter.x + (targetCenter.x - startCenter.x) * progress
                val cy = startCenter.y + (targetCenter.y - startCenter.y) * progress
                val next = MapProjection.worldCssToWgs84(cx, cy, z, provider)
                if (CoordValidator.isValidLat(next.lat) && CoordValidator.isValidLng(next.lng)) {
                    centerLat = next.lat
                    centerLng = next.lng
                }
            }
        }
    }

    fun startZoomBy(delta: Double, anchorPos: Offset?) {
        val provider = latestTileProvider
        val oldZ = clampZoomFor(provider, zoom)
        val newZ = clampZoomFor(provider, oldZ + delta)
        if (abs(newZ - oldZ) < 1e-4) return
        if (oldZ != zoom) zoom = oldZ
        gestureState.cancelAnimations()

        val size = canvasSize
        val hasAnchor = anchorPos != null && size.width > 0 && size.height > 0
        val anchorLatLng: LatLng? = if (hasAnchor) {
            val oldCenterWorld = MapProjection.wgs84ToWorldCss(centerLat, centerLng, oldZ, provider)
            val ax = oldCenterWorld.x + (anchorPos.x - size.width / 2.0) / density
            val ay = oldCenterWorld.y + (anchorPos.y - size.height / 2.0) / density
            MapProjection.worldCssToWgs84(ax, ay, oldZ, provider)
        } else {
            null
        }
        val offsetCssX = if (hasAnchor) (anchorPos.x - size.width / 2.0) / density else 0.0
        val offsetCssY = if (hasAnchor) (anchorPos.y - size.height / 2.0) / density else 0.0

        gestureState.animationJob = scope.launch {
            animateMapProgress(
                durationMs = MAP_ZOOM_ANIMATION_MS,
                easing = { t -> FastOutSlowInEasing.transform(t) }
            ) { progress ->
                val z = oldZ + (newZ - oldZ) * progress
                zoom = z
                if (anchorLatLng != null) {
                    val anchorWorld = MapProjection.wgs84ToWorldCss(
                        anchorLatLng.lat,
                        anchorLatLng.lng,
                        z,
                        provider
                    )
                    val next = MapProjection.worldCssToWgs84(
                        anchorWorld.x - offsetCssX,
                        anchorWorld.y - offsetCssY,
                        z,
                        provider
                    )
                    if (CoordValidator.isValidLat(next.lat) && CoordValidator.isValidLng(next.lng)) {
                        centerLat = next.lat
                        centerLng = next.lng
                    }
                }
            }
        }
    }

    fun startFling(initialVelocityPxPerMs: Offset) {
        gestureState.flingJob?.cancel()
        gestureState.flingJob = scope.launch {
            var velocity = initialVelocityPxPerMs
            val startNanos = withFrameNanos { it }
            var lastAppliedNanos = 0L
            var lastSlot = -1L
            while (velocity.getDistance() > 0.02f) {
                val now = withFrameNanos { it }
                val slot = frameSlot60(now - startNanos)
                if (latestFrameRateLimitEnabled && slot == lastSlot) continue
                lastSlot = slot
                val dtMs = if (lastAppliedNanos == 0L) {
                    16f
                } else {
                    ((now - lastAppliedNanos) / 1_000_000f).coerceAtMost(50f)
                }
                lastAppliedNanos = now
                val provider = latestTileProvider
                val z = clampZoomFor(provider, zoom)
                val currentCenter = MapProjection.wgs84ToWorldCss(centerLat, centerLng, z, provider)
                val next = MapProjection.worldCssToWgs84(
                    currentCenter.x - velocity.x * dtMs / density,
                    currentCenter.y - velocity.y * dtMs / density,
                    z,
                    provider
                )
                if (CoordValidator.isValidLat(next.lat) && CoordValidator.isValidLng(next.lng)) {
                    centerLat = next.lat
                    centerLng = next.lng
                }
                velocity *= kotlin.math.exp(-MAP_FLING_DECAY_PER_MS * dtMs).toFloat()
            }
        }
    }

    fun applyDragPx(dragVec: Offset) {
        if (dragVec == Offset.Zero) return
        val provider = latestTileProvider
        val z = clampZoomFor(provider, zoom)
        val centerWorld = MapProjection.wgs84ToWorldCss(centerLat, centerLng, z, provider)
        val next = MapProjection.worldCssToWgs84(
            centerWorld.x - dragVec.x / density,
            centerWorld.y - dragVec.y / density,
            z,
            provider
        )
        if (CoordValidator.isValidLat(next.lat) && CoordValidator.isValidLng(next.lng)) {
            centerLat = next.lat
            centerLng = next.lng
        }
    }

    fun applyPinchStep(zoomChange: Float, panChange: Offset, centroid: Offset) {
        val size = canvasSize
        if (size.width <= 0 || size.height <= 0) return
        val provider = latestTileProvider
        val oldZ = clampZoomFor(provider, zoom)
        if (oldZ != zoom) zoom = oldZ
        if (!zoomChange.isFinite() || zoomChange <= 0f) return
        val minZ = MapProjection.minZoom(provider).toDouble()
        val maxZ = MapProjection.maxZoom(provider).toDouble()
        val newZ = (oldZ + ln(zoomChange.toDouble()) / ln(2.0)).coerceIn(minZ, maxZ)
        val oldCenterWorld = MapProjection.wgs84ToWorldCss(centerLat, centerLng, oldZ, provider)
        val halfW = size.width / 2.0
        val halfH = size.height / 2.0
        val anchorCssX = oldCenterWorld.x + (centroid.x - halfW) / density
        val anchorCssY = oldCenterWorld.y + (centroid.y - halfH) / density
        val scaleRatio = 2.0.pow(newZ - oldZ)
        val newAnchorX = anchorCssX * scaleRatio
        val newAnchorY = anchorCssY * scaleRatio
        val newCenterX = newAnchorX - (centroid.x - halfW + panChange.x) / density
        val newCenterY = newAnchorY - (centroid.y - halfH + panChange.y) / density
        val next = MapProjection.worldCssToWgs84(newCenterX, newCenterY, newZ, provider)
        if (CoordValidator.isValidLat(next.lat) && CoordValidator.isValidLng(next.lng)) {
            zoom = newZ
            centerLat = next.lat
            centerLng = next.lng
        }
    }

    fun screenToWgs84(pos: Offset): LatLng? {
        val size = canvasSize
        if (size.width <= 0 || size.height <= 0) return null
        val provider = latestTileProvider
        val z = clampZoomFor(provider, zoom)
        val centerWorld = MapProjection.wgs84ToWorldCss(centerLat, centerLng, z, provider)
        val wx = centerWorld.x + (pos.x - size.width / 2.0) / density
        val wy = centerWorld.y + (pos.y - size.height / 2.0) / density
        val result = MapProjection.worldCssToWgs84(wx, wy, z, provider)
        if (!CoordValidator.isValidLat(result.lat) || !CoordValidator.isValidLng(result.lng)) return null
        return result
    }

    // Keep zoom within provider bounds when switching tile providers.
    LaunchedEffect(tileProvider) {
        val minZ = MapProjection.minZoom(tileProvider).toDouble()
        val maxZ = MapProjection.maxZoom(tileProvider).toDouble()
        zoom = zoom.coerceIn(minZ, maxZ)
    }

    // Auto-center on initial load, large coordinate jumps, or when the provider changes before first center.
    LaunchedEffect(safeLat, safeLng) {
        val previous = centeredTarget
        val shouldCenter = !hasInitializedCenter || previous == null ||
            CoordTransform.haversineMeters(previous.lat, previous.lng, safeLat, safeLng) >
            MAP_RECENTER_DISTANCE_METERS
        if (shouldCenter) {
            gestureState.cancelAnimations()
            centerOnTarget(safeLat, safeLng)
            centeredTarget = LatLng(safeLat, safeLng)
            hasInitializedCenter = true
        }
    }

    // Keep the marker centered in the visible area above the bottom sheet while it moves.
    LaunchedEffect(bottomInset.value) {
        if (hasInitializedCenter) {
            gestureState.cancelAnimations()
            centerOnTarget(safeLat, safeLng)
            centeredTarget = LatLng(safeLat, safeLng)
        }
    }

    DisposableEffect(zoomController) {
        zoomController?.attachCanvas(
            onZoomIn = { if (latestInteractionEnabled) startZoomBy(1.0, null) },
            onZoomOut = { if (latestInteractionEnabled) startZoomBy(-1.0, null) },
            onAnimateToWgs84 = { lat, lng -> startPanToWgs84(lat, lng) }
        )
        onDispose {
            zoomController?.attachCanvas(null, null, null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            gestureState.cancelAnimations()
            gestureState.cancelPendingTap()
            gestureState.cancelPendingLongPress()
        }
    }

    val tileRevision = MapTileStore.revision.intValue
    val tileError = MapTileStore.providerHasError.value[tileProvider] == true

    val mapShape = RoundedCornerShape(18.dp)
    val mapBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        MiuixTheme.colorScheme.outline
    }
    val mapBgColor = if (isDark) Color(0xFF161618) else Color(0xFFF8F9FB)
    val gridLineColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF007AFF).copy(alpha = 0.10f)
    val accentColor = if (isDark) Color(0xFF2B8EFF) else Color(0xFF007AFF)
    val waypointColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val routeStartColor = Color(0xFF16A34A)
    val routeEndColor = Color(0xFFEF4444)
    val overlayScrim = if (isDark) Color(0xE60A0C0B) else Color(0xEBFFFFFF)
    val overlayTextColor = MiuixTheme.colorScheme.onSurface
    val warnColor = AtmosphericTokens.statusWarning(isDark)
    val routeLabelTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    val routeBadgeBgPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    }

    Box(
        modifier = modifier
            .clip(mapShape)
            .background(mapBgColor)
            .border(0.75.dp, mapBorderColor, mapShape)
            .onSizeChanged { canvasSize = it }
            .pointerInput(interactionEnabled, density) {
                if (!interactionEnabled) return@pointerInput
                val tapSlop = viewConfiguration.touchSlop * 0.65f
                val doubleTapSlop = MAP_DOUBLE_TAP_SLOP_DP * density
                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val downTimeMs = SystemClock.uptimeMillis()
                    val previousTapAge = downTimeMs - gestureState.lastTapUpMs
                    val isDoubleTapCandidate = previousTapAge in 0L..MAP_SINGLE_TAP_DELAY_MS &&
                        (down.position - gestureState.lastTapPos).getDistance() <= doubleTapSlop
                    gestureState.cancelPendingTap()
                    gestureState.cancelPendingLongPress()
                    gestureState.cancelAnimations()
                    if (!isDoubleTapCandidate) gestureState.lastTapUpMs = 0L

                    var hasDragged = false
                    var wasMultiTouch = false
                    var longPressTriggered = false
                    var lastSinglePos = down.position
                    var pendingPan = Offset.Zero
                    var pendingZoomFactor = 1f
                    var pendingPinchPan = Offset.Zero
                    var pendingPinchCentroid = down.position
                    var lastAppliedSlot = -1L
                    val velocitySamples = ArrayDeque<Pair<Long, Offset>>()
                    velocitySamples.add(downTimeMs to down.position)

                    if (latestOnMapLongPress != null) {
                        gestureState.pendingLongPressJob = scope.launch {
                            delay(longPressTimeoutMs)
                            gestureState.pendingLongPressJob = null
                            if (!hasDragged && !wasMultiTouch) {
                                longPressTriggered = true
                                gestureState.lastTapUpMs = 0L
                                gestureState.cancelPendingTap()
                                val point = screenToWgs84(down.position) ?: return@launch
                                latestOnMapLongPress?.invoke(point.lat, point.lng)
                            }
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }
                        val nowMs = SystemClock.uptimeMillis()
                        if (pressed.isEmpty()) {
                            val up = event.changes.firstOrNull()
                            if (up != null) {
                                lastSinglePos = up.position
                                velocitySamples.add(nowMs to up.position)
                                while (velocitySamples.size > 16) velocitySamples.removeFirst()
                            }
                            event.changes.forEach { it.consume() }
                            break
                        }
                        if (longPressTriggered) {
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        if (pressed.size >= 2) {
                            wasMultiTouch = true
                            gestureState.cancelPendingLongPress()
                            hasDragged = true
                            pendingPan = Offset.Zero
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (zoomChange.isFinite() && zoomChange > 0f) {
                                pendingZoomFactor *= zoomChange
                            }
                            pendingPinchPan += panChange
                            pendingPinchCentroid = centroid
                            val slot = frameSlot60((nowMs - downTimeMs) * 1_000_000L)
                            if (!latestFrameRateLimitEnabled || slot != lastAppliedSlot) {
                                applyPinchStep(pendingZoomFactor, pendingPinchPan, pendingPinchCentroid)
                                pendingZoomFactor = 1f
                                pendingPinchPan = Offset.Zero
                                lastAppliedSlot = slot
                            }
                            event.changes.forEach { it.consume() }
                        } else if (!wasMultiTouch) {
                            val change = pressed[0]
                            val delta = change.positionChange()
                            val dragVec = if (!hasDragged) {
                                val total = change.position - down.position
                                if (total.getDistance() > tapSlop) {
                                    hasDragged = true
                                    gestureState.cancelPendingLongPress()
                                    total
                                } else {
                                    Offset.Zero
                                }
                            } else {
                                delta
                            }
                            if (hasDragged) {
                                lastSinglePos = change.position
                                if (dragVec != Offset.Zero) pendingPan += dragVec
                                val slot = frameSlot60((nowMs - downTimeMs) * 1_000_000L)
                                if (!latestFrameRateLimitEnabled || slot != lastAppliedSlot) {
                                    if (pendingPan != Offset.Zero) {
                                        applyDragPx(pendingPan)
                                        pendingPan = Offset.Zero
                                    }
                                    lastAppliedSlot = slot
                                }
                                velocitySamples.add(nowMs to change.position)
                                while (velocitySamples.size > 1 &&
                                    nowMs - velocitySamples.first().first > 100L
                                ) {
                                    velocitySamples.removeFirst()
                                }
                                if (velocitySamples.size > 16) velocitySamples.removeFirst()
                                change.consume()
                            }
                        } else if (pendingZoomFactor != 1f || pendingPinchPan != Offset.Zero) {
                            applyPinchStep(pendingZoomFactor, pendingPinchPan, pendingPinchCentroid)
                            pendingZoomFactor = 1f
                            pendingPinchPan = Offset.Zero
                        }
                        event.changes.forEach { it.consume() }
                    }
                    gestureState.cancelPendingLongPress()

                    if (!wasMultiTouch) {
                        if (pendingPan != Offset.Zero) {
                            applyDragPx(pendingPan)
                            pendingPan = Offset.Zero
                        }
                        if (hasDragged && velocitySamples.size >= 2) {
                            val lastSample = velocitySamples.last()
                            var firstIdx = velocitySamples.indexOfFirst {
                                lastSample.first - it.first <= 100L
                            }
                            if (firstIdx < 0) firstIdx = 0
                            val firstSample = velocitySamples[firstIdx]
                            val dt = (lastSample.first - firstSample.first).toFloat()
                            if (dt > 0f) {
                                val velocity = (lastSample.second - firstSample.second) / dt
                                if (velocity.getDistance() >= MAP_MIN_FLING_VELOCITY_PX_PER_MS) {
                                    val clamped = Offset(
                                        velocity.x.coerceIn(
                                            -MAP_MAX_FLING_VELOCITY_PX_PER_MS,
                                            MAP_MAX_FLING_VELOCITY_PX_PER_MS
                                        ),
                                        velocity.y.coerceIn(
                                            -MAP_MAX_FLING_VELOCITY_PX_PER_MS,
                                            MAP_MAX_FLING_VELOCITY_PX_PER_MS
                                        )
                                    )
                                    startFling(clamped)
                                }
                            }
                        }
                    } else if (pendingZoomFactor != 1f || pendingPinchPan != Offset.Zero) {
                        applyPinchStep(pendingZoomFactor, pendingPinchPan, pendingPinchCentroid)
                    }

                    if (!hasDragged && !wasMultiTouch && !longPressTriggered) {
                        if (isDoubleTapCandidate) {
                            gestureState.lastTapUpMs = 0L
                            gestureState.cancelPendingTap()
                            startZoomBy(1.0, lastSinglePos)
                        } else {
                            val tapPos = lastSinglePos
                            gestureState.lastTapUpMs = SystemClock.uptimeMillis()
                            gestureState.lastTapPos = tapPos
                            gestureState.pendingTapJob = scope.launch {
                                delay(MAP_SINGLE_TAP_DELAY_MS)
                                gestureState.pendingTapJob = null
                                gestureState.lastTapUpMs = 0L
                                if (!latestInteractionEnabled) return@launch
                                val tapped = screenToWgs84(tapPos) ?: return@launch
                                latestOnMapTap(tapped.lat, tapped.lng)
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION")
            tileRevision

            val widthPx = size.width
            val heightPx = size.height
            if (widthPx <= 0f || heightPx <= 0f) return@Canvas

            val halfW = widthPx / 2.0
            val halfH = heightPx / 2.0
            val minZ = MapProjection.minZoom(tileProvider)
            val maxZ = MapProjection.maxZoom(tileProvider)
            val clampedZoom = zoom.coerceIn(minZ.toDouble(), maxZ.toDouble())
            val tileZ = floor(clampedZoom).toInt().coerceIn(minZ, maxZ)
            val zoomScale = 2.0.pow(clampedZoom - tileZ)
            val tileDrawPx = MapProjection.TILE_SIZE * density * zoomScale
            val centerWorldAtTileZ = MapProjection.wgs84ToWorldCss(
                centerLat,
                centerLng,
                tileZ.toDouble(),
                tileProvider
            )
            val halfCssW = (halfW / density) / zoomScale
            val halfCssH = (halfH / density) / zoomScale
            val minTx = floor((centerWorldAtTileZ.x - halfCssW) / MapProjection.TILE_SIZE).toInt()
            val maxTx = floor((centerWorldAtTileZ.x + halfCssW) / MapProjection.TILE_SIZE).toInt()
            val minTy = floor((centerWorldAtTileZ.y - halfCssH) / MapProjection.TILE_SIZE).toInt()
            val maxTy = floor((centerWorldAtTileZ.y + halfCssH) / MapProjection.TILE_SIZE).toInt()

            val gridStrokePx = 1f
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val leftF = (
                        halfW + (tx * MapProjection.TILE_SIZE - centerWorldAtTileZ.x) *
                            density * zoomScale
                        ).toFloat()
                    val topF = (
                        halfH + (ty * MapProjection.TILE_SIZE - centerWorldAtTileZ.y) *
                            density * zoomScale
                        ).toFloat()
                    val leftI = floor(leftF).toInt()
                    val topI = floor(topF).toInt()
                    val rightI = ceil(leftF + tileDrawPx.toFloat()).toInt()
                    val bottomI = ceil(topF + tileDrawPx.toFloat()).toInt()
                    val dstSize = IntSize(
                        (rightI - leftI).coerceAtLeast(1),
                        (bottomI - topI).coerceAtLeast(1)
                    )

                    val tileBitmap = MapTileStore.getCached(tileProvider, tileZ, tx, ty)
                    if (tileBitmap != null) {
                        drawImage(
                            image = tileBitmap,
                            dstOffset = IntOffset(leftI, topI),
                            dstSize = dstSize,
                            filterQuality = FilterQuality.Low
                        )
                    } else {
                        val step = tileDrawPx.toFloat() / 4f
                        for (g in 0..3) {
                            val gx = leftF + g * step
                            val gy = topF + g * step
                            drawLine(
                                color = gridLineColor,
                                start = Offset(gx, topF),
                                end = Offset(gx, topF + tileDrawPx.toFloat()),
                                strokeWidth = gridStrokePx
                            )
                            drawLine(
                                color = gridLineColor,
                                start = Offset(leftF, gy),
                                end = Offset(leftF + tileDrawPx.toFloat(), gy),
                                strokeWidth = gridStrokePx
                            )
                        }

                        if (tileZ > minZ) {
                            val parentZ = tileZ - 1
                            val ptx = Math.floorDiv(tx, 2)
                            val pty = Math.floorDiv(ty, 2)
                            val parentBmp = MapTileStore.getCached(tileProvider, parentZ, ptx, pty)
                            if (parentBmp != null) {
                                val subX = Math.floorMod(tx, 2)
                                val subY = Math.floorMod(ty, 2)
                                val halfBmpW = (parentBmp.width / 2).coerceAtLeast(1)
                                val halfBmpH = (parentBmp.height / 2).coerceAtLeast(1)
                                drawImage(
                                    image = parentBmp,
                                    srcOffset = IntOffset(subX * halfBmpW, subY * halfBmpH),
                                    srcSize = IntSize(halfBmpW, halfBmpH),
                                    dstOffset = IntOffset(leftI, topI),
                                    dstSize = dstSize,
                                    filterQuality = FilterQuality.Low
                                )
                            }
                        }

                        MapTileStore.requestTile(tileProvider, tileZ, tx, ty)
                    }
                }
            }

            val centerWorldNow = MapProjection.wgs84ToWorldCss(
                centerLat,
                centerLng,
                clampedZoom,
                tileProvider
            )
            fun wgs84ToScreen(lat: Double, lng: Double): Offset {
                val wp = MapProjection.wgs84ToWorldCss(lat, lng, clampedZoom, tileProvider)
                val sx = (halfW + (wp.x - centerWorldNow.x) * density).toFloat()
                val sy = (halfH + (wp.y - centerWorldNow.y) * density).toFloat()
                return Offset(sx, sy)
            }

            if (waypoints.isNotEmpty()) {
                val points = waypoints.mapNotNull { wp ->
                    if (CoordValidator.isValidLat(wp.latitude) &&
                        CoordValidator.isValidLng(wp.longitude)
                    ) {
                        wgs84ToScreen(wp.latitude, wp.longitude)
                    } else {
                        null
                    }
                }
                val nativeCanvas = drawContext.canvas.nativeCanvas
                fun drawPillBadge(
                    text: String,
                    center: Offset,
                    backgroundColor: Color,
                    fontSizePx: Float
                ) {
                    routeLabelTextPaint.textSize = fontSizePx
                    val textWidth = routeLabelTextPaint.measureText(text)
                    val fm = routeLabelTextPaint.fontMetrics
                    val textHeight = fm.descent - fm.ascent
                    val padH = 5.dp.toPx()
                    val padV = 2.dp.toPx()
                    val rect = RectF(
                        center.x - textWidth / 2f - padH,
                        center.y - textHeight / 2f - padV,
                        center.x + textWidth / 2f + padH,
                        center.y + textHeight / 2f + padV
                    )
                    routeBadgeBgPaint.color = backgroundColor.toArgb()
                    nativeCanvas.drawRoundRect(
                        rect,
                        rect.height() / 2f,
                        rect.height() / 2f,
                        routeBadgeBgPaint
                    )
                    routeLabelTextPaint.color = Color.White.toArgb()
                    nativeCanvas.drawText(
                        text,
                        center.x,
                        center.y - (fm.ascent + fm.descent) / 2f,
                        routeLabelTextPaint
                    )
                }

                if (points.size >= 2) {
                    val path = Path().apply {
                        moveTo(points[0].x, points[0].y)
                        for (i in 1 until points.size) {
                            lineTo(points[i].x, points[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = 0.85f),
                        style = Stroke(
                            width = 5.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = path,
                        color = accentColor.copy(alpha = 0.94f),
                        style = Stroke(
                            width = 3.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    val arrowSize = 8.5.dp.toPx()
                    val spacingPx = 110.dp.toPx()
                    val minArrowSegmentPx = 22.dp.toPx()
                    for (i in 0 until points.size - 1) {
                        val p1 = points[i]
                        val p2 = points[i + 1]
                        val seg = p2 - p1
                        val segLen = seg.getDistance()
                        if (segLen < minArrowSegmentPx) continue
                        val unit = Offset(seg.x / segLen, seg.y / segLen)
                        val perp = Offset(-unit.y, unit.x)
                        val arrowCount = (segLen / spacingPx).toInt().coerceIn(1, 4)
                        for (a in 0 until arrowCount) {
                            val t = (a + 0.5f) / arrowCount
                            val center = p1 + unit * (segLen * t)
                            val tip = center + unit * (arrowSize * 0.5f)
                            val back = center - unit * (arrowSize * 0.5f)
                            val left = back + perp * (arrowSize * 0.58f)
                            val right = back - perp * (arrowSize * 0.58f)
                            val arrowPath = Path().apply {
                                moveTo(left.x, left.y)
                                lineTo(tip.x, tip.y)
                                lineTo(right.x, right.y)
                            }
                            drawPath(
                                path = arrowPath,
                                color = Color.White.copy(alpha = 0.92f),
                                style = Stroke(
                                    width = 6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                            drawPath(
                                path = arrowPath,
                                color = accentColor.copy(alpha = 0.97f),
                                style = Stroke(
                                    width = 3.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                val markerRadius = 10.5.dp.toPx()
                val markerRing = 2.dp.toPx()
                points.forEachIndexed { idx, pt ->
                    val fillColor = when {
                        idx == 0 -> routeStartColor
                        idx == points.lastIndex -> routeEndColor
                        else -> waypointColor
                    }
                    drawCircle(
                        color = Color.White,
                        radius = markerRadius + markerRing,
                        center = pt
                    )
                    drawCircle(
                        color = fillColor,
                        radius = markerRadius,
                        center = pt
                    )
                    val numberText = "${idx + 1}"
                    routeLabelTextPaint.textSize =
                        (if (numberText.length > 1) 9.sp else 10.5.sp).toPx()
                    val numberMetrics = routeLabelTextPaint.fontMetrics
                    routeLabelTextPaint.color = Color.White.toArgb()
                    nativeCanvas.drawText(
                        numberText,
                        pt.x,
                        pt.y - (numberMetrics.ascent + numberMetrics.descent) / 2f,
                        routeLabelTextPaint
                    )
                    val badgeText = when {
                        points.size == 1 -> "起/终"
                        idx == 0 -> "起点"
                        idx == points.lastIndex -> "终点"
                        else -> null
                    }
                    if (badgeText != null) {
                        val placeAbove = pt.y > markerRadius + 40.dp.toPx()
                        val badgeCenter = Offset(
                            pt.x,
                            if (placeAbove) {
                                pt.y - markerRadius - 16.dp.toPx()
                            } else {
                                pt.y + markerRadius + 16.dp.toPx()
                            }
                        )
                        drawPillBadge(
                            text = badgeText,
                            center = badgeCenter,
                            backgroundColor = fillColor.copy(alpha = 0.96f),
                            fontSizePx = 9.sp.toPx()
                        )
                    }
                }
            }

            val markerOffset = wgs84ToScreen(safeLat, safeLng)
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = 14.dp.toPx(),
                center = markerOffset
            )
            drawCircle(color = Color.White, radius = 9.dp.toPx(), center = markerOffset)
            drawCircle(color = accentColor, radius = 6.5.dp.toPx(), center = markerOffset)
        }

        if (tileError) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        bottom = bottomInset + 10.dp
                    ),
                shape = CircleShape,
                color = overlayScrim,
                contentColor = overlayTextColor,
                border = BorderStroke(0.75.dp, warnColor.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(warnColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "瓦片加载受限 · 可在「图源」页切换或手动输入",
                        color = overlayTextColor,
                        style = MiuixTheme.textStyles.footnote2
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 10.dp + overlayTopPadding),
            shape = CircleShape,
            color = overlayScrim,
            contentColor = overlayTextColor,
            border = BorderStroke(0.75.dp, mapBorderColor)
        ) {
            Text(
                text = if (routeMode) {
                    "点击地图添加航点 · ${tileProvider.label}"
                } else {
                    "点击地图选点 · ${tileProvider.label}"
                },
                color = overlayTextColor,
                style = MiuixTheme.textStyles.footnote2,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
                .clip(RoundedCornerShape(topStart = 6.dp))
                .background(Color(0xA6111315))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = MapProjection.attributionFor(tileProvider),
                color = Color(0xE0F2F4F7),
                style = MiuixTheme.textStyles.footnote2.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                )
            )
        }
    }
}
