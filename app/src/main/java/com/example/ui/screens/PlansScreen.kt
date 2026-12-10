package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CreditPack
import com.example.data.model.CryptoAsset
import com.example.data.model.PendingCryptoInvoice
import com.example.data.model.PlanTier
import com.example.data.model.UserSession
import com.example.ui.components.Tactile3DButton
import com.example.ui.components.Tactile3DCard
import com.example.ui.components.Tactile3DIconTile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlansScreen(
    session: UserSession,
    isCryptoPayConfigured: Boolean,
    selectedCryptoAsset: CryptoAsset,
    pendingInvoice: PendingCryptoInvoice?,
    isProcessingPayment: Boolean,
    ownerTestCryptoCheckout: Boolean,
    onToggleOwnerTestCryptoCheckout: () -> Unit,
    onTogglePublicPreview: () -> Unit,
    onSelectCryptoAsset: (CryptoAsset) -> Unit,
    onActivatePlan: (PlanTier) -> Unit,
    onPurchasePack: (CreditPack) -> Unit,
    onOpenInvoiceUrl: (String) -> Unit,
    onVerifyInvoice: () -> Unit,
    onDismissInvoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Tactile3DCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                cornerRadius = 22.dp,
                depth = 5.dp,
                containerColor = if (session.isEffectiveUnlimited) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                highlighted = session.isEffectiveUnlimited,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Tactile3DIconTile(
                        icon = if (session.isEffectiveUnlimited) {
                            Icons.Filled.AllInclusive
                        } else {
                            Icons.Filled.WorkspacePremium
                        },
                        contentDescription = null,
                        containerColor = if (session.isEffectiveUnlimited) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        tint = if (session.isEffectiveUnlimited) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tu estado actual: ${session.planTier.title}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (session.isEffectiveUnlimited) {
                                "Cuenta Propietario (${session.email}) con publicaciones ilimitadas y gestión total."
                            } else {
                                "Disponibles: ${session.remainingPosts} publicaciones (${session.postsUsedThisMonth} usadas de ${session.planTier.monthlyQuota} + ${session.bonusCredits} extras)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (session.isOwnerAdmin) {
            item {
                Tactile3DCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    cornerRadius = 20.dp,
                    depth = 5.dp,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Controles de prueba del Propietario",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Tactile3DIconTile(
                                    icon = Icons.Filled.Visibility,
                                    contentDescription = null,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    size = 38.dp
                                )
                                Column {
                                    Text(
                                        text = "Vista usuario público",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Simula límites de publicaciones y cambia de plan libremente",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = session.isPreviewingPublicMode,
                                onCheckedChange = { onTogglePublicPreview() },
                                modifier = Modifier.testTag("plans_public_preview_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Tactile3DIconTile(
                                    icon = Icons.Filled.Science,
                                    contentDescription = null,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    tint = MaterialTheme.colorScheme.primary,
                                    size = 38.dp
                                )
                                Column {
                                    Text(
                                        text = "Probar cobros con @CryptoBot",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Actívalo para generar facturas reales en Telegram al tocar los botones",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = ownerTestCryptoCheckout,
                                onCheckedChange = { onToggleOwnerTestCryptoCheckout() },
                                modifier = Modifier.testTag("owner_test_crypto_switch")
                            )
                        }
                    }
                }
            }
        }

        if (!session.isEffectiveUnlimited || ownerTestCryptoCheckout) {
            item {
                Tactile3DCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    cornerRadius = 18.dp,
                    depth = 5.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Tactile3DIconTile(
                                icon = Icons.Filled.CurrencyBitcoin,
                                contentDescription = null,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 38.dp
                            )
                            Text(
                                text = "Pagos con Crypto Pay (@CryptoBot)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Elige tu moneda preferida para generar la factura instantánea en Telegram:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CryptoAsset.entries.forEach { asset ->
                                val isSelected = selectedCryptoAsset == asset
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectCryptoAsset(asset) },
                                    label = {
                                        Text(
                                            text = asset.label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("crypto_asset_${asset.code}")
                                )
                            }
                        }

                        if (!isCryptoPayConfigured && (!session.isPreviewingPublicMode || ownerTestCryptoCheckout)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Servidor de pagos pendiente: agrega CRYPTO_PAY_BACKEND_URL en el panel Secrets de AI Studio.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        if (isProcessingPayment && pendingInvoice == null) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Planes mensuales para usuarios",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Todos los nuevos usuarios inician en el Plan Gratuito y pueden ampliar su capacidad con Crypto Pay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val publicTiers = listOf(PlanTier.FREE, PlanTier.PRO, PlanTier.AGENCY)
        items(publicTiers, key = { it.id }) { tier ->
            val isCurrent = !session.isEffectiveUnlimited && session.planTier == tier
            Tactile3DCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                cornerRadius = 20.dp,
                depth = 5.dp,
                highlighted = isCurrent,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tier.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = tier.priceLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = tier.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isCurrent) {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Plan activo")
                        }
                    } else {
                        val buttonColor = when {
                            tier == PlanTier.FREE -> MaterialTheme.colorScheme.secondary
                            tier == PlanTier.AGENCY -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val buttonLabel = when {
                            tier == PlanTier.FREE && session.isEffectiveUnlimited -> "Info Plan Gratuito"
                            tier == PlanTier.FREE -> "Cambiar a Gratuito"
                            ownerTestCryptoCheckout -> "Probar ${tier.usdAmount} USD con CryptoBot (${selectedCryptoAsset.code})"
                            session.isPreviewingPublicMode -> "Probar ${tier.title} (Vista previa)"
                            session.isEffectiveUnlimited -> "Incluido • Tocar para probar"
                            else -> "Pagar ${tier.usdAmount} USD con CryptoBot (${selectedCryptoAsset.code})"
                        }
                        Tactile3DButton(
                            onClick = { onActivatePlan(tier) },
                            enabled = !isProcessingPayment,
                            containerColor = buttonColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("activate_plan_${tier.id}")
                        ) {
                            Text(buttonLabel)
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Comprar más publicaciones",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Paquetes acumulables de créditos extra que no caducan al final del mes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(CreditPack.entries, key = { it.id }) { pack ->
            Tactile3DCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                cornerRadius = 18.dp,
                depth = 5.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Text(
                            text = pack.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pago único vía @CryptoBot • ${pack.priceLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Tactile3DButton(
                        onClick = { onPurchasePack(pack) },
                        enabled = !isProcessingPayment,
                        depth = 4.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("buy_pack_${pack.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(pack.priceLabel)
                    }
                }
            }
        }

        item {
            Tactile3DCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                cornerRadius = 16.dp,
                depth = 4.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Los pagos se procesan mediante facturas oficiales de @CryptoBot en Telegram (USDT, TON o USDC). Una vez confirmado el pago, tu plan o créditos se registran en Firestore y se activan al instante.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    pendingInvoice?.let { invoice ->
        PendingCryptoInvoiceDialog(
            invoice = invoice,
            isVerifying = isProcessingPayment,
            onOpenInvoiceUrl = { onOpenInvoiceUrl(invoice.payUrl) },
            onVerifyInvoice = onVerifyInvoice,
            onDismiss = onDismissInvoice
        )
    }
}

@Composable
private fun PendingCryptoInvoiceDialog(
    invoice: PendingCryptoInvoice,
    isVerifying: Boolean,
    onOpenInvoiceUrl: () -> Unit,
    onVerifyInvoice: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        icon = {
            Tactile3DIconTile(
                icon = Icons.Filled.CurrencyBitcoin,
                contentDescription = null,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Factura Crypto Pay #${invoice.invoiceId}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Tactile3DCard(
                    cornerRadius = 14.dp,
                    depth = 3.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = invoice.itemTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Monto: ${invoice.usdAmount} USD (sugerido en ${invoice.asset.code})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Text(
                    text = "1. Pulsa \"Abrir en @CryptoBot\" para completar el pago en Telegram.\n2. Regresa aquí y pulsa \"Ya pagué — Verificar\" para activar tu compra.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Tactile3DButton(
                    onClick = onOpenInvoiceUrl,
                    enabled = !isVerifying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_crypto_invoice_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Abrir en @CryptoBot")
                }

                OutlinedButton(
                    onClick = onVerifyInvoice,
                    enabled = !isVerifying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_crypto_invoice_button")
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verificando...")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ya pagué — Verificar")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isVerifying,
                modifier = Modifier.testTag("dismiss_crypto_invoice_button")
            ) {
                Text("Cerrar")
            }
        }
    )
}
