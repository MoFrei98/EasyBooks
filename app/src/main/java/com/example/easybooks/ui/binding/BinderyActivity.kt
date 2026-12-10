package com.example.easybooks.ui.binding

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.easybooks.data.Binding
import com.example.easybooks.data.Book
import com.example.easybooks.easyBooksApp
import com.example.easybooks.ui.theme.EasyBooksTheme
import com.example.easybooks.ui.theme.isDarkTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Die Buchbinderei (issue #58): Hier bekommt ein Buch seinen Einband (Leder, Titelbild,
 * Schriften, Prägungen) und seine Angaben (Titel, Autor, Jahr). Ersetzt den Dialog
 * "Details bearbeiten". Gespeichert wird beim Verlassen.
 */
class BinderyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = easyBooksApp
        val uuid = intent.getStringExtra(EXTRA_BOOK)
        if (uuid == null) {
            finish()
            return
        }
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val book by produceState<Book?>(null, uuid) {
                value = app.library.get(uuid)
                // Das Buch ist inzwischen verschwunden (z. B. vom Abgleich mit dem Bibliotheksordner).
                if (value == null) finish()
            }
            // Kurz warten, bis die Einstellungen geladen sind, damit nichts flackert.
            val current = settings ?: return@setContent
            EasyBooksTheme(
                darkTheme = isDarkTheme(current.theme),
                agedPaper = current.agedPaper,
                // Unten steht der Werktisch: helle Symbole in der Navigationsleiste.
                darkBackdrop = true,
            ) {
                BinderyScreen(
                    book = book,
                    coverFile = book?.let(app.library::coverFile),
                    onSave = { binding, details -> save(uuid, binding, details) },
                    onBack = ::finish,
                )
            }
        }
    }

    /**
     * Speichert Einband und Angaben im Hintergrund der App, damit es auch fertig wird, wenn die
     * Activity gerade geschlossen wird. Der Mutex hält die Reihenfolge mehrerer Speicherungen ein.
     */
    private fun save(uuid: String, binding: Binding?, details: BookDetails?) {
        val app = easyBooksApp
        app.appScope.launch {
            saving.withLock {
                if (binding != null) app.library.updateBinding(uuid, binding)
                if (details != null) {
                    app.library.updateDetails(uuid, details.title, details.firstName, details.lastName, details.year)
                }
            }
        }
    }

    companion object {
        private const val EXTRA_BOOK = "book"
        private val saving = Mutex()

        fun start(context: Context, uuid: String) {
            context.startActivity(Intent(context, BinderyActivity::class.java).putExtra(EXTRA_BOOK, uuid))
        }
    }
}
