package io.github.aeroloc.xposed

import io.github.aeroloc.xposed.data.ApiKeyBackup
import io.github.aeroloc.xposed.data.BackupScopeSelection
import io.github.aeroloc.xposed.data.ConfigBackup
import io.github.aeroloc.xposed.data.ConfigBackupCodec
import io.github.aeroloc.xposed.data.ConfigPacketCodec
import io.github.aeroloc.xposed.data.FavoriteBackup
import io.github.aeroloc.xposed.data.SettingsBackup
import io.github.aeroloc.xposed.model.AppOverride
import io.github.aeroloc.xposed.model.CoordSystem
import io.github.aeroloc.xposed.model.FavoriteLocation
import io.github.aeroloc.xposed.model.LoopMode
import io.github.aeroloc.xposed.model.MockConfig
import io.github.aeroloc.xposed.model.RouteWaypoint
import io.github.aeroloc.xposed.model.SearchProvider
import io.github.aeroloc.xposed.model.TileProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ConfigBackupCodecTest {

    private fun sampleBackup(): ConfigBackup {
        return ConfigBackup(
            favorites = FavoriteBackup(
                locations = listOf(
                    FavoriteLocation("fav-1", "东京塔", 35.658581, 139.745433, 21.0),
                    FavoriteLocation("fav-2", "外滩", 31.24, 121.49, 12.5)
                ),
                apps = setOf("com.example.maps", "com.example.social"),
                waypoints = listOf(
                    RouteWaypoint("wp-1", 39.9, 116.4, "起点"),
                    RouteWaypoint("wp-2", 39.91, 116.41, "终点")
                )
            ),
            apiKeys = ApiKeyBackup(
                amapKey = "amap-key",
                tencentSearchKey = "tencent-ws-key",
                tencentMapSdkKey = "tencent-sdk-key"
            ),
            settings = SettingsBackup(
                coordSystem = CoordSystem.GCJ02,
                tileProvider = TileProvider.BAIDU_STANDARD,
                defaultSearchProvider = SearchProvider.AMAP,
                locateOnStartEnabled = false,
                persistentNotificationEnabled = true,
                routeSpeedMps = 6.0f,
                loopMode = LoopMode.PING_PONG,
                joystickOpacity = 0.65f,
                joystickSizeDp = 180f,
                darkModeOverride = 1,
                monetEnabled = true,
                themePaletteStyle = "Vibrant",
                themeColorSpec = "Spec2025",
                monospaceFontEnabled = false,
                mapFrameRateLimitEnabled = true,
                backgroundBlurEnabled = false,
                engine = MockConfig(
                    revision = 88L,
                    updatedAt = 1_700_000_000_000L,
                    enabled = true,
                    latitude = 31.2397,
                    longitude = 121.4998,
                    altitude = 15.0,
                    accuracy = 3.5f,
                    speed = 1.2f,
                    bearing = 45f,
                    jitterEnabled = false,
                    targetPackages = setOf("com.example.maps"),
                    blockCellInfo = false,
                    blockWifiScan = true,
                    blockNmea = false,
                    spoofSystemNlp = true,
                    appOverrides = mapOf(
                        "com.example.maps" to AppOverride("com.example.maps", 30.5, 114.3, 20.0)
                    )
                )
            )
        )
    }

    @Test
    fun fullExport_roundTripsEveryScope() {
        val original = sampleBackup()
        val encoded = ConfigBackupCodec.encode(original, BackupScopeSelection.ALL, exportedAt = 123456L)
        val decoded = ConfigBackupCodec.decode(encoded)

        assertEquals(123456L, decoded.exportedAt)
        assertEquals(BackupScopeSelection.ALL, decoded.availableScopes)

        val fav = decoded.favorites!!
        assertEquals(original.favorites!!.locations, fav.locations)
        assertEquals(original.favorites.apps, fav.apps)
        assertEquals(original.favorites.waypoints, fav.waypoints)

        assertEquals(original.apiKeys, decoded.apiKeys)

        val s = decoded.settings!!
        val expected = original.settings!!
        assertEquals(expected.coordSystem, s.coordSystem)
        assertEquals(expected.tileProvider, s.tileProvider)
        assertEquals(expected.defaultSearchProvider, s.defaultSearchProvider)
        assertEquals(expected.locateOnStartEnabled, s.locateOnStartEnabled)
        assertEquals(expected.persistentNotificationEnabled, s.persistentNotificationEnabled)
        assertEquals(expected.routeSpeedMps, s.routeSpeedMps)
        assertEquals(expected.loopMode, s.loopMode)
        assertEquals(expected.joystickOpacity, s.joystickOpacity)
        assertEquals(expected.joystickSizeDp, s.joystickSizeDp)
        assertEquals(expected.darkModeOverride, s.darkModeOverride)
        assertEquals(expected.monetEnabled, s.monetEnabled)
        assertEquals(expected.themePaletteStyle, s.themePaletteStyle)
        assertEquals(expected.themeColorSpec, s.themeColorSpec)
        assertEquals(expected.monospaceFontEnabled, s.monospaceFontEnabled)
        assertEquals(expected.mapFrameRateLimitEnabled, s.mapFrameRateLimitEnabled)
        assertEquals(expected.backgroundBlurEnabled, s.backgroundBlurEnabled)
        assertEquals(expected.engine, s.engine)
    }

    @Test
    fun partialExport_onlyWritesSelectedSections() {
        val scopes = BackupScopeSelection(favorites = false, apiKeys = true, settings = false)
        val encoded = ConfigBackupCodec.encode(sampleBackup(), scopes)
        val root = JSONObject(encoded)

        assertFalse(root.has("favorites"))
        assertTrue(root.has("apiKeys"))
        assertFalse(root.has("settings"))

        val decoded = ConfigBackupCodec.decode(encoded)
        assertEquals(BackupScopeSelection(false, true, false), decoded.availableScopes)
        assertNull(decoded.favorites)
        assertNotNull(decoded.apiKeys)
        assertNull(decoded.settings)
        assertEquals("amap-key", decoded.apiKeys!!.amapKey)
    }

    @Test
    fun encode_rejectsEmptyScopeOrMissingData() {
        assertThrowsIllegalArgument {
            ConfigBackupCodec.encode(sampleBackup(), BackupScopeSelection(false, false, false))
        }
        assertThrowsIllegalArgument {
            ConfigBackupCodec.encode(
                ConfigBackup(apiKeys = sampleBackup().apiKeys),
                BackupScopeSelection(favorites = true, apiKeys = false, settings = false)
            )
        }
    }

    @Test
    fun decode_rejectsInvalidFormatVersionOrEmptyContent() {
        assertEquals("不是有效的 JSON 内容", assertThrowsIllegalArgument { ConfigBackupCodec.decode("not json") }.message)
        assertEquals(
            "不是 AeroLoc 配置备份文件",
            assertThrowsIllegalArgument { ConfigBackupCodec.decode("{\"foo\":1}") }.message
        )
        assertEquals(
            "不支持的备份版本：99",
            assertThrowsIllegalArgument {
                ConfigBackupCodec.decode("""{"format":"aeroloc-config-backup","version":99}""")
            }.message
        )
        assertEquals(
            "备份文件中不包含任何有效的数据范围",
            assertThrowsIllegalArgument {
                ConfigBackupCodec.decode("""{"format":"aeroloc-config-backup","version":1}""")
            }.message
        )
    }

    @Test
    fun decode_respectsScopeFlagsEvenWhenSectionsExist() {
        val full = JSONObject(ConfigBackupCodec.encode(sampleBackup()))
        full.put("scopes", JSONObject().apply { put("favorites", false); put("apiKeys", true); put("settings", false) })
        val decoded = ConfigBackupCodec.decode(full.toString())
        assertEquals(BackupScopeSelection(false, true, false), decoded.availableScopes)
    }

    @Test
    fun decode_skipsInvalidFavoritesAndDeduplicatesIds() {
        val json = """
            {
              "format": "aeroloc-config-backup",
              "version": 1,
              "favorites": {
                "locations": [
                  {"id": "same", "name": "  A  ", "lat": 30.0, "lng": 120.0, "alt": 50},
                  {"id": "same", "name": "", "lat": 31.0, "lng": 121.0},
                  {"id": "bad", "lat": 200.0, "lng": 121.0},
                  {"id": "nan", "lat": "NaN", "lng": 121.0}
                ],
                "apps": [" com.a ", "", "com.a", "com.b", 123],
                "waypoints": [
                  {"id": "w1", "lat": 30.5, "lng": 120.5, "label": "A"},
                  {"id": "w2", "lat": 95.0, "lng": 120.5}
                ]
              }
            }
        """.trimIndent()

        val fav = ConfigBackupCodec.decode(json).favorites!!
        assertEquals(2, fav.locations.size)
        assertEquals("A", fav.locations[0].name)
        assertEquals("收藏点", fav.locations[1].name)
        assertTrue(fav.locations[0].id != fav.locations[1].id)
        assertEquals(setOf("com.a", "com.b"), fav.apps)
        assertEquals(1, fav.waypoints.size)
        assertEquals("A", fav.waypoints[0].label)
    }

    @Test
    fun decode_clampsRangesAndKeepsOmittedApiKeysNull() {
        val json = """
            {
              "format": "aeroloc-config-backup",
              "version": 1,
              "apiKeys": {"amap": "", "tencentSearch": "  key  "},
              "settings": {
                "coordSystem": "UNKNOWN",
                "tileProvider": "unknown_tile",
                "defaultSearchProvider": "OSM",
                "loopMode": "BAD",
                "routeSpeedMps": 999,
                "joystickOpacity": 0.01,
                "joystickSizeDp": 500,
                "darkModeOverride": 7
              }
            }
        """.trimIndent()

        val decoded = ConfigBackupCodec.decode(json)
        assertEquals("", decoded.apiKeys!!.amapKey)
        assertEquals("key", decoded.apiKeys.tencentSearchKey)
        assertNull(decoded.apiKeys.tencentMapSdkKey)

        val s = decoded.settings!!
        assertEquals(CoordSystem.WGS84, s.coordSystem)
        assertEquals(TileProvider.AMAP_STANDARD, s.tileProvider)
        assertEquals(SearchProvider.TENCENT, s.defaultSearchProvider)
        assertEquals(LoopMode.LOOP, s.loopMode)
        assertFalse(s.persistentNotificationEnabled)
        assertEquals(40f, s.routeSpeedMps, 1e-6f)
        assertEquals(0.35f, s.joystickOpacity, 1e-6f)
        assertEquals(200f, s.joystickSizeDp, 1e-6f)
        assertEquals(-1, s.darkModeOverride)
        assertNull(s.engine)
    }

    @Test
    fun decode_treatsEmptyApiKeyObjectAsMissingScope() {
        val json = """
            {
              "format": "aeroloc-config-backup",
              "version": 1,
              "apiKeys": {},
              "favorites": {"locations": [], "apps": [], "waypoints": []}
            }
        """.trimIndent()

        val decoded = ConfigBackupCodec.decode(json)
        assertNull(decoded.apiKeys)
        assertNotNull(decoded.favorites)
        assertEquals(BackupScopeSelection(true, false, false), decoded.availableScopes)
    }

    @Test
    fun decode_rejectsInvalidEngineCoordinates() {
        val engine = JSONObject(ConfigPacketCodec.encodeConfigSnapshot(MockConfig()))
            .put("latitude", 500.0)
        val root = JSONObject()
            .put("format", ConfigBackupCodec.FORMAT_TAG)
            .put("version", 1)
            .put("settings", JSONObject().put("engine", engine))

        assertEquals(
            "备份中的模拟坐标或精度配置无效",
            assertThrowsIllegalArgument { ConfigBackupCodec.decode(root.toString()) }.message
        )
    }

    @Test
    fun scopeSelection_intersectKeepsOnlyBothSelected() {
        val a = BackupScopeSelection(true, true, false)
        val b = BackupScopeSelection(false, true, true)
        assertEquals(BackupScopeSelection(false, true, false), a.intersect(b))
        assertFalse(a.intersect(BackupScopeSelection(false, false, false)).isAnySelected)
    }

    private fun assertThrowsIllegalArgument(block: () -> Unit): IllegalArgumentException {
        try {
            block()
        } catch (e: IllegalArgumentException) {
            return e
        }
        fail("Expected IllegalArgumentException")
        throw AssertionError("unreachable")
    }
}
