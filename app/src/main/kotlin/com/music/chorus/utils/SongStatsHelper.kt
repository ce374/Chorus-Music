package app.slashw.music.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.music.innertube.YouTube
import com.music.innertube.models.SongStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-memory cache of per-song play/like counts (ReturnYouTubeDislike API).
 * Failures are cached as null so scrolling past a row never re-triggers
 * network spam.
 */
object SongStatsCache {
    private val cache = HashMap<String, SongStats?>()

    fun get(videoId: String): SongStats? = cache[videoId]

    fun has(videoId: String): Boolean = cache.containsKey(videoId)

    suspend fun fetch(videoId: String): SongStats? {
        if (cache.containsKey(videoId)) return cache[videoId]
        val result = withContext(Dispatchers.IO) {
            runCatching { YouTube.getSongStats(videoId).getOrNull() }.getOrNull()
        }
        synchronized(this) { cache[videoId] = result }
        return result
    }
}

@Composable
fun rememberSongStats(videoId: String?): SongStats? {
    var stats by remember(videoId) {
        mutableStateOf(videoId?.let { SongStatsCache.get(it) })
    }
    LaunchedEffect(videoId) {
        if (videoId != null && !SongStatsCache.has(videoId)) {
            stats = SongStatsCache.fetch(videoId)
        }
    }
    return stats
}

/** 1234567 -> "1.2M" */
fun formatCount(n: Long?): String = when {
    n == null -> ""
    n >= 1_000_000_000 -> trimZero("%.1f".format(n / 1_000_000_000.0)) + "B"
    n >= 1_000_000 -> trimZero("%.1f".format(n / 1_000_000.0)) + "M"
    n >= 1_000 -> trimZero("%.1f".format(n / 1_000.0)) + "K"
    else -> n.toString()
}

private fun trimZero(s: String): String = if (s.endsWith(".0")) s.dropLast(2) else s
