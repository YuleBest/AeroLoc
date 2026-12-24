package io.github.aeroloc.xposed.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserManager
import io.github.aeroloc.xposed.model.AppOverride
import io.github.aeroloc.xposed.model.CoordSystem
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.FavoriteLocation
import io.github.aeroloc.xposed.model.HookedTargetSnapshot
import io.github.aeroloc.xposed.model.InstalledAppInfo
import io.github.aeroloc.xposed.model.LoopMode
import io.github.aeroloc.xposed.model.MockConfig
import io.github.aeroloc.xposed.model.RouteWaypoint
import io.github.aeroloc.xposed.model.SearchProvider
import io.github.aeroloc.xposed.model.TileProvider
import io.github.aeroloc.xposed.model.XposedEngineStatus
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import io.github.libxposed.service.HookedTarget
import io.github.libxposed.service.HotReloadResult
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object AeroLocRepository {
    private const val LOCAL_DISK_FLUSH_INTERVAL_MS = 5_000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val registrationLock = Any()

    // 单线程偏好写入队列：配合单调递增的 revision 防止乱序覆盖
    private val prefsWriteExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "AeroLoc-PrefsWriter").apply { isDaemon = true }
    }
    private var lastWrittenRemoteRevision: Long = -1L
    private var lastWrittenLocalRevision: Long = -1L

    private var appContext: Context? = null
    @Volatile
    private var xposedService: XposedService? = null
    @Volatile
    private var remotePrefs: SharedPreferences? = null
    @Volatile
    private var serviceRegistered = false
    @Volatile
    private var localStateLoaded = false
    @Volatile
    private var localReconciledWithRemote = false
    @Volatile
    private var lastLocalDiskFlushMs: Long = 0L

    private val _config = MutableStateFlow(MockConfig())
    val config: StateFlow<MockConfig> = _config.asStateFlow()

    private val _engineStatus = MutableStateFlow(XposedEngineStatus(selinuxStatus = readSelinuxStatus()))
    val engineStatus: StateFlow<XposedEngineStatus> = _engineStatus.asStateFlow()

    private val _coordSystem = MutableStateFlow(CoordSystem.WGS84)
    val coordSystem: StateFlow<CoordSystem> = _coordSystem.asStateFlow()

    private val _tileProvider = MutableStateFlow(TileProvider.AMAP_STANDARD)
    val tileProvider: StateFlow<TileProvider> = _tileProvider.asStateFlow()

    private val _favorites = MutableStateFlow<List<FavoriteLocation>>(emptyList())
    val favorites: StateFlow<List<FavoriteLocation>> = _favorites.asStateFlow()

    private val _favoriteApps = MutableStateFlow<Set<String>>(emptySet())
    val favoriteApps: StateFlow<Set<String>> = _favoriteApps.asStateFlow()

    private val _installedAppsCache = MutableStateFlow<List<InstalledAppInfo>?>(null)
    val installedAppsCache: StateFlow<List<InstalledAppInfo>?> = _installedAppsCache.asStateFlow()

    private val _locateOnStartEnabled = MutableStateFlow(true)
    val locateOnStartEnabled: StateFlow<Boolean> = _locateOnStartEnabled.asStateFlow()

    private val _persistentNotificationEnabled = MutableStateFlow(false)
    val persistentNotificationEnabled: StateFlow<Boolean> = _persistentNotificationEnabled.asStateFlow()

    private val _waypoints = MutableStateFlow<List<RouteWaypoint>>(emptyList())
    val waypoints: StateFlow<List<RouteWaypoint>> = _waypoints.asStateFlow()

    private val _canUndoWaypoints = MutableStateFlow(false)
    val canUndoWaypoints: StateFlow<Boolean> = _canUndoWaypoints.asStateFlow()

    private val waypointUndoStack = ArrayDeque<List<RouteWaypoint>>()
    private const val MAX_WAYPOINT_UNDO = 20

    private val _routeSpeedMps = MutableStateFlow(1.4f)
    val routeSpeedMps: StateFlow<Float> = _routeSpeedMps.asStateFlow()

    private val _loopMode = MutableStateFlow(LoopMode.LOOP)
    val loopMode: StateFlow<LoopMode> = _loopMode.asStateFlow()

    private val _joystickOpacity = MutableStateFlow(0.88f)
    val joystickOpacity: StateFlow<Float> = _joystickOpacity.asStateFlow()

    private val _joystickSizeDp = MutableStateFlow(148f)
    val joystickSizeDp: StateFlow<Float> = _joystickSizeDp.asStateFlow()

    private val _darkModeOverride = MutableStateFlow(-1)
    val darkModeOverride: StateFlow<Int> = _darkModeOverride.asStateFlow()

    private val _monetEnabled = MutableStateFlow(false)
    val monetEnabled: StateFlow<Boolean> = _monetEnabled.asStateFlow()

    private val _themePaletteStyle = MutableStateFlow(ThemePaletteStyle.TonalSpot)
    val themePaletteStyle: StateFlow<ThemePaletteStyle> = _themePaletteStyle.asStateFlow()

    private val _themeColorSpec = MutableStateFlow(ThemeColorSpec.Spec2021)
    val themeColorSpec: StateFlow<ThemeColorSpec> = _themeColorSpec.asStateFlow()

    private val _monospaceFontEnabled = MutableStateFlow(true)
    val monospaceFontEnabled: StateFlow<Boolean> = _monospaceFontEnabled.asStateFlow()

    private val _mapFrameRateLimitEnabled = MutableStateFlow(false)
    val mapFrameRateLimitEnabled: StateFlow<Boolean> = _mapFrameRateLimitEnabled.asStateFlow()

    private val _backgroundBlurEnabled = MutableStateFlow(true)
    val backgroundBlurEnabled: StateFlow<Boolean> = _backgroundBlurEnabled.asStateFlow()

    private val _defaultSearchProvider = MutableStateFlow(SearchProvider.TENCENT)
    val defaultSearchProvider: StateFlow<SearchProvider> = _defaultSearchProvider.asStateFlow()

    private val _amapApiKey = MutableStateFlow("")
    val amapApiKey: StateFlow<String> = _amapApiKey.asStateFlow()

    private val _tencentApiKey = MutableStateFlow("")
    val tencentApiKey: StateFlow<String> = _tencentApiKey.asStateFlow()

    private val _tencentMapSdkKey = MutableStateFlow("")
    val tencentMapSdkKey: StateFlow<String> = _tencentMapSdkKey.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        ensureLocalStateLoaded(app)
        registerXposedServiceIfNeeded()
    }

    private fun ensureLocalStateLoaded(app: Context) {
        if (!isUserUnlocked(app)) return
        if (!localStateLoaded) {
            localStateLoaded = true
            loadLocalUiState(app)
            if (remotePrefs == null) {
                readConfigFromPrefs(getLocalFallbackPrefs(app))?.let { loaded ->
                    _config.value = loaded
                }
            }
        }
        // Direct Boot 解锁后补对账：RemotePreferences 若在解锁前已绑定，此处统一收敛
        val rp = remotePrefs
        if (rp != null && !localReconciledWithRemote) {
            val localFallback = getLocalFallbackPrefs(app)
            if (localFallback != null) {
                runCatching {
                    reconcileLocalAndRemote(rp, localFallback)
                    markSyncHealthy()
                }.onFailure { err ->
                    recordSyncError("解锁后配置对账失败: ${err.message}")
                }
            }
        }
    }

    fun isUserUnlocked(context: Context): Boolean {
        val um = context.getSystemService(UserManager::class.java)
        return um?.isUserUnlocked ?: true
    }

    private fun getLocalUiPrefs(context: Context): SharedPreferences? {
        if (!isUserUnlocked(context)) return null
        return context.getSharedPreferences(ConfigKeys.LOCAL_UI_PREFS, Context.MODE_PRIVATE)
    }

    private fun getLocalFallbackPrefs(context: Context): SharedPreferences? {
        if (!isUserUnlocked(context)) return null
        return context.getSharedPreferences(ConfigKeys.PREFS_GROUP, Context.MODE_PRIVATE)
    }

    fun retryServiceRegistration() {
        appContext?.let { ensureLocalStateLoaded(it) }
        registerXposedServiceIfNeeded(force = xposedService == null)
        refreshEngineStatus()
    }

    private fun registerXposedServiceIfNeeded(force: Boolean = false) {
        synchronized(registrationLock) {
            if (serviceRegistered && !force) return
            runCatching {
                XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
                    override fun onServiceBind(service: XposedService) {
                        xposedService = service
                        appContext?.let { ensureLocalStateLoaded(it) }
                        runCatching {
                            val rp = service.getRemotePreferences(ConfigKeys.PREFS_GROUP)
                            remotePrefs = rp
                            val localFallback = appContext?.let { getLocalFallbackPrefs(it) }
                            reconcileLocalAndRemote(rp, localFallback)
                            markSyncHealthy()
                        }.onFailure { err ->
                            recordSyncError("RemotePreferences 绑定/同步失败: ${err.message}")
                        }
                        refreshEngineStatus()
                    }

                    override fun onServiceDied(service: XposedService) {
                        synchronized(registrationLock) {
                            if (xposedService === service) {
                                xposedService = null
                                remotePrefs = null
                                localReconciledWithRemote = false
                            }
                            serviceRegistered = false
                        }
                        _engineStatus.update {
                            it.copy(
                                connected = false,
                                runningTargets = emptyList(),
                                selinuxStatus = readSelinuxStatus(),
                            )
                        }
                    }
                },)
                // 仅在 registerListener 成功返回后才置注册完成标记
                serviceRegistered = true
            }.onFailure { err ->
                serviceRegistered = false
                recordSyncError("XposedService 注册失败: ${err.message}")
            }
        }
    }

    /**
     * Revision-based conflict resolution between local fallback prefs and RemotePreferences.
     */
    private fun reconcileLocalAndRemote(
        rp: SharedPreferences,
        localPrefs: SharedPreferences? = appContext?.let { getLocalFallbackPrefs(it) },
    ) {
        if (localPrefs != null) {
            localReconciledWithRemote = true
        }
        val pendingLocalSync = localPrefs?.getBoolean(ConfigKeys.KEY_PENDING_LOCAL_SYNC, false) ?: false
        val localDiskCfg = readConfigFromPrefs(localPrefs)
        val memCfg = _config.value
        val localCfg = if (localDiskCfg != null && localDiskCfg.revision > memCfg.revision) {
            localDiskCfg
        } else {
            memCfg
        }
        val remoteCfg = readConfigFromPrefs(rp)

        if (remoteCfg == null || pendingLocalSync || localCfg.revision > remoteCfg.revision) {
            _config.value = localCfg
            enqueueRemoteSnapshotWrite(rp, localCfg)
            localPrefs?.let { lp ->
                enqueueLocalSnapshotWrite(lp, localCfg, pendingLocalSync = false)
            }
        } else {
            _config.value = remoteCfg
            prefsWriteExecutor.execute {
                if (remoteCfg.revision > lastWrittenRemoteRevision) {
                    lastWrittenRemoteRevision = remoteCfg.revision
                }
            }
            localPrefs?.let { lp ->
                enqueueLocalSnapshotWrite(lp, remoteCfg, pendingLocalSync = false)
            }
        }
    }

    private fun markSyncHealthy() {
        _engineStatus.update { it.copy(syncHealthy = true, lastSyncError = null) }
    }

    private fun recordSyncError(message: String) {
        _engineStatus.update { it.copy(syncHealthy = false, lastSyncError = message) }
    }

    fun refreshEngineStatus() {
        appContext?.let { ensureLocalStateLoaded(it) }
        val svc = xposedService
        val selinux = readSelinuxStatus()
        if (svc == null) {
            _engineStatus.update {
                it.copy(
                    connected = false,
                    selinuxStatus = selinux,
                    runningTargets = emptyList(),
                )
            }
            return
        }
        runCatching {
            val api = svc.apiVersion
            val props = svc.frameworkProperties
            val targets = if (api >= XposedService.API_102) {
                svc.runningTargets.map { target ->
                    HookedTargetSnapshot(
                        processName = target.processName,
                        uid = target.uid,
                        pid = target.pid,
                        stateName = target.state.name,
                        loadedVersionCode = target.loadedVersionCode,
                        rawTarget = target,
                    )
                }
            } else {
                emptyList()
            }
            _engineStatus.update { prev ->
                prev.copy(
                    connected = true,
                    apiVersion = api,
                    frameworkName = svc.frameworkName,
                    frameworkVersion = svc.frameworkVersion,
                    frameworkVersionCode = svc.frameworkVersionCode,
                    hasSystemCap = (props and XposedService.PROP_CAP_SYSTEM) != 0L,
                    hasRemoteCap = (props and XposedService.PROP_CAP_REMOTE) != 0L,
                    scope = svc.scope,
                    runningTargets = targets,
                    selinuxStatus = selinux,
                )
            }
        }.onFailure { err ->
            _engineStatus.update {
                it.copy(
                    selinuxStatus = selinux,
                    lastHotReloadMessage = "状态刷新异常: ${err.message}",
                )
            }
        }
    }

    private fun postToMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun triggerHotReload(targetSnapshot: HookedTargetSnapshot, onComplete: (String) -> Unit = {}) {
        val svc = xposedService
        val target = targetSnapshot.rawTarget as? HookedTarget
        if (svc == null || target == null) {
            postToMain { onComplete("XposedService 未就绪") }
            return
        }
        if (svc.apiVersion < XposedService.API_102) {
            postToMain { onComplete("当前框架 API ${svc.apiVersion} 不支持热重载 (需要 API 102)") }
            return
        }
        runCatching {
            val extras = Bundle().apply {
                putLong("trigger_timestamp", System.currentTimeMillis())
                putString("source", "aeroloc_ui")
            }
            svc.hotReloadModule(target, extras) { reloadedTarget, result ->
                val msg = when (result.status) {
                    HotReloadResult.Status.SUCCEEDED -> "${reloadedTarget.processName} 热重载成功"
                    HotReloadResult.Status.FAILED -> "${reloadedTarget.processName} 热重载失败: ${result.message ?: "旧模块拒绝重载"}"
                    HotReloadResult.Status.UNSUPPORTED -> "${reloadedTarget.processName} 不支持热重载"
                    HotReloadResult.Status.IN_PROGRESS -> "${reloadedTarget.processName} 正在热重载中"
                    HotReloadResult.Status.PROCESS_DIED -> "${reloadedTarget.processName} 进程已退出"
                }
                _engineStatus.update { it.copy(lastHotReloadMessage = msg) }
                refreshEngineStatus()
                mainHandler.post { onComplete(msg) }
            }
        }.onFailure { err ->
            val msg = "热重载请求异常: ${err.message}"
            _engineStatus.update { it.copy(lastHotReloadMessage = msg) }
            mainHandler.post { onComplete(msg) }
        }
    }

    /**
     * L3: Aggregates all per-target hot reload callbacks and invokes [onComplete] ONCE with a combined summary.
     */
    fun triggerHotReloadAll(onComplete: (String) -> Unit = {}) {
        val targets = _engineStatus.value.runningTargets
        if (targets.isEmpty()) {
            postToMain { onComplete("当前没有运行中的 Hook 目标进程") }
            return
        }
        val remaining = AtomicInteger(targets.size)
        val results = Collections.synchronizedList(mutableListOf<String>())
        targets.forEach { target ->
            triggerHotReload(target) { msg ->
                results.add(msg)
                if (remaining.decrementAndGet() == 0) {
                    val summary = synchronized(results) { results.joinToString("；") }
                    _engineStatus.update { it.copy(lastHotReloadMessage = summary) }
                    postToMain { onComplete(summary) }
                }
            }
        }
    }

    fun updateConfig(transform: (MockConfig) -> MockConfig) {
        val next = _config.updateAndGet { current ->
            val updated = transform(current)
            CoordValidator.sanitizeConfig(
                updated.copy(
                    revision = current.revision + 1L,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
        syncConfig(next)
    }

    /**
     * Lightweight atomic live coordinate update path for continuous joystick & route ticks.
     * Funnels RemotePreferences and local fallback writes through [prefsWriteExecutor] with
     * monotonic revision guards so out-of-order writes can never clobber a newer revision.
     */
    fun updateLiveCoordinates(
        latitude: Double,
        longitude: Double,
        altitude: Double = _config.value.altitude,
        speed: Float = _config.value.speed,
        bearing: Float = _config.value.bearing,
        forceLocalFlush: Boolean = false,
    ) {
        if (!CoordValidator.isValidLat(latitude) || !CoordValidator.isValidLng(longitude)) {
            return
        }
        val safeAlt = if (CoordValidator.isValidAlt(altitude)) altitude else _config.value.altitude
        val safeSpeed = CoordValidator.sanitizeSpeed(speed, _config.value.speed)
        val safeBearing = CoordValidator.sanitizeBearing(bearing, _config.value.bearing)

        val next = _config.updateAndGet { current ->
            current.copy(
                revision = current.revision + 1L,
                updatedAt = System.currentTimeMillis(),
                latitude = latitude,
                longitude = longitude,
                altitude = safeAlt,
                speed = safeSpeed,
                bearing = safeBearing,
            )
        }

        val rp = remotePrefs
        val hasRemote = rp != null
        if (rp != null) {
            enqueueRemoteLiveWrite(rp, next)
        }

        val now = SystemClock.elapsedRealtime()
        val shouldFlushDisk = forceLocalFlush ||
            !hasRemote ||
            safeSpeed <= 0.01f ||
            (now - lastLocalDiskFlushMs) >= LOCAL_DISK_FLUSH_INTERVAL_MS
        if (shouldFlushDisk) {
            lastLocalDiskFlushMs = now
            appContext?.let { ctx ->
                getLocalFallbackPrefs(ctx)?.let { lp ->
                    enqueueLocalSnapshotWrite(lp, next, pendingLocalSync = !hasRemote)
                }
            }
        }
    }

    /**
     * 磁贴快速开关等即时场景：在写入队列上串行执行同步 commit()，避免进程随即被杀丢失最后一笔配置。
     */
    fun flushLocalConfigSync() {
        val ctx = appContext ?: return
        val lp = getLocalFallbackPrefs(ctx) ?: return
        val cfg = _config.value
        val pending = remotePrefs == null
        runCatching {
            prefsWriteExecutor.submit(
                java.util.concurrent.Callable {
                    if (cfg.revision >= lastWrittenLocalRevision) {
                        pushConfigToPrefs(lp, cfg, pendingLocalSync = pending, useCommit = true)
                        lastWrittenLocalRevision = cfg.revision
                    }
                },
            ).get(3, TimeUnit.SECONDS)
        }.onFailure { err ->
            recordSyncError("本地配置同步落盘失败: ${err.message}")
        }.let { }
    }

    fun flushLocalConfigNow() {
        val cfg = _config.value
        lastLocalDiskFlushMs = SystemClock.elapsedRealtime()
        val pending = remotePrefs == null
        appContext?.let { ctx ->
            getLocalFallbackPrefs(ctx)?.let { lp ->
                enqueueLocalSnapshotWrite(lp, cfg, pendingLocalSync = pending)
            }
        }
    }

    fun toggleTargetPackage(packageName: String, enabled: Boolean) {
        updateConfig { current ->
            val updated = current.targetPackages.toMutableSet()
            if (enabled) updated.add(packageName) else updated.remove(packageName)
            current.copy(targetPackages = updated)
        }
    }

    fun setAppOverride(override: AppOverride) {
        val safe = CoordValidator.sanitizeOverride(override)
        updateConfig { current ->
            val nextOverrides = current.appOverrides.toMutableMap()
            nextOverrides[safe.packageName] = safe
            val nextTargets = current.targetPackages.toMutableSet().apply { add(safe.packageName) }
            current.copy(targetPackages = nextTargets, appOverrides = nextOverrides)
        }
    }

    fun removeAppOverride(packageName: String) {
        updateConfig { current ->
            val nextOverrides = current.appOverrides.toMutableMap()
            nextOverrides.remove(packageName)
            current.copy(appOverrides = nextOverrides)
        }
    }

    private fun syncConfig(config: MockConfig) {
        val rp = remotePrefs
        val hasRemote = rp != null
        if (rp != null) {
            enqueueRemoteSnapshotWrite(rp, config)
        }
        lastLocalDiskFlushMs = SystemClock.elapsedRealtime()
        appContext?.let { ctx ->
            getLocalFallbackPrefs(ctx)?.let { lp ->
                enqueueLocalSnapshotWrite(lp, config, pendingLocalSync = !hasRemote)
            }
        }
    }

    private fun enqueueRemoteLiveWrite(rp: SharedPreferences, config: MockConfig) {
        prefsWriteExecutor.execute {
            if (config.revision < lastWrittenRemoteRevision) return@execute
            runCatching {
                pushLivePacketToPrefs(rp, config)
                lastWrittenRemoteRevision = config.revision
                markSyncHealthy()
            }.onFailure { err ->
                recordSyncError("实时坐标推送失败: ${err.message}")
            }
        }
    }

    private fun enqueueRemoteSnapshotWrite(rp: SharedPreferences, config: MockConfig) {
        prefsWriteExecutor.execute {
            if (config.revision < lastWrittenRemoteRevision) return@execute
            runCatching {
                pushConfigToPrefs(rp, config, useCommit = true)
                lastWrittenRemoteRevision = config.revision
                markSyncHealthy()
            }.onFailure { err ->
                recordSyncError("远程配置同步失败: ${err.message}")
            }
        }
    }

    private fun enqueueLocalSnapshotWrite(
        lp: SharedPreferences,
        config: MockConfig,
        pendingLocalSync: Boolean,
    ) {
        prefsWriteExecutor.execute {
            if (config.revision < lastWrittenLocalRevision) return@execute
            runCatching {
                pushConfigToPrefs(lp, config, pendingLocalSync = pendingLocalSync)
                lastWrittenLocalRevision = config.revision
            }.onFailure { err ->
                recordSyncError("本地配置落盘失败: ${err.message}")
            }
        }
    }

    /**
     * Single atomic putString write for live coordinate ticks to RemotePreferences.
     * Uses synchronous commit() on prefsWriteExecutor so write failures are never silently dropped.
     */
    private fun pushLivePacketToPrefs(prefs: SharedPreferences, config: MockConfig) {
        val packet = ConfigPacketCodec.encodeLivePacket(config)
        val committed = prefs.edit()
            .putString(ConfigKeys.KEY_LIVE_PACKET, packet)
            .commit()
        if (!committed) {
            val msg = "RemotePreferences commit() 返回 false (live rev=${config.revision})"
            recordSyncError(msg)
            throw IllegalStateException(msg)
        }
    }

    /**
     * Single atomic putString write for full configuration snapshots.
     * Uses synchronous commit() for RemotePreferences and apply() for local fallback prefs.
     */
    private fun pushConfigToPrefs(
        prefs: SharedPreferences,
        config: MockConfig,
        pendingLocalSync: Boolean? = null,
        useCommit: Boolean = false,
    ) {
        val snapshotJson = ConfigPacketCodec.encodeConfigSnapshot(config)
        val editor = prefs.edit()
            .putString(ConfigKeys.KEY_CONFIG_SNAPSHOT, snapshotJson)
        if (pendingLocalSync != null) {
            editor.putBoolean(ConfigKeys.KEY_PENDING_LOCAL_SYNC, pendingLocalSync)
        }
        if (useCommit) {
            val committed = editor.commit()
            if (!committed) {
                val msg = "RemotePreferences commit() 返回 false (snapshot rev=${config.revision})"
                recordSyncError(msg)
                throw IllegalStateException(msg)
            }
        } else {
            editor.apply()
        }
    }

    private fun readConfigFromPrefs(prefs: SharedPreferences?): MockConfig? {
        if (prefs == null) return null
        val snapshotRaw = runCatching { prefs.getString(ConfigKeys.KEY_CONFIG_SNAPSHOT, null) }.getOrNull()
        val liveRaw = runCatching { prefs.getString(ConfigKeys.KEY_LIVE_PACKET, null) }.getOrNull()

        var resolved = ConfigPacketCodec.decodeConfigSnapshot(snapshotRaw)
        val live = ConfigPacketCodec.decodeLivePacket(liveRaw)
        if (resolved != null) {
            if (live != null && live.rev >= resolved.revision) {
                resolved = resolved.copy(
                    revision = live.rev,
                    updatedAt = live.ts,
                    latitude = live.lat,
                    longitude = live.lng,
                    altitude = live.alt,
                    speed = live.speed,
                    bearing = live.bearing,
                )
            }
            return resolved
        }

        // 缺少 v1 快照时回退读取旧版散键
        val all = runCatching { prefs.all }.getOrDefault(emptyMap())
        if (all.isEmpty()) return null

        val overrides = mutableMapOf<String, AppOverride>()
        all.forEach { (k, v) ->
            if (k.startsWith(ConfigKeys.KEY_APP_OVERRIDE_PREFIX) && v is String) {
                val pkg = k.removePrefix(ConfigKeys.KEY_APP_OVERRIDE_PREFIX)
                AppOverride.parse(pkg, v)?.let { overrides[pkg] = it }
            }
        }
        val legacyLat = CoordValidator.parseFiniteDouble(prefs.getString(ConfigKeys.KEY_LAT, null))
            ?: ConfigKeys.DEFAULT_LAT
        val legacyLng = CoordValidator.parseFiniteDouble(prefs.getString(ConfigKeys.KEY_LNG, null))
            ?: ConfigKeys.DEFAULT_LNG
        val legacyAlt = CoordValidator.parseFiniteDouble(prefs.getString(ConfigKeys.KEY_ALT, null))
            ?: ConfigKeys.DEFAULT_ALT

        val legacy = CoordValidator.sanitizeConfig(
            MockConfig(
                revision = live?.rev ?: 0L,
                updatedAt = live?.ts ?: 0L,
                enabled = prefs.getBoolean(ConfigKeys.KEY_ENABLED, false),
                latitude = live?.lat ?: legacyLat,
                longitude = live?.lng ?: legacyLng,
                altitude = live?.alt ?: legacyAlt,
                accuracy = prefs.getFloat(ConfigKeys.KEY_ACCURACY, ConfigKeys.DEFAULT_ACCURACY),
                speed = live?.speed ?: prefs.getFloat(ConfigKeys.KEY_SPEED, 0f),
                bearing = live?.bearing ?: prefs.getFloat(ConfigKeys.KEY_BEARING, 0f),
                jitterEnabled = prefs.getBoolean(ConfigKeys.KEY_JITTER_ENABLED, true),
                targetPackages = prefs.getStringSet(ConfigKeys.KEY_TARGET_PACKAGES, emptySet())?.toSet() ?: emptySet(),
                blockCellInfo = prefs.getBoolean(ConfigKeys.KEY_BLOCK_CELL_INFO, true),
                blockWifiScan = prefs.getBoolean(ConfigKeys.KEY_BLOCK_WIFI_SCAN, true),
                blockNmea = prefs.getBoolean(ConfigKeys.KEY_BLOCK_NMEA, true),
                spoofSystemNlp = prefs.getBoolean(ConfigKeys.KEY_SPOOF_SYSTEM_NLP, true),
                appOverrides = overrides,
            ),
        )
        return legacy
    }

    // === 本地 UI 偏好 ===

    fun setCoordSystem(system: CoordSystem) {
        _coordSystem.value = system
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_COORD_SYSTEM, system.name)?.apply() }
    }

    fun setTileProvider(provider: TileProvider) {
        _tileProvider.value = provider
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_TILE_PROVIDER, provider.id)?.apply() }
    }

    fun setRouteSpeedMps(speedMps: Float) {
        val clamped = if (speedMps.isFinite()) speedMps.coerceIn(0.5f, 40f) else 1.4f
        _routeSpeedMps.value = clamped
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putFloat(ConfigKeys.KEY_SPEED_MPS, clamped)?.apply() }
    }

    fun setLoopMode(mode: LoopMode) {
        _loopMode.value = mode
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_LOOP_MODE, mode.name)?.apply() }
    }

    fun setJoystickOpacity(opacity: Float) {
        val clamped = if (opacity.isFinite()) opacity.coerceIn(0.35f, 1.0f) else 0.88f
        _joystickOpacity.value = clamped
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putFloat(ConfigKeys.KEY_JOYSTICK_OPACITY, clamped)?.apply() }
    }

    fun setJoystickSizeDp(sizeDp: Float) {
        val clamped = if (sizeDp.isFinite()) sizeDp.coerceIn(112f, 200f) else 148f
        _joystickSizeDp.value = clamped
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putFloat(ConfigKeys.KEY_JOYSTICK_SIZE, clamped)?.apply() }
    }

    fun setDarkModeOverride(mode: Int) {
        _darkModeOverride.value = mode
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putInt(ConfigKeys.KEY_DARK_MODE_OVERRIDE, mode)?.apply() }
    }

    fun setMonetEnabled(enabled: Boolean) {
        _monetEnabled.value = enabled
        appContext?.let {
            getLocalUiPrefs(it)?.edit()?.putBoolean(ConfigKeys.KEY_MONET_ENABLED, enabled)?.apply()
        }
    }

    fun setThemePaletteStyle(style: ThemePaletteStyle) {
        _themePaletteStyle.value = style
        appContext?.let {
            getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_THEME_PALETTE_STYLE, style.name)?.apply()
        }
    }

    fun setThemeColorSpec(spec: ThemeColorSpec) {
        _themeColorSpec.value = spec
        appContext?.let {
            getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_THEME_COLOR_SPEC, spec.name)?.apply()
        }
    }

    fun setMonospaceFontEnabled(enabled: Boolean) {
        _monospaceFontEnabled.value = enabled
        appContext?.let {
            getLocalUiPrefs(it)?.edit()
                ?.putBoolean(ConfigKeys.KEY_MONOSPACE_FONT_ENABLED, enabled)?.apply()
        }
    }

    fun setMapFrameRateLimitEnabled(enabled: Boolean) {
        _mapFrameRateLimitEnabled.value = enabled
        appContext?.let {
            getLocalUiPrefs(it)?.edit()
                ?.putBoolean(ConfigKeys.KEY_MAP_FRAME_RATE_LIMIT_ENABLED, enabled)?.apply()
        }
    }

    fun setBackgroundBlurEnabled(enabled: Boolean) {
        _backgroundBlurEnabled.value = enabled
        appContext?.let {
            getLocalUiPrefs(it)?.edit()
                ?.putBoolean(ConfigKeys.KEY_BACKGROUND_BLUR_ENABLED, enabled)?.apply()
        }
    }

    fun setLocateOnStartEnabled(enabled: Boolean) {
        _locateOnStartEnabled.value = enabled
        appContext?.let {
            getLocalUiPrefs(it)?.edit()
                ?.putBoolean(ConfigKeys.KEY_LOCATE_ON_START_ENABLED, enabled)?.apply()
        }
    }

    fun setPersistentNotificationEnabled(enabled: Boolean) {
        _persistentNotificationEnabled.value = enabled
        appContext?.let {
            getLocalUiPrefs(it)?.edit()
                ?.putBoolean(ConfigKeys.KEY_PERSISTENT_NOTIFICATION_ENABLED, enabled)?.apply()
        }
    }

    fun setDefaultSearchProvider(provider: SearchProvider) {
        _defaultSearchProvider.value = provider
        appContext?.let {
            getLocalUiPrefs(it)?.edit()
                ?.putString(ConfigKeys.KEY_DEFAULT_SEARCH_PROVIDER, provider.name)?.apply()
        }
    }

    fun setAmapApiKey(key: String) {
        val trimmed = key.trim()
        _amapApiKey.value = trimmed
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_AMAP_API_KEY, trimmed)?.apply() }
    }

    fun setTencentApiKey(key: String) {
        val trimmed = key.trim()
        _tencentApiKey.value = trimmed
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_TENCENT_API_KEY, trimmed)?.apply() }
    }

    fun setTencentMapSdkKey(key: String) {
        val trimmed = key.trim()
        _tencentMapSdkKey.value = trimmed
        appContext?.let {
            getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_TENCENT_MAP_SDK_KEY, trimmed)?.apply()
        }
    }

    fun exportConfigBackup(scopes: BackupScopeSelection): String {
        return ConfigBackupCodec.encode(
            backup = ConfigBackup(
                favorites = FavoriteBackup(
                    locations = _favorites.value.toList(),
                    apps = _favoriteApps.value.toSet(),
                    waypoints = _waypoints.value.toList(),
                ),
                apiKeys = ApiKeyBackup(
                    amapKey = _amapApiKey.value,
                    tencentSearchKey = _tencentApiKey.value,
                    tencentMapSdkKey = _tencentMapSdkKey.value,
                ),
                settings = SettingsBackup(
                    coordSystem = _coordSystem.value,
                    tileProvider = _tileProvider.value,
                    defaultSearchProvider = _defaultSearchProvider.value,
                    locateOnStartEnabled = _locateOnStartEnabled.value,
                    persistentNotificationEnabled = _persistentNotificationEnabled.value,
                    routeSpeedMps = _routeSpeedMps.value,
                    loopMode = _loopMode.value,
                    joystickOpacity = _joystickOpacity.value,
                    joystickSizeDp = _joystickSizeDp.value,
                    darkModeOverride = _darkModeOverride.value,
                    monetEnabled = _monetEnabled.value,
                    themePaletteStyle = _themePaletteStyle.value.name,
                    themeColorSpec = _themeColorSpec.value.name,
                    monospaceFontEnabled = _monospaceFontEnabled.value,
                    mapFrameRateLimitEnabled = _mapFrameRateLimitEnabled.value,
                    backgroundBlurEnabled = _backgroundBlurEnabled.value,
                    engine = _config.value,
                ),
            ),
            scopes = scopes,
        )
    }

    /**
     * Applies only the scopes selected by [scopes] and present in [backup].
     * Engine settings go through [updateConfig] so revision increments and syncs to RemotePreferences.
     */
    fun importConfigBackup(backup: ConfigBackup, scopes: BackupScopeSelection) {
        if (scopes.favorites) {
            backup.favorites?.let { fav ->
                _favorites.value = fav.locations.toList()
                persistFavorites(fav.locations)
                _favoriteApps.value = fav.apps.toSet()
                persistFavoriteApps(fav.apps)
                val beforeWaypoints = _waypoints.value
                if (beforeWaypoints != fav.waypoints) {
                    pushWaypointUndo(beforeWaypoints)
                    _waypoints.value = fav.waypoints.toList()
                    persistWaypoints(fav.waypoints)
                }
            }
        }

        if (scopes.apiKeys) {
            backup.apiKeys?.let { keys ->
                keys.amapKey?.let { setAmapApiKey(it) }
                keys.tencentSearchKey?.let { setTencentApiKey(it) }
                keys.tencentMapSdkKey?.let { setTencentMapSdkKey(it) }
            }
        }

        if (scopes.settings) {
            backup.settings?.let { s ->
                setCoordSystem(s.coordSystem)
                setTileProvider(s.tileProvider)
                setDefaultSearchProvider(s.defaultSearchProvider)
                setLocateOnStartEnabled(s.locateOnStartEnabled)
                setPersistentNotificationEnabled(s.persistentNotificationEnabled)
                setRouteSpeedMps(s.routeSpeedMps)
                setLoopMode(s.loopMode)
                setJoystickOpacity(s.joystickOpacity)
                setJoystickSizeDp(s.joystickSizeDp)
                setDarkModeOverride(s.darkModeOverride)
                setMonetEnabled(s.monetEnabled)
                runCatching { ThemePaletteStyle.valueOf(s.themePaletteStyle) }.getOrNull()
                    ?.let { setThemePaletteStyle(it) }
                runCatching { ThemeColorSpec.valueOf(s.themeColorSpec) }.getOrNull()
                    ?.let { setThemeColorSpec(it) }
                setMonospaceFontEnabled(s.monospaceFontEnabled)
                setMapFrameRateLimitEnabled(s.mapFrameRateLimitEnabled)
                setBackgroundBlurEnabled(s.backgroundBlurEnabled)
                s.engine?.let { imported ->
                    updateConfig {
                        imported.copy(
                            targetPackages = imported.targetPackages.toSet(),
                            appOverrides = imported.appOverrides.mapValues { (_, ov) -> ov.copy() },
                        )
                    }
                }
            }
        }
    }

    fun nextFavoritePointName(): String {
        val regex = Regex("^收藏点 (\\d+)$")
        val maxIndex = _favorites.value
            .mapNotNull { regex.matchEntire(it.name.trim())?.groupValues?.getOrNull(1)?.toIntOrNull() }
            .maxOrNull() ?: 0
        return "收藏点 ${maxIndex + 1}"
    }

    fun addFavorite(name: String, lat: Double, lng: Double, alt: Double) {
        if (!CoordValidator.isValidLat(lat) || !CoordValidator.isValidLng(lng)) return
        val safeAlt = CoordValidator.sanitizeAlt(alt)
        val item = FavoriteLocation(UUID.randomUUID().toString(), name.trim().ifEmpty { "收藏点" }, lat, lng, safeAlt)
        val updated = listOf(item) + _favorites.value
        _favorites.value = updated
        persistFavorites(updated)
    }

    fun toggleFavoriteApp(packageName: String) {
        if (packageName.isBlank()) return
        val updated = _favoriteApps.value.toMutableSet()
        if (!updated.remove(packageName)) updated.add(packageName)
        _favoriteApps.value = updated
        persistFavoriteApps(updated)
    }

    fun saveInstalledAppsCache(apps: List<InstalledAppInfo>) {
        _installedAppsCache.value = apps
        val arr = JSONArray()
        apps.forEach { app ->
            arr.put(JSONObject().apply {
                put("packageName", app.packageName)
                put("appName", app.appName)
                put("isSystem", app.isSystem)
            },)
        }
        appContext?.let { ctx ->
            getLocalUiPrefs(ctx)?.edit()
                ?.putString(ConfigKeys.KEY_INSTALLED_APPS_CACHE_JSON, arr.toString())?.apply()
        }
    }

    private fun persistFavoriteApps(packages: Set<String>) {
        appContext?.let {
            getLocalUiPrefs(it)?.edit()
                ?.putStringSet(ConfigKeys.KEY_FAVORITE_APPS, packages.toSet())?.apply()
        }
    }

    fun updateFavorite(id: String, name: String, lat: Double, lng: Double, alt: Double) {
        if (!CoordValidator.isValidLat(lat) || !CoordValidator.isValidLng(lng)) return
        val current = _favorites.value
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return
        val safeAlt = CoordValidator.sanitizeAlt(alt)
        val safeName = name.trim().ifEmpty { "收藏点" }
        val updated = current.toMutableList().also { list ->
            list[index] = list[index].copy(
                name = safeName,
                latitude = lat,
                longitude = lng,
                altitude = safeAlt,
            )
        }
        _favorites.value = updated
        persistFavorites(updated)
    }

    fun removeFavorite(id: String) {
        val updated = _favorites.value.filterNot { it.id == id }
        _favorites.value = updated
        persistFavorites(updated)
    }

    private fun pushWaypointUndo(before: List<RouteWaypoint>) {
        waypointUndoStack.addLast(before)
        while (waypointUndoStack.size > MAX_WAYPOINT_UNDO) {
            waypointUndoStack.removeFirst()
        }
        _canUndoWaypoints.value = true
    }

    fun addWaypoint(lat: Double, lng: Double, label: String = "") {
        if (!CoordValidator.isValidLat(lat) || !CoordValidator.isValidLng(lng)) return
        val before = _waypoints.value
        val index = before.size + 1
        val wp = RouteWaypoint(UUID.randomUUID().toString(), lat, lng, label.ifBlank { "航点 $index" })
        val updated = before + wp
        pushWaypointUndo(before)
        _waypoints.value = updated
        persistWaypoints(updated)
    }

    fun removeWaypoint(id: String) {
        val before = _waypoints.value
        val updated = before.filterNot { it.id == id }
        if (updated.size == before.size) return
        pushWaypointUndo(before)
        _waypoints.value = updated
        persistWaypoints(updated)
    }

    fun clearWaypoints() {
        val before = _waypoints.value
        if (before.isEmpty()) return
        pushWaypointUndo(before)
        _waypoints.value = emptyList()
        persistWaypoints(emptyList())
    }

    fun undoWaypoints(): Boolean {
        val previous = waypointUndoStack.removeLastOrNull() ?: return false
        _waypoints.value = previous
        _canUndoWaypoints.value = waypointUndoStack.isNotEmpty()
        persistWaypoints(previous)
        return true
    }

    private fun persistFavorites(items: List<FavoriteLocation>) {
        val arr = JSONArray()
        items.forEach { fav ->
            arr.put(JSONObject().apply {
                put("id", fav.id)
                put("name", fav.name)
                put("lat", fav.latitude)
                put("lng", fav.longitude)
                put("alt", fav.altitude)
            },)
        }
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_FAVORITES_JSON, arr.toString())?.apply() }
    }

    private fun persistWaypoints(items: List<RouteWaypoint>) {
        val arr = JSONArray()
        items.forEach { wp ->
            arr.put(JSONObject().apply {
                put("id", wp.id)
                put("lat", wp.latitude)
                put("lng", wp.longitude)
                put("label", wp.label)
            },)
        }
        appContext?.let { getLocalUiPrefs(it)?.edit()?.putString(ConfigKeys.KEY_WAYPOINTS_JSON, arr.toString())?.apply() }
    }

    private fun loadLocalUiState(context: Context) {
        val prefs = getLocalUiPrefs(context) ?: return
        _coordSystem.value = runCatching {
            CoordSystem.valueOf(prefs.getString(ConfigKeys.KEY_COORD_SYSTEM, CoordSystem.WGS84.name)!!)
        }.getOrDefault(CoordSystem.WGS84)

        val tileId = prefs.getString(ConfigKeys.KEY_TILE_PROVIDER, TileProvider.AMAP_STANDARD.id)
        _tileProvider.value = TileProvider.entries.firstOrNull { it.id == tileId } ?: TileProvider.AMAP_STANDARD

        _routeSpeedMps.value = prefs.getFloat(ConfigKeys.KEY_SPEED_MPS, 1.4f)
            .let { if (it.isFinite()) it.coerceIn(0.5f, 40f) else 1.4f }
        _loopMode.value = runCatching {
            LoopMode.valueOf(prefs.getString(ConfigKeys.KEY_LOOP_MODE, LoopMode.LOOP.name)!!)
        }.getOrDefault(LoopMode.LOOP)
        _joystickOpacity.value = prefs.getFloat(ConfigKeys.KEY_JOYSTICK_OPACITY, 0.88f)
            .let { if (it.isFinite()) it.coerceIn(0.35f, 1.0f) else 0.88f }
        _joystickSizeDp.value = prefs.getFloat(ConfigKeys.KEY_JOYSTICK_SIZE, 148f)
            .let { if (it.isFinite()) it.coerceIn(112f, 200f) else 148f }
        _darkModeOverride.value = prefs.getInt(ConfigKeys.KEY_DARK_MODE_OVERRIDE, -1)
        _monetEnabled.value = prefs.getBoolean(ConfigKeys.KEY_MONET_ENABLED, false)
        _themePaletteStyle.value = runCatching {
            ThemePaletteStyle.valueOf(
                prefs.getString(ConfigKeys.KEY_THEME_PALETTE_STYLE, ThemePaletteStyle.TonalSpot.name)!!,
            )
        }.getOrDefault(ThemePaletteStyle.TonalSpot)
        _themeColorSpec.value = runCatching {
            ThemeColorSpec.valueOf(
                prefs.getString(ConfigKeys.KEY_THEME_COLOR_SPEC, ThemeColorSpec.Spec2021.name)!!,
            )
        }.getOrDefault(ThemeColorSpec.Spec2021)
        _monospaceFontEnabled.value = prefs.getBoolean(ConfigKeys.KEY_MONOSPACE_FONT_ENABLED, true)
        _mapFrameRateLimitEnabled.value = prefs.getBoolean(
            ConfigKeys.KEY_MAP_FRAME_RATE_LIMIT_ENABLED,
            false,
        )
        _backgroundBlurEnabled.value = prefs.getBoolean(ConfigKeys.KEY_BACKGROUND_BLUR_ENABLED, true)
        _defaultSearchProvider.value = runCatching {
            SearchProvider.valueOf(prefs.getString(ConfigKeys.KEY_DEFAULT_SEARCH_PROVIDER, SearchProvider.TENCENT.name)!!)
        }.getOrDefault(SearchProvider.TENCENT)
        _amapApiKey.value = prefs.getString(ConfigKeys.KEY_AMAP_API_KEY, "").orEmpty().trim()
        _tencentApiKey.value = prefs.getString(ConfigKeys.KEY_TENCENT_API_KEY, "").orEmpty().trim()
        _tencentMapSdkKey.value = prefs.getString(ConfigKeys.KEY_TENCENT_MAP_SDK_KEY, "").orEmpty().trim()
        _locateOnStartEnabled.value = prefs.getBoolean(ConfigKeys.KEY_LOCATE_ON_START_ENABLED, true)
        _persistentNotificationEnabled.value = prefs.getBoolean(ConfigKeys.KEY_PERSISTENT_NOTIFICATION_ENABLED, false)
        _favoriteApps.value = prefs.getStringSet(ConfigKeys.KEY_FAVORITE_APPS, emptySet())
            ?.toSet()
            ?: emptySet()

        val appsCacheJson = prefs.getString(ConfigKeys.KEY_INSTALLED_APPS_CACHE_JSON, null)
        if (!appsCacheJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(appsCacheJson)
                val list = mutableListOf<InstalledAppInfo>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val pkg = obj.optString("packageName", "")
                    if (pkg.isBlank()) continue
                    list.add(
                        InstalledAppInfo(
                            packageName = pkg,
                            appName = obj.optString("appName", pkg),
                            isSystem = obj.optBoolean("isSystem", false),
                        ),
                    )
                }
                _installedAppsCache.value = list
            }.onFailure {
                _installedAppsCache.value = null
            }
        } else {
            _installedAppsCache.value = null
        }

        val favJson = prefs.getString(ConfigKeys.KEY_FAVORITES_JSON, null)
        if (!favJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(favJson)
                val list = mutableListOf<FavoriteLocation>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val lat = obj.getDouble("lat")
                    val lng = obj.getDouble("lng")
                    if (!CoordValidator.isValidLat(lat) || !CoordValidator.isValidLng(lng)) continue
                    val alt = CoordValidator.sanitizeAlt(obj.optDouble("alt", ConfigKeys.DEFAULT_ALT))
                    list.add(
                        FavoriteLocation(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "收藏点"),
                            latitude = lat,
                            longitude = lng,
                            altitude = alt,
                        ),
                    )
                }
                _favorites.value = list
            }.let { }
        } else {
            val defaults = listOf(
                FavoriteLocation("seed_bj", "北京 · 天安门广场", 39.904200, 116.407400, 44.0),
                FavoriteLocation("seed_sh", "上海 · 陆家嘴", 31.239700, 121.499800, 12.0),
                FavoriteLocation("seed_tk", "东京 · 东京塔", 35.658581, 139.745433, 21.0),
            )
            _favorites.value = defaults
            persistFavorites(defaults)
        }

        val wpJson = prefs.getString(ConfigKeys.KEY_WAYPOINTS_JSON, null)
        if (!wpJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(wpJson)
                val list = mutableListOf<RouteWaypoint>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val lat = obj.getDouble("lat")
                    val lng = obj.getDouble("lng")
                    if (!CoordValidator.isValidLat(lat) || !CoordValidator.isValidLng(lng)) continue
                    list.add(
                        RouteWaypoint(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            latitude = lat,
                            longitude = lng,
                            label = obj.optString("label", "航点 ${i + 1}"),
                        ),
                    )
                }
                _waypoints.value = list
            }.let { }
        }
    }

    /**
     * Read-only SELinux status check. Never modifies SELinux and never guesses when unreadable.
     */
    fun readSelinuxStatus(): String {
        val reflected = runCatching {
            val clazz = Class.forName("android.os.SELinux")
            val isEnabled = clazz.getMethod("isSELinuxEnabled").invoke(null) as? Boolean ?: false
            if (!isEnabled) return@runCatching "Disabled"
            val isEnforced = clazz.getMethod("isSELinuxEnforced").invoke(null) as? Boolean ?: true
            if (isEnforced) "Enforcing" else "Permissive"
        }.getOrNull()
        if (reflected != null) return reflected

        return runCatching {
            val f = File("/sys/fs/selinux/enforce")
            if (!f.exists()) return@runCatching "未知 (无读取权限)"
            when (f.readText().trim()) {
                "1" -> "Enforcing"
                "0" -> "Permissive"
                else -> "未知 (无读取权限)"
            }
        }.getOrDefault("未知 (无读取权限)")
    }
}
