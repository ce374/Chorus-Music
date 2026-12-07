package app.slashw.music.playback

import android.content.Context
import app.slashw.music.playback.SongDownloadService.DownloadRequest

/**
 * Compatibility shim: menu items call this; the real work happens in
 * [SongDownloadService] which downloads tagged files into the SAF folder or
 * the public Music library.
 */
object AudioExportService {
    fun start(
        context: Context,
        songId: String,
        songTitle: String,
        songArtist: String,
        songAlbum: String,
        artworkUrl: String = "",
        targetDirectoryUri: String = "",
    ) {
        SongDownloadService.start(
            context,
            listOf(
                DownloadRequest(
                    songId = songId,
                    title = songTitle,
                    artist = songArtist,
                    album = songAlbum,
                    artworkUrl = artworkUrl,
                ),
            ),
        )
    }
}
