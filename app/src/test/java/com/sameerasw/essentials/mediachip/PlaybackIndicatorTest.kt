package com.sameerasw.essentials.mediachip

import com.sameerasw.essentials.mediachip.PlaybackIndicator.Change.*
import org.junit.Assert.*
import org.junit.Test

class PlaybackIndicatorTest {
    private val first = TrackIdentity("player", "First", "Artist")
    private val second = first.copy(title = "Second")
    private val options = IndicatorOptions(true, true, 5000, false)
    private val indicator = PlaybackIndicator()

    @Test fun reconnectDoesNotReplayAndRapidSkipsAreNotThrottled() {
        assertEquals(HIDE, indicator.observe(first, options))
        assertEquals(SHOW, indicator.observe(second, options))
        assertEquals(SHOW, indicator.observe(first, options))
        assertEquals(UPDATE, indicator.observe(first, options))
        assertEquals(SHOW, indicator.observe(first.copy(artist = "Another"), options))
    }

    @Test fun newTrackAndResumeStayIndependent() {
        val noResume = options.copy(resume = false)
        assertEquals(HIDE, indicator.observe(null, options))
        assertEquals(SHOW, indicator.observe(first, noResume))
        assertEquals(HIDE, indicator.observe(null, noResume))
        assertEquals(HIDE, indicator.observe(first, noResume))
        val resumeOnly = options.copy(newTrack = false)
        assertEquals(HIDE, indicator.observe(second, resumeOnly))
        assertEquals(HIDE, indicator.observe(null, resumeOnly))
        assertEquals(SHOW, indicator.observe(second, resumeOnly))
    }

    @Test fun unsupportedHasNoActionAndStaleTapNeverTargetsAnotherPlayer() {
        var skips = 0
        var token = 1
        val next = { skips++; Unit }
        assertNull(guardedNext(false, { true }, next))
        val tap = requireNotNull(guardedNext(true, { token == 1 }, next))
        tap()
        token++
        tap()
        assertEquals(1, skips)
    }
}
