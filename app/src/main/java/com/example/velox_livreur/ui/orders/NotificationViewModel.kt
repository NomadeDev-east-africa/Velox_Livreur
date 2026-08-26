package com.example.velox_livreur.ui.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.velox_livreur.core.utils.AppConfig
import com.example.velox_livreur.core.utils.OrderStatus
import com.example.velox_livreur.data.model.AcceptOrderResult
import com.example.velox_livreur.data.model.AcceptOrderState
import com.example.velox_livreur.data.model.LivreurNotification
import com.example.velox_livreur.data.model.Order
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
    // Commandes "ready" visibles par parcours libre, hors celles déjà couvertes
    // par une notification personnelle ci-dessus (pas de doublon de carte).
    val availableOrders: List<Order> = emptyList(),
    val isLoading: Boolean = true,
    val acceptState: AcceptOrderState = AcceptOrderState.IDLE,
    val acceptedOrderId: String? = null,
    val isClearingStale: Boolean = false,
    val error: String? = null,
    val showAlreadyTakenDialog: Boolean = false,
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

    // Dernière liste de notifications personnelles reçue, pour recalculer
    // availableOrders (exclusion des commandes déjà couvertes par une notif).
    private var rawNotifications: List<LivreurNotification> = emptyList()

    init {
        observeNotifications()
        observeAvailableOrders()
    }

    private fun observeNotifications() {
        val uid = uid ?: return
        notificationRepository.observeAvailableNotifications(uid)
            .distinctUntilChanged()
            .onEach { list ->
                val cutoff = System.currentTimeMillis() - AppConfig.NOTIFICATION_TTL_MILLIS
                // Commandes non accomplies depuis plus de 5h : on les supprime
                // définitivement (document Firestore) et on les retire de la liste.
                // createdAt == 0L => serverTimestamp pas encore résolu : on garde.
                val (fresh, stale) = list.partition {
                    it.createdAt == 0L || it.createdAt >= cutoff
                }
                stale.forEach { expired ->
                    viewModelScope.launch {
                        runCatching { notificationRepository.deleteNotification(expired.id) }
                    }
                }
                rawNotifications = fresh
                _uiState.value = _uiState.value.copy(
                    notifications = fresh,
                    availableOrders = _uiState.value.availableOrders.excludeAlreadyNotified(fresh),
                    isLoading = false,
                )
            }
            .launchIn(viewModelScope)
    }

    private fun observeAvailableOrders() {
        orderRepository.observeAvailableOrders()
            .distinctUntilChanged()
            .onEach { list ->
                _uiState.value = _uiState.value.copy(
                    availableOrders = list.excludeAlreadyNotified(rawNotifications),
                )
            }
            .launchIn(viewModelScope)
    }

    private fun List<Order>.excludeAlreadyNotified(notifications: List<LivreurNotification>): List<Order> {
        val notifiedOrderIds = notifications.map { it.orderId }.toSet()
        return filter { it.id !in notifiedOrderIds }
    }

    fun acceptOrder(notification: LivreurNotification) {
        performAccept(orderId = notification.orderId, notificationId = notification.id)
    }

    // Commande récupérée par parcours libre (Commandes disponibles), sans
    // notification personnelle associée.
    fun acceptAvailableOrder(order: Order) {
        performAccept(orderId = order.id, notificationId = "")
    }

    private fun performAccept(orderId: String, notificationId: String) {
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
                    orderId = orderId,
                    livreurId = uid,
                    livreurName = livreur.name,
                    notificationId = notificationId,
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
                is AcceptOrderResult.AlreadyTaken -> {
                    _uiState.value = _uiState.value.copy(
                        acceptState = AcceptOrderState.ERROR,
                        showAlreadyTakenDialog = true,
                    )
                    // Best-effort : la carte périmée disparaît de la liste. Si la
                    // règle Firestore sur livreurNotifications bloque ce champ, la
                    // popup reste quand même la vérité (le prochain snapshot du
                    // listener finira de toute façon par filtrer côté serveur).
                    if (notificationId.isNotBlank()) {
                        runCatching { notificationRepository.rejectNotification(notificationId) }
                    }
                }
            }
        }
    }

    fun dismissAlreadyTakenDialog() {
        _uiState.value = _uiState.value.copy(showAlreadyTakenDialog = false)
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
