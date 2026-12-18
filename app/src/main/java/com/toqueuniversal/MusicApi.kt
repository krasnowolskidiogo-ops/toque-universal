package com.toqueuniversal

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Catálogos online usados para buscar prévias de 30 segundos. */
enum class MusicSource(val label: String) {
    DEEZER("Deezer"),
    APPLE("Apple Music"),
}

data class OnlineTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val previewUrl: String,
    val artworkUrl: String?,
    val source: MusicSource,
    val openUrl: String,
)

/**
 * Busca prévias de 30s em catálogos públicos e resolve links do Spotify.
 *
 * O Spotify não libera a faixa completa nem preview para apps novos, então o
 * vínculo com o Spotify serve para identificar a música e procurar a mesma
 * faixa (prévia) no Deezer ou no catálogo da Apple.
 */
object MusicApi {

    private const val USER_AGENT = "ToqueUniversal/1.1 (Android)"
    private const val BROWSER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    private const val MAX_PREVIEW_BYTES = 20 * 1024 * 1024

    suspend fun search(source: MusicSource, query: String): List<OnlineTrack> =
        withContext(Dispatchers.IO) {
            val term = query.trim()
            if (term.isEmpty()) return@withContext emptyList()
            when (source) {
                MusicSource.DEEZER -> searchDeezer(term)
                MusicSource.APPLE -> searchApple(term)
            }
        }

    /** Aceita link web, link curto com /track/ ou URI spotify:track:ID. */
    fun spotifyTrackId(input: String): String? {
        val text = input.trim()
        val patterns = listOf(
            Regex("""spotify:track:([A-Za-z0-9]{22})"""),
            Regex("""open\.spotify\.com/(?:intl-[a-z-]+/)?track/([A-Za-z0-9]{22})"""),
        )
        return patterns.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1) }
    }

    /**
     * Lê os metadados públicos do link do Spotify e procura uma prévia da
     * mesma música no Deezer (com fallback para a Apple).
     */
    suspend fun resolveSpotify(input: String): OnlineTrack = withContext(Dispatchers.IO) {
        val id = spotifyTrackId(input) ?: error("Cole um link de música do Spotify.")
        val pageUrl = "https://open.spotify.com/track/$id"

        var title = ""
        var artist = ""
        var artwork: String? = null

        runCatching {
            val html = getText(pageUrl, BROWSER_AGENT)
            title = metaContent(html, "og:title").orEmpty()
            val description = metaContent(html, "og:description").orEmpty()
            artist = description
                .substringBefore(" • ")
                .substringBefore(" · ")
                .trim()
            artwork = metaContent(html, "og:image")
        }

        if (title.isBlank()) {
            runCatching {
                val oembed = JSONObject(
                    getText("https://open.spotify.com/oembed?url=" + encode(pageUrl)),
                )
                title = oembed.optString("title")
                artwork = oembed.optString("thumbnail_url").takeIf { it.isNotBlank() }
            }
        }

        if (title.isBlank()) {
            error("Não foi possível ler este link do Spotify.")
        }

        val term = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        val deezer = searchDeezer(term)
        val match = bestMatch(deezer, title, artist)
            ?: bestMatch(searchApple(term), title, artist)
            ?: error("Não encontrei uma prévia para essa música. Abra no Spotify.")

        match.copy(
            title = title,
            artist = artist.ifBlank { match.artist },
            artworkUrl = artwork ?: match.artworkUrl,
            openUrl = pageUrl,
        )
    }

    /** Baixa a prévia e grava na pasta pública de toques. */
    suspend fun downloadPreview(context: Context, track: OnlineTrack): Sound =
        withContext(Dispatchers.IO) {
            val bytes = getBytes(track.previewUrl)
            val extension = when {
                track.previewUrl.contains(".m4a", ignoreCase = true) -> "m4a"
                track.previewUrl.contains(".wav", ignoreCase = true) -> "wav"
                else -> "mp3"
            }
            val mime = if (extension == "m4a") "audio/mp4" else "audio/mpeg"
            val name = "${track.artist} - ${track.title}.$extension"
            SoundStore.importBytes(context, bytes, name, mime)
        }

    // ------------------------------------------------------------- catálogos

    private fun searchDeezer(query: String): List<OnlineTrack> {
        val root = JSONObject(
            getText("https://api.deezer.com/search?q=${encode(query)}&limit=25"),
        )
        val data = root.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                val preview = item.optString("preview")
                if (preview.isBlank()) continue
                val album = item.optJSONObject("album")
                add(
                    OnlineTrack(
                        id = item.optString("id"),
                        title = item.optString("title").ifBlank { "Música" },
                        artist = item.optJSONObject("artist")?.optString("name")
                            .orEmpty().ifBlank { "Artista desconhecido" },
                        album = album?.optString("title").orEmpty(),
                        previewUrl = preview,
                        artworkUrl = album?.optString("cover_medium")?.takeIf { it.isNotBlank() },
                        source = MusicSource.DEEZER,
                        openUrl = "https://www.deezer.com/track/${item.optString("id")}",
                    ),
                )
            }
        }
    }

    private fun searchApple(query: String): List<OnlineTrack> {
        val root = JSONObject(
            getText(
                "https://itunes.apple.com/search?term=${encode(query)}" +
                    "&media=music&entity=song&limit=25&country=BR",
            ),
        )
        val results = root.optJSONArray("results") ?: return emptyList()
        return buildList {
            for (index in 0 until results.length()) {
                val item = results.optJSONObject(index) ?: continue
                val preview = item.optString("previewUrl")
                if (preview.isBlank()) continue
                add(
                    OnlineTrack(
                        id = item.optString("trackId"),
                        title = item.optString("trackName").ifBlank { "Música" },
                        artist = item.optString("artistName").ifBlank { "Artista desconhecido" },
                        album = item.optString("collectionName"),
                        previewUrl = preview,
                        artworkUrl = item.optString("artworkUrl100")
                            .replace("100x100", "300x300")
                            .takeIf { it.isNotBlank() },
                        source = MusicSource.APPLE,
                        openUrl = item.optString("trackViewUrl"),
                    ),
                )
            }
        }
    }

    private fun bestMatch(
        tracks: List<OnlineTrack>,
        title: String,
        artist: String,
    ): OnlineTrack? {
        if (tracks.isEmpty()) return null
        return tracks.firstOrNull {
            it.title.equals(title, ignoreCase = true) ||
                (artist.isNotBlank() && it.artist.equals(artist, ignoreCase = true))
        } ?: tracks.first()
    }

    // ------------------------------------------------------------------ rede

    private fun getText(url: String, userAgent: String = USER_AGENT): String {
        val connection = open(url, userAgent)
        return try {
            val code = connection.responseCode
            if (code !in 200..299) error("O serviço respondeu com erro $code.")
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun getBytes(url: String): ByteArray {
        val connection = open(url, USER_AGENT)
        return try {
            val code = connection.responseCode
            if (code !in 200..299) error("O download respondeu com erro $code.")
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_PREVIEW_BYTES) {
                        error("A prévia é grande demais para importar.")
                    }
                    output.write(buffer, 0, read)
                }
            }
            output.toByteArray()
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, userAgent: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9")
        }

    // ----------------------------------------------------------------- apoio

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun metaContent(html: String, property: String): String? {
        val patterns = listOf(
            Regex(
                """<meta[^>]+property=["']${Regex.escape(property)}["'][^>]+content=["']([^"']*)["']""",
                RegexOption.IGNORE_CASE,
            ),
            Regex(
                """<meta[^>]+content=["']([^"']*)["'][^>]+property=["']${Regex.escape(property)}["']""",
                RegexOption.IGNORE_CASE,
            ),
        )
        val raw = patterns.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }
            ?: return null
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }
}
