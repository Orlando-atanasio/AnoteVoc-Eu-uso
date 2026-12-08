package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteException
import android.os.Looper
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NotesPreferences
import com.example.data.model.BodySpan
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteFormat
import com.example.data.model.TableData
import com.example.data.repository.NotesRepository
import com.example.ui.viewmodel.NotesViewModel
import com.example.ui.viewmodel.ViewMode
import com.example.utils.CryptoConfig
import com.example.utils.CryptoException
import com.example.utils.CryptoManager
import com.example.utils.LockUtils
import com.example.utils.NoteLockRemovalOutcome
import com.example.utils.NoteProtectionCoordinator
import com.example.utils.NoteProtectionError
import com.example.utils.NoteSessionVault
import com.example.utils.NoteUnlockOutcome
import com.example.utils.ProtectedNotePayloadV1
import com.example.utils.ProtectedNoteSaveOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Etapa2B3ProtectedEditingTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: NotesPreferences
    private lateinit var vault: NoteSessionVault
    private lateinit var repository: NotesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("anote_voce.db")
        context.deleteDatabase("etapa2b3_wal_race.db")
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
                    FolderEntity(id = "cofre", name = "Cofre", sortOrder = 2)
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
        context.deleteDatabase("etapa2b3_wal_race.db")
    }

    private fun seedLegacyRichLockedEntity(
        id: String,
        folderId: String = "notas",
        password: String = "SenhaForte!2026",
        title: String = "Título Confidencial",
        body: String = "Corpo secreto inicial",
        subtitle: String? = "Subtítulo confidencial",
        passwordHint: String? = "Dica ultra secreta",
        checklistJson: String? = """[{"id":"chk1","text":"Revisar contrato","checked":true}]""",
        tableJson: String? = """[{"id":"tbl_1","headers":["Col1","Col2"],"rows":[["A1","B1"]],"position":5,"beforeChecklist":true},{"id":"tbl_2","headers":["Extra"],"rows":[["E1"]],"position":10}]""",
        formatJson: String? = """{"hierarchy":"heading","bold":true,"italic":true,"underline":false,"strikethrough":true,"checklistPosition":3,"tablePosition":5,"tableBeforeChecklist":true}""",
        bodySpansJson: String? = """[{"text":"Corpo secreto inicial","color":"#DC2626","bg":"#FEF08A","bold":true,"italic":false,"underline":true,"strikethrough":false}]""",
        pageBackground: String? = "grid",
        pageColor: String? = "#E0F2FE",
        hasScan: Boolean = true,
        scanDataUrl: String? = "/data/user/0/com.example/files/media/scan/doc_01.jpg",
        drawingDataUrl: String? = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
        isPinned: Boolean = true
    ): NoteEntity {
        val salt = LockUtils.generateSalt()
        val hash = LockUtils.hashPassword(password, salt)
        val entity = NoteEntity(
            id = id,
            folderId = folderId,
            title = title,
            body = body,
            updatedAt = "2026-12-08T10:00:00Z",
            timeFormatted = "10:00",
            dateCategory = "Hoje",
            isPinned = isPinned,
            isLocked = true,
            lockSalt = salt,
            lockHash = hash,
            passwordHint = passwordHint,
            checklistJson = checklistJson,
            tableJson = tableJson,
            subtitle = subtitle,
            hasScan = hasScan,
            scanDataUrl = scanDataUrl,
            drawingDataUrl = drawingDataUrl,
            formatJson = formatJson,
            bodySpansJson = bodySpansJson,
            pageBackground = pageBackground,
            pageColor = pageColor,
            cryptoVersion = 0
        )
        runBlocking { db.noteDao().upsert(entity) }
        return entity
    }

    private fun assertZeroCleartextInV1Entity(entity: NoteEntity) {
        assertEquals(CryptoConfig.CRYPTO_VERSION_V1, entity.cryptoVersion)
        assertTrue(entity.isLocked)
        assertNotNull(entity.encryptedEnvelopeJson)
        assertNull(entity.lockSalt)
        assertNull(entity.lockHash)
        assertNull(entity.passwordHint)
        assertEquals("", entity.title)
        assertEquals("", entity.body)
        assertNull(entity.subtitle)
        assertNull(entity.checklistJson)
        assertNull(entity.tableJson)
        assertNull(entity.formatJson)
        assertNull(entity.bodySpansJson)
        assertNull(entity.pageBackground)
        assertNull(entity.pageColor)
        assertNull(entity.scanDataUrl)
        assertNull(entity.drawingDataUrl)
    }

    private fun waitUntilMainLooperIdle(timeoutMs: Long = 12_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    // -------------------------------------------------------------------------
    // A. Edição e persistência cifrada
    // -------------------------------------------------------------------------

    @Test
    fun `A1_edit unlocked V1 note rotates nonce ciphertext and tag preserves wrapped DEK leaks zero cleartext and recovers on reopen`() = runBlocking {
        val noteId = "a1-v1-edit"
        val pass = "SenhaForte!A1"
        seedLegacyRichLockedEntity(id = noteId, password = pass)

        val unlock1 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        assertTrue(unlock1.migratedFromLegacy)
        assertTrue(unlock1.sessionGeneration > 0L)

        val entityBefore = db.noteDao().getById(noteId)!!
        assertZeroCleartextInV1Entity(entityBefore)
        val envBefore = CryptoManager.parseEncryptedNoteEnvelopeJson(entityBefore.encryptedEnvelopeJson!!)

        val saveOutcome = repository.saveProtectedNoteV1(
            editedNote = unlock1.unlockedNote.copy(
                title = "Título Atualizado 2B.3",
                body = "Conteúdo sigiloso editado pós-desbloqueio"
            ),
            expectedSessionGeneration = unlock1.sessionGeneration
        )
        assertTrue(saveOutcome is ProtectedNoteSaveOutcome.Success)
        val savedSuccess = saveOutcome as ProtectedNoteSaveOutcome.Success
        assertEquals("Título Atualizado 2B.3", savedSuccess.savedNote.title)
        assertEquals("Conteúdo sigiloso editado pós-desbloqueio", savedSuccess.savedNote.body)

        val entityAfter = db.noteDao().getById(noteId)!!
        assertZeroCleartextInV1Entity(entityAfter)
        val rawEnvAfter = entityAfter.encryptedEnvelopeJson!!
        assertFalse(rawEnvAfter.contains("Título Atualizado 2B.3"))
        assertFalse(rawEnvAfter.contains("Conteúdo sigiloso editado pós-desbloqueio"))
        assertFalse(rawEnvAfter.contains("Dica ultra secreta"))

        val envAfter = CryptoManager.parseEncryptedNoteEnvelopeJson(rawEnvAfter)
        // Novo nonce GCM, novo ciphertext e nova tag
        assertNotEquals(envBefore.nonceBase64, envAfter.nonceBase64)
        assertNotEquals(envBefore.ciphertextBase64, envAfter.ciphertextBase64)
        assertNotEquals(envBefore.authTagBase64, envAfter.authTagBase64)
        // Metadados da DEK protegida e KDF preservados integralmente
        assertEquals(envBefore.cryptoVersion, envAfter.cryptoVersion)
        assertEquals(envBefore.payloadSchemaVersion, envAfter.payloadSchemaVersion)
        assertEquals(envBefore.kdfId, envAfter.kdfId)
        assertEquals(envBefore.iterations, envAfter.iterations)
        assertEquals(envBefore.saltBase64, envAfter.saltBase64)
        assertEquals(envBefore.wrappedDekBase64, envAfter.wrappedDekBase64)
        assertEquals(envBefore.dekNonceBase64, envAfter.dekNonceBase64)
        assertEquals(envBefore.dekAuthTagBase64, envAfter.dekAuthTagBase64)

        // Bloqueia e confirma ocultação no domínio e no SQLite
        repository.lockNote(noteId)
        val closedDomain = repository.notesFlow.first().first { it.id == noteId }
        assertTrue(closedDomain.isV1ProtectedClosed)
        assertEquals("", closedDomain.title)
        assertEquals("", closedDomain.body)
        assertNull(closedDomain.passwordHint)
        assertFalse(vault.hasActiveSession(noteId))

        // Reabre com a senha original e confirma recuperação exata
        val unlock2 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        assertFalse(unlock2.migratedFromLegacy)
        assertEquals("Título Atualizado 2B.3", unlock2.unlockedNote.title)
        assertEquals("Conteúdo sigiloso editado pós-desbloqueio", unlock2.unlockedNote.body)
    }

    @Test
    fun `A2_multiple sequential edits generate distinct nonces and survive lock cycle`() = runBlocking {
        val noteId = "a2-multi-edit"
        val pass = "SenhaMulti!2026"
        seedLegacyLockedForTest(noteId, pass)

        val unlock = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        val nonces = mutableSetOf<String>()
        nonces.add(
            CryptoManager.parseEncryptedNoteEnvelopeJson(
                db.noteDao().getById(noteId)!!.encryptedEnvelopeJson!!
            ).nonceBase64
        )

        repeat(4) { step ->
            val outcome = repository.editProtectedNoteV1(
                noteId = noteId,
                expectedSessionGeneration = unlock.sessionGeneration
            ) { current ->
                current.copy(
                    title = "Versão $step",
                    body = "Texto etapa $step"
                )
            }
            assertTrue(outcome is ProtectedNoteSaveOutcome.Success)
            val env = CryptoManager.parseEncryptedNoteEnvelopeJson(
                db.noteDao().getById(noteId)!!.encryptedEnvelopeJson!!
            )
            assertTrue("Nonce repetido no passo $step", nonces.add(env.nonceBase64))
            assertZeroCleartextInV1Entity(db.noteDao().getById(noteId)!!)
        }

        repository.lockAllNotes()
        val reopened = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        assertEquals("Versão 3", reopened.unlockedNote.title)
        assertEquals("Texto etapa 3", reopened.unlockedNote.body)
    }

    private fun seedLegacyLockedForTest(id: String, pass: String): NoteEntity =
        seedLegacyRichLockedEntity(id = id, password = pass)

    // -------------------------------------------------------------------------
    // B. Preservação integral do payload (campos ricos, anexo de scan e remoção)
    // -------------------------------------------------------------------------

    @Test
    fun `B1_partial edit preserves subtitle hint checklist tables format spans colors drawing and scan attachment`() = runBlocking {
        val noteId = "b1-preserve"
        val pass = "SenhaRica!2026"
        val expectedScanPath = "/data/user/0/com.example/files/media/scan/scan_b1.jpg"
        val expectedDrawing = "data:image/png;base64,AAAA_B1_DRAWING"
        seedLegacyRichLockedEntity(
            id = noteId,
            password = pass,
            scanDataUrl = expectedScanPath,
            drawingDataUrl = expectedDrawing
        )

        val u1 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        // Edição parcial altera apenas o título
        val editRes = repository.editProtectedNoteV1(noteId, u1.sessionGeneration) { cur ->
            cur.copy(title = "Apenas Título Alterado")
        }
        assertTrue(editRes is ProtectedNoteSaveOutcome.Success)
        assertZeroCleartextInV1Entity(db.noteDao().getById(noteId)!!)

        repository.lockNote(noteId)
        val u2 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        val note = u2.unlockedNote
        assertEquals("Apenas Título Alterado", note.title)
        assertEquals("Corpo secreto inicial", note.body)
        assertEquals("Subtítulo confidencial", note.subtitle)
        assertEquals("Dica ultra secreta", note.passwordHint)
        assertEquals("grid", note.pageBackground)
        assertEquals("#E0F2FE", note.pageColor)
        assertEquals(expectedDrawing, note.drawingDataUrl)
        assertTrue(note.hasScan)
        assertEquals(expectedScanPath, note.scanDataUrl)
        assertEquals(1, note.checklist?.size)
        assertEquals("Revisar contrato", note.checklist?.first()?.text)
        assertEquals(true, note.checklist?.first()?.checked)
        assertEquals(2, note.resolvedTables().size)
        assertEquals("tbl_1", note.resolvedTables()[0].id)
        assertEquals("tbl_2", note.resolvedTables()[1].id)
        assertEquals("heading", note.format?.hierarchy)
        assertEquals(true, note.format?.bold)
        assertEquals(true, note.format?.strikethrough)
        assertEquals("#DC2626", note.bodySpans?.firstOrNull()?.color)
    }

    @Test
    fun `B2_editing rich fields and scan attachment persists encrypted and restores intact on lock removal`() = runBlocking {
        val noteId = "b2-rich-scan"
        val pass = "SenhaScan!2026"
        seedLegacyRichLockedEntity(
            id = noteId,
            password = pass,
            hasScan = false,
            scanDataUrl = null
        )

        val u1 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        val newChecklist = listOf(
            ChecklistItem("c1", "Passo 1", true),
            ChecklistItem("c2", "Passo 2", false)
        )
        val newTables = listOf(
            TableData(headers = listOf("Item", "Valor"), rows = listOf(listOf("Item X", "99")), id = "t_new", position = 0)
        )
        val newSpans = listOf(
            BodySpan(text = "Texto rico novo", color = "#2563EB", bg = "#DBEAFE", bold = true, italic = true)
        )
        val newFormat = NoteFormat(hierarchy = "subheading", bold = true, italic = true, checklistPosition = 4, tablePosition = 0)
        val scanPath = "/data/user/0/com.example/files/media/scan/scan_novo.jpg"

        val attachRes = repository.editProtectedNoteV1(noteId, u1.sessionGeneration) { cur ->
            cur.copy(
                subtitle = "Subtítulo Novo",
                body = "Texto rico novo",
                checklist = newChecklist,
                table = newTables.first(),
                tables = newTables,
                format = newFormat,
                bodySpans = newSpans,
                pageBackground = "dots",
                pageColor = "#DCFCE7",
                hasScan = true,
                scanDataUrl = scanPath
            )
        }
        assertTrue(attachRes is ProtectedNoteSaveOutcome.Success)
        val entityWithScan = db.noteDao().getById(noteId)!!
        assertZeroCleartextInV1Entity(entityWithScan)
        assertTrue(entityWithScan.hasScan)
        assertNull(entityWithScan.scanDataUrl)

        // Agora remove o scan em nova edição protegida
        val removeScanRes = repository.editProtectedNoteV1(noteId, u1.sessionGeneration) { cur ->
            cur.copy(hasScan = false, scanDataUrl = null)
        }
        assertTrue(removeScanRes is ProtectedNoteSaveOutcome.Success)
        val entityNoScan = db.noteDao().getById(noteId)!!
        assertFalse(entityNoScan.hasScan)
        assertZeroCleartextInV1Entity(entityNoScan)

        // Bloqueia e reanexa scan via novo desbloqueio, depois remove senha para validar restauração completa
        repository.lockAllNotes()
        val u2 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        assertFalse(u2.unlockedNote.hasScan)
        assertNull(u2.unlockedNote.scanDataUrl)

        val reattach = repository.editProtectedNoteV1(noteId, u2.sessionGeneration) { cur ->
            cur.copy(hasScan = true, scanDataUrl = scanPath)
        }
        assertTrue(reattach is ProtectedNoteSaveOutcome.Success)

        val removal = repository.verifyAndRemoveNoteLockWithOutcome(noteId, pass)
        assertTrue(removal is NoteLockRemovalOutcome.Success)
        val restored = (removal as NoteLockRemovalOutcome.Success).unlockedNote
        assertFalse(restored.isLocked)
        assertEquals(0, restored.cryptoVersion)
        assertEquals("Subtítulo Novo", restored.subtitle)
        assertEquals("Texto rico novo", restored.body)
        assertEquals("Dica ultra secreta", restored.passwordHint)
        assertEquals(2, restored.checklist?.size)
        assertEquals("t_new", restored.resolvedTables().firstOrNull()?.id)
        assertEquals("dots", restored.pageBackground)
        assertEquals("#DCFCE7", restored.pageColor)
        assertEquals("#2563EB", restored.bodySpans?.firstOrNull()?.color)
        assertTrue(restored.hasScan)
        assertEquals(scanPath, restored.scanDataUrl)
    }

    // -------------------------------------------------------------------------
    // C. Integridade criptográfica
    // -------------------------------------------------------------------------

    @Test
    fun `C1_edited envelope decrypts directly rejects tampered ciphertext tag wrong password and wrong noteId AAD`() = runBlocking {
        val noteId = "c1-crypto-integrity"
        val pass = "SenhaCripto!C1"
        seedLegacyRichLockedEntity(id = noteId, password = pass)

        val u1 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        val saveRes = repository.editProtectedNoteV1(noteId, u1.sessionGeneration) {
            it.copy(title = "Validado C1", body = "Payload autenticado")
        }
        assertTrue(saveRes is ProtectedNoteSaveOutcome.Success)

        val entity = db.noteDao().getById(noteId)!!
        val envJson = entity.encryptedEnvelopeJson!!
        val parsed = CryptoManager.parseEncryptedNoteEnvelopeJson(envJson)

        // 1. Decifragem direta com CryptoManager usando senha correta
        val dek = CryptoManager.unwrapDekWithPassword(noteId, parsed.toProtectedDekEnvelope(), pass)
        try {
            val decryptedJson = CryptoManager.decryptTextWithDek(
                noteId = noteId,
                dek = dek,
                ciphertext = parsed.toContentCiphertext(),
                cryptoVersion = parsed.cryptoVersion,
                payloadSchemaVersion = parsed.payloadSchemaVersion
            )
            val payload = NoteProtectionCoordinator.parsePayloadJsonStrict(decryptedJson)
            assertEquals("Validado C1", payload.title)
            assertEquals("Payload autenticado", payload.body)

            // 2. Tag adulterada deve falhar na autenticação
            val tagBytes = java.util.Base64.getDecoder().decode(parsed.authTagBase64)
            tagBytes[0] = (tagBytes[0].toInt() xor 0xFF).toByte()
            val tamperedTagEnv = parsed.copy(authTagBase64 = java.util.Base64.getEncoder().encodeToString(tagBytes))
            try {
                CryptoManager.decryptTextWithDek(
                    noteId = noteId,
                    dek = dek,
                    ciphertext = tamperedTagEnv.toContentCiphertext()
                )
                fail("Tag adulterada deveria falhar na decifragem")
            } catch (_: CryptoException.InvalidPasswordOrCorruptedDataException) {
                // Esperado
            }

            // 3. Ciphertext adulterado deve falhar na autenticação
            val ctBytes = java.util.Base64.getDecoder().decode(parsed.ciphertextBase64)
            ctBytes[0] = (ctBytes[0].toInt() xor 0x0F).toByte()
            val tamperedCtEnv = parsed.copy(ciphertextBase64 = java.util.Base64.getEncoder().encodeToString(ctBytes))
            try {
                CryptoManager.decryptTextWithDek(
                    noteId = noteId,
                    dek = dek,
                    ciphertext = tamperedCtEnv.toContentCiphertext()
                )
                fail("Ciphertext adulterado deveria falhar")
            } catch (_: CryptoException.InvalidPasswordOrCorruptedDataException) {
                // Esperado
            }
        } finally {
            CryptoManager.wipe(dek)
        }

        // 4. Senha errada e transferência do envelope para outro noteId (AAD mismatch) devem falhar no repositório
        repository.lockAllNotes()
        assertEquals(
            NoteUnlockOutcome.Failure(NoteProtectionError.AuthenticationFailed),
            repository.unlockAndMigrateNote(noteId, "SenhaIncorreta")
        )

        val foreignId = "c1-foreign-note"
        db.noteDao().upsert(entity.copy(id = foreignId))
        assertEquals(
            NoteUnlockOutcome.Failure(NoteProtectionError.AuthenticationFailed),
            repository.unlockAndMigrateNote(foreignId, pass)
        )

        // Corrupção persistida no banco é rejeitada ao tentar reabrir
        db.noteDao().upsert(entity.copy(encryptedEnvelopeJson = CryptoManager.toJson(parsed.copy(authTagBase64 = parsed.dekAuthTagBase64))))
        val corruptedReopen = repository.unlockAndMigrateNote(noteId, pass)
        assertTrue(corruptedReopen is NoteUnlockOutcome.Failure)
        assertEquals(NoteProtectionError.AuthenticationFailed, (corruptedReopen as NoteUnlockOutcome.Failure).error)
    }

    @Test
    fun `C2_oversized payload fails cleanly without mutating envelope or downgrading cryptoVersion`() = runBlocking {
        val noteId = "c2-oversize"
        val pass = "SenhaLimite!C2"
        seedLegacyRichLockedEntity(id = noteId, password = pass)

        val u1 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        val envBefore = db.noteDao().getById(noteId)!!.encryptedEnvelopeJson!!

        // Valida limite direto no coordinator
        val dek = CryptoManager.unwrapDekWithPassword(
            noteId,
            CryptoManager.parseEncryptedNoteEnvelopeJson(envBefore).toProtectedDekEnvelope(),
            pass
        )
        try {
            val oversizedPayload = ProtectedNotePayloadV1(
                title = "Grande",
                body = "X".repeat(2048)
            )
            try {
                NoteProtectionCoordinator.reencryptEnvelopeWithSessionDek(
                    noteId = noteId,
                    existingEnvelopeJson = envBefore,
                    updatedPayload = oversizedPayload,
                    dek = dek,
                    maxPayloadBytes = 512
                )
                fail("Payload acima do limite deveria lançar PayloadTooLarge")
            } catch (ex: com.example.utils.NoteProtectionFailureException) {
                assertEquals(NoteProtectionError.PayloadTooLarge, ex.error)
            }
        } finally {
            CryptoManager.wipe(dek)
        }

        // Também testa via repositório com payload > MAX_PROTECTED_PAYLOAD_BYTES
        val hugeBody = "A".repeat(NoteProtectionCoordinator.MAX_PROTECTED_PAYLOAD_BYTES + 1024)
        val repoOutcome = repository.saveProtectedNoteV1(
            editedNote = u1.unlockedNote.copy(body = hugeBody),
            expectedSessionGeneration = u1.sessionGeneration
        )
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.PayloadTooLarge), repoOutcome)

        val entityAfter = db.noteDao().getById(noteId)!!
        assertEquals(envBefore, entityAfter.encryptedEnvelopeJson)
        assertEquals(CryptoConfig.CRYPTO_VERSION_V1, entityAfter.cryptoVersion)
        assertTrue(entityAfter.isLocked)
        assertZeroCleartextInV1Entity(entityAfter)
        // Sessão permanece intacta para edições válidas subsequentes
        assertTrue(repository.isSessionActiveForNote(noteId))
        val validRetry = repository.editProtectedNoteV1(noteId, u1.sessionGeneration) {
            it.copy(body = "Tamanho normal")
        }
        assertTrue(validRetry is ProtectedNoteSaveOutcome.Success)
        assertEquals(CryptoConfig.CRYPTO_VERSION_V1, db.noteDao().getById(noteId)!!.cryptoVersion)
    }

    // -------------------------------------------------------------------------
    // D. Segurança de sessão e gerações
    // -------------------------------------------------------------------------

    @Test
    fun `D1_save enforces active session generation vault close lockNote lockAllNotes and cross-note isolation`() = runBlocking {
        val noteA = "d1-note-a"
        val noteB = "d1-note-b"
        val passA = "PassA!2026"
        val passB = "PassB!2026"
        seedLegacyRichLockedEntity(id = noteA, password = passA, title = "Nota A")
        seedLegacyRichLockedEntity(id = noteB, password = passB, title = "Nota B")

        // Nota A desbloqueada, Nota B fechada -> tentar salvar Nota B deve falhar com SessionClosed
        val uA1 = repository.unlockAndMigrateNote(noteA, passA) as NoteUnlockOutcome.Success
        val saveBWhileLocked = repository.saveProtectedNoteV1(
            editedNote = NoteProtectionCoordinator.toDomainNote(
                entity = db.noteDao().getById(noteB)!!,
                isUnlockedTemp = true
            ).copy(title = "Invasão Nota B"),
            expectedSessionGeneration = uA1.sessionGeneration
        )
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), saveBWhileLocked)

        // Desbloqueia Nota B e tenta salvar Nota B usando geração da Nota A -> SessionClosed
        val uB = repository.unlockAndMigrateNote(noteB, passB) as NoteUnlockOutcome.Success
        assertNotEquals(uA1.sessionGeneration, uB.sessionGeneration)
        val crossGenAttempt = repository.editProtectedNoteV1(noteB, uA1.sessionGeneration) {
            it.copy(title = "Geração errada")
        }
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), crossGenAttempt)

        // Bloqueia e reabre Nota A -> geração obsoleta (uA1) falha com SessionClosed, nova geração (uA2) funciona
        repository.lockNote(noteA)
        val saveAfterLockNote = repository.editProtectedNoteV1(noteA, uA1.sessionGeneration) {
            it.copy(title = "Após lockNote")
        }
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), saveAfterLockNote)

        val uA2 = repository.unlockAndMigrateNote(noteA, passA) as NoteUnlockOutcome.Success
        assertTrue(uA2.sessionGeneration > uA1.sessionGeneration)
        val staleGenAfterReopen = repository.editProtectedNoteV1(noteA, uA1.sessionGeneration) {
            it.copy(title = "Sessão antiga A1")
        }
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), staleGenAfterReopen)

        val currentGenOk = repository.editProtectedNoteV1(noteA, uA2.sessionGeneration) {
            it.copy(title = "Sessão atual A2")
        }
        assertTrue(currentGenOk is ProtectedNoteSaveOutcome.Success)

        // lockAllNotes invalida ambas
        repository.lockAllNotes()
        assertEquals(
            ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed),
            repository.editProtectedNoteV1(noteA, uA2.sessionGeneration) { it.copy(title = "X") }
        )
        assertEquals(
            ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed),
            repository.editProtectedNoteV1(noteB, uB.sessionGeneration) { it.copy(title = "Y") }
        )

        // closeSessionVault bloqueia definitivamente
        val uA3 = repository.unlockAndMigrateNote(noteA, passA) as NoteUnlockOutcome.Success
        repository.closeSessionVault()
        assertEquals(
            ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed),
            repository.editProtectedNoteV1(noteA, uA3.sessionGeneration) { it.copy(title = "Pós closeVault") }
        )
        assertFalse(vault.hasActiveSession(noteA))
    }

    @Test
    fun `D2_ViewModel rejects edit with obsolete sessionGeneration cleanly without overwriting persisted V1 data`() {
        val app = context.applicationContext as Application
        val vm = NotesViewModel(app)
        try {
            waitUntilMainLooperIdle { vm.folders.value.isNotEmpty() }

            vm.createNewNote("notas")
            waitUntilMainLooperIdle { vm.currentNoteId.value != null }
            val noteId = vm.currentNoteId.value!!
            vm.updateNoteTitle(noteId, "Original VM")
            vm.updateNoteBodyAndSpans(noteId, "Corpo VM", null)
            waitUntilMainLooperIdle {
                vm.notes.value.firstOrNull { it.id == noteId }?.title == "Original VM"
            }

            vm.lockNoteWithPassword(noteId, "SenhaVm!D2", "Dica")
            waitUntilMainLooperIdle { vm.notes.value.any { it.id == noteId && it.isLocked } }

            vm.openNote(vm.notes.value.first { it.id == noteId })
            vm.submitUnlockPendingNote("SenhaVm!D2")
            waitUntilMainLooperIdle(15_000) {
                vm.viewMode.value == ViewMode.NOTE_EDITOR && vm.currentNote.value?.isUnlockedTemp == true
            }

            // Troca a geração da sessão diretamente no repositório sem atualizar activeV1SessionGenerations do VM,
            // simulando edição pendente com sessão obsoleta.
            val repo = vm.getRepositoryForTest()
            val gen1 = repo.getCurrentSessionGenerationForTest(noteId)
            assertNotNull(gen1)
            runBlocking {
                repo.lockNote(noteId)
                val reopened = repo.unlockAndMigrateNote(noteId, "SenhaVm!D2") as NoteUnlockOutcome.Success
                assertTrue(reopened.sessionGeneration > gen1!!)
            }

            vm.updateNoteTitle(noteId, "Edição Obsoleta Rejeitada")
            waitUntilMainLooperIdle(10_000) {
                vm.viewMode.value == ViewMode.NOTES_LIST && vm.toastMessage.value != null
            }

            assertEquals(NoteProtectionError.SessionClosed.userMessage, vm.toastMessage.value)
            assertEquals(ViewMode.NOTES_LIST, vm.viewMode.value)
            assertNull(vm.currentNote.value)
            assertFalse(vm.hasBodyHistoryForTest())

            val persisted = runBlocking { repo.getNoteById(noteId)!! }
            assertEquals("Original VM", persisted.title)
        } finally {
            vm.clearForTest()
        }
    }

    // -------------------------------------------------------------------------
    // E. Concorrência e atomicidade
    // -------------------------------------------------------------------------

    @Test
    fun `E1_barrier race edit vs lockNote and lockAllNotes never commits or leaks active payload after lock`() = runBlocking {
        val noteId = "e1-edit-lock"
        val pass = "PassE1!Lock"
        seedLegacyRichLockedEntity(id = noteId, password = pass, title = "Inicial E1")

        // Cenário 1: lockNote dispara antes da cifragem com DEK
        val u1 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        val env1 = db.noteDao().getById(noteId)!!.encryptedEnvelopeJson!!
        val beforeEncryptLatch = CountDownLatch(1)
        val resumeEncrypt = CompletableDeferred<Unit>()
        repository.onAfterV1PayloadPreparedBeforeEncryptForTest = { id ->
            if (id == noteId) {
                beforeEncryptLatch.countDown()
                resumeEncrypt.await()
            }
        }

        val outcome1 = coroutineScope {
            val saveJob = async(Dispatchers.Default) {
                repository.editProtectedNoteV1(noteId, u1.sessionGeneration) { it.copy(title = "Race Lock 1") }
            }
            assertTrue(beforeEncryptLatch.await(5, TimeUnit.SECONDS))
            repository.lockNote(noteId)
            resumeEncrypt.complete(Unit)
            saveJob.await()
        }
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), outcome1)
        assertEquals(env1, db.noteDao().getById(noteId)!!.encryptedEnvelopeJson)
        assertFalse(vault.hasActiveSession(noteId))
        assertFalse(repository.hasCachedDecryptedPayloadForTest(noteId))

        // Cenário 2: lockAllNotes dispara dentro da transação antes da escrita -> rollback
        repository.onAfterV1PayloadPreparedBeforeEncryptForTest = null
        val u2 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        val env2 = db.noteDao().getById(noteId)!!.encryptedEnvelopeJson!!
        val insideTxLatch = CountDownLatch(1)
        repository.onInsideV1SaveTransactionBeforeWriteForTest = { id ->
            if (id == noteId) {
                insideTxLatch.countDown()
                repository.lockAllNotes()
            }
        }
        val outcome2 = repository.editProtectedNoteV1(noteId, u2.sessionGeneration) { it.copy(title = "Race Lock 2") }
        assertTrue(insideTxLatch.await(5, TimeUnit.SECONDS))
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), outcome2)
        assertEquals(env2, db.noteDao().getById(noteId)!!.encryptedEnvelopeJson)
        assertFalse(vault.hasActiveSession(noteId))
        assertFalse(repository.hasCachedDecryptedPayloadForTest(noteId))

        // Cenário 3: lockNote após commit, antes de atualizar cache em memória -> cache não ressuscita sessão fechada
        repository.onInsideV1SaveTransactionBeforeWriteForTest = null
        val u3 = repository.unlockAndMigrateNote(noteId, pass) as NoteUnlockOutcome.Success
        repository.onAfterV1SaveCommitBeforeCacheUpdateForTest = { id ->
            if (id == noteId) {
                repository.lockNote(id)
            }
        }
        val outcome3 = repository.editProtectedNoteV1(noteId, u3.sessionGeneration) { it.copy(title = "Post Commit Lock") }
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), outcome3)
        assertFalse(vault.hasActiveSession(noteId))
        assertFalse(repository.hasCachedDecryptedPayloadForTest(noteId))
    }

    @Test
    fun `E2_barrier race edit vs softDeleteNote and purgeNote never resurrects purged note or leaves active session`() = runBlocking {
        // Parte 1: Edit pausado antes da transação + softDeleteNote concorrente -> edit aplica sem ressuscitar deletedAt ou softDelete preserva
        val softId = "e2-soft-del"
        val pass = "PassE2!Del"
        seedLegacyRichLockedEntity(id = softId, password = pass, title = "E2 Soft")
        val uSoft = repository.unlockAndMigrateNote(softId, pass) as NoteUnlockOutcome.Success
        val afterEncryptLatch = CountDownLatch(1)
        val allowTx = CompletableDeferred<Unit>()
        repository.onAfterV1EncryptBeforeTransactionForTest = { id ->
            if (id == softId) {
                afterEncryptLatch.countDown()
                allowTx.await()
            }
        }

        val softRes = coroutineScope {
            val editJob = async(Dispatchers.Default) {
                repository.editProtectedNoteV1(softId, uSoft.sessionGeneration) { it.copy(title = "Editado E2") }
            }
            assertTrue(afterEncryptLatch.await(5, TimeUnit.SECONDS))
            val delJob = async(Dispatchers.IO) {
                repository.softDeleteNote(softId)
            }
            // Dá pequeno intervalo para delJob enfileirar no noteMutex(softId) e libera editJob
            Thread.sleep(50)
            allowTx.complete(Unit)
            val e = editJob.await()
            delJob.await()
            e
        }
        assertTrue(softRes is ProtectedNoteSaveOutcome.Success)
        val softEntity = db.noteDao().getById(softId)!!
        assertNotNull(softEntity.deletedAt)
        assertZeroCleartextInV1Entity(softEntity)

        // Parte 2: Edit pausado antes da transação vs purgeNote (e após purgeNote)
        val purgeId = "e2-purge"
        seedLegacyRichLockedEntity(id = purgeId, password = pass, title = "E2 Purge")
        val uPurge = repository.unlockAndMigrateNote(purgeId, pass) as NoteUnlockOutcome.Success
        val purgeLatch = CountDownLatch(1)
        val allowPurgeTx = CompletableDeferred<Unit>()
        repository.onAfterV1EncryptBeforeTransactionForTest = { id ->
            if (id == purgeId) {
                purgeLatch.countDown()
                allowPurgeTx.await()
            }
        }
        val purgeOutcome = coroutineScope {
            val editJob = async(Dispatchers.Default) {
                repository.editProtectedNoteV1(purgeId, uPurge.sessionGeneration) { it.copy(title = "Nunca Ressuscitada") }
            }
            assertTrue(purgeLatch.await(5, TimeUnit.SECONDS))
            val purgeJob = async(Dispatchers.IO) {
                repository.purgeNote(purgeId)
            }
            Thread.sleep(50)
            allowPurgeTx.complete(Unit)
            val e = editJob.await()
            purgeJob.await()
            e
        }
        assertTrue(purgeOutcome is ProtectedNoteSaveOutcome.Success)
        // purgeNote rodou em seguida sob mutex e excluiu definitivamente a nota + sessão
        assertNull(db.noteDao().getById(purgeId))
        assertFalse(vault.hasActiveSession(purgeId))
        assertFalse(repository.hasCachedDecryptedPayloadForTest(purgeId))
        assertTrue(vault.isOwnedKeyBufferZeroedForTest(purgeId))

        // Qualquer edição após purgeNote retorna NoteNotFound e não recria linha em SQLite
        repository.onAfterV1EncryptBeforeTransactionForTest = null
        val staleSave = repository.saveProtectedNoteV1(uPurge.unlockedNote.copy(title = "Fantasma"))
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed), staleSave)
        assertNull(db.noteDao().getById(purgeId))
    }

    @Test
    fun `E3_barrier race edit vs verifyAndRemoveNoteLockWithOutcome yields single consistent outcome`() = runBlocking {
        // Caso 1: edit detém mutex primeiro; verifyAndRemove espera no mutex -> edit salva, remoção vê novo envelope ou requer nova leitura; estado final consistente
        val id1 = "e3-edit-then-remove"
        val pass = "PassE3!Mix"
        seedLegacyRichLockedEntity(id1, password = pass, title = "Original E3")
        val u1 = repository.unlockAndMigrateNote(id1, pass) as NoteUnlockOutcome.Success

        val prepLatch = CountDownLatch(1)
        val releaseEdit = CompletableDeferred<Unit>()
        repository.onAfterV1PayloadPreparedBeforeEncryptForTest = { id ->
            if (id == id1) {
                prepLatch.countDown()
                releaseEdit.await()
            }
        }
        val (editOut1, remOut1) = coroutineScope {
            val editJob = async(Dispatchers.Default) {
                repository.editProtectedNoteV1(id1, u1.sessionGeneration) { it.copy(title = "Editado Antes da Remoção") }
            }
            assertTrue(prepLatch.await(5, TimeUnit.SECONDS))
            val remJob = async(Dispatchers.IO) {
                repository.verifyAndRemoveNoteLockWithOutcome(id1, pass)
            }
            Thread.sleep(50)
            releaseEdit.complete(Unit)
            editJob.await() to remJob.await()
        }
        assertTrue(editOut1 is ProtectedNoteSaveOutcome.Success)
        assertTrue(remOut1 is NoteLockRemovalOutcome.Success)
        val final1 = db.noteDao().getById(id1)!!
        assertFalse(final1.isLocked)
        assertEquals(0, final1.cryptoVersion)
        assertNull(final1.encryptedEnvelopeJson)
        assertEquals("Editado Antes da Remoção", final1.title)
        assertEquals("Dica ultra secreta", final1.passwordHint)

        // Caso 2: verifyAndRemove detém mutex antes da escrita; edição concorrente espera no mutex e falha limpo sem vazar ou corromper
        repository.onAfterV1PayloadPreparedBeforeEncryptForTest = null
        val id2 = "e3-remove-then-edit"
        seedLegacyRichLockedEntity(id2, password = pass, title = "Original E3-2")
        val u2 = repository.unlockAndMigrateNote(id2, pass) as NoteUnlockOutcome.Success

        val remLatch = CountDownLatch(1)
        val releaseRem = CompletableDeferred<Unit>()
        repository.onInsideVerifyAndRemoveBeforeWriteForTest = { id ->
            if (id == id2) {
                remLatch.countDown()
                runBlocking { releaseRem.await() }
            }
        }
        val (remOut2, concurrentEditOutcome) = coroutineScope {
            val remJob = async(Dispatchers.Default) {
                repository.verifyAndRemoveNoteLockWithOutcome(id2, pass)
            }
            assertTrue(remLatch.await(5, TimeUnit.SECONDS))
            val editJob = async(Dispatchers.IO) {
                repository.editProtectedNoteV1(id2, u2.sessionGeneration) {
                    it.copy(title = "Tentativa Pós-Remoção")
                }
            }
            Thread.sleep(50)
            releaseRem.complete(Unit)
            remJob.await() to editJob.await()
        }
        assertTrue(remOut2 is NoteLockRemovalOutcome.Success)
        assertTrue(
            concurrentEditOutcome == ProtectedNoteSaveOutcome.Failure(NoteProtectionError.SessionClosed) ||
                concurrentEditOutcome == ProtectedNoteSaveOutcome.Failure(NoteProtectionError.OperationNotAllowed)
        )
        val final2 = db.noteDao().getById(id2)!!
        assertFalse(final2.isLocked)
        assertEquals(0, final2.cryptoVersion)
        assertNull(final2.encryptedEnvelopeJson)
        assertEquals("Original E3-2", final2.title)
    }

    @Test
    fun `E4_concurrent edits preserve deltas with editProtectedNoteV1 and detect stale envelopes across WAL repositories`() = runBlocking {
        // Parte 1: Duas edições concorrentes independentes de campos distintos no mesmo repositório
        // usando editProtectedNoteV1 (sem perda de atualização).
        val id = "e4-concurrent-deltas"
        val pass = "PassE4!Race"
        seedLegacyRichLockedEntity(id, password = pass, title = "Título Inicial", body = "Corpo Inicial")
        val u = repository.unlockAndMigrateNote(id, pass) as NoteUnlockOutcome.Success

        val startGate = CountDownLatch(1)
        val (outTitle, outBody) = coroutineScope {
            val j1 = async(Dispatchers.Default) {
                startGate.await()
                repository.editProtectedNoteV1(id, u.sessionGeneration) { cur ->
                    cur.copy(title = "Título Concorrente")
                }
            }
            val j2 = async(Dispatchers.IO) {
                startGate.await()
                repository.editProtectedNoteV1(id, u.sessionGeneration) { cur ->
                    cur.copy(body = "Corpo Concorrente")
                }
            }
            startGate.countDown()
            j1.await() to j2.await()
        }
        assertTrue(outTitle is ProtectedNoteSaveOutcome.Success)
        assertTrue(outBody is ProtectedNoteSaveOutcome.Success)

        repository.lockAllNotes()
        val reopened = repository.unlockAndMigrateNote(id, pass) as NoteUnlockOutcome.Success
        assertEquals("Título Concorrente", reopened.unlockedNote.title)
        assertEquals("Corpo Concorrente", reopened.unlockedNote.body)

        // Parte 2: Corrida real entre dois repositórios independentes sobre banco WAL (sem hooks)
        context.deleteDatabase("etapa2b3_wal_race.db")
        val walDb = Room.databaseBuilder(context, AppDatabase::class.java, "etapa2b3_wal_race.db")
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
        val vaultA = NoteSessionVault(trackRetiredBuffersForTest = true)
        val vaultB = NoteSessionVault(trackRetiredBuffersForTest = true)
        val repoA = NotesRepository(context, walDb, prefs, vaultA)
        val repoB = NotesRepository(context, walDb, prefs, vaultB)
        try {
            walDb.folderDao().insertAll(
                listOf(
                    FolderEntity(id = "all", name = "Todas no Meu Phone", isSystemRoot = true, sortOrder = 0),
                    FolderEntity(id = "notas", name = "Notas", sortOrder = 1)
                )
            )
            val walId = "e4-wal-race"
            val salt = LockUtils.generateSalt()
            val hash = LockUtils.hashPassword(pass, salt)
            walDb.noteDao().upsert(
                NoteEntity(
                    id = walId,
                    folderId = "notas",
                    title = "WAL Inicial",
                    body = "WAL Corpo Inicial",
                    updatedAt = "2026-12-08T10:00:00Z",
                    timeFormatted = "10:00",
                    dateCategory = "Hoje",
                    isPinned = false,
                    isLocked = true,
                    lockSalt = salt,
                    lockHash = hash,
                    passwordHint = "Dica WAL",
                    cryptoVersion = 0
                )
            )
            // Migra e depois abre sessão simultânea em repoA e repoB
            val uWalA = repoA.unlockAndMigrateNote(walId, pass) as NoteUnlockOutcome.Success
            val uWalB = repoB.unlockAndMigrateNote(walId, pass) as NoteUnlockOutcome.Success

            val walGate = CountDownLatch(1)
            val (walOutA, walOutB) = coroutineScope {
                val jobA = async(Dispatchers.Default) {
                    walGate.await()
                    repoA.editProtectedNoteV1(walId, uWalA.sessionGeneration) {
                        it.copy(title = "Vencedor A", body = "Corpo Vencedor A")
                    }
                }
                val jobB = async(Dispatchers.IO) {
                    walGate.await()
                    repoB.editProtectedNoteV1(walId, uWalB.sessionGeneration) {
                        it.copy(title = "Vencedor B", body = "Corpo Vencedor B")
                    }
                }
                walGate.countDown()
                jobA.await() to jobB.await()
            }

            // Ou ambos serializam em sequência ou um falha limpo com ConcurrentModification; nenhum corrompe o envelope
            val validA = walOutA is ProtectedNoteSaveOutcome.Success ||
                walOutA == ProtectedNoteSaveOutcome.Failure(NoteProtectionError.ConcurrentModification)
            val validB = walOutB is ProtectedNoteSaveOutcome.Success ||
                walOutB == ProtectedNoteSaveOutcome.Failure(NoteProtectionError.ConcurrentModification)
            assertTrue(validA && validB)
            assertTrue(walOutA is ProtectedNoteSaveOutcome.Success || walOutB is ProtectedNoteSaveOutcome.Success)

            val persistedWal = walDb.noteDao().getById(walId)!!
            assertZeroCleartextInV1Entity(persistedWal)
            repoA.lockAllNotes()
            val verifiedWal = repoA.unlockAndMigrateNote(walId, pass) as NoteUnlockOutcome.Success
            assertTrue(
                verifiedWal.unlockedNote.title == "Vencedor A" ||
                    verifiedWal.unlockedNote.title == "Vencedor B"
            )
        } finally {
            runCatching { vaultA.close() }
            runCatching { vaultB.close() }
            runCatching { walDb.close() }
            context.deleteDatabase("etapa2b3_wal_race.db")
        }
    }

    @Test
    fun `E5_envelope modified between initial read and transaction write returns ConcurrentModification and rolls back`() = runBlocking {
        val id = "e5-stale-envelope"
        val pass = "PassE5!Stale"
        seedLegacyRichLockedEntity(id, password = pass, title = "E5 Base")
        val u = repository.unlockAndMigrateNote(id, pass) as NoteUnlockOutcome.Success
        val originalEntity = db.noteDao().getById(id)!!

        // Modifica o envelope no banco entre a leitura inicial e a entrada na transação de gravação
        val externalEnvelope = originalEntity.encryptedEnvelopeJson!! + " "
        var hookFired = false
        repository.onAfterV1EncryptBeforeTransactionForTest = { noteId ->
            if (noteId == id) {
                hookFired = true
                val cur = db.noteDao().getById(noteId)!!
                db.noteDao().upsert(cur.copy(encryptedEnvelopeJson = externalEnvelope))
            }
        }

        val outcome = repository.editProtectedNoteV1(id, u.sessionGeneration) {
            it.copy(title = "Tentativa E5")
        }
        assertTrue(hookFired)
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.ConcurrentModification), outcome)

        // Transação de edição não sobrescreveu o envelope mais recente e preservou estado consistente sem texto claro
        val after = db.noteDao().getById(id)!!
        assertEquals(externalEnvelope, after.encryptedEnvelopeJson)
        assertZeroCleartextInV1Entity(after)
        assertEquals("E5 Base", repository.getNoteById(id)!!.title)
    }

    @Test
    fun `E6_SQLite failure inside save transaction rolls back preserves prior envelope and caches zero cleartext`() = runBlocking {
        val id = "e6-db-failure"
        val pass = "PassE6!Fail"
        seedLegacyRichLockedEntity(id, password = pass, title = "Intacto E6", body = "Corpo Intacto E6")
        val u = repository.unlockAndMigrateNote(id, pass) as NoteUnlockOutcome.Success
        val envBefore = db.noteDao().getById(id)!!.encryptedEnvelopeJson!!

        repository.onInsideV1SaveTransactionBeforeWriteForTest = { noteId ->
            if (noteId == id) {
                throw SQLiteException("Simulated disk full during V1 save")
            }
        }

        val outcome = repository.editProtectedNoteV1(id, u.sessionGeneration) {
            it.copy(title = "Falha Persistência", body = "Não deve persistir")
        }
        assertEquals(ProtectedNoteSaveOutcome.Failure(NoteProtectionError.PersistenceFailed), outcome)

        val entityAfter = db.noteDao().getById(id)!!
        assertEquals(envBefore, entityAfter.encryptedEnvelopeJson)
        assertZeroCleartextInV1Entity(entityAfter)

        // Payload em memória não foi contaminado pela edição que falhou
        val activeNote = repository.getNoteById(id)!!
        assertEquals("Intacto E6", activeNote.title)
        assertEquals("Corpo Intacto E6", activeNote.body)

        // Nova tentativa sem falha continua funcionando normalmente
        repository.onInsideV1SaveTransactionBeforeWriteForTest = null
        val retry = repository.editProtectedNoteV1(id, u.sessionGeneration) {
            it.copy(title = "Recuperado E6")
        }
        assertTrue(retry is ProtectedNoteSaveOutcome.Success)
        repository.lockNote(id)
        val reopened = repository.unlockAndMigrateNote(id, pass) as NoteUnlockOutcome.Success
        assertEquals("Recuperado E6", reopened.unlockedNote.title)
    }
}
