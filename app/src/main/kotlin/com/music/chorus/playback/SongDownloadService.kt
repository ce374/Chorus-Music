package app.slashw.music.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.documentfile.provider.DocumentFile
import com.music.innertube.YouTube
import app.slashw.music.MainActivity
import app.slashw.music.R
import app.slashw.music.constants.AudioQuality
import app.slashw.music.constants.ExportDirectoryUriKey
import app.slashw.music.constants.ExportedSongIdsKey
import app.slashw.music.constants.ExportingSongIdsKey
import app.slashw.music.utils.Mp4TagWriter
import app.slashw.music.utils.YTPlayerUtils
import app.slashw.music.utils.dataStore
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Downloads songs as real tagged audio files (.m4a with embedded title /
 * artist / album / track / year / cover art) into the user's chosen SAF
 * folder, or the public Music library when no folder was picked.
 * Processes a queue sequentially and shows progress notifications.
 */
class SongDownloadService : Service() {

    @Serializable
    data class DownloadRequest(
        val songId: String,
        val title: String,
        val artist: String,
        val album: String,
        val artworkUrl: String = "",
        val trackNumber: Int? = null,
        val trackTotal: Int? = null,
        val year: Int? = null,
        /** Folder override (e.g. playlist name); defaults to the album name. */
        val folder: String? = null,
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient()
    private val queue = ArrayDeque<DownloadRequest>()
    private val lock = Any()
    private val running = AtomicBoolean(false)
    private val json = Json { ignoreUnknownKeys = true }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val payload = intent?.getStringExtra(EXTRA_REQUESTS)
        if (payload != null) {
            val items = runCatching {
                json.decodeFromString(ListSerializer(DownloadRequest.serializer()), payload)
            }.getOrDefault(emptyList())
            synchronized(lock) { queue.addAll(items) }
            startForeground(NOTIFICATION_ID, buildNotification(0, queue.size, "", 0))
            if (running.compareAndSet(false, true)) {
                serviceScope.launch { processQueue() }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun processQueue() {
        var failed = 0
        var done = 0
        var total: Int
        while (true) {
            val req = synchronized(lock) {
                if (queue.isEmpty()) null else queue.removeFirst()
            } ?: break
            total = done + synchronized(lock) { queue.size } + 1
            updateNotification(done, total, req.title, 0)
            try {
                downloadOne(req)
            } catch (e: Exception) {
                failed++
                Timber.e(e, "Download failed for ${req.songId}: ${e.message}")
            }
            done++
            updateNotification(done, total, req.title, 100)
        }
        running.set(false)
        if (failed > 0) {
            notifyResult(getString(R.string.download_failed_count, failed))
        } else {
            notifyResult(getString(R.string.download_complete))
        }
        stopSelf()
    }

    private suspend fun downloadOne(req: DownloadRequest) {
        addExportingSongId(req.songId)
        val tempAudio = File.createTempFile("dl_", ".m4a", cacheDir)
        try {
            val connectivityManager = getSystemService<ConnectivityManager>()
                ?: error("No connectivity manager")
            val playbackData = YTPlayerUtils.playerResponseForPlayback(
                videoId = req.songId,
                audioQuality = AudioQuality.AAC,
                connectivityManager = connectivityManager,
            ).getOrThrow()

            val isMp4 = playbackData.format.mimeType.startsWith("audio/mp4")
            val ext = if (isMp4) "m4a" else "webm"
            val mime = if (isMp4) "audio/mp4" else "audio/webm"

            downloadStream(playbackData, tempAudio)
            val cover = downloadCover(req.artworkUrl)
            val year = req.year ?: fetchSongYear(req.songId)

            val bytes = tempAudio.readBytes()
            val tagged = if (isMp4) {
                Mp4TagWriter.tag(
                    bytes,
                    Mp4TagWriter.Tags(
                        title = req.title,
                        artist = req.artist,
                        album = req.album,
                        year = year,
                        trackNumber = req.trackNumber,
                        trackTotal = req.trackTotal,
                        coverJpeg = cover,
                    ),
                )
            } else {
                bytes
            }

            writeFile(req, tagged, ext, mime)
            addExportedSongId(req.songId)
        } finally {
            tempAudio.delete()
            removeExportingSongId(req.songId)
        }
    }

    private fun downloadStream(
        playbackData: YTPlayerUtils.PlaybackData,
        destFile: File,
    ) {
        val totalLength = playbackData.format.contentLength ?: 10_000_000L
        val rangedUrl = if ("?" in playbackData.streamUrl) {
            "${playbackData.streamUrl}&range=0-$totalLength"
        } else {
            "${playbackData.streamUrl}?range=0-$totalLength"
        }
        val request = Request.Builder().url(rangedUrl).build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Stream request failed with ${response.code}")
            val body = response.body
            body.byteStream().use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        require(destFile.length() > 0) { "Empty audio file" }
    }

    private fun downloadCover(artworkUrl: String): ByteArray? {
        if (artworkUrl.isBlank()) return null
        return runCatching {
            httpClient.newCall(Request.Builder().url(artworkUrl).build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body.bytes()
            }
        }.getOrNull()
    }

    private fun fetchSongYear(songId: String): Int? =
        runCatching {
            runBlocking {
                YouTube.getMediaInfo(songId)
                    .getOrNull()
                    ?.uploadDate
                    ?.let { Regex("(19|20)\\d{2}").find(it)?.value?.toIntOrNull() }
            }
        }.getOrNull()

    private fun writeFile(req: DownloadRequest, bytes: ByteArray, ext: String, mime: String) {
        val safeName = sanitize("${req.artist} - ${req.title}")
        val fileName = "$safeName.$ext"
        // each album gets its own subfolder named after the album
        // (or the explicit folder override, e.g. playlist / singles)
        val albumFolder = sanitize(req.folder ?: req.album).takeIf { it.isNotBlank() && it != "_" }
        val exportDir = getExportDirectory()
        if (exportDir != null) {
            val root = DocumentFile.fromTreeUri(this, exportDir)
                ?: error("Export directory unavailable")
            val dir = if (albumFolder != null) {
                root.findFile(albumFolder) ?: root.createDirectory(albumFolder)
                    ?: error("Unable to create album folder")
            } else {
                root
            }
            val file = dir.createFile(mime, fileName) ?: error("Unable to create output file")
            contentResolver.openOutputStream(file.uri, "w")!!.use { it.write(bytes) }
        } else {
            // default: public Music/WSL/<Album> folder via MediaStore, visible to all players
            val relativePath = Environment.DIRECTORY_MUSIC + "/WSL" +
                (albumFolder?.let { "/$it" } ?: "")
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val collection =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
            val uri = contentResolver.insert(collection, values) ?: error("MediaStore insert failed")
            contentResolver.openOutputStream(uri, "w")!!.use { it.write(bytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
            }
        }
    }

    private fun getExportDirectory(): Uri? = runCatching {
        runBlocking {
            val prefs = dataStore.data.first()
            prefs[ExportDirectoryUriKey]?.let(Uri::parse)
        }
    }.getOrNull()

    // ---- notifications ----

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.download_channel_name)
        }
        getSystemService<NotificationManager>()?.createNotificationChannel(channel)
    }

    private val contentIntent: PendingIntent by lazy {
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildNotification(done: Int, total: Int, title: String, progress: Int) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.download)
            .setContentTitle(getString(R.string.downloading_songs, done, total))
            .setContentText(title)
            .setProgress(100, progress, progress <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()

    private fun updateNotification(done: Int, total: Int, title: String, progress: Int) {
        getSystemService<NotificationManager>()?.notify(
            NOTIFICATION_ID,
            buildNotification(done, total, title, progress),
        )
    }

    private fun notifyResult(text: String) {
        getSystemService<NotificationManager>()?.notify(
            NOTIFICATION_ID + 1,
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.download)
                .setContentTitle(text)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build(),
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    // ---- exported-id bookkeeping (drives "Exported" labels in menus) ----

    private suspend fun addExportedSongId(songId: String) {
        dataStore.edit { preferences ->
            val current = preferences[ExportedSongIdsKey].orEmpty()
                .split(',').map { it.trim() }.filter { it.isNotBlank() }
            preferences[ExportedSongIdsKey] =
                (listOf(songId) + current.filterNot { it == songId }).take(1000).joinToString(",")
        }
    }

    private suspend fun addExportingSongId(songId: String) {
        dataStore.edit { preferences ->
            val current = preferences[ExportingSongIdsKey].orEmpty()
                .split(',').map { it.trim() }.filter { it.isNotBlank() }
            preferences[ExportingSongIdsKey] =
                (listOf(songId) + current.filterNot { it == songId }).take(1000).joinToString(",")
        }
    }

    private suspend fun removeExportingSongId(songId: String) {
        dataStore.edit { preferences ->
            val current = preferences[ExportingSongIdsKey].orEmpty()
                .split(',').map { it.trim() }.filter { it.isNotBlank() }
            preferences[ExportingSongIdsKey] = current.filterNot { it == songId }.joinToString(",")
        }
    }

    companion object {
        private const val CHANNEL_ID = "song_download"
        private const val NOTIFICATION_ID = 42
        private const val EXTRA_REQUESTS = "extra_requests"

        fun start(context: Context, requests: List<DownloadRequest>) {
            if (requests.isEmpty()) return
            val json = Json { ignoreUnknownKeys = true }
            val payload = json.encodeToString(
                ListSerializer(DownloadRequest.serializer()),
                requests,
            )
            val intent = Intent(context, SongDownloadService::class.java).apply {
                putExtra(EXTRA_REQUESTS, payload)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                Timber.e(e, "Failed to start download service")
            }
        }

        private fun sanitize(name: String): String =
            name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "song_${System.currentTimeMillis()}" }
    }
}
