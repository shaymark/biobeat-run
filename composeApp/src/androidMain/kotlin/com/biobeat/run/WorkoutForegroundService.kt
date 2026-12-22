package com.biobeat.run

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.biobeat.run.domain.AppLocale
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.ui.appStringsFor
import com.biobeat.run.workout.AppWorkoutHolder
import com.biobeat.run.workout.liveKeepAliveStatus

class WorkoutForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val explicitStatus = intent?.getStringExtra(EXTRA_STATUS)?.takeIf { it.isNotBlank() }
        val status: String? = when {
            explicitStatus != null -> explicitStatus
            else -> {
                // Process was restarted by the OS (intent == null) or started without status.
                // Attempt to restore an active workout checkpoint; if none exists, stop
                // immediately so an orphan blank "אימון פעיל" notification can never stay stuck.
                val restored = AppWorkoutHolder.runtime.restoreIfNeeded()
                val live = AppWorkoutHolder.runtime.state.value
                if (restored && live != null && !live.finished) {
                    val hebrew = AppLocale.isHebrew(systemLanguageCode())
                    val strings = appStringsFor(AppLocale.resolved(systemLanguageCode()))
                    liveKeepAliveStatus(live, hebrew, strings.pausedStatus)
                } else {
                    null
                }
            }
        }

        if (status == null) {
            lastStatus = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        lastStatus = status
        val notification = buildNotification(this, status)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "biobeat_workout"
        const val NOTIFICATION_ID = 42
        const val EXTRA_STATUS = "status"
        const val ACTION_STOP = "com.biobeat.run.STOP_WORKOUT"

        @Volatile
        private var lastStatus: String? = null

        fun start(context: Context, status: String) {
            lastStatus = status
            val intent = Intent(context, WorkoutForegroundService::class.java).putExtra(EXTRA_STATUS, status)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun update(context: Context, status: String) {
            lastStatus = status
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, buildNotification(context, status))
        }

        fun stop(context: Context) {
            lastStatus = null
            val stopIntent = Intent(context, WorkoutForegroundService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(stopIntent) }
            context.stopService(Intent(context, WorkoutForegroundService::class.java))
        }

        private fun buildNotification(context: Context, status: String): Notification {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val launch = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle("Biobeat Run")
                .setContentText(status)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(launch)
                .setCategory(NotificationCompat.CATEGORY_WORKOUT)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }
    }
}
