package com.example.velox_livreur.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.velox_livreur.core.utils.AppPreferences
import com.example.velox_livreur.core.utils.LocationServiceManager
import com.example.velox_livreur.data.model.Livreur
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.example.velox_livreur.domain.repository.OrderRepository
import androidx.compose.runtime.Stable
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@Stable
data class HomeUiState(
    val livreur: Livreur? = null,
    val activeOrder: Order? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val restoredOrderId: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val livreurRepository: LivreurRepository,
    private val orderRepository: OrderRepository,
    private val prefs: AppPreferences,
    private val locationServiceManager: LocationServiceManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val uid: String? get() = authRepository.currentUid

    // null = pas encore observé (permet de réagir à l'état initial)
    private var lastOnlineState: Boolean? = null

    init {
        observeLivreur()
        observeActiveOrder()
        checkCrashRecovery()
    }

    private fun observeLivreur() {
        val uid = uid ?: return
        livreurRepository.observeLivreur(uid)
            .distinctUntilChanged()
            .onEach { livreur ->
                _uiState.value = _uiState.value.copy(livreur = livreur, isLoading = false)
                reactToOnlineChange(livreur?.isOnline == true)
            }
            .launchIn(viewModelScope)
    }

    private fun observeActiveOrder() {
        val uid = uid ?: return
        orderRepository.observeActiveOrder(uid)
            .distinctUntilChanged()
            .onEach { order ->
                _uiState.value = _uiState.value.copy(activeOrder = order)
                prefs.saveCurrentOrderId(order?.id)
            }
            .launchIn(viewModelScope)
    }

    private fun reactToOnlineChange(isNowOnline: Boolean) {
        if (lastOnlineState == isNowOnline) return
        lastOnlineState = isNowOnline
        if (isNowOnline) locationServiceManager.start()
        else locationServiceManager.stop()
    }

    private fun checkCrashRecovery() {
        viewModelScope.launch {
            val savedOrderId = prefs.currentOrderId.first()
            if (savedOrderId != null) {
                _uiState.value = _uiState.value.copy(restoredOrderId = savedOrderId)
            }
        }
    }

    fun consumeRestoredOrder() {
        _uiState.value = _uiState.value.copy(restoredOrderId = null)
    }

    fun toggleOnline() {
        val uid = uid ?: return
        val current = _uiState.value.livreur ?: return
        viewModelScope.launch {
            runCatching {
                val goingOnline = !current.isOnline
                livreurRepository.updateOnlineStatus(uid, goingOnline)
                if (!goingOnline && current.isAvailable) {
                    livreurRepository.updateAvailability(uid, false)
                }
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun toggleAvailable() {
        val uid = uid ?: return
        val current = _uiState.value.livreur ?: return
        if (!current.isOnline) return
        viewModelScope.launch {
            runCatching {
                livreurRepository.updateAvailability(uid, !current.isAvailable)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun signOut(onDone: () -> Unit) {
        val uid = uid ?: return
        viewModelScope.launch {
            locationServiceManager.stop()
            authRepository.signOut(uid)
            prefs.clearAll()
            FirebaseCrashlytics.getInstance().setUserId("")
            onDone()
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
