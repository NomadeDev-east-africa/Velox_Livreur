package com.example.velox_livreur.core.utils

import android.util.Log
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Maintient `livreurs/{uid}.fcmToken` aligné avec le token réel du device.
 *
 * Android ne garantit pas la livraison de `onNewToken` (données effacées, restauration
 * de sauvegarde, mise à jour de Play Services, token expiré côté FCM…). Sans
 * resynchronisation, le token en base devient obsolète et le livreur ne reçoit plus
 * rien jusqu'à une reconnexion manuelle. On resynchronise donc à chaque démarrage.
 */
@Singleton
class FcmTokenSynchronizer @Inject constructor(
    private val authRepository: AuthRepository,
    private val livreurRepository: LivreurRepository,
    private val messaging: FirebaseMessaging,
    private val prefs: AppPreferences,
) {

    /**
     * À appeler au démarrage de l'app. Sans session active, ne fait rien.
     * `updateFcmToken` est déjà un no-op si le token stocké est identique.
     */
    suspend fun syncCurrentToken() {
        val uid = authRepository.currentUid ?: return
        val token = runCatching { messaging.token.await() }.getOrNull()
            ?: prefs.pendingFcmToken()  // hors ligne : on rejoue le dernier token connu
            ?: return
        persist(uid, token)
    }

    /**
     * À appeler depuis `onNewToken`. Le token est d'abord mis de côté localement :
     * s'il arrive sans session active, ou si Firestore est injoignable, il sera
     * rejoué au prochain démarrage authentifié au lieu d'être perdu.
     */
    suspend fun onTokenRefreshed(token: String) {
        prefs.savePendingFcmToken(token)
        val uid = authRepository.currentUid ?: return
        persist(uid, token)
    }

    private suspend fun persist(uid: String, token: String) {
        runCatching { livreurRepository.updateFcmToken(uid, token) }
            .onSuccess { prefs.savePendingFcmToken(null) }
            .onFailure { e ->
                prefs.savePendingFcmToken(token)
                Log.e("VeloxFCM", "Échec sauvegarde token : ${e.message}")
            }
    }
}
