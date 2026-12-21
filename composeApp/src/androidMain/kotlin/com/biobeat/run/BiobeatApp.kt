package com.biobeat.run

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class BiobeatApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                WorkoutForegroundService.CHANNEL_ID,
                "אימון פעיל",
                NotificationManager.IMPORTANCE_LOW,
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        lateinit var instance: BiobeatApp
            private set
    }
}
