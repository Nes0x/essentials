/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: UpdateInfo.kt
 * Description: Domain model and business logic entry for UpdateInfo.kt.
 */

package com.sameerasw.essentials.domain.model

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
data class UpdateInfo(
    @SerializedName("versionName") val versionName: String,
    @SerializedName("releaseNotes") val releaseNotes: String,
    @SerializedName("downloadUrl") val downloadUrl: String,
    @SerializedName("releaseUrl") val releaseUrl: String = "",
    @SerializedName("isUpdateAvailable") val isUpdateAvailable: Boolean = false,
    @SerializedName("sha256") val sha256: String? = null,
) {
    /** The startup highlights describe the installed build, not a pending or earlier download. */
    fun releaseNotesForInstalledBuild(version: String, build: Int): String? =
        releaseNotes.takeIf { build > 0 && versionName == "$version-build.$build" && it.isNotBlank() }
}
