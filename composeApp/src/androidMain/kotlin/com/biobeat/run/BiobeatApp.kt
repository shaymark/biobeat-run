package com.biobeat.run

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.biobeat.run.data.LanguagePreferences
import com.biobeat.run.domain.AppLocale
import com.biobeat.run.domain.resolveAppLanguage
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.ui.appStringsFor

class BiobeatApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        val language = LanguagePreferences().load()
        AppLocale.preference = language
        val strings = appStringsFor(resolveAppLanguage(language, systemLanguageCode()))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                WorkoutForegroundService.CHANNEL_ID,
                strings.activeWorkout,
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
