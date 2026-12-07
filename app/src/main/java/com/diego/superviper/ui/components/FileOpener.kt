package com.diego.superviper.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode

/**
 * Abre un archivo descargado usando la aplicación predeterminada del sistema.
 */
fun openDownloadedFile(context: Context, item: DownloadItem): Boolean {
    return runCatching {
        val resolvedMimeType = if (item.mode == DownloadMode.IMAGE) {
            val lower = item.fileName.lowercase()
            when {
                lower.endsWith(".png") -> "image/png"
                lower.endsWith(".webp") -> "image/webp"
                lower.endsWith(".gif") -> "image/gif"
                else -> "image/jpeg"
            }
        } else {
            item.mode.mimeType
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.fileUri), resolvedMimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrElse {
        Toast.makeText(
            context,
            "No se pudo abrir el archivo o ya fue movido/eliminado.",
            Toast.LENGTH_SHORT
        ).show()
        false
    }
}
