package com.kroegerama.myapp

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.kroegerama.myapp.api.ApiSetup
import com.kroegerama.myapp.controller.LoginRestoreController
import com.kroegerama.myapp.controller.SessionHandler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import logcat.AndroidLogcatLogger
import logcat.LogPriority
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var apiSetup: ApiSetup

    @Inject
    lateinit var sessionHandler: SessionHandler

    @Inject
    lateinit var loginRestoreController: LoginRestoreController

    @Inject
    lateinit var currentActivityContext: CurrentActivityContext

    @Inject
    lateinit var imageLoader: Lazy<ImageLoader>

    override fun onCreate() {
        super.onCreate()
        AndroidLogcatLogger.installOnDebuggableApp(
            this,
            minPriority = LogPriority.VERBOSE
        )
        apiSetup.install()
        sessionHandler.start()
        currentActivityContext.install()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}
