package com.example

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.model.ChecklistItem
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.data.model.TableData
import com.example.ui.components.PasscodePromptDialog
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.theme.AnoteVoceTheme
import com.example.utils.NoteLockRemovalOutcome
import com.example.utils.NoteProtectionError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class Etapa2B2cUiPolicyTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleV1UnlockedNote(): Note = Note(
        id = "ui-v1-note",
        folderId = "notas",
        title = "Contrato V1",
        body = "Conteúdo protegido V1",
        updatedAt = "2026-12-06T12:00:00Z",
        timeFormatted = "12:00",
        isPinned = false,
        isLocked = true,
        isUnlockedTemp = true,
        checklist = listOf(ChecklistItem("c1", "Conferir cláusula", false)),
        table = TableData(headers = listOf("Item", "Valor"), rows = listOf(listOf("A", "10"))),
        cryptoVersion = 1
    )

    @Test
    fun `d1_v1ReadOnlyEditor_showsStickyBanner_disablesWriteControls_andAllowsSafeActions`() {
        var titleUpdated = false
        var bodyUpdated = false
        var checklistUpdated = false
        var tableUpdated = false
        var pinToggled = false
        var movedTarget: String? = null

        val note = sampleV1UnlockedNote()
        composeRule.setContent {
            AnoteVoceTheme(darkTheme = false) {
                NoteEditorScreen(
                    note = note,
                    folderName = "Notas",
                    movableFolders = listOf(Folder(id = "f1", name = "Arquivadas")),
                    canUndo = true,
                    canRedo = true,
                    editorRevision = 0,
                    onBack = {},
                    onUpdateTitle = { titleUpdated = true },
                    onUpdateBodyAndSpans = { _, _, _, _, _ -> bodyUpdated = true },
                    onUpdateFormat = {},
                    onUpdatePageBackground = {},
                    onUpdatePageColor = {},
                    onUpdateChecklist = { _, _ -> checklistUpdated = true },
                    onUpdateTable = { _, _, _, _ -> tableUpdated = true },
                    onAttachScan = {},
                    onTogglePin = { pinToggled = true },
                    onLockNoteWithPassword = { _, _ -> },
                    onVerifyAndRemoveLock = { false },
                    onDeleteNote = {},
                    onMoveNote = { movedTarget = it },
                    onNewNote = {},
                    onUndo = { bodyUpdated = true },
                    onRedo = { bodyUpdated = true },
                    onShowToast = {}
                )
            }
        }

        composeRule.onNodeWithTag("editor_v1_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Modo somente leitura — conteúdo protegido nesta versão para evitar perda de alterações.")
            .assertIsDisplayed()

        // Campos de título, corpo e checklist são readOnly
        val notEditable = SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, false)
        composeRule.onNodeWithTag("editor_title_input").assert(notEditable)
        composeRule.onNodeWithTag("editor_body_input").assert(notEditable)
        composeRule.onNodeWithTag("checklist_item_input_0").assert(notEditable)

        // Botões mutáveis de tabela estão ausentes
        composeRule.onNodeWithTag("table_add_row").assertDoesNotExist()
        composeRule.onNodeWithTag("table_add_col").assertDoesNotExist()
        composeRule.onNodeWithTag("table_remove").assertDoesNotExist()

        // Controles da barra inferior bloqueados
        composeRule.onNodeWithTag("toolbar_bold_button").performClick()
        composeRule.onNodeWithTag("toolbar_table_button").performClick()
        composeRule.onNodeWithTag("toolbar_checklist_button").performClick()
        composeRule.onNodeWithTag("toolbar_color_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page_paper_sheet_title").assertDoesNotExist()

        // Tamanho de fonte (sessão apenas) permanece acessível
        composeRule.onNodeWithTag("toolbar_font_size_button").performClick()
        composeRule.waitForIdle()

        // Ações seguras do menu (Fixar e Mover) permanecem funcionais
        composeRule.onNodeWithTag("editor_more_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fixar").performClick()
        composeRule.waitForIdle()
        assertTrue(pinToggled)

        composeRule.onNodeWithTag("editor_more_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mover Nota").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Arquivadas").performClick()
        composeRule.waitForIdle()
        assertEquals("f1", movedTarget)

        assertFalse(titleUpdated)
        assertFalse(bodyUpdated)
        assertFalse(checklistUpdated)
        assertFalse(tableUpdated)
    }

    @Test
    fun `d5_removeLockPrompt_displaysTypedErrorMessageOnFailure`() {
        val note = sampleV1UnlockedNote()
        composeRule.setContent {
            AnoteVoceTheme(darkTheme = false) {
                NoteEditorScreen(
                    note = note,
                    folderName = "Notas",
                    movableFolders = emptyList(),
                    canUndo = false,
                    canRedo = false,
                    editorRevision = 0,
                    onBack = {},
                    onUpdateTitle = {},
                    onUpdateBodyAndSpans = { _, _, _, _, _ -> },
                    onUpdateFormat = {},
                    onUpdatePageBackground = {},
                    onUpdatePageColor = {},
                    onUpdateChecklist = { _, _ -> },
                    onUpdateTable = { _, _, _, _ -> },
                    onAttachScan = {},
                    onTogglePin = {},
                    onLockNoteWithPassword = { _, _ -> },
                    onVerifyAndRemoveLock = { false },
                    onVerifyAndRemoveLockWithOutcome = {
                        NoteLockRemovalOutcome.Failure(NoteProtectionError.AuthenticationFailed)
                    },
                    onDeleteNote = {},
                    onMoveNote = {},
                    onNewNote = {},
                    onUndo = {},
                    onRedo = {},
                    onShowToast = {}
                )
            }
        }

        composeRule.onNodeWithTag("editor_more_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bloqueada").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("passcode_input").performTextInput("senha-errada")
        composeRule.onNodeWithTag("passcode_unlock_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(NoteProtectionError.AuthenticationFailed.userMessage)
            .assertIsDisplayed()
    }

    @Test
    fun `d6_closedV1PasscodePrompt_andListTitle_hideProtectedMetadata`() {
        val closedV1 = Note(
            id = "ui-v1-closed",
            folderId = "notas",
            title = "",
            body = "",
            updatedAt = "2026-12-06T12:00:00Z",
            timeFormatted = "12:00",
            isLocked = true,
            isUnlockedTemp = false,
            passwordHint = null,
            cryptoVersion = 1
        )
        assertTrue(closedV1.isV1ProtectedClosed)
        assertEquals("Nota protegida", closedV1.displayListTitle())

        composeRule.setContent {
            AnoteVoceTheme(darkTheme = false) {
                PasscodePromptDialog(
                    noteTitle = closedV1.title,
                    hint = null,
                    hasError = false,
                    isProtectedMetadataHidden = closedV1.isV1ProtectedClosed,
                    onDismiss = {},
                    onUnlock = {}
                )
            }
        }

        composeRule.onNodeWithText("Nota protegida").assertIsDisplayed()
        composeRule.onNodeWithTag("passcode_subtitle").assertIsDisplayed()
        composeRule.onNodeWithText("Esta nota está protegida com senha. O título e a dica ficam ocultos até o desbloqueio.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Dica:", substring = true).assertDoesNotExist()
    }
}
