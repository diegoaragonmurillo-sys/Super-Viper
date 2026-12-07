package com.diego.superviper.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/**
 * Comprueba si el usuario ya autorizó a Super_Viper a instalar aplicaciones (APKs).
 */
fun canInstallUnknownPackages(context: Context): Boolean {
    return runCatching {
        context.packageManager.canRequestPackageInstalls()
    }.getOrDefault(false)
}

/**
 * Abre la pantalla de ajustes de Android para permitir "Instalar aplicaciones desconocidas".
 */
fun openInstallPermissionSettings(context: Context) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(
            context,
            "Abre Ajustes > Aplicaciones > Super_Viper para permitir la instalación.",
            Toast.LENGTH_LONG
        ).show()
    }
}

/**
 * Lanza el instalador nativo de Android para instalar un APK descargado vía FileProvider.
 */
fun installApkFile(context: Context, apkFile: File): Boolean {
    if (!apkFile.exists()) {
        Toast.makeText(context, "El archivo APK ya no está disponible.", Toast.LENGTH_SHORT).show()
        return false
    }
    return runCatching {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrElse {
        Toast.makeText(
            context,
            "No se pudo abrir el instalador de paquetes.",
            Toast.LENGTH_SHORT
        ).show()
        false
    }
}

/**
 * Abre una URL externa (por ejemplo la página de Releases en GitHub) en el navegador.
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
