package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NotesPreferences
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteFormat
import com.example.data.model.TableData
import com.example.data.repository.NotesRepository
import com.example.ui.viewmodel.NotesViewModel
import com.example.ui.viewmodel.ViewMode
import com.example.utils.CryptoConfig
import com.example.utils.LockUtils
import com.example.utils.NoteLockRemovalOutcome
import com.example.utils.NoteLockUpdateOutcome
import com.example.utils.NoteProtectionError
import com.example.utils.NoteSessionVault
import com.example.utils.NoteUnlockOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Etapa2B2cSecurityAndConcurrencyTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: NotesPreferences
    private lateinit var vault: NoteSessionVault
    private lateinit var repository: NotesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("anote_voce.db")
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = NotesPreferences(context)
        vault = NoteSessionVault(trackRetiredBuffersForTest = true)
        repository = NotesRepository(
            context = context,
            db = db,
            prefs = prefs,
            sessionVault = vault,
            kdfIterations = CryptoConfig.DEFAULT_PBKDF2_ITERATIONS
        )
        runBlocking {
            db.folderDao().insertAll(
                listOf(
                    FolderEntity(id = "all", name = "Todas no Meu Phone", isSystemRoot = true, sortOrder = 0),
                    FolderEntity(id = "notas", name = "Notas", sortOrder = 1),
                    FolderEntity(id = "custom", name = "Pasta Segura", sortOrder = 2)
                )
            )
        }
    }

    @After
    fun tearDown() {
        runCatching { vault.close() }
        runCatching { db.close() }
        File(context.filesDir, "media").deleteRecursively()
        File(context.cacheDir, "shared_files").deleteRecursively()
        context.deleteDatabase("anote_voce.db")
    }

    private fun seedLegacyLockedEntity(
        id: String,
        folderId: String = "notas",
        password: String = "SenhaForte!2026",
        title: String = "Título Original",
        body: String = "Corpo protegido imutável",
        passwordHint: String? = "Dica confidencial",
        deletedAt: String? = null,
        isPinned: Boolean = true
    ): NoteEntity {
        val salt = LockUtils.generateSalt()
        val hash = LockUtils.hashPassword(password, salt)
        val entity = NoteEntity(
            id = id,
            folderId = folderId,
            title = title,
            body = body,
            updatedAt = "2026-12-06T12:00:00Z",
            timeFormatted = "12:00",
            dateCategory = "Hoje",
            isPinned = isPinned,
            isLocked = true,
            lockSalt = salt,
            lockHash = hash,
            passwordHint = passwordHint,
            checklistJson = """[{"id":"c1","text":"Item Original","checked":false}]""",
            tableJson = """[{"id":"table_0","headers":["Col A"],"rows":[["Val A"]],"position":0}]""",
            formatJson = """{"hierarchy":"title","bold":false,"checklistPosition":0,"tablePosition":0}""",
            pageBackground = "lines",
            pageColor = "#FACC15",
            deletedAt = deletedAt,
            cryptoVersion = 0
        )
        runBlocking { db.noteDao().upsert(entity) }
        return entity
    }

    private fun waitUntilMainLooperIdle(timeoutMs: Long = 10_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `D1_v1 unlocked note blocks content mutations in ViewModel and keeps envelope intact`() {
        val app = context.applicationContext as Application
        val vm = NotesViewModel(app)
        try {
            waitUntilMainLooperIdle { vm.folders.value.isNotEmpty() }

            vm.createNewNote("notas")
            waitUntilMainLooperIdle { vm.currentNoteId.value != null }
            val noteId = vm.currentNoteId.value!!

            vm.updateNoteTitle(noteId, "Título Original")
            vm.updateNoteBodyAndSpans(noteId, "Conteúdo Original", null)
            vm.updateNoteChecklist(noteId, listOf(ChecklistItem("c1", "Item 1", false)), 0)
            vm.updateNoteTable(noteId, TableData(listOf("H"), listOf(listOf("R"))))
            waitUntilMainLooperIdle {
                val n = vm.notes.value.firstOrNull { it.id == noteId }
                n != null && n.title == "Título Original" && n.body == "Conteúdo Original"
            }

            vm.lockNoteWithPassword(noteId, "SenhaV1!2026", "Dica")
            waitUntilMainLooperIdle { vm.notes.value.any { it.id == noteId && it.isLocked } }

            val lockedNote = vm.notes.value.first { it.id == noteId }
            vm.openNote(lockedNote)
            vm.submitUnlockPendingNote("SenhaV1!2026")
            waitUntilMainLooperIdle(15_000) {
                vm.viewMode.value == ViewMode.NOTE_EDITOR &&
                    vm.currentNote.value?.id == noteId &&
                    vm.currentNote.value?.cryptoVersion == 1 &&
                    vm.currentNote.value?.isUnlockedTemp == true
            }

            val v1Note = vm.currentNote.value!!
            assertTrue(v1Note.isV1ReadOnly)
            assertFalse(vm.canUndo.value)
            assertFalse(vm.canRedo.value)
            assertFalse(vm.hasBodyHistoryForTest(noteId))

            // Tentativas de mutação de conteúdo no ViewModel devem ser bloqueadas
            vm.updateNoteTitle(noteId, "Título Adulterado")
            vm.updateNoteBodyAndSpans(noteId, "Corpo Adulterado", null)
            vm.updateNoteFormat(noteId, NoteFormat(hierarchy = "body", bold = true))
            vm.updateNotePageBackground(noteId, "lines")
            vm.updateNotePageColor(noteId, "#123456")
            vm.updateNoteChecklist(noteId, emptyList(), null)
            vm.updateNoteTables(noteId, emptyList())
            vm.updateNoteTable(noteId, null)
            vm.attachScanToNote(noteId, "/tmp/fake.jpg")
            vm.undoBody(noteId)
            vm.redoBody(noteId)
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            val afterAttempts = vm.currentNote.value!!
            assertEquals("Título Original", afterAttempts.title)
            assertEquals("Conteúdo Original", afterAttempts.body)
            assertEquals(1, afterAttempts.checklist?.size)
            assertEquals(1, afterAttempts.resolvedTables().size)
            assertNull(afterAttempts.scanDataUrl)

            // Metadado seguro (fixar) permanece funcional sem expor dados
            vm.togglePin(noteId)
            waitUntilMainLooperIdle { vm.notes.value.firstOrNull { it.id == noteId }?.isPinned == true }

            vm.lockAllNotes()
            val reopenTarget = vm.notes.value.first { it.id == noteId }
            vm.openNote(reopenTarget)
            vm.submitUnlockPendingNote("SenhaV1!2026")
            waitUntilMainLooperIdle(15_000) {
                vm.viewMode.value == ViewMode.NOTE_EDITOR && vm.currentNote.value?.isUnlockedTemp == true
            }
            val reopened = vm.currentNote.value!!
            assertEquals("Título Original", reopened.title)
            assertEquals("Conteúdo Original", reopened.body)
            assertTrue(reopened.isPinned)
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun `D1_direct repository updateNote on V1 note persists only safe metadata without mutating payload`() = runBlocking {
        val legacy = seedLegacyLockedEntity(id = "d1-repo-v1", password = "PassRepo1")
        val unlocked = (repository.unlockAndMigrateNote(legacy.id, "PassRepo1") as NoteUnlockOutcome.Success).unlockedNote
        val originalEntity = db.noteDao().getById(legacy.id)!!

        repository.updateNote(
            unlocked.copy(
                folderId = "custom",
                isPinned = false,
                title = "Sobrescrito em Memória",
                body = "Texto sobrescrito",
                hasScan = true
            )
        )

        val entityAfter = db.noteDao().getById(legacy.id)!!
        assertEquals("custom", entityAfter.folderId)
        assertFalse(entityAfter.isPinned)
        assertFalse(entityAfter.hasScan)
        assertEquals("", entityAfter.title)
        assertEquals("", entityAfter.body)
        assertEquals(originalEntity.encryptedEnvelopeJson, entityAfter.encryptedEnvelopeJson)

        val reloaded = repository.getNoteById(legacy.id)!!
        assertEquals("Título Original", reloaded.title)
        assertEquals("Corpo protegido imutável", reloaded.body)
    }

    @Test
    fun `D2_concurrent deleteFolder moves closed V1 note, deletes new concurrent notes, and removes folder`() = runBlocking {
        val v1Closed = seedLegacyLockedEntity(id = "d2-v1-closed", folderId = "custom", password = "PassD2")
        assertTrue(repository.unlockAndMigrateNote(v1Closed.id, "PassD2") is NoteUnlockOutcome.Success)
        repository.lockAllNotes()
        val originalEnvelope = db.noteDao().getById(v1Closed.id)!!.encryptedEnvelopeJson!!

        val normal = repository.createNote("custom", title = "Normal", body = "Conteúdo")
        var injectedOnce = false
        repository.onBatchCandidatesCollectedForTest = { op, _ ->
            if (op == "deleteFolder" && !injectedOnce) {
                injectedOnce = true
                // Simula criação concorrente dentro da pasta entre coleta e aquisição de mutexes
                runBlocking {
                    repository.createNote("custom", title = "Concorrente", body = "Nova nota")
                }
            }
        }

        repository.deleteFolder("custom")

        assertFalse(db.folderDao().getAllOnce().any { it.id == "custom" })
        val movedV1 = db.noteDao().getById(v1Closed.id)!!
        assertEquals("notas", movedV1.folderId)
        assertNull(movedV1.deletedAt)
        assertEquals(originalEnvelope, movedV1.encryptedEnvelopeJson)

        val normalAfter = db.noteDao().getById(normal.id)!!
        assertNotNull(normalAfter.deletedAt)

        val concurrentNote = db.noteDao().getAllOnce().first { it.title == "Concorrente" }
        assertNotNull(concurrentNote.deletedAt)
    }

    @Test
    fun `D2_concurrent purgeTrash preserves concurrently restored note and invalidates purged vault session`() = runBlocking {
        val trashedV1 = seedLegacyLockedEntity(
            id = "d2-purge-v1",
            password = "PassPurge",
            deletedAt = "2026-12-01T00:00:00Z"
        )
        assertTrue(repository.unlockAndMigrateNote(trashedV1.id, "PassPurge") is NoteUnlockOutcome.Success)
        assertTrue(vault.hasActiveSession(trashedV1.id))

        val restoredConcurrently = repository.createNote("notas", title = "Restaurada", body = "Vivo")
        repository.softDeleteNote(restoredConcurrently.id)

        var restoredTriggered = false
        repository.onBatchCandidatesCollectedForTest = { op, _ ->
            if (op == "purgeTrash" && !restoredTriggered) {
                restoredTriggered = true
                runBlocking {
                    repository.restoreNote(restoredConcurrently.id)
                }
            }
        }

        repository.purgeTrash()

        assertNull(db.noteDao().getById(trashedV1.id))
        assertFalse(vault.hasActiveSession(trashedV1.id))
        val survived = db.noteDao().getById(restoredConcurrently.id)
        assertNotNull(survived)
        assertNull(survived!!.deletedAt)
    }

    @Test
    fun `D2_concurrent softDeleteNotes and moveNotes revalidate fresh lock state per note`() = runBlocking {
        val n1 = repository.createNote("notas", title = "N1", body = "B1")
        val n2 = repository.createNote("notas", title = "N2", body = "B2")
        val salt = LockUtils.generateSalt()
        val hash = LockUtils.hashPassword("LockD2", salt)

        var lockedConcurrently = false
        repository.onBatchCandidatesCollectedForTest = { op, _ ->
            if (op == "softDeleteNotes" && !lockedConcurrently) {
                lockedConcurrently = true
                runBlocking {
                    repository.setNoteLock(n2.id, true, salt, hash, null)
                }
            }
        }

        val (deleted, skipped) = repository.softDeleteNotes(listOf(n1.id, n2.id))
        assertEquals(1, deleted)
        assertEquals(1, skipped)
        assertNotNull(db.noteDao().getById(n1.id)!!.deletedAt)
        assertNull(db.noteDao().getById(n2.id)!!.deletedAt)

        val (moved, moveSkipped) = repository.moveNotes(listOf(n1.id, n2.id), "custom")
        assertEquals(1, moved)
        assertEquals(1, moveSkipped)
        assertEquals("custom", db.noteDao().getById(n1.id)!!.folderId)
        assertEquals("notas", db.noteDao().getById(n2.id)!!.folderId)
    }

    @Test
    fun `D3_stale ViewModel unlock after lockAllNotes does not open editor or retain vault session`() {
        val app = context.applicationContext as Application
        val vm = NotesViewModel(app)
        try {
            waitUntilMainLooperIdle { vm.folders.value.isNotEmpty() }

            vm.createNewNote("notas")
            waitUntilMainLooperIdle { vm.currentNoteId.value != null }
            val noteId = vm.currentNoteId.value!!

            vm.lockNoteWithPassword(noteId, "SenhaStale1", "Dica")
            waitUntilMainLooperIdle { vm.notes.value.any { it.id == noteId && it.isLocked } }

            val lockedNote = vm.notes.value.first { it.id == noteId }
            val hookExecuted = CompletableDeferred<Unit>()
            vm.onAfterUnlockSuccessBeforeUiApplyForTest = {
                vm.lockAllNotes()
                hookExecuted.complete(Unit)
            }

            vm.openNote(lockedNote)
            vm.submitUnlockPendingNote("SenhaStale1")

            waitUntilMainLooperIdle(15_000) { hookExecuted.isCompleted }
            waitUntilMainLooperIdle(15_000) {
                !vm.getSessionVaultForTest().hasActiveSession(noteId) &&
                    !vm.getRepositoryForTest().isSessionActiveForNote(noteId)
            }

            assertEquals(ViewMode.NOTES_LIST, vm.viewMode.value)
            assertNull(vm.currentNote.value)
            assertNull(vm.pendingLockedNote.value)
            assertFalse(vm.getSessionVaultForTest().hasActiveSession(noteId))
            assertFalse(vm.getRepositoryForTest().hasCachedDecryptedPayloadForTest(noteId))
            assertFalse(vm.hasBodyHistoryForTest())
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun `D3_stale ViewModel unlock after dismissUnlockPrompt revokes session and clears payload`() {
        val app = context.applicationContext as Application
        val vm = NotesViewModel(app)
        try {
            waitUntilMainLooperIdle { vm.folders.value.isNotEmpty() }

            vm.createNewNote("notas")
            waitUntilMainLooperIdle { vm.currentNoteId.value != null }
            val noteId = vm.currentNoteId.value!!

            vm.lockNoteWithPassword(noteId, "SenhaStale2", "Dica")
            waitUntilMainLooperIdle { vm.notes.value.any { it.id == noteId && it.isLocked } }

            val lockedNote = vm.notes.value.first { it.id == noteId }
            val enteredHook = CompletableDeferred<Unit>()
            val releaseHook = CompletableDeferred<Unit>()
            val finishedCheck = CompletableDeferred<Unit>()
            vm.onAfterUnlockSuccessBeforeUiApplyForTest = {
                enteredHook.complete(Unit)
                releaseHook.await()
            }

            vm.openNote(lockedNote)
            vm.submitUnlockPendingNote("SenhaStale2")

            waitUntilMainLooperIdle(15_000) { enteredHook.isCompleted }
            vm.dismissUnlockPrompt()
            assertNull(vm.pendingLockedNote.value)

            releaseHook.complete(Unit)
            waitUntilMainLooperIdle(15_000) {
                val clean = !vm.getSessionVaultForTest().hasActiveSession(noteId) &&
                    !vm.getRepositoryForTest().isSessionActiveForNote(noteId)
                if (clean) finishedCheck.complete(Unit)
                clean
            }

            assertTrue(finishedCheck.isCompleted)
            assertEquals(ViewMode.NOTES_LIST, vm.viewMode.value)
            assertNull(vm.currentNote.value)
            assertNull(vm.pendingLockedNote.value)
            assertFalse(vm.getSessionVaultForTest().hasActiveSession(noteId))
            assertFalse(vm.getRepositoryForTest().hasCachedDecryptedPayloadForTest(noteId))
            assertFalse(vm.hasBodyHistoryForTest())
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun `D3_bodyHistory is cleared upon locking note, lockAllNotes, and onCleared`() {
        val app = context.applicationContext as Application
        val vm = NotesViewModel(app)
        try {
            waitUntilMainLooperIdle { vm.folders.value.isNotEmpty() }

            vm.createNewNote("notas")
            waitUntilMainLooperIdle { vm.currentNoteId.value != null }
            val noteId = vm.currentNoteId.value!!

            vm.updateNoteBodyAndSpans(noteId, "Segredo em histórico", null)
            assertTrue(vm.hasBodyHistoryForTest(noteId))
            assertTrue(vm.canUndo.value)

            vm.lockNoteWithPassword(noteId, "SenhaHist1", "Dica")
            waitUntilMainLooperIdle {
                vm.viewMode.value == ViewMode.NOTES_LIST && vm.notes.value.any { it.id == noteId && it.isLocked }
            }

            assertFalse(vm.hasBodyHistoryForTest())
            assertFalse(vm.canUndo.value)
            assertFalse(vm.canRedo.value)
            assertNull(vm.currentNote.value)

            vm.clearForTest()
            assertFalse(vm.hasBodyHistoryForTest())
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun `D4_setNoteLock rejects V1 notes and blank lock credentials without mutating DB`() = runBlocking {
        val legacy = seedLegacyLockedEntity(id = "d4-v1", password = "PassD4")
        assertTrue(repository.unlockAndMigrateNote(legacy.id, "PassD4") is NoteUnlockOutcome.Success)
        val beforeV1 = db.noteDao().getById(legacy.id)!!

        val lockV1Outcome = repository.setNoteLock(legacy.id, true, "salt", "hash", "hint")
        assertEquals(NoteLockUpdateOutcome.Failure(NoteProtectionError.OperationNotAllowed), lockV1Outcome)

        val unlockDirectV1Outcome = repository.setNoteLock(legacy.id, false)
        assertEquals(NoteLockUpdateOutcome.Failure(NoteProtectionError.OperationNotAllowed), unlockDirectV1Outcome)

        val afterV1 = db.noteDao().getById(legacy.id)!!
        assertEquals(1, afterV1.cryptoVersion)
        assertEquals(beforeV1.encryptedEnvelopeJson, afterV1.encryptedEnvelopeJson)
        assertNull(afterV1.lockSalt)
        assertNull(afterV1.lockHash)

        val common = repository.createNote("notas", title = "Comum", body = "Texto")
        val blankSaltOutcome = repository.setNoteLock(common.id, true, "", "hash", null)
        val blankHashOutcome = repository.setNoteLock(common.id, true, "salt", " ", null)
        assertEquals(NoteLockUpdateOutcome.Failure(NoteProtectionError.OperationNotAllowed), blankSaltOutcome)
        assertEquals(NoteLockUpdateOutcome.Failure(NoteProtectionError.OperationNotAllowed), blankHashOutcome)
        assertFalse(db.noteDao().getById(common.id)!!.isLocked)
    }

    @Test
    fun `D5_verifyAndRemoveNoteLockWithOutcome returns typed errors including corrupt envelope and persistence failure`() = runBlocking {
        val v0 = seedLegacyLockedEntity(id = "d5-v0", password = "PassV0")
        val wrongV0 = repository.verifyAndRemoveNoteLockWithOutcome(v0.id, "Errada")
        assertEquals(NoteLockRemovalOutcome.Failure(NoteProtectionError.IncorrectLegacyPassword), wrongV0)
        assertTrue(db.noteDao().getById(v0.id)!!.isLocked)

        val v1 = seedLegacyLockedEntity(id = "d5-v1", password = "PassV1")
        assertTrue(repository.unlockAndMigrateNote(v1.id, "PassV1") is NoteUnlockOutcome.Success)
        val wrongV1 = repository.verifyAndRemoveNoteLockWithOutcome(v1.id, "ErradaV1")
        assertEquals(NoteLockRemovalOutcome.Failure(NoteProtectionError.AuthenticationFailed), wrongV1)
        assertTrue(db.noteDao().getById(v1.id)!!.isLocked)

        // Envelope adulterado -> InvalidEnvelope
        val validV1 = db.noteDao().getById(v1.id)!!
        db.noteDao().upsert(validV1.copy(encryptedEnvelopeJson = "{bad-json"))
        val badEnvelopeOutcome = repository.verifyAndRemoveNoteLockWithOutcome(v1.id, "PassV1")
        assertEquals(NoteLockRemovalOutcome.Failure(NoteProtectionError.InvalidEnvelope), badEnvelopeOutcome)

        // Nota inexistente e cryptoVersion não suportada
        assertEquals(
            NoteLockRemovalOutcome.Failure(NoteProtectionError.NoteNotFound),
            repository.verifyAndRemoveNoteLockWithOutcome("missing-id", "Pass")
        )
        db.noteDao().upsert(validV1.copy(cryptoVersion = 99))
        assertEquals(
            NoteLockRemovalOutcome.Failure(NoteProtectionError.UnsupportedCryptoVersion),
            repository.verifyAndRemoveNoteLockWithOutcome(v1.id, "PassV1")
        )

        // DB fechado -> PersistenceFailed sem propagar JobCancellationException
        val tempDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempVault = NoteSessionVault()
        val tempRepo = NotesRepository(context, tempDb, prefs, tempVault)
        tempDb.close()
        val closedDbOutcome = tempRepo.verifyAndRemoveNoteLockWithOutcome("any-id", "Pass")
        tempVault.close()
        assertEquals(NoteLockRemovalOutcome.Failure(NoteProtectionError.PersistenceFailed), closedDbOutcome)
    }

    @Test
    fun `D6_closed V1 note hides metadata and lock removal clears passwordHint along with credentials`() = runBlocking {
        val legacy = seedLegacyLockedEntity(
            id = "d6-meta",
            password = "PassD6",
            title = "Título Confidencial",
            body = "Corpo Secreto",
            passwordHint = "Dica Secreta"
        )
        assertTrue(repository.unlockAndMigrateNote(legacy.id, "PassD6") is NoteUnlockOutcome.Success)
        repository.lockAllNotes()

        val closedV1 = repository.notesFlow.first().first { it.id == legacy.id }
        assertTrue(closedV1.isV1ProtectedClosed)
        assertEquals("", closedV1.title)
        assertEquals("", closedV1.body)
        assertNull(closedV1.passwordHint)
        assertEquals("Nota protegida", closedV1.displayListTitle())

        val entityClosed = db.noteDao().getById(legacy.id)!!
        assertEquals("", entityClosed.title)
        assertEquals("", entityClosed.body)
        assertNull(entityClosed.passwordHint)
        assertNull(entityClosed.lockSalt)
        assertNull(entityClosed.lockHash)

        val removalOutcome = repository.verifyAndRemoveNoteLockWithOutcome(legacy.id, "PassD6")
        assertTrue(removalOutcome is NoteLockRemovalOutcome.Success)
        val restored = (removalOutcome as NoteLockRemovalOutcome.Success).unlockedNote
        assertFalse(restored.isLocked)
        assertEquals(0, restored.cryptoVersion)
        assertEquals("Título Confidencial", restored.title)
        assertEquals("Corpo Secreto", restored.body)
        assertNull(restored.passwordHint)
    }
}
