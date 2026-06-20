package com.example.velox_livreur.ui.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.velox_livreur.core.utils.OrderStatus
import com.example.velox_livreur.data.model.AcceptOrderResult
import com.example.velox_livreur.data.model.AcceptOrderState
import com.example.velox_livreur.data.model.LivreurNotification
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.example.velox_livreur.domain.repository.NotificationRepository
import com.example.velox_livreur.domain.repository.OrderRepository
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationUiState(
    val notifications: List<LivreurNotification> = emptyList(),
    val isLoading: Boolean = true,
    val acceptState: AcceptOrderState = AcceptOrderState.IDLE,
    val acceptedOrderId: String? = null,
    val isClearingStale: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository,
    private val orderRepository: OrderRepository,
    private val livreurRepository: LivreurRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    private val uid: String? get() = authRepository.currentUid

    init {
        observeNotifications()
    }

    private fun observeNotifications() {
        val uid = uid ?: return
        notificationRepository.observeAvailableNotifications(uid)
            .distinctUntilChanged()
            .onEach { list ->
                _uiState.value = _uiState.value.copy(
                    notifications = list,
                    isLoading = false,
                )
            }
            .launchIn(viewModelScope)
    }

    fun acceptOrder(notification: LivreurNotification) {
        val uid = uid ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(acceptState = AcceptOrderState.ACCEPTING)

            val livreur = livreurRepository.getLivreur(uid)
            if (livreur == null || !livreur.canAcceptOrders) {
                _uiState.value = _uiState.value.copy(
                    acceptState = AcceptOrderState.ERROR,
                    error = "Vous n'êtes pas disponible pour accepter des commandes",
                )
                return@launch
            }

            val result = runCatching {
                orderRepository.acceptOrder(
                    orderId = notification.orderId,
                    livreurId = uid,
                    livreurName = livreur.name,
                    notificationId = notification.id,
                )
            }.getOrElse { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(
                    acceptState = AcceptOrderState.ERROR,
                    error = e.message ?: "Erreur lors de l'acceptation",
                )
                return@launch
            }

            when (result) {
                is AcceptOrderResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        acceptState = AcceptOrderState.SUCCESS,
                        acceptedOrderId = result.orderId,
                    )
                }
                is AcceptOrderResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        acceptState = AcceptOrderState.ERROR,
                        error = result.message,
                    )
                }
            }
        }
    }

    fun rejectOrder(notification: LivreurNotification) {
        viewModelScope.launch {
            runCatching {
                notificationRepository.rejectNotification(notification.id)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun clearStaleNotifications() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isClearingStale = true)
            val removed = _uiState.value.notifications
                .map { notification ->
                    async {
                        runCatching {
                            val order = orderRepository.getOrder(notification.orderId)
                            if (order == null || order.status != OrderStatus.READY || order.deliveryDriverId != null) {
                                notificationRepository.rejectNotification(notification.id)
                                1
                            } else 0
                        }.getOrElse { 0 }
                    }
                }
                .awaitAll()
                .sum()
            _uiState.value = _uiState.value.copy(
                isClearingStale = false,
                error = if (removed > 0) "$removed commande(s) obsolète(s) supprimée(s)" else "Toutes les commandes sont disponibles",
            )
        }
    }

    fun consumeAcceptedOrder() {
        _uiState.value = _uiState.value.copy(
            acceptState = AcceptOrderState.IDLE,
            acceptedOrderId = null,
        )
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null, acceptState = AcceptOrderState.IDLE)
    }
}
