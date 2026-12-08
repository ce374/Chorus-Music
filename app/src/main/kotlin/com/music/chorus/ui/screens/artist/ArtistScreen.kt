package app.slashw.music.ui.screens.artist

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import app.slashw.music.playback.SongDownloadService
import timber.log.Timber
import androidx.compose.foundation.clickable
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import app.slashw.music.LocalDatabase
import app.slashw.music.LocalPlayerAwareWindowInsets
import app.slashw.music.LocalPlayerConnection
import app.slashw.music.R
import app.slashw.music.constants.AppBarHeight
import app.slashw.music.constants.HideExplicitKey
import app.slashw.music.constants.ShowArtistDescriptionKey
import app.slashw.music.constants.ShowArtistSubscriberCountKey
import app.slashw.music.constants.ShowMonthlyListenersKey
import app.slashw.music.db.entities.ArtistEntity
import app.slashw.music.extensions.toMediaItem
import app.slashw.music.models.toMediaMetadata
import app.slashw.music.playback.queues.ListQueue
import app.slashw.music.playback.queues.YouTubeQueue
import app.slashw.music.ui.component.AlbumGridItem
import app.slashw.music.ui.component.ExpandableText
import app.slashw.music.ui.component.HideOnScrollFAB
import app.slashw.music.ui.component.IconButton
import app.slashw.music.ui.component.LinkSegment
import app.slashw.music.ui.component.LocalMenuState
import app.slashw.music.ui.component.NavigationTitle
import app.slashw.music.ui.component.SongListItem
import app.slashw.music.ui.component.YouTubeGridItem
import app.slashw.music.ui.component.YouTubeListItem
import app.slashw.music.ui.component.shimmer.ButtonPlaceholder
import app.slashw.music.ui.component.shimmer.ListItemPlaceHolder
import app.slashw.music.ui.component.shimmer.ShimmerHost
import app.slashw.music.ui.component.shimmer.TextPlaceholder
import app.slashw.music.ui.component.TopBarBackButton
import app.slashw.music.ui.component.TopBarIconButton
import app.slashw.music.ui.menu.AlbumMenu
import app.slashw.music.ui.menu.SongMenu
import app.slashw.music.ui.menu.YouTubeAlbumMenu
import app.slashw.music.ui.menu.YouTubeArtistMenu
import app.slashw.music.ui.menu.YouTubePlaylistMenu
import app.slashw.music.ui.menu.YouTubeSongMenu
import app.slashw.music.ui.utils.backToMain
import app.slashw.music.ui.utils.fadingEdge
import app.slashw.music.ui.utils.isScrollingUp
import app.slashw.music.ui.utils.resize
import app.slashw.music.utils.listItemShape
import app.slashw.music.utils.rememberPreference
import app.slashw.music.viewmodels.ArtistViewModel
import com.valentinilk.shimmer.shimmer
import app.slashw.music.constants.ShowArtistVideoKey
import app.slashw.music.constants.ShowArtistBackgroundVideoKey
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.slashw.music.ui.component.artist.ArtistHero

@Composable
fun ArtistScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current ?: return
    val isGuest = false
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val artistPage = viewModel.artistPage
    val libraryArtist by viewModel.libraryArtist.collectAsState()
    val librarySongs by viewModel.librarySongs.collectAsState()
    val libraryAlbums by viewModel.libraryAlbums.collectAsState()
    val artistVideoUrl by viewModel.artistVideoUrl.collectAsState()
    val artistVideoSong by viewModel.artistVideoSong.collectAsState()
    val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
    val showArtistDescription by rememberPreference(key = ShowArtistDescriptionKey, defaultValue = true)
    val showArtistSubscriberCount by rememberPreference(key = ShowArtistSubscriberCountKey, defaultValue = true)
    val showMonthlyListeners by rememberPreference(key = ShowMonthlyListenersKey, defaultValue = true)
    val dataSaverEnabled by rememberPreference(
        key = app.slashw.music.constants.DataSaverEnabledKey,
        defaultValue = false
    )
    val showArtistVideoPref by rememberPreference(key = ShowArtistVideoKey, defaultValue = true)
    val showArtistVideo = if (dataSaverEnabled) false else showArtistVideoPref
    val showArtistBackgroundVideoPref by rememberPreference(key = ShowArtistBackgroundVideoKey, defaultValue = true)
    val showArtistBackgroundVideo = if (dataSaverEnabled) false else showArtistBackgroundVideoPref

    val lazyListState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLocal by rememberSaveable { mutableStateOf(false) }
    val density = LocalDensity.current

    val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val headerOffset = with(density) {
        -(systemBarsTopPadding + AppBarHeight).roundToPx()
    }

    val transparentAppBar by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 100
        }
    }

    LaunchedEffect(libraryArtist) {

        showLocal = libraryArtist?.artist?.isLocal == true
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        val onPlayAllClick: () -> Unit = {
            if (showLocal) {
                if (librarySongs.isNotEmpty()) {
                    playerConnection.playQueue(
                        ListQueue(
                            title = libraryArtist?.artist?.name ?: "Unknown Artist",
                            items = librarySongs.map { it.toMediaItem() }
                        )
                    )
                }
            } else if (artistPage != null) {
                val songSection = artistPage.sections.find { section ->
                    (section.items.firstOrNull() as? SongItem)?.album != null
                }

                val moreEndpoint = songSection?.moreEndpoint
                if (moreEndpoint != null) {
                    coroutineScope.launch(Dispatchers.IO) {
                        val result = YouTube.artistItems(moreEndpoint).getOrNull()
                        withContext(Dispatchers.Main) {
                            if (result != null && result.items.isNotEmpty()) {
                                val songs = result.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = artistPage.artist.title,
                                        items = songs
                                    )
                                )
                            } else {
                                val songs =
                                    songSection.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                                if (songs.isNotEmpty()) {
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = artistPage.artist.title,
                                            items = songs
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else if (songSection != null) {
                    val songs = songSection.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                    playerConnection.playQueue(
                        ListQueue(
                            title = artistPage.artist.title,
                            items = songs
                        )
                    )
                } else {
                    val shuffleEndpoint = artistPage.artist.shuffleEndpoint
                    if (shuffleEndpoint != null) {
                        val endpoint = if (shuffleEndpoint.playlistId != null) {
                            WatchEndpoint(
                                playlistId = shuffleEndpoint.playlistId,
                                params = null,
                                videoId = null
                            )
                        } else {
                            shuffleEndpoint
                        }
                        playerConnection.playQueue(YouTubeQueue(endpoint))
                    }
                }
            }
        }

        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                .asPaddingValues(),
        ) {
            if (artistPage == null && !showLocal) {
                item(key = "shimmer") {
                    ShimmerHost(
                        modifier = Modifier
                            .offset {
                                IntOffset(x = 0, y = headerOffset)
                            }
                    ) {

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                        ) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .shimmer()
                                    .background(MaterialTheme.colorScheme.onSurface)
                                    .fadingEdge(
                                        top = systemBarsTopPadding + AppBarHeight,
                                        bottom = 200.dp,
                                    ),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {

                            TextPlaceholder(
                                height = 36.dp,
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .padding(bottom = 16.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                ButtonPlaceholder(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(52.dp)
                                )

                                Spacer(modifier = Modifier.weight(1f))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {

                                    ButtonPlaceholder(
                                        modifier = Modifier
                                            .width(100.dp)
                                            .height(52.dp)
                                    )

                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .shimmer()
                                            .background(
                                                MaterialTheme.colorScheme.onSurface,
                                                RoundedCornerShape(26.dp)
                                            )
                                    )
                                }
                            }
                        }

                        repeat(6) {
                            ListItemPlaceHolder()
                        }
                    }
                }
            } else {
                item(key = "download_all_albums") {
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    var busy by remember { mutableStateOf(false) }
                    var queuedCount by remember { mutableStateOf(0) }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = when {
                                busy -> "LOADING ALBUMS…"
                                queuedCount > 0 -> "$queuedCount SONGS QUEUED FOR DOWNLOAD"
                                else -> "DOWNLOAD ALL ALBUMS"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !busy) {
                                    busy = true
                                    scope.launch(Dispatchers.IO) {
                                        try {
                                            val page = artistPage
                                            if (page != null) {
                                                val albums = LinkedHashMap<String, AlbumItem>()
                                                page.sections.forEach { section ->
                                                    section.items.filterIsInstance<AlbumItem>()
                                                        .forEach { albums[it.id] = it }
                                                    var endpoint = section.moreEndpoint
                                                    var guard = 0
                                                    while (endpoint != null && guard++ < 20) {
                                                        val more = runCatching {
                                                            YouTube.artistItems(endpoint).getOrNull()
                                                        }.getOrNull() ?: break
                                                        more.items.filterIsInstance<AlbumItem>()
                                                            .forEach { albums[it.id] = it }
                                                        var cont = more.continuation
                                                        while (cont != null && guard++ < 60) {
                                                            val next = runCatching {
                                                                YouTube.artistItemsContinuation(cont).getOrNull()
                                                            }.getOrNull() ?: break
                                                            next.items.filterIsInstance<AlbumItem>()
                                                                .forEach { albums[it.id] = it }
                                                            cont = next.continuation
                                                        }
                                                        endpoint = null
                                                    }
                                                }

                                                val requests = mutableListOf<SongDownloadService.DownloadRequest>()
                                                val queuedIds = HashSet<String>()
                                                for (album in albums.values) {
                                                    val songs = runCatching {
                                                        YouTube.albumSongs(album.playlistId, album).getOrNull()
                                                    }.getOrNull() ?: continue
                                                    songs.forEachIndexed { index, song ->
                                                        queuedIds.add(song.id)
                                                        requests.add(
                                                            SongDownloadService.DownloadRequest(
                                                                songId = song.id,
                                                                title = song.title,
                                                                artist = song.artists.joinToString { it.name },
                                                                album = album.title,
                                                                artworkUrl = song.thumbnail,
                                                                trackNumber = index + 1,
                                                                trackTotal = songs.size,
                                                                year = album.year,
                                                            ),
                                                        )
                                                    }
                                                }
                                                // non-album tracks land in a "Singles" folder
                                                page.sections.forEach { section ->
                                                    section.items.filterIsInstance<SongItem>().forEach { song ->
                                                        val onAlbum = song.id in queuedIds ||
                                                            (song.album?.id != null && song.album?.id in albums.keys)
                                                        if (!onAlbum) {
                                                            requests.add(
                                                                SongDownloadService.DownloadRequest(
                                                                    songId = song.id,
                                                                    title = song.title,
                                                                    artist = song.artists.joinToString { it.name },
                                                                    album = song.album?.name ?: "Singles",
                                                                    artworkUrl = song.thumbnail,
                                                                    folder = "Singles",
                                                                ),
                                                            )
                                                        }
                                                    }
                                                }
                                                if (requests.isNotEmpty()) {
                                                    SongDownloadService.start(context, requests)
                                                }
                                                queuedCount = requests.size
                                            }
                                        } catch (e: Exception) {
                                            Timber.tag("ArtistDownload").e(e, "artist download failed")
                                        } finally {
                                            busy = false
                                        }
                                    }
                                }
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }
                item(key = "header") {
                    val thumbnail = artistPage?.artist?.thumbnail?.takeIf { it.isNotBlank() }
                        ?: libraryArtist?.artist?.thumbnailUrl?.takeIf { it.isNotBlank() }
                    val artistName = artistPage?.artist?.title ?: libraryArtist?.artist?.name

                    var backgroundVideoUrl by remember { mutableStateOf<String?>(null) }
                    val canShuffle =
                        if (showLocal) librarySongs.isNotEmpty() && !isGuest else !isGuest && artistPage?.artist?.shuffleEndpoint != null
                    val isFollowed = libraryArtist?.artist?.bookmarkedAt != null

                    val isCurrentArtistPlaying = isPlaying && (
                        (artistName != null && mediaMetadata?.artists?.any { it.name == artistName } == true) ||
                        (artistName != null && mediaMetadata?.album?.title == artistName)
                    )

                    ArtistHero(
                        thumbnail = thumbnail,
                        artistName = artistName,
                        backgroundVideoUrl = backgroundVideoUrl,
                        showArtistBackgroundVideo = showArtistBackgroundVideo,
                        showArtistVideo = showArtistVideo,
                        artistVideoUrl = artistVideoUrl,
                        isFollowed = isFollowed,
                        canShuffle = canShuffle,
                        isPlaying = isCurrentArtistPlaying,
                        onPlayClick = {
                            if (isCurrentArtistPlaying) {
                                playerConnection.togglePlayPause()
                            } else {
                                onPlayAllClick()
                            }
                        },
                        onShuffle = {
                            if (showLocal) {
                                val shuffledSongs = librarySongs.shuffled()
                                if (shuffledSongs.isNotEmpty()) {
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = libraryArtist?.artist?.name ?: "Unknown Artist",
                                            items = shuffledSongs.map { it.toMediaItem() }
                                        )
                                    )
                                }
                            } else {
                                artistPage?.artist?.shuffleEndpoint?.let { shuffleEndpoint ->
                                    playerConnection.playQueue(YouTubeQueue(shuffleEndpoint))
                                }
                            }
                        },
                        onToggleFollow = {
                            database.query {
                                val artist = libraryArtist?.artist
                                if (artist != null) {
                                    update(artist.toggleLike())
                                } else {
                                    artistPage?.artist?.let {
                                        insert(
                                            app.slashw.music.db.entities.ArtistEntity(
                                                id = it.id,
                                                name = it.title,
                                                channelId = it.channelId,
                                                thumbnailUrl = it.thumbnail,
                                            ).toggleLike()
                                        )
                                    }
                                }
                            }
                        },
                        onPlayVideo = {
                            val watchEndpoint = artistVideoSong?.endpoint
                                ?: artistPage?.artist?.radioEndpoint
                            watchEndpoint?.let {
                                playerConnection.playQueue(YouTubeQueue(it))
                            }
                        },
                        headerOffset = headerOffset
                    )
                }

                if (showLocal) {
                    if (librarySongs.isNotEmpty()) {
                        item(key = "local_songs_title") {
                            NavigationTitle(
                                title = stringResource(R.string.songs),
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    navController.navigate("artist/${viewModel.artistId}/songs")
                                }
                            )
                        }

                        val filteredLibrarySongs = if (hideExplicit) {
                            librarySongs.filter { !it.song.explicit }
                        } else {
                            librarySongs
                        }
                        itemsIndexed(
                            items = filteredLibrarySongs,
                            key = { index, item -> "local_song_${item.id}_$index" }
                        ) { index, song ->
                            SongListItem(
                                song = song,
                                showInLibraryIcon = true,
                                isActive = song.id == mediaMetadata?.id,
                                isPlaying = isPlaying,
                                shape = listItemShape(index, filteredLibrarySongs.size),
                                trailingContent = {
                                    IconButton(
                                        onClick = {
                                            menuState.show {
                                                SongMenu(
                                                    originalSong = song,
                                                    navController = navController,
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.more_vert),
                                            contentDescription = null,
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (song.id == mediaMetadata?.id) {
                                                playerConnection.togglePlayPause()
                                            } else {
                                                playerConnection.playQueue(
                                                    ListQueue(
                                                        title = libraryArtist?.artist?.name ?: "Unknown Artist",
                                                        items = librarySongs.map { it.toMediaItem() },
                                                        startIndex = index
                                                    )
                                                )
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuState.show {
                                                SongMenu(
                                                    originalSong = song,
                                                    navController = navController,
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }

                    if (libraryAlbums.isNotEmpty()) {
                        item(key = "local_albums_title") {
                            NavigationTitle(
                                title = stringResource(R.string.albums),
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    navController.navigate("artist/${viewModel.artistId}/albums")
                                }
                            )
                        }

                        item(key = "local_albums_list") {
                            val filteredLibraryAlbums = if (hideExplicit) {
                                libraryAlbums.filter { !it.album.explicit }
                            } else {
                                libraryAlbums
                            }
                            LazyRow(
                                contentPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)
                                    .asPaddingValues(),
                            ) {
                                items(
                                    items = filteredLibraryAlbums,
                                    key = { "local_album_${it.id}_${filteredLibraryAlbums.indexOf(it)}" }
                                ) { album ->
                                    AlbumGridItem(
                                        album = album,
                                        isActive = mediaMetadata?.album?.id == album.id,
                                        isPlaying = isPlaying,
                                        coroutineScope = coroutineScope,
                                        modifier = Modifier
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("album/${album.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = album,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss
                                                        )
                                                    }
                                                }
                                            )
                                            .animateItem()
                                    )
                                }
                            }
                        }
                    }
                } else {
                    artistPage?.sections?.fastForEach { section ->
                        if (section.items.isNotEmpty()) {
                            item(key = "section_${section.title}") {
                                NavigationTitle(
                                    title = section.title,
                                    modifier = Modifier.animateItem(),
                                    onClick = section.moreEndpoint?.let {
                                        {
                                            navController.navigate(
                                                "artist/${viewModel.artistId}/items?browseId=${it.browseId}?params=${it.params}",
                                            )
                                        }
                                    } ?: { },
                                )
                            }
                        }

                        if ((section.items.firstOrNull() as? SongItem)?.album != null) {
                            itemsIndexed(
                                items = section.items.distinctBy { it.id },
                                key = { _, it -> "youtube_song_${it.id}" },
                            ) { index, song ->
                                YouTubeListItem(
                                    item = song as SongItem,
                                    isActive = mediaMetadata?.id == song.id,
                                    isPlaying = isPlaying,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = listItemShape(index, section.items.distinctBy { it.id }.size),
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                menuState.show {
                                                    YouTubeSongMenu(
                                                        song = song,
                                                        navController = navController,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = null,
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .combinedClickable(
                                            onClick = {
                                                if (song.id == mediaMetadata?.id) {
                                                    playerConnection.togglePlayPause()
                                                } else {
                                                    playerConnection.playQueue(
                                                        YouTubeQueue(
                                                            WatchEndpoint(videoId = song.id),
                                                            song.toMediaMetadata()
                                                        ),
                                                    )
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    YouTubeSongMenu(
                                                        song = song,
                                                        navController = navController,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        )
                                        .animateItem(),
                                )
                            }
                        } else {
                            item(key = "section_list_${section.title}") {
                                LazyRow(
                                    contentPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)
                                        .asPaddingValues(),
                                ) {
                                    items(
                                        items = section.items.distinctBy { it.id },
                                        key = { "youtube_album_${it.id}" },
                                    ) { item ->
                                        YouTubeGridItem(
                                            item = item,
                                            isActive = when (item) {
                                                is SongItem -> mediaMetadata?.id == item.id
                                                is AlbumItem -> mediaMetadata?.album?.id == item.id
                                                else -> false
                                            },
                                            isPlaying = isPlaying,
                                            coroutineScope = coroutineScope,
                                            thumbnailRatio = 1f,
                                            modifier = Modifier
                                                .combinedClickable(
                                                    onClick = {
                                                        when (item) {
                                                            is SongItem ->
                                                                playerConnection.playQueue(
                                                                    YouTubeQueue(
                                                                        WatchEndpoint(videoId = item.id),
                                                                        item.toMediaMetadata()
                                                                    ),
                                                                )

                                                            is AlbumItem -> navController.navigate("album/${item.id}")
                                                            is ArtistItem -> navController.navigate("artist/${item.id}")
                                                            is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                                                        }
                                                    },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        menuState.show {
                                                            when (item) {
                                                                is SongItem ->
                                                                    YouTubeSongMenu(
                                                                        song = item,
                                                                        navController = navController,
                                                                        onDismiss = menuState::dismiss,
                                                                    )

                                                                is AlbumItem ->
                                                                    YouTubeAlbumMenu(
                                                                        albumItem = item,
                                                                        navController = navController,
                                                                        onDismiss = menuState::dismiss,
                                                                    )

                                                                is ArtistItem ->
                                                                    YouTubeArtistMenu(
                                                                        artist = item,
                                                                        onDismiss = menuState::dismiss,
                                                                    )

                                                                is PlaylistItem ->
                                                                    YouTubePlaylistMenu(
                                                                        playlist = item,
                                                                        coroutineScope = coroutineScope,
                                                                        onDismiss = menuState::dismiss,
                                                                    )
                                                            }
                                                        }
                                                    },
                                                )
                                                .animateItem(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!showLocal && showArtistDescription && artistPage != null) {
                    val description = artistPage.description
                    val descriptionRuns = artistPage.descriptionRuns

                    if (!description.isNullOrEmpty() || !descriptionRuns.isNullOrEmpty()) {
                        item(key = "section_description") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Description",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )

                                ExpandableText(
                                    text = description.orEmpty(),
                                    runs = descriptionRuns?.map {
                                        LinkSegment(
                                            text = it.text,
                                            url = it.navigationEndpoint?.urlEndpoint?.url
                                        )
                                    },
                                    collapsedMaxLines = 3
                                )
                            }
                        }
                    }
                }
            }
        }

        val isScrollingUp = lazyListState.isScrollingUp()
        val showLocalFab = librarySongs.isNotEmpty() && libraryArtist?.artist?.isLocal != true

        HideOnScrollFAB(
            visible = showLocalFab,
            lazyListState = lazyListState,
            icon = if (showLocal) R.drawable.language else R.drawable.library_music,
            onClick = {
                showLocal = showLocal.not()
                if (!showLocal && artistPage == null) viewModel.fetchArtistsFromYTM()
            }
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
                .align(Alignment.BottomCenter)
        )
    }

    TopAppBar(
        title = { },
        navigationIcon = {
            TopBarBackButton(navController = navController)
        },
        actions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TopBarIconButton(
                    onClick = {
                        val shareUrl = artistPage?.artist?.shareLink
                            ?: "https://music.youtube.com/channel/${viewModel.artistId}"
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, shareUrl)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, null))
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ios_share),
                        contentDescription = stringResource(R.string.share),
                        modifier = Modifier.size(20.dp)
                    )
                }

                TopBarIconButton(
                    onClick = {
                        menuState.show {
                            if (showLocal) {
                                libraryArtist?.let { la ->
                                    app.slashw.music.ui.menu.ArtistMenu(
                                        originalArtist = la,
                                        coroutineScope = coroutineScope,
                                        onDismiss = menuState::dismiss
                                    )
                                }
                            } else {
                                artistPage?.artist?.let { artist ->
                                    YouTubeArtistMenu(
                                        artist = artist,
                                        onDismiss = menuState::dismiss
                                    )
                                }
                            }
                        }
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = stringResource(R.string.more_options),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    )
}
