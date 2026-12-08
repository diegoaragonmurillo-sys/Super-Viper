package com.diego.superviper.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Abre una URL externa (por ejemplo el APK o página de Releases en GitHub) en el navegador.
 */
fun openExternalUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(
            context,
            "No hay navegador disponible para abrir el enlace.",
            Toast.LENGTH_SHORT
        ).show()
    }
}
