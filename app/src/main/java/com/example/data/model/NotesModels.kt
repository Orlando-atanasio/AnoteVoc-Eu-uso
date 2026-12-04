package com.example.data.model

data class ChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean
)

data class TableData(
    val headers: List<String>,
    val rows: List<List<String>>
)

enum class TextHierarchy(val key: String, val label: String) {
    TITLE("title", "Título"),
    HEADING("heading", "Cabeçalho"),
    SUBHEADING("subheading", "Subtítulo"),
    BODY("body", "Corpo");

    companion object {
        fun fromKey(key: String?): TextHierarchy =
            entries.firstOrNull { it.key == key } ?: TITLE
    }
}

data class NoteFormat(
    val hierarchy: String = "title",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false
)

data class BodySpan(
    val text: String,
    val color: String? = null,
    val bg: String? = null
)

data class Note(
    val id: String,
    val folderId: String,
    val title: String,
    val body: String,
    val updatedAt: String,
    val timeFormatted: String,
    val dateCategory: String = "Hoje",
    val isPinned: Boolean = false,
    val isLocked: Boolean = false,
    val isUnlockedTemp: Boolean = false,
    val lockSalt: String? = null,
    val lockHash: String? = null,
    val passwordHint: String? = null,
    val checklist: List<ChecklistItem>? = null,
    val table: TableData? = null,
    val subtitle: String? = null,
    val hasScan: Boolean = false,
    val scanDataUrl: String? = null,
    val drawingDataUrl: String? = null,
    val deletedAt: String? = null,
    val format: NoteFormat? = null,
    val bodySpans: List<BodySpan>? = null,
    val pageBackground: String? = null,
    val pageColor: String? = null
) {
    val isLockedClosed: Boolean
        get() = isLocked && !isUnlockedTemp

    fun isEmpty(): Boolean {
        val hasText = title.trim().isNotEmpty() || body.trim().isNotEmpty()
        val hasChecklist = checklist?.any { it.text.trim().isNotEmpty() } == true
        val hasTable = table != null && (table.headers.any { it.trim().isNotEmpty() } ||
            table.rows.flatten().any { it.trim().isNotEmpty() })
        return !hasText && !hasChecklist && !hasTable &&
            scanDataUrl.isNullOrBlank() && drawingDataUrl.isNullOrBlank()
    }
}

data class Folder(
    val id: String,
    val name: String,
    val icon: String? = null,
    val isSmart: Boolean = false,
    val isSystemRoot: Boolean = false
)

data class PhotoTransform(
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotate: Float = 0f
)

data class UserProfile(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val photo: String? = null,
    val photoTransform: PhotoTransform? = null
)

data class ShareDraft(
    val title: String,
    val body: String
)
