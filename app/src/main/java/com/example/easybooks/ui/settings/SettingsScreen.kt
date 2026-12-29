package com.example.easybooks.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.easybooks.R
import com.example.easybooks.data.AppSettings
import com.example.easybooks.data.ReadingView
import com.example.easybooks.data.ThemeMode
import com.example.easybooks.data.ZoomMode
import com.example.easybooks.ui.theme.EasyBooksType
import com.example.easybooks.ui.theme.LeatherTopBar
import com.example.easybooks.ui.theme.Palette
import com.example.easybooks.ui.theme.ParchmentCard
import com.example.easybooks.ui.theme.Plaque
import com.example.easybooks.ui.theme.PlaqueStyle
import com.example.easybooks.ui.theme.Scene
import com.example.easybooks.ui.theme.SceneBackdrop
import com.example.easybooks.ui.theme.Scenes
import com.example.easybooks.ui.theme.SegmentedPlaques
import com.example.easybooks.ui.theme.brassSwitchColors
import com.example.easybooks.update.UpdateMode

/**
 * Einstellungen als eigener Bildschirm: Man steht vor einem Schreibtisch in der Bibliothek,
 * die Abschnitte liegen als Pergamentkarten davor (issue #43).
 *
 * @param folderBusy Der neue Bibliotheksordner wird gerade eingelesen.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    installedVersion: String,
    folderBusy: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onPageSizeChange: (ZoomMode) -> Unit,
    onViewChange: (ReadingView) -> Unit,
    onAtmosphericLightChange: (Boolean) -> Unit,
    onPageTurnSoundChange: (Boolean) -> Unit,
    onChooseLibraryFolder: () -> Unit,
    onUpdatesChange: (UpdateMode) -> Unit,
    onCheckUpdates: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenHeight = maxHeight
        SceneBackdrop(Scene.STUDY)
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            topBar = {
                LeatherTopBar(
                    title = { Text(stringResource(R.string.settings), style = EasyBooksType.screenTitle) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            // Oben bleibt der Blick auf Regale und Tischkante frei; die Karten liegen auf der
            // Schreibunterlage und beginnen knapp unter der Kante (siehe Scenes.STUDY_EDGE).
            val firstCard = (screenHeight * Scenes.STUDY_EDGE + 34.dp - padding.calculateTopPadding()).coerceAtLeast(16.dp)
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, top = firstCard, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                LibraryFolderCard(settings, folderBusy, onChooseLibraryFolder)

                ParchmentCard(title = stringResource(R.string.settings_theme)) {
                    SegmentedPlaques(
                        options = listOf(
                            ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                            ThemeMode.LIGHT to stringResource(R.string.theme_light),
                            ThemeMode.DARK to stringResource(R.string.theme_dark),
                        ),
                        selected = settings.theme,
                        onSelect = onThemeChange,
                    )
                }

                ParchmentCard(title = stringResource(R.string.settings_view)) {
                    SegmentedPlaques(
                        options = listOf(
                            ReadingView.SLIDESHOW to stringResource(R.string.view_slideshow),
                            ReadingView.OLD_BOOK to stringResource(R.string.view_old_book),
                        ),
                        selected = settings.view,
                        onSelect = onViewChange,
                    )
                    Hint(
                        stringResource(
                            if (settings.view == ReadingView.OLD_BOOK) R.string.view_old_book_hint else R.string.view_slideshow_hint
                        )
                    )
                    // Nur über dem aufgeschlagenen Buch hängt eine Lampe (issue #69).
                    if (settings.view == ReadingView.OLD_BOOK) {
                        Spacer(Modifier.height(12.dp))
                        SwitchRow(
                            label = stringResource(R.string.atmospheric_light),
                            hint = stringResource(
                                if (settings.atmosphericLight) R.string.atmospheric_light_hint else R.string.atmospheric_light_off_hint
                            ),
                            checked = settings.atmosphericLight,
                            onCheckedChange = onAtmosphericLightChange,
                        )
                    }
                }

                ParchmentCard(title = stringResource(R.string.settings_page_size)) {
                    SegmentedPlaques(
                        options = listOf(
                            ZoomMode.WIDE to stringResource(R.string.zoom_wide),
                            ZoomMode.NORMAL to stringResource(R.string.zoom_normal),
                            ZoomMode.CLOSE to stringResource(R.string.zoom_close),
                        ),
                        selected = settings.pageSize,
                        onSelect = onPageSizeChange,
                    )
                    Hint(
                        stringResource(
                            when (settings.pageSize) {
                                ZoomMode.WIDE -> R.string.zoom_wide_hint
                                ZoomMode.NORMAL -> R.string.zoom_normal_hint
                                ZoomMode.CLOSE -> R.string.zoom_close_hint
                            }
                        )
                    )
                }

                ParchmentCard {
                    SwitchRow(
                        label = stringResource(R.string.page_turn_sound),
                        hint = stringResource(R.string.page_turn_sound_hint),
                        checked = settings.pageTurnSound,
                        onCheckedChange = onPageTurnSoundChange,
                    )
                }

                UpdatesCard(settings, installedVersion, onUpdatesChange, onCheckUpdates)
            }
        }
    }
}

@Composable
private fun LibraryFolderCard(settings: AppSettings, busy: Boolean, onChoose: () -> Unit) {
    ParchmentCard(title = stringResource(R.string.settings_library)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    settings.libraryLabel ?: stringResource(R.string.library_folder_none),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Hint(stringResource(R.string.library_folder_hint))
            }
            Plaque(
                text = stringResource(if (settings.libraryTree != null) R.string.change else R.string.choose),
                onClick = onChoose,
                enabled = !busy,
                style = PlaqueStyle.OUTLINE,
                small = true,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        if (busy) {
            LinearProgressIndicator(
                color = Palette.Brass,
                trackColor = Palette.Brass.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun UpdatesCard(
    settings: AppSettings,
    installedVersion: String,
    onUpdatesChange: (UpdateMode) -> Unit,
    onCheckUpdates: () -> Unit,
) {
    ParchmentCard(title = stringResource(R.string.settings_updates)) {
        val notify = settings.updates == UpdateMode.NOTIFY
        SwitchRow(
            label = stringResource(R.string.updates_notify),
            hint = stringResource(if (notify) R.string.updates_notify_hint else R.string.updates_off_hint),
            checked = notify,
            onCheckedChange = { onUpdatesChange(if (it) UpdateMode.NOTIFY else UpdateMode.OFF) },
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Text(
                stringResource(R.string.updates_installed, installedVersion),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Plaque(
                text = stringResource(R.string.updates_check_now),
                onClick = onCheckUpdates,
                style = PlaqueStyle.OUTLINE,
                small = true,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun SwitchRow(label: String, hint: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch)
            .padding(vertical = 2.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Hint(hint)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = brassSwitchColors(),
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}
