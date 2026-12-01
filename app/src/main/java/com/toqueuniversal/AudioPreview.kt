package com.toqueuniversal

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Player simples para ouvir o som atual ou um arquivo da biblioteca. */
class AudioPreview(context: Context) {

    private val appContext = context.applicationContext
    private var player: MediaPlayer? = null

    var playing by mutableStateOf<Uri?>(null)
        private set

    /** Retorna false quando o Android não consegue tocar o arquivo. */
    fun toggle(uri: Uri, usage: Int): Boolean {
        if (playing == uri) {
            stop()
            return true
        }
        stop()

        val mediaPlayer = MediaPlayer()
        return try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            mediaPlayer.setDataSource(appContext, uri)
            mediaPlayer.setOnCompletionListener { stop() }
            mediaPlayer.prepare()
            mediaPlayer.start()
            player = mediaPlayer
            playing = uri
            true
        } catch (_: Exception) {
            runCatching { mediaPlayer.release() }
            false
        }
    }

    fun stop() {
        val current = player
        player = null
        playing = null
        runCatching { current?.stop() }
        runCatching { current?.release() }
    }
}
