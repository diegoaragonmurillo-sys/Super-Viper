package com.diego.superviper.data.downloader

import com.diego.superviper.data.settings.CookiePlatform
import com.diego.superviper.domain.model.AudioBitrate
import com.diego.superviper.domain.model.DownloadMode
import com.diego.superviper.domain.model.MediaInfo
import com.diego.superviper.domain.model.VideoQuality
import com.diego.superviper.domain.model.YoutubeSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaHelpersTest {

    @Test
    fun `extractAllUrls extrae multiples enlaces unicos y limpia puntuacion final`() {
        val raw = """
            Mira estos videos:
            https://youtu.be/abc12345678,
            https://www.instagram.com/reel/XYZ987/
            https://youtu.be/abc12345678
            (https://vm.tiktok.com/ZM12345/).
        """.trimIndent()

        val urls = MediaDownloaderRepository.extractAllUrls(raw)

        assertEquals(
            listOf(
                "https://youtu.be/abc12345678",
                "https://www.instagram.com/reel/XYZ987/",
                "https://vm.tiktok.com/ZM12345/"
            ),
            urls
        )
    }

    @Test
    fun `extractAllUrls devuelve lista vacia cuando el texto es una busqueda`() {
        assertTrue(MediaDownloaderRepository.extractAllUrls("lofi hip hop beats 2026").isEmpty())
    }

    @Test
    fun `resolvePlatformFolder clasifica plataformas conocidas correctamente`() {
        assertEquals("YouTube", MediaDownloaderRepository.resolvePlatformFolder("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("Instagram", MediaDownloaderRepository.resolvePlatformFolder("https://www.instagram.com/reel/123"))
        assertEquals("TikTok", MediaDownloaderRepository.resolvePlatformFolder("https://vm.tiktok.com/ZM123"))
        assertEquals("X", MediaDownloaderRepository.resolvePlatformFolder("https://x.com/user/status/1"))
        assertEquals("Facebook", MediaDownloaderRepository.resolvePlatformFolder("https://fb.watch/abc"))
        assertEquals("Reddit", MediaDownloaderRepository.resolvePlatformFolder("https://www.reddit.com/r/kotlin/"))
        assertEquals("Otros", MediaDownloaderRepository.resolvePlatformFolder("https://vimeo.com/123456"))
    }

    @Test
    fun `DownloadMode isAudio cubre MP3 M4A FLAC y WAV`() {
        assertFalse(DownloadMode.VIDEO.isAudio)
        assertFalse(DownloadMode.IMAGE.isAudio)
        assertTrue(DownloadMode.AUDIO.isAudio)
        assertTrue(DownloadMode.AUDIO_M4A.isAudio)
        assertTrue(DownloadMode.AUDIO_FLAC.isAudio)
        assertTrue(DownloadMode.AUDIO_WAV.isAudio)
        assertEquals(5, DownloadMode.selectableMediaModes.size)
    }

    @Test
    fun `MediaInfo calcula pesos aproximados de video y audio`() {
        val info = MediaInfo(
            sourceUrl = "https://youtu.be/test",
            title = "Demo",
            thumbnailUrl = null,
            durationSeconds = 180,
            uploader = "Canal",
            siteName = "YouTube",
            estimatedSizesByQuality = mapOf(
                VideoQuality.P1080 to 45L * 1024L * 1024L,
                VideoQuality.P720 to 18L * 1024L * 1024L
            )
        )

        assertEquals("~45 MB", info.formattedEstimatedSize(VideoQuality.P1080))
        assertEquals("~18 MB", info.formattedEstimatedSize(VideoQuality.P720))
        assertNull(info.formattedEstimatedSize(VideoQuality.P480))

        // 180s * 320 kbps / 8 = 7.2 MB ≈ 6.9 MiB
        assertEquals("~6.9 MB", info.formattedEstimatedAudioSize(DownloadMode.AUDIO, AudioBitrate.KBPS_320))
        assertEquals("~2.7 MB", info.formattedEstimatedAudioSize(DownloadMode.AUDIO_M4A, AudioBitrate.KBPS_128))
        assertEquals("~18 MB", info.formattedEstimatedAudioSize(DownloadMode.AUDIO_FLAC, AudioBitrate.KBPS_320))
        assertEquals("~30 MB", info.formattedEstimatedAudioSize(DownloadMode.AUDIO_WAV, AudioBitrate.KBPS_320))
        assertNull(info.formattedEstimatedAudioSize(DownloadMode.VIDEO))
    }

    @Test
    fun `YoutubeSearchResult formatea duracion correctamente`() {
        val shortClip = YoutubeSearchResult("1", "Short", "https://youtu.be/1", "A", 95, null)
        val longMix = YoutubeSearchResult("2", "Mix", "https://youtu.be/2", "B", 3725, null)
        val live = YoutubeSearchResult("3", "Live", "https://youtu.be/3", "C", 0, null)

        assertEquals("01:35", shortClip.formattedDuration())
        assertEquals("1:02:05", longMix.formattedDuration())
        assertEquals("", live.formattedDuration())
    }

    @Test
    fun `CookiePlatform fromUrl detecta plataforma correctamente`() {
        assertEquals(CookiePlatform.INSTAGRAM, CookiePlatform.fromUrl("https://www.instagram.com/reel/DgcN8EYRgrq/"))
        assertEquals(CookiePlatform.YOUTUBE, CookiePlatform.fromUrl("https://youtu.be/abc123"))
        assertEquals(CookiePlatform.TIKTOK, CookiePlatform.fromUrl("https://vm.tiktok.com/ZM123/"))
        assertEquals(CookiePlatform.FACEBOOK, CookiePlatform.fromUrl("https://fb.watch/abc/"))
        assertEquals(CookiePlatform.X, CookiePlatform.fromUrl("https://x.com/user/status/123"))
        assertNull(CookiePlatform.fromUrl("https://www.reddit.com/r/kotlin/"))
    }

    @Test
    fun `convertSubtitleToLrcAndPlain convierte VTT a LRC sincronizado y texto limpio`() {
        val sampleVtt = """
            WEBVTT

            00:00:05.250 --> 00:00:08.500
            <c>I'm sorry mama</c>

            00:00:08.500 --> 00:00:11.000
            I never meant to hurt you

            00:00:11.000 --> 00:00:12.000
            I never meant to hurt you
        """.trimIndent()

        val result = MediaDownloaderRepository.convertSubtitleToLrcAndPlain(sampleVtt)
        assertEquals(
            "[00:05.25] I'm sorry mama\n[00:08.50] I never meant to hurt you",
            result?.first
        )
        assertEquals(
            "I'm sorry mama\nI never meant to hurt you",
            result?.second
        )
    }

    @Test
    fun `splitArtistAndTitle separa artista y cancion correctamente`() {
        val (artist, title) = AudioMetadataProcessor.splitArtistAndTitle("Eminem - Not Afraid")
        assertEquals("Eminem", artist)
        assertEquals("Not Afraid", title)

        val (noArtist, plainTitle) = AudioMetadataProcessor.splitArtistAndTitle("Podcast episodio 42")
        assertNull(noArtist)
        assertEquals("Podcast episodio 42", plainTitle)
    }
}
