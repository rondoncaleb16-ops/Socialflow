package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppBotLinkDoc
import com.example.data.model.LinkCategory
import com.example.data.model.UserSession
import com.example.ui.UiState
import com.example.ui.components.Tactile3DButton
import com.example.ui.components.Tactile3DCard
import com.example.ui.components.Tactile3DIconTile

@Composable
fun BotsLinksScreen(
    session: UserSession,
    linksState: UiState<List<AppBotLinkDoc>>,
    onOpenLink: (String) -> Unit,
    onAttachLinkToPost: (String) -> Unit,
    onSaveLink: (
        name: String,
        description: String,
        url: String,
        category: LinkCategory,
        featured: Boolean,
        existingId: String?
    ) -> Unit,
    onToggleActive: (AppBotLinkDoc) -> Unit,
    onToggleFeatured: (AppBotLinkDoc) -> Unit,
    onDeleteLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<LinkCategory?>(null) }
    var editingLink by remember { mutableStateOf<AppBotLinkDoc?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }

    val canManageLinks = session.isEffectiveUnlimited

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val bannerShape = RoundedCornerShape(24.dp)
            val lipColor = lerp(MaterialTheme.colorScheme.secondary, Color.Black, 0.55f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = 6.dp)
                        .clip(bannerShape)
                        .background(lipColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .shadow(elevation = 8.dp, shape = bannerShape, clip = false)
                        .clip(bannerShape)
                        .border(
                            width = 1.2.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)
                            ),
                            shape = bannerShape
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_bots_banner),
                        contentDescription = "Banner de apps y bots",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x99081832), Color(0xEB081832))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Apps, Bots y Herramientas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (canManageLinks) {
                                "Agrega enlaces directos a tus bots de Telegram/WhatsApp, apps o sitios web para que todos los usen o los compartan en publicaciones."
                            } else {
                                "Explora las apps y bots recomendados. Puedes abrirlos directamente o incluir su enlace en tu próxima publicación."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (canManageLinks) {
                            Tactile3DButton(
                                onClick = {
                                    editingLink = null
                                    showAddEditDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_bot_link_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Agregar enlace de App o Bot")
                            }
                        }
                    }
                }
            }
        }

        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Todos") },
                        modifier = Modifier.testTag("bot_filter_ALL")
                    )
                }
                items(LinkCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("bot_filter_${cat.id}")
                    )
                }
            }
        }

        when (linksState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = linksState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                val filteredLinks = linksState.data.filter { link ->
                    val matchesCategory = selectedCategory == null || link.category == selectedCategory?.id
                    val matchesVisibility = canManageLinks || link.active
                    matchesCategory && matchesVisibility
                }

                if (filteredLinks.isEmpty()) {
                    item {
                        Tactile3DCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp),
                            cornerRadius = 20.dp,
                            depth = 5.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentPadding = PaddingValues(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Tactile3DIconTile(
                                    icon = Icons.Filled.SmartToy,
                                    contentDescription = null,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    tint = MaterialTheme.colorScheme.primary,
                                    size = 52.dp
                                )
                                Text(
                                    text = "Sin enlaces registrados",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (canManageLinks) {
                                        "Toca 'Agregar enlace de App o Bot' para publicar tu primer bot o herramienta."
                                    } else {
                                        "El creador aún no ha publicado enlaces en esta categoría."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredLinks, key = { it.id }) { link ->
                        val cat = LinkCategory.fromId(link.category)
                        val catIcon = when (cat) {
                            LinkCategory.BOT -> Icons.Filled.SmartToy
                            LinkCategory.APP -> Icons.Filled.Apps
                            LinkCategory.WEB -> Icons.Filled.Language
                        }
                        Tactile3DCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .testTag("bot_link_card_${link.id}"),
                            cornerRadius = 20.dp,
                            depth = 5.dp,
                            highlighted = link.featured,
                            containerColor = if (link.active) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            },
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Tactile3DIconTile(
                                        icon = catIcon,
                                        contentDescription = cat.label,
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        size = 44.dp
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = link.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (link.featured) {
                                                Icon(
                                                    imageVector = Icons.Filled.Star,
                                                    contentDescription = "Destacado",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${cat.label} • ${link.url}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (link.description.isNotBlank()) {
                                    Text(
                                        text = link.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Tactile3DButton(
                                        onClick = { onOpenLink(link.url) },
                                        depth = 4.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("open_bot_link_${link.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Abrir", maxLines = 1, softWrap = false)
                                    }

                                    OutlinedButton(
                                        onClick = { onAttachLinkToPost(link.url) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("use_bot_in_post_${link.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddLink,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Usar en post", maxLines = 1, softWrap = false)
                                    }
                                }

                                if (canManageLinks) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { onToggleFeatured(link) },
                                            modifier = Modifier.testTag("feature_bot_${link.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (link.featured) Icons.Filled.Star else Icons.Filled.StarBorder,
                                                contentDescription = "Destacar enlace",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleActive(link) },
                                            modifier = Modifier.testTag("visibility_bot_${link.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (link.active) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                contentDescription = if (link.active) "Ocultar al público" else "Mostrar al público"
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingLink = link
                                                showAddEditDialog = true
                                            },
                                            modifier = Modifier.testTag("edit_bot_${link.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Editar enlace"
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteLink(link.id) },
                                            modifier = Modifier.testTag("delete_bot_${link.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Eliminar enlace",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        AddEditBotLinkDialog(
            initialLink = editingLink,
            onConfirm = { name, desc, url, category, featured ->
                onSaveLink(name, desc, url, category, featured, editingLink?.id)
                showAddEditDialog = false
            },
            onDismiss = { showAddEditDialog = false }
        )
    }
}

@Composable
private fun AddEditBotLinkDialog(
    initialLink: AppBotLinkDoc?,
    onConfirm: (name: String, desc: String, url: String, category: LinkCategory, featured: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialLink?.name ?: "") }
    var description by remember { mutableStateOf(initialLink?.description ?: "") }
    var url by remember { mutableStateOf(initialLink?.url ?: "") }
    var category by remember {
        mutableStateOf(LinkCategory.fromId(initialLink?.category))
    }
    var featured by remember { mutableStateOf(initialLink?.featured ?: false) }

    val isValid = name.trim().isNotEmpty() && url.trim().length >= 4

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialLink == null) "Nuevo enlace de App o Bot" else "Editar enlace",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinkCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("dialog_cat_${cat.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Nombre (ej. Bot de Ventas)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bot_dialog_name")
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(500) },
                    label = { Text("Enlace URL (https://..., t.me/...)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bot_dialog_url")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Descripción corta (opcional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bot_dialog_desc")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Destacar arriba",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = featured,
                        onCheckedChange = { featured = it },
                        modifier = Modifier.testTag("bot_dialog_featured")
                    )
                }
            }
        },
        confirmButton = {
            Tactile3DButton(
                onClick = { onConfirm(name, description, url, category, featured) },
                enabled = isValid,
                depth = 3.dp,
                modifier = Modifier.testTag("bot_dialog_save")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
