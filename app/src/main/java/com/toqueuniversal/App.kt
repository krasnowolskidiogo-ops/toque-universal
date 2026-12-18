package com.toqueuniversal

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ToqueApp() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("toque_universal", Context.MODE_PRIVATE)
    }
    var themeMode by rememberSaveable { mutableIntStateOf(prefs.getInt("theme", 0)) }

    val darkTheme = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }

    ToqueTheme(darkTheme) {
        AppContent(
            themeMode = themeMode,
            onThemeChange = { mode ->
                themeMode = mode
                prefs.edit().putInt("theme", mode).apply()
            },
        )
    }
}

@Composable
private fun AppContent(
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previewer = remember { AudioPreview(context) }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var canWrite by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }

    var library by remember { mutableStateOf<List<Sound>>(emptyList()) }
    var defaults by remember { mutableStateOf<Map<SoundKind, DefaultInfo>>(emptyMap()) }
    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var contactsLoading by remember { mutableStateOf(false) }
    var hasRead by remember { mutableStateOf(SoundStore.hasReadContacts(context)) }
    var hasWrite by remember { mutableStateOf(SoundStore.hasWriteContacts(context)) }

    var pickType by rememberSaveable { mutableStateOf("") }
    var pickContactId by rememberSaveable { mutableLongStateOf(-1L) }
    var pickContactName by rememberSaveable { mutableStateOf("") }
    var pendingKind by rememberSaveable { mutableStateOf("") }
    var pendingUri by rememberSaveable { mutableStateOf("") }
    var pendingReset by rememberSaveable { mutableStateOf("") }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val current = message
        if (current != null) {
            snackbar.showSnackbar(current)
            message = null
        }
    }

    LaunchedEffect(refresh) {
        canWrite = Settings.System.canWrite(context)
        hasRead = SoundStore.hasReadContacts(context)
        hasWrite = SoundStore.hasWriteContacts(context)
        defaults = withContext(Dispatchers.IO) {
            SoundKind.entries.associateWith { SoundStore.defaultInfo(context, it) }
        }
        library = withContext(Dispatchers.IO) {
            runCatching { SoundStore.listSounds(context) }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(refresh, hasRead) {
        if (!hasRead) {
            contacts = emptyList()
            contactsLoading = false
            return@LaunchedEffect
        }
        contactsLoading = true
        contacts = withContext(Dispatchers.IO) {
            runCatching { SoundStore.loadContacts(context) }.getOrDefault(emptyList())
        }
        contactsLoading = false
    }

    val writeSettingsIntent = remember {
        Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )
    }

    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val granted = Settings.System.canWrite(context)
        canWrite = granted

        if (granted) {
            val kind = SoundKind.entries.firstOrNull { it.name == pendingKind }
            val reset = SoundKind.entries.firstOrNull { it.name == pendingReset }
            when {
                kind != null && pendingUri.isNotEmpty() -> {
                    runCatching {
                        SoundStore.setDefault(context, kind, Uri.parse(pendingUri))
                    }.onSuccess {
                        message = "${kind.title} atualizado."
                    }.onFailure {
                        message = "Não foi possível definir o som: ${it.message}"
                    }
                }
                reset != null -> {
                    runCatching { SoundStore.setDefault(context, reset, null) }
                        .onSuccess { message = "${reset.title} restaurado ao padrão." }
                        .onFailure { message = "Não foi possível restaurar o padrão." }
                }
                else -> message = "Permissão concedida."
            }
        } else {
            message = "Permissão não concedida. O áudio continua salvo na biblioteca."
        }

        pendingKind = ""
        pendingUri = ""
        pendingReset = ""
        refresh++
    }

    val applyTo: (SoundKind, Uri) -> Unit = { kind, uri ->
        if (!Settings.System.canWrite(context)) {
            pendingKind = kind.name
            pendingUri = uri.toString()
            pendingReset = ""
            message = "Permita alterar os sons do sistema para continuar."
            runCatching { writeLauncher.launch(writeSettingsIntent) }.onFailure {
                message = "Não foi possível abrir a permissão de sons do sistema."
            }
        } else {
            runCatching { SoundStore.setDefault(context, kind, uri) }
                .onSuccess {
                    refresh++
                    message = "${kind.title} atualizado."
                }
                .onFailure {
                    message = "Não foi possível definir o som: ${it.message}"
                }
        }
    }

    val resetSound: (SoundKind) -> Unit = { kind ->
        if (!Settings.System.canWrite(context)) {
            pendingKind = ""
            pendingUri = ""
            pendingReset = kind.name
            message = "Permita alterar os sons do sistema para continuar."
            runCatching { writeLauncher.launch(writeSettingsIntent) }.onFailure {
                message = "Não foi possível abrir a permissão de sons do sistema."
            }
        } else {
            runCatching { SoundStore.setDefault(context, kind, null) }
                .onSuccess {
                    refresh++
                    message = "${kind.title} restaurado ao padrão."
                }
                .onFailure { message = "Não foi possível restaurar o padrão." }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val target = pickType
        val contactId = pickContactId
        val contactName = pickContactName
        pickType = ""

        if (uri != null) {
            scope.launch {
                busy = "Copiando áudio…"
                val result = withContext(Dispatchers.IO) {
                    runCatching { SoundStore.importAudio(context, uri) }
                }
                busy = null

                result.onSuccess { sound ->
                    refresh++
                    when (target) {
                        "CONTACT" -> {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    SoundStore.setContactRingtone(context, contactId, sound.uri)
                                }.getOrDefault(false)
                            }
                            message = if (ok) {
                                "Toque de $contactName atualizado."
                            } else {
                                "Não foi possível alterar este contato."
                            }
                            refresh++
                        }
                        "IMPORT" -> {
                            message = "Som \"${sound.name}\" adicionado à biblioteca."
                        }
                        else -> {
                            val kind = SoundKind.entries.firstOrNull { it.name == target }
                            if (kind != null) {
                                applyTo(kind, sound.uri)
                            } else {
                                message = "Som importado."
                            }
                        }
                    }
                }.onFailure { error ->
                    message = error.message ?: "Não foi possível importar este áudio."
                }
            }
        }
    }

    val launchPicker: (String, Long, String) -> Unit = { type, id, name ->
        pickType = type
        pickContactId = id
        pickContactName = name
        runCatching { picker.launch(arrayOf("*/*")) }.onFailure {
            pickType = ""
            message = "Não foi possível abrir o seletor de arquivos."
        }
    }

    val pickSound: (SoundKind) -> Unit = { kind ->
        launchPicker(kind.name, -1L, "")
    }
    val importOnly: () -> Unit = {
        launchPicker("IMPORT", -1L, "")
    }
    val pickContactSound: (Contact) -> Unit = { contact ->
        launchPicker("CONTACT", contact.id, contact.name)
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        refresh++
        if (result.values.any { !it }) {
            message = "Sem as duas permissões não é possível editar o toque do contato."
        }
    }
    val requestContacts: () -> Unit = {
        runCatching {
            contactsPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS),
            )
        }.onFailure { message = "Não foi possível pedir a permissão de contatos." }
    }

    val appSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { refresh++ }
    val openAppSettings: () -> Unit = {
        runCatching {
            appSettingsLauncher.launch(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }.onFailure { message = "Não foi possível abrir as configurações do app." }
    }

    val grantWrite: () -> Unit = {
        val opened = runCatching { writeLauncher.launch(writeSettingsIntent) }.isSuccess
        if (!opened) {
            runCatching {
                writeLauncher.launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS))
            }.onFailure {
                message = "Abra Configurações > Apps > Toque Universal > " +
                    "Alterar configurações do sistema."
            }
        }
    }

    val previewSound: (SoundKind, Uri) -> Unit = { kind, uri ->
        if (!previewer.toggle(uri, kind.usage)) {
            message = "Não foi possível reproduzir este áudio."
        }
    }
    val previewMedia: (Uri) -> Unit = { uri ->
        if (!previewer.toggle(uri, AudioAttributes.USAGE_MEDIA)) {
            message = "Não foi possível reproduzir este áudio."
        }
    }
    val previewRingtone: (Uri) -> Unit = { uri ->
        if (!previewer.toggle(uri, AudioAttributes.USAGE_NOTIFICATION_RINGTONE)) {
            message = "Não foi possível reproduzir este áudio."
        }
    }

    val previewOnline: (String) -> Unit = { url ->
        if (!previewer.toggle(Uri.parse(url), AudioAttributes.USAGE_MEDIA)) {
            message = "Não foi possível reproduzir esta prévia."
        }
    }

    val useOnlineTrack: (OnlineTrack, SoundKind?) -> Unit = { track, kind ->
        scope.launch {
            busy = "Baixando prévia…"
            val result = withContext(Dispatchers.IO) {
                runCatching { MusicApi.downloadPreview(context, track) }
            }
            busy = null
            result.onSuccess { sound ->
                refresh++
                if (kind != null) {
                    applyTo(kind, sound.uri)
                } else {
                    message = "\"${sound.name}\" adicionado à biblioteca."
                }
            }.onFailure {
                message = it.message ?: "Não foi possível baixar esta prévia."
            }
        }
    }

    val deleteSound: (Sound) -> Unit = { sound ->
        scope.launch {
            busy = "Excluindo…"
            val result = withContext(Dispatchers.IO) {
                runCatching { SoundStore.deleteSound(context, sound.uri) }
            }
            busy = null
            result.onSuccess {
                refresh++
                message = "Som excluído."
            }.onFailure {
                message = "Não foi possível excluir: ${it.message}"
            }
        }
    }

    val removeContactRingtone: (Contact) -> Unit = { contact ->
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    SoundStore.setContactRingtone(context, contact.id, null)
                }.getOrDefault(false)
            }
            if (ok) {
                message = "Toque de ${contact.name} removido."
                refresh++
            } else {
                message = "Não foi possível alterar este contato."
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                val labels = listOf("Início", "Biblioteca", "Músicas", "Contatos", "Sistema")
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = {
                            if (tab != index) {
                                tab = index
                                refresh++
                            }
                            previewer.stop()
                        },
                        label = { Text(label) },
                        icon = {
                            when (index) {
                                0 -> Icon(Icons.Filled.Home, contentDescription = null)
                                1 -> Icon(
                                    painterResource(R.drawable.ic_music),
                                    contentDescription = null,
                                )
                                2 -> Icon(Icons.Filled.Search, contentDescription = null)
                                3 -> Icon(Icons.Filled.Person, contentDescription = null)
                                else -> Icon(
                                    painterResource(R.drawable.ic_tune),
                                    contentDescription = null,
                                )
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            when (tab) {
                0 -> HomeScreen(
                    canWrite = canWrite,
                    defaults = defaults,
                    playing = previewer.playing,
                    onPick = pickSound,
                    onReset = resetSound,
                    onPreview = previewSound,
                    onGrant = grantWrite,
                )
                1 -> LibraryScreen(
                    sounds = library,
                    playing = previewer.playing,
                    onImport = importOnly,
                    onPreview = previewMedia,
                    onApply = applyTo,
                    onDelete = deleteSound,
                )
                2 -> MusicScreen(
                    playing = previewer.playing,
                    onPreview = previewOnline,
                    onUse = useOnlineTrack,
                    onMessage = { message = it },
                )
                3 -> ContactsScreen(
                    hasRead = hasRead,
                    hasWrite = hasWrite,
                    contacts = contacts,
                    loading = contactsLoading,
                    onRequestPermissions = requestContacts,
                    onOpenAppSettings = openAppSettings,
                    onPick = pickContactSound,
                    onRemove = removeContactRingtone,
                    onPreview = previewRingtone,
                )
                else -> SystemScreen(
                    themeMode = themeMode,
                    onThemeChange = onThemeChange,
                    onMessage = { message = it },
                )
            }

            busy?.let { BusyDialog(it) }
        }
    }
}

@Composable
private fun BusyDialog(text: String) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(16.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
