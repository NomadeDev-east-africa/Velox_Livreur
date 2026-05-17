package com.example.velox_livreur.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.OrderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.util.Calendar
import javax.inject.Inject

data class HistoryUiState(
    val orders: List<Order> = emptyList(),
    val isLoading: Boolean = true,
    val todayStart: Long = 0L,
) {
    val todayDeliveries: Int
        get() = orders.count { (it.deliveredAt ?: 0L) >= todayStart }

    val todayEarnings: Double
        get() = orders.filter { (it.deliveredAt ?: 0L) >= todayStart }
            .sumOf { it.driverEarnings }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val orderRepository: OrderRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val todayStart: Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val _uiState = MutableStateFlow(HistoryUiState(todayStart = todayStart))
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        observeHistory()
    }

    private fun observeHistory() {
        val uid = authRepository.currentUid ?: return
        orderRepository.observeOrderHistory(uid)
            .distinctUntilChanged()
            .onEach { orders ->
                _uiState.value = _uiState.value.copy(orders = orders, isLoading = false)
            }
            .launchIn(viewModelScope)
    }
}
