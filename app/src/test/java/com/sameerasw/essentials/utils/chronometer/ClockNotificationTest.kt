package com.sameerasw.essentials.utils.chronometer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockNotificationTest {
    @Test
    fun recognizesClockChannelsButNotAlarmChannels() {
        assertEquals(ClockNotification.Kind.Stopwatch,
            ClockNotification.kind("com.google.android.deskclock", "com.google.android.deskclock.stopwatch", false, emptyList()))
        assertEquals(ClockNotification.Kind.Timer,
            ClockNotification.kind("com.android.deskclock", "timerNotification", false, emptyList()))
        assertNull(ClockNotification.kind("com.android.deskclock", "firingAlarmsAndTimersNotification", false, emptyList()))
        assertNull(ClockNotification.kind("example.app", "timerNotification", false, emptyList()))
        assertEquals(ClockNotification.Kind.Stopwatch,
            ClockNotification.kind("example.app", null, true, emptyList()))
    }

    @Test
    fun identifiesPolishStopwatchWithoutRecognizedChannel() {
        val actions = listOf("Wstrzymaj", "Okrążenie")
        assertEquals(ClockNotification.Kind.Stopwatch,
            ClockNotification.kind("com.google.android.deskclock", "ongoing", false, actions))
        assertTrue(ClockNotification.hasCounterAction(actions))
    }

    @Test
    fun readsClockTextButRejectsUnrelatedAndInvalidValues() {
        assertEquals(5000L, ClockNotification.durationMillis("00:05"))
        assertEquals(6250L, ClockNotification.durationMillis("00:06,25"))
        assertEquals(3_723_000L, ClockNotification.durationMillis("1:02:03"))
        assertEquals(5000L, ClockNotification.durationMillis("٠٠:٠٥"))
        assertNull(ClockNotification.durationMillis("Starts at 15:10"))
        assertNull(ClockNotification.durationMillis("00:65"))
    }

    @Test
    fun preservesElapsedOrRemainingTimeWhenConvertingTheBase() {
        assertEquals(95_000L, ClockNotification.epochBase(5_000L, 10_000L, 100_000L))
        assertEquals(130_000L, ClockNotification.epochBase(40_000L, 10_000L, 100_000L))
    }

    @Test
    fun distinguishesRunningAndPausedClockActions() {
        assertTrue(ClockNotification.isRunning(null, listOf("Wstrzymaj", "Okrążenie")))
        assertFalse(ClockNotification.isRunning(null, listOf("Wznów", "Resetuj")))
        assertFalse(ClockNotification.isRunning(false, emptyList()))
        assertTrue(ClockNotification.isRunning(true, emptyList()))
    }
}
