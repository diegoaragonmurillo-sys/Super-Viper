package com.diego.superviper.data.tools

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Escritor binario 100 % compatible con el estándar ID3v2.3 para archivos MP3.
 * Garantiza que la portada JPEG (`APIC` Front Cover), título (`TIT2`), artista (`TPE1`),
 * álbum (`TALB`) y letra (`USLT`) sean leídos por todos los reproductores de Android
 * (Samsung Music, Xiaomi Music, Musicolet, Poweramp, VLC, MediaStore), incluso si FFmpeg
 * falla o no tiene codificador de imagen.
 */
object Id3v23TagWriter {

    /**
     * Escribe una cabecera ID3v2.3 limpia al inicio de [outputMp3] preservando los frames
     * de audio MPEG originales de [inputMp3] (reemplaza cualquier cabecera ID3v2 previa).
     */
    fun writeTags(
        inputMp3: File,
        outputMp3: File,
        title: String,
        artist: String?,
        album: String?,
        coverJpegBytes: ByteArray?,
        lyrics: String?
    ): Boolean {
        if (!inputMp3.exists() || inputMp3.length() == 0L) return false

        val frames = ByteArrayOutputStream()
        if (title.isNotBlank()) {
            frames.write(buildTextFrame("TIT2", title.trim()))
        }
        if (!artist.isNullOrBlank()) {
            frames.write(buildTextFrame("TPE1", artist.trim()))
        }
        val effectiveAlbum = album?.takeIf { it.isNotBlank() } ?: artist?.takeIf { it.isNotBlank() } ?: "Super_Viper"
        frames.write(buildTextFrame("TALB", effectiveAlbum.trim()))

        if (coverJpegBytes != null && coverJpegBytes.size >= 4) {
            frames.write(buildApicFrame(coverJpegBytes))
        }
        if (!lyrics.isNullOrBlank()) {
            frames.write(buildUsltFrame(lyrics.trim().take(12_000)))
        }

        val frameBytes = frames.toByteArray()
        if (frameBytes.isEmpty()) return false

        // Construir cabecera ID3v2.3 de 10 bytes: "ID3" + version 3.0 + flags 0 + synchsafe size
        val header = ByteArray(10)
        header[0] = 'I'.code.toByte()
        header[1] = 'D'.code.toByte()
        header[2] = '3'.code.toByte()
        header[3] = 3 // ID3v2.3
        header[4] = 0
        header[5] = 0
        writeSynchsafeInt(header, 6, frameBytes.size)

        val audioStartOffset = detectExistingId3v2Size(inputMp3)

        outputMp3.outputStream().buffered().use { out ->
            out.write(header)
            out.write(frameBytes)
            inputMp3.inputStream().buffered().use { input ->
                if (audioStartOffset > 0L) {
                    var skipped = 0L
                    while (skipped < audioStartOffset) {
                        val s = input.skip(audioStartOffset - skipped)
                        if (s <= 0L) break
                        skipped += s
                    }
                }
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                }
            }
        }
        return outputMp3.exists() && outputMp3.length() > header.size + frameBytes.size
    }

    /**
     * Calcula el tamaño total (incluyendo cabecera de 10 bytes) de una etiqueta ID3v2 existente,
     * o 0 si el archivo comienza directamente con audio MPEG.
     */
    fun detectExistingId3v2Size(file: File): Long {
        if (file.length() < 10L) return 0L
        val head = ByteArray(10)
        file.inputStream().use { input ->
            if (input.read(head) != 10) return 0L
        }
        if (head[0] != 'I'.code.toByte() ||
            head[1] != 'D'.code.toByte() ||
            head[2] != '3'.code.toByte()
        ) {
            return 0L
        }
        val tagSize = ((head[6].toInt() and 0x7F) shl 21) or
            ((head[7].toInt() and 0x7F) shl 14) or
            ((head[8].toInt() and 0x7F) shl 7) or
            (head[9].toInt() and 0x7F)
        val hasFooter = (head[5].toInt() and 0x10) != 0
        return 10L + tagSize.toLong() + if (hasFooter) 10L else 0L
    }

    private fun buildTextFrame(frameId: String, text: String): ByteArray {
        val utf16Bytes = text.toByteArray(StandardCharsets.UTF_16) // Incluye BOM FF FE / FE FF
        val payload = ByteArrayOutputStream(1 + utf16Bytes.size)
        payload.write(0x01) // Encoding UTF-16 con BOM (estándar ID3v2.3 para soporte de acentos/emojis)
        payload.write(utf16Bytes)
        return wrapFrame(frameId, payload.toByteArray())
    }

    private fun buildApicFrame(jpegBytes: ByteArray): ByteArray {
        val mimeBytes = "image/jpeg".toByteArray(StandardCharsets.ISO_8859_1)
        val payload = ByteArrayOutputStream(1 + mimeBytes.size + 1 + 1 + 1 + jpegBytes.size)
        payload.write(0x00) // Text encoding: ISO-8859-1
        payload.write(mimeBytes)
        payload.write(0x00) // Null terminator de MIME
        payload.write(0x03) // Picture type: 0x03 = Cover (front)
        payload.write(0x00) // Descripción vacía terminada en null
        payload.write(jpegBytes)
        return wrapFrame("APIC", payload.toByteArray())
    }

    private fun buildUsltFrame(lyrics: String): ByteArray {
        val utf16Lyrics = lyrics.toByteArray(StandardCharsets.UTF_16)
        val payload = ByteArrayOutputStream(1 + 3 + 2 + utf16Lyrics.size)
        payload.write(0x01) // UTF-16 con BOM
        payload.write("und".toByteArray(StandardCharsets.ISO_8859_1)) // Idioma (3 bytes)
        payload.write(0x00) // Descriptor de contenido vacío (UTF-16 null terminator: 2 bytes)
        payload.write(0x00)
        payload.write(utf16Lyrics)
        return wrapFrame("USLT", payload.toByteArray())
    }

    private fun wrapFrame(frameId: String, payload: ByteArray): ByteArray {
        val out = ByteArray(10 + payload.size)
        val idBytes = frameId.toByteArray(StandardCharsets.ISO_8859_1)
        System.arraycopy(idBytes, 0, out, 0, 4)
        // ID3v2.3 usa tamaño entero big-endian de 32 bits (no synchsafe) para frames
        val size = payload.size
        out[4] = ((size ushr 24) and 0xFF).toByte()
        out[5] = ((size ushr 16) and 0xFF).toByte()
        out[6] = ((size ushr 8) and 0xFF).toByte()
        out[7] = (size and 0xFF).toByte()
        out[8] = 0 // Flags
        out[9] = 0
        System.arraycopy(payload, 0, out, 10, payload.size)
        return out
    }

    private fun writeSynchsafeInt(dest: ByteArray, offset: Int, value: Int) {
        dest[offset] = ((value ushr 21) and 0x7F).toByte()
        dest[offset + 1] = ((value ushr 14) and 0x7F).toByte()
        dest[offset + 2] = ((value ushr 7) and 0x7F).toByte()
        dest[offset + 3] = (value and 0x7F).toByte()
    }
}
