package com.example.easybooks.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.easybooks.R
import com.example.easybooks.data.Book
import com.example.easybooks.data.FolderPaths
import com.example.easybooks.ui.theme.DialogConfirmButton
import com.example.easybooks.ui.theme.DialogDismissButton
import com.example.easybooks.ui.theme.OrnateDialog
import com.example.easybooks.ui.theme.Plaque
import com.example.easybooks.ui.theme.PlaqueStyle
import com.example.easybooks.ui.theme.parchmentFieldColors

/** Eingabe eines Namens, z. B. für einen neuen Ordner. */
@Composable
internal fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OrnateDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = { DialogConfirmButton(confirmLabel, { onConfirm(text) }, enabled = text.isNotBlank()) },
        dismissButton = { DialogDismissButton(stringResource(R.string.cancel), onDismiss) },
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.name_label)) },
            singleLine = true,
            colors = parchmentFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
        )
    }
}

/** Rückfrage vor einer Aktion, die sich nicht rückgängig machen lässt. */
@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    OrnateDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = { DialogConfirmButton(confirmLabel, onConfirm) },
        dismissButton = { DialogDismissButton(stringResource(R.string.cancel), onDismiss) },
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Erklärt den Bibliotheksordner, bevor der System-Ordnerdialog öffnet. */
@Composable
internal fun LibraryFolderDialog(onChoose: () -> Unit, onDismiss: () -> Unit) {
    OrnateDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painterResource(R.drawable.ic_folder),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = stringResource(R.string.library_folder_title),
        confirmButton = {
            DialogConfirmButton(stringResource(R.string.choose_folder), {
                onDismiss()
                onChoose()
            })
        },
        dismissButton = { DialogDismissButton(stringResource(R.string.cancel), onDismiss) },
    ) {
        Text(stringResource(R.string.library_folder_text), style = MaterialTheme.typography.bodyLarge)
    }
}

/** Zielordner für ein Buch auswählen. */
@Composable
internal fun MoveBookDialog(
    book: Book,
    folders: List<String>,
    onMove: (String) -> Unit,
    onNewFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    OrnateDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.move_title),
        confirmButton = {
            Plaque(
                text = stringResource(R.string.new_folder),
                onClick = onNewFolder,
                style = PlaqueStyle.OUTLINE,
                small = true,
            )
        },
        dismissButton = { DialogDismissButton(stringResource(R.string.cancel), onDismiss) },
    ) {
        Text(
            book.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        LazyColumn(Modifier.heightIn(max = 360.dp)) {
            item {
                FolderRow(
                    label = stringResource(R.string.library_root),
                    depth = 0,
                    current = book.folder == FolderPaths.ROOT,
                    onClick = { onMove(FolderPaths.ROOT) },
                )
            }
            items(folders, key = { it }) { path ->
                FolderRow(
                    label = FolderPaths.name(path),
                    depth = FolderPaths.depth(path),
                    current = book.folder == path,
                    onClick = { onMove(path) },
                )
            }
        }
    }
}

@Composable
private fun FolderRow(label: String, depth: Int, current: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !current, onClick = onClick)
            .padding(start = (depth * 16).dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_folder),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = 12.dp)
                .weight(1f),
        )
        if (current) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.current_folder))
    }
}
