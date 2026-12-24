package io.github.aeroloc.xposed.data

import io.github.aeroloc.xposed.model.CoordSystem
import io.github.aeroloc.xposed.model.CoordValidator
import io.github.aeroloc.xposed.model.FavoriteLocation
import io.github.aeroloc.xposed.model.LoopMode
import io.github.aeroloc.xposed.model.MockConfig
import io.github.aeroloc.xposed.model.RouteWaypoint
import io.github.aeroloc.xposed.model.SearchProvider
import io.github.aeroloc.xposed.model.TileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BackupScopeSelection(
    val favorites: Boolean = true,
    val apiKeys: Boolean = true,
    val settings: Boolean = true,
) {
    val isAnySelected: Boolean get() = favorites || apiKeys || settings

    fun intersect(other: BackupScopeSelection): BackupScopeSelection = BackupScopeSelection(
        favorites = favorites && other.favorites,
        apiKeys = apiKeys && other.apiKeys,
        settings = settings && other.settings,
    )

    companion object {
        val ALL = BackupScopeSelection()
    }
}

data class FavoriteBackup(
    val locations: List<FavoriteLocation>,
    val apps: Set<String>,
    val waypoints: List<RouteWaypoint>
)

data class ApiKeyBackup(
    val amapKey: String? = null,
    val tencentSearchKey: String? = null,
    val tencentMapSdkKey: String? = null,
)

data class SettingsBackup(
    val coordSystem: CoordSystem = CoordSystem.WGS84,
    val tileProvider: TileProvider = TileProvider.AMAP_STANDARD,
    val defaultSearchProvider: SearchProvider = SearchProvider.TENCENT,
    val locateOnStartEnabled: Boolean = true,
    val persistentNotificationEnabled: Boolean = false,
    val routeSpeedMps: Float = 1.4f,
    val loopMode: LoopMode = LoopMode.LOOP,
    val joystickOpacity: Float = 0.88f,
    val joystickSizeDp: Float = 148f,
    val darkModeOverride: Int = -1,
    val monetEnabled: Boolean = false,
    val themePaletteStyle: String = "TonalSpot",
    val themeColorSpec: String = "Spec2021",
    val monospaceFontEnabled: Boolean = true,
    val mapFrameRateLimitEnabled: Boolean = false,
    val backgroundBlurEnabled: Boolean = true,
    val engine: MockConfig? = null,
)

/**
 * Immutable snapshot used both as export input and parsed import result.
 * A null section means that scope is not present in this backup file.
 */
data class ConfigBackup(
    val exportedAt: Long = 0L,
    val favorites: FavoriteBackup? = null,
    val apiKeys: ApiKeyBackup? = null,
    val settings: SettingsBackup? = null,
) {
    val availableScopes: BackupScopeSelection
        get() = BackupScopeSelection(
            favorites = favorites != null,
            apiKeys = apiKeys != null,
            settings = settings != null,
        )
}

/**
 * Pure-JVM codec for user-facing config backups (JSON file / clipboard).
 * Only selected scopes are written; unknown fields are ignored on read.
 */
object ConfigBackupCodec {
    const val FORMAT_TAG = "aeroloc-config-backup"
    const val VERSION = 1
    const val MAX_BACKUP_CHARS = 8 * 1024 * 1024

    private const val MAX_LIST_ITEMS = 10_000
    private const val MAX_ID_LEN = 128
    private const val MAX_TEXT_LEN = 200
    private const val MAX_KEY_LEN = 512

    fun encode(
        backup: ConfigBackup,
        scopes: BackupScopeSelection = BackupScopeSelection.ALL,
        exportedAt: Long = System.currentTimeMillis(),
    ): String {
        require(scopes.isAnySelected) { "至少选择一个导出范围" }

        val includeFavorites = scopes.favorites && backup.favorites != null
        val includeApiKeys = scopes.apiKeys && backup.apiKeys != null
        val includeSettings = scopes.settings && backup.settings != null
        require(includeFavorites || includeApiKeys || includeSettings) {
            "所选范围没有可导出的数据"
        }

        val root = JSONObject()
        root.put("format", FORMAT_TAG)
        root.put("version", VERSION)
        root.put("exportedAt", exportedAt)
        root.put(
            "scopes",
            JSONObject().apply {
                put("favorites", includeFavorites)
                put("apiKeys", includeApiKeys)
                put("settings", includeSettings)
            },
        )

        if (includeFavorites) {
            val fav = backup.favorites
            val locations = JSONArray()
            fav.locations.forEach { item ->
                locations.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("lat", item.latitude)
                        put("lng", item.longitude)
                        put("alt", item.altitude)
                    },
                )
            }
            val apps = JSONArray()
            fav.apps.filter { it.isNotBlank() }.sorted().forEach { apps.put(it) }
            val waypoints = JSONArray()
            fav.waypoints.forEach { wp ->
                waypoints.put(
                    JSONObject().apply {
                        put("id", wp.id)
                        put("lat", wp.latitude)
                        put("lng", wp.longitude)
                        put("label", wp.label)
                    },
                )
            }
            root.put(
                "favorites",
                JSONObject().apply {
                    put("locations", locations)
                    put("apps", apps)
                    put("waypoints", waypoints)
                },
            )
        }

        if (includeApiKeys) {
            val keys = backup.apiKeys
            root.put(
                "apiKeys",
                JSONObject().apply {
                    put("amap", keys.amapKey.orEmpty())
                    put("tencentSearch", keys.tencentSearchKey.orEmpty())
                    put("tencentMapSdk", keys.tencentMapSdkKey.orEmpty())
                },
            )
        }

        if (includeSettings) {
            val s = backup.settings
            root.put(
                "settings",
                JSONObject().apply {
                    put("coordSystem", s.coordSystem.name)
                    put("tileProvider", s.tileProvider.id)
                    put("defaultSearchProvider", s.defaultSearchProvider.name)
                    put("locateOnStartEnabled", s.locateOnStartEnabled)
                    put("persistentNotificationEnabled", s.persistentNotificationEnabled)
                    put("routeSpeedMps", s.routeSpeedMps.toDouble())
                    put("loopMode", s.loopMode.name)
                    put("joystickOpacity", s.joystickOpacity.toDouble())
                    put("joystickSizeDp", s.joystickSizeDp.toDouble())
                    put("darkModeOverride", s.darkModeOverride)
                    put("monetEnabled", s.monetEnabled)
                    put("themePaletteStyle", s.themePaletteStyle)
                    put("themeColorSpec", s.themeColorSpec)
                    put("monospaceFontEnabled", s.monospaceFontEnabled)
                    put("mapFrameRateLimitEnabled", s.mapFrameRateLimitEnabled)
                    put("backgroundBlurEnabled", s.backgroundBlurEnabled)
                    s.engine?.let { engine ->
                        put("engine", JSONObject(ConfigPacketCodec.encodeConfigSnapshot(engine)))
                    }
                },
            )
        }

        return root.toString()
    }

    @Throws(IllegalArgumentException::class)
    fun decode(raw: String): ConfigBackup {
        require(raw.isNotBlank()) { "备份内容为空" }
        require(raw.length <= MAX_BACKUP_CHARS) { "备份文件过大" }

        val root = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalArgumentException("不是有效的 JSON 内容")
        }
        if (root.optCleanString("format") != FORMAT_TAG) {
            throw IllegalArgumentException("不是 AeroLoc 配置备份文件")
        }
        val version = root.optInt("version", 1)
        if (version < 1 || version > VERSION) {
            throw IllegalArgumentException("不支持的备份版本：$version")
        }

        val scopesObj = root.optJSONObject("scopes")
        fun scopeEnabled(name: String): Boolean =
            scopesObj?.optBoolean(name, true) ?: true

        val favorites = root.optJSONObject("favorites")
            ?.takeIf { scopeEnabled("favorites") }
            ?.let { parseFavorites(it) }
        val apiKeys = root.optJSONObject("apiKeys")
            ?.takeIf { scopeEnabled("apiKeys") }
            ?.let { parseApiKeys(it) }
            ?.takeIf { it.amapKey != null || it.tencentSearchKey != null || it.tencentMapSdkKey != null }
        val settings = root.optJSONObject("settings")
            ?.takeIf { scopeEnabled("settings") }
            ?.let { parseSettings(it) }

        if (favorites == null && apiKeys == null && settings == null) {
            throw IllegalArgumentException("备份文件中不包含任何有效的数据范围")
        }

        return ConfigBackup(
            exportedAt = root.optLong("exportedAt", 0L).coerceAtLeast(0L),
            favorites = favorites,
            apiKeys = apiKeys,
            settings = settings,
        )
    }

    private fun parseFavorites(obj: JSONObject): FavoriteBackup {
        val usedIds = HashSet<String>()
        val locations = mutableListOf<FavoriteLocation>()
        obj.optJSONArray("locations")?.let { arr ->
            val count = minOf(arr.length(), MAX_LIST_ITEMS)
            for (i in 0 until count) {
                val item = arr.optJSONObject(i) ?: continue
                val lat = finiteDouble(item.opt("lat")) ?: continue
                val lng = finiteDouble(item.opt("lng")) ?: continue
                if (!CoordValidator.isValidLat(lat) || !CoordValidator.isValidLng(lng)) continue
                val alt = CoordValidator.sanitizeAlt(
                    finiteDouble(item.opt("alt")) ?: ConfigKeys.DEFAULT_ALT,
                )
                val id = uniqueId(item.optCleanString("id"), usedIds)
                val name = item.optCleanString("name").trim().take(MAX_TEXT_LEN).ifEmpty { "收藏点" }
                locations.add(FavoriteLocation(id, name, lat, lng, alt))
            }
        }

        val apps = LinkedHashSet<String>()
        obj.optJSONArray("apps")?.let { arr ->
            val count = minOf(arr.length(), MAX_LIST_ITEMS)
            for (i in 0 until count) {
                val raw = arr.opt(i) as? String ?: continue
                val pkg = raw.trim().take(MAX_TEXT_LEN)
                if (pkg.isNotBlank()) apps.add(pkg)
            }
        }

        val waypoints = mutableListOf<RouteWaypoint>()
        obj.optJSONArray("waypoints")?.let { arr ->
            val count = minOf(arr.length(), MAX_LIST_ITEMS)
            for (i in 0 until count) {
                val item = arr.optJSONObject(i) ?: continue
                val lat = finiteDouble(item.opt("lat")) ?: continue
                val lng = finiteDouble(item.opt("lng")) ?: continue
                if (!CoordValidator.isValidLat(lat) || !CoordValidator.isValidLng(lng)) continue
                val id = uniqueId(item.optCleanString("id"), usedIds)
                val label = item.optCleanString("label").trim().take(MAX_TEXT_LEN)
                    .ifEmpty { "航点 ${waypoints.size + 1}" }
                waypoints.add(RouteWaypoint(id, lat, lng, label))
            }
        }

        return FavoriteBackup(locations, apps, waypoints)
    }

    private fun parseApiKeys(obj: JSONObject): ApiKeyBackup {
        return ApiKeyBackup(
            amapKey = obj.optNullableCleanString("amap")?.trim()?.take(MAX_KEY_LEN),
            tencentSearchKey = obj.optNullableCleanString("tencentSearch")?.trim()?.take(MAX_KEY_LEN),
            tencentMapSdkKey = obj.optNullableCleanString("tencentMapSdk")?.trim()?.take(MAX_KEY_LEN),
        )
    }

    private fun parseSettings(obj: JSONObject): SettingsBackup {
        val coordSystem = runCatching {
            CoordSystem.valueOf(obj.optCleanString("coordSystem"))
        }.getOrDefault(CoordSystem.WGS84)
        val tileId = obj.optCleanString("tileProvider")
        val tileProvider = TileProvider.entries.firstOrNull { it.id == tileId }
            ?: TileProvider.AMAP_STANDARD
        val searchProvider = runCatching {
            SearchProvider.valueOf(obj.optCleanString("defaultSearchProvider"))
        }.getOrDefault(SearchProvider.TENCENT)
        val loopMode = runCatching {
            LoopMode.valueOf(obj.optCleanString("loopMode"))
        }.getOrDefault(LoopMode.LOOP)

        val engine = obj.optJSONObject("engine")?.let { engineObj ->
            ConfigPacketCodec.decodeConfigSnapshot(engineObj.toString())
                ?: throw IllegalArgumentException("备份中的模拟坐标或精度配置无效")
        }

        return SettingsBackup(
            coordSystem = coordSystem,
            tileProvider = tileProvider,
            defaultSearchProvider = searchProvider,
            locateOnStartEnabled = obj.optBoolean("locateOnStartEnabled", true),
            persistentNotificationEnabled = obj.optBoolean("persistentNotificationEnabled", false),
            routeSpeedMps = (finiteDouble(obj.opt("routeSpeedMps")) ?: 1.4)
                .toFloat().coerceIn(0.5f, 40f),
            loopMode = loopMode,
            joystickOpacity = (finiteDouble(obj.opt("joystickOpacity")) ?: 0.88)
                .toFloat().coerceIn(0.35f, 1.0f),
            joystickSizeDp = (finiteDouble(obj.opt("joystickSizeDp")) ?: 148.0)
                .toFloat().coerceIn(112f, 200f),
            darkModeOverride = obj.optInt("darkModeOverride", -1).let { if (it in -1..1) it else -1 },
            monetEnabled = obj.optBoolean("monetEnabled", false),
            themePaletteStyle = obj.optCleanString("themePaletteStyle")
                .take(MAX_ID_LEN).ifEmpty { "TonalSpot" },
            themeColorSpec = obj.optCleanString("themeColorSpec")
                .take(MAX_ID_LEN).ifEmpty { "Spec2021" },
            monospaceFontEnabled = obj.optBoolean("monospaceFontEnabled", true),
            mapFrameRateLimitEnabled = obj.optBoolean("mapFrameRateLimitEnabled", false),
            backgroundBlurEnabled = obj.optBoolean("backgroundBlurEnabled", true),
            engine = engine,
        )
    }

    private fun uniqueId(raw: String, used: MutableSet<String>): String {
        val candidate = raw.trim().take(MAX_ID_LEN)
        if (candidate.isNotEmpty() && used.add(candidate)) return candidate
        var generated: String
        do {
            generated = UUID.randomUUID().toString()
        } while (!used.add(generated))
        return generated
    }

    private fun finiteDouble(value: Any?): Double? {
        if (value == null || value is Boolean) return null
        val v = when (value) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        } ?: return null
        return if (v.isFinite()) v else null
    }

    private fun JSONObject.optCleanString(key: String): String = optNullableCleanString(key).orEmpty()

    private fun JSONObject.optNullableCleanString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return when (val value = opt(key)) {
            is String -> value
            is Number, is Boolean -> value.toString()
            else -> null
        }
    }
}
