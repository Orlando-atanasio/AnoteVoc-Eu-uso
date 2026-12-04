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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.example.R
import com.example.data.model.BodySpan
import com.example.data.model.ChecklistItem
import com.example.data.model.Folder
import com.example.data.model.InlineFormatState
import com.example.data.model.Note
import com.example.data.model.NoteFormat
import com.example.data.model.TableData
import com.example.ui.components.AppleConfirmDialog
import com.example.ui.components.CameraCaptureModal
import com.example.ui.components.HighlighterColorSheet
import com.example.ui.components.PasscodePromptDialog
import com.example.ui.components.SetPasswordSheet
import com.example.ui.components.TableEditorCard
import com.example.ui.components.TextColorSheet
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

private val FONT_SIZES = listOf(17, 20, 24, 28)

@Composable
fun NoteEditorScreen(
    note: Note,
    folderName: String,
    movableFolders: List<Folder>,
    canUndo: Boolean,
    canRedo: Boolean,
    editorRevision: Int,
    onBack: () -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateBodyAndSpans: (String, List<BodySpan>?, String, Int?) -> Unit,
    onUpdateFormat: (NoteFormat) -> Unit,
    onUpdatePageBackground: (String?) -> Unit,
    onUpdatePageColor: (String?) -> Unit,
    onUpdateChecklist: (List<ChecklistItem>?, Int?) -> Unit,
    onUpdateTable: (TableData?) -> Unit,
    onAttachScan: (String?) -> Unit,
    onTogglePin: () -> Unit,
    onLockNoteWithPassword: (password: String, hint: String) -> Unit,
    onVerifyAndRemoveLock: suspend (String) -> Boolean,
    onDeleteNote: () -> Unit,
    onMoveNote: (String) -> Unit,
    onNewNote: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showActionMenu by remember { mutableStateOf(false) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showHighlighterSheet by remember { mutableStateOf(false) }
    var colorScope by remember { mutableStateOf("selection") }
    var colorHint by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var showScanViewer by remember { mutableStateOf(false) }
    var showSetPassword by remember { mutableStateOf(false) }
    var showUnlockToRemove by remember { mutableStateOf(false) }
    var unlockError by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMoveModal by remember { mutableStateOf(false) }
    var isToolbarExpanded by remember { mutableStateOf(true) }

    // Session-only font size (resets to 17 per note)
    var fontSizeSp by remember(note.id) { mutableIntStateOf(17) }

    // Inline B/I/U/S typing & selection state for the body only (never affects the title)
    var typingStyle by remember(note.id) {
        mutableStateOf(
            RichTextSpans.stylesAt(note.bodySpans, note.body, note.body.length, note.body.length)
        )
    }
    var lastEditorRevision by remember(note.id) { mutableIntStateOf(editorRevision) }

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
    val firstChecklistItemFocus = remember { FocusRequester() }
    var shouldFocusFirstChecklistItem by remember(note.id) { mutableStateOf(false) }

    // Focus tracking for checklist cursor-placement rule
    var isBodyFocused by remember(note.id) { mutableStateOf(false) }
    var isAfterBodyFocused by remember(note.id) { mutableStateOf(false) }
    var activeBodySlot by remember(note.id) { mutableStateOf("before") }

    val hasChecklist = !note.checklist.isNullOrEmpty()
    val checklistSplitPos = if (hasChecklist) {
        (note.format?.checklistPosition ?: note.body.length).coerceIn(0, note.body.length)
    } else {
        note.body.length
    }
    val beforeBodyText = if (hasChecklist) note.body.substring(0, checklistSplitPos) else note.body
    val beforeBodySpans = if (hasChecklist) {
        RichTextSpans.sliceRange(note.bodySpans, note.body, 0, checklistSplitPos)
    } else {
        note.bodySpans
    }
    val afterBodyText = if (hasChecklist) note.body.substring(checklistSplitPos) else ""
    val afterBodySpans = if (hasChecklist) {
        RichTextSpans.sliceRange(note.bodySpans, note.body, checklistSplitPos, note.body.length)
    } else {
        null
    }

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

    // Rich body TextFieldValues synchronized with spans + selection (and split around checklist when active)
    var bodyFieldValue by remember(note.id) {
        mutableStateOf(
            TextFieldValue(
                annotatedString = RichTextSpans.toAnnotatedString(
                    body = beforeBodyText,
                    spans = beforeBodySpans,
                    defaultTextColor = defaultTextColor
                ),
                selection = TextRange(beforeBodyText.length)
            )
        )
    }
    var afterFieldValue by remember(note.id) {
        mutableStateOf(
            TextFieldValue(
                annotatedString = RichTextSpans.toAnnotatedString(
                    body = afterBodyText,
                    spans = afterBodySpans,
                    defaultTextColor = defaultTextColor
                ),
                selection = TextRange(afterBodyText.length)
            )
        )
    }

    // Sync from external changes (undo/redo, whole-text color, note switch, theme change, checklist toggle)
    LaunchedEffect(
        note.id,
        editorRevision,
        note.body,
        note.bodySpans,
        hasChecklist,
        checklistSplitPos,
        isDarkTheme
    ) {
        val nextBeforeAnnotated = RichTextSpans.toAnnotatedString(
            body = beforeBodyText,
            spans = beforeBodySpans,
            defaultTextColor = defaultTextColor
        )
        val safeBeforeSel = TextRange(
            bodyFieldValue.selection.start.coerceIn(0, beforeBodyText.length),
            bodyFieldValue.selection.end.coerceIn(0, beforeBodyText.length)
        )
        if (bodyFieldValue.text != beforeBodyText || bodyFieldValue.annotatedString != nextBeforeAnnotated) {
            bodyFieldValue = TextFieldValue(annotatedString = nextBeforeAnnotated, selection = safeBeforeSel)
        }

        val nextAfterAnnotated = RichTextSpans.toAnnotatedString(
            body = afterBodyText,
            spans = afterBodySpans,
            defaultTextColor = defaultTextColor
        )
        val safeAfterSel = TextRange(
            afterFieldValue.selection.start.coerceIn(0, afterBodyText.length),
            afterFieldValue.selection.end.coerceIn(0, afterBodyText.length)
        )
        if (afterFieldValue.text != afterBodyText || afterFieldValue.annotatedString != nextAfterAnnotated) {
            afterFieldValue = TextFieldValue(annotatedString = nextAfterAnnotated, selection = safeAfterSel)
        }

        if (lastEditorRevision != editorRevision) {
            lastEditorRevision = editorRevision
            val useAfter = hasChecklist && (activeBodySlot == "after" || checklistSplitPos == 0)
            typingStyle = if (useAfter) {
                RichTextSpans.stylesAt(afterBodySpans, afterBodyText, safeAfterSel.min, safeAfterSel.max)
            } else {
                RichTextSpans.stylesAt(beforeBodySpans, beforeBodyText, safeBeforeSel.min, safeBeforeSel.max)
            }
        }
    }

    fun computeChecklistInsertPosition(): Int {
        val fullLen = note.body.length
        if (!isBodyFocused) {
            // Cursor is not blinking in the body -> always open below existing text
            return fullLen
        }
        val rawPos = bodyFieldValue.selection.start.coerceIn(0, fullLen)
        if (rawPos == 0 || rawPos == fullLen) return rawPos
        if (note.body[rawPos - 1] == '\n') return rawPos
        val nextNewline = note.body.indexOf('\n', rawPos)
        return if (nextNewline < 0) fullLen else nextNewline + 1
    }

    fun triggerInsertOrFocusChecklist() {
        val existing = note.checklist
        if (existing.isNullOrEmpty()) {
            val insertPos = computeChecklistInsertPosition()
            shouldFocusFirstChecklistItem = true
            onUpdateChecklist(
                listOf(ChecklistItem("item-${System.currentTimeMillis()}", "", false)),
                insertPos
            )
        } else {
            runCatching { newChecklistFocus.requestFocus() }
        }
    }

    fun activeFullSelection(): Pair<Int, Int> {
        return if (hasChecklist && (activeBodySlot == "after" || checklistSplitPos == 0)) {
            val s = afterFieldValue.selection.min.coerceIn(0, afterBodyText.length)
            val e = afterFieldValue.selection.max.coerceIn(s, afterBodyText.length)
            (checklistSplitPos + s) to (checklistSplitPos + e)
        } else {
            val s = bodyFieldValue.selection.min.coerceIn(0, beforeBodyText.length)
            val e = bodyFieldValue.selection.max.coerceIn(s, beforeBodyText.length)
            s to e
        }
    }

    fun handleInlineStyleToggle(kind: String) {
        val text = note.body
        val (selStart, selEnd) = activeFullSelection()
        if (selEnd > selStart) {
            val (nextSpans, nowActive) = RichTextSpans.toggleInlineStyleRange(
                spans = note.bodySpans,
                plain = text,
                start = selStart,
                end = selEnd,
                kind = kind
            )
            typingStyle = typingStyle.withKind(kind, nowActive)
            if (hasChecklist && (activeBodySlot == "after" || checklistSplitPos == 0)) {
                val sliceAfter = RichTextSpans.sliceRange(nextSpans, text, checklistSplitPos, text.length)
                afterFieldValue = TextFieldValue(
                    annotatedString = RichTextSpans.toAnnotatedString(
                        body = afterBodyText,
                        spans = sliceAfter,
                        defaultTextColor = defaultTextColor
                    ),
                    selection = afterFieldValue.selection
                )
            } else {
                val sliceBefore = if (hasChecklist) {
                    RichTextSpans.sliceRange(nextSpans, text, 0, checklistSplitPos)
                } else {
                    nextSpans
                }
                bodyFieldValue = TextFieldValue(
                    annotatedString = RichTextSpans.toAnnotatedString(
                        body = beforeBodyText,
                        spans = sliceBefore,
                        defaultTextColor = defaultTextColor
                    ),
                    selection = bodyFieldValue.selection
                )
            }
            onUpdateBodyAndSpans(text, nextSpans, "discrete", null)
        } else {
            typingStyle = typingStyle.toggled(kind)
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

    fun commitBeforeEdit(
        newBefore: String,
        newSelection: TextRange,
        historyKind: String
    ) {
        val nextBeforeSpans = RichTextSpans.reconcileEditedText(beforeBodyText, beforeBodySpans, newBefore, typingStyle)
        val combinedBody = if (hasChecklist) newBefore + afterBodyText else newBefore
        val combinedSpans = if (hasChecklist) {
            RichTextSpans.combineSpans(newBefore, nextBeforeSpans, afterBodyText, afterBodySpans)
        } else {
            nextBeforeSpans
        }
        val nextPos = if (hasChecklist) newBefore.length else null
        bodyFieldValue = TextFieldValue(
            annotatedString = RichTextSpans.toAnnotatedString(
                body = newBefore,
                spans = nextBeforeSpans,
                defaultTextColor = defaultTextColor
            ),
            selection = newSelection
        )
        onUpdateBodyAndSpans(combinedBody, combinedSpans, historyKind, nextPos)
    }

    fun commitAfterEdit(
        newAfter: String,
        newSelection: TextRange,
        historyKind: String
    ) {
        val nextAfterSpans = RichTextSpans.reconcileEditedText(afterBodyText, afterBodySpans, newAfter, typingStyle)
        val combinedBody = beforeBodyText + newAfter
        val combinedSpans = RichTextSpans.combineSpans(beforeBodyText, beforeBodySpans, newAfter, nextAfterSpans)
        afterFieldValue = TextFieldValue(
            annotatedString = RichTextSpans.toAnnotatedString(
                body = newAfter,
                spans = nextAfterSpans,
                defaultTextColor = defaultTextColor
            ),
            selection = newSelection
        )
        onUpdateBodyAndSpans(combinedBody, combinedSpans, historyKind, checklistSplitPos)
    }

    fun insertSnippetAtCaret(snippet: String) {
        if (hasChecklist && (activeBodySlot == "after" || checklistSplitPos == 0)) {
            val text = afterFieldValue.text
            val selStart = afterFieldValue.selection.min.coerceIn(0, text.length)
            val selEnd = afterFieldValue.selection.max.coerceIn(selStart, text.length)
            val nextText = text.substring(0, selStart) + snippet + text.substring(selEnd)
            commitAfterEdit(nextText, TextRange(selStart + snippet.length), "discrete")
        } else {
            val text = bodyFieldValue.text
            val selStart = bodyFieldValue.selection.min.coerceIn(0, text.length)
            val selEnd = bodyFieldValue.selection.max.coerceIn(selStart, text.length)
            val nextText = text.substring(0, selStart) + snippet + text.substring(selEnd)
            commitBeforeEdit(nextText, TextRange(selStart + snippet.length), "discrete")
        }
    }

    fun indentCurrentLine(addSpaces: Boolean) {
        val useAfter = hasChecklist && (activeBodySlot == "after" || checklistSplitPos == 0)
        val text = if (useAfter) afterFieldValue.text else bodyFieldValue.text
        val caret = (if (useAfter) afterFieldValue.selection.start else bodyFieldValue.selection.start).coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', caret - 1) + 1
        if (addSpaces) {
            val nextText = text.substring(0, lineStart) + "  " + text.substring(lineStart)
            val nextCursor = (caret + 2).coerceIn(0, nextText.length)
            if (useAfter) commitAfterEdit(nextText, TextRange(nextCursor), "discrete")
            else commitBeforeEdit(nextText, TextRange(nextCursor), "discrete")
        } else {
            var remove = 0
            if (lineStart < text.length && text[lineStart] == ' ') remove++
            if (lineStart + 1 < text.length && text[lineStart + 1] == ' ') remove++
            if (remove > 0) {
                val nextText = text.substring(0, lineStart) + text.substring(lineStart + remove)
                val nextCursor = (caret - remove).coerceAtLeast(lineStart)
                if (useAfter) commitAfterEdit(nextText, TextRange(nextCursor), "discrete")
                else commitBeforeEdit(nextText, TextRange(nextCursor), "discrete")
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
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ToolbarStyleToggleButton(
                            label = "B",
                            contentDesc = "Negrito",
                            active = typingStyle.bold,
                            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                            onClick = { handleInlineStyleToggle("bold") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toolbar_bold_button")
                        )
                        ToolbarStyleToggleButton(
                            label = "I",
                            contentDesc = "Itálico",
                            active = typingStyle.italic,
                            style = TextStyle(
                                fontStyle = FontStyle.Italic,
                                fontFamily = FontFamily.Serif,
                                fontSize = 16.sp
                            ),
                            onClick = { handleInlineStyleToggle("italic") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toolbar_italic_button")
                        )
                        ToolbarStyleToggleButton(
                            label = "U",
                            contentDesc = "Sublinhado",
                            active = typingStyle.underline,
                            style = TextStyle(
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp
                            ),
                            onClick = { handleInlineStyleToggle("underline") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toolbar_underline_button")
                        )
                        ToolbarStyleToggleButton(
                            label = "S",
                            contentDesc = "Tachado",
                            active = typingStyle.strikethrough,
                            style = TextStyle(
                                textDecoration = TextDecoration.LineThrough,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp
                            ),
                            onClick = { handleInlineStyleToggle("strikethrough") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toolbar_strikethrough_button")
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    colorHint = ""
                                    showHighlighterSheet = true
                                }
                                .testTag("toolbar_highlighter_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_highlighter),
                                contentDescription = "Marca-texto",
                                tint = AnoteColors.TextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { insertSnippetAtCaret("1. ") }
                                .testTag("toolbar_numbered_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatListNumbered,
                                contentDescription = "Lista numerada",
                                tint = AnoteColors.TextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { triggerInsertOrFocusChecklist() }
                                .testTag("toolbar_checklist_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckBox,
                                contentDescription = "Checklist",
                                tint = AnoteColors.TextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        val fontSizeStep = FONT_SIZES.indexOf(fontSizeSp).coerceAtLeast(0)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (fontSizeStep > 0) AnoteColors.AmberDark.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    val nextIdx = (fontSizeStep + 1) % FONT_SIZES.size
                                    fontSizeSp = FONT_SIZES[nextIdx]
                                }
                                .testTag("toolbar_font_size_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "A",
                                fontFamily = FontFamily.Serif,
                                fontSize = when (fontSizeStep) {
                                    0 -> 16.sp
                                    1 -> 18.sp
                                    2 -> 21.sp
                                    else -> 24.sp
                                },
                                fontWeight = FontWeight.Bold,
                                color = if (fontSizeStep > 0) AnoteColors.AmberDark else AnoteColors.TextPrimary.copy(alpha = 0.88f)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    colorHint = ""
                                    showColorSheet = true
                                }
                                .testTag("toolbar_color_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = "Cores da nota e do papel",
                                tint = AnoteColors.TextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(0.85f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { isToolbarExpanded = false }
                                .testTag("toolbar_collapse_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Ocultar barra",
                                tint = AnoteColors.TextPrimary.copy(alpha = 0.55f),
                                modifier = Modifier.size(18.dp)
                            )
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
                        IconButton(onClick = { triggerInsertOrFocusChecklist() }) {
                            Icon(Icons.Filled.CheckBox, contentDescription = "Inserir checklist", tint = AnoteColors.AmberDark)
                        }
                        IconButton(onClick = { openScannerWithPermission() }) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Abrir câmera", tint = AnoteColors.AmberDark)
                        }
                        IconButton(onClick = {
                            colorHint = ""
                            showColorSheet = true
                        }) {
                            Icon(Icons.Filled.Palette, contentDescription = "Cores da nota e do papel", tint = AnoteColors.AmberDark)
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
            // Note Title (never altered by B/I/U/S body formatting buttons)
            Box(modifier = Modifier.fillMaxWidth()) {
                if (note.title.isEmpty()) {
                    Text(
                        text = "Título",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = AnoteColors.TextSecondary
                    )
                }
                BasicTextField(
                    value = note.title,
                    onValueChange = onUpdateTitle,
                    textStyle = TextStyle(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Normal,
                        textDecoration = null,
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

            val bodyLineHeight = if (showLines) 28.sp else (fontSizeSp * 1.45f).sp

            // Body text BEFORE checklist (or the entire body when no checklist is present)
            if (!hasChecklist || checklistSplitPos > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (hasChecklist) 28.dp else 360.dp)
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
                    if (!hasChecklist && bodyFieldValue.text.isEmpty()) {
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
                                val selectionChanged = incoming.selection != bodyFieldValue.selection
                                bodyFieldValue = incoming.copy(annotatedString = bodyFieldValue.annotatedString)
                                if (selectionChanged) {
                                    typingStyle = RichTextSpans.stylesAt(
                                        spans = beforeBodySpans,
                                        plain = newText,
                                        selStart = incoming.selection.min,
                                        selEnd = incoming.selection.max
                                    )
                                }
                                return@BasicTextField
                            }

                            val listResult = applyListEnterContinuation(oldText, newText, incoming.selection.start)
                            if (listResult != null) {
                                val (finalText, finalCursor) = listResult
                                commitBeforeEdit(finalText, TextRange(finalCursor), "discrete")
                            } else {
                                commitBeforeEdit(newText, incoming.selection, "typing")
                            }
                        },
                        textStyle = TextStyle(
                            fontSize = fontSizeSp.sp,
                            lineHeight = bodyLineHeight,
                            fontWeight = FontWeight.Normal,
                            fontStyle = FontStyle.Normal,
                            textDecoration = null,
                            color = AnoteColors.TextPrimary
                        ),
                        cursorBrush = SolidColor(AnoteColors.AmberDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (hasChecklist) 28.dp else 360.dp)
                            .onFocusChanged { state ->
                                isBodyFocused = state.isFocused
                                if (state.isFocused) activeBodySlot = "before"
                            }
                            .testTag("editor_body_input")
                    )
                }
                if (hasChecklist) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Interactive Checklist (positioned at the blinking cursor, or below existing text by default)
            val checklist = note.checklist
            if (!checklist.isNullOrEmpty()) {
                LaunchedEffect(shouldFocusFirstChecklistItem, checklist.size) {
                    if (shouldFocusFirstChecklistItem) {
                        shouldFocusFirstChecklistItem = false
                        runCatching { firstChecklistItemFocus.requestFocus() }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .testTag("checklist_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    checklist.forEachIndexed { index, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (item.checked) AnoteColors.Amber else AnoteColors.BgCard)
                                    .border(
                                        width = if (item.checked) 0.dp else 1.4.dp,
                                        color = if (item.checked) Color.Transparent else AnoteColors.TextTertiary,
                                        shape = RoundedCornerShape(5.dp)
                                    )
                                    .clickable {
                                        val toggled = checklist.map {
                                            if (it.id == item.id) it.copy(checked = !it.checked) else it
                                        }
                                        val finalChecklist = if (!item.checked) {
                                            toggled.filter { !it.checked } +
                                                toggled.filter { it.checked && it.id != item.id } +
                                                toggled.filter { it.id == item.id }
                                        } else {
                                            toggled.filter { !it.checked } + toggled.filter { it.checked }
                                        }
                                        onUpdateChecklist(finalChecklist, checklistSplitPos)
                                    }
                                    .testTag("checklist_checkbox_$index"),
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
                                        onUpdateChecklist(updated, checklistSplitPos)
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (index == 0) Modifier.focusRequester(firstChecklistItemFocus)
                                            else Modifier
                                        )
                                        .testTag("checklist_item_input_$index")
                                )
                            }

                            Text(
                                text = "×",
                                fontSize = 20.sp,
                                color = AnoteColors.TextTertiary,
                                modifier = Modifier
                                    .clickable {
                                        val remaining = checklist.filter { it.id != item.id }
                                        onUpdateChecklist(remaining.takeIf { it.isNotEmpty() }, null)
                                    }
                                    .padding(horizontal = 6.dp)
                            )
                        }
                    }

                    // Add new checklist item row (clean blank field without helper text)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .border(
                                    1.4.dp,
                                    AnoteColors.TextTertiary.copy(alpha = 0.5f),
                                    RoundedCornerShape(5.dp)
                                )
                                .clickable { runCatching { newChecklistFocus.requestFocus() } }
                        )
                        Box(modifier = Modifier.weight(1f)) {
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
                                        val updated = checklist + newItem
                                        onUpdateChecklist(
                                            updated.filter { !it.checked } + updated.filter { it.checked },
                                            checklistSplitPos
                                        )
                                        newChecklistText = ""
                                    }
                                }),
                                textStyle = TextStyle(fontSize = 17.sp, color = AnoteColors.TextPrimary),
                                cursorBrush = SolidColor(AnoteColors.AmberDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(newChecklistFocus)
                                    .testTag("checklist_new_item_input")
                            )
                        }
                    }
                }

                // Body text BELOW checklist (remaining text when checklist was inserted at top/middle, or typing below checklist)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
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
                    BasicTextField(
                        value = afterFieldValue,
                        onValueChange = { incoming ->
                            val oldText = afterFieldValue.text
                            val newText = incoming.text
                            if (newText == oldText) {
                                val selectionChanged = incoming.selection != afterFieldValue.selection
                                afterFieldValue = incoming.copy(annotatedString = afterFieldValue.annotatedString)
                                if (selectionChanged) {
                                    typingStyle = RichTextSpans.stylesAt(
                                        spans = afterBodySpans,
                                        plain = newText,
                                        selStart = incoming.selection.min,
                                        selEnd = incoming.selection.max
                                    )
                                }
                                return@BasicTextField
                            }

                            val listResult = applyListEnterContinuation(oldText, newText, incoming.selection.start)
                            if (listResult != null) {
                                val (finalText, finalCursor) = listResult
                                commitAfterEdit(finalText, TextRange(finalCursor), "discrete")
                            } else {
                                commitAfterEdit(newText, incoming.selection, "typing")
                            }
                        },
                        textStyle = TextStyle(
                            fontSize = fontSizeSp.sp,
                            lineHeight = bodyLineHeight,
                            fontWeight = FontWeight.Normal,
                            fontStyle = FontStyle.Normal,
                            textDecoration = null,
                            color = AnoteColors.TextPrimary
                        ),
                        cursorBrush = SolidColor(AnoteColors.AmberDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp)
                            .onFocusChanged { state ->
                                isAfterBodyFocused = state.isFocused
                                if (state.isFocused) activeBodySlot = "after"
                            }
                            .testTag(if (checklistSplitPos == 0) "editor_body_input" else "editor_body_after_input")
                    )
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
        }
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
                val text = note.body
                if (colorScope == "all") {
                    val src = if (!note.bodySpans.isNullOrEmpty()) note.bodySpans
                    else if (text.isNotEmpty()) listOf(BodySpan(text)) else emptyList()
                    if (src.isEmpty()) {
                        colorHint = "Escreva algo na nota primeiro."
                    } else {
                        val updated = src.map { s ->
                            if (kind == "color") s.copy(color = hex) else s.copy(bg = hex)
                        }
                        onUpdateBodyAndSpans(text, RichTextSpans.mergeSpans(updated), "discrete", null)
                        showColorSheet = false
                    }
                } else {
                    val (selStart, selEnd) = activeFullSelection()
                    if (selEnd <= selStart) {
                        colorHint = "Selecione um trecho no texto e toque na cor."
                    } else {
                        val styled = RichTextSpans.styleRange(
                            note.bodySpans, text, selStart, selEnd, kind, hex
                        )
                        onUpdateBodyAndSpans(text, styled, "discrete", null)
                        showColorSheet = false
                    }
                }
            },
            onClear = {
                colorHint = ""
                val text = note.body
                if (colorScope == "all") {
                    val clearedAll = note.bodySpans
                        ?.map { it.copy(color = null) }
                        ?.let { RichTextSpans.mergeSpans(it) }
                        ?.takeIf { list -> list.any { it.hasAnyStyle() } }
                    onUpdateBodyAndSpans(text, clearedAll, "discrete", null)
                    showColorSheet = false
                } else {
                    val (selStart, selEnd) = activeFullSelection()
                    if (selEnd <= selStart) {
                        colorHint = "Selecione um trecho no texto para limpar."
                    } else {
                        val cleared = RichTextSpans.styleRange(
                            note.bodySpans, text, selStart, selEnd, "color", null
                        )
                        val hasStyles = cleared?.any { it.hasAnyStyle() } == true
                        onUpdateBodyAndSpans(text, if (hasStyles) cleared else null, "discrete", null)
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

    // Highlighter Sheet (Marca-texto)
    if (showHighlighterSheet) {
        HighlighterColorSheet(
            scope = colorScope,
            hint = colorHint,
            onScopeChange = {
                colorScope = it
                colorHint = ""
            },
            onPickHighlight = { hex ->
                colorHint = ""
                val text = note.body
                if (colorScope == "all") {
                    val src = if (!note.bodySpans.isNullOrEmpty()) note.bodySpans
                    else if (text.isNotEmpty()) listOf(BodySpan(text)) else emptyList()
                    if (src.isEmpty()) {
                        colorHint = "Escreva algo na nota primeiro."
                    } else {
                        val updated = src.map { s -> s.copy(bg = hex) }
                        onUpdateBodyAndSpans(text, RichTextSpans.mergeSpans(updated), "discrete", null)
                        showHighlighterSheet = false
                    }
                } else {
                    val (selStart, selEnd) = activeFullSelection()
                    if (selEnd <= selStart) {
                        colorHint = "Selecione um trecho no texto para marcar."
                    } else {
                        val styled = RichTextSpans.styleRange(
                            note.bodySpans, text, selStart, selEnd, "bg", hex
                        )
                        onUpdateBodyAndSpans(text, styled, "discrete", null)
                        showHighlighterSheet = false
                    }
                }
            },
            onClearHighlight = {
                colorHint = ""
                val text = note.body
                if (colorScope == "all") {
                    val clearedAll = note.bodySpans
                        ?.map { it.copy(bg = null) }
                        ?.let { RichTextSpans.mergeSpans(it) }
                        ?.takeIf { list -> list.any { it.hasAnyStyle() } }
                    onUpdateBodyAndSpans(text, clearedAll, "discrete", null)
                    showHighlighterSheet = false
                } else {
                    val (selStart, selEnd) = activeFullSelection()
                    if (selEnd <= selStart) {
                        colorHint = "Selecione um trecho no texto para limpar."
                    } else {
                        val cleared = RichTextSpans.styleRange(
                            note.bodySpans, text, selStart, selEnd, "bg", null
                        )
                        val hasStyles = cleared?.any { it.hasAnyStyle() } == true
                        onUpdateBodyAndSpans(text, if (hasStyles) cleared else null, "discrete", null)
                        showHighlighterSheet = false
                    }
                }
            },
            onDismiss = {
                showHighlighterSheet = false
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

@Composable
private fun ToolbarStyleToggleButton(
    label: String,
    contentDesc: String,
    active: Boolean,
    style: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) AnoteColors.AmberDark else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = style.copy(
                color = if (active) Color.White else AnoteColors.TextPrimary.copy(alpha = 0.85f)
            )
        )
    }
}
