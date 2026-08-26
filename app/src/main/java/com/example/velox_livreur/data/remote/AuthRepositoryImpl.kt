package com.example.velox_livreur.data.remote

import com.example.velox_livreur.core.utils.FirebaseCollections
import com.example.velox_livreur.core.utils.FirebaseFields
import com.example.velox_livreur.data.model.Livreur
import com.example.velox_livreur.domain.repository.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val messaging: FirebaseMessaging,
) : AuthRepository {

    override val currentUid: String?
        get() = auth.currentUser?.uid

    override suspend fun signIn(email: String, password: String): Result<Livreur> = runCatching {
        val credential = auth.signInWithEmailAndPassword(email, password).await()
        val uid = credential.user?.uid
            ?: throw Exception("Authentification échouée")

        val doc = firestore.collection(FirebaseCollections.LIVREURS).document(uid).get().await()
        val livreur = Livreur.fromDocument(doc)
            ?: throw Exception("Compte livreur introuvable")

        if (!livreur.isActive) {
            auth.signOut()
            throw Exception("Compte désactivé. Contactez le support.")
        }

        // Sauvegarder le token FCM dès le login
        runCatching {
            val token = messaging.token.await()
            val storedToken = doc.getString(FirebaseFields.FCM_TOKEN)
            if (token != storedToken) {
                firestore.collection(FirebaseCollections.LIVREURS).document(uid).update(
                    mapOf(
                        FirebaseFields.FCM_TOKEN to token,
                        FirebaseFields.FCM_TOKEN_UPDATED_AT to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }

        livreur
    }

    override suspend fun signOut(uid: String) {
        // Effacer le token FCM au logout (ne plus recevoir de notifs), tant que la
        // session Firebase est encore valide pour les règles Firestore.
        runCatching {
            firestore.collection(FirebaseCollections.LIVREURS).document(uid).update(
                mapOf(
                    FirebaseFields.IS_ONLINE to false,
                    FirebaseFields.IS_AVAILABLE to false,
                    FirebaseFields.FCM_TOKEN to com.google.firebase.firestore.FieldValue.delete(),
                    FirebaseFields.UPDATED_AT to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                )
            ).await()
        }
        auth.signOut()
        // deleteToken() en dernier : il déclenche onNewToken, qui réécrirait le token
        // fraîchement effacé si une session était encore active.
        runCatching { messaging.deleteToken().await() }
    }
}
