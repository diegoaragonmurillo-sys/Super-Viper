package com.diego.superviper.data.settings

import android.content.Context
import android.webkit.CookieManager
import java.io.File

/**
 * Plataformas soportadas para iniciar sesión localmente mediante WebView y guardar cookies.
 */
enum class CookiePlatform(
    val label: String,
    val loginUrl: String,
    val domains: List<String>
) {
    INSTAGRAM(
        label = "Instagram",
        loginUrl = "https://www.instagram.com/accounts/login/?next=%2F",
        domains = listOf(".instagram.com")
    ),
    YOUTUBE(
        label = "YouTube",
        loginUrl = "https://m.youtube.com/signin",
        domains = listOf(".youtube.com", ".google.com")
    ),
    FACEBOOK(
        label = "Facebook",
        loginUrl = "https://m.facebook.com/login.php",
        domains = listOf(".facebook.com", ".m.facebook.com")
    ),
    TIKTOK(
        label = "TikTok",
        loginUrl = "https://www.tiktok.com/login/phone-or-email/email",
        domains = listOf(".tiktok.com")
    ),
    X(
        label = "X / Twitter",
        loginUrl = "https://x.com/i/flow/login",
        domains = listOf(".x.com", ".twitter.com")
    );

    companion object {
        /**
         * Detecta a qué plataforma de cookies pertenece un enlace dado.
         */
        fun fromUrl(url: String): CookiePlatform? {
            val host = runCatching { java.net.URI(url.trim()).host?.lowercase().orEmpty() }
                .getOrDefault("")
            fun matches(domain: String): Boolean = host == domain || host.endsWith(".$domain")
            return when {
                matches("instagram.com") || matches("instagr.am") -> INSTAGRAM
                matches("youtube.com") || matches("youtu.be") -> YOUTUBE
                matches("facebook.com") || matches("fb.watch") || matches("fb.com") -> FACEBOOK
                matches("tiktok.com") -> TIKTOK
                matches("x.com") || matches("twitter.com") || matches("t.co") -> X
                else -> null
            }
        }
    }
}

/**
 * Administra el archivo local Netscape cookies.txt utilizado por yt-dlp sin salir del dispositivo.
 */
object CookieManagerHelper {

    private const val COOKIES_FILENAME = "cookies.txt"
    private const val NETSCAPE_HEADER = "# Netscape HTTP Cookie File"
    private const val EXPIRY_SECONDS = "2147483647"

    fun getCookiesFile(context: Context): File? {
        val file = File(context.filesDir, COOKIES_FILENAME)
        if (!file.exists() || file.length() == 0L) return null
        val hasCookieLines = runCatching {
            file.useLines { lines ->
                lines.any { line ->
                    line.isNotBlank() && !line.startsWith("#") && line.contains('\t')
                }
            }
        }.getOrDefault(false)
        return if (hasCookieLines) file else null
    }

    fun getSavedPlatforms(context: Context): Set<CookiePlatform> {
        val file = getCookiesFile(context) ?: return emptySet()
        val content = runCatching { file.readText() }.getOrDefault("")
        if (content.isBlank()) return emptySet()

        return CookiePlatform.entries.filter { platform ->
            platform.domains.any { domain ->
                content.contains("$domain\t", ignoreCase = true)
            }
        }.toSet()
    }

    /**
     * Extrae las cookies del WebView para una plataforma y las fusiona en cookies.txt.
     */
    fun saveCookiesForPlatform(context: Context, platform: CookiePlatform): Boolean {
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()

        val newLines = mutableListOf<String>()
        val seenKeys = mutableSetOf<String>()

        platform.domains.forEach { domain ->
            val probeUrls = listOf(
                "https://www.${domain.trimStart('.')}/",
                "https://${domain.trimStart('.')}/",
                platform.loginUrl
            )
            probeUrls.forEach { probeUrl ->
                val rawCookie = cookieManager.getCookie(probeUrl).orEmpty()
                if (rawCookie.isNotBlank()) {
                    rawCookie.split(";").forEach { pair ->
                        val eqIdx = pair.indexOf('=')
                        if (eqIdx > 0) {
                            val name = pair.substring(0, eqIdx).trim()
                            val value = pair.substring(eqIdx + 1).trim()
                            if (name.isNotBlank() && value.isNotBlank()) {
                                val uniqueKey = "$domain|$name"
                                if (seenKeys.add(uniqueKey)) {
                                    newLines.add(
                                        "$domain\tTRUE\t/\tTRUE\t$EXPIRY_SECONDS\t$name\t$value"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (newLines.isEmpty()) return false

        val cookiesFile = File(context.filesDir, COOKIES_FILENAME)
        val existingOtherLines = if (cookiesFile.exists()) {
            cookiesFile.readLines().filter { line ->
                line.isNotBlank() &&
                    !line.startsWith("#") &&
                    platform.domains.none { domain ->
                        line.startsWith("$domain\t", ignoreCase = true)
                    }
            }
        } else {
            emptyList()
        }

        val merged = buildString {
            appendLine(NETSCAPE_HEADER)
            existingOtherLines.forEach { appendLine(it) }
            newLines.forEach { appendLine(it) }
        }
        cookiesFile.writeText(merged)
        return true
    }

    /**
     * Elimina todas las sesiones locales guardadas y limpia las cookies del WebView.
     */
    fun clearAllCookies(context: Context) {
        File(context.filesDir, COOKIES_FILENAME).delete()
        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        }
    }
}
