package io.github.aeroloc.xposed

import android.app.Application
import com.tencent.tencentmap.mapsdk.maps.TencentMapInitializer
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.engine.PersistentLocationNotifier

class AeroLocApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // 腾讯地图 SDK 要求先 setAgreePrivacy 再 start() 才能创建 MapView；
        // 缺少 start() 初始化时创建地图会直接崩溃。
        runCatching {
            TencentMapInitializer.setAgreePrivacy(this, true)
            TencentMapInitializer.start(this)
        }.let { }
        AeroLocRepository.init(this)
        PersistentLocationNotifier.start(this)
    }
}
