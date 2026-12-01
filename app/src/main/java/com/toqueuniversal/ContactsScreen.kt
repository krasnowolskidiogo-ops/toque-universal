package com.toqueuniversal

import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun ContactsScreen(
    hasRead: Boolean,
    hasWrite: Boolean,
    contacts: List<Contact>,
    loading: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPick: (Contact) -> Unit,
    onRemove: (Contact) -> Unit,
    onPreview: (Uri) -> Unit,
) {
    if (!hasRead || !hasWrite) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ScreenHeader(
                    title = "Toque por contato",
                    subtitle = "Um som diferente para cada pessoa.",
                )
            }
            item {
                PermissionCard(
                    title = if (!hasRead) "Acesso aos contatos" else "Permissão de edição",
                    text = "Para escolher e salvar o toque de uma pessoa, o Android precisa " +
                        "liberar a leitura e a edição de contatos. Os dados não saem do aparelho.",
                    buttonLabel = "Permitir acesso",
                    onClick = onRequestPermissions,
                )
            }
            item {
                TextButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Abrir configurações do app")
                }
            }
        }
        return
    }

    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Contact?>(null) }

    val filtered = remember(contacts, query) {
        if (query.isBlank()) {
            contacts
        } else {
            contacts.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.number.contains(query, ignoreCase = true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ScreenHeader(
                title = "Toque por contato",
                subtitle = "${contacts.size} contatos com telefone",
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                placeholder = { Text("Buscar contato") },
            )
        }

        if (loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyState(
                    icon = painterResource(R.drawable.ic_music),
                    title = "Nenhum contato encontrado",
                    text = if (contacts.isEmpty()) {
                        "Nenhum contato com número de telefone neste aparelho."
                    } else {
                        "Tente outro nome ou número."
                    },
                )
            }
        } else {
            items(filtered, key = { it.id }) { contact ->
                ContactRow(contact = contact, onClick = { selected = contact })
            }
        }

        item {
            NoteCard(
                "O toque é gravado no próprio contato. Alguns fabricantes (Xiaomi, Samsung, " +
                    "Motorola) têm ajustes próprios e podem ignorar essa opção.",
            )
        }
    }

    val contact = selected
    if (contact != null) {
        val current = contact.ringtone
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(contact.name) },
            text = {
                Column {
                    Text(
                        text = contact.number.ifBlank { "Sem número" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (current != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Toque personalizado ativo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = {
                                runCatching { Uri.parse(current) }.getOrNull()?.let(onPreview)
                            },
                        ) {
                            Text("Ouvir toque atual")
                        }
                        TextButton(
                            onClick = {
                                onRemove(contact)
                                selected = null
                            },
                        ) {
                            Text("Remover toque")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onPick(contact)
                        selected = null
                    },
                ) {
                    Text("Escolher toque")
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text("Fechar") }
            },
        )
    }
}

@Composable
private fun ContactRow(contact: Contact, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(avatarColor(contact.name)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initialOf(contact.name),
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = contact.number.ifBlank { "Sem número" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (contact.ringtone != null) {
                Icon(
                    painter = painterResource(R.drawable.ic_music),
                    contentDescription = "Toque personalizado",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
