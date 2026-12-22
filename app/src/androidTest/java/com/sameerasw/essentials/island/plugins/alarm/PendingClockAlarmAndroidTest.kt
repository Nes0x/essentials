package com.sameerasw.essentials.island.plugins.alarm

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Execute the parser with Android's ICU-backed java.util.regex implementation. */
@RunWith(AndroidJUnit4::class)
class PendingClockAlarmAndroidTest {
    @Test fun literalBracesCompileAndMatchRealDumpFormat() {
        assertTrue(PendingClockAlarm.isSingleOwner("Users:\n UserInfo{0:Owner:c13} running"))
        assertFalse(PendingClockAlarm.isSingleOwner("Users:\n UserInfo{0:Owner:c13} running\n UserInfo{10:Work:30}"))

        val now = Instant.parse("2026-12-22T13:00:00Z").toEpochMilli()
        val tomorrow = Instant.parse("2026-12-23T09:00:00Z").toEpochMilli()
        val clock = "com.google.android.deskclock"
        val dump = """
            Current Alarm Manager state:
             1 pending alarms:
              RTC_WAKEUP #1: Alarm{ab type 0 origWhen $tomorrow whenElapsed 12345 $clock}
               Alarm clock:
                triggerTime=2026-12-23 09:00:00.000
                showIntent=PendingIntent{abc: PendingIntentRecord{def $clock startActivity}}
             Stat logger:
        """.trimIndent()
        assertEquals(tomorrow, PendingClockAlarm.earliest(dump, setOf(clock), now, ZoneOffset.UTC))
    }
}
