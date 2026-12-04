package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RemoveCircle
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Folder
import com.example.data.model.UserProfile
import com.example.ui.components.AppWatermark
import com.example.ui.components.AppleConfirmDialog
import com.example.ui.components.AppleFolderIcon
import com.example.ui.components.ApplePromptDialog
import com.example.ui.components.ProfileSheet
import com.example.ui.theme.AnoteColors
import com.example.utils.BackupManager
import com.example.utils.ImageUtils
import com.example.utils.ParsedBackup
import java.time.LocalTime

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    folders: List<Folder>,
    profile: UserProfile,
    trashCount: Int,
    pendingRestore: ParsedBackup?,
    getFolderNoteCount: (String) -> Int,
    onSelectFolder: (String) -> Unit,
    onNewNote: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onMoveFolder: (Int, Int) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onSaveProfile: (UserProfile) -> Unit,
    onSaveBackup: (name: String, folder: String) -> Unit,
    onShareBackup: (name: String) -> Unit,
    onPickRestoreFile: (android.net.Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var isEditing by remember { mutableStateOf(false) }
    var showNewFolderSheet by remember { mutableStateOf(false) }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<Folder?>(null) }
    var showProfile by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var pendingBackupKind by remember { mutableStateOf<String?>(null) } // "save" | "share"
    var showNamePrompt by remember { mutableStateOf(false) }
    var showFolderPrompt by remember { mutableStateOf(false) }
    var suggestedBackupName by remember { mutableStateOf("") }
    var pendingBackupName by remember { mutableStateOf("") }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickRestoreFile(uri)
        }
    }

    val movableFolders = remember(folders) { folders.filter { !it.isSystemRoot } }
    val folderCount = movableFolders.size

    val greeting = remember {
        val h = LocalTime.now().hour
        when {
            h in 5..11 -> "Bom dia"
            h in 12..17 -> "Boa tarde"
            else -> "Boa noite"
        }
    }
    val avatarBitmap = remember(profile.photo) {
        ImageUtils.decodeSampledBitmap(profile.photo, 256)
    }

    Scaffold(
        containerColor = AnoteColors.BgGrouped,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar with amber ring
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(AnoteColors.BgGrouped)
                        .border(2.dp, AnoteColors.Amber, CircleShape)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(AnoteColors.Divider)
                        .clickable { showProfile = true }
                        .testTag("avatar_profile_button"),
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
                                        translationX = t.x * 0.4f
                                        translationY = t.y * 0.4f
                                        rotationZ = t.rotate
                                        scaleX = t.scale
                                        scaleY = t.scale
                                    }
                                }
                        )
                    } else if (profile.name.trim().isNotEmpty()) {
                        Text(
                            text = profile.name.trim().first().uppercase(),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AnoteColors.TextSecondary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "Abrir perfil",
                            tint = AnoteColors.TextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val firstName = profile.name.trim().split(" ").firstOrNull().orEmpty()
                    Text(
                        text = if (firstName.isNotEmpty()) "$greeting, $firstName" else greeting,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AnoteColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (profile.name.trim().isNotEmpty()) "seja bem-vindo de volta" else "seja bem-vindo",
                        fontSize = 12.sp,
                        color = AnoteColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TextButton(
                    onClick = { isEditing = !isEditing },
                    modifier = Modifier.testTag("folders_edit_button")
                ) {
                    Text(
                        text = if (isEditing) "OK" else "Editar",
                        fontSize = 17.sp,
                        color = AnoteColors.AmberDark
                    )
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showNewFolderSheet = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("new_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = "Nova pasta",
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = folderCount.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AnoteColors.AmberDark
                        )
                    }

                    IconButton(
                        onClick = onNewNote,
                        modifier = Modifier.testTag("folders_new_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = "Nova nota",
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(28.dp)
                        )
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
                size = 250.dp,
                markOpacity = 0.10f,
                taglineOpacity = 0.40f
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                item {
                    Text(
                        text = "Pastas",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = AnoteColors.TextPrimary,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 14.dp)
                    )
                    Text(
                        text = "NESTE PHONE",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AnoteColors.TextSecondary,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )
                }

                // Folders grouped card
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                    ) {
                        Column {
                            folders.forEachIndexed { index, folder ->
                                val isDefault = folder.id == "all" || folder.id == "notas"
                                val count = getFolderNoteCount(folder.id)
                                val movableIdx = movableFolders.indexOfFirst { it.id == folder.id }
                                var dragAccum by remember(folder.id) { mutableFloatStateOf(0f) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (isEditing && !isDefault) {
                                                    renameTarget = folder
                                                } else if (!isEditing) {
                                                    onSelectFolder(folder.id)
                                                }
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                isEditing = true
                                            }
                                        )
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .testTag("folder_row_${folder.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isEditing && !isDefault) {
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

                                    AppleFolderIcon(modifier = Modifier.size(24.dp))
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
                                    } else if (!isDefault) {
                                        Icon(
                                            imageVector = Icons.Filled.DragIndicator,
                                            contentDescription = "Arrastar para reordenar",
                                            tint = AnoteColors.TextTertiary,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .pointerInput(folder.id, movableFolders.size) {
                                                    detectVerticalDragGestures(
                                                        onDragStart = { dragAccum = 0f },
                                                        onDragEnd = { dragAccum = 0f },
                                                        onDragCancel = { dragAccum = 0f },
                                                        onVerticalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragAccum += dragAmount
                                                            val threshold = 48f
                                                            val curIdx = movableFolders.indexOfFirst { it.id == folder.id }
                                                            if (curIdx >= 0) {
                                                                if (dragAccum > threshold && curIdx < movableFolders.lastIndex) {
                                                                    onMoveFolder(curIdx, curIdx + 1)
                                                                    dragAccum = 0f
                                                                } else if (dragAccum < -threshold && curIdx > 0) {
                                                                    onMoveFolder(curIdx, curIdx - 1)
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

                                if (index < folders.lastIndex) {
                                    HorizontalDivider(
                                        color = AnoteColors.Divider,
                                        modifier = Modifier.padding(start = if (isEditing && !isDefault) 82.dp else 52.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Trash entry (when trashCount > 0)
                if (trashCount > 0) {
                    item {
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

                item { Spacer(modifier = Modifier.height(24.dp)) }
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
