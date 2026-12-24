// MoodyLibrary.kt
// la biblioteca, sencilla: el título, los sitios en filas y debajo lo que se sincroniza solo y las carátulas de
// tus listas y álbumes. los números salen de la base con un conteo, sin cargar la biblioteca entera para contarla.

package com.saerling.moody.ui.screens.moody

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.saerling.moody.LocalPlayerAwareWindowInsets
import com.saerling.moody.R
import com.saerling.moody.importer.account.AccountService
import com.saerling.moody.importer.account.AutoSyncStatus
import com.saerling.moody.importer.account.AutoSyncStore
import com.saerling.moody.ui.component.AppSwitch
import com.saerling.moody.ui.screens.settings.importsync.ImportProgressRoute
import com.saerling.moody.ui.screens.settings.importsync.rememberYouTubeSignedIn
import com.saerling.moody.ui.theme.Moody
import com.saerling.moody.ui.utils.pressBounce
import com.saerling.moody.ui.utils.rememberBounceSource
import com.saerling.moody.viewmodels.LibraryHomeViewModel
import java.text.NumberFormat

private class Place(val label: Int, val count: Int, val route: String)

@Composable
fun MoodyLibrary(navController: NavController, viewModel: LibraryHomeViewModel = hiltViewModel()) {
    val songs by viewModel.songsCount.collectAsState()
    val artists by viewModel.artistsCount.collectAsState()
    val liked by viewModel.likedCount.collectAsState()
    val downloaded by viewModel.downloadedCount.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val imported by viewModel.importedSources.collectAsState()
    val context = LocalContext.current
    val autoStatus by AutoSyncStore.status.collectAsState()
    val autoChanged by AutoSyncStore.changed.collectAsState()
    val ytSignedIn = rememberYouTubeSignedIn()
    val bottom = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    val places = listOf(
        Place(R.string.playlists, playlists.size, "library/playlists"),
        Place(R.string.songs, songs, "library/songs"),
        Place(R.string.albums, albums.size, "library/albums"),
        Place(R.string.artists, artists, "library/artists"),
        Place(R.string.liked, liked, "auto_playlist/liked"),
        Place(R.string.offline, downloaded, "auto_playlist/downloaded"),
        Place(R.string.moody_recently_added, 0, "library/added"),
        Place(R.string.cached, 0, "library/cached/added"),
        Place(R.string.moody_on_this_phone, 0, "library/local/added"),
    )
    // las cuentas y servicios de donde vino tu música, cada una como un sitio más
    val sources = imported.filter { it.songCount > 0 }
    // spotify, apple music y tidal: se mantienen al día solas cuando ya iniciaste sesión (AccountAutoSync)
    val autoServices = AutoSyncStore.Services.filter { svc ->
        AutoSyncStore.connected(context, svc, imported.any { it.source.key == svc.route })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Moody.Night).bajoLaHora(),
        contentPadding = PaddingValues(bottom = bottom + 24.dp),
    ) {
        item(key = "keys") { TabKeys(navController) }
        item(key = "head") {
            Text(stringResource(R.string.filter_library), style = MoodyTitle, modifier = Modifier.padding(start = Moody.Edge, end = Moody.Edge, bottom = 8.dp))
        }
        items(places.size, key = { places[it].route }) { i ->
            val p = places[i]
            PlaceRow(stringResource(p.label), p.count) { navController.navigate(p.route) }
        }
        items(sources.size, key = { "source_${sources[it].source.key}" }) { i ->
            val card = sources[i]
            PlaceRow(card.source.label, card.songCount) { navController.navigate("library/imported/${card.source.key}") }
        }
        item(key = "import") { PlaceRow(stringResource(R.string.moody_import), 0) { navController.navigate(ImportProgressRoute) } }
        if (autoServices.isNotEmpty() || ytSignedIn) {
            item(key = "auto_title") { SectionTitle(stringResource(R.string.moody_autosync_title)) }
            if (ytSignedIn) item(key = "auto_youtube") { YouTubeSyncRow() }
            items(autoServices.size, key = { "auto_${autoServices[it].route}" }) { i ->
                val svc = autoServices[i]
                AutoSyncRow(svc, autoStatus[svc], changed = autoChanged)
            }
        }
        if (playlists.isNotEmpty()) {
            item(key = "pl_title") { SectionTitle(stringResource(R.string.playlists)) { navController.navigate("library/playlists") } }
            item(key = "pl_row") {
                LazyRow(contentPadding = PaddingValues(horizontal = Moody.Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(playlists.take(8), key = { it.id }) { pl ->
                        Cover(pl.thumbnails.firstOrNull(), pl.playlist.name, "") { navController.navigate("local_playlist/${pl.id}") }
                    }
                }
            }
        }
        if (albums.isNotEmpty()) {
            item(key = "al_title") { SectionTitle(stringResource(R.string.albums)) { navController.navigate("library/albums") } }
            item(key = "al_row") {
                LazyRow(contentPadding = PaddingValues(horizontal = Moody.Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(albums.take(8), key = { it.id }) { album ->
                        Cover(album.thumbnailUrl, album.title, album.artists.joinToString { it.name }) { navController.navigate("album/${album.id}") }
                    }
                }
            }
        }
    }
}

// youtube music syncs through the app's own account (SyncUtils): its state, when it last finished, tap to sync now
@Composable
private fun YouTubeSyncRow() {
    val sync = com.saerling.moody.LocalSyncUtils.current
    val state by sync.syncState.collectAsState()
    val (last) = com.saerling.moody.utils.rememberPreference(com.saerling.moody.constants.LastFullSyncKey, 0L)
    val ago = if (last > 0) android.text.format.DateUtils.getRelativeTimeSpanString(last * 1000, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString() else ""
    val overall = state.overallStatus
    val line = when (overall) {
        is com.saerling.moody.utils.SyncStatus.Syncing -> state.currentOperation.ifBlank { stringResource(R.string.moody_autosync_syncing) }
        is com.saerling.moody.utils.SyncStatus.Error -> stringResource(R.string.moody_autosync_failed) + " · " + overall.message
        else -> if (last > 0) stringResource(R.string.moody_autosync_done, ago) else stringResource(R.string.moody_autosync_waiting)
    }
    val dot = when (overall) {
        is com.saerling.moody.utils.SyncStatus.Syncing -> Moody.Accent
        is com.saerling.moody.utils.SyncStatus.Error -> Moody.Red
        else -> Moody.Green
    }
    Row(
        Modifier.fillMaxWidth().clickable { sync.performFullSync() }.heightIn(min = 56.dp).padding(horizontal = Moody.Edge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Column(Modifier.weight(1f)) {
            Text("YouTube Music", style = MoodyBody, maxLines = 1)
            Text(line, style = MoodyMeta, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(painterResource(R.drawable.sync), null, tint = Moody.Ink3, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun AutoSyncRow(service: AccountService, status: AutoSyncStatus?, changed: Int) {
    val context = LocalContext.current
    val on = remember(changed) { AutoSyncStore.isOn(context, service) }
    val last = remember(changed, status) { AutoSyncStore.lastDone(context, service) }
    val ago = if (last > 0) android.text.format.DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString() else ""
    val line = when {
        !on -> stringResource(R.string.moody_autosync_off)
        status is AutoSyncStatus.Syncing -> stringResource(R.string.moody_autosync_syncing)
        status is AutoSyncStatus.NeedsSignIn -> stringResource(R.string.moody_autosync_signin)
        status is AutoSyncStatus.Failed -> stringResource(R.string.moody_autosync_failed) + " · " + status.reason
        last > 0 -> stringResource(R.string.moody_autosync_done, ago)
        else -> stringResource(R.string.moody_autosync_waiting)
    }
    val dot = when {
        !on -> Moody.Ink3
        status is AutoSyncStatus.NeedsSignIn || status is AutoSyncStatus.Failed -> Moody.Red
        status is AutoSyncStatus.Syncing -> Moody.Accent
        else -> Moody.Green
    }
    Column(Modifier.fillMaxWidth().clickable { AutoSyncStore.runSoon(context, service) }) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Moody.Edge),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Column(Modifier.weight(1f)) {
                Text(service.label, style = MoodyBody, maxLines = 1)
                Text(line, style = MoodyMeta, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            AppSwitch(checked = on, onCheckedChange = { AutoSyncStore.setOn(context, service, it) })
        }
    }
}

/** una fila de la biblioteca: el nombre, cuántas hay y la flecha */
@Composable
private fun PlaceRow(label: String, count: Int, onClick: () -> Unit) {
    val source = rememberBounceSource()
    Row(
        Modifier.fillMaxWidth().pressBounce(source).clickable(interactionSource = source, indication = null, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = Moody.Edge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, style = MoodyBody, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (count > 0) Text(NumberFormat.getIntegerInstance().format(count), style = MoodyMeta.copy(color = Moody.Ink3))
        Icon(painterResource(R.drawable.navigate_next), null, tint = Moody.Ink3, modifier = Modifier.size(20.dp))
    }
}
