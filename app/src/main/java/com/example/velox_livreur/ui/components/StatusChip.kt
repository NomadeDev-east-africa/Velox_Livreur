package com.example.velox_livreur.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.velox_livreur.core.utils.DeliveryStatus
import com.example.velox_livreur.core.utils.OrderStatus
import com.example.velox_livreur.ui.theme.ColorError
import com.example.velox_livreur.ui.theme.ColorSuccess
import com.example.velox_livreur.ui.theme.ColorWarning
import com.example.velox_livreur.ui.theme.OrangeNomade

@Composable
fun StatusChip(status: String, deliveryStatus: String? = null) {
    val (label, color) = resolveStatus(status, deliveryStatus)
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun resolveStatus(status: String, deliveryStatus: String?): Pair<String, Color> {
    if (status == OrderStatus.COMPLETED) return "Livré ✓" to ColorSuccess
    if (status == OrderStatus.CANCELLED) return "Annulé" to ColorError
    return when (deliveryStatus) {
        DeliveryStatus.PICKED_UP,
        DeliveryStatus.GOING_TO_CLIENT -> "En livraison" to OrangeNomade
        DeliveryStatus.AT_CLIENT -> "Arrivé chez le client" to ColorWarning
        DeliveryStatus.DELIVERED -> "Livré ✓" to ColorSuccess
        else -> "En route vers le resto" to OrangeNomade
    }
}
