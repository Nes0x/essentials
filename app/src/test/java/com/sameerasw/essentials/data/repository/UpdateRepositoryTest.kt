package com.sameerasw.essentials.data.repository

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRepositoryTest {
    private fun fork(build: Int): Release {
        val tag = "fork-v22.1-build.$build"
        val apk = "https://github.com/Nes0x/essentials/releases/download/$tag/Essentials-22.1-build.$build.apk"
        return Gson().fromJson(
            """{"tag_name":"$tag","published_at":"2026-01-01T00:00:00Z","assets":[{"browser_download_url":"$apk"}]}""",
            Release::class.java,
        )
    }

    @Test
    fun onlyHigherNumberedForkBuildOffersDownload() {
        val releases = listOf(fork(10), fork(9))
        val next = requireNotNull(selectUpdates(releases, emptyList(), 9).fork)
        assertTrue(next.isUpdateAvailable)
        assertEquals("22.1-build.10", next.versionName)
        assertEquals(fork(10).assets?.first()?.url, next.downloadUrl)
        for (installed in listOf(0, 10, 11)) {
            assertFalse(requireNotNull(selectUpdates(releases, emptyList(), installed).fork).isUpdateAvailable)
        }
    }

    @Test
    fun upstreamIsInformationalEvenIfForkIsUnavailable() {
        val original = listOf(Release("v23.0", "2026-01-02T00:00:00Z"))
        val result = selectUpdates(emptyList(), original, 10)
        assertEquals("23.0", result.upstreamVersion)
        assertNull(result.fork)
        assertFalse(requireNotNull(selectUpdates(listOf(fork(10)), original, 10).fork).isUpdateAvailable)
    }

    @Test
    fun bothChannelsExcludeDraftsAndRespectPreReleasePreference() {
        val releases = listOf(fork(12).copy(draft = true), fork(11).copy(prerelease = true), fork(10))
        val original =
            listOf(
                Release("v23.0-beta.10", "2026-01-03T00:00:00Z", prerelease = true),
                Release("v23.0-beta.9", "2026-01-02T00:00:00Z", prerelease = true),
                Release("v22.1", "2026-01-01T00:00:00Z"),
            )
        val stable = selectUpdates(releases, original, 10)
        assertEquals("22.1", stable.upstreamVersion)
        assertFalse(requireNotNull(stable.fork).isUpdateAvailable)
        val beta = selectUpdates(releases, original, 10, includePreReleases = true)
        assertEquals("23.0-beta.10", beta.upstreamVersion)
        assertEquals("22.1-build.11", beta.fork?.versionName)
    }

    @Test
    fun missingMismatchedAndForeignAssetsCannotTriggerDownload() {
        val foreign = fork(12).assets?.first()?.url?.replace("Nes0x", "sameerasw")
        val invalid =
            listOf(
                fork(12).copy(tag = "v22.1"),
                fork(12).copy(assets = null),
                fork(12).copy(assets = fork(13).assets),
                fork(12).copy(assets = listOf(ReleaseAsset(foreign))),
            )
        assertNull(selectUpdates(invalid, emptyList(), 10).fork)
    }
}
