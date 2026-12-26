package com.example

import android.app.Application
import com.example.data.notifications.UpaharNotificationManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class UpaharApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        UpaharNotificationManager.ensureChannelCreated(this)
    }
}
