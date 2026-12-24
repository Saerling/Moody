// MoodyHome.kt
// el inicio de moody. al abrir, la portada: luz con grano, el signo y cuánta música va esta semana. justo debajo, lo
// de siempre: lo que suena a sangre, la semana con su aro, los atajos de dos en dos, las selecciones rápidas y lo demás.
// lee lo mismo que el inicio anterior (HomeViewModel), así que no se pierde nada de lo que ofrecía.

package com.saerling.moody.ui.screens.moody

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import com.saerling.moody.ui.utils.stableStatusBars
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.saerling.moody.LocalDatabase
import com.saerling.moody.LocalPlayerAwareWindowInsets
import com.saerling.moody.LocalPlayerConnection
import com.saerling.moody.R
import com.saerling.moody.db.entities.Song
import com.saerling.moody.extensions.toMediaItem
import com.saerling.moody.models.toMediaMetadata
import com.saerling.moody.playback.queues.ListQueue
import com.saerling.moody.playback.queues.YouTubeQueue
import com.saerling.moody.ui.component.LocalMenuState
import com.saerling.moody.ui.component.LocalPlayerBottomSheetState
import com.saerling.moody.ui.component.OdometerNumber
import com.saerling.moody.ui.component.SignoAlto
import com.saerling.moody.ui.component.SignoAncho
import com.saerling.moody.ui.component.SignoIcono
import com.saerling.moody.ui.component.SignoVivo
import com.saerling.moody.ui.component.luz
import com.saerling.moody.ui.component.navigateToTab
import com.saerling.moody.ui.utils.resize
import com.saerling.moody.utils.makeTimeString
import com.saerling.moody.ui.launch.LaunchGate
import com.saerling.moody.ui.launch.ReportLaunchHomeComposed
import com.saerling.moody.ui.launch.launchMarkTarget
import com.saerling.moody.ui.menu.SongMenu
import com.saerling.moody.ui.screens.search.searchRoute
import com.saerling.moody.ui.theme.Moody
import com.saerling.moody.ui.theme.DisplayFontFamily
import com.saerling.moody.ui.theme.InterFontFamily
import com.saerling.moody.ui.theme.TabularNumbers
import com.saerling.moody.ui.utils.AppMotion
import com.saerling.moody.ui.utils.pressBounce
import com.saerling.moody.ui.utils.rememberBounceSource
import com.saerling.moody.viewmodels.HomeViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// los textos de moody: la serif en títulos y frases, geist en filas y datos. se leen al dibujar, por el tema
internal val MoodyTitle get() = TextStyle(fontFamily = DisplayFontFamily, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.015).em, color = Moody.Ink)
internal val MoodySection get() = TextStyle(fontFamily = DisplayFontFamily, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.015).em, color = Moody.Ink)
internal val MoodyPhrase get() = TextStyle(fontFamily = DisplayFontFamily, fontSize = 18.sp, lineHeight = 24.sp, color = Moody.Ink2)
internal val MoodyBody get() = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.01).em, color = Moody.Ink)
internal val MoodyMeta get() = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp, fontFeatureSettings = TabularNumbers, color = Moody.Ink2)

private enum class Moment(@StringRes val label: Int, val query: String?, val sleepMinutes: Int?) {
    ForYou(R.string.moody_for_you, null, null),
    Focus(R.string.inspo_mode_focus, "lofi focus study music", null),
    Relax(R.string.inspo_mode_relax, "chill relaxing music", null),
    Energy(R.string.inspo_mode_energy, "upbeat energy workout music", null),
    Sleep(R.string.inspo_mode_sleep, "ambient sleep music", 30),
}

// la portada se ve completa una vez por apertura; de ahí en adelante el inicio abre en sus piezas
private var portadaVistaEn = -1

/** cuánto de la portada está a la vista (0 a 1): la barra de abajo quita su sombra negra encima de la luz */
internal object PortadaALaVista { var parte by mutableFloatStateOf(0f) }

@Composable
fun MoodyHome(navController: NavController, viewModel: HomeViewModel = hiltViewModel()) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current
    val history by viewModel.recentHistorySongs.collectAsState()
    val quickPicks by viewModel.quickPicks.collectAsState()
    val forgotten by viewModel.forgottenFavorites.collectAsState()
    val homePage by viewModel.homePage.collectAsState()
    val current by playerConnection.mediaMetadata.collectAsState()
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    // lo oído en los últimos 7 días y en los 7 de antes, para la cifra y el aro; lo suma la base, no la pantalla
    // se pone al día cada vez que vuelves a la app, para que la semana y el saludo no se queden viejos
    var since by remember { mutableStateOf(LocalDateTime.now()) }
    LifecycleResumeEffect(Unit) {
        if (since.isBefore(LocalDateTime.now().minusMinutes(5))) since = LocalDateTime.now()
        onPauseOrDispose { }
    }
    val thisWeek by remember(database, since) { database.listenedBetween(since.minusDays(7), since.plusYears(1)) }.collectAsState(initial = null)
    val lastWeek by remember(database, since) { database.listenedBetween(since.minusDays(14), since.minusDays(7)) }.collectAsState(initial = 0L)

    fun playSongs(songs: List<Song>, index: Int, title: String) =
        playerConnection.playQueue(ListQueue(title = title, items = songs.map { it.toMediaItem() }, startIndex = index))

    fun openYt(item: YTItem) {
        when (item) {
            is SongItem -> playerConnection.playQueue(YouTubeQueue(WatchEndpoint(videoId = item.id)))
            is AlbumItem -> navController.navigate("album/${item.browseId}")
            is ArtistItem -> navController.navigate("artist/${item.id}")
            is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
            else -> Unit
        }
    }

    val keepTitle = stringResource(R.string.moody_keep_listening)
    val quickSongs = remember(quickPicks) { quickPicks.orEmpty().filterIsInstance<Song>() }
    val greeting = when (since.hour) {
        in 5..11 -> R.string.moody_good_morning
        in 12..18 -> R.string.moody_good_afternoon
        else -> R.string.moody_good_evening
    }
    val bottom = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    val localPlaylists by viewModel.localPlaylists.collectAsState()
    val accountPlaylists by viewModel.accountPlaylists.collectAsState()
    val made by viewModel.dailyDiscover.collectAsState()
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val screenWidth = with(density) { window.width.toDp() }
    val screenHeight = with(density) { window.height.toDp() }
    val scope = rememberCoroutineScope()

    val sheet = LocalPlayerBottomSheetState.current
    val fresh = remember { portadaVistaEn != LaunchGate.aperturas }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (fresh) 0 else 1)
    PortadaMotion(list, fresh, window.height)
    ReportLaunchHomeComposed()
    // tocar Inicio estando en Inicio: sube a las piezas y, si ya estás ahí, a la portada
    val entry = androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current as? androidx.navigation.NavBackStackEntry
    val asked = remember(entry) { entry?.savedStateHandle?.getStateFlow("scrollToTop", false) }?.collectAsState()
    LaunchedEffect(asked?.value) {
        if (asked?.value != true) return@LaunchedEffect
        entry?.savedStateHandle?.set("scrollToTop", false)
        val inPieces = list.firstVisibleItemIndex > 1 || list.firstVisibleItemIndex == 1 && list.firstVisibleItemScrollOffset > 0
        scope.launch { list.animateScrollToItem(if (inPieces) 1 else 0) }
    }

    // prism's shortcuts: liked and downloads first, then your playlists (here and on your accounts) and the albums
    // you played last, two to a row
    val tiles = buildList {
        add(HomeTile(stringResource(R.string.liked_songs), R.drawable.favorite, null, Moody.DeepRed) { navController.navigate("auto_playlist/liked") })
        add(HomeTile(stringResource(R.string.offline), R.drawable.offline, null, Moody.Raised) { navController.navigate("auto_playlist/downloaded") })
        localPlaylists.orEmpty().take(2).forEach { pl ->
            add(HomeTile(pl.playlist.name, R.drawable.queue_music, pl.thumbnails.firstOrNull(), Moody.Raised) { navController.navigate("local_playlist/${pl.id}") })
        }
        accountPlaylists.orEmpty().take(2).forEach { pl ->
            add(HomeTile(pl.title, R.drawable.queue_music, pl.thumbnail, Moody.Raised) { navController.navigate("online_playlist/${pl.id}") })
        }
        history.orEmpty().distinctBy { it.song.albumId ?: it.id }.take(8 - size).forEach { s ->
            add(HomeTile(s.song.albumName ?: s.song.title, R.drawable.album, s.song.thumbnailUrl, Moody.Raised) {
                s.song.albumId?.let { navController.navigate("album/$it") } ?: playSongs(listOf(s), 0, keepTitle)
            })
        }
    }.take(8)

    Box(Modifier.fillMaxSize().background(Moody.Night)) {
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottom + 24.dp),
    ) {
        item(key = "portada") {
            Portada(
                width = screenWidth,
                height = screenHeight,
                minutes = thisWeek?.let { it / 60_000 },
                day = since,
                greeting = stringResource(greeting),
                songId = current?.id,
                songTitle = current?.title,
                songArtist = current?.artists?.joinToString { it.name },
                visible = { list.firstVisibleItemIndex == 0 && (sheet?.progress ?: 0f) < 0.98f },
                chrome = bottom,
                onDown = { scope.launch { list.animateScrollToItem(1) } },
            )
        }
        // lo que suena, o lo último que sonó, con su carátula de borde a borde
        item(key = "hero") {
            val last = history?.firstOrNull()
            val song = current ?: last?.toMediaMetadata()
            val sheet = LocalPlayerBottomSheetState.current
            Hero(
                image = song?.thumbnailUrl,
                label = when {
                    current != null && isPlaying -> stringResource(R.string.moody_now_playing_label)
                    song != null -> stringResource(R.string.moody_last_played_label)
                    else -> null
                },
                title = song?.title ?: stringResource(greeting),
                subtitle = song?.artists?.joinToString { it.name } ?: stringResource(R.string.moody_nothing_yet),
            ) {
                if (current != null) {
                    PillButton(stringResource(R.string.moody_open_player), filled = true) { sheet?.expandSoft() }
                } else if (last != null) {
                    PillButton(stringResource(R.string.play), filled = true) { playSongs(history.orEmpty(), 0, keepTitle) }
                }
                if (quickSongs.isNotEmpty()) {
                    PillButton(stringResource(R.string.play_all)) { playSongs(quickSongs, 0, keepTitle) }
                    PillButton(stringResource(R.string.moody_shuffle)) { playSongs(quickSongs.shuffled(), 0, keepTitle) }
                }
                if (song != null && song.localUri == null) {
                    PillButton(stringResource(R.string.start_radio)) { playerConnection.playQueue(YouTubeQueue.radio(song)) }
                }
            }
        }
        // tu semana, con su aro: cuánto llevas frente a la anterior. abre las estadísticas y el replay
        // sin nada oído en dos semanas no hay qué comparar: la portada ya lo dice con palabras
        if ((thisWeek ?: 0L) > 0L || lastWeek > 0L) item(key = "replay") {
            Semana(thisWeek ?: 0L, lastWeek) { navController.navigate("stats") }
        }
        if (tiles.isNotEmpty()) item(key = "tiles") {
            Column(Modifier.padding(start = Moody.Edge, end = Moody.Edge, top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { t -> Tile(t, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        if (quickSongs.isNotEmpty()) {
            item(key = "quick_title") { SectionTitle(stringResource(R.string.quick_picks)) { navController.navigate("section_detail/quick_picks") } }
            // columns of four songs that swipe sideways and stop on each column, like prism's (and youtube music's) quick picks
            item(key = "quick") {
                val state = androidx.compose.foundation.lazy.rememberLazyListState()
                val columns = quickSongs.take(20).chunked(4)
                LazyRow(
                    state = state,
                    flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
                    contentPadding = PaddingValues(horizontal = Moody.Edge),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(columns, key = { i, _ -> "qp_$i" }) { c, column ->
                        Column(Modifier.width(screenWidth - 64.dp)) {
                            column.forEachIndexed { i, song ->
                                SongRow(song, navController) { playSongs(quickSongs, c * 4 + i, keepTitle) }
                            }
                        }
                    }
                }
            }
        }
        made?.takeIf { it.isNotEmpty() }?.let { mixes ->
            item(key = "made_title") { SectionTitle(stringResource(R.string.moody_made_for_you)) }
            item(key = "made") {
                LazyRow(contentPadding = PaddingValues(horizontal = Moody.Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(mixes.take(12)) { mix ->
                        val item = mix.recommendation
                        Cover(item.thumbnail, item.title, mix.seed.song.title) { openYt(item) }
                    }
                }
            }
        }
        history?.takeIf { it.size > 1 }?.let { songs ->
            item(key = "recent_title") { SectionTitle(stringResource(R.string.inspo_recently_played)) { navController.navigate("history") } }
            item(key = "recent") {
                LazyRow(contentPadding = PaddingValues(horizontal = Moody.Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(songs.take(15), key = { _, s -> s.id }) { i, s ->
                        Cover(s.song.thumbnailUrl, s.song.title, s.artists.joinToString { it.name }) { playSongs(songs, i, keepTitle) }
                    }
                }
            }
        }
        forgotten?.takeIf { it.isNotEmpty() }?.let { songs ->
            item(key = "forgotten_title") { SectionTitle(stringResource(R.string.moody_forgotten)) { navController.navigate("section_detail/forgotten_favorites") } }
            item(key = "forgotten") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    songs.take(5).forEachIndexed { i, song -> SongRow(song, navController) { playSongs(songs, i, keepTitle) } }
                }
            }
        }
        // estados de ánimo en etiquetas; el de dormir también pone el temporizador de 30 minutos
        item(key = "moods_title") { SectionTitle(stringResource(R.string.moody_moods)) }
        item(key = "moods") { Moods(playerConnection, navController) }
        homePage?.sections.orEmpty().forEachIndexed { index, section ->
            if (section.items.isEmpty()) return@forEachIndexed
            item(key = "yt_title_$index") { SectionTitle(section.title) }
            item(key = "yt_row_$index") {
                LazyRow(contentPadding = PaddingValues(horizontal = Moody.Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(section.items, key = { it.id }) { item ->
                        val sub = when (item) {
                            is SongItem -> item.artists.joinToString { it.name }
                            is AlbumItem -> item.artists?.joinToString { it.name }.orEmpty()
                            is PlaylistItem -> item.author?.name.orEmpty()
                            else -> ""
                        }
                        Cover(item.thumbnail, item.title, sub, round = item is ArtistItem) { openYt(item) }
                    }
                }
            }
        }
    }
    TopKeys(list, navController)
    }
}

private class HomeTile(val title: String, val icon: Int, val image: String?, val ground: Color, val onClick: () -> Unit)

/** «6h 12m», o «48 min» cuando no llega a la hora */
@Composable
internal fun listened(minutes: Long): String =
    if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "$minutes min"

/** la portada: a dónde baja sola, cómo se asienta si se suelta a medias y cuánto de ella se ve */
@Composable
private fun PortadaMotion(list: LazyListState, fresh: Boolean, screenPx: Int) {
    if (fresh) {
        LaunchedEffect(list) {
            LaunchGate.awaitIntro()
            portadaVistaEn = LaunchGate.aperturas
            // se deja leer un momento y baja sola; si la tocan antes, se queda con quien la tocó
            val touched = kotlinx.coroutines.withTimeoutOrNull(PortadaMs) { snapshotFlow { list.isScrollInProgress }.first { it } }
            if (touched != true && list.firstVisibleItemIndex == 0) {
                if (AppMotion.enabled) list.animateScrollBy(screenPx.toFloat() - list.firstVisibleItemScrollOffset, spring(dampingRatio = 0.9f, stiffness = 60f))
                else list.scrollToItem(1)
            }
        }
    }
    LaunchedEffect(list, screenPx) {
        snapshotFlow { list.isScrollInProgress }.drop(1).filter { !it }.collect {
            val offset = list.firstVisibleItemScrollOffset
            if (list.firstVisibleItemIndex == 0 && offset > 0) {
                // en su propia corrutina: si el dedo la interrumpe, se cancela ella y no quien vigila la lista
                launch { if (offset < screenPx * 0.35f) list.animateScrollToItem(0) else list.animateScrollToItem(1) }
            }
        }
    }
    LaunchedEffect(list, screenPx) {
        snapshotFlow { if (list.firstVisibleItemIndex == 0) 1f - list.firstVisibleItemScrollOffset / screenPx.toFloat() else 0f }
            .collect { PortadaALaVista.parte = it.coerceIn(0f, 1f) }
    }
    DisposableEffect(Unit) { onDispose { PortadaALaVista.parte = 0f } }
}

private const val PortadaMs = 2_200L

@Composable
private fun Portada(
    width: Dp,
    height: Dp,
    minutes: Long?,
    day: LocalDateTime,
    greeting: String,
    songId: String?,
    songTitle: String?,
    songArtist: String?,
    visible: () -> Boolean,
    chrome: Dp,
    onDown: () -> Unit,
) {
    // la luz solo corre mientras la portada se ve; fuera de ella no pide ni un cuadro
    val corre = remember { Animatable(0f) }
    val onScreen by remember { derivedStateOf(visible) }
    LaunchedEffect(onScreen, AppMotion.enabled) {
        if (onScreen && AppMotion.enabled) corre.animateTo(1f, infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Reverse))
    }
    // el signo se cierra y lo cuenta cuando cambia la canción o cuando lo tocan
    var taps by remember { mutableIntStateOf(0) }
    var known by remember { mutableStateOf(songId) }
    var event by remember { mutableStateOf<Pair<Int, String?>?>(null) }
    LaunchedEffect(songId, taps) {
        val changed = songId != null && songId != known && known != null
        known = songId
        if (changed || taps > 0 && event?.first != taps) event = taps to songId
    }
    var telling by remember { mutableStateOf(false) }
    LaunchedEffect(event) {
        if (event == null) return@LaunchedEffect
        telling = true
        delay(3_400)
        telling = false
    }
    val haptic = LocalHapticFeedback.current
    val signName = stringResource(R.string.app_name)
    val signTap = stringResource(R.string.moody_sign_tap)
    Box(Modifier.fillMaxWidth().height(height).luz { corre.value }) {
        Column(Modifier.statusBarsPadding().padding(start = Moody.Edge, top = 14.dp)) {
            Text(greeting, style = MoodySection.copy(color = Color.White))
            Text(remember(day) { day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault())).substringBeforeLast(" de 20").substringBeforeLast(", 20") }, style = MoodyMeta.copy(color = Color.White.copy(alpha = 0.78f)))
        }
        // el signo: 48 % del ancho, con el centro al 32 % del alto
        // en una pantalla baja (de lado, o partida) todo sube y se achica para no quedar bajo la barra
        val low = height < 640.dp
        val signAt = if (low) 0.24f else 0.32f
        val textAt = if (low) 0.42f else 0.505f
        val figure = if (low) 48.sp else 92.sp
        val side = minOf(width * 0.48f, height * 0.24f)
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = height * signAt - side * (SignoAlto / SignoAncho) / 2f)
                .size(side, side * (SignoAlto / SignoAncho)).launchMarkTarget()
                .semantics { contentDescription = signName }
                .clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = signTap) { haptic.performHapticFeedback(HapticFeedbackType.ContextClick); taps++ },
        ) { SignoVivo(event, Modifier.fillMaxSize()) }
        AnimatedContent(
            targetState = telling && songTitle != null,
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(160)) },
            modifier = Modifier.align(Alignment.TopCenter).offset(y = height * textAt).fillMaxWidth().padding(horizontal = 24.dp),
            label = "portada",
        ) { song ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                val big = MoodyTitle.copy(color = Color.White, textAlign = TextAlign.Center)
                if (song) {
                    Text(songTitle.orEmpty(), style = big.copy(fontSize = if (low) 32.sp else 52.sp, lineHeight = if (low) 36.sp else 56.sp), maxLines = if (low) 1 else 2, overflow = TextOverflow.Ellipsis)
                    Text(songArtist.orEmpty(), style = MoodyPhrase.copy(color = Color.White, fontSize = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                } else {
                    // mientras la base responde no se inventa un cero, y sin música todavía se dice con palabras
                    if (minutes != null && minutes > 0) Text(
                        listened(minutes), style = big.copy(letterSpacing = (-0.03).em, lineHeight = TextUnit.Unspecified), maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 32.sp, maxFontSize = figure, stepSize = 2.sp),
                    )
                    if (minutes != null) Text(stringResource(if (minutes > 0) R.string.moody_of_music_this_week else R.string.moody_week_empty), style = MoodyPhrase.copy(color = Color.White, fontSize = 20.sp))
                }
            }
        }
        if (height > 520.dp) Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = chrome + 20.dp).size(48.dp).clip(CircleShape)
                .clickable(onClickLabel = stringResource(R.string.moody_go_down), onClick = onDown),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.expand_more), stringResource(R.string.moody_go_down), tint = Color.White, modifier = Modifier.size(26.dp)) }
    }
}

/** los botones de arriba: el signo vuelve a la portada; perfil, historial y ajustes, siempre a la mano */
@Composable
private fun TopKeys(list: LazyListState, navController: NavController) {
    val scope = rememberCoroutineScope()
    val inPieces by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    Box(Modifier.fillMaxWidth()) {
        // sombra del fondo bajo la barra de estado, solo cuando pasa contenido por debajo
        Box(
            Modifier.matchParentSize().graphicsLayer { alpha = if (list.firstVisibleItemIndex > 1 || list.firstVisibleItemIndex == 1 && list.firstVisibleItemScrollOffset > 200) 1f else 0f }
                .drawBehind { drawRect(Brush.verticalGradient(0f to Moody.Night, 0.72f to Moody.Night.copy(alpha = 0.96f), 1f to Color.Transparent)) },
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = Moody.Edge, end = 8.dp, top = 8.dp, bottom = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (inPieces) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).luz().signo(stringResource(R.string.moody_go_up)).clickable(role = Role.Button) { scope.launch { list.animateScrollToItem(0) } },
                    contentAlignment = Alignment.Center,
                ) { SignoIcono(Modifier.size(23.dp)) }
            }
            Spacer(Modifier.weight(1f))
            PlaceKeys(navController)
        }
    }
}

/** lo que pasa por debajo de la hora se apaga en el fondo, para que las dos se lean */
@Composable
internal fun Modifier.bajoLaHora(): Modifier {
    val top = androidx.compose.foundation.layout.WindowInsets.stableStatusBars.asPaddingValues().calculateTopPadding()
    val night = Moody.Night
    return drawWithContent {
        drawContent()
        val h = (top + 10.dp).toPx()
        drawRect(Brush.verticalGradient(0f to night, 0.7f to night.copy(alpha = 0.92f), 1f to Color.Transparent, endY = h), size = size.copy(height = h))
    }
}

private fun Modifier.signo(name: String) = semantics { contentDescription = name }

@Composable
private fun PlaceKeys(navController: NavController) {
    TopKey(R.drawable.person, stringResource(R.string.moody_your_profile)) { navController.navigate("profile") }
    TopKey(R.drawable.history, stringResource(R.string.history)) { navController.navigate("history") }
    TopKey(R.drawable.settings, stringResource(R.string.settings)) { navController.navigateToTab("settings") }
}

/** los mismos botones en las otras pestañas, donde el signo lleva al inicio */
@Composable
internal fun TabKeys(navController: NavController) {
    PlaceKeysRow(navController, Modifier.statusBarsPadding().padding(start = Moody.Edge, end = Moody.Edge, top = 8.dp, bottom = 16.dp))
}

@Composable
internal fun PlaceKeysRow(navController: NavController, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).luz().signo(stringResource(R.string.home)).clickable(role = Role.Button) { navController.navigateToTab("home") },
            contentAlignment = Alignment.Center,
        ) { SignoIcono(Modifier.size(23.dp)) }
        Spacer(Modifier.weight(1f))
        // los dibujos quedan alineados con el margen aunque cada uno responda en 48
        Row(Modifier.offset(x = 12.dp)) { PlaceKeys(navController) }
    }
}

@Composable
private fun TopKey(icon: Int, label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/** la carátula de borde a borde, que se deshace en el fondo, con lo que suena y sus botones */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hero(image: String?, label: String?, title: String, subtitle: String, buttons: @Composable () -> Unit) {
    val night = Moody.Night
    Column {
        Box(Modifier.fillMaxWidth().height(380.dp)) {
            if (image != null) AsyncImage(image.resize(900, 900), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().background(Moody.Surface))
            else Box(Modifier.fillMaxSize().luz())
            Box(Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.verticalGradient(0f to night.copy(alpha = 0.55f), 0.22f to Color.Transparent, 0.45f to Color.Transparent, 0.82f to night.copy(alpha = 0.9f), 1f to night))
            })
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = Moody.Edge)) {
                label?.let { Text(it, style = MoodyMeta.copy(color = Moody.Ink)) }
                Text(title, style = MoodyBody.copy(fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.02).em), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MoodyMeta.copy(color = Moody.Ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(start = Moody.Edge, end = Moody.Edge, top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { buttons() }
    }
}

/** una píldora de 40 que responde en 48: rellena para la acción principal, en tono de tarjeta para las demás */
@Composable
internal fun PillButton(label: String, filled: Boolean = false, onClick: () -> Unit) {
    val source = rememberBounceSource()
    Box(
        Modifier.height(48.dp).pressBounce(source).clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.height(40.dp).clip(CircleShape).background(if (filled) Moody.Ink else Moody.Raised).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MoodyBody.copy(fontSize = 15.sp, color = if (filled) Moody.Night else Moody.Ink), maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Moods(playerConnection: com.saerling.moody.playback.PlayerConnection, navController: NavController) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = Moody.Edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Moment.entries.filter { it.query != null }.forEach { m ->
            PillButton(stringResource(m.label)) {
                m.sleepMinutes?.let { playerConnection.service.sleepTimer.start(it) }
                m.query?.let { navController.navigate(searchRoute(it)) }
            }
        }
    }
}

// a shortcut: square art (or an icon on its tint) at the left, the name beside it
@Composable
private fun Tile(tile: HomeTile, modifier: Modifier) {
    val source = rememberBounceSource()
    Row(
        modifier.height(56.dp).pressBounce(source).clip(RoundedCornerShape(Moody.RadiusM)).background(Moody.Surface)
            .clickable(interactionSource = source, indication = null, onClick = tile.onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tile.image != null) {
            AsyncImage(tile.image, null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).background(Moody.Raised))
        } else {
            Box(Modifier.size(56.dp).background(tile.ground), contentAlignment = Alignment.Center) {
                Icon(painterResource(tile.icon), null, tint = Moody.Ink, modifier = Modifier.size(22.dp))
            }
        }
        Text(tile.title, style = MoodyBody.copy(fontSize = 14.sp, lineHeight = 18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

/** el título de una sección, en serif; con [onAll], tocarlo abre la lista completa */
@Composable
internal fun SectionTitle(text: String, onAll: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onAll != null) Modifier.clickable(interactionSource = null, indication = null, onClick = onAll) else Modifier)
            .padding(start = Moody.Edge, end = 14.dp, top = 32.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MoodySection, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (onAll != null) Icon(painterResource(R.drawable.navigate_next), null, tint = Moody.Ink3, modifier = Modifier.size(22.dp))
    }
}

/** una canción con su carátula: tocar la pone a sonar, mantener presionado abre su menú */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SongRow(song: Song, navController: NavController, onClick: () -> Unit) {
    val source = rememberBounceSource()
    val menu = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().pressBounce(source).combinedClickable(
            interactionSource = source, indication = null, onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menu.show { SongMenu(originalSong = song, navController = navController, onDismiss = menu::dismiss) }
            },
        ).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(song.song.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Moody.Raised))
        Column(Modifier.weight(1f)) {
            Text(song.song.title, style = MoodyBody, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artists.joinToString { it.name }, style = MoodyMeta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (song.song.duration > 0) Text(makeTimeString(song.song.duration * 1000L), style = MoodyMeta.copy(color = Moody.Ink3))
    }
}

@Composable
internal fun Cover(url: String?, title: String, subtitle: String, round: Boolean = false, onClick: () -> Unit) {
    val source = rememberBounceSource()
    Column(Modifier.width(132.dp).pressBounce(source).clickable(interactionSource = source, indication = null, onClick = onClick)) {
        AsyncImage(
            url, null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(132.dp).clip(if (round) CircleShape else RoundedCornerShape(Moody.RadiusM)).background(Moody.Raised),
        )
        Spacer(Modifier.height(8.dp))
        Text(title, style = MoodyBody.copy(fontSize = 14.sp, lineHeight = 19.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotBlank()) Text(subtitle, style = MoodyMeta.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** una esfera de 48 para una sola acción */
@Composable
internal fun RoundIcon(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Moody.Surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), label, tint = Moody.Ink, modifier = Modifier.size(22.dp)) }
}

/** cuánto se oyó esta semana, con el aro frente a la anterior */
@Composable
internal fun Semana(now: Long, before: Long, onClick: (() -> Unit)? = null) {
    val ratio = if (before > 0) (now.toFloat() / before).coerceIn(0f, 1f) else if (now > 0) 1f else 0f
    val source = rememberBounceSource()
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.pressBounce(source).clickable(interactionSource = source, indication = null, onClick = onClick) else Modifier)
            .padding(horizontal = Moody.Edge, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(listened(now / 60_000), style = MoodyTitle.copy(fontSize = 52.sp, lineHeight = 56.sp), maxLines = 1)
            Text(stringResource(R.string.moody_of_music_this_week), style = MoodyPhrase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.moody_last_week, listened(before / 60_000)), style = MoodyMeta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Ring(ratio, Moody.Accent, 76.dp)
    }
}

/** el aro de la semana: se llena una vez, al aparecer */
@Composable
internal fun Ring(fraction: Float, color: Color, size: Dp) {
    val filled = remember { Animatable(0f) }
    LaunchedEffect(fraction) { filled.animateTo(fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.75f, stiffness = 60f)) }
    val track = Moody.Raised
    Canvas(Modifier.size(size)) {
        val w = 8.dp.toPx()
        val tl = Offset(w / 2, w / 2)
        val s = Size(this.size.width - w, this.size.height - w)
        drawArc(track, 0f, 360f, false, tl, s, style = Stroke(w))
        if (filled.value > 0.002f) drawArc(color, -90f, 360f * filled.value, false, tl, s, style = Stroke(w, cap = StrokeCap.Round))
    }
}
