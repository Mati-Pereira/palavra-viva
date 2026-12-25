package com.palavraviva.app.ui.common

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import java.io.File

/** Limite do texto da biblioteca (o Room não lê linhas acima de 2 MB). */
const val MAX_TEXT_CHARS = 200_000

private const val MAX_INLINE_CHARS = 20_000
private const val FILE_MARK = "\u0000arquivo"

/**
 * Guarda o rascunho no estado salvo do Android, que só comporta 1 MB no total:
 * textos longos vão para um arquivo local e o estado leva apenas a marca.
 */
fun draftSaver(context: Context): Saver<MutableState<String>, String> {
    val file = File(context.filesDir, "rascunho.txt")
    return Saver(
        save = { state ->
            val text = state.value
            if (text.length <= MAX_INLINE_CHARS) {
                text
            } else {
                runCatching { file.writeText(text); FILE_MARK }.getOrElse { text.take(MAX_INLINE_CHARS) }
            }
        },
        restore = { saved ->
            mutableStateOf(if (saved == FILE_MARK) runCatching { file.readText() }.getOrDefault("") else saved)
        },
    )
}
