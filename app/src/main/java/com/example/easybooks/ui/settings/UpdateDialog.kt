package com.example.easybooks.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.easybooks.R
import com.example.easybooks.ui.theme.ClipEdge
import com.example.easybooks.ui.theme.Clipboard
import com.example.easybooks.ui.theme.ClipboardHand
import com.example.easybooks.ui.theme.ClipboardTyped
import com.example.easybooks.ui.theme.EasyBooksType
import com.example.easybooks.ui.theme.Plaque
import com.example.easybooks.ui.theme.RibbonProgress
import com.example.easybooks.ui.theme.TypeInk
import com.example.easybooks.update.ReleaseInfo
import com.example.easybooks.update.UpdateManager
import com.example.easybooks.update.UpdateState
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Suche, Download und Installation einer neuen Version (Einstellungen → Updates), auf einem
 * Zettel am Klemmbrett wie beim Buchbinder: installierte und verfügbare Version mit Datum, Größe
 * des Downloads und die Neuheiten als Stichpunkte.
 */
@Composable
fun UpdateDialog(
    state: UpdateState,
    installedVersion: String,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val release = state.release()
    val offersInstall = state is UpdateState.Available || state is UpdateState.Ready || state is UpdateState.NeedsPermission
    val typed = ClipboardTyped
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Clipboard(
            modifier = Modifier
                .padding(horizontal = 22.dp, vertical = 24.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            clip = ClipEdge.TOP,
            spacing = 8,
        ) {
            Text(
                stringResource(if (release != null) R.string.update_title else R.string.update_failed_title).uppercase(),
                style = typed.copy(fontSize = 12.sp, letterSpacing = 1.6.sp),
                maxLines = 1,
            )
            Entry(stringResource(R.string.update_installed_label), installedVersion)
            if (release != null) {
                val version = release.version?.toString() ?: release.tag
                val date = publishedDate(release.published)
                Entry(
                    stringResource(R.string.update_available_label),
                    if (date != null) stringResource(R.string.update_available_value, version, date) else version,
                )
                if (release.apkSize > 0) Entry(stringResource(R.string.update_size_label), megabytes(release.apkSize))
            }
            when (state) {
                is UpdateState.Available -> Highlights(release?.highlights.orEmpty())
                else -> Text(message(state, release), style = typed.copy(fontSize = 12.sp, lineHeight = 17.sp))
            }
            if (state is UpdateState.Downloading) RibbonProgress(state.progress, Modifier.fillMaxWidth())
            if (state is UpdateState.Ready) {
                Text(stringResource(R.string.update_ready_hint), style = typed.copy(fontSize = 10.sp, lineHeight = 14.sp))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (offersInstall) {
                    TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = TypeInk)) {
                        Text(stringResource(R.string.update_later), style = EasyBooksType.plaqueSmall)
                    }
                }
                when {
                    state is UpdateState.NeedsPermission -> Plaque(stringResource(R.string.update_allow), onInstall, small = true)
                    offersInstall -> Plaque(stringResource(R.string.update_install), onInstall, small = true)
                    else -> Plaque(stringResource(R.string.done), onDismiss, small = true)
                }
            }
        }
    }
}

/** Eine Zeile auf dem Zettel: vorgedruckt die Beschriftung, daneben von Hand auf einer Linie. */
@Composable
private fun Entry(label: String, value: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            label.uppercase(),
            style = ClipboardTyped,
            maxLines = 1,
            modifier = Modifier
                .width(92.dp)
                .padding(bottom = 7.dp),
        )
        Text(
            value,
            style = ClipboardHand,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .drawBehind {
                    val y = size.height - 3.dp.toPx()
                    drawLine(RuleInk, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                },
        )
    }
}

/** Die Neuheiten, von Hand als Stichpunkte notiert; bei vielen lässt sich der Zettel rollen. */
@Composable
private fun Highlights(items: List<String>) {
    if (items.isEmpty()) return
    Column {
        Text(stringResource(R.string.update_new_label).uppercase(), style = ClipboardTyped)
        Column(
            Modifier
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState())
                .padding(top = 2.dp),
        ) {
            val hand = ClipboardHand.copy(fontSize = 18.sp, lineHeight = 22.sp)
            items.forEach { item ->
                Row {
                    Text("–", style = hand, modifier = Modifier.width(16.dp))
                    Text(item, style = hand, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun message(state: UpdateState, release: ReleaseInfo?): String {
    val version = release?.version?.toString() ?: release?.tag.orEmpty()
    return when (state) {
        UpdateState.Idle, UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date_short)
        is UpdateState.Available -> ""
        is UpdateState.Downloading -> stringResource(R.string.update_downloading, version)
        is UpdateState.Ready -> stringResource(R.string.update_ready, version)
        is UpdateState.NeedsPermission -> stringResource(R.string.update_permission)
        is UpdateState.Installing -> stringResource(R.string.update_installing, version)
        is UpdateState.Failed -> state.message
    }
}

/** Linien auf dem Vordruck. */
private val RuleInk = Color(0xFF7F8FB0)

/** Tag der Veröffentlichung, z. B. "17.12.2026", oder `null`, wenn GitHub keinen nennt. */
private fun publishedDate(iso: String): String? =
    runCatching {
        OffsetDateTime.parse(iso)
            .atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMAN))
    }.getOrNull()

/** Größe des Downloads, z. B. "15,3 MB". */
private fun megabytes(bytes: Long): String = String.format(Locale.GERMAN, "%.1f MB", bytes / 1_000_000.0)

private fun UpdateState.release(): ReleaseInfo? = when (this) {
    is UpdateState.Available -> release
    is UpdateState.Downloading -> release
    is UpdateState.Ready -> release
    is UpdateState.NeedsPermission -> release
    is UpdateState.Installing -> release
    else -> null
}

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
