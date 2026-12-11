package com.sameerasw.essentials.utils.chronometer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockNotificationTest {
    @Test
    fun recognizesClockChannelsButNotAlarmChannels() {
        assertTrue(ClockNotification.isCounter("com.google.android.deskclock", "stopwatchNotification", false))
        assertTrue(ClockNotification.isCounter("com.android.deskclock", "timerNotification", false))
        assertFalse(ClockNotification.isCounter("com.android.deskclock", "alarmUpcomingNotification", false))
        assertFalse(ClockNotification.isCounter("example.app", "timerNotification", false))
        assertTrue(ClockNotification.isCounter("example.app", null, true))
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
