package com.palavraviva.app.data.study

/** Destino de uma referência cruzada. */
data class CrossRefTarget(
    val bookId: String,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,
) {
    companion object {
        /** Lê o formato compacto "jr:51:15;pv:8:22-30"; itens inválidos são ignorados. */
        fun parse(packed: String): List<CrossRefTarget> = packed.split(';').mapNotNull { item ->
            val parts = item.trim().split(':')
            if (parts.size != 3 || parts[0].isBlank()) return@mapNotNull null
            val chapter = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val range = parts[2].split('-').map { it.toIntOrNull() ?: return@mapNotNull null }
            val start = range.first()
            val end = range.last()
            if (range.size > 2 || start < 1 || end < start) return@mapNotNull null
            CrossRefTarget(parts[0], chapter, start, end)
        }
    }
}
