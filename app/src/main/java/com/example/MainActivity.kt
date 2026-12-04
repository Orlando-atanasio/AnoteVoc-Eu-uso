package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Folder
import com.example.data.model.ShareDraft
import com.example.ui.components.AppleFolderIcon
import com.example.ui.components.PasscodePromptDialog
import com.example.ui.components.ToastBanner
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.theme.AnoteColors
import com.example.ui.theme.AnoteVoceTheme
import com.example.ui.viewmodel.NotesViewModel
import com.example.ui.viewmodel.ViewMode
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: NotesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            AnoteVoceTheme {
                AnoteVoceRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackground()
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            viewModel.enqueueIncomingShare(subject, text)
            intent.action = Intent.ACTION_MAIN
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnoteVoceRoot(viewModel: NotesViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current

    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val currentFolderId by viewModel.currentFolderId.collectAsStateWithLifecycle()
    val currentFolder by viewModel.currentFolder.collectAsStateWithLifecycle()
    val currentNote by viewModel.currentNote.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSelectionMode by viewModel.isSelectionMode.collectAsStateWithLifecycle()
    val selectedNoteIds by viewModel.selectedNoteIds.collectAsStateWithLifecycle()
    val hasUnlockedNotes by viewModel.hasUnlockedNotes.collectAsStateWithLifecycle()
    val autoSortChecklist by viewModel.autoSortChecklist.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val pendingLockedNote by viewModel.pendingLockedNote.collectAsStateWithLifecycle()
    val unlockError by viewModel.unlockError.collectAsStateWithLifecycle()
    val shareQueue by viewModel.shareQueue.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val editorRevision by viewModel.editorRevision.collectAsStateWithLifecycle()

    // Auto-clear toast after 2.6 seconds
    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            delay(2600L)
            viewModel.clearToast()
        }
    }

    // Handle system back navigation cleanly
    val pendingShare = shareQueue.firstOrNull()
    BackHandler(
        enabled = pendingShare != null ||
            pendingLockedNote != null ||
            viewMode != ViewMode.FOLDERS
    ) {
        when {
            pendingShare != null -> viewModel.discardPendingShare()
            pendingLockedNote != null -> viewModel.dismissUnlockPrompt()
            viewMode == ViewMode.NOTE_EDITOR -> viewModel.backFromEditor()
            viewMode == ViewMode.NOTES_LIST -> {
                if (isSelectionMode) viewModel.exitSelectionMode()
                else viewModel.goToFolders()
            }
        }
    }

    val isTrash = currentFolderId == "trash"
    val filteredNotes = viewModel.getFilteredNotes(currentFolderId, searchQuery)
    val movableFolders = folders.filter { it.id != "all" && it.id != "trash" && !it.isSmart }

    Box(modifier = Modifier.fillMaxSize().background(AnoteColors.BgGrouped)) {
        when (viewMode) {
            ViewMode.FOLDERS -> {
                FoldersScreen(
                    folders = folders,
                    profile = userProfile,
                    trashCount = viewModel.getFolderNoteCount("trash"),
                    pendingRestore = pendingRestore,
                    getFolderNoteCount = { fid -> viewModel.getFolderNoteCount(fid) },
                    onSelectFolder = { fid -> viewModel.goToFolder(fid) },
                    onNewNote = { viewModel.createNewNote() },
                    onCreateFolder = { name -> viewModel.createFolder(name) },
                    onRenameFolder = { id, name -> viewModel.renameFolder(id, name) },
                    onMoveFolder = { from, to -> viewModel.moveFolder(from, to) },
                    onDeleteFolder = { id -> viewModel.deleteFolder(id) },
                    onSaveProfile = { p -> viewModel.saveUserProfile(p) },
                    onSaveBackup = { name, folder -> viewModel.saveBackupToDevice(name, folder) },
                    onShareBackup = { name ->
                        viewModel.createShareBackupIntent(name) { intent ->
                            if (intent != null) {
                                context.startActivity(intent)
                            } else {
                                viewModel.showToast("Não foi possível compartilhar o backup.")
                            }
                        }
                    },
                    onPickRestoreFile = { uri -> viewModel.parseBackupUri(uri) },
                    onConfirmRestore = { viewModel.confirmRestoreBackup() },
                    onCancelRestore = { viewModel.cancelRestoreBackup() }
                )
            }

            ViewMode.NOTES_LIST -> {
                NotesListScreen(
                    currentFolder = currentFolder,
                    notes = filteredNotes,
                    folders = folders,
                    searchQuery = searchQuery,
                    isSelectionMode = isSelectionMode,
                    selectedNoteIds = selectedNoteIds,
                    hasUnlockedNotes = hasUnlockedNotes,
                    isTrash = isTrash,
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSetSelectionMode = { viewModel.setSelectionMode(it) },
                    onToggleSelectNote = { viewModel.toggleSelectNote(it) },
                    onSelectAll = { visibleIds -> viewModel.toggleSelectAll(visibleIds) },
                    onBackToFolders = { viewModel.goToFolders() },
                    onOpenNote = { note -> viewModel.openNote(note) },
                    onNewNote = { viewModel.createNewNote(currentFolderId) },
                    onTogglePin = { id -> viewModel.togglePin(id) },
                    onDeleteSelected = { visibleIds -> viewModel.deleteSelectedNotes(visibleIds) },
                    onMoveSelected = { target, visibleIds -> viewModel.moveSelectedNotes(target, visibleIds) },
                    onLockAll = { viewModel.lockAllNotes() },
                    onRestoreNote = { id -> viewModel.restoreNote(id) },
                    onPurgeNote = { id -> viewModel.purgeNote(id) },
                    onPurgeTrash = { viewModel.purgeTrash() }
                )
            }

            ViewMode.NOTE_EDITOR -> {
                val activeNote = currentNote
                if (activeNote != null) {
                    LaunchedEffect(activeNote.id) {
                        viewModel.ensureHistorySeeded(activeNote)
                    }
                    NoteEditorScreen(
                        note = activeNote,
                        folderName = currentFolder.name,
                        movableFolders = movableFolders,
                        autoSortChecklist = autoSortChecklist,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        editorRevision = editorRevision,
                        onBack = { viewModel.backFromEditor() },
                        onUpdateTitle = { viewModel.updateNoteTitle(activeNote.id, it) },
                        onUpdateBodyAndSpans = { body, spans, kind ->
                            viewModel.updateNoteBodyAndSpans(activeNote.id, body, spans, kind)
                        },
                        onUpdateFormat = { fmt -> viewModel.updateNoteFormat(activeNote.id, fmt) },
                        onUpdatePageBackground = { bg -> viewModel.updateNotePageBackground(activeNote.id, bg) },
                        onUpdatePageColor = { hex -> viewModel.updateNotePageColor(activeNote.id, hex) },
                        onUpdateChecklist = { list -> viewModel.updateNoteChecklist(activeNote.id, list) },
                        onUpdateTable = { table -> viewModel.updateNoteTable(activeNote.id, table) },
                        onAttachScan = { path -> viewModel.attachScanToNote(activeNote.id, path) },
                        onTogglePin = { viewModel.togglePin(activeNote.id) },
                        onLockNoteWithPassword = { pass, hint ->
                            viewModel.lockNoteWithPassword(activeNote.id, pass, hint)
                        },
                        onVerifyAndRemoveLock = { pass ->
                            viewModel.verifyAndRemoveNoteLock(activeNote, pass)
                        },
                        onDeleteNote = { viewModel.softDeleteNote(activeNote.id) },
                        onMoveNote = { target -> viewModel.moveSingleNote(activeNote.id, target) },
                        onNewNote = { viewModel.createNewNote(currentFolderId) },
                        onSetAutoSortChecklist = { viewModel.setAutoSortChecklist(it) },
                        onUndo = { viewModel.undoBody(activeNote.id) },
                        onRedo = { viewModel.redoBody(activeNote.id) },
                        onShowToast = { msg -> viewModel.showToast(msg) }
                    )
                }
            }
        }

        // Passcode unlock modal
        pendingLockedNote?.let { locked ->
            PasscodePromptDialog(
                noteTitle = locked.title.ifBlank { "Nota" },
                hint = locked.passwordHint,
                hasError = unlockError,
                onDismiss = { viewModel.dismissUnlockPrompt() },
                onUnlock = { pass -> viewModel.submitUnlockPendingNote(pass) }
            )
        }

        // Incoming share folder picker
        if (pendingShare != null) {
            ShareTargetFolderSheet(
                draft = pendingShare,
                folders = movableFolders,
                onPickFolder = { fid -> viewModel.saveShareToFolder(fid) },
                onDiscard = { viewModel.discardPendingShare() }
            )
        }

        ToastBanner(
            message = toastMessage,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 20.dp, end = 20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareTargetFolderSheet(
    draft: ShareDraft,
    folders: List<Folder>,
    onPickFolder: (String) -> Unit,
    onDiscard: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDiscard,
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
            Text(
                text = "Salvar em…",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = AnoteColors.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = draft.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AnoteColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (draft.body.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = draft.body.take(80),
                            fontSize = 13.sp,
                            color = AnoteColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    folders.forEachIndexed { idx, f ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPickFolder(f.id) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppleFolderIcon(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(f.name, fontSize = 17.sp, color = AnoteColors.TextPrimary)
                        }
                        if (idx < folders.lastIndex) {
                            HorizontalDivider(color = AnoteColors.Divider)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onDiscard)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Descartar", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = AnoteColors.RedDelete)
                }
            }
        }
    }
}
