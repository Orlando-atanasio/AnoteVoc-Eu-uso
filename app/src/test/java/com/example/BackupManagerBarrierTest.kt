package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.data.model.UserProfile
import com.example.ui.viewmodel.NotesViewModel
import com.example.utils.BackupBuildResult
import com.example.utils.BackupManager
import com.example.utils.BackupParseResult
import com.example.utils.BackupShareResult
import com.example.utils.LockedNotesBackupBlockedException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import org.xmlpull.v1.XmlPullParser
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupManagerBarrierTest {

    private lateinit var context: Context

    private val testFolders = listOf(
        Folder(id = "all", name = "Todas no Meu Phone", isSystemRoot = true),
        Folder(id = "notas", name = "Notas")
    )

    private val unlockedNote = Note(
        id = "n-unlocked",
        folderId = "notas",
        title = "Nota Comum",
        body = "Texto visível sem bloqueio",
        updatedAt = "2026-12-06T10:00:00Z",
        timeFormatted = "10:00",
        isLocked = false
    )

    private val legacyLockedNote = Note(
        id = "n-locked-legacy",
        folderId = "notas",
        title = "Segredo Legado",
        body = "Conteúdo legado protegido",
        updatedAt = "2026-12-06T10:05:00Z",
        timeFormatted = "10:05",
        isLocked = true,
        isUnlockedTemp = false,
        lockSalt = "salt123",
        lockHash = "hash456",
        passwordHint = "dica"
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("anote_voce.db")
        cleanBackupDirs()
    }

    @After
    fun tearDown() {
        cleanBackupDirs()
        context.deleteDatabase("anote_voce.db")
    }

    private fun waitUntilIdle(timeoutMs: Long = 5000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun cleanBackupDirs() {
        File(context.cacheDir, "shared_files").deleteRecursively()
        File(context.filesDir, "backups").deleteRecursively()
        File(context.filesDir, "media").deleteRecursively()
    }

    @Test
    fun `export with only unlocked notes succeeds across build, save, share, and V1 import`() {
        val json = BackupManager.buildBackupJson(
            context = context,
            folders = testFolders,
            notes = listOf(unlockedNote),
            profile = UserProfile(name = "Ana")
        )
        assertTrue(json.contains("\"version\":1") || json.contains("\"version\": 1"))
        assertTrue(json.contains("Nota Comum"))

        val shareResult = BackupManager.prepareShareBackup(
            context = context,
            folders = testFolders,
            notes = listOf(unlockedNote),
            profile = UserProfile(name = "Ana"),
            name = "ok-backup"
        )
        assertTrue(shareResult is BackupShareResult.Ready)
        val shareDir = File(context.cacheDir, "shared_files")
        assertTrue(File(shareDir, "ok-backup.json").exists())

        val importUri = Uri.fromFile(File(shareDir, "ok-backup.json"))
        val parsed = BackupManager.parseBackupFromUri(context, importUri)
        assertTrue(parsed is BackupParseResult.Success)
        val data = (parsed as BackupParseResult.Success).data
        assertEquals(1, data.notes.size)
        assertEquals("Nota Comum", data.notes.first().title)
    }

    @Test
    fun `export is blocked when a locked note exists regardless of unlockedTemp state`() {
        val tempUnlockedLockedNote = unlockedNote.copy(
            id = "n-locked-temp-open",
            title = "Protegida Temporariamente Aberta",
            isLocked = true,
            isUnlockedTemp = true
        )

        val buildResult = BackupManager.tryBuildBackupJson(
            context = context,
            folders = testFolders,
            notes = listOf(unlockedNote, tempUnlockedLockedNote),
            profile = UserProfile()
        )
        assertTrue(buildResult is BackupBuildResult.Blocked)
        assertEquals(
            BackupManager.LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE,
            (buildResult as BackupBuildResult.Blocked).message
        )

        try {
            BackupManager.buildBackupJson(
                context = context,
                folders = testFolders,
                notes = listOf(unlockedNote, tempUnlockedLockedNote),
                profile = UserProfile()
            )
            fail("Esperava LockedNotesBackupBlockedException")
        } catch (ex: LockedNotesBackupBlockedException) {
            assertEquals(BackupManager.LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE, ex.message)
        }
    }

    @Test
    fun `export is blocked for legacy locked notes and locked notes in trash with zero residual files`() {
        val trashedLockedNote = legacyLockedNote.copy(
            id = "n-locked-trashed",
            deletedAt = "2026-12-06T08:00:00Z"
        )

        listOf(legacyLockedNote, trashedLockedNote).forEach { locked ->
            cleanBackupDirs()

            val saveRes = BackupManager.saveBackupToDevice(
                context = context,
                folders = testFolders,
                notes = listOf(unlockedNote, locked),
                profile = UserProfile(),
                name = "blocked-save",
                folderName = "AnoteVocê"
            )
            assertFalse(saveRes.ok)
            assertEquals(BackupManager.LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE, saveRes.message)
            assertFalse(File(context.filesDir, "backups").exists())

            val shareRes = BackupManager.prepareShareBackup(
                context = context,
                folders = testFolders,
                notes = listOf(unlockedNote, locked),
                profile = UserProfile(),
                name = "blocked-share"
            )
            assertTrue(shareRes is BackupShareResult.Blocked)
            assertEquals(
                BackupManager.LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE,
                (shareRes as BackupShareResult.Blocked).message
            )

            val shareIntent = BackupManager.prepareShareBackupIntent(
                context = context,
                folders = testFolders,
                notes = listOf(unlockedNote, locked),
                profile = UserProfile(),
                name = "blocked-share-intent"
            )
            assertNull(shareIntent)
            val sharedDir = File(context.cacheDir, "shared_files")
            assertTrue(!sharedDir.exists() || sharedDir.listFiles().isNullOrEmpty())
        }
    }

    @Test
    fun `import of legacy V1 backup containing locked note remains functional`() {
        val legacyJson = """
            {
              "app": "AnoteVocê",
              "version": 1,
              "exportedAt": "2026-12-05T12:00:00Z",
              "folders": [
                {"id": "notas", "name": "Notas", "isSmart": false, "isSystemRoot": false}
              ],
              "notes": [
                {
                  "id": "legacy-1",
                  "folderId": "notas",
                  "title": "Nota V1 Bloqueada",
                  "body": "Segredo V1",
                  "updatedAt": "2026-12-05T12:00:00Z",
                  "timeFormatted": "12:00",
                  "dateCategory": "Hoje",
                  "isPinned": false,
                  "isLocked": true,
                  "lockSalt": "v1salt",
                  "lockHash": "v1hash",
                  "passwordHint": "dica v1"
                }
              ]
            }
        """.trimIndent()
        val tmp = File(context.cacheDir, "legacy_v1_import.json").apply { writeText(legacyJson) }
        try {
            val result = BackupManager.parseBackupFromUri(context, Uri.fromFile(tmp))
            assertTrue(result is BackupParseResult.Success)
            val parsed = (result as BackupParseResult.Success).data
            assertEquals(1, parsed.notes.size)
            val imported = parsed.notes.first()
            assertTrue(imported.isLocked)
            assertFalse(imported.isUnlockedTemp)
            assertEquals("v1salt", imported.lockSalt)
            assertEquals("v1hash", imported.lockHash)
            assertEquals("Nota V1 Bloqueada", imported.title)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `viewModel surfaces controlled message and blocks share callback when locked note exists`() {
        val app = context.applicationContext as Application
        val viewModel = NotesViewModel(app)
        waitUntilIdle { viewModel.folders.value.isNotEmpty() }

        viewModel.createNewNote("notas")
        waitUntilIdle { viewModel.currentNoteId.value != null }
        val createdId = viewModel.currentNoteId.value
        assertNotNull(createdId)

        viewModel.lockNoteWithPassword(createdId!!, "1234", "dica")
        waitUntilIdle { viewModel.notes.value.any { it.isLocked } }
        assertTrue(viewModel.notes.value.any { it.isLocked })

        viewModel.clearToast()
        viewModel.saveBackupToDevice("teste-bloqueado", "AnoteVocê")
        waitUntilIdle { viewModel.toastMessage.value != null }
        assertEquals(BackupManager.LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE, viewModel.toastMessage.value)

        viewModel.clearToast()
        var shareCallbackIntent: Intent? = null
        var callbackInvoked = false
        viewModel.createShareBackupIntent("teste-share-bloqueado") { intent ->
            callbackInvoked = true
            shareCallbackIntent = intent
        }
        waitUntilIdle { viewModel.toastMessage.value != null }
        assertFalse(callbackInvoked)
        assertNull(shareCallbackIntent)
        assertEquals(BackupManager.LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE, viewModel.toastMessage.value)
        assertTrue(!File(context.cacheDir, "shared_files").exists() || File(context.cacheDir, "shared_files").listFiles().isNullOrEmpty())
    }

    @Test
    fun `fileProvider xml restricts paths strictly to cache shared_files and rejects files media`() {
        val parser = context.resources.getXml(R.xml.file_paths)
        val declaredTags = mutableListOf<Triple<String, String?, String?>>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name != "paths") {
                declaredTags.add(
                    Triple(
                        parser.name,
                        parser.getAttributeValue(null, "name"),
                        parser.getAttributeValue(null, "path")
                    )
                )
            }
            event = parser.next()
        }
        assertEquals(listOf(Triple("cache-path", "shared_files", "shared_files/")), declaredTags)

        val authority = "${context.packageName}.fileprovider"
        val mediaDir = File(context.filesDir, "media/scan").apply { mkdirs() }
        val privateMediaFile = File(mediaDir, "scan_private.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        try {
            FileProvider.getUriForFile(context, authority, privateMediaFile)
            fail("FileProvider não deveria expor files/media/")
        } catch (_: IllegalArgumentException) {
            // Esperado após remoção de <files-path name="media_files" path="media/" />
        }
    }
}
