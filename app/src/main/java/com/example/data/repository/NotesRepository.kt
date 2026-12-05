package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NotesPreferences
import com.example.data.model.BodySpan
import com.example.data.model.ChecklistItem
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.data.model.NoteFormat
import com.example.data.model.TableData
import com.example.data.model.UserProfile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class NotesRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: NotesPreferences
) {
    private val gson = Gson()
    private val folderDao = db.folderDao()
    private val noteDao = db.noteDao()

    // Session-only unlocked note IDs (NEVER persisted to disk - C3)
    private val unlockedNoteIds = MutableStateFlow<Set<String>>(emptySet())

    companion object {
        const val TRASH_RETENTION_DAYS = 30L
        private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
    }

    val foldersFlow: Flow<List<Folder>> = folderDao.observeAll().combine(MutableStateFlow(Unit)) { list, _ ->
        list.map { it.toDomain() }
    }

    val notesFlow: Flow<List<Note>> = combine(
        noteDao.observeAll(),
        unlockedNoteIds
    ) { entities, unlocked ->
        entities.map { it.toDomain(isUnlockedTemp = unlocked.contains(it.id)) }
    }

    val userProfileFlow: Flow<UserProfile> = prefs.userProfileFlow
    val notesGalleryViewFlow: Flow<Boolean> = prefs.notesGalleryViewFlow
    val darkModeFlow: Flow<Boolean> = prefs.isDarkModeFlow

    suspend fun initializeIfNeeded() {
        val starterCustomFolders = listOf(
            "folder-login-app" to "Login app",
            "folder-casa-reforma" to "Casa e reforma",
            "folder-servicos-prestados" to "Serviços prestados",
            "folder-investimentos" to "Investimentos",
            "folder-orcamento" to "Orçamento",
            "folder-emails" to "E-mails",
            "folder-prompt" to "Prompt",
            "folder-empresas-desqualificadas" to "Empresas desqualificadas",
            "folder-banco-corretora" to "Banco e corretora",
            "folder-automoveis" to "Automóveis",
            "folder-dicas-macetes" to "Dicas e macetes",
            "folder-usucapiao" to "Usucapião",
            "folder-licitacoes" to "Licitações",
            "folder-estudos-geral" to "Estudos em geral",
            "folder-telefonia-internet" to "Telefonia/internet",
            "folder-tabela-precos" to "Tabela/preços praticados",
            "folder-medicos-remedios" to "Médicos/remédios",
            "folder-filhos" to "Filhos",
            "folder-criacao-app" to "Criação de app",
            "folder-normas-padroes" to "Normas e padrões",
            "folder-comparativo-smartphones" to "Comparativo de smartphones",
            "folder-filmes" to "Filmes",
            "folder-supermercados" to "Supermercados",
            "folder-nomes-peixes" to "Nomes de peixes",
            "folder-ferramentas" to "Ferramentas",
            "folder-sites" to "Sites"
        )

        if (!prefs.isSeeded()) {
            val now = Instant.now()
            val timeStr = LocalDateTime.ofInstant(now, ZoneId.systemDefault()).format(TIME_FMT)
            val initialFolders = listOf(
                FolderEntity(
                    id = "all",
                    name = "Todas no Meu Phone",
                    isSystemRoot = true,
                    sortOrder = 0
                ),
                FolderEntity(
                    id = "notas",
                    name = "Notas",
                    isSystemRoot = false,
                    sortOrder = 1
                )
            ) + starterCustomFolders.mapIndexed { idx, (id, name) ->
                FolderEntity(
                    id = id,
                    name = name,
                    isSystemRoot = false,
                    sortOrder = 2 + idx
                )
            }
            val welcomeNote = Note(
                id = "note-boas-vindas",
                folderId = "notas",
                title = "Boas-vindas ao AnoteVocê",
                body = "Toque para editar. Use a barra de ferramentas para checklist, tabela, câmera e desenho.",
                updatedAt = now.toString(),
                timeFormatted = timeStr,
                dateCategory = "Hoje",
                isPinned = false,
                isLocked = false
            )
            folderDao.insertAll(initialFolders)
            noteDao.upsert(welcomeNote.toEntity())
            prefs.markSeeded()
            prefs.markStarterFoldersV2()
            prefs.markStarterFoldersV3()
        } else {
            // Ensure system root name, add/update starter folders once if missing, & purge expired trash
            val folders = folderDao.getAllOnce()
            val allFolder = folders.firstOrNull { it.id == "all" }
            if (allFolder != null && allFolder.name != "Todas no Meu Phone") {
                folderDao.upsert(allFolder.copy(name = "Todas no Meu Phone"))
            }
            if (!prefs.hasStarterFoldersV3()) {
                val renameLegacyIds = mapOf(
                    "folder-login-app" to "Login app",
                    "folder-casa-reforma" to "Casa e reforma",
                    "folder-servicos-prestados" to "Serviços prestados"
                )
                for ((id, newName) in renameLegacyIds) {
                    val existing = folders.firstOrNull { it.id == id }
                    if (existing != null && existing.name != newName) {
                        folderDao.upsert(existing.copy(name = newName))
                    }
                }

                val existingNames = folders.map { it.name.trim().lowercase() }.toSet()
                val existingIds = folders.map { it.id }.toSet()
                var nextOrder = (folders.maxOfOrNull { it.sortOrder } ?: 1) + 1
                val toInsert = starterCustomFolders.mapNotNull { (id, name) ->
                    if (existingIds.contains(id) || existingNames.contains(name.lowercase())) {
                        null
                    } else {
                        FolderEntity(
                            id = id,
                            name = name,
                            isSystemRoot = false,
                            sortOrder = nextOrder++
                        )
                    }
                }
                if (toInsert.isNotEmpty()) {
                    folderDao.insertAll(toInsert)
                }
                prefs.markStarterFoldersV2()
                prefs.markStarterFoldersV3()
            }
            purgeExpiredTrash()
        }
    }

    private suspend fun purgeExpiredTrash() {
        val now = Instant.now()
        val all = noteDao.getAllOnce()
        for (entity in all) {
            val del = entity.deletedAt ?: continue
            val deletedInstant = runCatching { Instant.parse(del) }.getOrNull() ?: continue
            val days = ChronoUnit.DAYS.between(deletedInstant, now)
            if (days >= TRASH_RETENTION_DAYS) {
                noteDao.deleteById(entity.id)
            }
        }
    }

    // Folder operations
    suspend fun createFolder(name: String, isSmart: Boolean = false): Folder {
        val current = folderDao.getAllOnce()
        val maxOrder = current.maxOfOrNull { it.sortOrder } ?: 1
        val folder = Folder(
            id = "folder-${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "Nova Pasta" },
            isSmart = isSmart,
            isSystemRoot = false
        )
        folderDao.upsert(folder.toEntity(maxOrder + 1))
        return folder
    }

    suspend fun updateFolderName(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existing = folderDao.getAllOnce().firstOrNull { it.id == id } ?: return
        folderDao.upsert(existing.copy(name = trimmed))
    }

    suspend fun reorderFolders(orderedCustomIds: List<String>) {
        val all = folderDao.getAllOnce()
        val fixed = all.filter { it.isSystemRoot || it.id == "notas" }.sortedBy { it.sortOrder }
        val byId = all.associateBy { it.id }
        val updated = mutableListOf<FolderEntity>()
        var order = 0
        fixed.forEach { updated.add(it.copy(sortOrder = order++)) }
        orderedCustomIds.forEach { id ->
            byId[id]?.let {
                if (!it.isSystemRoot && it.id != "notas") {
                    updated.add(it.copy(sortOrder = order++))
                }
            }
        }
        folderDao.insertAll(updated)
    }

    suspend fun deleteFolder(id: String) {
        val now = Instant.now().toString()
        val notes = noteDao.getAllOnce()
        val unlocked = unlockedNoteIds.value
        val toUpdate = notes.mapNotNull { n ->
            if (n.folderId != id || n.deletedAt != null) return@mapNotNull null
            val isLockedClosed = n.isLocked && !unlocked.contains(n.id)
            if (isLockedClosed) {
                n.copy(folderId = "notas")
            } else {
                n.copy(deletedAt = now)
            }
        }
        if (toUpdate.isNotEmpty()) {
            noteDao.insertAll(toUpdate)
        }
        folderDao.deleteById(id)
    }

    // Note operations
    suspend fun createNote(folderId: String, title: String = "", body: String = ""): Note {
        val targetFolderId = if (folderId == "all" || folderId == "trash") "notas" else folderId
        val now = Instant.now()
        val timeFormatted = LocalDateTime.ofInstant(now, ZoneId.systemDefault()).format(TIME_FMT)
        val note = Note(
            id = "note-${System.currentTimeMillis()}-${(100..999).random()}",
            folderId = targetFolderId,
            title = title,
            body = body,
            updatedAt = now.toString(),
            timeFormatted = timeFormatted,
            dateCategory = "Hoje",
            isPinned = false,
            isLocked = false
        )
        noteDao.upsert(note.toEntity())
        return note
    }

    suspend fun updateNote(note: Note, bumpTimestamp: Boolean = true) {
        val finalNote = if (bumpTimestamp) {
            val now = Instant.now()
            val timeFormatted = LocalDateTime.ofInstant(now, ZoneId.systemDefault()).format(TIME_FMT)
            note.copy(
                updatedAt = now.toString(),
                timeFormatted = timeFormatted,
                dateCategory = "Hoje"
            )
        } else {
            note
        }
        noteDao.upsert(finalNote.toEntity())
    }

    suspend fun softDeleteNote(id: String) {
        val existing = noteDao.getAllOnce().firstOrNull { it.id == id } ?: return
        if (existing.deletedAt == null) {
            noteDao.upsert(existing.copy(deletedAt = Instant.now().toString()))
        }
    }

    suspend fun softDeleteNotes(ids: List<String>): Pair<Int, Int> {
        val unlocked = unlockedNoteIds.value
        val all = noteDao.getAllOnce()
        val now = Instant.now().toString()
        var deleted = 0
        var skippedLocked = 0
        val updates = mutableListOf<NoteEntity>()
        for (n in all) {
            if (n.id !in ids || n.deletedAt != null) continue
            if (n.isLocked && !unlocked.contains(n.id)) {
                skippedLocked++
            } else {
                deleted++
                updates.add(n.copy(deletedAt = now))
            }
        }
        if (updates.isNotEmpty()) noteDao.insertAll(updates)
        return deleted to skippedLocked
    }

    suspend fun moveNotes(ids: List<String>, targetFolderId: String): Pair<Int, Int> {
        if (targetFolderId == "trash" || targetFolderId == "all") return 0 to 0
        val unlocked = unlockedNoteIds.value
        val all = noteDao.getAllOnce()
        var moved = 0
        var skippedLocked = 0
        val updates = mutableListOf<NoteEntity>()
        for (n in all) {
            if (n.id !in ids) continue
            if (n.isLocked && !unlocked.contains(n.id)) {
                skippedLocked++
            } else {
                moved++
                updates.add(n.copy(folderId = targetFolderId))
            }
        }
        if (updates.isNotEmpty()) noteDao.insertAll(updates)
        return moved to skippedLocked
    }

    suspend fun restoreNote(id: String) {
        val existing = noteDao.getAllOnce().firstOrNull { it.id == id } ?: return
        noteDao.upsert(existing.copy(deletedAt = null))
    }

    suspend fun purgeNote(id: String) {
        noteDao.deleteById(id)
        unlockedNoteIds.value = unlockedNoteIds.value - id
    }

    suspend fun purgeTrash() {
        noteDao.purgeAllTrashed()
    }

    suspend fun togglePin(id: String) {
        val existing = noteDao.getAllOnce().firstOrNull { it.id == id } ?: return
        noteDao.upsert(existing.copy(isPinned = !existing.isPinned))
    }

    suspend fun setNoteLock(
        id: String,
        isLocked: Boolean,
        salt: String? = null,
        hash: String? = null,
        hint: String? = null
    ) {
        val existing = noteDao.getAllOnce().firstOrNull { it.id == id } ?: return
        noteDao.upsert(
            existing.copy(
                isLocked = isLocked,
                lockSalt = if (isLocked) salt else null,
                lockHash = if (isLocked) hash else null,
                passwordHint = if (isLocked) hint else null
            )
        )
        unlockedNoteIds.value = if (isLocked) {
            unlockedNoteIds.value - id
        } else {
            unlockedNoteIds.value - id
        }
    }

    fun unlockNoteTemp(id: String) {
        unlockedNoteIds.value = unlockedNoteIds.value + id
    }

    fun lockAllNotes() {
        unlockedNoteIds.value = emptySet()
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        prefs.saveUserProfile(profile)
    }

    suspend fun setNotesGalleryView(enabled: Boolean) {
        prefs.setNotesGalleryView(enabled)
    }

    suspend fun setDarkMode(enabled: Boolean) {
        prefs.setDarkMode(enabled)
    }

    suspend fun importBackup(
        inFolders: List<Folder>,
        inNotes: List<Note>,
        inProfile: UserProfile?
    ): Triple<Int, Int, Int> {
        val curFolders = folderDao.getAllOnce()
        val curNotes = noteDao.getAllOnce()
        val folderIds = curFolders.map { it.id }.toMutableSet()
        val noteIds = curNotes.map { it.id }.toMutableSet()
        var skipped = 0
        var nextSort = (curFolders.maxOfOrNull { it.sortOrder } ?: 1) + 1

        val freshFolders = mutableListOf<FolderEntity>()
        for (f in inFolders) {
            if (folderIds.contains(f.id)) {
                skipped++
            } else {
                folderIds.add(f.id)
                freshFolders.add(f.toEntity(nextSort++))
            }
        }

        val freshNotes = mutableListOf<NoteEntity>()
        for (n in inNotes) {
            if (noteIds.contains(n.id)) {
                skipped++
            } else {
                noteIds.add(n.id)
                val targetOk = n.folderId != "all" && n.folderId != "trash" && folderIds.contains(n.folderId)
                freshNotes.add(
                    n.copy(
                        folderId = if (targetOk) n.folderId else "notas",
                        deletedAt = null,
                        isUnlockedTemp = false
                    ).toEntity()
                )
            }
        }

        if (freshFolders.isNotEmpty()) folderDao.insertAll(freshFolders)
        if (freshNotes.isNotEmpty()) noteDao.insertAll(freshNotes)
        if (inProfile != null) prefs.saveUserProfile(inProfile)
        return Triple(freshFolders.size, freshNotes.size, skipped)
    }

    private fun FolderEntity.toDomain(): Folder = Folder(
        id = id,
        name = name,
        icon = icon,
        isSmart = isSmart,
        isSystemRoot = isSystemRoot
    )

    private fun Folder.toEntity(sortOrder: Int): FolderEntity = FolderEntity(
        id = id,
        name = name,
        icon = icon,
        isSmart = isSmart,
        isSystemRoot = isSystemRoot,
        sortOrder = sortOrder
    )

    private fun NoteEntity.toDomain(isUnlockedTemp: Boolean): Note {
        val checklistType = object : TypeToken<List<ChecklistItem>>() {}.type
        val spansType = object : TypeToken<List<BodySpan>>() {}.type
        val tablesType = object : TypeToken<List<TableData>>() {}.type
        val parsedTables: List<TableData>? = tableJson?.trim()?.let { raw ->
            runCatching {
                if (raw.startsWith("[")) {
                    gson.fromJson<List<TableData>>(raw, tablesType)?.takeIf { it.isNotEmpty() }
                } else {
                    gson.fromJson(raw, TableData::class.java)?.let { listOf(it) }
                }
            }.getOrNull()
        }
        return Note(
            id = id,
            folderId = folderId,
            title = title,
            body = body,
            updatedAt = updatedAt,
            timeFormatted = timeFormatted,
            dateCategory = dateCategory,
            isPinned = isPinned,
            isLocked = isLocked,
            isUnlockedTemp = isUnlockedTemp,
            lockSalt = lockSalt,
            lockHash = lockHash,
            passwordHint = passwordHint,
            checklist = checklistJson?.let { runCatching { gson.fromJson<List<ChecklistItem>>(it, checklistType) }.getOrNull() },
            table = parsedTables?.firstOrNull(),
            subtitle = subtitle,
            hasScan = hasScan,
            scanDataUrl = scanDataUrl,
            drawingDataUrl = drawingDataUrl,
            deletedAt = deletedAt,
            format = formatJson?.let { runCatching { gson.fromJson(it, NoteFormat::class.java) }.getOrNull() },
            bodySpans = bodySpansJson?.let { runCatching { gson.fromJson<List<BodySpan>>(it, spansType) }.getOrNull() },
            pageBackground = pageBackground,
            pageColor = pageColor,
            tables = parsedTables
        )
    }

    private fun Note.toEntity(): NoteEntity {
        val allTables = resolvedTables()
        val serializedTables = when {
            allTables.isEmpty() -> null
            allTables.size == 1 -> gson.toJson(allTables.first())
            else -> gson.toJson(allTables)
        }
        return NoteEntity(
            id = id,
            folderId = folderId,
            title = title,
            body = body,
            updatedAt = updatedAt,
            timeFormatted = timeFormatted,
            dateCategory = dateCategory,
            isPinned = isPinned,
            isLocked = isLocked,
            lockSalt = lockSalt,
            lockHash = lockHash,
            passwordHint = passwordHint,
            checklistJson = checklist?.takeIf { it.isNotEmpty() }?.let { gson.toJson(it) },
            tableJson = serializedTables,
            subtitle = subtitle,
            hasScan = hasScan,
            scanDataUrl = scanDataUrl,
            drawingDataUrl = drawingDataUrl,
            deletedAt = deletedAt,
            formatJson = format?.let { gson.toJson(it) },
            bodySpansJson = bodySpans?.takeIf { it.isNotEmpty() }?.let { gson.toJson(it) },
            pageBackground = pageBackground,
            pageColor = pageColor
        )
    }
}
