package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunaru.controlfinanciero.ui.theme.AppAccent
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.ui.theme.Motion
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

/**
 * Pestaña de Temas dentro de Opciones. El acento se guarda en la configuración
 * del negocio (themeAccent), por lo que se sincroniza entre sus dispositivos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemasTabContent(viewModel: SaaSViewModel) {
    val themeMode by viewModel.themeMode.collectAsState()
    val accentKey by viewModel.accentKey.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val selectedAccent = remember(accentKey) { AppAccent.fromKey(accentKey) }

    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cardBgColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Temas",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = mainTextColor,
            )
            Text(
                text = "Elegí cómo se ve Lunaru en los teléfonos de este negocio.",
                fontSize = 12.sp,
                color = secondaryTextColor,
            )
        }

        // --- Apariencia clara / oscura / sistema ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Apariencia",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = mainTextColor,
                )
                Text(
                    text = "El modo claro u oscuro es solo para este teléfono.",
                    fontSize = 11.sp,
                    color = secondaryTextColor,
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeModeButton(
                        selected = themeMode == "LIGHT",
                        label = "Claro",
                        icon = { Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        onClick = { viewModel.setThemeMode("LIGHT") },
                        index = 0,
                    )
                    ThemeModeButton(
                        selected = themeMode == "DARK",
                        label = "Oscuro",
                        icon = { Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        onClick = { viewModel.setThemeMode("DARK") },
                        index = 1,
                    )
                    ThemeModeButton(
                        selected = themeMode != "LIGHT" && themeMode != "DARK",
                        label = "Sistema",
                        icon = { Icon(Icons.Default.SettingsSuggest, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        onClick = { viewModel.setThemeMode("SYSTEM") },
                        index = 2,
                    )
                }
            }
        }

        // --- Acento del negocio ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("accent_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Color de la app",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = mainTextColor,
                        )
                        Text(
                            text = if (isAdmin) {
                                "Modo revisión: el color del negocio es solo lectura."
                            } else {
                                "Se sincroniza con las demás personas de este negocio."
                            },
                            fontSize = 11.sp,
                            color = secondaryTextColor,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = selectedAccent.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                AppAccent.entries.chunked(3).forEach { rowAccents ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowAccents.forEach { accent ->
                            AccentOption(
                                accent = accent,
                                selected = accent == selectedAccent,
                                enabled = !isAdmin,
                                onClick = { viewModel.setThemeAccent(accent.key) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowAccents.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // --- Vista previa ---
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(AppTheme.colors.gradientStart, AppTheme.colors.gradientEnd),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "BALANCE NETO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                        Text(
                            text = "$1,240.00",
                            style = TextStyle(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = Color.White,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PreviewPill("INGRESOS +$820", Color(0xFF86EFAC))
                            PreviewPill("EGRESOS -$180", Color(0xFFFCA5A5))
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Vista previa",
                        fontSize = 11.sp,
                        color = secondaryTextColor,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "Guardar ingreso",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Estás revisando este negocio. Podés ver su tema, pero los cambios de color están deshabilitados.",
                    fontSize = 11.sp,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleChoiceSegmentedButtonRowScope.ThemeModeButton(
    selected: Boolean,
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int,
) {
    SegmentedButton(
        selected = selected,
        onClick = onClick,
        shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
        modifier = modifier,
        icon = { icon() },
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        },
    )
}

@Composable
private fun AccentOption(
    accent: AppAccent,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val animatedContainer by animateColorAsState(
        targetValue = containerColor,
        animationSpec = Motion.settle(),
        label = "accentContainer",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = Motion.settle(),
        label = "accentBorderWidth",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = Motion.settle(),
        label = "accentBorderColor",
    )
    val swatchScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = Motion.pop(),
        label = "accentSwatchScale",
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = Motion.pop(),
        label = "accentCheck",
    )

    val labelColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        mainTextColor
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = animatedContainer,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier.semantics { contentDescription = "Tema ${accent.label}" },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accent.swatch)
                        .then(
                            Modifier.graphicsLayer {
                                scaleX = swatchScale
                                scaleY = swatchScale
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = if (accent.swatch.luminance() > 0.5f) Color.Black else Color.White,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                val scale = 0.6f + 0.4f * checkProgress
                                scaleX = scale
                                scaleY = scale
                                alpha = checkProgress
                            },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = accent.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = labelColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PreviewPill(text: String, color: Color) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
