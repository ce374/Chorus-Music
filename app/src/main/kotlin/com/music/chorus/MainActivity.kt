package app.slashw.music

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import app.slashw.music.constants.DarkModeKey
import app.slashw.music.constants.PureBlackKey
import app.slashw.music.constants.StopMusicOnTaskClearKey
import app.slashw.music.db.MusicDatabase
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import app.slashw.music.models.toMediaMetadata
import app.slashw.music.playback.DownloadUtil
import app.slashw.music.playback.MusicService.MusicBinder
import app.slashw.music.playback.MusicService
import app.slashw.music.playback.PlayerConnection
import app.slashw.music.playback.queues.YouTubeQueue
import app.slashw.music.ui.component.BottomSheetMenu
import app.slashw.music.ui.component.BottomSheetPage
import app.slashw.music.ui.component.LocalBottomSheetPageState
import app.slashw.music.ui.component.LocalMenuState
import app.slashw.music.ui.navigation.SlashNavHost
import app.slashw.music.ui.player.SimpleMiniPlayer
import app.slashw.music.ui.player.SimplePlayer
import app.slashw.music.ui.screens.settings.DarkMode
import app.slashw.music.ui.theme.chorusmusicTheme
import app.slashw.music.utils.SyncUtils
import app.slashw.music.utils.dataStore
import app.slashw.music.utils.get
import app.slashw.music.utils.rememberEnumPreference
import app.slashw.music.utils.rememberPreference
import app.slashw.music.utils.reportException
import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.net.URLEncoder
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var downloadUtil: DownloadUtil

    @Inject
    lateinit var syncUtils: SyncUtils

    private lateinit var navController: NavHostController
    private var pendingIntent: Intent? = null

    private var playerConnection by mutableStateOf<PlayerConnection?>(null)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service is MusicBinder) {
                try {
                    playerConnection =
                        PlayerConnection(this@MainActivity, service, database, lifecycleScope)
                } catch (e: Exception) {
                    Timber.tag("MainActivity").e(e, "Failed to create PlayerConnection")
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playerConnection?.dispose()
            playerConnection = null
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onStart() {
        super.onStart()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        bindService(
            Intent(this, MusicService::class.java),
            serviceConnection,
            BIND_AUTO_CREATE,
        )
    }

    override fun onStop() {
        unbindService(serviceConnection)
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && dataStore.get(StopMusicOnTaskClearKey, true)) {
            try {
                stopService(Intent(this, MusicService::class.java))
            } catch (e: Exception) {
                Timber.e(e, "Failed to stop MusicService on onDestroy")
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (::navController.isInitialized) {
            handleDeepLinkIntent(intent, navController)
        } else {
            pendingIntent = intent
        }
    }

    override fun startForegroundService(service: Intent): android.content.ComponentName? {
        return try {
            super.startForegroundService(service)
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is android.app.ForegroundServiceStartNotAllowedException
            ) {
                Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in MainActivity")
                null
            } else {
                throw e
            }
        }
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            slashApp(
                playerConnection = playerConnection,
                database = database,
                downloadUtil = downloadUtil,
                syncUtils = syncUtils,
            )
        }
    }

    @Composable
    private fun slashApp(
        playerConnection: PlayerConnection?,
        database: MusicDatabase,
        downloadUtil: DownloadUtil,
        syncUtils: SyncUtils,
    ) {
        val darkThemeEnum by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
        val isSystemInDarkTheme = isSystemInDarkTheme()
        val useDarkTheme = remember(darkThemeEnum, isSystemInDarkTheme) {
            if (darkThemeEnum == DarkMode.AUTO) isSystemInDarkTheme else darkThemeEnum == DarkMode.ON
        }
        val pureBlack by rememberPreference(PureBlackKey, defaultValue = true)

        LaunchedEffect(useDarkTheme) {
            setSystemBarAppearance(useDarkTheme)
        }

        val snackbarHostState = remember { SnackbarHostState() }
        val navController = rememberNavController()
        this.navController = navController

        var showPlayer by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(navController) {
            pendingIntent?.let {
                handleDeepLinkIntent(it, navController)
                pendingIntent = null
            }
            handleDeepLinkIntent(intent, navController)
        }

        CompositionLocalProvider(
            LocalPlayerConnection provides playerConnection,
            LocalDatabase provides database,
            LocalDownloadUtil provides downloadUtil,
            LocalSyncUtils provides syncUtils,
            LocalIsPlayerExpanded provides showPlayer,
            LocalPlayerAwareWindowInsets provides WindowInsets(0, 0, 0, 0),
        ) {
            chorusmusicTheme(
                darkTheme = useDarkTheme,
                pureBlack = if (useDarkTheme) pureBlack else false,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                    ) { _ ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            SlashNavHost(
                                navController = navController,
                                snackbarHostState = snackbarHostState,
                            )

                            SimpleMiniPlayer(
                                onOpenPlayer = { showPlayer = true },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }

                    if (showPlayer) {
                        SimplePlayer(onDismiss = { showPlayer = false })
                    }

                    BottomSheetMenu(
                        state = LocalMenuState.current,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )

                    BottomSheetPage(
                        state = LocalBottomSheetPageState.current,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }

    private fun setSystemBarAppearance(isDark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    private fun handleDeepLinkIntent(intent: Intent, navController: NavHostController) {
        var uri = intent.data
        if (uri == null) {
            val extraText = intent.extras?.getString(Intent.EXTRA_TEXT)
            if (extraText != null) {
                val urlRegex = "(https?://[^\\s]+)".toRegex()
                val match = urlRegex.find(extraText)
                if (match != null) {
                    uri = match.value.toUri()
                }
            }
        }
        if (uri == null) return

        intent.data = null
        intent.removeExtra(Intent.EXTRA_TEXT)
        val coroutineScope = lifecycleScope

        when (val path = uri.pathSegments.firstOrNull()) {
            "playlist" -> uri.getQueryParameter("list")?.let { playlistId ->
                if (playlistId.startsWith("OLAK5uy_")) {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.albumSongs(playlistId).onSuccess { songs ->
                            songs.firstOrNull()?.album?.id?.let { browseId ->
                                withContext(Dispatchers.Main) {
                                    navController.navigate("album/$browseId")
                                }
                            }
                        }.onFailure { reportException(it) }
                    }
                } else {
                    navController.navigate("online_playlist/$playlistId")
                }
            }

            "browse" -> uri.lastPathSegment?.let { browseId ->
                navController.navigate("album/$browseId")
            }

            "channel", "c" -> uri.lastPathSegment?.let { artistId ->
                navController.navigate("artist/$artistId")
            }

            "search" -> {
                uri.getQueryParameter("q")?.let {
                    navController.navigate("search/${URLEncoder.encode(it, "UTF-8")}")
                }
            }

            else -> {
                val videoId = when {
                    uri.getQueryParameter("v") != null -> uri.getQueryParameter("v")
                    uri.host == "youtu.be" || uri.host == "music.youtube.com" ->
                        uri.pathSegments.firstOrNull()

                    else -> null
                }

                val playlistId = uri.getQueryParameter("list")

                if (videoId != null) {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.queue(listOf(videoId), playlistId).onSuccess { queue ->
                            withContext(Dispatchers.Main) {
                                var attempts = 0
                                while (playerConnection == null && attempts < 20) {
                                    delay(100)
                                    attempts++
                                }
                                playerConnection?.playQueue(
                                    YouTubeQueue(
                                        WatchEndpoint(
                                            videoId = queue.firstOrNull()?.id,
                                            playlistId = playlistId,
                                        ),
                                        queue.firstOrNull()?.toMediaMetadata(),
                                    ),
                                )
                            }
                        }.onFailure { reportException(it) }
                    }
                } else if (playlistId != null) {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.queue(null, playlistId).onSuccess { queue ->
                            val firstItem = queue.firstOrNull()
                            withContext(Dispatchers.Main) {
                                var attempts = 0
                                while (playerConnection == null && attempts < 20) {
                                    delay(100)
                                    attempts++
                                }
                                playerConnection?.playQueue(
                                    YouTubeQueue(
                                        WatchEndpoint(
                                            videoId = firstItem?.id,
                                            playlistId = playlistId,
                                        ),
                                        firstItem?.toMediaMetadata(),
                                    ),
                                )
                            }
                        }.onFailure { reportException(it) }
                    }
                }
            }
        }
    }
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }

val LocalPlayerConnection =
    staticCompositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }

val LocalPlayerAwareWindowInsets =
    compositionLocalOf<WindowInsets> { error("No WindowInsets provided") }

val LocalDownloadUtil =
    staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }

val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }

val LocalIsPlayerExpanded = compositionLocalOf { false }
