package com.diego.superviper.data.updater

import com.diego.superviper.domain.model.ReleaseApkAsset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateRepositoryTest {

    @Test
    fun `isNewerVersion compares semantic versions numerically`() {
        assertTrue(AppUpdateRepository.isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(AppUpdateRepository.isNewerVersion("v1.10.0", "1.2.0"))
        assertTrue(AppUpdateRepository.isNewerVersion("V2.0.0", "1.9.9"))
        assertTrue(AppUpdateRepository.isNewerVersion("1.1.0-beta.1", "1.0.9"))
        assertTrue(AppUpdateRepository.isNewerVersion("1.2.1", "1.2"))

        assertFalse(AppUpdateRepository.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(AppUpdateRepository.isNewerVersion("1.2.0", "1.2"))
        assertFalse(AppUpdateRepository.isNewerVersion("v1.0.0", "1.0"))
        assertFalse(AppUpdateRepository.isNewerVersion("1.0.9", "1.1.0"))
        assertFalse(AppUpdateRepository.isNewerVersion("invalid", "1.0.0"))
    }

    @Test
    fun `selectBestApkAsset prioritizes device ABI before universal`() {
        val arm64 = ReleaseApkAsset("SuperViper-v1.1.0-arm64-v8a.apk", "https://example.com/arm64", 73_000_000)
        val arm32 = ReleaseApkAsset("SuperViper-v1.1.0-armeabi-v7a.apk", "https://example.com/arm32", 67_000_000)
        val universal = ReleaseApkAsset("SuperViper-v1.1.0-universal.apk", "https://example.com/uni", 212_000_000)
        val shaFile = ReleaseApkAsset("checksums.txt", "https://example.com/sha", 128)

        val pickedArm64 = AppUpdateRepository.selectBestApkAsset(
            assets = listOf(shaFile, universal, arm32, arm64),
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a")
        )
        assertEquals(arm64 to "arm64-v8a", pickedArm64)

        val pickedUniversal = AppUpdateRepository.selectBestApkAsset(
            assets = listOf(universal, arm64),
            supportedAbis = listOf("riscv64")
        )
        assertEquals(universal to "universal", pickedUniversal)

        val pickedGeneric = AppUpdateRepository.selectBestApkAsset(
            assets = listOf(shaFile, ReleaseApkAsset("SuperViper.apk", "https://example.com/app", 90_000_000)),
            supportedAbis = listOf("arm64-v8a")
        )
        assertEquals("SuperViper.apk", pickedGeneric?.first?.name)
        assertNull(pickedGeneric?.second)

        assertNull(
            AppUpdateRepository.selectBestApkAsset(
                assets = listOf(shaFile),
                supportedAbis = listOf("arm64-v8a")
            )
        )
    }
}
