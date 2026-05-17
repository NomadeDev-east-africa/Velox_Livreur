package com.example.velox_livreur.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.velox_livreur.data.model.Livreur
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.ui.theme.CockpitBackground
import com.example.velox_livreur.ui.theme.CockpitSubText
import com.example.velox_livreur.ui.theme.CockpitSurface
import com.example.velox_livreur.ui.theme.CockpitSurfaceHigh
import com.example.velox_livreur.ui.theme.NeonGreen
import com.example.velox_livreur.ui.theme.NeonOrange
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryTab(
    livreur: Livreur?,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedPeriod by remember { mutableIntStateOf(0) }

    if (uiState.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NeonGreen)
        }
        return
    }

    // Périodes glissantes : garantit toujours mois ≥ semaine ≥ aujourd'hui
    // (weekStart calqué sur début de semaine calendaire pouvait déborder sur le mois précédent)
    val weekStart = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -7)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val monthStart = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -30)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val filteredOrders = when (selectedPeriod) {
        0 -> uiState.orders.filter { (it.deliveredAt ?: 0L) >= uiState.todayStart }
        1 -> uiState.orders.filter { (it.deliveredAt ?: 0L) >= weekStart }
        2 -> uiState.orders.filter { (it.deliveredAt ?: 0L) >= monthStart }
        else -> uiState.orders
    }

    val periodEarnings = filteredOrders.sumOf { it.driverEarnings }
    val periodDeliveries = filteredOrders.size
    val avgEarnings = if (periodDeliveries > 0) periodEarnings / periodDeliveries else 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CockpitBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "GAINS DE MISSION",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CockpitSubText,
                letterSpacing = 2.5.sp,
            )
            Spacer(Modifier.height(12.dp))
            PeriodSelector(
                selected = selectedPeriod,
                onSelect = { selectedPeriod = it },
            )
        }

        item {
            HeroEarningsCard(earnings = "${periodEarnings.toInt()} FDJ")
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SubStatCard(
                    modifier = Modifier.weight(1f),
                    label = "LIVRAISONS",
                    value = "$periodDeliveries",
                )
                SubStatCard(
                    modifier = Modifier.weight(1f),
                    label = "GAIN MOYEN",
                    value = "${avgEarnings.toInt()} FDJ",
                )
            }
        }

        item {
            PerformanceFluxSection(orders = filteredOrders)
        }

        if (filteredOrders.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Aucune livraison sur cette période",
                        color = CockpitSubText,
                        fontSize = 13.sp,
                    )
                }
            }
        } else {
            item {
                Text(
                    text = "HISTORIQUE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CockpitSubText,
                    letterSpacing = 2.sp,
                )
            }
            items(filteredOrders, key = { it.id }) { order ->
                HistoryOrderCard(order = order)
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun PeriodSelector(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("Aujourd'hui", "Semaine", "Mois")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CockpitSurface)
            .border(1.dp, CockpitSurfaceHigh, RoundedCornerShape(8.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val isActive = selected == index
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isActive) NeonGreen else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    color = if (isActive) Color(0xFF0A0A0A) else CockpitSubText,
                )
            }
        }
    }
}

@Composable
private fun HeroEarningsCard(earnings: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "GAINS TOTAUX",
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = CockpitSubText,
            letterSpacing = 2.sp,
        )
        Text(
            text = earnings,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            color = NeonGreen,
            lineHeight = 44.sp,
        )
    }
}

@Composable
private fun SubStatCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
) {
    Column(
        modifier = modifier
            .glassCard()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = CockpitSubText,
            letterSpacing = 2.sp,
        )
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = NeonGreen,
        )
    }
}

@Composable
private fun PerformanceFluxSection(orders: List<Order>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "PERFORMANCE FLUX",
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = CockpitSubText,
            letterSpacing = 2.sp,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
        ) {
            val bars = listOf(0.25f, 0.4f, 0.6f, 0.8f, 0.75f, 0.5f, 0.3f, 0.2f, 0.25f, 0.4f, 0.6f, 1.0f)
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                bars.forEach { fraction ->
                    val isHighlight = fraction >= 0.7f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(fraction)
                            .background(
                                if (isHighlight) NeonGreen else NeonGreen.copy(alpha = fraction * 0.5f),
                                RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryOrderCard(order: Order) {
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
    val deliveredDate = order.deliveredAt?.let { dateFormatter.format(Date(it)) } ?: "—"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(NeonGreen.copy(alpha = 0.1f))
                .border(1.dp, NeonGreen.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = order.restaurantName.firstOrNull()?.uppercase() ?: "R",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = NeonGreen,
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = order.restaurantName,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE4E2E1),
                maxLines = 1,
            )
            Text(
                text = deliveredDate,
                fontSize = 11.sp,
                color = CockpitSubText,
            )
        }

        Text(
            text = "${order.driverEarnings.toInt()} FDJ",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = NeonGreen,
        )
    }
}

private fun Modifier.glassCard(cornerRadius: Dp = 12.dp): Modifier = this
    .clip(RoundedCornerShape(cornerRadius))
    .background(CockpitSurface.copy(alpha = 0.6f))
    .border(1.dp, CockpitSurfaceHigh, RoundedCornerShape(cornerRadius))
