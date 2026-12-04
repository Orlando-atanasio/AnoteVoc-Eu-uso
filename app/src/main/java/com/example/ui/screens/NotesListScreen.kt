package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.ui.components.AppWatermark
import com.example.ui.components.AppleConfirmDialog
import com.example.ui.components.AppleFolderIcon
import com.example.ui.theme.AnoteColors
import com.example.ui.viewmodel.NotesViewModel
import kotlin.math.roundToInt

private val GROUP_ORDER = listOf("Hoje", "Ontem", "Últimos 7 Dias", "Anteriores")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesListScreen(
    currentFolder: Folder,
    notes: List<Note>,
    folders: List<Folder>,
    matchingFolders: List<Folder> = emptyList(),
    searchQuery: String,
    isSelectionMode: Boolean,
    selectedNoteIds: Set<String>,
    hasUnlockedNotes: Boolean,
    isTrash: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFolder: (String) -> Unit = {},
    onSetSelectionMode: (Boolean) -> Unit,
    onToggleSelectNote: (String) -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onOpenSidebar: () -> Unit,
    onOpenNote: (Note) -> Unit,
    onNewNote: () -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteSelected: (List<String>) -> Unit,
    onMoveSelected: (String, List<String>) -> Unit,
    onLockAll: () -> Unit,
    onRestoreNote: (String) -> Unit,
    onPurgeNote: (String) -> Unit,
    onPurgeTrash: () -> Unit
) {
    var showPopoverMenu by remember { mutableStateOf(false) }
    var isGalleryView by remember { mutableStateOf(false) }
    var showMoveSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPurgeTrashConfirm by remember { mutableStateOf(false) }

    val pinnedNotes = remember(notes, isTrash) {
        if (isTrash) emptyList() else notes.filter { it.isPinned }
    }
    val unpinnedNotes = remember(notes, isTrash) {
        if (isTrash) notes else notes.filter { !it.isPinned }
    }
    val groupedNotes = remember(unpinnedNotes, isTrash) {
        if (isTrash) {
            if (unpinnedNotes.isEmpty()) emptyList()
            else listOf("Apagadas" to unpinnedNotes)
        } else {
            val map = unpinnedNotes.groupBy { NotesViewModel.dateGroupKey(it.updatedAt) }
            GROUP_ORDER.mapNotNull { key -> map[key]?.let { key to it } }
        }
    }
    val visibleIds = remember(notes) { notes.map { it.id } }

    fun folderNameOf(folderId: String): String =
        folders.firstOrNull { it.id == folderId }?.name ?: "Notas"

    val emptyMessage = when {
        searchQuery.trim().isNotEmpty() -> "Nenhum resultado para \"${searchQuery.trim()}\""
        isTrash -> "Nenhuma nota apagada"
        else -> "Nenhuma nota aqui. Toque em + para criar."
    }

    Scaffold(
        containerColor = AnoteColors.BgGrouped,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(48.dp)
                    .padding(horizontal = 12.dp)
            ) {
                if (!isSelectionMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenSidebar)
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("open_sidebar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(com.example.R.string.open_sidebar),
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pastas",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = AnoteColors.AmberDark
                        )
                    }
                } else {
                    TextButton(
                        onClick = { onSelectAll(visibleIds) },
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        Text(
                            text = if (selectedNoteIds.size == notes.size && notes.isNotEmpty()) "Desmarcar Tudo" else "Selecionar Tudo",
                            fontSize = 15.sp,
                            color = AnoteColors.AmberDark
                        )
                    }

                    Text(
                        text = if (selectedNoteIds.isNotEmpty()) "${selectedNoteIds.size} Selecionadas" else "Selecionar",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AnoteColors.TextPrimary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                    if (!isSelectionMode) {
                        IconButton(
                            onClick = { showPopoverMenu = true },
                            modifier = Modifier.testTag("notes_list_more_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .border(1.6.dp, AnoteColors.AmberDark, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreHoriz,
                                    contentDescription = "Opções da lista",
                                    tint = AnoteColors.AmberDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showPopoverMenu,
                            onDismissRequest = { showPopoverMenu = false },
                            containerColor = Color.White
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isGalleryView) "Ver como Lista" else "Ver como Galeria",
                                        fontSize = 16.sp
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = if (isGalleryView) Icons.Filled.ViewList else Icons.Filled.GridView,
                                        contentDescription = null,
                                        tint = AnoteColors.TextSecondary
                                    )
                                },
                                onClick = {
                                    isGalleryView = !isGalleryView
                                    showPopoverMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Selecionar Notas", fontSize = 16.sp) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = AnoteColors.TextSecondary
                                    )
                                },
                                onClick = {
                                    onSetSelectionMode(true)
                                    showPopoverMenu = false
                                }
                            )
                        }
                    } else {
                        TextButton(onClick = { onSetSelectionMode(false) }) {
                            Text(
                                text = "OK",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AnoteColors.AmberDark
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AnoteColors.BgToolbar.copy(alpha = 0.95f))
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = AnoteColors.Divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!isSelectionMode) {
                        Spacer(modifier = Modifier.width(36.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${notes.size} ${if (notes.size == 1) "Nota" else "Notas"}",
                                fontSize = 12.sp,
                                color = AnoteColors.TextSecondary
                            )
                            if (hasUnlockedNotes && !isTrash) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clickable(onClick = onLockAll)
                                        .padding(top = 2.dp)
                                        .testTag("lock_all_button")
                                ) {
                                    Text(
                                        text = "Bloquear Agora",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = AnoteColors.AmberDark
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = AnoteColors.AmberDark,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            } else if (isTrash && notes.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clickable { showPurgeTrashConfirm = true }
                                        .padding(top = 2.dp)
                                        .testTag("empty_trash_button")
                                ) {
                                    Text(
                                        text = "Esvaziar Apagadas",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = AnoteColors.RedDelete
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = null,
                                        tint = AnoteColors.RedDelete,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        if (!isTrash) {
                            IconButton(
                                onClick = onNewNote,
                                modifier = Modifier.testTag("notes_list_new_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EditNote,
                                    contentDescription = "Criar nova nota",
                                    tint = AnoteColors.AmberDark,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(36.dp))
                        }
                    } else {
                        val hasSelected = selectedNoteIds.isNotEmpty()
                        TextButton(
                            enabled = hasSelected,
                            onClick = { showMoveSheet = true }
                        ) {
                            Text(
                                "Mover",
                                fontSize = 17.sp,
                                color = if (hasSelected) AnoteColors.AmberDark else AnoteColors.AmberDark.copy(alpha = 0.35f)
                            )
                        }
                        TextButton(onClick = { onSelectAll(visibleIds) }) {
                            val allSelected = selectedNoteIds.size == notes.size && notes.isNotEmpty()
                            Text(
                                text = if (allSelected) "Desmarcar Tudo" else "Selecionar Tudo",
                                fontSize = 15.sp,
                                color = if (allSelected) AnoteColors.AmberDark else AnoteColors.TextSecondary
                            )
                        }
                        TextButton(
                            enabled = hasSelected,
                            onClick = { showDeleteConfirm = true }
                        ) {
                            Text(
                                "Apagar",
                                fontSize = 17.sp,
                                color = if (hasSelected) AnoteColors.AmberDark else AnoteColors.AmberDark.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AppWatermark(
                modifier = Modifier.align(Alignment.Center),
                size = 240.dp,
                markOpacity = 0.24f,
                taglineOpacity = 0.46f
            )

            if (!isGalleryView) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    item {
                        NotesHeaderAndSearch(
                            folderName = currentFolder.name,
                            searchQuery = searchQuery,
                            onSearchChange = onSearchChange
                        )
                    }

                    if (searchQuery.isNotBlank() && matchingFolders.isNotEmpty() && !isTrash) {
                        item {
                            Text(
                                text = "Pastas",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AnoteColors.TextSecondary,
                                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                            ) {
                                Column {
                                    matchingFolders.forEachIndexed { idx, folder ->
                                        val isSys = folder.id == "all" || folder.id == "notas"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onSelectFolder(folder.id) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                                .testTag("search_folder_row_${folder.id}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AppleFolderIcon(
                                                modifier = Modifier.size(22.dp),
                                                color = AnoteColors.BrandGreen,
                                                filled = isSys
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = folder.name,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = AnoteColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = AnoteColors.TextTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (idx < matchingFolders.lastIndex) {
                                            HorizontalDivider(
                                                color = AnoteColors.Divider,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    if (pinnedNotes.isNotEmpty()) {
                        item {
                            Text(
                                text = "Fixadas",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AnoteColors.TextSecondary,
                                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                            )
                            NoteGroupCard(
                                notes = pinnedNotes,
                                isTrash = false,
                                isSelectionMode = isSelectionMode,
                                selectedIds = selectedNoteIds,
                                folderNameOf = ::folderNameOf,
                                onOpenNote = onOpenNote,
                                onToggleSelect = onToggleSelectNote,
                                onTogglePin = onTogglePin,
                                onRestoreNote = onRestoreNote,
                                onPurgeNote = onPurgeNote
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    if (groupedNotes.isNotEmpty()) {
                        groupedNotes.forEach { (groupTitle, itemsList) ->
                            item(key = groupTitle) {
                                Text(
                                    text = groupTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnoteColors.TextSecondary,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                                )
                                NoteGroupCard(
                                    notes = itemsList,
                                    isTrash = isTrash,
                                    isSelectionMode = isSelectionMode,
                                    selectedIds = selectedNoteIds,
                                    folderNameOf = ::folderNameOf,
                                    onOpenNote = onOpenNote,
                                    onToggleSelect = onToggleSelectNote,
                                    onTogglePin = onTogglePin,
                                    onRestoreNote = onRestoreNote,
                                    onPurgeNote = onPurgeNote
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                        }
                    } else if (pinnedNotes.isEmpty() && matchingFolders.isEmpty()) {
                        item {
                            Text(
                                text = emptyMessage,
                                fontSize = 15.sp,
                                color = AnoteColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp)
                            )
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(2) }) {
                        NotesHeaderAndSearch(
                            folderName = currentFolder.name,
                            searchQuery = searchQuery,
                            onSearchChange = onSearchChange
                        )
                    }

                    if (searchQuery.isNotBlank() && matchingFolders.isNotEmpty() && !isTrash) {
                        item(span = { GridItemSpan(2) }) {
                            Column {
                                Text(
                                    text = "Pastas",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnoteColors.TextSecondary,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                                ) {
                                    Column {
                                        matchingFolders.forEachIndexed { idx, folder ->
                                            val isSys = folder.id == "all" || folder.id == "notas"
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onSelectFolder(folder.id) }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AppleFolderIcon(
                                                    modifier = Modifier.size(22.dp),
                                                    color = AnoteColors.BrandGreen,
                                                    filled = isSys
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = folder.name,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = AnoteColors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = AnoteColors.TextTertiary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            if (idx < matchingFolders.lastIndex) {
                                                HorizontalDivider(
                                                    color = AnoteColors.Divider,
                                                    modifier = Modifier.padding(horizontal = 16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }

                    if (notes.isEmpty() && matchingFolders.isEmpty()) {
                        item(span = { GridItemSpan(2) }) {
                            Text(
                                text = emptyMessage,
                                fontSize = 15.sp,
                                color = AnoteColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp)
                            )
                        }
                    } else if (notes.isNotEmpty()) {
                        items(notes, key = { it.id }) { note ->
                            GalleryNoteCard(
                                note = note,
                                isTrash = isTrash,
                                onOpen = { onOpenNote(note) },
                                onRestore = { onRestoreNote(note.id) },
                                onPurge = { onPurgeNote(note.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Move Sheet
    if (showMoveSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoveSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AnoteColors.BgGrouped,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mover para Pasta", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = AnoteColors.TextPrimary)
                    TextButton(onClick = { showMoveSheet = false }) {
                        Text("Cancelar", fontSize = 17.sp, color = AnoteColors.AmberDark)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val movable = folders.filter { !it.isSystemRoot && it.id != "trash" }
                    Column {
                        movable.forEachIndexed { idx, f ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onMoveSelected(f.id, visibleIds)
                                        showMoveSheet = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppleFolderIcon(modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(f.name, fontSize = 17.sp, color = AnoteColors.TextPrimary)
                            }
                            if (idx < movable.lastIndex) {
                                HorizontalDivider(color = AnoteColors.Divider)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AppleConfirmDialog(
            title = "Apagar selecionadas?",
            message = "As notas ficarão na lixeira por 30 dias e após esse prazo serão apagadas automaticamente deste aparelho. Notas bloqueadas serão ignoradas.",
            confirmText = "Mover para Apagadas",
            cancelText = "Cancelar",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteSelected(visibleIds)
            },
            onCancel = { showDeleteConfirm = false }
        )
    }

    if (showPurgeTrashConfirm) {
        AppleConfirmDialog(
            title = "Esvaziar Apagadas?",
            message = "Todas as notas apagadas serão excluídas definitivamente.",
            confirmText = "Apagar tudo",
            cancelText = "Cancelar",
            destructive = true,
            onConfirm = {
                showPurgeTrashConfirm = false
                onPurgeTrash()
            },
            onCancel = { showPurgeTrashConfirm = false }
        )
    }
}

@Composable
private fun NotesHeaderAndSearch(
    folderName: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit
) {
    val searchFocusRequester = remember { FocusRequester() }
    Column {
        Text(
            text = folderName,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            color = AnoteColors.TextPrimary,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable { searchFocusRequester.requestFocus() },
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AnoteColors.BgSearch)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Buscar pastas ou notas",
                    tint = AnoteColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Buscar pastas e notas", fontSize = 16.sp, color = AnoteColors.TextSecondary)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, color = AnoteColors.TextPrimary),
                        cursorBrush = SolidColor(AnoteColors.AmberDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .testTag("notes_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(AnoteColors.TextSecondary)
                            .clickable { onSearchChange("") }
                            .testTag("notes_search_clear_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Limpar busca",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun NoteGroupCard(
    notes: List<Note>,
    isTrash: Boolean,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    folderNameOf: (String) -> String,
    onOpenNote: (Note) -> Unit,
    onToggleSelect: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onRestoreNote: (String) -> Unit,
    onPurgeNote: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.80f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
    ) {
        Column {
            notes.forEachIndexed { idx, note ->
                if (isTrash) {
                    TrashNoteRow(
                        note = note,
                        onRestore = { onRestoreNote(note.id) },
                        onPurge = { onPurgeNote(note.id) }
                    )
                } else {
                    SwipeableNoteRow(
                        note = note,
                        folderName = folderNameOf(note.folderId),
                        isSelectionMode = isSelectionMode,
                        isSelected = selectedIds.contains(note.id),
                        onClick = {
                            if (isSelectionMode) onToggleSelect(note.id)
                            else onOpenNote(note)
                        },
                        onTogglePin = { onTogglePin(note.id) }
                    )
                }
                if (idx < notes.lastIndex) {
                    HorizontalDivider(
                        color = AnoteColors.Divider,
                        modifier = Modifier.padding(start = if (isSelectionMode) 48.dp else 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrashNoteRow(
    note: Note,
    onRestore: () -> Unit,
    onPurge: () -> Unit
) {
    val remaining = NotesViewModel.daysUntilPurge(note.deletedAt)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = note.title.ifBlank { "Sem título" },
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = AnoteColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (remaining > 0) "Apaga em $remaining dia(s)" else "Apaga hoje",
                fontSize = 13.sp,
                color = AnoteColors.TextSecondary
            )
        }
        IconButton(onClick = onRestore) {
            Icon(
                imageVector = Icons.Filled.Restore,
                contentDescription = "Restaurar ${note.title.ifBlank { "nota" }}",
                tint = AnoteColors.AmberDark
            )
        }
        IconButton(onClick = onPurge) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Apagar definitivamente",
                tint = AnoteColors.RedDelete
            )
        }
    }
}

@Composable
private fun SwipeableNoteRow(
    note: Note,
    folderName: String,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    var rawOffset by remember(note.id) { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(targetValue = rawOffset, label = "swipeOffset")

    val snippet = remember(note.body, note.checklist) {
        val trimmed = note.body.trim()
        when {
            trimmed.isNotEmpty() -> trimmed.replace('\n', ' ').take(40)
            !note.checklist.isNullOrEmpty() -> "${note.checklist.size} itens na lista"
            else -> "Nenhum texto adicional"
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        // Revealed orange pin action behind only while actively swiping
        if (!isSelectionMode && animatedOffset > 0.5f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(AnoteColors.OrangePin)
                    .padding(start = 24.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Fixar nota",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .offset { IntOffset(animatedOffset.roundToInt(), 0) }
                .fillMaxWidth()
                .background(if (animatedOffset > 0.5f) Color.White else Color.Transparent)
                .pointerInput(isSelectionMode, note.id) {
                    if (!isSelectionMode) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (rawOffset >= 120f) {
                                    onTogglePin()
                                }
                                rawOffset = 0f
                            },
                            onDragCancel = { rawOffset = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                val next = (rawOffset + dragAmount).coerceIn(0f, 180f)
                                if (next > 0f || rawOffset > 0f) {
                                    change.consume()
                                    rawOffset = next
                                }
                            }
                        )
                    }
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("note_row_${note.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) AnoteColors.AmberDark else Color.White)
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) AnoteColors.AmberDark else AnoteColors.TextTertiary,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selecionada",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            if (note.isLocked) {
                Icon(
                    imageVector = if (note.isLockedClosed) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = if (note.isLockedClosed) "Bloqueada" else "Desbloqueada",
                    tint = if (note.isLockedClosed) AnoteColors.AmberDark else AnoteColors.Amber,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.title.ifBlank { "Sem título" },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AnoteColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (note.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Fixada",
                            tint = AnoteColors.OrangePin,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = NotesViewModel.formatTime(note.updatedAt, note.timeFormatted),
                        fontSize = 14.sp,
                        color = AnoteColors.TextPrimary.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (note.isLockedClosed) "Nota Bloqueada" else snippet,
                        fontSize = 14.sp,
                        color = AnoteColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "📁 $folderName",
                        fontSize = 12.sp,
                        color = AnoteColors.TextSecondary.copy(alpha = 0.8f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryNoteCard(
    note: Note,
    isTrash: Boolean,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
    onPurge: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.80f),
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
            .clickable(enabled = !isTrash, onClick = onOpen)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = note.title.ifBlank { "Sem título" },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AnoteColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isTrash) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (note.isLockedClosed) "🔒 Nota Bloqueada" else (note.body.ifBlank { "Nenhum texto adicional" }),
                        fontSize = 12.sp,
                        color = AnoteColors.TextSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                }
            }
            if (isTrash) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Restaurar",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = AnoteColors.AmberDark,
                        modifier = Modifier.clickable(onClick = onRestore)
                    )
                    Text(
                        text = "Apagar",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = AnoteColors.RedDelete,
                        modifier = Modifier.clickable(onClick = onPurge)
                    )
                }
            } else {
                Text(
                    text = NotesViewModel.formatTime(note.updatedAt, note.timeFormatted),
                    fontSize = 11.sp,
                    color = AnoteColors.TextSecondary
                )
            }
        }
    }
}
