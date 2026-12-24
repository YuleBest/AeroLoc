package io.github.aeroloc.xposed.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.aeroloc.xposed.MainActivity
import io.github.aeroloc.xposed.R
import io.github.aeroloc.xposed.data.AeroLocRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 进程级常驻通知：与「常驻通知开关 + 虚拟定位生效（总开关开启且至少一个分流应用）」同步。
 * 普通 ongoing 通知不依赖前台服务，磁贴在后台拉起进程切换时也能直接发通知。
 */
object PersistentLocationNotifier {
    private const val CHANNEL_ID = "aeroloc_persistent_location_channel"
    private const val NOTIFICATION_ID = 10202

    @Volatile
    private var started = false

    fun start(context: Context) {
        val app = context.applicationContext
        synchronized(this) {
            if (started) return
            started = true
        }

        createChannel(app)
        val unlocked = MutableStateFlow(AeroLocRepository.isUserUnlocked(app))

        // Direct Boot 下解锁前无法读取凭据存储偏好，收到 USER_UNLOCKED 后重载并刷新通知状态
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_USER_UNLOCKED) {
                    AeroLocRepository.init(app)
                    unlocked.value = true
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                app,
                receiver,
                IntentFilter(Intent.ACTION_USER_UNLOCKED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.let { }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            combine(
                AeroLocRepository.config,
                AeroLocRepository.persistentNotificationEnabled,
                unlocked,
            ) { cfg, prefEnabled, isUnlocked ->
                val effective = cfg.enabled && cfg.targetPackages.isNotEmpty()
                (prefEnabled && isUnlocked && effective) to cfg.targetPackages.size
            }.distinctUntilChanged().collect { (shouldShow, targetCount) ->
                if (shouldShow) show(app, targetCount) else hide(app)
            }
        }
    }

    private fun show(context: Context, targetCount: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (!nm.areNotificationsEnabled()) return

        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_aeroloc)
            .setContentTitle("AeroLoc 虚拟定位运行中")
            .setContentText("分流 $targetCount 个应用生效中 · 点此返回管理")
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openIntent)
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }.let { }
    }

    private fun hide(context: Context) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        }.let { }
    }

    private fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "AeroLoc 常驻定位通知",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "虚拟定位开启时显示的运行状态通知"
            setShowBadge(false)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }
}
