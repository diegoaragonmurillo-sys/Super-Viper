package com.diego.superviper.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode

/**
 * Resuelve el MIME real del archivo considerando extensiones de imagen.
 */
fun resolveItemMimeType(item: DownloadItem): String {
    if (item.mode != DownloadMode.IMAGE) return item.mode.mimeType
    val lower = item.fileName.lowercase()
    return when {
        lower.endsWith(".png") -> "image/png"
        lower.endsWith(".webp") -> "image/webp"
        lower.endsWith(".gif") -> "image/gif"
        else -> "image/jpeg"
    }
}

/**
 * Abre un archivo descargado usando la aplicación predeterminada del sistema.
 */
fun openDownloadedFile(context: Context, item: DownloadItem): Boolean {
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.fileUri), resolveItemMimeType(item))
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

/**
 * Comparte un archivo descargado directamente con WhatsApp, Telegram u otras apps.
 */
fun shareDownloadedFile(context: Context, item: DownloadItem): Boolean {
    return runCatching {
        val uri = Uri.parse(item.fileUri)
        val mimeType = resolveItemMimeType(item)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Compartir archivo").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrElse {
        Toast.makeText(
            context,
            "No se pudo compartir el archivo o ya fue eliminado.",
            Toast.LENGTH_SHORT
        ).show()
        false
    }
}

/**
 * Verifica de forma segura si el archivo referenciado por fileUri sigue existiendo en el dispositivo.
 */
fun downloadedFileExists(context: Context, fileUri: String): Boolean {
    return runCatching {
        val uri = Uri.parse(fileUri)
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)
}
