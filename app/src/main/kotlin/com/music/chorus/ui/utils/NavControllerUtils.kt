package app.slashw.music.ui.utils

import androidx.navigation.NavController
import app.slashw.music.ui.screens.Screens

fun NavController.backToMain() {
    val mainRoutes = Screens.MainScreens.map { it.route }
    val targetEntry = currentBackStack.value.lastOrNull { entry ->
        entry.destination.route in mainRoutes
    }

    if (targetEntry != null) {
        popBackStack(targetEntry.destination.id, inclusive = false)
    } else {
        navigate(Screens.Search.route) {
            popUpTo(graph.startDestinationId) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }
}
