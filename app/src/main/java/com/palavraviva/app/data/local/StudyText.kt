package com.palavraviva.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Tipos de texto que o usuário guarda na biblioteca pessoal. */
enum class StudyTextKind(val label: String) {
    COMMENTARY("Comentário"),
    QUOTE("Citação de autor"),
    TEXT("Texto importante");

    companion object {
        fun fromName(name: String?): StudyTextKind = entries.firstOrNull { it.name == name } ?: TEXT
    }
}

/**
 * Texto da biblioteca pessoal: comentário próprio, citação de outro autor ou
 * texto importante. Pode estar ligado a uma passagem ([bookId]/[chapter]/
 * [verseStart]..[verseEnd]), a um capítulo inteiro (versos nulos) ou a nada.
 */
@Entity(tableName = "StudyText", indices = [Index("bookId", "chapter")])
data class StudyText(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val title: String,
    val author: String?,
    val source: String?,
    val body: String,
    val bookId: String?,
    val chapter: Int?,
    val verseStart: Int?,
    val verseEnd: Int?,
    val createdAt: Long,
    val editedAt: Long,
) {
    val kindType: StudyTextKind get() = StudyTextKind.fromName(kind)

    /** true quando o texto cobre o versículo informado (capítulo inteiro também conta). */
    fun covers(verse: Int): Boolean {
        val start = verseStart ?: return true
        return verse in start..(verseEnd ?: start)
    }
}
