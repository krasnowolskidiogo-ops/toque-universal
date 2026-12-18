package com.toqueuniversal

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/**
 * Aba online: busca prévias de 30s no Deezer e no catálogo Apple e resolve
 * links do Spotify. Nenhum áudio completo é baixado de serviços de streaming.
 */
@Composable
fun MusicScreen(
    playing: Uri?,
    onPreview: (String) -> Unit,
    onUse: (OnlineTrack, SoundKind?) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var sourceName by rememberSaveable { mutableStateOf(MusicSource.DEEZER.name) }
    val source = MusicSource.valueOf(sourceName)
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<OnlineTrack>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var spotifyInput by rememberSaveable { mutableStateOf("") }
    var spotifyLoading by remember { mutableStateOf(false) }
    var spotifyTrack by remember { mutableStateOf<OnlineTrack?>(null) }
    var spotifyError by remember { mutableStateOf<String?>(null) }

    fun runSearch() {
        val term = query.trim()
        if (term.isEmpty()) {
            onMessage("Digite o nome da música ou do artista.")
            return
        }
        keyboard?.hide()
        scope.launch {
            loading = true
            searchError = null
            val result = runCatching { MusicApi.search(source, term) }
            loading = false
            searched = true
            result.onSuccess { results = it }.onFailure {
                results = emptyList()
                searchError = it.message ?: "Não foi possível buscar agora."
            }
        }
    }

    fun resolveSpotify() {
        val input = spotifyInput.trim()
        if (input.isEmpty()) {
            onMessage("Cole o link da música do Spotify.")
            return
        }
        keyboard?.hide()
        scope.launch {
            spotifyLoading = true
            spotifyError = null
            spotifyTrack = null
            val result = runCatching { MusicApi.resolveSpotify(input) }
            spotifyLoading = false
            result.onSuccess { spotifyTrack = it }.onFailure {
                spotifyError = it.message ?: "Não foi possível resolver este link."
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Músicas",
                subtitle = "Prévias de 30s para usar como toque",
            )
        }

        item {
            SpotifyCard(
                input = spotifyInput,
                onInputChange = { spotifyInput = it },
                loading = spotifyLoading,
                track = spotifyTrack,
                error = spotifyError,
                playing = playing,
                onResolve = { resolveSpotify() },
                onPreview = onPreview,
                onUse = onUse,
                onOpen = { track -> openTrack(context, track, onMessage) },
            )
        }

        item {
            Text(
                text = "Ou busque no catálogo",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MusicSource.entries.forEach { option ->
                    FilterChip(
                        selected = source == option,
                        onClick = {
                            if (source != option) {
                                sourceName = option.name
                                results = emptyList()
                                searched = false
                                searchError = null
                            }
                        },
                        label = { Text(option.label) },
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Música ou artista") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                trailingIcon = {
                    IconButton(onClick = { runSearch() }) {
                        Icon(Icons.Filled.Search, contentDescription = "Buscar")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
            )
        }

        if (loading) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        searchError?.let { error ->
            item {
                NoteCard(error)
            }
        }

        if (searched && !loading && results.isEmpty() && searchError == null) {
            item {
                EmptyState(
                    icon = painterResource(R.drawable.ic_music),
                    title = "Nada encontrado",
                    text = "Tente outro nome ou troque o catálogo.",
                )
            }
        }

        items(results, key = { "${it.source}-${it.id}-${it.previewUrl}" }) { track ->
            TrackCard(
                track = track,
                playing = playing,
                onPreview = onPreview,
                onUse = onUse,
                onOpen = { openTrack(context, it, onMessage) },
            )
        }

        item {
            NoteCard(
                "As prévias têm 30 segundos e vêm do Deezer e do catálogo da Apple. " +
                    "Spotify e YouTube Music não liberam a faixa completa para toque; " +
                    "\"Abrir no app\" leva à música original nesses serviços.",
            )
        }
    }
}

@Composable
private fun SpotifyCard(
    input: String,
    onInputChange: (String) -> Unit,
    loading: Boolean,
    track: OnlineTrack?,
    error: String?,
    playing: Uri?,
    onResolve: () -> Unit,
    onPreview: (String) -> Unit,
    onUse: (OnlineTrack, SoundKind?) -> Unit,
    onOpen: (OnlineTrack) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_music),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Vincular do Spotify",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Cole o link da música. O app identifica a faixa e busca uma prévia " +
                    "de 30s no Deezer ou na Apple para usar como toque.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("https://open.spotify.com/track/…") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onResolve,
                enabled = !loading && input.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Buscando prévia…")
                } else {
                    Text("Buscar prévia")
                }
            }

            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            track?.let {
                Spacer(Modifier.height(12.dp))
                TrackContent(
                    track = it,
                    playing = playing,
                    onPreview = onPreview,
                    onUse = onUse,
                    onOpen = onOpen,
                )
            }
        }
    }
}

@Composable
private fun TrackCard(
    track: OnlineTrack,
    playing: Uri?,
    onPreview: (String) -> Unit,
    onUse: (OnlineTrack, SoundKind?) -> Unit,
    onOpen: (OnlineTrack) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        TrackContent(
            track = track,
            playing = playing,
            onPreview = onPreview,
            onUse = onUse,
            onOpen = onOpen,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun TrackContent(
    track: OnlineTrack,
    playing: Uri?,
    onPreview: (String) -> Unit,
    onUse: (OnlineTrack, SoundKind?) -> Unit,
    onOpen: (OnlineTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewUri = remember(track.previewUrl) { Uri.parse(track.previewUrl) }

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(track.artworkUrl)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = listOf(track.album, track.source.label)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = { onPreview(track.previewUrl) }) {
                if (playing == previewUri) {
                    Icon(
                        painterResource(R.drawable.ic_stop),
                        contentDescription = "Parar",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Ouvir prévia",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Prévia de 30s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onOpen(track) }) {
                Text("Abrir no app")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoundKind.entries.forEach { kind ->
                AssistChip(
                    onClick = { onUse(track, kind) },
                    label = { Text(kind.title) },
                )
            }
        }
    }
}

@Composable
private fun Artwork(url: String?) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNullOrBlank()) {
            Icon(
                painterResource(R.drawable.ic_music),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun openTrack(context: Context, track: OnlineTrack, onMessage: (String) -> Unit) {
    val deepLink = when {
        track.openUrl.contains("open.spotify.com/track/") ->
            "spotify:track:${track.openUrl.substringAfterLast('/')}"
        track.openUrl.contains("deezer.com/track/") ->
            "deezer://track/${track.id}"
        else -> null
    }

    if (deepLink != null) {
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)))
        }.isSuccess
        if (opened) return
    }

    val openedWeb = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(track.openUrl)))
    }.isSuccess
    if (!openedWeb) {
        onMessage("Não foi possível abrir a música no app original.")
    }
}
