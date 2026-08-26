package com.example.velox_livreur.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.example.velox_livreur.core.utils.AppConfig
import com.example.velox_livreur.core.utils.LocationHelper
import com.example.velox_livreur.core.utils.NotificationHelper
import com.example.velox_livreur.core.utils.PermissionHelper
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.GeoPoint
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LocationForegroundService : Service() {

    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var livreurRepository: LivreurRepository
    @Inject lateinit var locationHelper: LocationHelper
    @Inject lateinit var notificationHelper: NotificationHelper

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var trackingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!PermissionHelper.hasLocationPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NotificationHelper.NOTIF_ID_LOCATION,
                    notificationHelper.buildLocationNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
            } else {
                startForeground(
                    NotificationHelper.NOTIF_ID_LOCATION,
                    notificationHelper.buildLocationNotification(),
                )
            }
        } catch (e: IllegalStateException) {
            // Android 12+ : ForegroundServiceStartNotAllowedException (sous-classe
            // d'IllegalStateException, dispo seulement API 31+, d'où le catch sur le
            // type parent pour rester compilable/vérifiable dès minSdk 24). Survient
            // quand le système relance ce service (START_STICKY) après avoir tué le
            // process pendant que l'app est totalement en arrière-plan : plus aucune
            // exemption pour promouvoir le service en foreground. Le tracking GPS
            // reprendra à la prochaine ouverture de l'app (HomeViewModel relance le
            // service via observeLivreur -> reactToOnlineChange si isOnline == true).
            Log.e("LocationService", "startForeground refusé par le système", e)
            FirebaseCrashlytics.getInstance().recordException(e)
            stopSelf()
            return START_NOT_STICKY
        }
        startTracking()
        return START_STICKY
    }

    private fun startTracking() {
        if (trackingJob?.isActive == true) return
        trackingJob = serviceScope.launch {
            Log.d("LocationService", "Tracking GPS démarré")
            locationHelper.locationFlow().collect { location ->
                val uid = authRepository.currentUid ?: run { stopSelf(); return@collect }
                livreurRepository.updateLocation(
                    uid = uid,
                    location = GeoPoint(location.latitude, location.longitude),
                    accuracy = location.accuracy,
                )
            }
        }
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        Log.d("LocationService", "Tracking GPS arrêté")
        super.onDestroy()
    }
}
