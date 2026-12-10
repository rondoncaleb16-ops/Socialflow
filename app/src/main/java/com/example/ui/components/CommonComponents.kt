package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SocialNetwork
import com.example.data.model.UserSession
import com.example.ui.DispatchPayload

@Composable
fun Brand3DEmblem(
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val corner = size * 0.28f
    val ledge = (size * 0.08f).coerceAtLeast(2.dp)
    val shape = RoundedCornerShape(corner)
    val lipColor = lerp(MaterialTheme.colorScheme.primary, Color.Black, 0.45f)

    Box(
        modifier = modifier
            .size(width = size, height = size + ledge)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(size)
                .align(Alignment.BottomCenter)
                .clip(shape)
                .background(lipColor)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(size)
                .align(Alignment.TopCenter)
                .shadow(elevation = 6.dp, shape = shape, clip = false)
                .clip(shape)
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        )
                    ),
                    shape = shape
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_socialflow_fg),
                contentDescription = "Logo 3D de SocialFlow",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(size * 0.45f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
fun Tactile3DCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    depth: Dp = 5.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    accentColor: Color = MaterialTheme.colorScheme.outline,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isLight = containerColor.luminance() > 0.4f
    val shape = RoundedCornerShape(cornerRadius)
    val baseLedgeColor = if (highlighted) {
        lerp(MaterialTheme.colorScheme.primary, Color.Black, 0.25f)
    } else if (isLight) {
        lerp(accentColor, Color.Black, 0.16f).copy(alpha = 0.55f)
    } else {
        Color.Black.copy(alpha = 0.72f)
    }
    val topHighlight = lerp(containerColor, Color.White, if (isLight) 0.55f else 0.07f)
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            if (isLight) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.16f),
            if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else accentColor.copy(alpha = 0.45f)
        )
    )

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = depth)
                .clip(shape)
                .background(baseLedgeColor)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = depth)
                .shadow(
                    elevation = if (highlighted) 8.dp else 4.dp,
                    shape = shape,
                    clip = false
                ),
            shape = shape,
            color = containerColor,
            border = BorderStroke(
                width = if (highlighted) 1.5.dp else 1.dp,
                brush = borderBrush
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(topHighlight, containerColor)
                        )
                    )
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun Tactile3DButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    cornerRadius: Dp = 16.dp,
    depth: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) depth - 1.dp else 0.dp,
        label = "tactile_button_press"
    )

    val effectiveContainer = if (enabled) {
        containerColor
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val effectiveContent = if (enabled) {
        contentColor
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }
    val ledgeColor = if (enabled) {
        lerp(containerColor, Color.Black, 0.36f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp + depth)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = depth)
                .clip(shape)
                .background(ledgeColor)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(bottom = depth)
                .offset(y = pressOffset),
            shape = shape,
            color = effectiveContainer,
            contentColor = effectiveContent,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (enabled) 0.36f else 0.08f),
                        Color.Transparent
                    )
                )
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (enabled) 0.18f else 0f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                ProvideTextStyle(
                    value = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = effectiveContent
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun Tactile3DIconTile(
    icon: ImageVector,
    contentDescription: String?,
    containerColor: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val shape = RoundedCornerShape(size * 0.3f)
    val lipColor = lerp(containerColor, Color.Black, 0.22f)
    Box(modifier = modifier.size(width = size, height = size + 3.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(size)
                .align(Alignment.BottomCenter)
                .clip(shape)
                .background(lipColor)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(size)
                .align(Alignment.TopCenter),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
    }
}

@Composable
fun AccountBadgePill(
    session: UserSession,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUnlimited = session.isEffectiveUnlimited
    val bgColor = if (isUnlimited) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val lipColor = lerp(bgColor, Color.Black, 0.2f)
    val shape = RoundedCornerShape(999.dp)

    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("account_badge_pill")
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 3.dp)
                .clip(shape)
                .background(lipColor)
        )
        Surface(
            modifier = Modifier.padding(bottom = 3.dp),
            shape = shape,
            color = bgColor,
            border = BorderStroke(
                width = 1.dp,
                color = if (isUnlimited) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isUnlimited) Icons.Filled.AllInclusive else Icons.Filled.Person,
                    contentDescription = if (isUnlimited) "Propietario ilimitado" else "Usuario público",
                    modifier = Modifier.size(16.dp),
                    tint = if (isUnlimited) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                )
                Text(
                    text = if (isUnlimited) "Ilimitado" else "${session.remainingPosts} disp.",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isUnlimited) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = "Cuenta",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AccountMenuDialog(
    currentSession: UserSession,
    onTogglePublicPreview: () -> Unit,
    onSignOutClick: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Cuenta y sesión",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Tactile3DCard(
                    cornerRadius = 16.dp,
                    depth = 3.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Tactile3DIconTile(
                            icon = if (currentSession.isOwnerAdmin) Icons.Filled.Verified else Icons.Filled.Person,
                            contentDescription = null,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            tint = MaterialTheme.colorScheme.primary,
                            size = 40.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSession.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = currentSession.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Plan: ${currentSession.planTier.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (currentSession.isOwnerAdmin) {
                    Tactile3DCard(
                        cornerRadius = 16.dp,
                        depth = 3.dp,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Vista usuario público",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "Prueba cómo ven los límites y planes otros usuarios",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = currentSession.isPreviewingPublicMode,
                                onCheckedChange = { onTogglePublicPreview() },
                                modifier = Modifier.testTag("toggle_public_preview_switch")
                            )
                        }
                    }
                }

                HorizontalDivider()

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOutClick()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Cerrar sesión",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cerrar sesión / Cambiar cuenta")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
            }
        }
    )
}

@Composable
fun QuotaLimitDialog(
    onGoToPlans: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Tactile3DIconTile(
                icon = Icons.Filled.RocketLaunch,
                contentDescription = "Límite alcanzado",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Alcanzaste el límite de tu plan",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = "Has agotado tus publicaciones disponibles. Mejora a Creador Pro / Agencia o compra un paquete de publicaciones extra para continuar.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Tactile3DButton(
                onClick = {
                    onDismiss()
                    onGoToPlans()
                },
                modifier = Modifier.testTag("quota_dialog_upgrade_btn")
            ) {
                Text("Ver planes y paquetes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiNetworkDispatchSheet(
    payload: DispatchPayload,
    onDispatchNetwork: (SocialNetwork) -> Unit,
    onDismiss: () -> Unit
) {
    var dispatchedNetworks by remember { mutableStateOf(setOf<SocialNetwork>()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Publicación guardada",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Toca cada red seleccionada para enviar tu publicación directamente a la app correspondiente.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            payload.networks.forEach { network ->
                val isDone = dispatchedNetworks.contains(network)
                Tactile3DCard(
                    cornerRadius = 16.dp,
                    depth = 4.dp,
                    containerColor = if (isDone) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    highlighted = isDone,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = network.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isDone) "Enviado al selector" else "Listo para publicar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (isDone) {
                            OutlinedButton(
                                onClick = { onDispatchNetwork(network) },
                                modifier = Modifier.testTag("redispatch_${network.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Enviado",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reenviar")
                            }
                        } else {
                            Tactile3DButton(
                                onClick = {
                                    dispatchedNetworks = dispatchedNetworks + network
                                    onDispatchNetwork(network)
                                },
                                depth = 3.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("dispatch_${network.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Enviar",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enviar")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("close_dispatch_sheet_btn")
            ) {
                Text("Finalizar")
            }
        }
    }
}
