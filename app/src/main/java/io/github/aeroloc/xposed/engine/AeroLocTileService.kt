package io.github.aeroloc.xposed.engine

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.aeroloc.xposed.R
import io.github.aeroloc.xposed.data.AeroLocRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AeroLocTileService : TileService() {

    private var listenScope: CoroutineScope? = null

    override fun onTileAdded() {
        super.onTileAdded()
        AeroLocRepository.init(applicationContext)
        renderTile(AeroLocRepository.config.value.enabled)
    }

    override fun onStartListening() {
        super.onStartListening()
        AeroLocRepository.init(applicationContext)
        listenScope?.cancel()
        listenScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope ->
            scope.launch {
                AeroLocRepository.config.collect { cfg ->
                    renderTile(cfg.enabled)
                }
            }
        }
    }

    override fun onStopListening() {
        listenScope?.cancel()
        listenScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        AeroLocRepository.init(applicationContext)
        // init 内部已在 RemotePreferences 未注册时启动绑定；若尚未绑定完成，本次切换先落本地
        // 并置待同步标记，服务绑定后由 reconcileLocalAndRemote 自动推给 Hook 引擎。
        AeroLocRepository.updateConfig { it.copy(enabled = !it.enabled) }
        AeroLocRepository.flushLocalConfigSync()
        renderTile(AeroLocRepository.config.value.enabled)
    }

    private fun renderTile(enabled: Boolean) {
        val tile = qsTile ?: return
        tile.label = TILE_LABEL
        tile.subtitle = null
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_aeroloc)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.stateDescription = if (enabled) "已开启" else "已关闭"
        runCatching { tile.updateTile() }.let { }
    }

    private companion object {
        const val TILE_LABEL = "AeroLoc"
    }
}
