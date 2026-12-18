package com.toqueuniversal

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.RingtoneManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.util.Locale

/** Categorias de som do sistema que o app controla. */
enum class SoundKind(val title: String, val ringtoneType: Int, val usage: Int) {
    RING("Toque", RingtoneManager.TYPE_RINGTONE, AudioAttributes.USAGE_NOTIFICATION_RINGTONE),
    ALARM("Alarme", RingtoneManager.TYPE_ALARM, AudioAttributes.USAGE_ALARM),
    NOTIFY("Notificação", RingtoneManager.TYPE_NOTIFICATION, AudioAttributes.USAGE_NOTIFICATION),
}

data class Sound(
    val uri: Uri,
    val name: String,
    val durationMs: Long,
    val addedAt: Long,
)

data class DefaultInfo(
    val title: String,
    val uri: Uri?,
)

data class Contact(
    val id: Long,
    val name: String,
    val number: String,
    val ringtone: String?,
)

/**
 * Toda a parte que fala com o Android: copia o áudio escolhido para a pasta
 * pública Ringtones/ToqueUniversal e usa o URI do MediaStore no sistema.
 */
object SoundStore {

    private const val FOLDER = "Ringtones/ToqueUniversal"
    private const val MAX_BYTES = 60L * 1024L * 1024L

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    /** Copia o arquivo para o MediaStore e devolve o som já registrado. */
    fun importAudio(context: Context, source: Uri): Sound {
        val resolver = context.contentResolver
        val displayName = queryString(context, source, OpenableColumns.DISPLAY_NAME)
            ?: "audio_${System.currentTimeMillis()}"
        val size = queryLong(context, source, OpenableColumns.SIZE)
        require(size <= MAX_BYTES) { "Arquivo muito grande. O limite é 60 MB." }
        require(isPlayable(context, source)) {
            "O Android não conseguiu decodificar este arquivo como áudio."
        }

        val mime = resolver.getType(source)?.takeIf { it.startsWith("audio/") }
            ?: guessMime(displayName)
        val safeName = sanitize(displayName)

        return writeSound(context, safeName, mime, size) { output ->
            resolver.openInputStream(source)?.use { input -> input.copyTo(output) }
                ?: error("Não foi possível abrir o arquivo escolhido.")
        }
    }

    /** Grava uma prévia baixada da internet direto na pasta de toques. */
    fun importBytes(context: Context, bytes: ByteArray, displayName: String, mime: String): Sound {
        require(bytes.isNotEmpty()) { "O arquivo baixado está vazio." }
        require(bytes.size <= MAX_BYTES) { "Arquivo muito grande. O limite é 60 MB." }
        return writeSound(context, sanitize(displayName), mime, bytes.size.toLong()) { output ->
            output.write(bytes)
        }
    }

    private fun writeSound(
        context: Context,
        safeName: String,
        mime: String,
        size: Long,
        write: (java.io.OutputStream) -> Unit,
    ): Sound {
        // Já importado com o mesmo nome e tamanho? Reaproveita em vez de duplicar.
        findExisting(context, safeName, size)?.let { return it }

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
            put(MediaStore.Audio.Media.TITLE, safeName.substringBeforeLast('.').ifBlank { safeName })
            put(MediaStore.Audio.Media.MIME_TYPE, mime)
            put(MediaStore.Audio.Media.RELATIVE_PATH, FOLDER)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
            put(MediaStore.Audio.Media.IS_ALARM, 1)
            put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
        }

        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Não foi possível criar o arquivo de áudio no celular.")

        try {
            resolver.openOutputStream(uri)?.use(write)
                ?: error("Não foi possível gravar o áudio no celular.")

            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) },
                null,
                null,
            )
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }

        return Sound(
            uri = uri,
            name = safeName,
            durationMs = durationOf(context, uri),
            addedAt = System.currentTimeMillis(),
        )
    }

    fun setDefault(context: Context, kind: SoundKind, uri: Uri?) {
        if (!Settings.System.canWrite(context)) {
            throw SecurityException("Permissão para alterar os sons do sistema não concedida.")
        }
        RingtoneManager.setActualDefaultRingtoneUri(context, kind.ringtoneType, uri)
    }

    fun defaultInfo(context: Context, kind: SoundKind): DefaultInfo {
        val uri = runCatching {
            RingtoneManager.getActualDefaultRingtoneUri(context, kind.ringtoneType)
        }.getOrNull() ?: return DefaultInfo("Padrão do sistema", null)

        val title = runCatching {
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: queryString(context, uri, OpenableColumns.DISPLAY_NAME)
            ?: "Som personalizado"

        return DefaultInfo(title, uri)
    }

    fun listSounds(context: Context): List<Sound> {
        val sounds = mutableListOf<Sound>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?",
            arrayOf("$FOLDER/%"),
            "${MediaStore.Audio.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                sounds += Sound(
                    uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        cursor.getLong(idColumn),
                    ),
                    name = cursor.getString(nameColumn) ?: "Áudio",
                    durationMs = cursor.getLong(durationColumn),
                    addedAt = cursor.getLong(dateColumn),
                )
            }
        }
        return sounds
    }

    fun durationOf(context: Context, uri: Uri): Long {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Audio.Media.DURATION),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getLong(0)
        }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Remove o arquivo e limpa qualquer uso dele no sistema. */
    fun deleteSound(context: Context, uri: Uri) {
        SoundKind.entries.forEach { kind ->
            val current = runCatching {
                RingtoneManager.getActualDefaultRingtoneUri(context, kind.ringtoneType)
            }.getOrNull()
            if (current == uri) {
                runCatching { setDefault(context, kind, null) }
            }
        }

        if (hasReadContacts(context) && hasWriteContacts(context)) {
            runCatching {
                context.contentResolver.update(
                    ContactsContract.Contacts.CONTENT_URI,
                    ContentValues().apply {
                        putNull(ContactsContract.Contacts.CUSTOM_RINGTONE)
                    },
                    "${ContactsContract.Contacts.CUSTOM_RINGTONE} = ?",
                    arrayOf(uri.toString()),
                )
            }
        }

        if (context.contentResolver.delete(uri, null, null) == 0) {
            error("Não foi possível excluir este arquivo.")
        }
    }

    // ---------------------------------------------------------------- contatos

    fun hasReadContacts(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasWriteContacts(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun loadContacts(context: Context): List<Contact> {
        val contacts = LinkedHashMap<Long, Contact>()

        val phoneProjection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            phoneProjection,
            null,
            null,
            null,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            )
            val nameColumn = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            )
            val numberColumn = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                if (contacts.containsKey(id)) continue
                val number = cursor.getString(numberColumn).orEmpty()
                val name = cursor.getString(nameColumn)?.takeIf { it.isNotBlank() }
                    ?: number.ifBlank { "Sem nome" }
                contacts[id] = Contact(id, name, number, null)
            }
        }

        val customRingtones = HashMap<Long, String>()
        context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.CUSTOM_RINGTONE,
            ),
            "${ContactsContract.Contacts.CUSTOM_RINGTONE} IS NOT NULL",
            null,
            null,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
            val ringtoneColumn = cursor.getColumnIndexOrThrow(
                ContactsContract.Contacts.CUSTOM_RINGTONE,
            )
            while (cursor.moveToNext()) {
                val ringtone = cursor.getString(ringtoneColumn)
                if (!ringtone.isNullOrBlank()) {
                    customRingtones[cursor.getLong(idColumn)] = ringtone
                }
            }
        }

        return contacts.values
            .map { it.copy(ringtone = customRingtones[it.id]) }
            .sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    fun setContactRingtone(context: Context, contactId: Long, uri: Uri?): Boolean {
        if (!hasWriteContacts(context)) {
            throw SecurityException("Permissão para editar contatos não concedida.")
        }
        val updated = context.contentResolver.update(
            ContactsContract.Contacts.CONTENT_URI,
            ContentValues().apply {
                put(ContactsContract.Contacts.CUSTOM_RINGTONE, uri?.toString())
            },
            "${ContactsContract.Contacts._ID} = ?",
            arrayOf(contactId.toString()),
        )
        return updated > 0
    }

    // ------------------------------------------------------------------ apoio

    private fun findExisting(context: Context, name: String, size: Long): Sound? {
        if (size <= 0L) return null
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.DISPLAY_NAME} = ? AND " +
                "${MediaStore.Audio.Media.SIZE} = ? AND " +
                "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?",
            arrayOf(name, size.toString(), "$FOLDER/%"),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return Sound(
                    uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        cursor.getLong(0),
                    ),
                    name = cursor.getString(1) ?: name,
                    durationMs = cursor.getLong(2),
                    addedAt = cursor.getLong(3),
                )
            }
        }
        return null
    }

    private fun isPlayable(context: Context, uri: Uri): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val hasAudio = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,
            )
            val duration = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION,
            )?.toLongOrNull() ?: 0L
            hasAudio == "yes" || duration > 0L
        } catch (_: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryString(context: Context, uri: Uri, column: String): String? =
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }

    private fun queryLong(context: Context, uri: Uri, column: String): Long =
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
        } ?: 0L

    private fun sanitize(name: String): String {
        val base = name
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .ifBlank { "audio" }
        if (base.length <= 100) return base
        val extension = base.substringAfterLast('.', "").take(8)
        val stem = base.substringBeforeLast('.', base).take(88)
        return if (extension.isNotEmpty()) "$stem.$extension" else stem
    }

    private fun guessMime(name: String): String = when (
        name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    ) {
        "mp3" -> "audio/mpeg"
        "m4a", "m4b", "m4r", "aac", "mp4" -> "audio/mp4"
        "flac" -> "audio/flac"
        "ogg", "oga", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "mid", "midi" -> "audio/midi"
        "amr" -> "audio/amr"
        "wma" -> "audio/x-ms-wma"
        "aif", "aiff" -> "audio/x-aiff"
        else -> "audio/mpeg"
    }
}
