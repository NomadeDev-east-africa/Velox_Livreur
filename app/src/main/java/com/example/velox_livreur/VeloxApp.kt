package com.example.velox_livreur

import android.app.Application
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import java.io.File

@HiltAndroidApp
class VeloxApp : Application() {
    override fun onCreate() {
        super.onCreate()

        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)

        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            Configuration.getInstance().apply {
                userAgentValue = "VeloxLivreur/1.0 (${packageName})"
                osmdroidTileCache = File(cacheDir, "osmdroid")
            }
        }
    }
}
