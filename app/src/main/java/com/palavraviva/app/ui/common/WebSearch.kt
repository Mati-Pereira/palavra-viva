package com.palavraviva.app.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Abre a pesquisa no navegador do aparelho. O app em si não tem permissão de
 * internet: só sai do modo offline quando o usuário toca no botão.
 */
fun searchOnWeb(context: Context, query: String) {
    val uri = Uri.parse("https://www.google.com/search").buildUpon()
        .appendQueryParameter("q", query)
        .build()
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Nenhum navegador encontrado", Toast.LENGTH_SHORT).show()
    }
}
