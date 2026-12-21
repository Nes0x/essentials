package com.sameerasw.essentials.mediachip

internal data class TrackIdentity(val packageName: String, val title: String, val artist: String)

internal data class IndicatorOptions(
    val newTrack: Boolean,
    val resume: Boolean,
    val durationMs: Long,
    val pauseButton: Boolean,
)

/** Session callbacks can repeat or arrive before metadata. Only real playback edges start a timer. */
internal class PlaybackIndicator {
    private var initialized = false
    private var last: TrackIdentity? = null
    private var playing = false

    enum class Change { SHOW, UPDATE, HIDE }

    fun observe(track: TrackIdentity?, options: IndicatorOptions): Change {
        val first = !initialized
        initialized = true
        if (track == null) {
            playing = false
            return Change.HIDE
        }
        val changed = last != track
        val resumed = !playing && !changed
        last = track
        playing = true
        return when {
            first -> Change.HIDE
            changed -> if (options.newTrack) Change.SHOW else Change.HIDE
            resumed -> if (options.resume) Change.SHOW else Change.HIDE
            else -> Change.UPDATE
        }
    }
}

internal fun guardedNext(supported: Boolean, stillAvailable: () -> Boolean, next: () -> Unit): (() -> Unit)? =
    if (!supported) null else ({
        if (stillAvailable()) next()
    })
