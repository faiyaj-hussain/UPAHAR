package com.example

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.example.data.notifications.UpaharNotificationManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class UpaharApplication : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var imageLoaderProvider: Provider<ImageLoader>

    override fun onCreate() {
        super.onCreate()
        UpaharNotificationManager.ensureChannelCreated(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        imageLoaderProvider.get()
}
