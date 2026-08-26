package com.example.velox_livreur

import android.app.Application
import com.example.velox_livreur.core.utils.NotificationHelper
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class VeloxApp : Application() {

    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onCreate() {
        super.onCreate()

        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)

        // Indispensable ici et pas seulement à l'injection dans VeloxFcmService : quand un
        // message FCM à payload "notification" arrive app tuée, le SDK Firebase affiche la
        // notification lui-même sans passer par onMessageReceived(). Si le channel n'existe
        // pas encore, il retombe sur son channel de secours → son système par défaut.
        // Le process étant démarré par FCM, onCreate() s'exécute avant cet affichage.
        notificationHelper.ensureChannels()
    }
}
