package com.lunaru.controlfinanciero.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContactSupport
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunaru.controlfinanciero.BuildConfig
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import java.text.SimpleDateFormat
import java.util.*
import com.lunaru.controlfinanciero.ui.theme.AppTheme

@Composable
fun LockScreen(viewModel: SaaSViewModel) {
    val context = LocalContext.current
    val negocio by viewModel.negocioInfo.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()

    // Disable back button completely
    BackHandler(enabled = true) {
        // Do nothing, blocking back action
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background) // High-contrast premium dark slate background
    ) {
        // Abstract subtle error red/orange background circles
        val appColors = AppTheme.colors
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(appColors.negative.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.3f),
                    radius = size.width * 0.7f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Suspended license icon
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(appColors.negative.copy(alpha = 0.2f), shape = RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = "Licencia Suspendida",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(56.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Subscriptions expiration titles
            Text(
                text = "Acceso Restringido",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Tu suscripción SaaS ha vencido o tu licencia se encuentra temporalmente suspendida.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
            )

            // Business info details
            if (negocio != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(AppTheme.dimens.cardRadius)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "DETALLES DE LICENCIA",
                            style = AppTheme.typography.eyebrow,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Establecimiento: ${negocio?.nombreLocal}",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Estado: ${negocio?.estadoLicencia}",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val dateFormatted = if (negocio!!.fechaVencimiento.time > 0) {
                            try {
                                SimpleDateFormat("dd 'de' MMMM, yyyy", Locale.getDefault()).format(negocio!!.fechaVencimiento)
                            } catch (e: Exception) {
                                "N/A"
                            }
                        } else {
                            "Expirado"
                        }
                        Text(
                            text = "Vencimiento: $dateFormatted",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Contact admin button
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = "https://wa.me/${BuildConfig.ADM_PHONE}?text=Hola!%20Mi%20suscripción%20SaaS%20de%20Control%20Financiero%20ha%20caducado.%20Por%20favor,%20ayúdeme%20a%20renovarla.".toUri()
                    }
                    context.startActivity(intent)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ContactSupport, contentDescription = "Soporte")
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Contactar Administrador",
                    style = AppTheme.typography.buttonLabel,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Admin: pick another business instead of signing out.
            if (isAdmin) {
                OutlinedButton(
                    onClick = { viewModel.backToSelector() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = "Cambiar negocio")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Cambiar de negocio",
                        style = AppTheme.typography.buttonLabel,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Log out button to change accounts
            OutlinedButton(
                onClick = {
                    viewModel.logout()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Cerrar Sesión")
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cerrar Sesión",
                    style = AppTheme.typography.buttonLabel,
                )
            }
        }
    }
}
