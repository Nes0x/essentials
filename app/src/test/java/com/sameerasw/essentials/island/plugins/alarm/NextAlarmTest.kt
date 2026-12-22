package com.sameerasw.essentials.island.plugins.alarm

import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NextAlarmTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private fun time(day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test fun noFalseTaskerWakeUpEvenWhenItIsInTheNextMinute() {
        val now = time(22, 13, 25)
        assertNull(displayableAlarmTime(time(22, 13, 26), "net.dinglisch.android.taskerm", now))
        assertEquals(time(22, 13, 26), displayableAlarmTime(time(22, 13, 26), "com.google.android.deskclock", now))
        assertEquals(time(23, 10, 0), displayableAlarmTime(time(23, 10, 0), "com.google.android.deskclock", now))
        assertNull(displayableAlarmTime(now, "com.google.android.deskclock", now))
    }

    @Test fun unrelatedClockAppsAreNotBlockedJustBecauseTheyAreThirdParty() {
        val now = time(22, 13, 25)
        assertEquals(time(23, 10, 0), displayableAlarmTime(time(23, 10, 0), "other.clock.app", now))
        assertEquals(time(23, 10, 0), displayableAlarmTime(time(23, 10, 0), null, now))
    }

    @Test fun briefDistinguishesTodayTomorrowAndLaterInTheDeviceTimezone() {
        val now = time(22, 13, 25)
        assertEquals(AlarmDay.TODAY, alarmDay(time(22, 14, 0), now, zone))
        assertEquals(AlarmDay.TOMORROW, alarmDay(time(23, 10, 0), now, zone))
        assertEquals(AlarmDay.LATER, alarmDay(time(24, 10, 0), now, zone))
    }

    @Test fun privilegedReadFailureLeavesTheAlarmUnavailable() = runBlocking {
        assertNull(readAlarmSafely { throw SecurityException("binder permission changed") })
        assertNull(readAlarmSafely { throw IllegalStateException("binder unavailable") })
        assertNull(readAlarmSafely { throw NoSuchMethodError("unsupported vendor API") })
        assertEquals(123L, readAlarmSafely { 123L })
    }

    @Test fun alarmReadCancellationIsNotSwallowed() = runBlocking {
        val result = runCatching { readAlarmSafely { throw CancellationException("closed") } }
        assertTrue(result.exceptionOrNull() is CancellationException)
    }
}
