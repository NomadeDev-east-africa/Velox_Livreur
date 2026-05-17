package com.example.velox_livreur.core.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.velox_livreur.service.LocationForegroundService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationServiceManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun start() {
        if (!PermissionHelper.hasLocationPermission(context)) return
        val intent = Intent(context, LocationForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stop() {
        context.stopService(Intent(context, LocationForegroundService::class.java))
    }
}
