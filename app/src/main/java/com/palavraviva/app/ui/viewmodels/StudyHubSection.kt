package com.palavraviva.app.ui.viewmodels

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Seções da central de estudo (aba Estudo). */
enum class StudyHubTab(val label: String) {
    SEARCH("Buscar"),
    DICTIONARY("Dicionário"),
    LIBRARY("Biblioteca"),
    NOTEBOOK("Caderno"),
}

/**
 * Canal leve para atalhos da tela inicial abrirem uma seção específica de
 * StudyHubScreen sem alterar as rotas do AppNav.
 */
object StudyHubSection {
    private val _pending = MutableStateFlow<StudyHubTab?>(null)
    val pending: StateFlow<StudyHubTab?> = _pending.asStateFlow()

    fun request(tab: StudyHubTab) {
        _pending.value = tab
    }

    fun consume() {
        _pending.value = null
    }
}
