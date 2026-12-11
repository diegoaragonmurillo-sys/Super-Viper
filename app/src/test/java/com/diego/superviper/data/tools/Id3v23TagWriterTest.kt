package com.diego.superviper.data.tools

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.charset.StandardCharsets

class Id3v23TagWriterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `writeTags escribe cabecera ID3v2_3 con portada APIC JPEG, metadatos y letra preservando audio`() {
        val fakeAudioPayload = byteArrayOf(
            0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00,
            0x11, 0x22, 0x33, 0x44, 0x55, 0x66
        )
        // Archivo de entrada con una cabecera ID3v2.4 previa de 10 + 16 bytes
        val inputMp3 = tempFolder.newFile("input.mp3")
        val oldId3Header = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            4, 0, 0,
            0, 0, 0, 16 // synchsafe size = 16
        )
        inputMp3.writeBytes(oldId3Header + ByteArray(16) { 0x01 } + fakeAudioPayload)

        val fakeJpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            0x00, 0x10, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(),
            0xFF.toByte(), 0xD9.toByte()
        )
        val outputMp3 = tempFolder.newFile("output.mp3")

        val ok = Id3v23TagWriter.writeTags(
            inputMp3 = inputMp3,
            outputMp3 = outputMp3,
            title = "Not Afraid",
            artist = "Eminem",
            album = "Recovery",
            coverJpegBytes = fakeJpeg,
            lyrics = "I'm not afraid to take a stand"
        )

        assertTrue(ok)
        val outBytes = outputMp3.readBytes()

        // 1. Verificar cabecera ID3v2.3
        assertEquals('I'.code.toByte(), outBytes[0])
        assertEquals('D'.code.toByte(), outBytes[1])
        assertEquals('3'.code.toByte(), outBytes[2])
        assertEquals(3.toByte(), outBytes[3])
        assertEquals(0.toByte(), outBytes[4])

        // 2. Verificar que el tamaño reportado coincide con el inicio exacto del audio MPEG
        val detectedTagSize = Id3v23TagWriter.detectExistingId3v2Size(outputMp3).toInt()
        val trailingAudio = outBytes.copyOfRange(detectedTagSize, outBytes.size)
        assertArrayEquals(fakeAudioPayload, trailingAudio)

        // 3. Verificar presencia de frames TIT2, TPE1, TALB, APIC (image/jpeg + Front Cover 0x03) y USLT
        val tagAscii = String(outBytes, 0, detectedTagSize, StandardCharsets.ISO_8859_1)
        assertTrue(tagAscii.contains("TIT2"))
        assertTrue(tagAscii.contains("TPE1"))
        assertTrue(tagAscii.contains("TALB"))
        assertTrue(tagAscii.contains("APIC"))
        assertTrue(tagAscii.contains("image/jpeg\u0000\u0003\u0000"))
        assertTrue(tagAscii.contains("USLT"))

        // 4. Verificar que los bytes exactos del JPEG están dentro del tag
        val jpegIndex = indexOfBytes(outBytes, fakeJpeg)
        assertTrue("El JPEG de portada debe estar embebido dentro de ID3v2.3", jpegIndex in 10 until detectedTagSize)
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
