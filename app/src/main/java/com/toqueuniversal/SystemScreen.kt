package com.toqueuniversal

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private data class VolumeSpec(
    val stream: Int,
    val label: String,
    val hint: String,
)

@Composable
fun SystemScreen(
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val notificationManager = remember {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    val specs = remember {
        listOf(
            VolumeSpec(AudioManager.STREAM_MUSIC, "Mídia", "Música, vídeos e jogos"),
            VolumeSpec(AudioManager.STREAM_RING, "Toque", "Chamadas recebidas"),
            VolumeSpec(AudioManager.STREAM_ALARM, "Alarme", "Despertadores"),
            VolumeSpec(AudioManager.STREAM_NOTIFICATION, "Notificação", "Alertas e mensagens"),
        )
    }
    val filters = remember {
        listOf(
            NotificationManager.INTERRUPTION_FILTER_ALL to "Tudo",
            NotificationManager.INTERRUPTION_FILTER_PRIORITY to "Prioridade",
            NotificationManager.INTERRUPTION_FILTER_ALARMS to "Alarmes",
            NotificationManager.INTERRUPTION_FILTER_NONE to "Silencioso",
        )
    }

    var tick by remember { mutableIntStateOf(0) }
    var volumes by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var maxVolumes by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var dndAccess by remember {
        mutableStateOf(notificationManager.isNotificationPolicyAccessGranted)
    }
    var filter by remember { mutableIntStateOf(notificationManager.currentInterruptionFilter) }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { tick++ }
    val dndAccessLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { tick++ }

    LaunchedEffect(tick) {
        volumes = specs.associate { it.stream to audioManager.getStreamVolume(it.stream) }
        maxVolumes = specs.associate { it.stream to audioManager.getStreamMaxVolume(it.stream) }
        dndAccess = notificationManager.isNotificationPolicyAccessGranted
        filter = notificationManager.currentInterruptionFilter
    }

    val openSettings: (String) -> Unit = { action ->
        runCatching { settingsLauncher.launch(Intent(action)) }
            .onFailure { onMessage("Este atalho não está disponível neste Android.") }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Sistema",
                subtitle = "Volume, Não Perturbe e atalhos do Android.",
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_volume),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Volumes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    specs.forEach { spec ->
                        val max = (maxVolumes[spec.stream] ?: 1).coerceAtLeast(1)
                        val value = volumes[spec.stream] ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = spec.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = spec.hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${value * 100 / max}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Slider(
                            value = value.toFloat(),
                            onValueChange = { raw ->
                                val newValue = raw.roundToInt().coerceIn(0, max)
                                volumes = volumes + (spec.stream to newValue)
                                runCatching {
                                    audioManager.setStreamVolume(spec.stream, newValue, 0)
                                }.onFailure {
                                    onMessage("O Android bloqueou o ajuste de volume.")
                                }
                            },
                            valueRange = 0f..max.toFloat(),
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_dnd),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Não Perturbe",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = filterLabel(filter),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    if (!dndAccess) {
                        Text(
                            text = "Permita o acesso para trocar o modo sem sair do app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = {
                                runCatching {
                                    dndAccessLauncher.launch(
                                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                                    )
                                }.onFailure {
                                    onMessage("Abra Configurações > Notificações > Não Perturbe.")
                                }
                            },
                        ) {
                            Text("Permitir controle")
                        }
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            filters.forEach { (mode, label) ->
                                FilterChip(
                                    selected = filter == mode,
                                    onClick = {
                                        runCatching {
                                            notificationManager.setInterruptionFilter(mode)
                                        }.onSuccess {
                                            filter = mode
                                            onMessage("Não Perturbe: $label")
                                        }.onFailure {
                                            onMessage("Não foi possível mudar o Não Perturbe.")
                                        }
                                    },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    ShortcutRow(
                        icon = {
                            Icon(
                                painterResource(R.drawable.ic_volume),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        title = "Som e vibração",
                        subtitle = "Toque, alarme, notificação e vibração",
                        onClick = { openSettings(Settings.ACTION_SOUND_SETTINGS) },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                    ShortcutRow(
                        icon = {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        title = "Notificações do app",
                        subtitle = "Permissão e canais de notificação",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { settingsLauncher.launch(intent) }.onFailure {
                                onMessage("Não foi possível abrir as notificações do app.")
                            }
                        },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                    ShortcutRow(
                        icon = {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        title = "Tela e exibição",
                        subtitle = "Brilho, tema e tela",
                        onClick = { openSettings(Settings.ACTION_DISPLAY_SETTINGS) },
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Aparência do app",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Sistema", 1 to "Claro", 2 to "Escuro").forEach { (mode, label) ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeChange(mode) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        item {
            Box(Modifier.padding(vertical = 8.dp)) {
                Column {
                    Text(
                        text = "Toque Universal 1.1.0",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "As funções locais funcionam offline. A aba Músicas usa internet " +
                            "só para buscar prévias. Sem anúncios e sem contas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Em alguns aparelhos o sistema pode pedir uma confirmação extra " +
                            "ao trocar o toque. Isso é normal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun filterLabel(filter: Int): String = when (filter) {
    NotificationManager.INTERRUPTION_FILTER_ALL -> "Tudo liberado"
    NotificationManager.INTERRUPTION_FILTER_PRIORITY -> "Somente prioridade"
    NotificationManager.INTERRUPTION_FILTER_ALARMS -> "Somente alarmes"
    NotificationManager.INTERRUPTION_FILTER_NONE -> "Silencioso"
    else -> "Modo desconhecido"
}
