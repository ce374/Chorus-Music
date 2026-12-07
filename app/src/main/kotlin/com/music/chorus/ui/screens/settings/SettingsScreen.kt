package app.slashw.music.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import app.slashw.music.R
import app.slashw.music.constants.DarkModeKey
import app.slashw.music.constants.PureBlackKey
import app.slashw.music.ui.component.ListPreference
import app.slashw.music.ui.component.PreferenceEntry
import app.slashw.music.ui.component.SwitchPreference
import app.slashw.music.utils.rememberEnumPreference
import app.slashw.music.utils.rememberPreference

enum class DarkMode {
    AUTO,
    ON,
    OFF,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            val (darkMode, onDarkModeChange) = rememberEnumPreference(
                DarkModeKey,
                defaultValue = DarkMode.AUTO,
            )
            ListPreference(
                title = { Text(stringResource(R.string.dark_mode)) },
                icon = { Icon(Icons.Outlined.DarkMode, contentDescription = null) },
                selectedValue = darkMode,
                values = listOf(DarkMode.AUTO, DarkMode.ON, DarkMode.OFF),
                valueText = {
                    when (it) {
                        DarkMode.AUTO -> stringResource(R.string.follow_system)
                        DarkMode.ON -> stringResource(R.string.on)
                        DarkMode.OFF -> stringResource(R.string.off)
                    }
                },
                onValueSelected = onDarkModeChange,
            )

            val (pureBlack, onPureBlackChange) = rememberPreference(
                PureBlackKey,
                defaultValue = true,
            )
            SwitchPreference(
                title = { Text(stringResource(R.string.pure_black)) },
                checked = pureBlack,
                onCheckedChange = onPureBlackChange,
            )

            PreferenceEntry(
                title = { Text(stringResource(R.string.storage)) },
                icon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                onClick = { navController.navigate("settings/storage") },
            )
        }
    }
}
