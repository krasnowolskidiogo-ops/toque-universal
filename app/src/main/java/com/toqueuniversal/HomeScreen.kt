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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(
    canWrite: Boolean,
    defaults: Map<SoundKind, DefaultInfo>,
    playing: Uri?,
    onPick: (SoundKind) -> Unit,
    onReset: (SoundKind) -> Unit,
    onPreview: (SoundKind, Uri) -> Unit,
    onGrant: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Seus sons",
                subtitle = "Use qualquer arquivo de áudio. Tudo fica no celular, sem internet.",
            )
        }

        if (!canWrite) {
            item {
                PermissionCard(
                    title = "Falta uma permissão",
                    text = "O Android exige autorização para alterar toque, alarme e notificação. " +
                        "O app não acessa nenhum dado seu com isso.",
                    buttonLabel = "Permitir agora",
                    onClick = onGrant,
                )
            }
        }

        items(SoundKind.entries) { kind ->
            SoundCard(
                kind = kind,
                info = defaults[kind],
                isPlaying = defaults[kind]?.uri != null && defaults[kind]?.uri == playing,
                onPick = onPick,
                onReset = onReset,
                onPreview = onPreview,
            )
        }

        item {
            NoteCard(
                "Dica: na aba Contatos você define um toque diferente para cada pessoa. " +
                    "Os arquivos importados ficam na pasta Ringtones/ToqueUniversal e " +
                    "continuam lá mesmo se o app for desinstalado.",
            )
        }
    }
}

@Composable
private fun SoundCard(
    kind: SoundKind,
    info: DefaultInfo?,
    isPlaying: Boolean,
    onPick: (SoundKind) -> Unit,
    onReset: (SoundKind) -> Unit,
    onPreview: (SoundKind, Uri) -> Unit,
) {
    val accent = when (kind) {
        SoundKind.RING -> MaterialTheme.colorScheme.primary
        SoundKind.ALARM -> MaterialTheme.colorScheme.tertiary
        SoundKind.NOTIFY -> MaterialTheme.colorScheme.secondary
    }
    val uri = info?.uri

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    when (kind) {
                        SoundKind.RING -> Icon(
                            Icons.Filled.Call,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                        SoundKind.ALARM -> Icon(
                            painterResource(R.drawable.ic_alarm),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                        SoundKind.NOTIFY -> Icon(
                            Icons.Filled.Notifications,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = kind.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = info?.title ?: "Carregando…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { if (uri != null) onPreview(kind, uri) },
                    enabled = uri != null,
                ) {
                    if (isPlaying) {
                        Icon(
                            painterResource(R.drawable.ic_stop),
                            contentDescription = "Parar",
                            tint = accent,
                        )
                    } else {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Ouvir",
                            tint = if (uri != null) accent else Color.Gray.copy(alpha = 0.5f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { onPick(kind) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Escolher áudio")
                }
                OutlinedButton(
                    onClick = { onReset(kind) },
                    enabled = uri != null,
                ) {
                    Text("Padrão")
                }
            }
        }
    }
}
