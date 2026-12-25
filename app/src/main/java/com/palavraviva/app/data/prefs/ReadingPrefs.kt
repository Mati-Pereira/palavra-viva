package com.palavraviva.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.readingStore by preferencesDataStore(name = "reading")

/** Último capítulo aberto no leitor. */
data class ReadingPosition(val bookId: String, val chapter: Int)

/** Preferências do leitor: tamanho da fonte e última posição de leitura. */
object ReadingPrefs {
    const val DEFAULT_FONT_SIZE = 17f
    val FONT_RANGE = 14f..26f

    private val KEY_FONT = floatPreferencesKey("font_size")
    private val KEY_BOOK = stringPreferencesKey("last_book")
    private val KEY_CHAPTER = intPreferencesKey("last_chapter")

    fun fontSize(context: Context): Flow<Float> = context.readingStore.data
        .map { (it[KEY_FONT] ?: DEFAULT_FONT_SIZE).coerceIn(FONT_RANGE) }
        .distinctUntilChanged()

    suspend fun setFontSize(context: Context, size: Float) {
        context.readingStore.edit { it[KEY_FONT] = size.coerceIn(FONT_RANGE) }
    }

    fun position(context: Context): Flow<ReadingPosition?> = context.readingStore.data
        .map { prefs -> prefs[KEY_BOOK]?.let { ReadingPosition(it, prefs[KEY_CHAPTER] ?: 1) } }
        .distinctUntilChanged()

    suspend fun setPosition(context: Context, position: ReadingPosition) {
        context.readingStore.edit {
            it[KEY_BOOK] = position.bookId
            it[KEY_CHAPTER] = position.chapter
        }
    }
}
