package com.example.velox_livreur.domain.repository

import java.io.File

interface StorageRepository {
    suspend fun uploadDeliveryPhoto(orderId: String, file: File): String?
    suspend fun uploadProfilePhoto(livreurId: String, file: File): String?
    suspend fun deletePhoto(downloadUrl: String)
}
