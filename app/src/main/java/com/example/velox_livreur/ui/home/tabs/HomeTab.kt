package com.example.velox_livreur.ui.home.tabs

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.ui.home.HomeUiState
import com.example.velox_livreur.ui.theme.CockpitBackground
import com.example.velox_livreur.ui.theme.CockpitError
import com.example.velox_livreur.ui.theme.CockpitErrorContainer
import com.example.velox_livreur.ui.theme.CockpitSubText
import com.example.velox_livreur.ui.theme.CockpitSurface
import com.example.velox_livreur.ui.theme.CockpitSurfaceHigh
import com.example.velox_livreur.ui.theme.NeonGreen
import com.example.velox_livreur.ui.theme.NeonOrange

@Stable
private fun Modifier.glassCard(cornerRadius: Dp = 12.dp): Modifier = this
    .clip(RoundedCornerShape(cornerRadius))
    .background(CockpitSurface.copy(alpha = 0.6f))
    .border(1.dp, CockpitSurfaceHigh, RoundedCornerShape(cornerRadius))

@Composable
fun HomeTab(
    uiState: HomeUiState,
    onToggleOnline: () -> Unit,
    onToggleAvailable: () -> Unit,
    onViewAvailableOrders: () -> Unit,
    onNavigateToDelivery: (String) -> Unit,
) {
    if (uiState.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NeonGreen)
        }
        return
    }

    val livreur = uiState.livreur

    val isOnline = livreur?.isOnline ?: false
    val isAvailable = livreur?.isAvailable ?: false
    val canAcceptOrders = livreur?.canAcceptOrders == true
    val activeOrder = uiState.activeOrder

    val telemetryValues by remember(livreur) {
        derivedStateOf {
            Triple(
                livreur?.totalDeliveries ?: 0,
                livreur?.ratingFormatted ?: "0.0",
                livreur?.totalEarningsFormatted ?: "0 FDJ"
            )
        }
    }

    // Animations pulsées gardées derrière isOnline : sans cette garde, les 3
    // rememberInfiniteTransition tournent en continu à 60 fps tant que l'écran
    // d'accueil est affiché (RadarCanvas est visible en permanence), même
    // livreur hors ligne — ça sature inutilement le rendu (flood gralloc4
    // "@set_metadata: update dataspace" observé en logcat) pour une animation
    // qui n'a de sens que quand le livreur est actif. isAvailable ne peut de
    // toute façon jamais être true si isOnline est false (cf. HomeViewModel),
    // donc aucune carte "active" ne peut être privée de son pulse ici.
    val slowPulse: Float
    val fastPulse: Float
    val radarPulse: Float
    if (isOnline) {
        val transition = rememberInfiniteTransition(label = "home_anim")
        slowPulse = transition.animateFloat(
            initialValue = 0.8f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(2500), RepeatMode.Reverse),
            label = "slowPulse",
        ).value
        fastPulse = transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.5f,
            animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
            label = "fastPulse",
        ).value
        radarPulse = transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.4f,
            animationSpec = infiniteRepeatable(tween(2000), RepeatMode.Reverse),
            label = "radarPulse",
        ).value
    } else {
        slowPulse = 0f
        fastPulse = 1f
        radarPulse = 1f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CockpitBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionLabel("SYSTEME STATUT")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusGlassCard(
                modifier = Modifier.weight(1f),
                label = "EN LIGNE",
                active = isOnline,
                activeColor = NeonGreen,
                pulseAlpha = slowPulse,
                onClick = onToggleOnline,
            )
            StatusGlassCard(
                modifier = Modifier.weight(1f),
                label = "DISPONIBLE",
                active = isAvailable,
                activeColor = NeonOrange,
                pulseAlpha = slowPulse,
                onClick = onToggleAvailable,
            )
        }

        if (uiState.showLocationDisabledBanner) {
            LocationDisabledBanner()
        }

        SectionLabel("RADAR DE ZONE")

        RadarCanvas(
            pulseAlpha = radarPulse,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .glassCard()
                .padding(8.dp),
        )

        if (canAcceptOrders) {
            PulsingMissionAlert(
                pulseAlpha = slowPulse,
                dotAlpha = fastPulse,
                onClick = onViewAvailableOrders,
            )
        }

        activeOrder?.let { order ->
            ActiveMissionCard(
                order = order,
                onContinue = { onNavigateToDelivery(order.id) },
            )
        }

        SectionLabel("TELEMETRIE PILOTE")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TelemetryCell(
                modifier = Modifier.weight(1f),
                label = "LIVRAISONS",
                value = "${telemetryValues.first}",
                valueColor = NeonGreen,
            )
            TelemetryCell(
                modifier = Modifier.weight(1f),
                label = "RATING",
                value = telemetryValues.second,
                valueColor = NeonOrange,
                suffix = " ★",
            )
        }

        WalletCard(earnings = telemetryValues.third)

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LocationDisabledBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CockpitErrorContainer.copy(alpha = 0.25f))
            .border(1.dp, CockpitError.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            Icons.Default.LocationOff,
            contentDescription = null,
            tint = CockpitError,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = "Vous n'êtes pas considéré comme disponible car votre localisation est désactivée.",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = CockpitError,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = CockpitSubText,
        letterSpacing = 2.sp,
    )
}

@Composable
private fun StatusGlassCard(
    modifier: Modifier = Modifier,
    label: String,
    active: Boolean,
    activeColor: Color,
    pulseAlpha: Float,
    onClick: () -> Unit,
) {
    val borderAlpha = if (active) pulseAlpha else 0f

    Box(
        modifier = modifier
            .glassCard()
            .drawBehind {
                drawRoundRect(
                    color = if (active) activeColor.copy(alpha = borderAlpha) else CockpitSurfaceHigh,
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            }
            .clickable(onClick = onClick)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(
                        if (active) activeColor.copy(alpha = 0.3f) else CockpitSurfaceHigh,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(if (active) activeColor else CockpitSubText, CircleShape),
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (active) activeColor else CockpitSubText,
                letterSpacing = 1.5.sp,
            )
        }
    }
}

@Composable
private fun RadarCanvas(
    pulseAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val neonColor = NeonGreen

    Box(
        modifier = modifier.background(Color(0xFF0E0E0E), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = minOf(cx, cy)

            listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { fraction ->
                drawCircle(
                    color = neonColor.copy(alpha = 0.15f),
                    radius = maxR * fraction,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            val crosshairAlpha = 0.2f
            drawLine(
                color = neonColor.copy(alpha = crosshairAlpha),
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = neonColor.copy(alpha = crosshairAlpha),
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = 1.dp.toPx(),
            )

            drawCircle(
                color = neonColor.copy(alpha = 0.3f * pulseAlpha),
                radius = 20.dp.toPx(),
                center = Offset(cx, cy),
            )
            drawCircle(
                color = neonColor.copy(alpha = pulseAlpha),
                radius = 6.dp.toPx(),
                center = Offset(cx, cy),
            )
        }
    }
}

@Composable
private fun PulsingMissionAlert(
    pulseAlpha: Float,
    dotAlpha: Float,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .drawBehind {
                drawRoundRect(
                    color = NeonGreen.copy(alpha = pulseAlpha),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            }
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PulsingDot(alpha = dotAlpha)
            Column {
                Text(
                    text = "COMMANDES DISPONIBLES",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonGreen,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = "Nouvelles missions en attente",
                    fontSize = 11.sp,
                    color = CockpitSubText,
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.NavigateNext,
            contentDescription = null,
            tint = NeonGreen,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ActiveMissionCard(order: Order, onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .border(1.dp, NeonOrange.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "MISSION EN COURS",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = NeonOrange,
            letterSpacing = 2.sp,
        )
        Text(
            text = order.restaurantName,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFE4E2E1),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.LocationOn,
                contentDescription = null,
                tint = CockpitSubText,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = order.deliveryAddress,
                fontSize = 12.sp,
                color = CockpitSubText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(NeonOrange)
                .clickable(onClick = onContinue)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "CONTINUER LA LIVRAISON",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0A0A0A),
                letterSpacing = 1.sp,
            )
        }
    }
}

@Composable
private fun TelemetryCell(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color,
    suffix: String = "",
) {
    Column(
        modifier = modifier
            .glassCard()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = CockpitSubText,
            letterSpacing = 2.sp,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                lineHeight = 30.sp,
            )
            if (suffix.isNotEmpty()) {
                Text(
                    text = suffix,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = valueColor.copy(alpha = 0.7f),
                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun WalletCard(earnings: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "WALLET",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = CockpitSubText,
                letterSpacing = 2.sp,
            )
            Text(
                text = "Gains totaux",
                fontSize = 12.sp,
                color = CockpitSubText,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                tint = NeonGreen,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = earnings,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = NeonGreen,
            )
        }
    }
}

@Composable
private fun PulsingDot(alpha: Float) {
    Canvas(modifier = Modifier.size(14.dp)) {
        drawCircle(color = NeonGreen.copy(alpha = 0.3f * alpha), radius = 7.dp.toPx())
        drawCircle(color = NeonGreen.copy(alpha = alpha), radius = 4.dp.toPx())
    }
}