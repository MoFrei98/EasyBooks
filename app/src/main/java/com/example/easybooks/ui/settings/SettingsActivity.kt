package com.example.easybooks.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.easybooks.EasyBooksApp
import com.example.easybooks.R
import com.example.easybooks.data.AppSettings
import com.example.easybooks.data.LibraryException
import com.example.easybooks.data.LibraryTree
import com.example.easybooks.easyBooksApp
import com.example.easybooks.ui.theme.EasyBooksTheme
import com.example.easybooks.ui.theme.isDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** Die Einstellungen als eigene Activity (issue #43). */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = easyBooksApp
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            // Kurz warten, bis die Einstellungen geladen sind, damit nichts flackert.
            val current = settings ?: return@setContent
            EasyBooksTheme(
                darkTheme = isDarkTheme(current.theme),
                agedPaper = current.agedPaper,
                // Unten stehen Schreibtisch und Teppich: helle Symbole in der Navigationsleiste.
                darkBackdrop = true,
            ) {
                Settings(app, current, onBack = ::finish)
                UpdatePrompt(app.updates)
            }
        }
    }

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, SettingsActivity::class.java))
        }
    }
}

@Composable
private fun Settings(app: EasyBooksApp, settings: AppSettings, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var folderBusy by remember { mutableStateOf(false) }
    // System-Dialog zur Wahl des Bibliotheksordners, startet in "Documents". Eingelesen wird
    // in der App weiter, auch wenn man die Einstellungen gleich wieder verlässt.
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val job = app.appScope.async { app.library.setLibraryFolder(uri) }
        folderBusy = true
        scope.launch {
            val message = try {
                context.getString(if (job.await()) R.string.info_library_folder_set else R.string.error_library_unreadable)
            } catch (e: CancellationException) {
                throw e
            } catch (e: LibraryException) {
                e.message ?: context.getString(R.string.error_library_unreadable)
            } catch (e: Exception) {
                context.getString(R.string.error_unknown)
            } finally {
                folderBusy = false
            }
            snackbar.showSnackbar(message)
        }
    }
    val repo = app.settings
    SettingsScreen(
        settings = settings,
        installedVersion = app.updates.installedVersion,
        folderBusy = folderBusy,
        snackbar = snackbar,
        onBack = onBack,
        onThemeChange = { scope.launch { repo.setTheme(it) } },
        onPageSizeChange = { scope.launch { repo.setPageSize(it) } },
        onViewChange = { scope.launch { repo.setView(it) } },
        onAtmosphericLightChange = { scope.launch { repo.setAtmosphericLight(it) } },
        onPageTurnSoundChange = { scope.launch { repo.setPageTurnSound(it) } },
        onChooseLibraryFolder = { treePicker.launch(LibraryTree.DOCUMENTS_HINT) },
        onUpdatesChange = { scope.launch { repo.setUpdates(it) } },
        onCheckUpdates = app.updates::checkNow,
    )
}
