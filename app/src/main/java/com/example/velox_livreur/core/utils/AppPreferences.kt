package com.example.velox_livreur.core.utils

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val keyCurrentOrderId = stringPreferencesKey(DataStoreKeys.CURRENT_ORDER_ID)
    private val keyLivreurId = stringPreferencesKey(DataStoreKeys.LIVREUR_ID)
    private val keyPendingFcmToken = stringPreferencesKey(DataStoreKeys.PENDING_FCM_TOKEN)

    val currentOrderId: Flow<String?> = dataStore.data.map { it[keyCurrentOrderId] }
    val livreurId: Flow<String?> = dataStore.data.map { it[keyLivreurId] }

    suspend fun pendingFcmToken(): String? = dataStore.data.first()[keyPendingFcmToken]

    suspend fun savePendingFcmToken(token: String?) {
        dataStore.edit { prefs ->
            if (token == null) prefs.remove(keyPendingFcmToken)
            else prefs[keyPendingFcmToken] = token
        }
    }

    suspend fun saveCurrentOrderId(orderId: String?) {
        dataStore.edit { prefs ->
            if (orderId == null) prefs.remove(keyCurrentOrderId)
            else prefs[keyCurrentOrderId] = orderId
        }
    }

    suspend fun saveLivreurId(uid: String?) {
        dataStore.edit { prefs ->
            if (uid == null) prefs.remove(keyLivreurId)
            else prefs[keyLivreurId] = uid
        }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
