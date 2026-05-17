package com.example.velox_livreur.ui.profile

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.example.velox_livreur.core.utils.PhotoHelper
import com.example.velox_livreur.core.utils.VehicleType
import com.example.velox_livreur.ui.theme.CockpitBackground
import com.example.velox_livreur.ui.theme.CockpitError
import com.example.velox_livreur.ui.theme.CockpitErrorContainer
import com.example.velox_livreur.ui.theme.CockpitSubText
import com.example.velox_livreur.ui.theme.CockpitSurface
import com.example.velox_livreur.ui.theme.CockpitSurfaceHigh
import com.example.velox_livreur.ui.theme.NeonGreen
import com.example.velox_livreur.ui.theme.NeonOrange
import java.io.File

@Composable
fun ProfileTab(
    onLogout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showLogoutDialog by remember { mutableStateOf(false) }

    val livreur = uiState.livreur

    var editName by remember(livreur?.id) { mutableStateOf(livreur?.name ?: "") }
    var editPhone by remember(livreur?.id) { mutableStateOf(livreur?.phone ?: "") }
    var editVehicleType by remember(livreur?.id) { mutableStateOf(livreur?.vehicleType ?: VehicleType.MOTO) }
    var editLicensePlate by remember(livreur?.id) { mutableStateOf(livreur?.licensePlate ?: "") }

    val isDirty = livreur != null && (
        editName != livreur.name ||
        editPhone != livreur.phone ||
        editVehicleType != livreur.vehicleType ||
        editLicensePlate != livreur.licensePlate
    )

    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) pendingPhotoFile?.let { viewModel.uploadProfilePhoto(it) }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(uiState.error) {
        uiState.error?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearMessages()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CockpitBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "DOSSIER PILOTE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CockpitSubText,
            letterSpacing = 2.5.sp,
            modifier = Modifier.fillMaxWidth(),
        )

        ProfilePhotoSection(
            photoUrl = livreur?.photoUrl,
            isUploading = uiState.isUploadingPhoto,
            onCameraClick = {
                val file = PhotoHelper.createTempPhotoFile(context, prefix = "profile")
                pendingPhotoFile = file
                cameraLauncher.launch(PhotoHelper.getUri(context, file))
            },
        )

        if (livreur != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = livreur.name.uppercase(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE4E2E1),
                    letterSpacing = 1.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgeChip(
                        icon = Icons.Default.VerifiedUser,
                        label = "${livreur.ratingFormatted} ★",
                        color = NeonOrange,
                    )
                    BadgeChip(
                        icon = Icons.Default.TwoWheeler,
                        label = "${livreur.totalDeliveries} missions",
                        color = NeonGreen,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatsGridCell(
                modifier = Modifier.weight(1f),
                label = "TOTAL LIVRAISONS",
                value = "${livreur?.totalDeliveries ?: 0}",
            )
            StatsGridCell(
                modifier = Modifier.weight(1f),
                label = "GAINS TOTAUX",
                value = livreur?.totalEarningsFormatted ?: "0 FDJ",
            )
        }

        InfoListSection(
            phone = livreur?.phone ?: "—",
            vehicleType = livreur?.vehicleType ?: VehicleType.MOTO,
            statusLabel = livreur?.statusLabel ?: "—",
        )

        SectionLabel("MODIFIER LE PROFIL")

        OutlinedTextField(
            value = editName,
            onValueChange = { editName = it },
            label = { Text("Nom complet", color = CockpitSubText) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = cockpitTextFieldColors(),
        )
        OutlinedTextField(
            value = editPhone,
            onValueChange = { editPhone = it },
            label = { Text("Téléphone", color = CockpitSubText) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = cockpitTextFieldColors(),
        )

        SectionLabel("VÉHICULE")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VehicleTypeButton(
                label = "MOTO",
                selected = editVehicleType == VehicleType.MOTO,
                onClick = { editVehicleType = VehicleType.MOTO },
                modifier = Modifier.weight(1f),
            )
            VehicleTypeButton(
                label = "VÉLO",
                selected = editVehicleType == VehicleType.VELO,
                onClick = { editVehicleType = VehicleType.VELO },
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = editLicensePlate,
            onValueChange = { editLicensePlate = it.uppercase() },
            label = { Text("Plaque d'immatriculation", color = CockpitSubText) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = cockpitTextFieldColors(),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    if (isDirty && !uiState.isSaving) NeonGreen else CockpitSurfaceHigh,
                )
                .clickable(enabled = isDirty && !uiState.isSaving) {
                    viewModel.saveProfile(editName, editPhone, editVehicleType, editLicensePlate)
                },
            contentAlignment = Alignment.Center,
        ) {
            if (uiState.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = CockpitBackground,
                )
            } else {
                Text(
                    text = "SAUVEGARDER",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDirty) CockpitBackground else CockpitSubText,
                    letterSpacing = 1.5.sp,
                )
            }
        }

        LogoutButton(onClick = { showLogoutDialog = true })

        Spacer(Modifier.height(8.dp))
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = CockpitSurface,
            titleContentColor = Color(0xFFE4E2E1),
            textContentColor = CockpitSubText,
            title = { Text("DÉCONNEXION", letterSpacing = 1.sp, fontWeight = FontWeight.Bold) },
            text = { Text("Voulez-vous vraiment vous déconnecter ?") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    onLogout()
                }) {
                    Text("Déconnecter", color = CockpitError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Annuler", color = CockpitSubText)
                }
            },
        )
    }
}

@Composable
private fun ProfilePhotoSection(
    photoUrl: String?,
    isUploading: Boolean,
    onCameraClick: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "ring_pulse")
    val ringAlphaState = transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "ringAlpha",
    )

    Box(contentAlignment = Alignment.BottomEnd) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .drawBehind {
                    val a = ringAlphaState.value
                    drawCircle(
                        brush = Brush.linearGradient(
                            listOf(NeonGreen.copy(alpha = a), NeonOrange.copy(alpha = a * 0.5f)),
                        ),
                        radius = size.minDimension / 2,
                    )
                }
                .padding(3.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "Photo de profil",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(94.dp)
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(94.dp)
                        .clip(CircleShape)
                        .background(CockpitSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "P",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonGreen,
                    )
                }
            }
        }

        if (isUploading) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
                color = NeonGreen,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(NeonGreen)
                    .border(2.dp, CockpitBackground, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = onCameraClick,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Default.PhotoCamera,
                        contentDescription = "Changer la photo",
                        tint = CockpitBackground,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgeChip(icon: ImageVector, label: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun StatsGridCell(modifier: Modifier = Modifier, label: String, value: String) {
    Column(
        modifier = modifier
            .glassCard()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = CockpitSubText, letterSpacing = 1.5.sp)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = NeonGreen)
    }
}

@Composable
private fun InfoListSection(phone: String, vehicleType: String, statusLabel: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfoRow(
            icon = Icons.Default.Call,
            label = "Téléphone",
            value = phone,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CockpitSurfaceHigh),
        )
        InfoRow(
            icon = if (vehicleType == VehicleType.VELO) Icons.AutoMirrored.Filled.DirectionsBike else Icons.Default.TwoWheeler,
            label = "Véhicule",
            value = if (vehicleType == VehicleType.VELO) "Vélo" else "Moto",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CockpitSurfaceHigh),
        )
        InfoRow(
            icon = Icons.Default.VerifiedUser,
            label = "Statut",
            value = statusLabel,
            valueColor = NeonGreen,
        )
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = Color(0xFFE4E2E1),
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(NeonGreen.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 10.sp, color = CockpitSubText, letterSpacing = 1.sp)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
        }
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
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun VehicleTypeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) NeonGreen else CockpitSurface)
            .border(
                1.dp,
                if (selected) NeonGreen else CockpitSurfaceHigh,
                RoundedCornerShape(4.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) CockpitBackground else CockpitSubText,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
private fun LogoutButton(onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "logout_pulse")
    val borderAlphaState = transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(2000), RepeatMode.Reverse),
        label = "logoutBorder",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(CockpitErrorContainer.copy(alpha = 0.6f))
            .drawBehind {
                drawRoundRect(
                    color = CockpitError.copy(alpha = borderAlphaState.value),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "SE DÉCONNECTER",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CockpitError,
            letterSpacing = 1.5.sp,
        )
    }
}

@Composable
private fun cockpitTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonGreen,
    unfocusedBorderColor = CockpitSurfaceHigh,
    focusedLabelColor = NeonGreen,
    unfocusedLabelColor = CockpitSubText,
    focusedTextColor = Color(0xFFE4E2E1),
    unfocusedTextColor = Color(0xFFE4E2E1),
    cursorColor = NeonGreen,
)

private fun Modifier.glassCard(cornerRadius: Dp = 12.dp): Modifier = this
    .clip(RoundedCornerShape(cornerRadius))
    .background(CockpitSurface.copy(alpha = 0.6f))
    .border(1.dp, CockpitSurfaceHigh, RoundedCornerShape(cornerRadius))

