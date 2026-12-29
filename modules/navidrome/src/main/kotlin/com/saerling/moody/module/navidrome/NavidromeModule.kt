package com.saerling.moody.module.navidrome

import com.saerling.moody.module.AccountState
import com.saerling.moody.module.CatalogTrack
import com.saerling.moody.module.DiagnosticStep
import com.saerling.moody.module.FieldKind
import com.saerling.moody.module.HttpRequest
import com.saerling.moody.module.MatchedTrack
import com.saerling.moody.module.ModuleChoice
import com.saerling.moody.module.ModuleField
import com.saerling.moody.module.ModuleFields
import com.saerling.moody.module.ModuleHost
import com.saerling.moody.module.ModuleInfo
import com.saerling.moody.module.ResolveResult
import com.saerling.moody.module.SecretFields
import com.saerling.moody.module.SourceModule
import com.saerling.moody.module.SourceStream
import com.saerling.moody.module.StreamFormat
import com.saerling.moody.module.StreamOption
import com.saerling.moody.module.TrackMatcher
import com.saerling.moody.module.TrackQuery
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/** a song on the listener's server, as its list gives it */
data class ServerSong(
    val id: String,
    val title: String,
    val artists: List<String>,
    val album: String?,
    val albumArtist: String?,
    val durationSeconds: Int?,
    val year: Int?,
    val disc: Int?,
    val track: Int?,
    val cover: String?,
    val mimeType: String?,
    val suffix: String?,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val isrc: String?,
)

/** the listener's own music from a navidrome server (or any other that speaks the subsonic api), as the file it is or lighter */
class NavidromeModule : SourceModule, ModuleFields, SecretFields {

    override val info = ModuleInfo(
        id = Id,
        name = "Navidrome",
        version = "1.0",
        description = "Tu propia música, desde tu servidor. Pon la dirección, tu usuario y tu contraseña, y toca revisar el servidor",
    )

    /** what's needed to ask the server anything; the password itself never goes out, only a salted hash of it */
    private class Login(val base: String, val user: String, val auth: String)

    private class ServerError(val code: Int, message: String) : Exception(message)

    private lateinit var host: ModuleHost
    private val json = Json { ignoreUnknownKeys = true }
    private val matches = ConcurrentHashMap<String, ServerSong>()
    private val misses = ConcurrentHashMap<String, Long>()

    @Volatile private var login: Login? = null
    @Volatile private var trouble: String? = null
    @Volatile private var troubleAt = 0L
    // a refused password stays refused until it's changed; a server that didn't answer is tried again soon
    @Volatile private var refused = false

    override fun attach(host: ModuleHost) {
        this.host = host
    }

    override val fields = listOf(
        ModuleField(FieldServer, "Dirección del servidor", FieldKind.Text, hint = "https://mi-servidor.ts.net:8443"),
        ModuleField(FieldUser, "Usuario", FieldKind.Text, hint = "Tu usuario de Navidrome"),
        ModuleField(FieldPassword, "Contraseña", FieldKind.Text, hint = "Tu contraseña de Navidrome"),
    )

    override val secretFields = setOf(FieldPassword)

    override fun onFields(values: Map<String, String>) {
        val base = baseOf(values[FieldServer].orEmpty())
        val user = values[FieldUser].orEmpty().trim()
        val password = values[FieldPassword].orEmpty()
        login = if (base == null || user.isEmpty() || password.isEmpty()) null else Login(base, user, authFor(user, password))
        matches.clear()
        misses.clear()
        clearTrouble()
    }

    override val choices = listOf(
        ModuleChoice(
            id = ChoiceQuality,
            label = "Calidad",
            options = listOf(
                StreamOption(OptionOriginal, "Original", "El archivo tal como está en tu servidor"),
                StreamOption(OptionHigh, "MP3 320", "Gasta menos datos con archivos FLAC; tu servidor la convierte"),
                StreamOption(OptionLight, "MP3 128", "Para redes lentas o con pocos datos"),
            ),
        ),
    )

    override fun accountState(): AccountState {
        val login = login ?: return AccountState.SignedOut
        val reason = trouble
        val holds = refused || System.currentTimeMillis() - troubleAt < UnreachableRetryMs
        return if (reason != null && holds) AccountState.Expired(reason) else AccountState.SignedIn(login.user)
    }

    override suspend fun verifyAccount(): AccountState {
        if (login == null) return AccountState.SignedOut
        runCatching { ask("ping") }
        return accountState()
    }

    override suspend fun resolve(track: TrackQuery, picks: Map<String, String>): ResolveResult = diagnose(track, picks) {}

    override suspend fun diagnose(track: TrackQuery, picks: Map<String, String>, report: (DiagnosticStep) -> Unit): ResolveResult {
        val key = "${track.title}|${track.artists.joinToString(",")}"
        val missedAt = misses[key]
        if (missedAt != null && System.currentTimeMillis() - missedAt < MissMemoryMs) {
            report(DiagnosticStep(StepFind, false, "No está en tu servidor"))
            return ResolveResult.NotFound("No está en tu servidor")
        }
        report(DiagnosticStep(StepFind, null, "Buscando en tu servidor…"))
        val song = matches[key] ?: run {
            val best = try {
                find(track)
            } catch (e: Exception) {
                val reason = reasonOf(e)
                report(DiagnosticStep(StepFind, false, reason))
                return ResolveResult.Unavailable(reason)
            }
            if (best == null) {
                misses[key] = System.currentTimeMillis()
                report(DiagnosticStep(StepFind, false, "“${track.title}” no está en tu servidor"))
                return ResolveResult.NotFound("No está en tu servidor")
            }
            best.also { matches[key] = it }
        }
        report(DiagnosticStep(StepFind, true, "${song.title} · ${song.artists.joinToString()}"))
        val stream = streamOf(song, picks, TrackMatcher.score(track, song.catalog))
            ?: return ResolveResult.Unavailable("Falta la cuenta del servidor")
        report(DiagnosticStep("Transmisión", true, stream.qualityLabel))
        return ResolveResult.Found(stream)
    }

    // the title with its artist first, then the title alone for files whose artist is written another way
    private fun find(track: TrackQuery): ServerSong? {
        val title = TrackMatcher.core(track.title)
        val queries = listOf("$title ${track.artists.firstOrNull().orEmpty()}".trim(), title).filter { it.isNotBlank() }.distinct()
        for (query in queries) {
            val songs = search(query, count = 20, offset = 0)
            val best = TrackMatcher.ranked(track, songs.map { it.catalog }).firstOrNull() ?: continue
            return songs.first { it.id == best.track.id }
        }
        return null
    }

    /** every song on the server, [page] at a time; throws when a page can't be had, so a half list is never taken for the whole */
    suspend fun library(page: suspend (List<ServerSong>) -> Unit) {
        var offset = 0
        while (true) {
            // navidrome answers an empty search with everything it has
            val songs = search("", PageSize, offset)
            if (songs.isEmpty()) return
            page(songs)
            offset += songs.size
            if (songs.size < PageSize) return
        }
    }

    /** the stream for a song already known by its id on the server */
    suspend fun open(id: String, picks: Map<String, String>): ResolveResult = try {
        val song = (ask("getSong", "id" to id)["song"] as? JsonObject)?.let(::songOf)
        val stream = song?.let { streamOf(it, picks, 1f) }
        if (stream == null) ResolveResult.NotFound("Ya no está en tu servidor") else ResolveResult.Found(stream)
    } catch (e: ServerError) {
        if (e.code == CodeNotFound) ResolveResult.NotFound("Ya no está en tu servidor") else ResolveResult.Unavailable(reasonOf(e))
    } catch (e: Exception) {
        ResolveResult.Unavailable(reasonOf(e))
    }

    /** a cover's picture, null when the server has none */
    fun cover(id: String): ByteArray? {
        val login = login ?: return null
        val response = runCatching { host.http(HttpRequest(urlFor(login, "getCoverArt", "id" to id, "size" to "600"))) }.getOrNull() ?: return null
        // a missing cover is answered as json with a 200
        val image = response.header("content-type")?.startsWith("image/") == true
        return response.body.takeIf { response.ok && image && it.isNotEmpty() }
    }

    private fun search(query: String, count: Int, offset: Int): List<ServerSong> {
        val answer = ask(
            "search3", "query" to query, "artistCount" to "0", "albumCount" to "0",
            "songCount" to "$count", "songOffset" to "$offset",
        )
        val songs = (answer["searchResult3"] as? JsonObject)?.get("song") as? JsonArray ?: return emptyList()
        return songs.mapNotNull { (it as? JsonObject)?.let(::songOf) }
    }

    private fun streamOf(song: ServerSong, picks: Map<String, String>, confidence: Float): SourceStream? {
        val login = login ?: return null
        val kbps = when (picks[ChoiceQuality]) {
            OptionHigh -> 320
            OptionLight -> 128
            else -> null
        }
        // a file already lighter than what was asked for goes out as it is
        val original = kbps == null || (song.bitrateKbps != null && song.bitrateKbps <= kbps && codecOf(song.suffix) != "FLAC")
        val codec = if (original) codecOf(song.suffix) else "MP3"
        val rate = if (original) song.bitrateKbps else kbps
        val url = if (original) urlFor(login, "stream", "id" to song.id, "format" to "raw")
        else urlFor(login, "stream", "id" to song.id, "format" to "mp3", "maxBitRate" to "$kbps")
        return SourceStream(
            url = url,
            format = StreamFormat.Progressive,
            sourceLabel = info.name,
            qualityLabel = listOfNotNull(codec ?: "Original", rate?.takeIf { it > 0 }?.toString()).joinToString(" "),
            codec = codec,
            sampleRateHz = song.sampleRateHz.takeIf { original },
            matched = MatchedTrack(
                id = song.id,
                title = song.title,
                artist = song.artists.joinToString(),
                album = song.album,
                durationMs = song.durationSeconds?.times(1000L),
                confidence = confidence,
            ),
        )
    }

    /** one question to the server; throws when it doesn't answer or says no */
    private fun ask(method: String, vararg params: Pair<String, String>): JsonObject {
        val login = login ?: throw ServerError(0, "Falta la cuenta del servidor")
        val response = try {
            host.http(HttpRequest(urlFor(login, method, *params), headers = mapOf("Accept" to "application/json")))
        } catch (e: Exception) {
            noteTrouble(login, "Tu servidor no respondió", isRefusal = false)
            throw ServerError(0, "Tu servidor no respondió")
        }
        val answer = runCatching { (json.parseToJsonElement(response.text) as? JsonObject)?.get("subsonic-response") as? JsonObject }.getOrNull()
        if (answer == null) {
            val reason = if (response.ok) "Esa dirección no es de un servidor Navidrome" else "Tu servidor respondió ${response.code}"
            noteTrouble(login, reason, isRefusal = false)
            throw ServerError(0, reason)
        }
        if (answer.string("status") != "ok") {
            val error = answer["error"] as? JsonObject
            val code = error?.string("code")?.toIntOrNull() ?: 0
            val reason = if (code == CodeWrongLogin) "Usuario o contraseña incorrectos" else error?.string("message") ?: "Tu servidor dijo que no"
            if (code in LoginCodes) noteTrouble(login, reason, isRefusal = true)
            throw ServerError(code, reason)
        }
        // an answer to an old address says nothing about the one typed since
        if (login === this.login) clearTrouble()
        return answer
    }

    private fun noteTrouble(about: Login, reason: String, isRefusal: Boolean) {
        if (about !== login) return
        trouble = reason
        refused = isRefusal
        troubleAt = System.currentTimeMillis()
    }

    private fun clearTrouble() {
        trouble = null
        refused = false
    }

    // only our own words reach the screen: another exception's text could carry the address with the login in it
    private fun reasonOf(e: Exception): String = (e as? ServerError)?.message ?: "Tu servidor no respondió"

    private fun urlFor(login: Login, method: String, vararg params: Pair<String, String>): String =
        "${login.base}/rest/$method.view?${login.auth}" + params.joinToString("") { (name, value) -> "&$name=${enc(value)}" }

    private fun authFor(user: String, password: String): String {
        val salt = ByteArray(8).also { SecureRandom().nextBytes(it) }.hex()
        val token = MessageDigest.getInstance("MD5").digest((password + salt).toByteArray()).hex()
        return "u=${enc(user)}&t=$token&s=$salt&v=1.16.1&c=Moody&f=json"
    }

    /** the address as people type it, or copied from the browser with navidrome's own page after it; null when it isn't one */
    internal fun baseOf(typed: String): String? {
        val text = typed.trim().substringBefore('#').substringBefore('?').trimEnd('/').removeSuffix("/app").trimEnd('/')
        if (text.isEmpty()) return null
        val full = if ("://" in text) text else (if (isHome(text)) "http://" else "https://") + text
        val uri = runCatching { URI(full) }.getOrNull() ?: return null
        return full.takeIf { uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrEmpty() }
    }

    // an address on the home network rarely has a certificate; anything else goes over https unless http was typed
    private fun isHome(address: String): Boolean {
        val name = address.substringBefore('/').substringBefore(':')
        return HomeAddress.matches(name) || '.' !in name || name.endsWith(".local")
    }

    private fun songOf(song: JsonObject): ServerSong? {
        val names = (song["artists"] as? JsonArray)?.mapNotNull { (it as? JsonObject)?.string("name")?.takeIf(String::isNotBlank) }.orEmpty()
        return ServerSong(
            id = song.string("id") ?: return null,
            title = song.string("title")?.takeIf { it.isNotBlank() } ?: return null,
            artists = names.ifEmpty { listOfNotNull(song.string("artist")?.takeIf { it.isNotBlank() }) },
            album = song.string("album")?.takeIf { it.isNotBlank() },
            albumArtist = song.string("displayAlbumArtist")?.takeIf { it.isNotBlank() },
            durationSeconds = song.int("duration"),
            year = song.int("year"),
            disc = song.int("discNumber"),
            track = song.int("track"),
            cover = song.string("coverArt")?.takeIf { it.isNotBlank() },
            mimeType = song.string("contentType"),
            suffix = song.string("suffix"),
            bitrateKbps = song.int("bitRate"),
            sampleRateHz = song.int("samplingRate"),
            isrc = ((song["isrc"] as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.contentOrNull,
        )
    }

    private val ServerSong.catalog: CatalogTrack
        get() = CatalogTrack(id, title, artists.joinToString(), album, durationSeconds?.times(1000L), isrc)

    // an m4a can hold aac or alac and the server's list doesn't say which, so it's left unsaid
    private fun codecOf(suffix: String?): String? = when (suffix?.lowercase()) {
        "flac" -> "FLAC"
        "mp3" -> "MP3"
        "opus" -> "Opus"
        "ogg", "oga" -> "Vorbis"
        "aac" -> "AAC"
        "wav" -> "WAV"
        else -> null
    }

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(name: String): Int? = string(name)?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    private fun enc(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    companion object {
        const val Id = "navidrome"
        const val ChoiceQuality = "quality"
        const val OptionOriginal = "original"
        const val OptionHigh = "high"
        const val OptionLight = "light"
        const val FieldServer = "server"
        const val FieldUser = "user"
        const val FieldPassword = "password"
        private const val StepFind = "Buscar la canción"
        private const val PageSize = 500
        private const val CodeWrongLogin = 40
        private const val CodeNotFound = 70
        // wrong login, a login kind the server won't take, and a user with no permission
        private val LoginCodes = setOf(CodeWrongLogin, 41, 42, 43, 44)
        private const val MissMemoryMs = 10L * 60 * 1000
        private const val UnreachableRetryMs = 60L * 1000
        private val HomeAddress = Regex("""(10|127)(\.\d{1,3}){3}|192\.168(\.\d{1,3}){2}|172\.(1[6-9]|2\d|3[01])(\.\d{1,3}){2}|100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])(\.\d{1,3}){2}""")
    }
}
