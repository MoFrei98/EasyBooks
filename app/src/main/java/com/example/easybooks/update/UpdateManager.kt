package com.example.easybooks.update

import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Ob und wie Easy Books nach neuen Versionen auf GitHub sucht. Voreingestellt: aus. */
enum class UpdateMode {
    /** Keine Netzwerkzugriffe. Suchen nur über "Jetzt suchen" in den Einstellungen. */
    OFF,

    /** Beim Start suchen und eine neue Version anbieten. */
    NOTIFY,

    /** Beim Start suchen, herunterladen und installieren, sobald die App im Hintergrund ist. */
    AUTO,
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState

    /** Neue Version gefunden, noch nicht geladen. */
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState

    /** Geladen und geprüft, wartet auf die Installation. */
    data class Ready(val release: ReleaseInfo, val apk: File) : UpdateState

    /** Easy Books darf noch keine Apps installieren. */
    data class NeedsPermission(val release: ReleaseInfo, val apk: File) : UpdateState

    /** Android hat die Installation übernommen (fragt evtl. nach oder beendet gleich die App). */
    data class Installing(val release: ReleaseInfo) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Sucht auf GitHub nach neuen Versionen von Easy Books, lädt sie und installiert sie.
 *
 * Ohne Zutun des Nutzers passiert nur etwas, wenn [UpdateMode] nicht [UpdateMode.OFF] ist; dann
 * wird einmal pro App-Start gesucht. Bei [UpdateMode.AUTO] wird die neue Version gleich geladen
 * und installiert, sobald die App in den Hintergrund geht, damit sie nicht mitten im Lesen
 * neu startet. Braucht Android dafür eine Bestätigung, fragt die App vorher im Vordergrund.
 */
class UpdateManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val github: GitHubReleases = GitHubReleases(),
    private val installer: ApkInstaller = ApkInstaller(context),
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Ob der Dialog zum aktuellen Zustand gezeigt werden soll ("Später" blendet ihn aus). */
    private val _dialogVisible = MutableStateFlow(false)
    val dialogVisible: StateFlow<Boolean> = _dialogVisible.asStateFlow()

    val installedVersion: String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

    private var mode = UpdateMode.OFF
    private var checkedOnStart = false
    private var foreground = false
    private var job: Job? = null
    private var pendingConfirmation: Intent? = null

    private val updateDir get() = File(context.cacheDir, "updates")

    /** Einmal pro App-Start, sobald die Einstellungen geladen sind. */
    fun onSettingsLoaded(mode: UpdateMode) {
        this.mode = mode
        if (checkedOnStart) return
        checkedOnStart = true
        cleanUp()
        if (mode != UpdateMode.OFF) check(manual = false)
    }

    /** "Jetzt suchen" in den Einstellungen: sucht immer und zeigt das Ergebnis. */
    fun checkNow() = check(manual = true)

    fun setForeground(visible: Boolean) {
        foreground = visible
        if (visible) {
            pendingConfirmation?.let { confirm ->
                pendingConfirmation = null
                context.startActivity(confirm)
            }
            // Zurück aus den Systemeinstellungen: Jetzt darf Easy Books vielleicht installieren.
            (_state.value as? UpdateState.NeedsPermission)?.let { if (installer.canInstall()) install(it.release, it.apk) }
        } else {
            val ready = _state.value as? UpdateState.Ready
            if (ready != null && mode == UpdateMode.AUTO && installer.canInstallSilently()) install(ready.release, ready.apk)
        }
    }

    /** "Installieren" im Dialog. */
    fun installNow() {
        when (val current = _state.value) {
            is UpdateState.Available -> download(current.release, installAfterwards = true)
            is UpdateState.Ready -> install(current.release, current.apk)
            is UpdateState.NeedsPermission ->
                if (installer.canInstall()) install(current.release, current.apk) else context.startActivity(installer.permissionIntent())
            else -> Unit
        }
    }

    fun dismissDialog() {
        _dialogVisible.value = false
        if (_state.value is UpdateState.Failed || _state.value == UpdateState.UpToDate) _state.value = UpdateState.Idle
    }

    internal fun onConfirmationNeeded(confirm: Intent) {
        if (foreground) context.startActivity(confirm) else pendingConfirmation = confirm
    }

    internal fun onInstallAborted() {
        // Abgebrochen: Die geladene Datei bleibt, beim nächsten Mal geht es ohne Download weiter.
        val release = (_state.value as? UpdateState.Installing)?.release
        val apk = release?.let { apkFile(it) }
        _state.value = if (release != null && apk?.exists() == true) UpdateState.Ready(release, apk) else UpdateState.Idle
        _dialogVisible.value = false
    }

    internal fun onInstallFailed(message: String?) {
        Log.w(TAG, "Installation fehlgeschlagen: $message")
        fail("Die Installation ist fehlgeschlagen." + (message?.let { " ($it)" } ?: ""), show = true)
    }

    private fun check(manual: Boolean) {
        if (job?.isActive == true) return
        val installed = AppVersion.parse(installedVersion) ?: return fail("Unbekannte App-Version", manual)
        job = scope.launch {
            _state.value = UpdateState.Checking
            if (manual) _dialogVisible.value = true
            val newest = try {
                ReleaseSelector.newest(github.releases(), installed)
            } catch (e: Exception) {
                Log.w(TAG, "Suche fehlgeschlagen", e)
                return@launch fail("GitHub ist nicht erreichbar. Besteht eine Internetverbindung?", manual)
            }
            Log.i(TAG, "Installiert $installed, neuestes Update: ${newest?.tag ?: "keins"}")
            when {
                newest == null -> {
                    _state.value = UpdateState.UpToDate
                    if (!manual) _dialogVisible.value = false
                }
                !manual && mode == UpdateMode.AUTO -> download(newest, installAfterwards = false)
                else -> {
                    _state.value = UpdateState.Available(newest)
                    _dialogVisible.value = true
                }
            }
        }
    }

    private fun download(release: ReleaseInfo, installAfterwards: Boolean) {
        val url = release.apkUrl ?: return
        val target = apkFile(release)
        scope.launch {
            try {
                // Schon geladen? Nur wenn die Größe stimmt (das Release könnte ersetzt worden sein).
                if (!target.exists() || (release.apkSize > 0 && target.length() != release.apkSize)) {
                    _state.value = UpdateState.Downloading(release, 0f)
                    github.download(url, target) { _state.value = UpdateState.Downloading(release, it) }
                }
                installer.verify(target)
            } catch (e: Exception) {
                Log.w(TAG, "Download fehlgeschlagen", e)
                target.delete()
                return@launch fail(e.message ?: "Der Download ist fehlgeschlagen.", show = installAfterwards || _dialogVisible.value)
            }
            _state.value = UpdateState.Ready(release, target)
            Log.i(TAG, "${release.tag} geladen, still installierbar: ${installer.canInstallSilently()}")
            when {
                installAfterwards -> install(release, target)
                // Automatisch: still im Hintergrund installieren, wenn Android das erlaubt …
                installer.canInstallSilently() -> if (!foreground) install(release, target)
                // … sonst einmal fragen.
                else -> _dialogVisible.value = true
            }
        }
    }

    private fun install(release: ReleaseInfo, apk: File) {
        if (!installer.canInstall()) {
            _state.value = UpdateState.NeedsPermission(release, apk)
            _dialogVisible.value = true
            return
        }
        _state.value = UpdateState.Installing(release)
        Log.i(TAG, "Installiere ${release.tag}")
        scope.launch {
            try {
                installer.install(apk)
            } catch (e: Exception) {
                Log.w(TAG, "Installation fehlgeschlagen", e)
                fail("Die Installation ist fehlgeschlagen.", show = true)
            }
        }
    }

    private fun fail(message: String, show: Boolean) {
        _state.value = UpdateState.Failed(message)
        _dialogVisible.value = show
    }

    private fun apkFile(release: ReleaseInfo) =
        File(updateDir, "EasyBooks-" + release.tag.replace(Regex("[^0-9A-Za-z._-]"), "_") + ".apk")

    /** Alte Downloads entfernen (z. B. nach einem erfolgreichen Update). */
    private fun cleanUp() {
        val installed = AppVersion.parse(installedVersion) ?: return
        updateDir.listFiles()?.forEach { file ->
            val version = AppVersion.parse(file.name.removePrefix("EasyBooks-").removeSuffix(".apk").removeSuffix(".part"))
            if (version == null || version <= installed || file.name.endsWith(".part")) file.delete()
        }
    }

    private companion object {
        const val TAG = "EasyBooksUpdate"
    }
}
