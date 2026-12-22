package com.sameerasw.essentials.island.plugins.alarm

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.junit.Assert.*
import org.junit.Test

class PendingClockAlarmTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val clock = "com.google.android.deskclock"
    private val tasker = "net.dinglisch.android.taskerm"
    private val date = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSS")
    private fun time(day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
    private val now = time(22, 13, 25)

    private fun record(index: Int, packageName: String, millis: Long, clockMarker: Boolean = true, showPackage: String = packageName): String {
        val formatted = java.time.Instant.ofEpochMilli(millis).atZone(zone).format(date)
        return buildString {
            appendLine("  RTC_WAKEUP #$index: Alarm{ab type 0 origWhen $millis whenElapsed 12345 $packageName}")
            appendLine("   tag=*walarm*:$packageName/.AlarmReceiver")
            appendLine("   type=RTC_WAKEUP origWhen=$formatted window=0 repeatInterval=0 count=0 flags=0x3")
            if (clockMarker) {
                appendLine("   Alarm clock:")
                appendLine("    triggerTime=$formatted")
                appendLine("    showIntent=PendingIntent{abc: PendingIntentRecord{def $showPackage startActivity}}")
            }
            appendLine("   operation=PendingIntent{123: PendingIntentRecord{456 $packageName broadcastIntent}}")
        }
    }
    private fun dump(vararg records: String) =
        "Current Alarm Manager state:\n ${records.size} pending alarms: \n" +
            records.joinToString("") + " Stat logger:\n History:\n"

    @Test fun onlyOneRunningOwnerAndNoAdditionalProfilesAreEligible() {
        assertTrue(PendingClockAlarm.isSingleOwner("Users:\n\tUserInfo{0:Owner:c13} running"))
        assertFalse(PendingClockAlarm.isSingleOwner("Users:\n\tUserInfo{0:Owner:c13} running\n UserInfo{10:Work:30}"))
        assertFalse(PendingClockAlarm.isSingleOwner("Users:\n\tUserInfo{10:Owner:c13} running"))
        assertFalse(PendingClockAlarm.isSingleOwner("Users:"))
    }

    @Test fun ignoresTaskerAndOrdinaryWakeupsAndReturnsEarliestGenuineFutureClockAlarm() {
        val expected = time(23, 10, 0)
        val data = dump(
            record(1, tasker, time(22, 13, 26)),
            record(2, clock, time(22, 13, 30), clockMarker = false),
            record(3, clock, time(24, 9, 0)),
            record(4, clock, expected),
        )
        assertEquals(expected, PendingClockAlarm.earliest(data, setOf(clock, tasker), now, zone))
    }

    @Test fun rejectsMismatchedShowIntentExpiredUnknownAppAndIncompleteOutput() {
        val tomorrow = time(23, 10, 0)
        val data = dump(
            record(1, clock, tomorrow, showPackage = tasker),
            record(2, clock, time(22, 12, 0)),
            record(3, "other.scheduler", tomorrow),
        )
        assertNull(PendingClockAlarm.earliest(data, setOf(clock), now, zone))
        assertNull(PendingClockAlarm.earliest(dump(record(1, clock, tomorrow)).replace("1 pending alarms:", "2 pending alarms:"), setOf(clock), now, zone))
        assertNull(PendingClockAlarm.earliest(dump(record(1, clock, tomorrow)).substringBefore(" Stat logger:"), setOf(clock), now, zone))
        assertNull(PendingClockAlarm.earliest(dump(record(1, clock, tomorrow)).replace("triggerTime=2026-12-23 10:00", "triggerTime=2026-12-23 11:00"), setOf(clock), now, zone))
    }

    @Test fun acceptsVerifiedSecondPrecisionClockDumps() {
        val tomorrow = time(23, 10, 0)
        val data = dump(record(1, clock, tomorrow)).replace("triggerTime=2026-12-23 10:00:00.000", "triggerTime=2026-12-23 10:00:00")
        assertEquals(tomorrow, PendingClockAlarm.earliest(data, setOf(clock), now, zone))
    }

    @Test fun doesNotReadHistory() {
        val data = dump(record(1, tasker, time(22, 13, 26))) +
            record(1, clock, time(23, 10, 0))
        assertNull(PendingClockAlarm.earliest(data, setOf(clock), now, zone))
    }
}
