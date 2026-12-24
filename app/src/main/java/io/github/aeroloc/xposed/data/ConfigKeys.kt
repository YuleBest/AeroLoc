package io.github.aeroloc.xposed.data

object ConfigKeys {
    const val PREFS_GROUP = "aeroloc_config"
    const val LOCAL_UI_PREFS = "aeroloc_local_ui"

    // 原子版本化 JSON 快照键
    const val KEY_CONFIG_SNAPSHOT = "config_snapshot_v1"
    const val KEY_LIVE_PACKET = "live_packet_v1"

    // 本地回退冲突解决标记
    const val KEY_PENDING_LOCAL_SYNC = "pending_local_sync"

    // 旧版散键：仅为兼容读取回退保留，不再主动写入
    const val KEY_ENABLED = "enabled"
    const val KEY_LAT = "latitude"
    const val KEY_LNG = "longitude"
    const val KEY_ALT = "altitude"
    const val KEY_ACCURACY = "accuracy"
    const val KEY_SPEED = "speed"
    const val KEY_BEARING = "bearing"
    const val KEY_JITTER_ENABLED = "jitter_enabled"
    const val KEY_TARGET_PACKAGES = "target_packages"
    const val KEY_BLOCK_CELL_INFO = "block_cell_info"
    const val KEY_BLOCK_WIFI_SCAN = "block_wifi_scan"
    const val KEY_BLOCK_NMEA = "block_nmea"
    const val KEY_SPOOF_SYSTEM_NLP = "spoof_system_nlp"
    const val KEY_APP_OVERRIDE_PREFIX = "app_override_"

    // 纯本地 UI 偏好键
    const val KEY_COORD_SYSTEM = "coord_system"
    const val KEY_TILE_PROVIDER = "tile_provider"
    const val KEY_FAVORITES_JSON = "favorites_json"
    const val KEY_WAYPOINTS_JSON = "waypoints_json"
    const val KEY_FAVORITE_APPS = "favorite_apps"
    const val KEY_INSTALLED_APPS_CACHE_JSON = "installed_apps_cache_json"
    const val KEY_LOCATE_ON_START_ENABLED = "locate_on_start_enabled"
    const val KEY_PERSISTENT_NOTIFICATION_ENABLED = "persistent_notification_enabled"
    const val KEY_SPEED_MPS = "route_speed_mps"
    const val KEY_LOOP_MODE = "route_loop_mode"
    const val KEY_JOYSTICK_OPACITY = "joystick_opacity"
    const val KEY_JOYSTICK_SIZE = "joystick_size"
    const val KEY_DARK_MODE_OVERRIDE = "dark_mode_override" // -1 = 跟随系统，0 = 浅色，1 = 深色
    const val KEY_MONET_ENABLED = "monet_enabled"
    const val KEY_THEME_PALETTE_STYLE = "theme_palette_style"
    const val KEY_THEME_COLOR_SPEC = "theme_color_spec"
    const val KEY_MONOSPACE_FONT_ENABLED = "monospace_font_enabled"
    const val KEY_MAP_FRAME_RATE_LIMIT_ENABLED = "map_frame_rate_limit_enabled"
    const val KEY_BACKGROUND_BLUR_ENABLED = "background_blur_enabled"
    const val KEY_DEFAULT_SEARCH_PROVIDER = "default_search_provider"
    const val KEY_AMAP_API_KEY = "amap_api_key"
    const val KEY_TENCENT_API_KEY = "tencent_api_key"
    const val KEY_TENCENT_MAP_SDK_KEY = "tencent_map_sdk_key"

    // 默认坐标：北京（WGS-84），仅作可识别的中性初始点
    const val DEFAULT_LAT = 39.904200
    const val DEFAULT_LNG = 116.407400
    const val DEFAULT_ALT = 43.5
    const val DEFAULT_ACCURACY = 5.0f
}
