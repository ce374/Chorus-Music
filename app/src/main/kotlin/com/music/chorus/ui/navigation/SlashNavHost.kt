package app.slashw.music.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.slashw.music.ui.screens.AlbumScreen
import app.slashw.music.ui.screens.Screens
import app.slashw.music.ui.screens.artist.ArtistAlbumsScreen
import app.slashw.music.ui.screens.artist.ArtistItemsScreen
import app.slashw.music.ui.screens.artist.ArtistScreen
import app.slashw.music.ui.screens.artist.ArtistSongsScreen
import app.slashw.music.ui.screens.library.LibraryScreen
import app.slashw.music.ui.screens.playlist.LocalPlaylistScreen
import app.slashw.music.ui.screens.playlist.OnlinePlaylistScreen
import app.slashw.music.ui.screens.search.OnlineSearchResult
import app.slashw.music.ui.screens.search.SearchScreen
import app.slashw.music.ui.screens.settings.SettingsScreen
import app.slashw.music.ui.screens.settings.StorageSettings

@androidx.compose.runtime.Composable
fun SlashNavHost(
    navController: NavHostController,
    snackbarHostState: SnackbarHostState,
) {
    val scrollBehavior = TopAppBarScrollBehaviorHelper.create()
    NavHost(
        navController = navController,
        startDestination = Screens.Search.route,
        enterTransition = {
            fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 4 }
        },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = {
            fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 4 }
        },
    ) {
        composable(Screens.Search.route) {
            SearchScreen(navController = navController)
        }

        composable(Screens.Library.route) {
            LibraryScreen(navController)
        }

        composable(
            route = "search/{query}",
            arguments = listOf(
                navArgument("query") {
                    type = NavType.StringType
                },
            ),
        ) {
            OnlineSearchResult(navController)
        }

        composable(
            route = "album/{albumId}",
            arguments = listOf(
                navArgument("albumId") {
                    type = NavType.StringType
                },
            ),
        ) {
            AlbumScreen(navController, scrollBehavior)
        }

        composable(
            route = "artist/{artistId}",
            arguments = listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
            ),
        ) {
            ArtistScreen(navController, scrollBehavior)
        }

        composable(
            route = "artist/{artistId}/songs",
            arguments = listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
            ),
        ) {
            ArtistSongsScreen(navController, scrollBehavior)
        }

        composable(
            route = "artist/{artistId}/albums",
            arguments = listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
            ),
        ) {
            ArtistAlbumsScreen(navController, scrollBehavior)
        }

        composable(
            route = "artist/{artistId}/items?browseId={browseId}?params={params}",
            arguments = listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
                navArgument("browseId") {
                    type = NavType.StringType
                    nullable = true
                },
                navArgument("params") {
                    type = NavType.StringType
                    nullable = true
                },
            ),
        ) {
            ArtistItemsScreen(navController, scrollBehavior)
        }

        composable(
            route = "online_playlist/{playlistId}",
            arguments = listOf(
                navArgument("playlistId") {
                    type = NavType.StringType
                },
            ),
        ) {
            OnlinePlaylistScreen(navController, scrollBehavior)
        }

        composable(
            route = "local_playlist/{playlistId}",
            arguments = listOf(
                navArgument("playlistId") {
                    type = NavType.StringType
                },
            ),
        ) {
            LocalPlaylistScreen(navController, scrollBehavior)
        }

        composable("settings") {
            SettingsScreen(navController)
        }

        composable("settings/storage") {
            StorageSettings(navController)
        }
    }
}

private object TopAppBarScrollBehaviorHelper {
    fun create(): TopAppBarScrollBehavior =
        androidx.compose.material3.TopAppBarDefaults.pinnedScrollBehavior()
}
