// the songs on the listener's navidrome server, kept in the library beside everything else: brought in, brought up to date, and taken out when the server no longer has them

package com.saerling.moody.modules

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.saerling.moody.db.MusicDatabase
import com.saerling.moody.db.entities.ArtistEntity
import com.saerling.moody.db.entities.FormatEntity
import com.saerling.moody.db.entities.SongArtistMap
import com.saerling.moody.db.entities.SongEntity
import com.saerling.moody.importer.LocalArtwork
import com.saerling.moody.importer.linkLocalAlbum
import com.saerling.moody.module.AccountState
import com.saerling.moody.module.navidrome.NavidromeModule
import com.saerling.moody.module.navidrome.ServerSong
import com.saerling.moody.utils.OfflineMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServerLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
    private val registry: ModuleRegistry,
) {
    private val prefs = context.getSharedPreferences("server_library", Context.MODE_PRIVATE)
    private val running = Mutex()

    private val module: NavidromeModule? get() = registry.module(NavidromeModule.Id) as? NavidromeModule

    /** a quiet look for new songs when the library opens, at most once every [EveryMs] */
    suspend fun syncIfDue() {
        if (System.currentTimeMillis() - prefs.getLong(LastSyncKey, 0L) < EveryMs) return
        sync()
    }

    /** reads the server's whole list; gives back how many songs it has, null when it couldn't be read or the module is off */
    suspend fun sync(): Int? = withContext(Dispatchers.IO) {
        running.withLock {
            val module = module ?: return@withLock null
            if (!registry.isEnabled(NavidromeModule.Id) || module.accountState() !is AccountState.SignedIn || OfflineMode.isOn) return@withLock null
            try {
                val had = database.songsWithIdPrefix(IdPrefix).associateBy { it.id }
                val seen = HashSet<String>()
                val covers = HashMap<String, String?>()
                module.library { page ->
                    // pictures first, so no song is written while the database waits on the network
                    page.forEach { song -> song.cover?.let { covers.getOrPut(it) { coverOf(module, it) } } }
                    database.withTransaction {
                        page.forEach { song ->
                            val id = IdPrefix + song.id
                            if (seen.add(id)) keep(id, song, had[id], song.cover?.let(covers::get))
                        }
                    }
                }
                // an empty answer where there were songs is more likely a folder that isn't mounted than a library thrown away
                if (seen.isNotEmpty()) remove(had.values.filter { it.id !in seen })
                prefs.edit { putLong(LastSyncKey, System.currentTimeMillis()) }
                seen.size
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(Tag).w("Couldn't read the server's library: ${e.javaClass.simpleName}")
                null
            }
        }
    }

    private fun MusicDatabase.keep(id: String, song: ServerSong, old: SongEntity?, cover: String?) {
        val fresh = (old ?: SongEntity(id = id, title = song.title, inLibrary = LocalDateTime.now())).copy(
            title = song.title,
            duration = song.durationSeconds ?: old?.duration ?: -1,
            thumbnailUrl = cover ?: old?.thumbnailUrl,
            albumName = song.album,
            isLocal = true,
            localUri = uriOf(song.id),
        )
        if (fresh == old) return
        if (old == null) insert(fresh) else update(fresh)
        if (old == null) {
            song.artists.ifEmpty { listOf(UnknownArtist) }.distinct().forEachIndexed { position, name ->
                val artistId = artistByName(name)?.id
                    ?: ArtistEntity.generateArtistId().also { insert(ArtistEntity(id = it, name = name, isLocal = true)) }
                insert(SongArtistMap(songId = id, artistId = artistId, position = position))
            }
            val mimeType = song.mimeType ?: "audio/mpeg"
            upsert(
                FormatEntity(
                    id = id,
                    itag = -1,
                    mimeType = mimeType,
                    codecs = song.suffix.orEmpty(),
                    bitrate = (song.bitrateKbps ?: 0) * 1000,
                    sampleRate = song.sampleRateHz,
                    contentLength = 0L,
                    loudnessDb = null,
                    perceptualLoudnessDb = null,
                    playbackUrl = null,
                ),
            )
        }
        val album = song.album
        if (album != null && (old == null || old.albumId == null)) {
            linkLocalAlbum(id, album, song.albumArtist ?: song.artists.firstOrNull() ?: UnknownArtist, song.year, song.disc, song.track, cover)
        }
    }

    private suspend fun remove(gone: List<SongEntity>) {
        if (gone.isEmpty()) return
        database.withTransaction {
            gone.forEach { song ->
                delete(song)
                deleteFormat(song.id)
                deleteLyrics(song.id)
            }
            gone.mapNotNull { it.albumId }.distinct().forEach { refreshLocalAlbum(it, null, null) }
        }
    }

    // one picture per album, kept on the phone: its address on the server carries the login, so it's never saved
    private fun coverOf(module: NavidromeModule, id: String): String? {
        val name = "NAVIDROME_$id"
        return LocalArtwork.saved(context, name) ?: module.cover(id)?.let { LocalArtwork.save(context, name, it) }
    }

    companion object {
        private const val Tag = "ServerLibrary"
        private const val LastSyncKey = "last_sync"
        private const val EveryMs = 60L * 60 * 1000
        private const val UnknownArtist = "Unknown Artist"
        /** starts like every imported file's id, so nothing looks these songs up on youtube */
        const val IdPrefix = "LOCAL_NAVIDROME_"
        const val Scheme = "navidrome"

        private fun uriOf(serverId: String): String = "$Scheme://song/${Uri.encode(serverId)}"

        /** the song's id on the server, null for any other song */
        fun serverIdOf(songId: String): String? = songId.takeIf { it.startsWith(IdPrefix) }?.removePrefix(IdPrefix)
    }
}
