package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.data.model.UserProfile
import com.example.ui.components.AppWatermark
import com.example.ui.components.AppleConfirmDialog
import com.example.ui.components.AppleFolderIcon
import com.example.ui.components.ApplePromptDialog
import com.example.ui.components.ProfileSheet
import com.example.ui.theme.AnoteColors
import com.example.ui.viewmodel.NotesViewModel
import com.example.utils.BackupManager
import com.example.utils.ImageUtils
import com.example.utils.ParsedBackup

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    folders: List<Folder>,
    activeFolderId: String,
    isDrawerOpen: Boolean,
    profile: UserProfile,
    trashCount: Int,
    autoSortChecklist: Boolean?,
    pendingRestore: ParsedBackup?,
    getFolderNoteCount: (String) -> Int,
    getSearchResults: (String) -> List<Note>,
    getFolderSearchResults: (String) -> List<Folder> = { emptyList() },
    onSelectFolder: (String) -> Unit,
    onOpenNote: (Note) -> Unit,
    onNewNote: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onMoveFolder: (Int, Int) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onSaveProfile: (UserProfile) -> Unit,
    onSetAutoSortChecklist: (Boolean) -> Unit,
    onSaveBackup: (name: String, folder: String) -> Unit,
    onShareBackup: (name: String) -> Unit,
    onPickRestoreFile: (android.net.Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var isEditing by remember { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var sidebarSearchQuery by remember { mutableStateOf("") }
    var showNewFolderSheet by remember { mutableStateOf(false) }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<Folder?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var pendingBackupKind by remember { mutableStateOf<String?>(null) } // "save" | "share"
    var showNamePrompt by remember { mutableStateOf(false) }
    var showFolderPrompt by remember { mutableStateOf(false) }
    var suggestedBackupName by remember { mutableStateOf("") }
    var pendingBackupName by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickRestoreFile(uri)
        }
    }

    val systemFolders = remember(folders) { folders.filter { it.id == "all" || it.id == "notas" } }
    val customFolders = remember(folders) { folders.filter { !it.isSystemRoot && it.id != "notas" } }
    val folderCount = customFolders.size

    LaunchedEffect(isDrawerOpen) {
        if (!isDrawerOpen) {
            isSearchOpen = false
            sidebarSearchQuery = ""
            isEditing = false
        }
    }

    BackHandler(enabled = isDrawerOpen && (isSearchOpen || isEditing)) {
        if (isSearchOpen) {
            isSearchOpen = false
            sidebarSearchQuery = ""
        } else if (isEditing) {
            isEditing = false
        }
    }

    Scaffold(
        containerColor = AnoteColors.BgGrouped,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Official App Logo (prominent hero badge)
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.5.dp, AnoteColors.Amber, CircleShape)
                        .padding(2.dp)
                        .testTag("header_brand_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.brand_logo),
                        contentDescription = stringResource(R.string.app_logo_desc),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_brand_tagline")
                ) {
                    val titlePrefix = stringResource(R.string.header_brand_title_prefix)
                    val titleAccent = stringResource(R.string.header_brand_title_accent)
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = AnoteColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append(titlePrefix)
                            }
                            withStyle(
                                SpanStyle(
                                    color = AnoteColors.AmberDark,
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append(titleAccent)
                            }
                        },
                        fontSize = 24.sp,
                        lineHeight = 27.sp,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.header_brand_subtitle),
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Normal,
                        color = AnoteColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 48.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (isSearchOpen) {
                                    isSearchOpen = false
                                    sidebarSearchQuery = ""
                                } else {
                                    isSearchOpen = true
                                }
                            }
                            .testTag("folders_search_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.open_search),
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 48.dp)
                            .clip(CircleShape)
                            .clickable { showSettings = true }
                            .testTag("folders_settings_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.open_settings),
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectFolder("trash") }
                            .testTag("folders_trash_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.open_trash),
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(28.dp)
                        )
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
                        .height(60.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { showNewFolderSheet = true }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("new_folder_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(AnoteColors.AmberDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Nova pasta",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = folderCount.toString(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AnoteColors.AmberDark
                        )
                    }

                    IconButton(
                        onClick = onNewNote,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("folders_new_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = "Nova nota",
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isSearchOpen) {
                LaunchedEffect(Unit) {
                    runCatching { searchFocusRequester.requestFocus() }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AnoteColors.BgSearch)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = AnoteColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (sidebarSearchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_all_notes_placeholder),
                                    fontSize = 15.sp,
                                    color = AnoteColors.TextSecondary
                                )
                            }
                            BasicTextField(
                                value = sidebarSearchQuery,
                                onValueChange = { sidebarSearchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 15.sp, color = AnoteColors.TextPrimary),
                                cursorBrush = SolidColor(AnoteColors.AmberDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester)
                                    .testTag("folders_search_input")
                            )
                        }
                        if (sidebarSearchQuery.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(AnoteColors.TextSecondary)
                                    .clickable { sidebarSearchQuery = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Limpar busca",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            isSearchOpen = false
                            sidebarSearchQuery = ""
                        }
                    ) {
                        Text("Cancelar", color = AnoteColors.AmberDark, fontSize = 15.sp)
                    }
                }
            }

            val allCardFolders = remember(systemFolders, customFolders) { systemFolders + customFolders }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (!isSearchOpen || sidebarSearchQuery.isBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                val horizontalInset = 16.dp.toPx()
                                val visibleCardRows = listState.layoutInfo.visibleItemsInfo.filter {
                                    (it.key as? String)?.startsWith("folder_card_") == true
                                }
                                if (visibleCardRows.isNotEmpty()) {
                                    val firstRow = visibleCardRows.first()
                                    val lastRow = visibleCardRows.last()
                                    val topClip = firstRow.offset.toFloat().coerceIn(0f, size.height)
                                    val bottomClip = (lastRow.offset + lastRow.size).toFloat().coerceIn(topClip, size.height)
                                    if (bottomClip > topClip) {
                                        clipRect(
                                            left = horizontalInset,
                                            top = topClip,
                                            right = (size.width - horizontalInset).coerceAtLeast(horizontalInset),
                                            bottom = bottomClip
                                        ) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                }
                            }
                    ) {
                        AppWatermark(
                            modifier = Modifier.align(BiasAlignment(0f, 0.22f)),
                            size = 240.dp,
                            markOpacity = 0.62f,
                            taglineOpacity = 0.88f
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .testTag("folders_lazy_list")
                ) {

                if (isSearchOpen && sidebarSearchQuery.isNotBlank()) {
                    val folderResults = getFolderSearchResults(sidebarSearchQuery)
                    val searchResults = getSearchResults(sidebarSearchQuery)
                    item {
                        if (folderResults.isNotEmpty()) {
                            Text(
                                text = "PASTAS (${folderResults.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AnoteColors.TextSecondary,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                            ) {
                                Column {
                                    folderResults.forEachIndexed { idx, folder ->
                                        val isSys = folder.id == "all" || folder.id == "notas"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onSelectFolder(folder.id) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                                .testTag("sidebar_search_folder_${folder.id}"),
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
                                                color = AnoteColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = getFolderNoteCount(folder.id).toString(),
                                                fontSize = 15.sp,
                                                color = AnoteColors.TextSecondary
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = AnoteColors.TextTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (idx < folderResults.lastIndex) {
                                            HorizontalDivider(
                                                color = AnoteColors.Divider,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        Text(
                            text = "NOTAS (${searchResults.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AnoteColors.TextSecondary,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
                        )
                        if (searchResults.isEmpty() && folderResults.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                            ) {
                                Text(
                                    text = "Nenhuma pasta ou nota encontrada para \"${sidebarSearchQuery.trim()}\"",
                                    fontSize = 15.sp,
                                    color = AnoteColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp, horizontal = 16.dp)
                                )
                            }
                        } else if (searchResults.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                            ) {
                                Column {
                                    searchResults.forEachIndexed { idx, note ->
                                        val folderName = folders.firstOrNull { it.id == note.folderId }?.name ?: "Notas"
                                        val timeLabel = NotesViewModel.formatTime(note.updatedAt, note.timeFormatted)
                                        val preview = if (note.isLockedClosed) {
                                            "Nota Bloqueada"
                                        } else {
                                            note.body.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
                                                ?: note.checklist?.firstOrNull()?.text
                                                ?: "Nenhum texto adicional"
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenNote(note) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (note.isPinned) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PushPin,
                                                        contentDescription = null,
                                                        tint = AnoteColors.OrangePin,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                if (note.isLockedClosed) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Lock,
                                                        contentDescription = null,
                                                        tint = AnoteColors.AmberDark,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = note.title.ifBlank { "Sem título" },
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AnoteColors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "$timeLabel  ·  ",
                                                    fontSize = 13.sp,
                                                    color = AnoteColors.TextSecondary
                                                )
                                                Text(
                                                    text = preview,
                                                    fontSize = 13.sp,
                                                    color = AnoteColors.TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                val isSysFolder = note.folderId == "all" || note.folderId == "notas"
                                                AppleFolderIcon(
                                                    modifier = Modifier.size(14.dp),
                                                    color = AnoteColors.BrandGreen,
                                                    filled = isSysFolder
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = folderName,
                                                    fontSize = 12.sp,
                                                    color = AnoteColors.TextSecondary
                                                )
                                            }
                                        }
                                        if (idx < searchResults.lastIndex) {
                                            HorizontalDivider(
                                                color = AnoteColors.Divider,
                                                modifier = Modifier.padding(start = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "NESTE PHONE",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AnoteColors.TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        if (isEditing) {
                            TextButton(
                                onClick = { isEditing = false },
                                modifier = Modifier.testTag("folders_done_editing_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.done_editing_folders),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnoteColors.AmberDark
                                )
                            }
                        }
                    }
                }

                // Virtualized folder rows inside one visual rounded white card (system folders in Windows gold, custom folders in BrandGreen)
                itemsIndexed(
                    items = allCardFolders,
                    key = { _, folder -> "folder_card_${folder.id}" }
                ) { index, folder ->
                    val isFirst = index == 0
                    val isLast = index == allCardFolders.lastIndex
                    val isSystem = folder.id == "all" || folder.id == "notas"
                    val count = getFolderNoteCount(folder.id)

                    if (isSystem) {
                        val isActive = activeFolderId == folder.id
                        val rowBg = if (isActive) {
                            Color(0xFFFFFBF0).copy(alpha = 0.80f)
                        } else {
                            Color.White.copy(alpha = 0.72f)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .folderCardRowChrome(
                                    isFirst = isFirst,
                                    isLast = isLast,
                                    borderColor = AnoteColors.Divider,
                                    backgroundColor = rowBg
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isEditing) { onSelectFolder(folder.id) }
                                    .padding(horizontal = 16.dp, vertical = 13.dp)
                                    .testTag("folder_row_${folder.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppleFolderIcon(
                                    modifier = Modifier.size(26.dp),
                                    filled = true
                                )
                                Spacer(modifier = Modifier.width(12.dp))

                                Text(
                                    text = folder.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AnoteColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                Text(
                                    text = count.toString(),
                                    fontSize = 17.sp,
                                    color = AnoteColors.TextSecondary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = AnoteColors.TextTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (!isLast) {
                                HorizontalDivider(
                                    color = AnoteColors.Divider,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    } else {
                        val isActive = activeFolderId == folder.id && !isEditing
                        val customIndex = index - systemFolders.size
                        var dragAccum by remember(folder.id) { mutableFloatStateOf(0f) }
                        val rowBg = if (isActive) {
                            Color(0xFFF3F8F5).copy(alpha = 0.80f)
                        } else {
                            Color.White.copy(alpha = 0.72f)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .folderCardRowChrome(
                                    isFirst = isFirst,
                                    isLast = isLast,
                                    borderColor = AnoteColors.Divider,
                                    backgroundColor = rowBg
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (isEditing) {
                                                renameTarget = folder
                                            } else {
                                                onSelectFolder(folder.id)
                                            }
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isEditing = true
                                        }
                                    )
                                    .padding(horizontal = 16.dp, vertical = 13.dp)
                                    .testTag("folder_row_${folder.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isEditing) {
                                    IconButton(
                                        onClick = { deleteTargetId = folder.id },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RemoveCircle,
                                            contentDescription = "Apagar pasta ${folder.name}",
                                            tint = AnoteColors.RedDelete,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                }

                                AppleFolderIcon(
                                    modifier = Modifier.size(25.dp),
                                    color = AnoteColors.BrandGreen,
                                    filled = false
                                )
                                Spacer(modifier = Modifier.width(12.dp))

                                Text(
                                    text = folder.name,
                                    fontSize = 17.sp,
                                    color = AnoteColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                if (!isEditing) {
                                    Text(
                                        text = count.toString(),
                                        fontSize = 17.sp,
                                        color = AnoteColors.TextSecondary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = AnoteColors.TextTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.DragIndicator,
                                        contentDescription = "Arrastar para reordenar",
                                        tint = AnoteColors.TextTertiary,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .pointerInput(folder.id, customFolders.size) {
                                                detectVerticalDragGestures(
                                                    onDragStart = { dragAccum = 0f },
                                                    onDragEnd = { dragAccum = 0f },
                                                    onDragCancel = { dragAccum = 0f },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragAccum += dragAmount
                                                        val threshold = 48f
                                                        if (customIndex in customFolders.indices) {
                                                            if (dragAccum > threshold && customIndex < customFolders.lastIndex) {
                                                                onMoveFolder(customIndex, customIndex + 1)
                                                                dragAccum = 0f
                                                            } else if (dragAccum < -threshold && customIndex > 0) {
                                                                onMoveFolder(customIndex, customIndex - 1)
                                                                dragAccum = 0f
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { renameTarget = folder },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = "Renomear ${folder.name}",
                                            tint = AnoteColors.AmberDark,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            if (!isLast) {
                                HorizontalDivider(
                                    color = AnoteColors.Divider,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }

                // Trash entry (when trashCount > 0)
                if (trashCount > 0) {
                    item(key = "trash_entry") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                                .clickable { onSelectFolder("trash") }
                                .testTag("trash_folder_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    tint = AnoteColors.TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Apagadas",
                                    fontSize = 17.sp,
                                    color = AnoteColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = trashCount.toString(),
                                    fontSize = 17.sp,
                                    color = AnoteColors.TextSecondary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = AnoteColors.TextTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
            }

                // Interactive vertical scrollbar track + draggable thumb
                val canScroll = listState.canScrollForward || listState.canScrollBackward
                if (canScroll) {
                    val layoutInfo = listState.layoutInfo
                    val totalCount = layoutInfo.totalItemsCount.coerceAtLeast(1)
                    val visibleItems = layoutInfo.visibleItemsInfo
                    val visibleCount = visibleItems.size.coerceAtLeast(1)
                    val firstIndex = listState.firstVisibleItemIndex
                    val firstItemSize = visibleItems.firstOrNull()?.size?.coerceAtLeast(1) ?: 1
                    val subItemOffset = (listState.firstVisibleItemScrollOffset.toFloat() / firstItemSize.toFloat()).coerceIn(0f, 1f)
                    val thumbFraction = (visibleCount.toFloat() / totalCount.toFloat()).coerceIn(0.14f, 0.85f)
                    val maxIndex = (totalCount - visibleCount).coerceAtLeast(1)
                    val scrollProgress = ((firstIndex + subItemOffset) / maxIndex.toFloat()).coerceIn(0f, 1f)
                    val latestThumbFraction by androidx.compose.runtime.rememberUpdatedState(thumbFraction)

                    BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(20.dp)
                            .padding(vertical = 8.dp, horizontal = 3.dp)
                            .testTag("folders_scrollbar")
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val trackHeight = size.height.toFloat().coerceAtLeast(1f)
                                    val avgContentHeight = trackHeight / latestThumbFraction.coerceAtLeast(0.05f)
                                    val scrollDelta = (dragAmount / trackHeight) * avgContentHeight
                                    scope.launch {
                                        listState.scrollBy(scrollDelta)
                                    }
                                }
                            }
                    ) {
                        val trackDp = maxHeight
                        val thumbHeightDp = trackDp * thumbFraction
                        val topOffsetDp = (trackDp - thumbHeightDp) * scrollProgress
                        Box(
                            modifier = Modifier
                                .offset(y = topOffsetDp)
                                .width(5.dp)
                                .height(thumbHeightDp)
                                .align(Alignment.TopCenter)
                                .clip(CircleShape)
                                .background(AnoteColors.TextSecondary.copy(alpha = 0.45f))
                                .testTag("folders_scrollbar_thumb")
                        )
                    }
                }
            }
        }
    }

    // New Folder Modal Sheet
    if (showNewFolderSheet) {
        NewFolderSheet(
            onDismiss = { showNewFolderSheet = false },
            onSave = { name ->
                onCreateFolder(name)
                showNewFolderSheet = false
            }
        )
    }

    // Delete Folder Confirm
    deleteTargetId?.let { targetId ->
        AppleConfirmDialog(
            title = "Apagar pasta?",
            message = "Tem certeza que deseja apagar esta pasta e todas as suas notas?",
            confirmText = "Apagar",
            cancelText = "Cancelar",
            destructive = true,
            onConfirm = {
                onDeleteFolder(targetId)
                deleteTargetId = null
            },
            onCancel = { deleteTargetId = null }
        )
    }

    // Rename Folder Prompt
    renameTarget?.let { target ->
        ApplePromptDialog(
            title = "Renomear pasta",
            placeholder = "Nome da pasta",
            initialValue = target.name,
            confirmText = "OK",
            cancelText = "Cancelar",
            onConfirm = { newName ->
                if (newName.trim().isNotEmpty()) {
                    onRenameFolder(target.id, newName.trim())
                }
                renameTarget = null
            },
            onCancel = { renameTarget = null }
        )
    }

    // Settings Sheet (Catraca)
    if (showSettings) {
        SettingsSheet(
            profile = profile,
            trashCount = trashCount,
            autoSortChecklist = autoSortChecklist == true,
            onDismiss = { showSettings = false },
            onOpenProfile = {
                showSettings = false
                showProfile = true
            },
            onOpenBackup = {
                showSettings = false
                showBackupSheet = true
            },
            onToggleAutoSortChecklist = onSetAutoSortChecklist,
            onOrganizeFolders = {
                showSettings = false
                isEditing = true
            },
            onOpenTrash = {
                showSettings = false
                onSelectFolder("trash")
            }
        )
    }

    // Profile Sheet
    if (showProfile) {
        ProfileSheet(
            profile = profile,
            onDismiss = { showProfile = false },
            onSave = onSaveProfile,
            onOpenBackup = {
                showProfile = false
                showBackupSheet = true
            }
        )
    }

    // Backup Action Sheet
    if (showBackupSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBackupSheet = false },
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
                    text = "Salve uma cópia das suas pastas e notas",
                    fontSize = 13.sp,
                    color = AnoteColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable {
                                    pendingBackupKind = "save"
                                    suggestedBackupName = BackupManager.suggestBackupName()
                                    showBackupSheet = false
                                    showNamePrompt = true
                                }
                                .testTag("backup_save_device"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Salvar no aparelho", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = AnoteColors.AmberDark)
                        }
                        HorizontalDivider(color = AnoteColors.Divider)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable {
                                    pendingBackupKind = "share"
                                    suggestedBackupName = BackupManager.suggestBackupName()
                                    showBackupSheet = false
                                    showNamePrompt = true
                                }
                                .testTag("backup_share"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Compartilhar backup…", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = AnoteColors.AmberDark)
                        }
                        HorizontalDivider(color = AnoteColors.Divider)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable {
                                    showBackupSheet = false
                                    restoreFileLauncher.launch(arrayOf("application/json", "*/*"))
                                }
                                .testTag("backup_restore"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Restaurar backup…", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = AnoteColors.AmberDark)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clickable { showBackupSheet = false }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Cancelar", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AnoteColors.AmberDark)
                    }
                }
            }
        }
    }

    if (showNamePrompt) {
        ApplePromptDialog(
            title = "Nome do backup",
            placeholder = "Nome do arquivo",
            initialValue = suggestedBackupName,
            confirmText = "Continuar",
            cancelText = "Cancelar",
            onConfirm = { name ->
                showNamePrompt = false
                if (pendingBackupKind == "save") {
                    pendingBackupName = name
                    showFolderPrompt = true
                } else {
                    onShareBackup(name)
                }
            },
            onCancel = { showNamePrompt = false }
        )
    }

    if (showFolderPrompt) {
        ApplePromptDialog(
            title = "Pasta em Documentos",
            placeholder = "Nome da pasta",
            initialValue = BackupManager.DEFAULT_BACKUP_FOLDER,
            confirmText = "Salvar",
            cancelText = "Voltar",
            onConfirm = { folder ->
                showFolderPrompt = false
                onSaveBackup(pendingBackupName, folder)
            },
            onCancel = {
                showFolderPrompt = false
                showNamePrompt = true
            }
        )
    }

    if (pendingRestore != null) {
        val profilePart = if (pendingRestore.profile != null) " e o perfil (foto, nome e contatos)" else ""
        AppleConfirmDialog(
            title = "Restaurar backup?",
            message = "${pendingRestore.notes.size} nota(s), ${pendingRestore.folders.size} pasta(s)$profilePart serão somados aos atuais, sem duplicar nem apagar nada.",
            confirmText = "Restaurar",
            cancelText = "Cancelar",
            onConfirm = onConfirmRestore,
            onCancel = onCancelRestore
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewFolderSheet(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AnoteColors.BgGrouped,
        dragHandle = null
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar", color = AnoteColors.AmberDark, fontSize = 17.sp)
                }
                Text(
                    text = "Nova Pasta",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = AnoteColors.TextPrimary
                )
                val valid = folderName.trim().isNotEmpty()
                TextButton(
                    enabled = valid,
                    onClick = { onSave(folderName.trim()) },
                    modifier = Modifier.testTag("new_folder_save_button")
                ) {
                    Text(
                        "OK",
                        color = if (valid) AnoteColors.AmberDark else AnoteColors.AmberDark.copy(alpha = 0.4f),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            HorizontalDivider(color = AnoteColors.Divider)

            Box(modifier = Modifier.padding(16.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (folderName.isEmpty()) {
                                Text("Nome da Pasta", fontSize = 17.sp, color = AnoteColors.TextTertiary)
                            }
                            BasicTextField(
                                value = folderName,
                                onValueChange = { folderName = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 17.sp, color = AnoteColors.TextPrimary),
                                cursorBrush = SolidColor(AnoteColors.AmberDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_folder_input")
                            )
                        }
                        if (folderName.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(AnoteColors.TextSecondary)
                                    .clickable { folderName = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Limpar nome",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    profile: UserProfile,
    trashCount: Int,
    autoSortChecklist: Boolean,
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenBackup: () -> Unit,
    onToggleAutoSortChecklist: (Boolean) -> Unit,
    onOrganizeFolders: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val avatarBitmap = remember(profile.photo) {
        ImageUtils.decodeSampledBitmap(profile.photo, 128)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AnoteColors.BgGrouped,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.width(48.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AnoteColors.TextPrimary
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_done_button")
                ) {
                    Text(
                        text = stringResource(R.string.done),
                        color = AnoteColors.AmberDark,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            HorizontalDivider(color = AnoteColors.Divider)

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Profile entry
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                        .clickable { onOpenProfile() }
                        .testTag("settings_profile_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AnoteColors.BgGrouped)
                                .border(1.5.dp, AnoteColors.Amber, CircleShape)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(AnoteColors.Divider),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBitmap != null) {
                                val t = profile.photoTransform
                                Image(
                                    bitmap = avatarBitmap.asImageBitmap(),
                                    contentDescription = "Foto do usuário",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            if (t != null) {
                                                translationX = t.x * 0.35f
                                                translationY = t.y * 0.35f
                                                rotationZ = t.rotate
                                                scaleX = t.scale
                                                scaleY = t.scale
                                            }
                                        }
                                )
                            } else if (profile.name.trim().isNotEmpty()) {
                                Text(
                                    text = profile.name.trim().first().uppercase(),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnoteColors.TextSecondary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = AnoteColors.TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.name.trim().ifEmpty { "Perfil do Usuário" },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AnoteColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = profile.email.trim().ifEmpty {
                                    profile.phone.trim().ifEmpty { "Foto, nome e contatos" }
                                },
                                fontSize = 13.sp,
                                color = AnoteColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = AnoteColors.TextTertiary
                        )
                    }
                }

                // Preferences & actions card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBackup() }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("settings_backup_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Backup das notas", fontSize = 17.sp, color = AnoteColors.TextPrimary)
                                Text(
                                    "Salvar no aparelho, compartilhar ou restaurar",
                                    fontSize = 12.sp,
                                    color = AnoteColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AnoteColors.TextTertiary
                            )
                        }

                        HorizontalDivider(color = AnoteColors.Divider, modifier = Modifier.padding(start = 16.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "Ordenar itens marcados",
                                    fontSize = 17.sp,
                                    color = AnoteColors.TextPrimary
                                )
                                Text(
                                    "Mover itens concluídos para o final da checklist",
                                    fontSize = 12.sp,
                                    color = AnoteColors.TextSecondary
                                )
                            }
                            Switch(
                                checked = autoSortChecklist,
                                onCheckedChange = onToggleAutoSortChecklist,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = AnoteColors.AmberDark
                                ),
                                modifier = Modifier.testTag("settings_autosort_switch")
                            )
                        }

                        HorizontalDivider(color = AnoteColors.Divider, modifier = Modifier.padding(start = 16.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOrganizeFolders() }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("settings_organize_folders_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppleFolderIcon(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Organizar pastas", fontSize = 17.sp, color = AnoteColors.TextPrimary)
                                Text(
                                    "Renomear, reordenar ou apagar pastas",
                                    fontSize = 12.sp,
                                    color = AnoteColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AnoteColors.TextTertiary
                            )
                        }

                        HorizontalDivider(color = AnoteColors.Divider, modifier = Modifier.padding(start = 16.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTrash() }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("settings_trash_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = AnoteColors.TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Apagadas", fontSize = 17.sp, color = AnoteColors.TextPrimary, modifier = Modifier.weight(1f))
                            Text(
                                text = trashCount.toString(),
                                fontSize = 16.sp,
                                color = AnoteColors.TextSecondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AnoteColors.TextTertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.folderCardRowChrome(
    isFirst: Boolean,
    isLast: Boolean,
    borderColor: Color,
    backgroundColor: Color
): Modifier {
    val radius = 12.dp
    val shape = RoundedCornerShape(
        topStart = if (isFirst) radius else 0.dp,
        topEnd = if (isFirst) radius else 0.dp,
        bottomStart = if (isLast) radius else 0.dp,
        bottomEnd = if (isLast) radius else 0.dp
    )
    return this
        .clip(shape)
        .background(backgroundColor)
        .drawBehind {
            val strokePx = 1.dp.toPx()
            val half = strokePx / 2f
            val r = radius.toPx()
            val w = size.width
            val h = size.height
            when {
                isFirst && isLast -> {
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(half, half),
                        size = Size(w - strokePx, h - strokePx),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = strokePx)
                    )
                }
                isFirst -> {
                    val path = Path().apply {
                        moveTo(half, h)
                        lineTo(half, r)
                        arcTo(Rect(half, half, half + 2 * r, half + 2 * r), 180f, 90f, false)
                        lineTo(w - r - half, half)
                        arcTo(Rect(w - 2 * r - half, half, w - half, half + 2 * r), 270f, 90f, false)
                        lineTo(w - half, h)
                    }
                    drawPath(path, color = borderColor, style = Stroke(width = strokePx))
                }
                isLast -> {
                    val path = Path().apply {
                        moveTo(half, 0f)
                        lineTo(half, h - r)
                        arcTo(Rect(half, h - 2 * r - half, half + 2 * r, h - half), 180f, -90f, false)
                        lineTo(w - r - half, h - half)
                        arcTo(Rect(w - 2 * r - half, h - 2 * r - half, w - half, h - half), 90f, -90f, false)
                        lineTo(w - half, 0f)
                    }
                    drawPath(path, color = borderColor, style = Stroke(width = strokePx))
                }
                else -> {
                    drawLine(borderColor, Offset(half, 0f), Offset(half, h), strokeWidth = strokePx)
                    drawLine(borderColor, Offset(w - half, 0f), Offset(w - half, h), strokeWidth = strokePx)
                }
            }
        }
}
