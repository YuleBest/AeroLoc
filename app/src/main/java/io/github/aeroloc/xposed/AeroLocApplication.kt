package io.github.aeroloc.xposed

import android.app.Application
import com.tencent.tencentmap.mapsdk.maps.TencentMapInitializer
import io.github.aeroloc.xposed.data.AeroLocRepository

class AeroLocApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Tencent Map SDK requires setAgreePrivacy followed by start() before any MapView creation
        // on 5.3.x / 6.x. Without start() initializing MapView crashes the process.
        runCatching {
            TencentMapInitializer.setAgreePrivacy(this, true)
            TencentMapInitializer.start(this)
        }
        // Direct Boot aware repository initialization
        AeroLocRepository.init(this)
    }
}
