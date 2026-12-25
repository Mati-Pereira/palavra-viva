package com.palavraviva.app.data.study

import java.text.Normalizer
import java.util.Locale

/** Normalização usada nas buscas e no dicionário: sem acentos e em minúsculas. */
object TextNormalizer {
    private val marks = Regex("\\p{Mn}+")
    private val nonWord = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT).trim()

    fun tokens(value: String): List<String> = normalize(value).split(nonWord).filter { it.isNotEmpty() }

    /** Padrão LIKE com os curingas do usuário escapados (usar com ESCAPE '\'). */
    fun likePattern(query: String): String =
        "%" + normalize(query).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
}
