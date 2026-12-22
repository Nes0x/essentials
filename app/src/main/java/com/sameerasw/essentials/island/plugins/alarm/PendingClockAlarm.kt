package com.sameerasw.essentials.island.plugins.alarm

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * AOSP AlarmStore text dumps contain package names but not user IDs. Only use
 * this diagnostic data when the caller has verified that there is one user.
 */
internal object PendingClockAlarm {
    // Android uses ICU regex syntax, which rejects unescaped literal closing
    // braces outside character classes even when the desktop JVM accepts them.
    private val users = Regex("""UserInfo\{0:[^\r\n\}]*:[0-9a-fA-F]+\} running""")
    private val section = Regex("""(\d+) pending alarms:""")
    private val record = Regex(
        """(RTC_WAKEUP|RTC|ELAPSED_WAKEUP|ELAPSED) #(\d+): Alarm\{[0-9a-fA-F]+ type (\d+) origWhen (-?\d+) whenElapsed -?\d+ ([\w.]+)\}""",
    )
    private val pendingIntent = Regex("""PendingIntentRecord\{[0-9a-fA-F]+ ([\w.]+)(?:/[^\s\}]+)? [^\}]+\}""")
    private val dates = listOf(
        DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSS", Locale.ROOT),
        DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT),
    )

    fun isSingleOwner(usersOutput: String): Boolean {
        val lines = usersOutput.lines().map(String::trim).filter(String::isNotEmpty)
        return lines.size == 2 && lines.first() == "Users:" && users.matches(lines.last())
    }

    /** Parse only complete active store records, never historical or deferred alarms. */
    fun earliest(dump: String, clockPackages: Set<String>, now: Long, zone: ZoneId): Long? {
        val lines = dump.lines()
        val sections = lines.indices.filter { section.matches(lines[it].trim()) }
        if (sections.size != 1) return null
        val start = sections.single()
        val expected = section.matchEntire(lines[start].trim())?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val indentation = lines[start].indexOfFirst { !it.isWhitespace() }
        val end = (start + 1 until lines.size).firstOrNull {
            lines[it].isNotBlank() && lines[it].indexOfFirst { ch -> !ch.isWhitespace() } <= indentation
        } ?: return null
        val headers = (start + 1 until end).filter { record.matches(lines[it].trim()) }
        if (headers.size != expected || headers.isEmpty()) return null
        return headers.mapIndexedNotNull { index, header ->
            val match = record.matchEntire(lines[header].trim()) ?: return null
            val (kind, number, type, original, source) = match.destructured
            if (number.toIntOrNull() != index + 1) return null
            if (kind != "RTC_WAKEUP" || type != "0" || source !in clockPackages ||
                isAutomationAlarmSource(source)) return@mapIndexedNotNull null
            val time = original.toLongOrNull()?.takeIf { it > now } ?: return@mapIndexedNotNull null
            val block = lines.subList(header + 1, headers.getOrElse(index + 1) { end }).map(String::trim)
            val marker = block.indexOf("Alarm clock:")
            if (marker < 0 || block.count { it == "Alarm clock:" } != 1) return@mapIndexedNotNull null
            val triggerLine = block.getOrNull(marker + 1) ?: return@mapIndexedNotNull null
            val showIntent = block.getOrNull(marker + 2) ?: return@mapIndexedNotNull null
            val localTime = runCatching { Instant.ofEpochMilli(time).atZone(zone) }
                .getOrNull() ?: return@mapIndexedNotNull null
            if (dates.none { triggerLine == "triggerTime=${it.format(localTime)}" } ||
                !showIntent.startsWith("showIntent=") ||
                pendingIntent.find(showIntent)?.groupValues?.get(1) != source) return@mapIndexedNotNull null
            time
        }.minOrNull()
    }
}
