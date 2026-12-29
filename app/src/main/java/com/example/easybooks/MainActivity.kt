package com.example.easybooks

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.easybooks.data.AppSettings
import com.example.easybooks.data.LibraryTree
import com.example.easybooks.data.SettingsRepository
import com.example.easybooks.data.ThemeMode
import com.example.easybooks.ui.BookFlight
import com.example.easybooks.ui.BookFlightOverlay
import com.example.easybooks.ui.LocalBookFlight
import com.example.easybooks.ui.binding.BinderyActivity
import com.example.easybooks.ui.library.LibraryScreen
import com.example.easybooks.ui.library.LibraryViewModel
import com.example.easybooks.ui.reader.ReaderScreen
import com.example.easybooks.ui.reader.spread
import com.example.easybooks.ui.settings.SettingsActivity
import com.example.easybooks.ui.settings.ThemeToggleButton
import com.example.easybooks.ui.settings.UpdatePrompt
import com.example.easybooks.ui.theme.EasyBooksTheme
import com.example.easybooks.ui.theme.LocalDarkTheme
import com.example.easybooks.ui.theme.isDarkTheme
import com.example.easybooks.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        val settingsRepository = easyBooksApp.settings
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            // Kurz warten, bis die Einstellungen geladen sind, damit nichts flackert.
            val current = settings ?: return@setContent
            // Einmal pro Start nach Updates suchen, falls eingeschaltet.
            LaunchedEffect(current.updates) { easyBooksApp.updates.onSettingsLoaded(current.updates) }
            EasyBooksTheme(
                darkTheme = isDarkTheme(current.theme),
                agedPaper = current.agedPaper,
            ) {
                EasyBooksNavigation(libraryViewModel, current, settingsRepository)
                UpdatePrompt(easyBooksApp.updates)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** "Öffnen mit → Easy Books" aus einer anderen App. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { libraryViewModel.import(it, intoCurrentFolder = false) }
        }
    }
}

private object Routes {
    const val LIBRARY = "library"
    const val READER = "reader/{id}"
    fun reader(bookId: String) = "reader/" + Uri.encode(bookId)
}

@Composable
private fun EasyBooksNavigation(
    libraryViewModel: LibraryViewModel,
    settings: AppSettings,
    settingsRepository: SettingsRepository,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Die Einstellungen sind eine eigene Activity vor dem Schreibtisch (issue #43).
    val openSettings = { SettingsActivity.start(context) }
    // System-Dialog zur Wahl des Bibliotheksordners, startet in "Documents".
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) libraryViewModel.setLibraryFolder(uri)
    }
    val chooseLibraryFolder: () -> Unit = { treePicker.launch(LibraryTree.DOCUMENTS_HINT) }
    val darkTheme = LocalDarkTheme.current
    val toggleDark: () -> Unit = {
        scope.launch { settingsRepository.setTheme(if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK) }
    }

    LaunchedEffect(libraryViewModel) {
        libraryViewModel.openRequests.collect { bookId ->
            navController.navigate(Routes.reader(bookId)) {
                popUpTo(Routes.LIBRARY)
                launchSingleTop = true
            }
        }
    }

    // Beim Öffnen fliegt das Cover aus dem Regal auf den Lesetisch, beim Zurückgehen wieder hinein.
    // Nur im aufgeschlagenen Buch: Nur dort liegt es auf dem Tisch.
    val flight = remember { BookFlight() }
    val reducedMotion = rememberReducedMotion()
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBookFlight provides flight) {
            NavHost(
                navController = navController,
                startDestination = Routes.LIBRARY,
                // Zwischen Regal und Lesetisch (issue #63): Der Lesetisch blendet über dem Regal ein,
                // das bis zuletzt ganz stehen bleibt, und zurück über ihm aus. So scheint nie der
                // leere Fensterhintergrund durch, während das Buch fliegt.
                enterTransition = { fadeIn(tween(SCENE_FADE_MS, easing = FastOutSlowInEasing)) },
                exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { fadeOut(tween(SCENE_FADE_MS, easing = FastOutSlowInEasing)) },
            ) {
                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        vm = libraryViewModel,
                        onOpenBook = {
                            if (settings.spread && !reducedMotion) flight.takeOff(it, darkTheme)
                            navController.navigate(Routes.reader(it))
                        },
                        onChooseLibraryFolder = chooseLibraryFolder,
                        topBarActions = {
                            ThemeToggleButton(onToggle = toggleDark, sound = settings.pageTurnSound)
                            IconButton(onClick = openSettings) {
                                Icon(painterResource(R.drawable.ic_gear), contentDescription = stringResource(R.string.settings))
                            }
                        },
                    )
                }
                composable(
                    route = Routes.READER,
                    arguments = listOf(navArgument("id") { type = NavType.StringType }),
                ) { entry ->
                    val bookId = entry.arguments?.getString("id").orEmpty()
                    ReaderScreen(
                        bookId = bookId,
                        settings = settings,
                        onBack = { navController.popBackStack() },
                        onOpenBindery = { BinderyActivity.start(context, bookId) },
                        onToggleDark = toggleDark,
                        onLampLight = { scope.launch { settingsRepository.setLampLight(it) } },
                    )
                }
            }
        }
        BookFlightOverlay(flight)
    }
}

/** So lange blenden Regal und Lesetisch ineinander über (ms). */
private const val SCENE_FADE_MS = 500
