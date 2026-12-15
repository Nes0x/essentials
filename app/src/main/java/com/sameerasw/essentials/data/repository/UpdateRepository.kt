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
import com.sameerasw.essentials.utils.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject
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

    suspend fun checkForWearUpdate(
        isPreReleaseCheckEnabled: Boolean,
        currentVersion: String,
    ): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val fromWebsite = if (isPreReleaseCheckEnabled) null else fetchWearFromWebsite(currentVersion)
            fromWebsite ?: checkForUpdatesFromGitHub(WEAR_REPO, isPreReleaseCheckEnabled, currentVersion)
        }

    private fun fetchWearFromWebsite(currentVersion: String): UpdateInfo? =
        try {
            fetchText(UPDATE_JSON_URL)?.let { text ->
                JSONObject(text).optJSONObject("wear")?.let { wear ->
                    val latestVersion = wear.optString("latest_version")
                    val downloadUrl = wear.optString("apk_url")
                    if (latestVersion.isEmpty() || downloadUrl.isEmpty()) {
                        null
                    } else {
                        UpdateInfo(
                            versionName = latestVersion,
                            releaseNotes = wear.optString("changelog"),
                            downloadUrl = downloadUrl,
                            releaseUrl = wear.optString("changelog"),
                            isUpdateAvailable = AppVersion.isNewer(currentVersion, latestVersion),
                            sha256 = wear.optString("sha256").ifEmpty { null },
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    private fun fetchText(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                connection.inputStream.bufferedReader().use { it.readText() }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun checkForUpdatesFromGitHub(
        repository: String,
        isPreReleaseCheckEnabled: Boolean,
        currentVersion: String,
    ): UpdateInfo? =
        try {
            val suffix = if (isPreReleaseCheckEnabled) "releases" else "releases/latest"
            fetchText("https://api.github.com/repos/$repository/$suffix")?.let { data ->
                val release =
                    if (isPreReleaseCheckEnabled) {
                        val releases = JSONArray(data)
                        (0 until releases.length())
                            .map { releases.getJSONObject(it) }
                            .filterNot { it.optBoolean("draft") }
                            .maxByOrNull { AppVersion.parse(it.optString("tag_name")) }
                    } else {
                        JSONObject(data)
                    }
                release?.let { toUpdateInfo(it, repository, currentVersion) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    private fun toUpdateInfo(
        release: JSONObject,
        repository: String,
        currentVersion: String,
    ): UpdateInfo {
        val latestVersion = release.optString("tag_name").removePrefix("v")
        val assetArray = release.optJSONArray("assets") ?: JSONArray()
        val assets = (0 until assetArray.length()).map { assetArray.getJSONObject(it) }
        val apk =
            assets.firstOrNull { it.optString("name") == "app-release.apk" }
                ?: assets.firstOrNull { it.optString("name").endsWith(".apk") }

        return UpdateInfo(
            versionName = latestVersion,
            releaseNotes = release.optString("body"),
            downloadUrl = apk?.optString("browser_download_url").orEmpty(),
            releaseUrl = release.optString("html_url").ifEmpty { "https://github.com/$repository/releases" },
            isUpdateAvailable = AppVersion.isNewer(currentVersion, latestVersion),
            sha256 = apk?.optString("digest")?.removePrefix("sha256:")?.takeIf { it.length == SHA256_LENGTH },
        )
    }

    private companion object {
        const val UPDATE_JSON_URL = "https://sameerasw.com/essentials-update.json"
        const val WEAR_REPO = "sameerasw/essentials-wear"
        const val TIMEOUT_MS = 15_000
        const val SHA256_LENGTH = 64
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
