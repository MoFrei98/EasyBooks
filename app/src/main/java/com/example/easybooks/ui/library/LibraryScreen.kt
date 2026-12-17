package com.example.easybooks.ui.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.easybooks.ui.LocalBookFlight
import com.example.easybooks.R
import com.example.easybooks.data.Book
import com.example.easybooks.data.BookFilter
import com.example.easybooks.data.FolderPaths
import com.example.easybooks.data.LibrarySort
import com.example.easybooks.data.ReadState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import com.example.easybooks.ui.theme.EasyBooksType
import com.example.easybooks.ui.theme.Fleur
import com.example.easybooks.ui.theme.FlourishDivider
import com.example.easybooks.ui.binding.BinderyActivity
import com.example.easybooks.ui.theme.inBookFont
import com.example.easybooks.ui.theme.LeatherTopBar
import com.example.easybooks.ui.theme.LocalDarkTheme
import com.example.easybooks.ui.theme.Palette
import com.example.easybooks.ui.theme.Plaque
import com.example.easybooks.ui.theme.PlaqueStyle
import com.example.easybooks.ui.theme.RibbonProgress
import com.example.easybooks.ui.theme.Scene
import com.example.easybooks.ui.theme.SceneBackdrop
import com.example.easybooks.ui.theme.ShelfSign
import com.example.easybooks.ui.theme.onWall
import com.example.easybooks.ui.theme.AddBookSign
import com.example.easybooks.ui.theme.LocalDecorated
import com.example.easybooks.ui.theme.Textures
import java.io.File

/** Offene Dialoge der Bibliothek. */
private sealed interface LibraryDialog {
    data object ChooseLibraryFolder : LibraryDialog
    data class CreateFolder(val moveInto: Book? = null) : LibraryDialog
    data class RenameFolder(val path: String) : LibraryDialog
    data class DeleteFolder(val path: String) : LibraryDialog
    data class MoveBook(val book: Book) : LibraryDialog
    data class RemoveBook(val book: Book) : LibraryDialog
    data class DeleteBook(val book: Book) : LibraryDialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    onOpenBook: (String) -> Unit,
    onChooseLibraryFolder: () -> Unit,
    topBarActions: @Composable () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }
    val pickPdf: () -> Unit = { picker.launch(arrayOf("application/pdf")) }

    var dialog by remember { mutableStateOf<LibraryDialog?>(null) }
    val wall = rememberSaveable(saver = WallScroll.Saver) { WallScroll() }
    val ui = state
    val inFolder = ui != null && ui.path.isNotEmpty()
    val searchOpen = ui?.query != null
    BackHandler(enabled = inFolder) { vm.navigateUp() }
    // Später deklariert = hat Vorrang: zuerst die Suche schließen, dann eine Ebene hoch.
    BackHandler(enabled = searchOpen) { vm.closeSearch() }

    Box(Modifier.fillMaxSize()) {
        // Hinter der Bibliothek steht eine Bücherwand, leicht unscharf (issue #43). Beim Scrollen
        // gleitet sie langsamer mit, als stünde sie hinter den Büchern.
        SceneBackdrop(Scene.LIBRARY, scroll = { wall.offset })
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                if (searchOpen) {
                    SearchTopBar(
                        query = ui?.query.orEmpty(),
                        onQueryChange = vm::setQuery,
                        onClose = vm::closeSearch,
                    )
                } else LeatherTopBar(
                    title = {
                        Column {
                            Text(
                                if (inFolder) FolderPaths.name(ui!!.path) else stringResource(R.string.library_title),
                                style = EasyBooksType.screenTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (inFolder && FolderPaths.depth(ui!!.path) > 1) {
                                Text(
                                    FolderPaths.parent(ui.path).replace("/", " › "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Palette.BrassLight.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        if (inFolder) {
                            IconButton(onClick = { vm.navigateUp() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = vm::openSearch) {
                            Icon(painterResource(R.drawable.ic_spectacles), contentDescription = stringResource(R.string.search))
                        }
                        topBarActions()
                        LibraryMenu(
                            sort = ui?.sort ?: LibrarySort.RECENT,
                            hasLibraryFolder = ui?.hasLibraryFolder == true,
                            onNewFolder = {
                                dialog = if (ui?.hasLibraryFolder == true) LibraryDialog.CreateFolder()
                                else LibraryDialog.ChooseLibraryFolder
                            },
                            onSort = vm::setSort,
                            onRefresh = vm::refresh,
                        )
                    },
                )
            },
            floatingActionButton = {
                if (ui != null && !searchOpen && (ui.totalBooks > 0 || ui.folders.isNotEmpty() || inFolder)) {
                    // Alte Bücherei: ein gegossenes Bronzeschild mit Plus und Buch.
                    if (LocalDecorated.current) {
                        AddBookSign(contentDescription = stringResource(R.string.add_pdf), onClick = pickPdf)
                    } else {
                        Plaque(
                            text = stringResource(R.string.add_pdf),
                            onClick = pickPdf,
                            icon = Icons.Filled.Add,
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                Column(Modifier.fillMaxSize()) {
                    if (ui != null && ui.totalBooks > 0) {
                        FilterChips(filter = ui.filter, onFilter = vm::setFilter)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when {
                            ui == null -> Unit
                            ui.books.isEmpty() && ui.folders.isEmpty() -> when {
                                ui.searching -> NoResults(
                                    text = stringResource(R.string.no_results, ui.query.orEmpty().trim()),
                                )
                                ui.filter != BookFilter.ALL && ui.totalBooks > 0 -> NoResults(
                                    text = stringResource(R.string.no_filter_results),
                                    action = stringResource(R.string.reset_filter),
                                    onAction = { vm.setFilter(BookFilter.ALL) },
                                )
                                else -> EmptyState(
                                    inFolder = inFolder,
                                    hasLibraryFolder = ui.hasLibraryFolder,
                                    onAdd = pickPdf,
                                    onChooseLibraryFolder = { dialog = LibraryDialog.ChooseLibraryFolder },
                                )
                            }
                            else -> LibraryGrid(
                                ui = ui,
                                vm = vm,
                                wall = wall,
                                onOpenBook = onOpenBook,
                                onDialog = { dialog = it },
                            )
                        }
                    }
                }
                if (busy) {
                    LinearProgressIndicator(
                        color = Palette.Brass,
                        trackColor = Palette.Brass.copy(alpha = 0.2f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                    )
                }
            }
        }
    }

    val close = { dialog = null }
    when (val d = dialog) {
        null -> Unit
        LibraryDialog.ChooseLibraryFolder -> LibraryFolderDialog(onChoose = onChooseLibraryFolder, onDismiss = close)
        is LibraryDialog.CreateFolder -> NameDialog(
            title = stringResource(R.string.new_folder),
            initial = "",
            confirmLabel = stringResource(R.string.create),
            onConfirm = { name ->
                vm.createFolder(name, moveInto = d.moveInto)
                close()
            },
            onDismiss = close,
        )
        is LibraryDialog.RenameFolder -> NameDialog(
            title = stringResource(R.string.rename_folder),
            initial = FolderPaths.name(d.path),
            confirmLabel = stringResource(R.string.save),
            onConfirm = { name ->
                vm.renameFolder(d.path, name)
                close()
            },
            onDismiss = close,
        )
        is LibraryDialog.DeleteFolder -> ConfirmDialog(
            title = stringResource(R.string.delete_folder_title),
            text = stringResource(R.string.delete_folder_text, FolderPaths.name(d.path)),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                vm.deleteFolder(d.path)
                close()
            },
            onDismiss = close,
        )
        is LibraryDialog.MoveBook -> MoveBookDialog(
            book = d.book,
            folders = ui?.allFolders.orEmpty(),
            onMove = { path ->
                vm.moveBook(d.book, path)
                close()
            },
            onNewFolder = { dialog = LibraryDialog.CreateFolder(moveInto = d.book) },
            onDismiss = close,
        )
        is LibraryDialog.RemoveBook -> ConfirmDialog(
            title = stringResource(R.string.remove_title),
            text = stringResource(R.string.remove_text, d.book.title),
            confirmLabel = stringResource(R.string.remove),
            onConfirm = {
                vm.remove(d.book)
                close()
            },
            onDismiss = close,
        )
        is LibraryDialog.DeleteBook -> ConfirmDialog(
            title = stringResource(R.string.delete_book_title),
            text = stringResource(R.string.delete_book_text, d.book.title),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                vm.deleteBook(d.book)
                close()
            },
            onDismiss = close,
        )
    }
}

@Composable
private fun LibraryGrid(
    ui: LibraryUiState,
    vm: LibraryViewModel,
    wall: WallScroll,
    onOpenBook: (String) -> Unit,
    onDialog: (LibraryDialog) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val context = LocalContext.current
    // Ganz oben steht die Bücherwand wieder wie am Anfang.
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0 }
            .collect { top -> if (top) wall.offset = 0f }
    }
    val rootLabel = stringResource(R.string.library_title)
    // In der Suche steht bei jedem Treffer, wo er liegt.
    fun location(folder: String?): String? = when {
        !ui.searching -> null
        folder.isNullOrEmpty() -> rootLabel
        else -> folder.replace("/", " › ")
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        state = gridState,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        // Direkt am Raster: Nur was es selbst scrollt zählt, nicht das Ziehen zum Aktualisieren.
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(wall),
    ) {
        items(ui.folders, key = { "folder:" + it.path }) { tile ->
            FolderCard(
                tile = tile,
                location = location(FolderPaths.parent(tile.path)),
                coverFile = vm::coverFile,
                onOpen = { vm.openFolder(tile.path) },
                onRename = { onDialog(LibraryDialog.RenameFolder(tile.path)) },
                onDelete = { onDialog(LibraryDialog.DeleteFolder(tile.path)) },
            )
        }
        items(ui.books, key = { "book:" + it.uuid }) { book ->
            BookCard(
                book = book,
                location = location(book.folder),
                coverFile = vm.coverFile(book),
                onClick = { onOpenBook(book.uuid) },
                onMove = {
                    onDialog(if (ui.hasLibraryFolder) LibraryDialog.MoveBook(book) else LibraryDialog.ChooseLibraryFolder)
                },
                // Einband und Details beim Buchbinder (issue #58).
                onEditDetails = { BinderyActivity.start(context, book.uuid) },
                onRemove = {
                    onDialog(if (book.inLibraryFolder) LibraryDialog.DeleteBook(book) else LibraryDialog.RemoveBook(book))
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    // Das Feld hält seinen Text selbst. Würde es den Text erst über die (asynchrone)
    // Suche zurückbekommen, gingen beim schnellen Tippen Buchstaben verloren.
    var text by rememberSaveable { mutableStateOf(query) }
    val update: (String) -> Unit = {
        text = it
        onQueryChange(it)
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LeatherTopBar(
        medallion = false,
        title = {
            TextField(
                value = text,
                onValueChange = update,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Palette.Brass,
                    unfocusedIndicatorColor = Palette.Brass.copy(alpha = 0.5f),
                    focusedTextColor = Palette.OnWood,
                    unfocusedTextColor = Palette.OnWood,
                    cursorColor = Palette.BrassLight,
                    focusedPlaceholderColor = Palette.BrassLight.copy(alpha = 0.6f),
                    unfocusedPlaceholderColor = Palette.BrassLight.copy(alpha = 0.6f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.search_close))
            }
        },
        actions = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { update("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear))
                }
            }
        },
    )
}

@Composable
private fun FilterChips(filter: BookFilter, onFilter: (BookFilter) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
    ) {
        listOf(
            BookFilter.ALL to R.string.filter_all,
            BookFilter.UNREAD to R.string.filter_unread,
            BookFilter.STARTED to R.string.filter_started,
            BookFilter.FINISHED to R.string.filter_finished,
        ).forEach { (option, label) ->
            val selected = filter == option
            // Alte Bücherei: Messingschilder wie an den Regalen, das gewählte im Kerzenschein.
            if (LocalDecorated.current) {
                ShelfSign(text = stringResource(label), selected = selected, onClick = { onFilter(option) })
            } else {
                Plaque(
                    text = stringResource(label),
                    onClick = { onFilter(option) },
                    style = if (selected) PlaqueStyle.BRASS else PlaqueStyle.OUTLINE,
                    small = true,
                    selected = selected,
                )
            }
        }
    }
}

@Composable
private fun NoResults(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(80.dp))
        Icon(
            painterResource(R.drawable.ic_spectacles),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        FlourishDivider(MaterialTheme.colorScheme.primary, Modifier.padding(vertical = 12.dp), width = 160.dp, height = 16.dp)
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            Plaque(text = action, onClick = onAction, style = PlaqueStyle.OUTLINE, small = true)
        }
    }
}

@Composable
private fun LocationLabel(location: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        Icon(
            painterResource(R.drawable.ic_folder),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            location,
            style = MaterialTheme.typography.labelSmall.onWall(LocalDarkTheme.current),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LibraryMenu(
    sort: LibrarySort,
    hasLibraryFolder: Boolean,
    onNewFolder: () -> Unit,
    onSort: (LibrarySort) -> Unit,
    onRefresh: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.new_folder)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_folder), contentDescription = null) },
                onClick = {
                    open = false
                    onNewFolder()
                },
            )
            if (hasLibraryFolder) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.refresh)) },
                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                    onClick = {
                        open = false
                        onRefresh()
                    },
                )
            }
            HorizontalDivider()
            Text(
                stringResource(R.string.sort_by),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            listOf(LibrarySort.RECENT to R.string.sort_recent, LibrarySort.TITLE to R.string.sort_title)
                .forEach { (option, label) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        trailingIcon = { if (option == sort) Icon(Icons.Filled.Check, contentDescription = null) },
                        onClick = {
                            open = false
                            onSort(option)
                        },
                    )
                }
        }
    }
}

// ------------------------------------------------------------------- Ordner

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(
    tile: FolderTile,
    location: String?,
    coverFile: (Book) -> File,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Die Schrift steht direkt vor der Bücherwand: ein weicher Lichthof hält sie lesbar.
    val dark = LocalDarkTheme.current
    Column(
        Modifier
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onOpen, onLongClick = { menuOpen = true })
            .padding(8.dp)
    ) {
        ShelfCompartment(tile, coverFile)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = tile.name,
                style = MaterialTheme.typography.titleSmall.onWall(dark),
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.folder_options))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename)) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
        location?.let { LocationLabel(it) }
        Spacer(Modifier.height(4.dp))
        Text(
            pluralStringResource(R.plurals.book_count, tile.bookCount, tile.bookCount),
            style = MaterialTheme.typography.bodySmall.onWall(dark),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Ein Ordner als schmales Regalbrett: Bis zu drei Bücher stehen darauf, dahinter scheint der
 * Hintergrund der Bibliothek durch wie bei einzelnen Büchern. So fallen Ordner nicht stärker auf
 * als Bücher; wie viele darin stehen, steht unter dem Namen.
 */
@Composable
private fun ShelfCompartment(tile: FolderTile, coverFile: (Book) -> File) {
    val dark = LocalDarkTheme.current
    // Jedes Brett ist aus einem anderen Stück Holz geschnitten.
    val wood = remember(tile.name) {
        val random = kotlin.random.Random(tile.name.hashCode())
        Textures.tiled(Textures.wood, scale = 1.5f, dx = random.nextFloat() * -768f, dy = random.nextFloat() * -384f)
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.707f)
            .drawBehind { drawPlank(dark, wood, board = BoardHeight.toPx(), ledge = LedgeHeight.toPx(), drop = BracketDrop.toPx()) },
    ) {
        if (tile.covers.isEmpty()) {
            Fleur(
                (if (dark) Palette.BrassLight else Palette.Saddle).copy(alpha = 0.35f),
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = BoardHeight + 18.dp),
                width = 34.dp,
            )
        } else {
            // Mittleres Buch vorn, die äußeren lehnen sich leicht an.
            val placements = when (tile.covers.size) {
                1 -> listOf(0f to 0f)
                2 -> listOf(-0.17f to -3f, 0.17f to 3f)
                else -> listOf(-0.24f to -4f, 0.24f to 4f, 0f to 0f)
            }
            val order = if (tile.covers.size >= 3) listOf(0, 2, 1) else tile.covers.indices.toList()
            val shift = with(LocalDensity.current) { maxWidth.toPx() }
            order.forEachIndexed { slot, coverIndex ->
                val book = tile.covers[coverIndex]
                val (dx, angle) = placements[slot]
                BoundCover(
                    book = book,
                    file = coverFile(book),
                    elevation = 3.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        // Die Bücher stehen auf der Oberseite des Bretts, nicht davor.
                        .padding(bottom = BoardHeight - LedgeHeight / 2)
                        .fillMaxWidth(0.52f)
                        .aspectRatio(0.707f)
                        .graphicsLayer {
                            translationX = shift * dx
                            rotationZ = angle
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                        },
                )
            }
        }
    }
}

/** Höhe des Regalbretts (Oberseite und Vorderkante). */
private val BoardHeight = 16.dp

/** Davon die Oberseite, auf der die Bücher stehen: von schräg oben gesehen. */
private val LedgeHeight = 6.dp

/** So weit reichen die Konsolen unter dem Brett hinab (bis kurz vor den Namen des Ordners). */
private val BracketDrop = 9.dp

/**
 * Wandbrett aus Holz am unteren Rand (issue #56): Man sieht von schräg oben auf seine Oberseite,
 * vorn eine gerundete Kante mit eingestochener Zierrille, an den Enden wird es dunkler. Darunter
 * tragen es zwei Holzkonsolen; Brett und Konsolen werfen Schatten auf die Wand.
 */
private fun DrawScope.drawPlank(dark: Boolean, wood: Brush, board: Float, ledge: Float, drop: Float) {
    val u = 1.dp.toPx()
    val w = size.width
    val top = size.height - board
    val face = top + ledge
    val bottom = size.height
    // Die Hinterkante liegt an der Wand, weiter weg: etwas schmaler.
    val back = ledge * 0.8f

    // Schatten auf der Wand: dicht unter dem Brett dunkel, dann weich auslaufend.
    drawRect(
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.45f),
            0.3f to Color.Black.copy(alpha = 0.22f),
            1f to Color.Transparent,
            startY = bottom,
            endY = bottom + drop + 5 * u,
        ),
        topLeft = Offset(3 * u, bottom),
        size = Size(w - 6 * u, drop + 5 * u),
    )
    for (x in floatArrayOf(w * 0.13f, w * 0.87f)) drawBracket(x, bottom, drop, u, wood, dark)

    // Oberseite
    val surface = Path().apply {
        moveTo(back, top)
        lineTo(w - back, top)
        lineTo(w, face)
        lineTo(0f, face)
        close()
    }
    drawPath(surface, wood)
    drawPath(
        surface,
        Brush.verticalGradient(
            listOf(Color(0xFF3A2212).copy(alpha = 0.8f), Color(0xFFC4925E).copy(alpha = 0.45f)),
            startY = top,
            endY = face,
        ),
    )
    // Fuge zur Wand
    drawLine(Color.Black.copy(alpha = 0.6f), Offset(back, top), Offset(w - back, top), strokeWidth = 1.2f * u)

    // Vorderkante: oben gerundet und im Licht, darunter die Zierrille, unten im Schatten.
    val height = bottom - face
    drawRect(wood, topLeft = Offset(0f, face), size = Size(w, height))
    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFFEBC08C).copy(alpha = 0.55f),
            0.18f to Color(0xFF9A6438).copy(alpha = 0.25f),
            0.55f to Color(0xFF6B4024).copy(alpha = 0.35f),
            1f to Color(0xFF241208).copy(alpha = 0.8f),
            startY = face,
            endY = bottom,
        ),
        topLeft = Offset(0f, face),
        size = Size(w, height),
    )
    val groove = face + height * 0.36f
    drawLine(Color(0xFF1E0F06).copy(alpha = 0.7f), Offset(0f, groove), Offset(w, groove), strokeWidth = 0.9f * u)
    drawLine(Color(0xFFD9A874).copy(alpha = 0.35f), Offset(0f, groove + u), Offset(w, groove + u), strokeWidth = 0.7f * u)
    drawLine(Color(0xFFF2CF9E).copy(alpha = 0.7f), Offset(0f, face + 0.4f * u), Offset(w, face + 0.4f * u), strokeWidth = 0.8f * u)
    // Gerundete Enden
    val end = 5 * u
    drawRect(
        Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), startX = 0f, endX = end),
        topLeft = Offset(0f, top),
        size = Size(end, board),
    )
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)), startX = w - end, endX = w),
        topLeft = Offset(w - end, top),
        size = Size(end, board),
    )
    drawRect(Textures.grainBrush, topLeft = Offset(0f, top), size = Size(w, board), alpha = 0.6f)
    if (dark) {
        drawPath(surface, Color.Black.copy(alpha = 0.3f))
        drawRect(Color.Black.copy(alpha = 0.28f), topLeft = Offset(0f, face), size = Size(w, height))
    }
}

/** Holzkonsole unter dem Brett, von vorn: oben so breit wie ein Daumen, unten gerundet und schmal. */
private fun DrawScope.drawBracket(x: Float, y: Float, drop: Float, u: Float, wood: Brush, dark: Boolean) {
    val half = 3.4f * u
    val tip = 1.6f * u
    val path = Path().apply {
        moveTo(x - half, y)
        lineTo(x + half, y)
        cubicTo(x + half, y + drop * 0.5f, x + tip, y + drop * 0.6f, x + tip, y + drop - tip)
        quadraticTo(x, y + drop + tip * 0.4f, x - tip, y + drop - tip)
        cubicTo(x - tip, y + drop * 0.6f, x - half, y + drop * 0.5f, x - half, y)
        close()
    }
    // Schatten auf der Wand, nach rechts unten versetzt
    translate(1.6f * u, 1.2f * u) { drawPath(path, Color.Black.copy(alpha = 0.4f)) }
    drawPath(path, wood)
    drawPath(
        path,
        Brush.horizontalGradient(
            listOf(Color(0xFF2A1509).copy(alpha = 0.75f), Color(0xFFB98654).copy(alpha = 0.35f), Color(0xFF2A1509).copy(alpha = 0.85f)),
            startX = x - half,
            endX = x + half,
        ),
    )
    // Unter dem Brett liegt die Konsole im Schatten.
    drawRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(x - half, y), size = Size(2 * half, 1.4f * u))
    if (dark) drawPath(path, Color.Black.copy(alpha = 0.3f))
}

// ------------------------------------------------------------------- Bücher

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookCard(
    book: Book,
    location: String?,
    coverFile: File,
    onClick: () -> Unit,
    onMove: () -> Unit,
    onEditDetails: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Die Schrift steht direkt vor der Bücherwand: ein weicher Lichthof hält sie lesbar.
    val dark = LocalDarkTheme.current
    // Fliegt das Buch gerade zum Lesetisch oder zurück, bleibt sein Platz im Regal leer.
    val away = LocalBookFlight.current?.hides(book.uuid) == true
    val present by animateFloatAsState(if (away) 0f else 1f, tween(SHELF_FADE_MS), label = "away")
    Column(
        Modifier
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
            .padding(8.dp)
    ) {
        Box(Modifier.graphicsLayer { alpha = present }) {
            // Das Buch steht so im Regal, wie es beim Buchbinder gebunden wurde (issue #58).
            BoundCover(
                book = book,
                file = coverFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f),
                flies = true,
            )
            // Gelesene Bücher tragen oben rechts ein Wachssiegel, das über die Ecke hinaussteht.
            if (book.readState == ReadState.FINISHED) {
                FinishedSeal(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-6).dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall.onWall(dark).inBookFont(book.binding.bookFont),
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.book_options))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edit_details)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_book_pencil), contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEditDetails()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.move_to_folder)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_folder), contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onMove()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (book.inLibraryFolder) R.string.delete else R.string.remove))
                        },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                }
            }
        }
        // Autor und Jahr; immer eine Zeile, damit die Karten gleich hoch bleiben.
        Text(
            text = listOfNotNull(book.author, book.publishYear?.toString()).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall.onWall(dark),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            minLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        location?.let { LocationLabel(it) }
        Spacer(Modifier.height(6.dp))
        if (book.pageCount > 0) {
            RibbonProgress(progress = book.progress)
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.page_of, book.lastPage + 1, book.pageCount),
                style = MaterialTheme.typography.bodySmall.onWall(dark),
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            Text(
                text = stringResource(R.string.book_new),
                style = MaterialTheme.typography.bodySmall.onWall(dark),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun EmptyState(
    inFolder: Boolean,
    hasLibraryFolder: Boolean,
    onAdd: () -> Unit,
    onChooseLibraryFolder: () -> Unit,
) {
    // Scrollbar, damit "Ziehen zum Aktualisieren" auch hier funktioniert.
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(72.dp))
        Fleur(MaterialTheme.colorScheme.primary, width = 52.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(if (inFolder) R.string.empty_folder_title else R.string.empty_title),
            style = EasyBooksType.emptyTitle,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        FlourishDivider(MaterialTheme.colorScheme.primary, Modifier.padding(vertical = 8.dp), width = 170.dp, height = 16.dp)
        Text(
            stringResource(if (inFolder) R.string.empty_folder_text else R.string.empty_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Plaque(text = stringResource(R.string.add_pdf), onClick = onAdd, icon = Icons.Filled.Add)
        if (!inFolder && !hasLibraryFolder) {
            Spacer(Modifier.height(12.dp))
            Plaque(
                text = stringResource(R.string.library_folder_choose),
                onClick = onChooseLibraryFolder,
                style = PlaqueStyle.OUTLINE,
            )
        }
    }
}

/**
 * Wie weit das Raster der Bibliothek gescrollt ist ([offset], Pixel), danach gleitet die
 * Bücherwand dahinter (siehe [SceneBackdrop]). Gezählt wird, was das Raster beim Wischen und
 * Ausrollen tatsächlich scrollt.
 */
internal class WallScroll : NestedScrollConnection {
    var offset by mutableFloatStateOf(0f)

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        offset -= consumed.y
        return Offset.Zero
    }

    companion object {
        val Saver = Saver<WallScroll, Float>(save = { it.offset }, restore = { WallScroll().apply { offset = it } })
    }
}

/** So schnell leert sich ein Platz im Regal, wenn das Buch davonfliegt, und füllt sich wieder. */
private const val SHELF_FADE_MS = 200
