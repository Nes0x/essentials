/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Data & Repository Layer
 * File: UpdateRepository.kt
 * Description: Data repository and storage component for UpdateRepository.kt.
 */

package com.sameerasw.essentials.data.repository

import androidx.annotation.Keep
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.domain.model.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateCheck(
    val fork: UpdateInfo?,
    val upstreamVersion: String?,
)

class UpdateRepository {
    suspend fun checkForUpdates(includePreReleases: Boolean): UpdateCheck =
        coroutineScope {
            val upstream = async { releases("sameerasw", includePreReleases) }
            val fork = releases("Nes0x", includePreReleases)
            selectUpdates(fork, upstream.await(), BuildConfig.FORK_BUILD, includePreReleases)
        }

    private suspend fun releases(
        owner: String,
        includePreReleases: Boolean,
    ): List<Release> =
        withContext(Dispatchers.IO) {
            val endpoint = if (includePreReleases) "releases" else "releases/latest"
            val url = URL("https://api.github.com/repos/$owner/essentials/$endpoint")
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 5000
                connection.readTimeout = 10000
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext emptyList()
                connection.inputStream.bufferedReader().use { reader ->
                    val gson = Gson()
                    if (includePreReleases) {
                        gson.fromJson(reader, Array<Release>::class.java).orEmpty().filterNotNull()
                    } else {
                        listOfNotNull(gson.fromJson(reader, Release::class.java))
                    }
                }
            } catch (_: IOException) {
                emptyList()
            } catch (_: JsonParseException) {
                emptyList()
            } finally {
                connection.disconnect()
            }
        }
}

@Keep
internal data class Release(
    @SerializedName("tag_name") val tag: String?,
    @SerializedName("published_at") val publishedAt: String?,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val body: String? = null,
    val assets: List<ReleaseAsset?>? = null,
)

@Keep
internal data class ReleaseAsset(
    @SerializedName("browser_download_url") val url: String?,
)

private val forkTag = Regex("""fork-v([0-9][0-9A-Za-z.-]*)-build\.([1-9][0-9]*)""")
private const val FORK_RELEASES = "https://github.com/Nes0x/essentials/releases"

internal fun selectUpdates(
    fork: List<Release>,
    upstream: List<Release>,
    installedBuild: Int,
    includePreReleases: Boolean = false,
): UpdateCheck {
    fun eligible(release: Release) = !release.draft && (includePreReleases || !release.prerelease)

    // A fork can ship multiple builds with the same upstream versionName.
    val latest =
        fork.filter(::eligible).mapNotNull { release ->
            val match = forkTag.matchEntire(release.tag ?: return@mapNotNull null) ?: return@mapNotNull null
            val (version, number) = match.destructured
            val build = number.toIntOrNull() ?: return@mapNotNull null
            val apk = "$FORK_RELEASES/download/${release.tag}/Essentials-$version-build.$build.apk"
            if (release.assets.orEmpty().none { it?.url == apk }) return@mapNotNull null
            build to UpdateInfo(
                versionName = "$version-build.$build",
                releaseNotes = release.body.orEmpty(),
                downloadUrl = apk,
                releaseUrl = "$FORK_RELEASES/tag/${release.tag}",
                isUpdateAvailable = installedBuild > 0 && build > installedBuild,
            )
        }.maxByOrNull { it.first }
    val original =
        upstream.filter(::eligible).filter { it.tag?.matches(Regex("""v[0-9][0-9A-Za-z.-]*""")) == true }
            .maxByOrNull { it.publishedAt.orEmpty() }
    return UpdateCheck(latest?.second, original?.tag?.removePrefix("v"))
}
