package com.sameerasw.essentials.utils.chronometer

/** Matches active screen recording notifications, including OEM versions without timer extras. */
internal object ScreenRecordingNotification {
    private val recordingWords = listOf("screen recording", "recording screen", "nagrywanie ekranu", "rejestrowanie zawartości ekranu")
    private val stopActions = setOf("stop", "stop recording", "zatrzymaj", "zatrzymaj nagrywanie")

    fun acceptsPackage(packageName: String): Boolean {
        val pkg = packageName.lowercase()
        return pkg == "com.android.systemui" || pkg == "android" || isRecorderPackage(pkg)
    }

    private fun isRecorderPackage(packageName: String) =
        packageName.contains("screenrecord") || packageName.contains("screen_record")

    fun matches(
        packageName: String,
        channelId: String?,
        tag: String?,
        ongoing: Boolean,
        title: CharSequence?,
        substituteAppName: CharSequence?,
        actions: Iterable<CharSequence?>,
    ): Boolean {
        if (!ongoing || !acceptsPackage(packageName)) return false
        val recorderPackage = isRecorderPackage(packageName.lowercase())

        val identifiers = listOfNotNull(channelId, tag).map { id ->
            id.lowercase().filter { it.isLetterOrDigit() }
        }
        val hasRecordingId = recorderPackage || identifiers.any { it.contains("screenrecord") }
        val headers = listOfNotNull(title, substituteAppName).map { it.toString().lowercase() }
        val hasRecordingLabel = headers.any { header -> recordingWords.any { it in header } }
        val canStop = actions.any { it?.toString()?.trim()?.lowercase() in stopActions }
        return hasRecordingId || (hasRecordingLabel && canStop)
    }
}
