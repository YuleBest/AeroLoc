package io.github.aeroloc.xposed

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.github.aeroloc.xposed.data.AeroLocRepository
import io.github.aeroloc.xposed.model.RealLocationFetcher
import io.github.aeroloc.xposed.ui.AeroLocApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AeroLocRepository.init(this)
        if (savedInstanceState == null) {
            maybeLocateOnStart()
        }
        setContent {
            AeroLocApp()
        }
    }

    override fun onResume() {
        super.onResume()
        AeroLocRepository.refreshEngineStatus()
    }

    private fun maybeLocateOnStart() {
        if (!AeroLocRepository.locateOnStartEnabled.value) return
        if (!hasLocationPermission()) return
        lifecycleScope.launch {
            RealLocationFetcher.getCurrentLocation(this@MainActivity).onSuccess { fix ->
                AeroLocRepository.updateLiveCoordinates(
                    latitude = fix.latitude,
                    longitude = fix.longitude,
                    altitude = fix.altitude ?: AeroLocRepository.config.value.altitude,
                    forceLocalFlush = true,
                )
                Toast.makeText(this@MainActivity, "启动定位：已更新真实位置", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }
}
