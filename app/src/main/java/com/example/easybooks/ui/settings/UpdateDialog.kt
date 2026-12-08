package com.example.easybooks.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.easybooks.R
import com.example.easybooks.update.ReleaseInfo
import com.example.easybooks.update.UpdateManager
import com.example.easybooks.update.UpdateState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.easybooks.ui.theme.DialogConfirmButton
import com.example.easybooks.ui.theme.DialogDismissButton
import com.example.easybooks.ui.theme.OrnateDialog
import com.example.easybooks.ui.theme.RibbonProgress

/** Suche, Download und Installation einer neuen Version (Einstellungen → Updates). */
@Composable
fun UpdateDialog(
    state: UpdateState,
    installedVersion: String,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val release = state.release()
    val offersInstall = state is UpdateState.Available || state is UpdateState.Ready || state is UpdateState.NeedsPermission
    OrnateDialog(
        onDismissRequest = onDismiss,
        title = stringResource(if (release != null) R.string.update_title else R.string.update_failed_title),
        confirmButton = {
            when {
                state is UpdateState.NeedsPermission -> DialogConfirmButton(stringResource(R.string.update_allow), onInstall)
                offersInstall -> DialogConfirmButton(stringResource(R.string.update_install), onInstall)
                else -> DialogConfirmButton(stringResource(R.string.done), onDismiss)
            }
        },
        dismissButton = if (offersInstall) {
            { DialogDismissButton(stringResource(R.string.update_later), onDismiss) }
        } else null,
    ) {
        val version = release?.version?.toString() ?: release?.tag.orEmpty()
        val text = when (state) {
            UpdateState.Idle, UpdateState.Checking -> stringResource(R.string.update_checking)
            UpdateState.UpToDate -> stringResource(R.string.update_up_to_date, installedVersion)
            is UpdateState.Available -> stringResource(R.string.update_available, version, installedVersion)
            is UpdateState.Downloading -> stringResource(R.string.update_downloading, version)
            is UpdateState.Ready -> stringResource(R.string.update_ready, version)
            is UpdateState.NeedsPermission -> stringResource(R.string.update_permission)
            is UpdateState.Installing -> stringResource(R.string.update_installing, version)
            is UpdateState.Failed -> state.message
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
        when (state) {
            is UpdateState.Downloading -> {
                Spacer(Modifier.height(14.dp))
                RibbonProgress(state.progress, Modifier.fillMaxWidth())
            }
            is UpdateState.Ready -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.update_ready_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is UpdateState.Available -> ReleaseNotes(state.release)
            else -> Unit
        }
    }
}

@Composable
private fun ReleaseNotes(release: ReleaseInfo) {
    val notes = plainNotes(release.notes)
    if (notes.isBlank()) return
    Spacer(Modifier.height(12.dp))
    Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
        Text(notes, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun UpdateState.release(): ReleaseInfo? = when (this) {
    is UpdateState.Available -> release
    is UpdateState.Downloading -> release
    is UpdateState.Ready -> release
    is UpdateState.NeedsPermission -> release
    is UpdateState.Installing -> release
    else -> null
}

/** Release-Notizen ohne Markdown-Zeichen; Links werden zu ihrem Text. */
internal fun plainNotes(markdown: String): String =
    markdown
        .replace("\r\n", "\n")
        .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")
        .replace(Regex("""(?m)^[ \t]{0,3}(#{1,6}|>)[ \t]?"""), "")
        .replace(Regex("""(?m)^[ \t]*[-*][ \t]+"""), "• ")
        .replace("**", "")
        .replace("`", "")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

/** Zeigt den Update-Dialog, solange die Update-Suche etwas mitzuteilen hat (Bibliothek, Reader, Einstellungen). */
@Composable
fun UpdatePrompt(updates: UpdateManager) {
    val state by updates.state.collectAsStateWithLifecycle()
    val visible by updates.dialogVisible.collectAsStateWithLifecycle()
    if (visible && state != UpdateState.Idle) {
        UpdateDialog(
            state = state,
            installedVersion = updates.installedVersion,
            onInstall = updates::installNow,
            onDismiss = updates::dismissDialog,
        )
    }
}
