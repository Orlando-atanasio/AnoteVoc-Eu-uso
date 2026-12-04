package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.BodySpan
import com.example.data.model.ChecklistItem
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.data.model.NoteFormat
import com.example.data.model.TableData
import com.example.data.model.TextHierarchy
import com.example.ui.components.AppleConfirmDialog
import com.example.ui.components.CameraCaptureModal
import com.example.ui.components.PasscodePromptDialog
import com.example.ui.components.SetPasswordSheet
import com.example.ui.components.TableEditorCard
import com.example.ui.components.TextColorSheet
import com.example.ui.components.TextFormatSheet
import com.example.ui.theme.AnoteColors
import com.example.utils.ImageUtils
import com.example.utils.RichTextSpans
import com.example.utils.ShareUtils
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FONT_SIZES = listOf(17, 18, 19, 20, 21, 22, 23, 24, 25)

@Composable
fun NoteEditorScreen(
    note: Note,
    folderName: String,
    movableFolders: List<Folder>,
    autoSortChecklist: Boolean?,
    canUndo: Boolean,
    canRedo: Boolean,
    editorRevision: Int,
    onBack: () -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateBodyAndSpans: (String, List<BodySpan>?, String) -> Unit,
    onUpdateFormat: (NoteFormat) -> Unit,
    onUpdatePageBackground: (String?) -> Unit,
    onUpdatePageColor: (String?) -> Unit,
    onUpdateChecklist: (List<ChecklistItem>?) -> Unit,
    onUpdateTable: (TableData?) -> Unit,
    onAttachScan: (String?) -> Unit,
    onTogglePin: () -> Unit,
    onLockNoteWithPassword: (password: String, hint: String) -> Unit,
    onVerifyAndRemoveLock: suspend (String) -> Boolean,
    onDeleteNote: () -> Unit,
    onMoveNote: (String) -> Unit,
    onNewNote: () -> Unit,
    onSetAutoSortChecklist: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showFontSizeMenu by remember { mutableStateOf(false) }
    var showActionMenu by remember { mutableStateOf(false) }
    var showFormattingSheet by remember { mutableStateOf(false) }
    var showColorSheet by remember { mutableStateOf(false) }
    var colorScope by remember { mutableStateOf("selection") }
    var colorHint by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var showScanViewer by remember { mutableStateOf(false) }
    var showSetPassword by remember { mutableStateOf(false) }
    var showUnlockToRemove by remember { mutableStateOf(false) }
    var unlockError by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAutoSortAlert by remember { mutableStateOf(false) }
    var showMoveModal by remember { mutableStateOf(false) }
    var isToolbarExpanded by remember { mutableStateOf(true) }

    // Session-only font size (resets to 17 per note)
    var fontSizeSp by remember(note.id) { mutableIntStateOf(17) }

    // Format persisted per note
    val format = note.format ?: NoteFormat()
    val hierarchy = TextHierarchy.fromKey(format.hierarchy)
    val isBold = format.bold
    val isItalic = format.italic
    val isUnderline = format.underline
    val isStrikethrough = format.strikethrough

    // In-note search
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var searchIndex by remember { mutableIntStateOf(0) }
    val searchMatches = remember(searchText, note.body) {
        if (searchText.isEmpty()) emptyList()
        else {
            val q = searchText.lowercase()
            val bodyLower = note.body.lowercase()
            val list = mutableListOf<Int>()
            var idx = bodyLower.indexOf(q)
            while (idx >= 0 && list.size < 200) {
                list.add(idx)
                idx = bodyLower.indexOf(q, idx + 1)
            }
            list
        }
    }

    // Checklist new item state
    var newChecklistText by remember(note.id) { mutableStateOf("") }
    val newChecklistFocus = remember { FocusRequester() }

    // Camera permission launcher
    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showScanner = true
        } else {
            onShowToast("Permissão da câmera negada.")
        }
    }

    fun openScannerWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) showScanner = true
        else cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }

    val defaultTextColor = AnoteColors.TextPrimary
    val isDarkTheme = AnoteColors.isDark

    // Rich body TextFieldValue synchronized with spans + selection
    var bodyFieldValue by remember(note.id) {
        mutableStateOf(
            TextFieldValue(
                annotatedString = RichTextSpans.toAnnotatedString(
                    note.body,
                    note.bodySpans,
                    isBold,
                    isItalic,
                    isUnderline,
                    isStrikethrough,
                    defaultTextColor = defaultTextColor
                ),
                selection = TextRange(note.body.length)
            )
        )
    }

    // Sync from external changes (undo/redo, whole-text color, note switch, theme change)
    LaunchedEffect(note.id, editorRevision, note.body, note.bodySpans, isBold, isItalic, isUnderline, isStrikethrough, isDarkTheme) {
        val currentText = bodyFieldValue.text
        val nextAnnotated = RichTextSpans.toAnnotatedString(
            note.body,
            note.bodySpans,
            isBold,
            isItalic,
            isUnderline,
            isStrikethrough,
            defaultTextColor = defaultTextColor
        )
        if (currentText != note.body || bodyFieldValue.annotatedString != nextAnnotated) {
            val safeSel = TextRange(
                bodyFieldValue.selection.start.coerceIn(0, note.body.length),
                bodyFieldValue.selection.end.coerceIn(0, note.body.length)
            )
            bodyFieldValue = TextFieldValue(annotatedString = nextAnnotated, selection = safeSel)
        }
    }

    fun applyListEnterContinuation(oldText: String, newText: String, newCursor: Int): Pair<String, Int>? {
        // Detect single newline inserted at newCursor - 1
        if (newText.length != oldText.length + 1) return null
        val insertedAt = newCursor - 1
        if (insertedAt !in newText.indices || newText[insertedAt] != '\n') return null

        val lineStart = oldText.lastIndexOf('\n', insertedAt - 1) + 1
        val lineEnd = oldText.indexOf('\n', insertedAt).let { if (it < 0) oldText.length else it }
        val line = oldText.substring(lineStart, lineEnd)
        val regex = Regex("^(•|—|\\d+\\.)\\s")
        val match = regex.find(line) ?: return null
        val marker = match.groupValues[1]
        val contentAfter = line.substring(match.value.length).trim()
        return if (contentAfter.isEmpty()) {
            // Empty list item -> exit list by stripping marker
            val before = oldText.substring(0, lineStart)
            val after = oldText.substring(lineEnd)
            val combined = before + after
            combined to lineStart
        } else {
            val nextPrefix = when (marker) {
                "•" -> "• "
                "—" -> "— "
                else -> {
                    val num = marker.removeSuffix(".").toIntOrNull() ?: 1
                    "${num + 1}. "
                }
            }
            val updated = newText.substring(0, newCursor) + nextPrefix + newText.substring(newCursor)
            updated to (newCursor + nextPrefix.length)
        }
    }

    fun insertSnippetAtCaret(snippet: String) {
        val text = bodyFieldValue.text
        val selStart = bodyFieldValue.selection.min.coerceIn(0, text.length)
        val selEnd = bodyFieldValue.selection.max.coerceIn(selStart, text.length)
        val nextText = text.substring(0, selStart) + snippet + text.substring(selEnd)
        val nextSpans = RichTextSpans.reconcileEditedText(text, note.bodySpans, nextText)
        val nextPos = selStart + snippet.length
        bodyFieldValue = TextFieldValue(
            annotatedString = RichTextSpans.toAnnotatedString(
                nextText, nextSpans, isBold, isItalic, isUnderline, isStrikethrough, defaultTextColor = defaultTextColor
            ),
            selection = TextRange(nextPos)
        )
        onUpdateBodyAndSpans(nextText, nextSpans, "discrete")
    }

    fun indentCurrentLine(addSpaces: Boolean) {
        val text = bodyFieldValue.text
        val caret = bodyFieldValue.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', caret - 1) + 1
        if (addSpaces) {
            val nextText = text.substring(0, lineStart) + "  " + text.substring(lineStart)
            val nextSpans = RichTextSpans.reconcileEditedText(text, note.bodySpans, nextText)
            val nextCursor = (caret + 2).coerceIn(0, nextText.length)
            bodyFieldValue = TextFieldValue(
                annotatedString = RichTextSpans.toAnnotatedString(
                    nextText, nextSpans, isBold, isItalic, isUnderline, isStrikethrough, defaultTextColor = defaultTextColor
                ),
                selection = TextRange(nextCursor)
            )
            onUpdateBodyAndSpans(nextText, nextSpans, "discrete")
        } else {
            var remove = 0
            if (lineStart < text.length && text[lineStart] == ' ') remove++
            if (lineStart + 1 < text.length && text[lineStart + 1] == ' ') remove++
            if (remove > 0) {
                val nextText = text.substring(0, lineStart) + text.substring(lineStart + remove)
                val nextSpans = RichTextSpans.reconcileEditedText(text, note.bodySpans, nextText)
                val nextCursor = (caret - remove).coerceAtLeast(lineStart)
                bodyFieldValue = TextFieldValue(
                    annotatedString = RichTextSpans.toAnnotatedString(
                        nextText, nextSpans, isBold, isItalic, isUnderline, isStrikethrough, defaultTextColor = defaultTextColor
                    ),
                    selection = TextRange(nextCursor)
                )
                onUpdateBodyAndSpans(nextText, nextSpans, "discrete")
            }
        }
    }

    val pageLightBg = remember(note.pageColor, isDarkTheme) {
        note.pageColor?.let { RichTextSpans.mixForTheme(it, isDarkTheme, 0.82f, 0.78f) } ?: AnoteColors.BgCard
    }

    val formattedDateLine = remember(note.updatedAt, note.timeFormatted) {
        val instant = runCatching { Instant.parse(note.updatedAt) }.getOrNull()
        if (instant == null) {
            "Hoje às ${note.timeFormatted}"
        } else {
            val ldt = LocalDateTime.ofInstant(instant, ZoneId.systemDefault())
            val fmt = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("pt", "BR"))
            "${ldt.format(fmt)} às ${note.timeFormatted}"
        }
    }

    val titleFontSize = when (hierarchy) {
        TextHierarchy.TITLE -> 28.sp
        TextHierarchy.HEADING -> 22.sp
        TextHierarchy.SUBHEADING -> 20.sp
        TextHierarchy.BODY -> 17.sp
    }
    val titleFontWeight = when {
        isBold -> FontWeight.Black
        hierarchy == TextHierarchy.TITLE || hierarchy == TextHierarchy.HEADING -> FontWeight.Bold
        hierarchy == TextHierarchy.SUBHEADING -> FontWeight.SemiBold
        else -> FontWeight.Normal
    }

    val lineSpacingPx = with(LocalDensity.current) { 28.sp.toPx() }
    val showLines = note.pageBackground == "lines"

    val scanBitmap = remember(note.scanDataUrl) {
        ImageUtils.decodeSampledBitmap(note.scanDataUrl, 800)
    }

    Scaffold(
        containerColor = pageLightBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.background(pageLightBg).statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                            .testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Voltar para a lista",
                            tint = AnoteColors.AmberDark,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = folderName,
                            fontSize = 17.sp,
                            color = AnoteColors.AmberDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Font size picker
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AnoteColors.BgCard)
                                    .border(1.dp, AnoteColors.Amber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                    .clickable { showFontSizeMenu = true }
                                    .padding(horizontal = 8.dp)
                                    .testTag("font_size_picker_button")
                            ) {
                                Text(
                                    text = fontSizeSp.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnoteColors.TextPrimary
                                )
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "Tamanho da letra",
                                    tint = AnoteColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showFontSizeMenu,
                                onDismissRequest = { showFontSizeMenu = false },
                                containerColor = AnoteColors.BgCard
                            ) {
                                FONT_SIZES.forEach { sz ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(sz.toString(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                                if (sz == 17) {
                                                    Text("Padrão", fontSize = 11.sp, color = AnoteColors.TextSecondary)
                                                } else if (sz == fontSizeSp) {
                                                    Text("✓", fontSize = 13.sp, color = AnoteColors.AmberDark)
                                                }
                                            }
                                        },
                                        onClick = {
                                            fontSizeSp = sz
                                            showFontSizeMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier.size(38.dp).testTag("editor_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Desfazer",
                                tint = AnoteColors.AmberDark.copy(alpha = if (canUndo) 1f else 0.3f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier.size(38.dp).testTag("editor_redo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Refazer",
                                tint = AnoteColors.AmberDark.copy(alpha = if (canRedo) 1f else 0.3f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val text = ShareUtils.buildShareText(note)
                                if (text.isEmpty()) {
                                    onShowToast("Nada para compartilhar nesta nota")
                                } else {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, note.title)
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Compartilhar Nota"))
                                }
                            },
                            modifier = Modifier.size(38.dp).testTag("editor_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.IosShare,
                                contentDescription = "Compartilhar nota",
                                tint = AnoteColors.AmberDark,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showActionMenu = true },
                                modifier = Modifier.size(38.dp).testTag("editor_more_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .border(1.5.dp, AnoteColors.AmberDark, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreHoriz,
                                        contentDescription = "Mais opções",
                                        tint = AnoteColors.AmberDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showActionMenu,
                                onDismissRequest = { showActionMenu = false },
                                containerColor = AnoteColors.BgCard,
                                modifier = Modifier.width(240.dp)
                            ) {
                                // Top 3 actions row: Escanear | Fixar | Bloquear
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                showActionMenu = false
                                                openScannerWithPermission()
                                            }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = AnoteColors.TextPrimary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("Escanear", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                    VerticalDivider(modifier = Modifier.height(42.dp), color = AnoteColors.Divider)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                showActionMenu = false
                                                onTogglePin()
                                            }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.PushPin,
                                            contentDescription = null,
                                            tint = if (note.isPinned) AnoteColors.OrangePin else AnoteColors.TextPrimary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(if (note.isPinned) "Desafixar" else "Fixar", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                    VerticalDivider(modifier = Modifier.height(42.dp), color = AnoteColors.Divider)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                showActionMenu = false
                                                if (note.isLocked) {
                                                    unlockError = false
                                                    showUnlockToRemove = true
                                                } else {
                                                    showSetPassword = true
                                                }
                                            }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = if (note.isLocked) AnoteColors.AmberDark else AnoteColors.TextPrimary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(if (note.isLocked) "Bloqueada" else "Bloquear", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                                HorizontalDivider(color = AnoteColors.Divider)
                                DropdownMenuItem(
                                    text = { Text("Buscar na Nota", fontSize = 16.sp) },
                                    trailingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = AnoteColors.TextSecondary) },
                                    onClick = {
                                        showActionMenu = false
                                        isSearchOpen = true
                                        searchText = ""
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Mover Nota", fontSize = 16.sp) },
                                    trailingIcon = { Icon(Icons.Filled.Folder, contentDescription = null, tint = AnoteColors.TextSecondary) },
                                    onClick = {
                                        showActionMenu = false
                                        showMoveModal = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Linhas", fontSize = 16.sp) },
                                    trailingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null, tint = AnoteColors.TextSecondary) },
                                    onClick = {
                                        showActionMenu = false
                                        onUpdatePageBackground(if (showLines) null else "lines")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Apagar", fontSize = 16.sp, color = AnoteColors.RedDelete) },
                                    trailingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = AnoteColors.RedDelete) },
                                    onClick = {
                                        showActionMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }

                        TextButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("editor_ok_button")
                        ) {
                            Text("OK", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AnoteColors.AmberDark)
                        }
                    }
                }
                HorizontalDivider(color = AnoteColors.Divider)

                // In-note Search Bar
                if (isSearchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AnoteColors.BgGrouped)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = AnoteColors.TextSecondary, modifier = Modifier.size(18.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AnoteColors.BgCard)
                                .border(1.dp, AnoteColors.Divider, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            if (searchText.isEmpty()) {
                                Text("Buscar nesta nota", fontSize = 15.sp, color = AnoteColors.TextSecondary)
                            }
                            BasicTextField(
                                value = searchText,
                                onValueChange = {
                                    searchText = it
                                    searchIndex = 0
                                },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 15.sp, color = AnoteColors.TextPrimary),
                                cursorBrush = SolidColor(AnoteColors.AmberDark),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchText.isNotEmpty()) {
                            Text(
                                text = if (searchMatches.isNotEmpty()) "${searchIndex + 1}/${searchMatches.size}" else "0",
                                fontSize = 12.sp,
                                color = AnoteColors.TextSecondary
                            )
                            if (searchMatches.isNotEmpty()) {
                                Text(
                                    text = "Próxima",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AnoteColors.AmberDark,
                                    modifier = Modifier.clickable {
                                        val next = (searchIndex + 1) % searchMatches.size
                                        searchIndex = next
                                        val start = searchMatches[next]
                                        val end = (start + searchText.length).coerceAtMost(bodyFieldValue.text.length)
                                        bodyFieldValue = bodyFieldValue.copy(selection = TextRange(start, end))
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { isSearchOpen = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Fechar busca", tint = AnoteColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = AnoteColors.Divider)
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                if (isToolbarExpanded) {
                    // Keyboard Accessory Expanded Bar
                    HorizontalDivider(color = AnoteColors.TextTertiary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(AnoteColors.BgAccessory.copy(alpha = 0.94f))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                if (note.table == null) {
                                    onUpdateTable(TableData(listOf("", ""), listOf(listOf("", ""), listOf("", ""))))
                                }
                            },
                            modifier = Modifier.testTag("toolbar_table_button")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = "Tabela", tint = AnoteColors.TextPrimary.copy(alpha = 0.8f))
                        }

                        TextButton(
                            onClick = { showFormattingSheet = true },
                            modifier = Modifier.testTag("toolbar_format_button")
                        ) {
                            Text(
                                text = "Aa",
                                fontFamily = FontFamily.Serif,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AnoteColors.TextPrimary.copy(alpha = 0.85f)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (note.checklist.isNullOrEmpty()) {
                                    onUpdateChecklist(listOf(ChecklistItem("item-${System.currentTimeMillis()}", "", false)))
                                }
                            },
                            modifier = Modifier.testTag("toolbar_checklist_button")
                        ) {
                            Icon(Icons.Filled.CheckCircleOutline, contentDescription = "Checklist", tint = AnoteColors.TextPrimary.copy(alpha = 0.8f))
                        }

                        IconButton(
                            onClick = { openScannerWithPermission() },
                            modifier = Modifier.testTag("toolbar_scanner_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Câmera e Scanner", tint = AnoteColors.TextPrimary.copy(alpha = 0.8f))
                        }

                        IconButton(
                            onClick = {
                                colorHint = ""
                                showColorSheet = true
                            },
                            modifier = Modifier.testTag("toolbar_color_button")
                        ) {
                            Icon(Icons.Filled.Create, contentDescription = "Cor do texto e marca-texto", tint = AnoteColors.TextPrimary.copy(alpha = 0.8f))
                        }

                        IconButton(
                            onClick = { isToolbarExpanded = false },
                            modifier = Modifier.testTag("toolbar_collapse_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Ocultar barra", tint = AnoteColors.TextPrimary.copy(alpha = 0.55f))
                        }
                    }
                } else {
                    // Collapsed Floating '+' + Default Bottom Toolbar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .shadow(4.dp, CircleShape)
                                .clip(CircleShape)
                                .background(AnoteColors.TextSecondary.copy(alpha = 0.85f))
                                .clickable { isToolbarExpanded = true }
                                .testTag("toolbar_expand_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Expandir ferramentas", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }

                    HorizontalDivider(color = AnoteColors.Divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .background(AnoteColors.BgToolbar.copy(alpha = 0.95f))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = {
                            if (note.checklist.isNullOrEmpty()) {
                                onUpdateChecklist(listOf(ChecklistItem("item-${System.currentTimeMillis()}", "", false)))
                            }
                        }) {
                            Icon(Icons.Filled.CheckBox, contentDescription = "Inserir checklist", tint = AnoteColors.AmberDark)
                        }
                        IconButton(onClick = { openScannerWithPermission() }) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Abrir câmera", tint = AnoteColors.AmberDark)
                        }
                        IconButton(onClick = {
                            colorHint = ""
                            showColorSheet = true
                        }) {
                            Icon(Icons.Filled.Create, contentDescription = "Cor do texto e marca-texto", tint = AnoteColors.AmberDark)
                        }
                        IconButton(onClick = onNewNote) {
                            Icon(Icons.Filled.EditNote, contentDescription = "Criar nova nota", tint = AnoteColors.AmberDark, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(pageLightBg)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Note Title
            val titleDecorations = buildList {
                if (isUnderline) add(TextDecoration.Underline)
                if (isStrikethrough) add(TextDecoration.LineThrough)
            }
            val titleDec = when {
                titleDecorations.isEmpty() -> null
                titleDecorations.size == 1 -> titleDecorations.first()
                else -> TextDecoration.combine(titleDecorations)
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                if (note.title.isEmpty()) {
                    Text(
                        text = "Título",
                        fontSize = titleFontSize,
                        fontWeight = titleFontWeight,
                        color = AnoteColors.TextSecondary
                    )
                }
                BasicTextField(
                    value = note.title,
                    onValueChange = onUpdateTitle,
                    textStyle = TextStyle(
                        fontSize = titleFontSize,
                        fontWeight = titleFontWeight,
                        fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = titleDec,
                        color = AnoteColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(AnoteColors.AmberDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formattedDateLine,
                fontSize = 13.sp,
                color = AnoteColors.TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Checklist
            val checklist = note.checklist
            if (!checklist.isNullOrEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    checklist.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (item.checked) AnoteColors.Amber else AnoteColors.BgCard)
                                    .border(
                                        width = if (item.checked) 0.dp else 1.2.dp,
                                        color = if (item.checked) Color.Transparent else AnoteColors.TextTertiary,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        if (autoSortChecklist == null) {
                                            showAutoSortAlert = true
                                        }
                                        val toggled = checklist.map {
                                            if (it.id == item.id) it.copy(checked = !it.checked) else it
                                        }
                                        val finalChecklist = if (autoSortChecklist == true) {
                                            toggled.filter { !it.checked } + toggled.filter { it.checked }
                                        } else toggled
                                        onUpdateChecklist(finalChecklist)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.checked) {
                                    Icon(Icons.Filled.Check, contentDescription = "Marcado", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                if (item.text.isEmpty()) {
                                    Text("Item", fontSize = 17.sp, color = AnoteColors.TextTertiary)
                                }
                                BasicTextField(
                                    value = item.text,
                                    onValueChange = { next ->
                                        val updated = checklist.map {
                                            if (it.id == item.id) it.copy(text = next) else it
                                        }
                                        onUpdateChecklist(updated)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = {
                                        runCatching { newChecklistFocus.requestFocus() }
                                    }),
                                    textStyle = TextStyle(
                                        fontSize = 17.sp,
                                        color = if (item.checked) AnoteColors.TextSecondary else AnoteColors.TextPrimary,
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else null
                                    ),
                                    cursorBrush = SolidColor(AnoteColors.AmberDark),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Text(
                                text = "×",
                                fontSize = 20.sp,
                                color = AnoteColors.TextTertiary,
                                modifier = Modifier
                                    .clickable {
                                        val remaining = checklist.filter { it.id != item.id }
                                        onUpdateChecklist(remaining.takeIf { it.isNotEmpty() })
                                    }
                                    .padding(horizontal = 6.dp)
                            )
                        }
                    }

                    // Add new checklist item row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(1.2.dp, AnoteColors.TextTertiary.copy(alpha = 0.5f), CircleShape)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (newChecklistText.isEmpty()) {
                                Text(
                                    text = "Novo item... (Enter para adicionar)",
                                    fontSize = 17.sp,
                                    color = AnoteColors.TextTertiary
                                )
                            }
                            BasicTextField(
                                value = newChecklistText,
                                onValueChange = { newChecklistText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    val trimmed = newChecklistText.trim()
                                    if (trimmed.isNotEmpty()) {
                                        val newItem = ChecklistItem(
                                            id = "item-${System.currentTimeMillis()}-${(100..999).random()}",
                                            text = trimmed,
                                            checked = false
                                        )
                                        onUpdateChecklist(checklist + newItem)
                                        newChecklistText = ""
                                    }
                                }),
                                textStyle = TextStyle(fontSize = 17.sp, color = AnoteColors.TextPrimary),
                                cursorBrush = SolidColor(AnoteColors.AmberDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(newChecklistFocus)
                            )
                        }
                    }
                }
            }

            // Interactive Table
            if (note.table != null) {
                TableEditorCard(
                    table = note.table,
                    onChange = { onUpdateTable(it) },
                    onRemove = { onUpdateTable(null) }
                )
            }

            // Subtitle if any
            if (!note.subtitle.isNullOrBlank()) {
                Text(
                    text = note.subtitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = AnoteColors.TextPrimary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                )
            }

            // Scanned Document Card
            if (scanBitmap != null) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AnoteColors.BgGrouped,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                            .clickable { showScanViewer = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                bitmap = scanBitmap.asImageBitmap(),
                                contentDescription = "Documento escaneado",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 48.dp, height = 64.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(4.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Documento Escaneado (1 pág.)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnoteColors.TextPrimary
                                )
                                Text(
                                    text = "Toque para visualizar",
                                    fontSize = 13.sp,
                                    color = AnoteColors.TextSecondary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { onAttachScan(null) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("×", color = Color.White, fontSize = 14.sp, lineHeight = 14.sp)
                    }
                }
            }

            // Rich Body Editor with optional ruled lines
            val bodyLineHeight = if (showLines) 28.sp else (fontSizeSp * 1.45f).sp
            val bodyDecorations = buildList {
                if (isUnderline) add(TextDecoration.Underline)
                if (isStrikethrough) add(TextDecoration.LineThrough)
            }
            val bodyDec = when {
                bodyDecorations.isEmpty() -> null
                bodyDecorations.size == 1 -> bodyDecorations.first()
                else -> TextDecoration.combine(bodyDecorations)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 360.dp)
                    .then(
                        if (showLines) {
                            Modifier.drawBehind {
                                if (size.width <= 0f || size.height <= 0f) return@drawBehind
                                val step = lineSpacingPx
                                if (step > 0f) {
                                    var y = step
                                    while (y < size.height) {
                                        drawLine(
                                            color = AnoteColors.Divider,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                        y += step
                                    }
                                }
                            }
                        } else Modifier
                    )
            ) {
                if (bodyFieldValue.text.isEmpty()) {
                    Text(
                        text = "Comece a digitar...",
                        fontSize = fontSizeSp.sp,
                        lineHeight = bodyLineHeight,
                        color = AnoteColors.TextSecondary
                    )
                }
                BasicTextField(
                    value = bodyFieldValue,
                    onValueChange = { incoming ->
                        val oldText = bodyFieldValue.text
                        val newText = incoming.text
                        if (newText == oldText) {
                            // Selection or cursor movement only
                            bodyFieldValue = incoming.copy(annotatedString = bodyFieldValue.annotatedString)
                            return@BasicTextField
                        }

                        // Check list continuation on Enter
                        val listResult = applyListEnterContinuation(oldText, newText, incoming.selection.start)
                        if (listResult != null) {
                            val (finalText, finalCursor) = listResult
                            val nextSpans = RichTextSpans.reconcileEditedText(oldText, note.bodySpans, finalText)
                            bodyFieldValue = TextFieldValue(
                                annotatedString = RichTextSpans.toAnnotatedString(
                                    finalText, nextSpans, isBold, isItalic, isUnderline, isStrikethrough, defaultTextColor = defaultTextColor
                                ),
                                selection = TextRange(finalCursor)
                            )
                            onUpdateBodyAndSpans(finalText, nextSpans, "discrete")
                        } else {
                            val nextSpans = RichTextSpans.reconcileEditedText(oldText, note.bodySpans, newText)
                            bodyFieldValue = TextFieldValue(
                                annotatedString = RichTextSpans.toAnnotatedString(
                                    newText, nextSpans, isBold, isItalic, isUnderline, isStrikethrough, defaultTextColor = defaultTextColor
                                ),
                                selection = incoming.selection
                            )
                            onUpdateBodyAndSpans(newText, nextSpans, "typing")
                        }
                    },
                    textStyle = TextStyle(
                        fontSize = fontSizeSp.sp,
                        lineHeight = bodyLineHeight,
                        fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = bodyDec,
                        color = AnoteColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(AnoteColors.AmberDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 360.dp)
                        .testTag("editor_body_input")
                )
            }
        }
    }

    // Formatting Bottom Sheet
    if (showFormattingSheet) {
        TextFormatSheet(
            currentHierarchy = hierarchy,
            isBold = isBold,
            isItalic = isItalic,
            isUnderline = isUnderline,
            isStrikethrough = isStrikethrough,
            onSelectHierarchy = { h -> onUpdateFormat(format.copy(hierarchy = h.key)) },
            onToggleBold = { onUpdateFormat(format.copy(bold = !isBold)) },
            onToggleItalic = { onUpdateFormat(format.copy(italic = !isItalic)) },
            onToggleUnderline = { onUpdateFormat(format.copy(underline = !isUnderline)) },
            onToggleStrikethrough = { onUpdateFormat(format.copy(strikethrough = !isStrikethrough)) },
            onInsertBulletList = {
                insertSnippetAtCaret("• ")
                showFormattingSheet = false
            },
            onInsertDashList = {
                insertSnippetAtCaret("— ")
                showFormattingSheet = false
            },
            onInsertNumberedList = {
                insertSnippetAtCaret("1. ")
                showFormattingSheet = false
            },
            onOutdent = {
                indentCurrentLine(addSpaces = false)
                showFormattingSheet = false
            },
            onIndent = {
                indentCurrentLine(addSpaces = true)
                showFormattingSheet = false
            },
            onDismiss = { showFormattingSheet = false }
        )
    }

    // Color & Highlight Sheet
    if (showColorSheet) {
        TextColorSheet(
            scope = colorScope,
            hint = colorHint,
            pageColor = note.pageColor,
            onScopeChange = {
                colorScope = it
                colorHint = ""
            },
            onPick = { kind, hex ->
                colorHint = ""
                val text = bodyFieldValue.text
                if (colorScope == "all") {
                    val src = if (!note.bodySpans.isNullOrEmpty()) note.bodySpans
                    else if (text.isNotEmpty()) listOf(BodySpan(text)) else emptyList()
                    if (src.isEmpty()) {
                        colorHint = "Escreva algo na nota primeiro."
                    } else {
                        val updated = src.map { s ->
                            if (kind == "color") s.copy(color = hex) else s.copy(bg = hex)
                        }
                        onUpdateBodyAndSpans(text, RichTextSpans.mergeSpans(updated), "discrete")
                        showColorSheet = false
                    }
                } else {
                    val selStart = bodyFieldValue.selection.min
                    val selEnd = bodyFieldValue.selection.max
                    if (selEnd <= selStart) {
                        colorHint = "Selecione um trecho no texto e toque na cor."
                    } else {
                        val styled = RichTextSpans.styleRange(
                            note.bodySpans, text, selStart, selEnd, kind, hex
                        )
                        onUpdateBodyAndSpans(text, styled, "discrete")
                        showColorSheet = false
                    }
                }
            },
            onClear = {
                colorHint = ""
                val text = bodyFieldValue.text
                if (colorScope == "all") {
                    onUpdateBodyAndSpans(text, null, "discrete")
                    showColorSheet = false
                } else {
                    val selStart = bodyFieldValue.selection.min
                    val selEnd = bodyFieldValue.selection.max
                    if (selEnd <= selStart) {
                        colorHint = "Selecione um trecho no texto para limpar."
                    } else {
                        val noColor = RichTextSpans.styleRange(
                            note.bodySpans, text, selStart, selEnd, "color", null
                        )
                        val cleared = RichTextSpans.styleRange(
                            noColor, text, selStart, selEnd, "bg", null
                        )
                        val hasStyles = cleared?.any { it.color != null || it.bg != null } == true
                        onUpdateBodyAndSpans(text, if (hasStyles) cleared else null, "discrete")
                        showColorSheet = false
                    }
                }
            },
            onPickPage = { hex ->
                onUpdatePageColor(hex)
                showColorSheet = false
            },
            onDismiss = {
                showColorSheet = false
                colorHint = ""
            }
        )
    }

    // Document Scanner Modal
    if (showScanner) {
        CameraCaptureModal(
            title = "Escanear Documento",
            useFrontCamera = false,
            maxEdgePx = 1600,
            subdir = "scan",
            onDismiss = { showScanner = false },
            onCaptured = { path ->
                onAttachScan(path)
                showScanner = false
            }
        )
    }

    // Fullscreen Scan Viewer
    if (showScanViewer && scanBitmap != null) {
        Dialog(
            onDismissRequest = { showScanViewer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(52.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { showScanViewer = false }) {
                        Text("Fechar", color = AnoteColors.Amber, fontSize = 17.sp)
                    }
                    Text("Documento Escaneado", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(64.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = scanBitmap.asImageBitmap(),
                        contentDescription = "Documento escaneado",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    // Set Password Sheet
    if (showSetPassword) {
        SetPasswordSheet(
            onDismiss = { showSetPassword = false },
            onSavePassword = { pass, hint ->
                onLockNoteWithPassword(pass, hint)
                showSetPassword = false
            }
        )
    }

    // Unlock Prompt to REMOVE lock
    if (showUnlockToRemove) {
        PasscodePromptDialog(
            noteTitle = note.title.ifBlank { "Nota" },
            hint = note.passwordHint,
            hasError = unlockError,
            onDismiss = {
                showUnlockToRemove = false
                unlockError = false
            },
            onUnlock = { password ->
                scope.launch {
                    val ok = onVerifyAndRemoveLock(password)
                    if (ok) {
                        showUnlockToRemove = false
                        unlockError = false
                    } else {
                        unlockError = true
                    }
                }
            }
        )
    }

    // Delete Note Confirm
    if (showDeleteConfirm) {
        AppleConfirmDialog(
            title = "Apagar nota?",
            message = "A nota ficará na lixeira por 30 dias e após esse prazo será apagada automaticamente deste aparelho.",
            confirmText = "Mover para Apagadas",
            cancelText = "Cancelar",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteNote()
            },
            onCancel = { showDeleteConfirm = false }
        )
    }

    // Auto-sort checklist alert
    if (showAutoSortAlert) {
        AppleConfirmDialog(
            title = "Ativar Ordenação Automática?",
            message = "Deseja mover os itens marcados automaticamente para o final das suas listas?",
            confirmText = "Ativar Ordenação",
            cancelText = "Agora Não",
            destructive = false,
            onConfirm = {
                showAutoSortAlert = false
                onSetAutoSortChecklist(true)
                note.checklist?.let { list ->
                    onUpdateChecklist(list.filter { !it.checked } + list.filter { it.checked })
                }
            },
            onCancel = {
                showAutoSortAlert = false
                onSetAutoSortChecklist(false)
            }
        )
    }

    // Move Note Modal
    if (showMoveModal) {
        Dialog(onDismissRequest = { showMoveModal = false }) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AnoteColors.BgCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "Mover para...",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    )
                    HorizontalDivider(color = AnoteColors.Divider)
                    movableFolders.forEach { f ->
                        Text(
                            text = f.name,
                            fontSize = 16.sp,
                            color = AnoteColors.TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showMoveModal = false
                                    onMoveNote(f.id)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                        HorizontalDivider(color = AnoteColors.Divider)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { showMoveModal = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Cancelar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AnoteColors.AmberDark)
                    }
                }
            }
        }
    }
}
