package com.example.velox_livreur.domain.repository

import com.example.velox_livreur.data.model.Livreur

interface AuthRepository {
    val currentUid: String?
    suspend fun signIn(email: String, password: String): Result<Livreur>
    suspend fun signOut(uid: String)
}
