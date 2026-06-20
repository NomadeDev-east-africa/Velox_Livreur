package com.example.velox_livreur.data.remote

import com.example.velox_livreur.core.utils.StoragePaths
import com.example.velox_livreur.domain.repository.StorageRepository
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageRepositoryImpl @Inject constructor(
    private val storage: FirebaseStorage,
) : StorageRepository {

    override suspend fun uploadDeliveryPhoto(orderId: String, file: File): String? = runCatching {
        val path = StoragePaths.deliveryPhoto(orderId, System.currentTimeMillis())
        val ref = storage.reference.child(path)
        val metadata = StorageMetadata.Builder()
            .setContentType("image/jpeg")
            .build()
        ref.putFile(android.net.Uri.fromFile(file), metadata).await()
        ref.downloadUrl.await().toString()
    }.getOrNull()

    override suspend fun uploadProfilePhoto(livreurId: String, file: File): String? = runCatching {
        val path = StoragePaths.profilePhoto(livreurId, System.currentTimeMillis())
        val ref = storage.reference.child(path)
        val metadata = StorageMetadata.Builder()
            .setContentType("image/jpeg")
            .build()
        ref.putFile(android.net.Uri.fromFile(file), metadata).await()
        ref.downloadUrl.await().toString()
    }.getOrNull()

    override suspend fun deletePhoto(downloadUrl: String) {
        runCatching {
            storage.getReferenceFromUrl(downloadUrl).delete().await()
        }
    }
}
