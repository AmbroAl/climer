package io.github.ambroal.climer.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import io.github.ambroal.climer.MainActivity
import io.github.ambroal.climer.R
import io.github.ambroal.climer.data.settings.AppSettings
import io.github.ambroal.climer.ui.theme.phaseColor

const val TIMER_CHANNEL_ID = "timer"
const val TIMER_NOTIFICATION_ID = 1
const val EXTRA_OPEN_RUNNING = "io.github.ambroal.climer.OPEN_RUNNING"

fun createTimerChannel(context: Context) {
    val channel =
        NotificationChannel(TIMER_CHANNEL_ID, context.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
    channel.setShowBadge(false)
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

fun buildTimerNotification(context: Context, ui: RunningUi?, settings: AppSettings): Notification {
    val open = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_RUNNING, true),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val builder = NotificationCompat.Builder(context, TIMER_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        .setContentIntent(open)
    if (ui == null) return builder.setContentTitle(context.getString(R.string.app_name)).build()

    val content = notificationContent(context, ui)
    builder
        .setContentTitle(content.title)
        .setContentText(content.text)
        .setSubText(content.subText)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setRequestPromotedOngoing(true)
        .setShortCriticalText(content.time)
    content.phase?.let { builder.setColor(phaseColor(it, settings).toArgb()) }
    content.actions.forEach { builder.addAction(0, context.getString(it.label), serviceIntent(context, it.intentAction, it.ordinal)) }
    if (content.segments.isNotEmpty()) {
        // Prima di Android 16 la libreria la trasforma da sola in una barra semplice.
        builder.setStyle(
            NotificationCompat.ProgressStyle()
                .setProgressSegments(
                    content.segments.map {
                        NotificationCompat.ProgressStyle.Segment(it.seconds).setColor(phaseColor(it.type, settings).toArgb())
                    }
                )
                .setProgress(content.progressSec)
        )
    }
    return builder.build()
}

private val NotificationAction.label: Int
    get() = when (this) {
        NotificationAction.PAUSE -> R.string.action_pause
        NotificationAction.RESUME -> R.string.action_resume
        NotificationAction.SKIP -> R.string.action_skip
        NotificationAction.LAP -> R.string.lap
        NotificationAction.STOP -> R.string.action_stop
        NotificationAction.CLOSE -> R.string.close
    }

private val NotificationAction.intentAction: String
    get() = when (this) {
        NotificationAction.PAUSE, NotificationAction.RESUME -> TimerService.ACTION_TOGGLE
        NotificationAction.SKIP -> TimerService.ACTION_SKIP
        NotificationAction.LAP -> TimerService.ACTION_LAP
        NotificationAction.STOP, NotificationAction.CLOSE -> TimerService.ACTION_STOP
    }

private fun serviceIntent(context: Context, action: String, requestCode: Int): PendingIntent = PendingIntent.getService(
    context,
    requestCode,
    Intent(context, TimerService::class.java).setAction(action),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
)
