package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NotesPreferences
import com.example.data.model.ChecklistItem
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.data.model.TableData
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.theme.AnoteColors
import com.example.ui.theme.AnoteVoceTheme
import com.example.utils.SmartSearch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SmartSearchTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleFolders = listOf(
        Folder(id = "all", name = "Todas no Meu Phone", isSystemRoot = true),
        Folder(id = "notas", name = "Notas"),
        Folder(id = "folder-login-app", name = "Login App"),
        Folder(id = "folder-casa-reforma", name = "Casa Reforma"),
        Folder(id = "folder-servicos-prestados", name = "Serviços Prestados"),
        Folder(id = "folder-investimentos", name = "Investimentos")
    )

    private val sampleNotes = listOf(
        Note(
            id = "n1",
            folderId = "folder-casa-reforma",
            title = "Pintor João",
            body = "Comprar tinta acrílica e rolo",
            updatedAt = "2026-12-04T10:00:00Z",
            timeFormatted = "10:00"
        ),
        Note(
            id = "n2",
            folderId = "folder-servicos-prestados",
            title = "Orçamento Elétrica",
            body = "Troca de disjuntor",
            checklist = listOf(ChecklistItem(id = "c1", text = "Comprar cabo flexível", checked = false)),
            updatedAt = "2026-12-04T09:00:00Z",
            timeFormatted = "09:00"
        ),
        Note(
            id = "n3",
            folderId = "folder-investimentos",
            title = "Carteira FIIs",
            body = "",
            table = TableData(
                headers = listOf("Fundo", "Dividendos"),
                rows = listOf(listOf("MXRF11", "R$ 120"))
            ),
            updatedAt = "2026-12-04T08:00:00Z",
            timeFormatted = "08:00"
        ),
        Note(
            id = "n4",
            folderId = "folder-login-app",
            title = "Conta Bancária",
            body = "segredo_super_confidencial",
            isLocked = true,
            isUnlockedTemp = false,
            updatedAt = "2026-12-04T07:00:00Z",
            timeFormatted = "07:00"
        )
    )

    @Test
    fun `searchFolders finds start, forgotten first word, middle letters, accents, and typos`() {
        // Word start
        val byStart = SmartSearch.searchFolders(sampleFolders, "casa")
        assertEquals(listOf("folder-casa-reforma"), byStart.map { it.id })

        // User forgot "casa" and typed only "reforma"
        val bySecondWord = SmartSearch.searchFolders(sampleFolders, "reforma")
        assertEquals(listOf("folder-casa-reforma"), bySecondWord.map { it.id })

        // Middle of word ("efor" inside "Reforma")
        val byMiddle = SmartSearch.searchFolders(sampleFolders, "efor")
        assertEquals(listOf("folder-casa-reforma"), byMiddle.map { it.id })

        // Accent-insensitive ("servicos" -> "Serviços Prestados")
        val byUnaccented = SmartSearch.searchFolders(sampleFolders, "servicos")
        assertEquals(listOf("folder-servicos-prestados"), byUnaccented.map { it.id })

        // Multi-word out of order ("app login")
        val byReversedWords = SmartSearch.searchFolders(sampleFolders, "app login")
        assertEquals(listOf("folder-login-app"), byReversedWords.map { it.id })

        // Single middle letter ("v" matches "Serviços Prestados" and "Investimentos")
        val bySingleLetter = SmartSearch.searchFolders(sampleFolders, "v")
        assertTrue(bySingleLetter.any { it.id == "folder-servicos-prestados" })
        assertTrue(bySingleLetter.any { it.id == "folder-investimentos" })

        // Minor transposition typo ("refroma" -> "Casa Reforma")
        val byTypo = SmartSearch.searchFolders(sampleFolders, "refroma")
        assertEquals(listOf("folder-casa-reforma"), byTypo.map { it.id })
    }

    @Test
    fun `searchNotes matches by folder name, middle letters, checklist, table, while protecting locked body`() {
        // Searching "reforma" matches note "Pintor João" because it is in folder "Casa Reforma"
        val byFolder = SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", "reforma")
        assertEquals(listOf("n1"), byFolder.map { it.id })

        // Middle-of-word inside checklist item ("exivel" in "flexível")
        val byChecklistMiddle = SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", "exivel")
        assertEquals(listOf("n2"), byChecklistMiddle.map { it.id })

        // Accent-insensitive title ("orcamento" -> "Orçamento Elétrica")
        val byAccentTitle = SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", "orcamento")
        assertEquals(listOf("n2"), byAccentTitle.map { it.id })

        // Table cell middle ("mxrf" -> "MXRF11")
        val byTable = SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", "mxrf")
        assertEquals(listOf("n3"), byTable.map { it.id })

        // Locked closed note body must NOT be searchable, while title still is
        val lockedLeakCheck = SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", "segredo_super")
        assertFalse(lockedLeakCheck.any { it.id == "n4" })

        val lockedByTitle = SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", "bancaria")
        assertTrue(lockedByTitle.any { it.id == "n4" })
    }

    @Test
    fun `top search bar on NotesListScreen finds Casa Reforma when typing reforma and navigates on click`() {
        var query by mutableStateOf("")
        var selectedFolderId: String? = null

        composeRule.setContent {
            AnoteVoceTheme {
                NotesListScreen(
                    currentFolder = sampleFolders.first(),
                    notes = SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", query),
                    folders = sampleFolders,
                    matchingFolders = if (query.isNotBlank()) SmartSearch.searchFolders(sampleFolders, query) else emptyList(),
                    searchQuery = query,
                    isSelectionMode = false,
                    selectedNoteIds = emptySet(),
                    hasUnlockedNotes = false,
                    isTrash = false,
                    onSearchChange = { query = it },
                    onSelectFolder = { selectedFolderId = it },
                    onSetSelectionMode = {},
                    onToggleSelectNote = {},
                    onSelectAll = {},
                    onOpenSidebar = {},
                    onOpenNote = {},
                    onNewNote = {},
                    onTogglePin = {},
                    onDeleteSelected = {},
                    onMoveSelected = { _, _ -> },
                    onLockAll = {},
                    onRestoreNote = {},
                    onPurgeNote = {},
                    onPurgeTrash = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_view_mode_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_select_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_search_input").assertDoesNotExist()

        // Toggle compact grid view and back to list view with 1 tap
        composeRule.onNodeWithTag("notes_view_mode_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_compact_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_view_mode_button").performClick()
        composeRule.waitForIdle()

        // Tap top-bar magnifying glass to open search bar
        composeRule.onNodeWithTag("notes_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_search_input").performTextInput("reforma")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_folder_row_folder-casa-reforma").assertIsDisplayed()
        composeRule.onNodeWithText("Pintor João").assertIsDisplayed()

        composeRule.onNodeWithTag("search_folder_row_folder-casa-reforma").performClick()
        composeRule.waitForIdle()
        assertEquals("folder-casa-reforma", selectedFolderId)
    }

    @Test
    fun `sidebar top search bar finds folder by middle letters`() {
        composeRule.setContent {
            AnoteVoceTheme {
                FoldersScreen(
                    folders = sampleFolders,
                    activeFolderId = "all",
                    isDrawerOpen = true,
                    isDarkMode = false,
                    trashCount = 0,
                    autoSortChecklist = true,
                    pendingRestore = null,
                    getFolderNoteCount = { fid -> sampleNotes.count { it.folderId == fid } },
                    getSearchResults = { q -> SmartSearch.searchNotes(sampleNotes, sampleFolders, "all", q) },
                    getFolderSearchResults = { q -> SmartSearch.searchFolders(sampleFolders, q) },
                    onSelectFolder = {},
                    onOpenNote = {},
                    onNewNote = {},
                    onCreateFolder = {},
                    onRenameFolder = { _, _ -> },
                    onMoveFolder = { _, _ -> },
                    onDeleteFolder = {},
                    onSetDarkMode = {},
                    onSetAutoSortChecklist = {},
                    onSaveBackup = { _, _ -> },
                    onShareBackup = {},
                    onPickRestoreFile = {},
                    onConfirmRestore = {},
                    onCancelRestore = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folders_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folders_search_input").performTextInput("efor")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sidebar_search_folder_folder-casa-reforma").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `sidebar scrolls smoothly to bottom folders with 28 starter folders inside drawer`() {
        val fullFolders = listOf(
            Folder(id = "all", name = "Todas no Meu Phone", isSystemRoot = true),
            Folder(id = "notas", name = "Notas"),
            Folder(id = "folder-login-app", name = "Login app"),
            Folder(id = "folder-casa-reforma", name = "Casa e reforma"),
            Folder(id = "folder-servicos-prestados", name = "Serviços prestados"),
            Folder(id = "folder-investimentos", name = "Investimentos"),
            Folder(id = "folder-orcamento", name = "Orçamento"),
            Folder(id = "folder-emails", name = "E-mails"),
            Folder(id = "folder-prompt", name = "Prompt"),
            Folder(id = "folder-empresas-desqualificadas", name = "Empresas desqualificadas"),
            Folder(id = "folder-banco-corretora", name = "Banco e corretora"),
            Folder(id = "folder-automoveis", name = "Automóveis"),
            Folder(id = "folder-dicas-macetes", name = "Dicas e macetes"),
            Folder(id = "folder-usucapiao", name = "Usucapião"),
            Folder(id = "folder-licitacoes", name = "Licitações"),
            Folder(id = "folder-estudos-geral", name = "Estudos em geral"),
            Folder(id = "folder-telefonia-internet", name = "Telefonia/internet"),
            Folder(id = "folder-tabela-precos", name = "Tabela/preços praticados"),
            Folder(id = "folder-medicos-remedios", name = "Médicos/remédios"),
            Folder(id = "folder-filhos", name = "Filhos"),
            Folder(id = "folder-criacao-app", name = "Criação de app"),
            Folder(id = "folder-normas-padroes", name = "Normas e padrões"),
            Folder(id = "folder-comparativo-smartphones", name = "Comparativo de smartphones"),
            Folder(id = "folder-filmes", name = "Filmes"),
            Folder(id = "folder-supermercados", name = "Supermercados"),
            Folder(id = "folder-nomes-peixes", name = "Nomes de peixes"),
            Folder(id = "folder-ferramentas", name = "Ferramentas"),
            Folder(id = "folder-sites", name = "Sites")
        )

        lateinit var drawerState: androidx.compose.material3.DrawerState
        composeRule.setContent {
            AnoteVoceTheme {
                drawerState = rememberDrawerState(initialValue = DrawerValue.Open)
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = drawerState.targetValue == DrawerValue.Closed,
                    drawerContent = {
                        ModalDrawerSheet(
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(0.90f)
                        ) {
                            FoldersScreen(
                                folders = fullFolders,
                                activeFolderId = "all",
                                isDrawerOpen = true,
                                isDarkMode = false,
                                trashCount = 0,
                                autoSortChecklist = true,
                                pendingRestore = null,
                                getFolderNoteCount = { 0 },
                                getSearchResults = { emptyList() },
                                getFolderSearchResults = { q -> SmartSearch.searchFolders(fullFolders, q) },
                                onSelectFolder = {},
                                onOpenNote = {},
                                onNewNote = {},
                                onCreateFolder = {},
                                onRenameFolder = { _, _ -> },
                                onMoveFolder = { _, _ -> },
                                onDeleteFolder = {},
                                onSetDarkMode = {},
                                onSetAutoSortChecklist = {},
                                onSaveBackup = { _, _ -> },
                                onShareBackup = {},
                                onPickRestoreFile = {},
                                onConfirmRestore = {},
                                onCancelRestore = {}
                            )
                        }
                    }
                ) {
                    Box(modifier = androidx.compose.ui.Modifier.fillMaxSize())
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folders_count_label", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("26 pastas").assertIsDisplayed()
        composeRule.onNodeWithTag("folders_scrollbar").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_row_folder-login-app").assertIsDisplayed()

        // Mouse wheel scroll, vertical touch swipe, and scrollbar thumb drag keep drawer open
        composeRule.onNodeWithTag("folders_lazy_list").performMouseInput {
            scroll(20f, androidx.compose.ui.test.ScrollWheel.Vertical)
        }
        composeRule.waitForIdle()
        assertEquals(DrawerValue.Open, drawerState.currentValue)

        composeRule.onNodeWithTag("folders_lazy_list").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertEquals(DrawerValue.Open, drawerState.currentValue)

        // Dragging scrollbar down scrolls toward bottom folders smoothly
        composeRule.onNodeWithTag("folders_scrollbar").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertEquals(DrawerValue.Open, drawerState.currentValue)

        // Dragging scrollbar back up scrolls smoothly toward top
        composeRule.onNodeWithTag("folders_scrollbar").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertEquals(DrawerValue.Open, drawerState.currentValue)

        composeRule.onNodeWithTag("folders_lazy_list").performScrollToKey("folder_card_folder-sites")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("folder_row_folder-sites").assertIsDisplayed()
        composeRule.onNodeWithText("Ferramentas").assertIsDisplayed()
    }

    @Test
    fun `notes view mode preference persists across reads and controls NotesListScreen`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = NotesPreferences(context)

        prefs.setNotesGalleryView(true)
        assertTrue(prefs.notesGalleryViewFlow.first())

        prefs.setNotesGalleryView(false)
        assertFalse(prefs.notesGalleryViewFlow.first())
    }

    @Test
    fun `colored and lined notes render in both compact list and 3-column grid views`() {
        val styledNotes = listOf(
            sampleNotes[0].copy(pageColor = "#FACC15", pageBackground = "lines"),
            sampleNotes[1].copy(pageColor = "#4ADE80", pageBackground = null),
            sampleNotes[2].copy(pageColor = "#60A5FA", pageBackground = "lines"),
            sampleNotes[3].copy(pageColor = "#F9A8D4", pageBackground = "lines")
        )
        var isGallery by mutableStateOf(false)

        composeRule.setContent {
            AnoteVoceTheme {
                NotesListScreen(
                    currentFolder = sampleFolders.first(),
                    notes = styledNotes,
                    folders = sampleFolders,
                    matchingFolders = emptyList(),
                    searchQuery = "",
                    isSelectionMode = false,
                    selectedNoteIds = emptySet(),
                    hasUnlockedNotes = false,
                    isTrash = false,
                    isGalleryView = isGallery,
                    onToggleViewMode = { isGallery = !isGallery },
                    onSearchChange = {},
                    onSelectFolder = {},
                    onSetSelectionMode = {},
                    onToggleSelectNote = {},
                    onSelectAll = {},
                    onOpenSidebar = {},
                    onOpenNote = {},
                    onNewNote = {},
                    onTogglePin = {},
                    onDeleteSelected = {},
                    onMoveSelected = { _, _ -> },
                    onLockAll = {},
                    onRestoreNote = {},
                    onPurgeNote = {},
                    onPurgeTrash = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("note_row_n1").assertIsDisplayed()
        composeRule.onNodeWithTag("note_row_n2").assertIsDisplayed()
        composeRule.onNodeWithTag("note_row_n3").assertIsDisplayed()

        // Toggle to 3-column card grid via external callback
        composeRule.onNodeWithTag("notes_view_mode_button").performClick()
        composeRule.waitForIdle()
        assertTrue(isGallery)
        composeRule.onNodeWithTag("notes_compact_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("note_grid_card_n1").assertIsDisplayed()
        composeRule.onNodeWithTag("note_grid_card_n2").assertIsDisplayed()
        composeRule.onNodeWithTag("note_grid_card_n3").assertIsDisplayed()

        // Verify first 3 cards sit side-by-side on the same horizontal row
        val b1 = composeRule.onNodeWithTag("note_grid_card_n1").fetchSemanticsNode().boundsInRoot
        val b2 = composeRule.onNodeWithTag("note_grid_card_n2").fetchSemanticsNode().boundsInRoot
        val b3 = composeRule.onNodeWithTag("note_grid_card_n3").fetchSemanticsNode().boundsInRoot
        assertEquals(b1.top, b2.top, 2f)
        assertEquals(b2.top, b3.top, 2f)
        assertTrue(b1.right < b2.left && b2.right < b3.left)
    }

    @Test
    fun `dark mode preference persists across reads`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = NotesPreferences(context)

        prefs.setDarkMode(true)
        assertTrue(prefs.isDarkModeFlow.first())

        prefs.setDarkMode(false)
        assertFalse(prefs.isDarkModeFlow.first())
    }

    @Test
    fun `settings sheet shows Day Night mode and Backup without profile, organize folders, or trash`() {
        var darkMode by mutableStateOf(false)

        composeRule.setContent {
            AnoteVoceTheme(darkTheme = darkMode) {
                FoldersScreen(
                    folders = sampleFolders,
                    activeFolderId = "all",
                    isDrawerOpen = true,
                    isDarkMode = darkMode,
                    trashCount = 3,
                    autoSortChecklist = true,
                    pendingRestore = null,
                    getFolderNoteCount = { fid -> sampleNotes.count { it.folderId == fid } },
                    getSearchResults = { emptyList() },
                    getFolderSearchResults = { emptyList() },
                    onSelectFolder = {},
                    onOpenNote = {},
                    onNewNote = {},
                    onCreateFolder = {},
                    onRenameFolder = { _, _ -> },
                    onMoveFolder = { _, _ -> },
                    onDeleteFolder = {},
                    onSetDarkMode = { darkMode = it },
                    onSetAutoSortChecklist = {},
                    onSaveBackup = { _, _ -> },
                    onShareBackup = {},
                    onPickRestoreFile = {},
                    onConfirmRestore = {},
                    onCancelRestore = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folders_settings_button").performClick()
        composeRule.waitForIdle()

        // Day/Night mode and Backup are shown; deleted sections are absent
        composeRule.onNodeWithTag("settings_theme_day_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_theme_night_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_backup_row").assertIsDisplayed()
        composeRule.onNodeWithText("Backup das pastas").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_autosort_switch").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_profile_row").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_organize_folders_row").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_trash_row").assertDoesNotExist()

        // Switch to Night mode and back to Day mode inside ModalBottomSheet
        composeRule.onNodeWithTag("settings_theme_night_button")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertTrue(darkMode)
        assertTrue(AnoteColors.isDark)

        composeRule.onNodeWithTag("settings_theme_day_button")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertFalse(darkMode)
        assertFalse(AnoteColors.isDark)

        // Open Backup sheet and verify Save, Share, and Restore actions
        composeRule.onNodeWithTag("settings_backup_row")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("backup_save_device").assertIsDisplayed()
        composeRule.onNodeWithTag("backup_share").assertIsDisplayed()
        composeRule.onNodeWithTag("backup_restore").assertIsDisplayed()
    }

    @Test
    fun `custom folder three dots menu exposes Renomear pasta and Excluir pasta`() {
        var renamedPair: Pair<String, String>? = null
        var deletedId: String? = null

        composeRule.setContent {
            AnoteVoceTheme {
                FoldersScreen(
                    folders = sampleFolders,
                    activeFolderId = "all",
                    isDrawerOpen = true,
                    isDarkMode = false,
                    trashCount = 0,
                    autoSortChecklist = true,
                    pendingRestore = null,
                    getFolderNoteCount = { fid -> sampleNotes.count { it.folderId == fid } },
                    getSearchResults = { emptyList() },
                    getFolderSearchResults = { emptyList() },
                    onSelectFolder = {},
                    onOpenNote = {},
                    onNewNote = {},
                    onCreateFolder = {},
                    onRenameFolder = { id, newName -> renamedPair = id to newName },
                    onMoveFolder = { _, _ -> },
                    onDeleteFolder = { id -> deletedId = id },
                    onSetDarkMode = {},
                    onSetAutoSortChecklist = {},
                    onSaveBackup = { _, _ -> },
                    onShareBackup = {},
                    onPickRestoreFile = {},
                    onConfirmRestore = {},
                    onCancelRestore = {}
                )
            }
        }

        composeRule.waitForIdle()
        // System folders must not expose the 3-dots menu
        composeRule.onNodeWithTag("folder_more_button_all").assertDoesNotExist()
        composeRule.onNodeWithTag("folder_more_button_notas").assertDoesNotExist()

        // Custom folder exposes 3-dots menu with Renomear pasta & Excluir pasta
        composeRule.onNodeWithTag("folder_more_button_folder-casa-reforma").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_more_button_folder-casa-reforma").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("folder_menu_rename_folder-casa-reforma").assertIsDisplayed()
        composeRule.onNodeWithText("Renomear pasta").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_menu_delete_folder-casa-reforma").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir pasta").assertIsDisplayed()

        // Trigger Rename dialog from menu and confirm
        composeRule.onNodeWithTag("folder_menu_rename_folder-casa-reforma")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Renomear pasta").assertIsDisplayed()
        composeRule.onNodeWithText("OK")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("folder-casa-reforma" to "Casa Reforma", renamedPair)

        // Open menu again, trigger Delete confirmation, and confirm
        composeRule.onNodeWithTag("folder_more_button_folder-casa-reforma").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_menu_delete_folder-casa-reforma")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Apagar pasta?").assertIsDisplayed()
        composeRule.onNodeWithText("Apagar")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("folder-casa-reforma", deletedId)
    }

    @Test
    fun `holding and dragging custom folder reorders directly without legacy edit mode`() {
        var foldersState by mutableStateOf(sampleFolders)
        var selectedFolder: String? = null

        composeRule.setContent {
            AnoteVoceTheme {
                FoldersScreen(
                    folders = foldersState,
                    activeFolderId = "all",
                    isDrawerOpen = true,
                    isDarkMode = false,
                    trashCount = 0,
                    autoSortChecklist = true,
                    pendingRestore = null,
                    getFolderNoteCount = { 0 },
                    getSearchResults = { emptyList() },
                    getFolderSearchResults = { emptyList() },
                    onSelectFolder = { selectedFolder = it },
                    onOpenNote = {},
                    onNewNote = {},
                    onCreateFolder = {},
                    onRenameFolder = { _, _ -> },
                    onMoveFolder = { fromCustomIdx, toCustomIdx ->
                        val sys = foldersState.filter { it.isSystemRoot || it.id == "notas" }
                        val custom = foldersState.filter { !it.isSystemRoot && it.id != "notas" }.toMutableList()
                        val moved = custom.removeAt(fromCustomIdx)
                        custom.add(toCustomIdx, moved)
                        foldersState = sys + custom
                    },
                    onDeleteFolder = {},
                    onSetDarkMode = {},
                    onSetAutoSortChecklist = {},
                    onSaveBackup = { _, _ -> },
                    onShareBackup = {},
                    onPickRestoreFile = {},
                    onConfirmRestore = {},
                    onCancelRestore = {}
                )
            }
        }

        composeRule.waitForIdle()
        val row0Bounds = composeRule.onNodeWithTag("folder_row_folder-login-app").fetchSemanticsNode().boundsInRoot
        val row1Bounds = composeRule.onNodeWithTag("folder_row_folder-casa-reforma").fetchSemanticsNode().boundsInRoot
        val dragDistance = (row1Bounds.center.y - row0Bounds.center.y) + 20f

        // Press and hold first custom folder past long-press timeout, drag down past second custom folder, and release
        composeRule.onNodeWithTag("folder_row_folder-login-app").performTouchInput {
            down(center)
            advanceEventTime(650L)
            moveBy(androidx.compose.ui.geometry.Offset(0f, dragDistance), delayMillis = 120L)
            up()
        }
        composeRule.waitForIdle()

        // Legacy edit mode must NOT appear
        composeRule.onNodeWithTag("folders_done_editing_button").assertDoesNotExist()
        // Folder remains at its new dropped position and was NOT opened on drop
        assertEquals(null, selectedFolder)
        val newCustomOrder = foldersState.filter { !it.isSystemRoot && it.id != "notas" }.map { it.id }
        assertTrue(newCustomOrder.indexOf("folder-login-app") > newCustomOrder.indexOf("folder-casa-reforma"))

        // Subsequent normal tap still opens the folder
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.onNodeWithTag("folder_row_folder-login-app").performClick()
        composeRule.waitForIdle()
        assertEquals("folder-login-app", selectedFolder)
    }
}
