package app.slashw.music.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import app.slashw.music.LocalPlayerConnection
import app.slashw.music.R
import app.slashw.music.extensions.metadata
import app.slashw.music.models.MediaMetadata
import app.slashw.music.playback.SongDownloadService
import app.slashw.music.ui.component.ChorusSlider
import app.slashw.music.ui.component.Lyrics
import app.slashw.music.utils.formatCount
import app.slashw.music.utils.rememberSongStats
import kotlin.math.roundToInt

/**
 * Text-first, symmetrical full-screen player: no icon chrome, plain text
 * controls evenly distributed, play/like counts for the current song,
 * queue and lyrics views, sleep timer.
 */
@Composable
fun SimplePlayer(
    onDismiss: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current

    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val queueWindows by playerConnection.queueWindows.collectAsState()
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsState()

    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var sliderPosition by remember { mutableStateOf<Float?>(null) }
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var sleepTimerValue by remember { mutableFloatStateOf(30f) }

    val positionState = remember { mutableStateOf(0L) }
    val stats = rememberSongStats(mediaMetadata?.id)

    LaunchedEffect(isPlaying, mediaMetadata) {
        while (isActive) {
            position = playerConnection.player.currentPosition.coerceAtLeast(0L)
            duration = playerConnection.player.duration.takeIf {
                it != C.TIME_UNSET && it > 0
            } ?: (mediaMetadata?.duration?.times(1000L) ?: 0L)
            positionState.value = position
            delay(if (isPlaying) 500L else 1000L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                        bottom = WindowInsets.navigationBars.asPaddingValues()
                            .calculateBottomPadding(),
                    ),
            ) {
                // symmetric top bar: view switchers, equal widths
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    TextButtonLabel(
                        label = "\u25BE",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    TextButtonLabel(
                        label = "LYRICS",
                        active = showLyrics,
                        onClick = {
                            showLyrics = !showLyrics
                            if (showLyrics) showQueue = false
                        },
                        modifier = Modifier.weight(2f),
                    )
                    TextButtonLabel(
                        label = "QUEUE",
                        active = showQueue,
                        onClick = {
                            showQueue = !showQueue
                            if (showQueue) showLyrics = false
                        },
                        modifier = Modifier.weight(2f),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                if (showQueue) {
                    QueueList(
                        queueWindows = queueWindows,
                        currentWindowIndex = currentWindowIndex,
                        onSeek = { index ->
                            playerConnection.player.seekTo(index, 0L)
                            playerConnection.player.prepare()
                            playerConnection.player.play()
                        },
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (showLyrics) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                Lyrics(
                                    sliderPositionProvider = { positionState.value },
                                    modifier = Modifier.fillMaxSize(),
                                    showLyrics = true,
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(16.dp))
                            AsyncImage(
                                model = mediaMetadata?.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(modifier = Modifier.height(28.dp))
                        }

                        // centered title block
                        Text(
                            text = mediaMetadata?.title ?: "",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = mediaMetadata?.artists?.joinToString { it.name } ?: "",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        // plays / likes for the current song
                        val statsLine = buildString {
                            stats?.plays?.let { append("\u25B6 ${formatCount(it)} plays") }
                            stats?.likes?.let {
                                if (isNotEmpty()) append("  \u00B7  ")
                                append("\u2665 ${formatCount(it)} likes")
                            }
                        }
                        if (statsLine.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = statsLine,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                letterSpacing = 0.5.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))

                        // seek bar with symmetric times
                        ChorusSlider(
                            value = sliderPosition
                                ?: (if (duration > 0) position.toFloat() / duration else 0f),
                            onValueChange = { sliderPosition = it },
                            onValueChangeFinished = {
                                sliderPosition?.let {
                                    playerConnection.seekTo((it * duration).toLong())
                                }
                                sliderPosition = null
                            },
                            valueRange = 0f..1f,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatTime(position),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatTime(duration),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))

                        // transport: 5 equal text controls, fully symmetrical
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TextButtonLabel(
                                label = "SHUF",
                                active = shuffleModeEnabled,
                                onClick = {
                                    playerConnection.player.shuffleModeEnabled =
                                        !playerConnection.player.shuffleModeEnabled
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TextButtonLabel(
                                label = "PREV",
                                onClick = { playerConnection.player.seekToPreviousMediaItem() },
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { playerConnection.togglePlayPause() }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (isPlaying) "PAUSE" else "PLAY",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                )
                            }
                            TextButtonLabel(
                                label = "NEXT",
                                onClick = { playerConnection.player.seekToNextMediaItem() },
                                modifier = Modifier.weight(1f),
                            )
                            TextButtonLabel(
                                label = when (playerConnection.player.repeatMode) {
                                    2 -> "RPT 1"
                                    1 -> "RPT"
                                    else -> "RPT"
                                },
                                active = playerConnection.player.repeatMode != 0,
                                onClick = {
                                    playerConnection.player.repeatMode =
                                        (playerConnection.player.repeatMode + 1) % 3
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))

                        // actions: 3 equal text controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val liked = currentSong?.song?.liked ?: mediaMetadata?.liked ?: false
                            TextButtonLabel(
                                label = if (liked) "\u2665 LIKED" else "\u2661 LIKE",
                                active = liked,
                                onClick = { playerConnection.toggleLike() },
                                modifier = Modifier.weight(1f),
                            )
                            TextButtonLabel(
                                label = "DOWNLOAD",
                                onClick = {
                                    mediaMetadata?.let { m ->
                                        SongDownloadService.start(
                                            context,
                                            listOf(
                                                SongDownloadService.DownloadRequest(
                                                    songId = m.id,
                                                    title = m.title,
                                                    artist = m.artists.joinToString { it.name },
                                                    album = m.album?.title ?: m.title,
                                                    artworkUrl = m.thumbnailUrl ?: "",
                                                ),
                                            ),
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TextButtonLabel(
                                label = "SLEEP",
                                onClick = { showSleepTimerDialog = true },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    // sleep timer
    val sleepTimer = playerConnection.service.sleepTimer
    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { Text(stringResource(R.string.sleep_timer)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSleepTimerDialog = false
                        sleepTimer.start(sleepTimerValue.roundToInt())
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSleepTimerDialog = false
                        sleepTimer.clear()
                    },
                ) {
                    Text(stringResource(R.string.stop_sleep_timer))
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.minute,
                            sleepTimerValue.roundToInt(),
                            sleepTimerValue.roundToInt(),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    ChorusSlider(
                        value = sleepTimerValue,
                        onValueChange = { sleepTimerValue = it },
                        valueRange = 5f..120f,
                        steps = (120 - 5) / 5 - 1,
                    )
                }
            },
        )
    }
}

/** Plain text button: uppercase, letter-spaced, no Material chrome. */
@Composable
private fun TextButtonLabel(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 1.2.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun QueueList(
    queueWindows: List<androidx.media3.common.Timeline.Window>,
    currentWindowIndex: Int,
    onSeek: (Int) -> Unit,
) {
    if (queueWindows.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.queue))
        }
        return
    }
    LazyColumn(
        state = rememberLazyListState(
            initialFirstVisibleItemIndex = (currentWindowIndex - 2).coerceAtLeast(0),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxSize(),
    ) {
        itemsIndexed(queueWindows) { index, window ->
            val metadata = window.mediaItem?.metadata as? MediaMetadata
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeek(index) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = metadata?.title
                        ?: window.mediaItem?.mediaMetadata?.title?.toString() ?: "",
                    color = if (index == currentWindowIndex) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontSize = 15.sp,
                    fontWeight = if (index == currentWindowIndex) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Medium
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metadata?.artists?.joinToString { it.name } ?: "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%d:%02d".format(m, s)
}
