package com.example.velox_livreur.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.velox_livreur.core.utils.FirebaseFields
import com.example.velox_livreur.data.model.Livreur
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.example.velox_livreur.domain.repository.StorageRepository
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class ProfileUiState(
    val livreur: Livreur? = null,
    val isSaving: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val successMessage: String? = null,
    val error: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val livreurRepository: LivreurRepository,
    private val storageRepository: StorageRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val uid: String? get() = authRepository.currentUid

    init {
        observeLivreur()
    }

    private fun observeLivreur() {
        val uid = uid ?: return
        livreurRepository.observeLivreur(uid)
            .distinctUntilChanged()
            .onEach { livreur ->
                _uiState.value = _uiState.value.copy(livreur = livreur)
            }
            .launchIn(viewModelScope)
    }

    fun saveProfile(name: String, phone: String, vehicleType: String, licensePlate: String) {
        val uid = uid ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, error = null)
            runCatching {
                livreurRepository.updateProfile(
                    uid,
                    mapOf(
                        FirebaseFields.NAME to name,
                        FirebaseFields.PHONE to phone,
                        FirebaseFields.VEHICLE_TYPE to vehicleType,
                        FirebaseFields.LICENSE_PLATE to licensePlate,
                    ),
                )
                _uiState.value = _uiState.value.copy(isSaving = false, successMessage = "Profil mis à jour")
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(isSaving = false, error = e.message ?: "Erreur")
            }
        }
    }

    fun uploadProfilePhoto(file: File) {
        val uid = uid ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploadingPhoto = true, error = null)
            runCatching {
                val url = storageRepository.uploadProfilePhoto(uid, file)
                if (url != null) {
                    livreurRepository.updateProfile(uid, mapOf(FirebaseFields.PHOTO_URL to url))
                }
                _uiState.value = _uiState.value.copy(isUploadingPhoto = false)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(
                    isUploadingPhoto = false,
                    error = e.message ?: "Erreur upload photo",
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(successMessage = null, error = null)
    }
}
