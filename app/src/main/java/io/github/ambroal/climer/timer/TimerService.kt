package io.github.ambroal.climer.timer

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.ambroal.climer.data.settings.AppSettings
import io.github.ambroal.climer.data.settings.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val WAKE_LOCK_TIMEOUT_MS = 4 * 60 * 60 * 1_000L

/** Tiene vivo il processo (foreground) e la CPU sveglia (wake lock) mentre il timer corre. */
@AndroidEntryPoint
class TimerService : LifecycleService() {
    @Inject
    lateinit var controller: TimerController

    @Inject
    lateinit var settingsRepo: SettingsRepository

    private var wakeLock: PowerManager.WakeLock? = null
    private var observing = false
    private var settings = AppSettings()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        createTimerChannel(this)
        if (!startInForeground()) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_TOGGLE -> controller.togglePause()
            ACTION_SKIP -> controller.skipPhase()
            ACTION_LAP -> controller.lap()
            ACTION_STOP -> controller.stop()
        }
        if (!observing) {
            observing = true
            lifecycleScope.launch {
                // Riavvio dopo che il sistema ha chiuso il processo: START_STICKY ci riporta qui.
                controller.restoreIfAny()
                if (controller.state.value == null) shutdown()
                combine(controller.state, settingsRepo.settings) { ui, s ->
                    Shown(serviceModeFor(ui), ui?.let { notificationContent(this@TimerService, it) }, s)
                }
                    .distinctUntilChanged()
                    .collect { onState(it) }
            }
        }
        return START_STICKY
    }

    private data class Shown(val mode: ServiceMode, val content: NotificationContent?, val settings: AppSettings)

    private fun onState(shown: Shown) {
        settings = shown.settings
        when (shown.mode) {
            ServiceMode.STOP -> {
                shutdown()
                return
            }
            ServiceMode.AWAKE -> acquireWakeLock()
            ServiceMode.IDLE -> releaseWakeLock()
        }
        getSystemService(NotificationManager::class.java)
            .notify(TIMER_NOTIFICATION_ID, buildTimerNotification(this, controller.state.value, settings))
    }

    /** False se Android rifiuta il foreground (riavvio dal background su Android 12+): il ripristino avverrà alla riapertura dell'app. */
    private fun startInForeground(): Boolean {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        return runCatching {
            ServiceCompat.startForeground(this, TIMER_NOTIFICATION_ID, buildTimerNotification(this, controller.state.value, settings), type)
        }.onFailure { stopSelf() }.isSuccess
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TimerApp:timer")
            .apply { acquire(WAKE_LOCK_TIMEOUT_MS) }
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun shutdown() {
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_TOGGLE = "io.github.ambroal.climer.TOGGLE"
        const val ACTION_SKIP = "io.github.ambroal.climer.SKIP"
        const val ACTION_LAP = "io.github.ambroal.climer.LAP"
        const val ACTION_STOP = "io.github.ambroal.climer.STOP"
    }
}
