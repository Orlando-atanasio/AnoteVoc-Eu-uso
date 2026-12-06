package com.example.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.BodySpan
import com.example.data.model.ChecklistItem
import com.example.data.model.Folder
import com.example.data.model.Note
import com.example.data.model.NoteFormat
import com.example.data.model.PhotoTransform
import com.example.data.model.TableData
import com.example.data.model.UserProfile
import com.example.ui.components.NotePaperCatalog
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class ParsedBackup(
    val folders: List<Folder>,
    val notes: List<Note>,
    val profile: UserProfile?
)

sealed class BackupParseResult {
    data class Success(val data: ParsedBackup) : BackupParseResult()
    data class Error(val message: String) : BackupParseResult()
}

data class BackupActionResult(val ok: Boolean, val message: String)

sealed class BackupBuildResult {
    data class Success(val json: String) : BackupBuildResult()
    data class Blocked(val message: String) : BackupBuildResult()
}

sealed class BackupShareResult {
    data class Ready(val intent: Intent) : BackupShareResult()
    data class Blocked(val message: String) : BackupShareResult()
    data class Error(val message: String) : BackupShareResult()
}

class LockedNotesBackupBlockedException(
    message: String = BackupManager.LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE
) : IllegalStateException(message)

object BackupManager {
    const val DEFAULT_BACKUP_FOLDER = "AnoteVocê"
    const val LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE =
        "Não foi possível criar o backup porque existem notas protegidas. A exportação segura dessas notas estará disponível em uma atualização futura."
    private val gson = GsonBuilder().create()

    fun hasLockedNotes(notes: List<Note>): Boolean = notes.any { it.isLocked }

    fun suggestBackupName(): String {
        val now = LocalDateTime.now()
        return "backup-${now.format(DateTimeFormatter.ofPattern("dd-MM-yy-HH'h'mm"))}"
    }

    fun sanitizeBackupName(raw: String): String {
        val fallback = "anotevoce-backup-${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy-HH'h'mm"))}"
        val cleaned = raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "-")
            .replace(Regex("\\s+"), " ")
            .take(80)
            .ifBlank { fallback }
        return if (cleaned.lowercase().endsWith(".json")) cleaned else "$cleaned.json"
    }

    fun sanitizeBackupFolder(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|.]"), "-")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("-+"), "-")
            .take(40)
            .trim()
        return cleaned.ifBlank { DEFAULT_BACKUP_FOLDER }
    }

    fun tryBuildBackupJson(
        context: Context,
        folders: List<Folder>,
        notes: List<Note>,
        profile: UserProfile
    ): BackupBuildResult {
        if (hasLockedNotes(notes)) {
            return BackupBuildResult.Blocked(LOCKED_NOTES_BACKUP_BLOCKED_MESSAGE)
        }
        val exportNotes = notes.map { n ->
            n.copy(
                isUnlockedTemp = false,
                scanDataUrl = ImageUtils.pathOrDataUrlToDataUrl(n.scanDataUrl)
            )
        }
        val exportProfile = profile.copy(
            photo = ImageUtils.pathOrDataUrlToDataUrl(profile.photo)
        )
        val payload = linkedMapOf(
            "app" to "AnoteVocê",
            "version" to 1,
            "exportedAt" to Instant.now().toString(),
            "folders" to folders,
            "notes" to exportNotes,
            "profile" to exportProfile
        )
        return BackupBuildResult.Success(gson.toJson(payload))
    }

    fun buildBackupJson(
        context: Context,
        folders: List<Folder>,
        notes: List<Note>,
        profile: UserProfile
    ): String {
        return when (val result = tryBuildBackupJson(context, folders, notes, profile)) {
            is BackupBuildResult.Success -> result.json
            is BackupBuildResult.Blocked -> throw LockedNotesBackupBlockedException(result.message)
        }
    }

    fun saveBackupToDevice(
        context: Context,
        folders: List<Folder>,
        notes: List<Note>,
        profile: UserProfile,
        name: String?,
        folderName: String?
    ): BackupActionResult {
        val data = when (val built = tryBuildBackupJson(context, folders, notes, profile)) {
            is BackupBuildResult.Success -> built.json
            is BackupBuildResult.Blocked -> return BackupActionResult(false, built.message)
        }
        val fileName = sanitizeBackupName(name ?: "")
        val folder = sanitizeBackupFolder(folderName ?: DEFAULT_BACKUP_FOLDER)

        // Android 10+ (Scoped Storage via MediaStore.Files in Documents/<folder>/)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOCUMENTS}/$folder"
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = resolver.insert(collection, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(data.toByteArray(Charsets.UTF_8))
                    }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return BackupActionResult(true, "Backup salvo em Documentos/$folder.")
                }
            } catch (_: Exception) {
                // Fall through to app storage
            }
        } else {
            try {
                @Suppress("DEPRECATION")
                val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                val targetDir = File(docsDir, folder).apply { mkdirs() }
                val outFile = File(targetDir, fileName)
                outFile.writeText(data, Charsets.UTF_8)
                if (outFile.exists()) {
                    return BackupActionResult(true, "Backup salvo em Documentos/$folder.")
                }
            } catch (_: Exception) {
                // Fall through to app storage
            }
        }

        // Fallback to internal app files dir
        return try {
            val fallbackDir = File(context.filesDir, "backups").apply { mkdirs() }
            File(fallbackDir, fileName).writeText(data, Charsets.UTF_8)
            BackupActionResult(true, "Backup salvo no armazenamento do app.")
        } catch (_: Exception) {
            BackupActionResult(false, "Não foi possível salvar o backup.")
        }
    }

    fun prepareShareBackup(
        context: Context,
        folders: List<Folder>,
        notes: List<Note>,
        profile: UserProfile,
        name: String?
    ): BackupShareResult {
        val data = when (val built = tryBuildBackupJson(context, folders, notes, profile)) {
            is BackupBuildResult.Success -> built.json
            is BackupBuildResult.Blocked -> return BackupShareResult.Blocked(built.message)
        }
        return try {
            val fileName = sanitizeBackupName(name ?: "")
            val dir = File(context.cacheDir, "shared_files").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(data, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "Backup AnoteVocê")
                putExtra(Intent.EXTRA_TEXT, "Backup das minhas notas (AnoteVocê)")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            BackupShareResult.Ready(Intent.createChooser(sendIntent, "Enviar backup para…"))
        } catch (_: Exception) {
            BackupShareResult.Error("Não foi possível compartilhar o backup.")
        }
    }

    fun prepareShareBackupIntent(
        context: Context,
        folders: List<Folder>,
        notes: List<Note>,
        profile: UserProfile,
        name: String?
    ): Intent? {
        return when (val result = prepareShareBackup(context, folders, notes, profile, name)) {
            is BackupShareResult.Ready -> result.intent
            is BackupShareResult.Blocked, is BackupShareResult.Error -> null
        }
    }

    fun parseBackupFromUri(context: Context, uri: Uri): BackupParseResult {
        return try {
            val text = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: return BackupParseResult.Error("Não foi possível ler o arquivo.")

            val rootEl = JsonParser.parseString(text)
            if (!rootEl.isJsonObject) {
                return BackupParseResult.Error("Arquivo inválido: formato desconhecido.")
            }
            val obj = rootEl.asJsonObject
            val rawFolders = obj.get("folders")
            val rawNotes = obj.get("notes")
            if (rawFolders == null || !rawFolders.isJsonArray || rawNotes == null || !rawNotes.isJsonArray) {
                return BackupParseResult.Error("Arquivo inválido: não é um backup AnoteVocê.")
            }

            val folders = parseFoldersArray(rawFolders.asJsonArray)
            val notes = parseNotesArray(context, rawNotes.asJsonArray)
            if (folders.isEmpty() && notes.isEmpty()) {
                return BackupParseResult.Error("Backup vazio ou ilegível.")
            }

            val profileObj = obj.get("profile")?.takeIf { it.isJsonObject }?.asJsonObject
            val profile = profileObj?.let { parseProfile(context, it) }

            BackupParseResult.Success(ParsedBackup(folders, notes, profile))
        } catch (_: Exception) {
            BackupParseResult.Error("Não foi possível ler o arquivo.")
        }
    }

    private fun parseFoldersArray(arr: JsonArray): List<Folder> {
        return arr.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val o = el.asJsonObject
            val id = o.optString("id") ?: return@mapNotNull null
            val name = o.optString("name") ?: return@mapNotNull null
            Folder(
                id = id,
                name = name,
                icon = o.optString("icon"),
                isSmart = o.optBoolean("isSmart", false),
                isSystemRoot = o.optBoolean("isSystemRoot", false)
            )
        }
    }

    private fun parseNotesArray(context: Context, arr: JsonArray): List<Note> {
        val hexRegex = Regex("^#[0-9a-fA-F]{6}$")
        return arr.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val o = el.asJsonObject
            val id = o.optString("id") ?: return@mapNotNull null
            val folderId = o.optString("folderId") ?: return@mapNotNull null

            val updatedAt = o.optString("updatedAt") ?: Instant.now().toString()
            val timeFormatted = o.optString("timeFormatted") ?: "00:00"
            val dateCategory = o.optString("dateCategory") ?: "Hoje"

            val checklist = o.get("checklist")?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { itemEl ->
                if (!itemEl.isJsonObject) return@mapNotNull null
                val io = itemEl.asJsonObject
                val cid = io.optString("id") ?: return@mapNotNull null
                ChecklistItem(
                    id = cid,
                    text = io.optString("text") ?: "",
                    checked = io.optBoolean("checked", false)
                )
            }

            val parsedTables = o.get("tables")?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { te ->
                if (!te.isJsonObject) return@mapNotNull null
                try {
                    gson.fromJson(te, TableData::class.java)
                } catch (_: Exception) {
                    null
                }
            }?.takeIf { it.isNotEmpty() }

            val singleTable = o.get("table")?.takeIf { it.isJsonObject }?.asJsonObject?.let { to ->
                try {
                    gson.fromJson(to, TableData::class.java)
                } catch (_: Exception) {
                    null
                }
            }
            val table = parsedTables?.firstOrNull() ?: singleTable

            val format = o.get("format")?.takeIf { it.isJsonObject }?.asJsonObject?.let { fo ->
                val h = fo.optString("hierarchy")
                val validHierarchy = if (h != null && h in listOf("title", "heading", "subheading", "body")) h else "body"
                val checklistPos = fo.optInt("checklistPosition")?.takeIf { it >= 0 }
                val tablePos = fo.optInt("tablePosition")?.takeIf { it >= 0 }
                val beforeChk = if (fo.has("tableBeforeChecklist") && !fo.get("tableBeforeChecklist").isJsonNull) {
                    fo.optBoolean("tableBeforeChecklist", false)
                } else null
                NoteFormat(
                    hierarchy = validHierarchy,
                    bold = fo.optBoolean("bold", false),
                    italic = fo.optBoolean("italic", false),
                    underline = fo.optBoolean("underline", false),
                    strikethrough = fo.optBoolean("strikethrough", false),
                    checklistPosition = checklistPos,
                    tablePosition = tablePos,
                    tableBeforeChecklist = beforeChk
                )
            }

            val bodySpans = o.get("bodySpans")?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { se ->
                if (!se.isJsonObject) return@mapNotNull null
                val so = se.asJsonObject
                val text = so.optString("text") ?: return@mapNotNull null
                if (text.isEmpty()) return@mapNotNull null
                val c = so.optString("color")?.takeIf { hexRegex.matches(it) }
                val b = so.optString("bg")?.takeIf { hexRegex.matches(it) }
                val bold = so.optBoolean("bold", false).takeIf { it }
                val italic = so.optBoolean("italic", false).takeIf { it }
                val underline = so.optBoolean("underline", false).takeIf { it }
                val strikethrough = so.optBoolean("strikethrough", false).takeIf { it }
                BodySpan(
                    text = text,
                    color = c,
                    bg = b,
                    bold = bold,
                    italic = italic,
                    underline = underline,
                    strikethrough = strikethrough
                )
            }?.takeIf { it.isNotEmpty() }

            val rawScan = o.optString("scanDataUrl")
            val storedScanPath = if (!rawScan.isNullOrBlank()) {
                ImageUtils.dataUrlToInternalFile(context, rawScan, "scan")
            } else null

            Note(
                id = id,
                folderId = folderId,
                title = o.optString("title") ?: "",
                body = o.optString("body") ?: "",
                updatedAt = updatedAt,
                timeFormatted = timeFormatted,
                dateCategory = dateCategory,
                isPinned = o.optBoolean("isPinned", false),
                isLocked = o.optBoolean("isLocked", false),
                isUnlockedTemp = false,
                lockSalt = o.optString("lockSalt"),
                lockHash = o.optString("lockHash"),
                passwordHint = o.optString("passwordHint"),
                checklist = checklist,
                table = table,
                subtitle = o.optString("subtitle"),
                hasScan = o.optBoolean("hasScan", false) && storedScanPath != null,
                scanDataUrl = storedScanPath,
                drawingDataUrl = o.optString("drawingDataUrl"),
                deletedAt = o.optString("deletedAt"),
                format = format,
                bodySpans = bodySpans,
                pageBackground = if (o.optString("pageBackground") == "lines") "lines" else null,
                pageColor = o.optString("pageColor")?.takeIf { NotePaperCatalog.isValidPageColor(it) },
                tables = parsedTables
            )
        }
    }

    private fun parseProfile(context: Context, o: JsonObject): UserProfile {
        val rawPhoto = o.optString("photo")
        val storedPhoto = if (!rawPhoto.isNullOrBlank()) {
            ImageUtils.dataUrlToInternalFile(context, rawPhoto, "profile")
        } else null
        val tObj = o.get("photoTransform")?.takeIf { it.isJsonObject }?.asJsonObject
        val transform = tObj?.let {
            PhotoTransform(
                x = it.optFloat("x", 0f),
                y = it.optFloat("y", 0f),
                scale = it.optFloat("scale", 1f).let { s -> if (s <= 0f) 1f else s },
                rotate = it.optFloat("rotate", 0f)
            )
        }
        return UserProfile(
            name = o.optString("name") ?: "",
            phone = o.optString("phone") ?: "",
            email = o.optString("email") ?: "",
            photo = storedPhoto,
            photoTransform = transform
        )
    }

    private fun JsonObject.optString(key: String): String? {
        val el = get(key) ?: return null
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isString) el.asString else null
    }

    private fun JsonObject.optBoolean(key: String, default: Boolean): Boolean {
        val el = get(key) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) el.asBoolean else default
    }

    private fun JsonObject.optFloat(key: String, default: Float): Float {
        val el = get(key) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asFloat else default
    }

    private fun JsonObject.optInt(key: String): Int? {
        val el = get(key) ?: return null
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asInt else null
    }
}
