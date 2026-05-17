package com.example.velox_livreur

import android.app.Application
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.HiltAndroidApp
import org.osmdroid.config.Configuration
import java.io.File

@HiltAndroidApp
class VeloxApp : Application() {
    override fun onCreate() {
        super.onCreate()

        Configuration.getInstance().apply {
            userAgentValue = "VeloxLivreur/1.0 (dj.nomade.velox_livreur)"
            osmdroidTileCache = File(cacheDir, "osmdroid")
        }

        // Désactivé en debug pour ne pas polluer la console Firebase
        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
    }
}
