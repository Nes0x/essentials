package com.sameerasw.essentials.island.plugins.alarm

import com.sameerasw.essentials.island.ui.components.islandAccent

import com.sameerasw.essentials.island.IslandTimeFormat
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.plugins.sendPendingIntent
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.components.ConnectedButtonRow
import com.sameerasw.essentials.island.ui.components.ConnectedItem
import com.sameerasw.essentials.island.ui.components.ConnectedTextLabel
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.MarqueeText
import com.sameerasw.essentials.utils.CalendarEventUtil
import com.sameerasw.essentials.utils.ShellUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.time.Instant
import java.time.ZoneId

class AlarmPlugin : BaseIslandPlugin() {
    override val id = "alarm"

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_SHOW_ALARM,
        SettingsRepository.KEY_ISLAND_ALARM_WINDOW_HOURS,
        SettingsRepository.KEY_ISLAND_ALARM_HIDE_TIME,
        SettingsRepository.KEY_ISLAND_ALARM_SHOW_REMAINING,
        SettingsRepository.KEY_ISLAND_TIME_FORMAT,
        SettingsRepository.KEY_ISLAND_TIME_LEADING_ZERO,
        SettingsRepository.KEY_ISLAND_TIME_PERIOD,
    )

    private var registered = false
    private val recheck = Runnable { render() }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) = render()
    }

    override fun onStart() {
        try {
            context.registerReceiver(
                receiver,
                IntentFilter().apply {
                    addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                },
            )
            registered = true
        } catch (_: Exception) {
        }
    }

    override fun onStop() {
        ctx?.mainHandler?.removeCallbacks(recheck)
        if (registered) {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            registered = false
        }
    }

    override fun refresh() {
        ctx ?: return
        render()
    }

    private fun render() {
        val c = ctx ?: return
        c.mainHandler.removeCallbacks(recheck)
        if (!settings.isIslandShowAlarmEnabled()) {
            publish(null)
            return
        }
        val windowMs = settings.getIslandAlarmWindowHours() * HOUR_MS
        val info = NextAlarm.get(context)
        val now = System.currentTimeMillis()
        if (info == null || info.triggerTime <= now) {
            publish(null)
            return
        }
        val untilWindow = info.triggerTime - windowMs - now
        if (untilWindow > 0) {
            c.mainHandler.postDelayed(recheck, untilWindow + 1_000L)
            publish(null)
            return
        }
        val untilAlarm = info.triggerTime - now
        val shortTime = NextAlarm.format(context, info.triggerTime, withPeriod = false)
        val fullTime = NextAlarm.format(context, info.triggerTime, withPeriod = true)
        val hideTime = settings.getBoolean(SettingsRepository.KEY_ISLAND_ALARM_HIDE_TIME, false)
        val remaining = if (settings.isIslandAlarmShowRemainingEnabled()) {
            CalendarEventUtil.formatRelativeTimeCompact(info.triggerTime, now)
        } else null
        c.mainHandler.postDelayed(recheck, untilAlarm % 60_000L + 50L)
        val title = context.getString(R.string.island_show_alarm_title)
        val remainingFull = CalendarEventUtil.formatRelativeTime(context, info.triggerTime, now)
        val compactText = remaining ?: shortTime.takeUnless { hideTime }
        publish(
            IslandItem(
                key = ITEM_KEY,
                chipLabel = compactText,
                priority = IslandPriority.ALARM,
                placement = CompactPlacement.Dynamic,
                compact = buildList {
                    add(CompactCell("alarm.icon") { IslandIcon(R.drawable.rounded_alarm_24, size = 18.dp, tint = islandAccent()) })
                    if (compactText != null) add(CompactCell("alarm.time") { Text(compactText, style = IslandTextStyles.compact) })
                },
                line = LineContent(
                    icon = { IslandIcon(R.drawable.rounded_alarm_24, tint = islandAccent()) },
                    start = title,
                    end = listOfNotNull(
                        fullTime.takeUnless { hideTime },
                        remaining?.let { context.getString(R.string.status_glance_calendar_event_in_time, it) },
                    ).joinToString(" · "),
                ),
                expanded = ExpandedContent { scope ->
                    AlarmExpanded(title, fullTime, remainingFull, scope) { sendPendingIntent(context, info.showIntent) }
                },
                onOpen = { sendPendingIntent(context, info.showIntent) },
            ),
        )
    }

    @Composable
    private fun AlarmExpanded(title: String, time: String, remaining: String, scope: IslandExpandedScope, open: () -> Unit) {
        val spec = scope.spec
        val sidePadding = spec.expandedPadding + spec.expandedCorner * 0.35f
        Box(propagateMinConstraints = true) {
            Column(Modifier.fillMaxWidth().padding(spec.expandedOutset)) {
                Spacer(Modifier.height(spec.expandedTopPadding))
                scope.CameraRow(
                    title = title,
                    start = {
                        IslandIcon(R.drawable.rounded_alarm_24, size = 20.dp, tint = islandAccent())
                    },
                    end = { Text(time, style = IslandTextStyles.title) },
                )
                Spacer(Modifier.height(4.dp))
                MarqueeText(
                    text = remaining,
                    style = IslandTextStyles.body,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = sidePadding),
                )
                Spacer(Modifier.height(16.dp))
                ConnectedButtonRow(
                    height = 44.dp,
                    modifier = Modifier.padding(horizontal = sidePadding).padding(bottom = spec.expandedBottomPadding),
                    container = Color.White.copy(alpha = 0.2f),
                    items = listOf(
                        ConnectedItem({
                            open()
                            scope.collapse()
                        }) { ConnectedTextLabel(stringResource(R.string.island_progress_open)) },
                    ),
                )
            }
        }
    }

    companion object {
        const val ITEM_KEY = "alarm"
        private const val HOUR_MS = 3_600_000L
    }
}

/** Tasker can use alarm-clock events to wake automation profiles, not ring a clock. */
internal fun isAutomationAlarmSource(packageName: String?): Boolean =
    packageName == "net.dinglisch.android.taskerm"

internal fun displayableAlarmTime(triggerTime: Long, source: String?, now: Long): Long? =
    triggerTime.takeIf { it > now && !isAutomationAlarmSource(source) }

/** An optional device service or its output must not terminate the Island or its settings. */
internal suspend fun readAlarmSafely(read: suspend () -> Long?): Long? = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
} catch (_: LinkageError) {
    // Vendor builds or different privileged-service versions can lack an API.
    null
}

internal enum class AlarmDay { TODAY, TOMORROW, LATER }

internal fun alarmDay(triggerTime: Long, now: Long, zone: ZoneId): AlarmDay {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val due = Instant.ofEpochMilli(triggerTime).atZone(zone).toLocalDate()
    return when (due) {
        today -> AlarmDay.TODAY
        today.plusDays(1) -> AlarmDay.TOMORROW
        else -> AlarmDay.LATER
    }
}

object NextAlarm {
    private fun systemAlarm(context: Context): AlarmManager.AlarmClockInfo? =
        try {
            context.getSystemService(AlarmManager::class.java)?.nextAlarmClock
        } catch (_: Exception) {
            null
        }

    fun isMaskedByAutomation(context: Context): Boolean = try {
        isAutomationAlarmSource(systemAlarm(context)?.showIntent?.creatorPackage)
    } catch (_: Exception) {
        false
    }

    fun get(context: Context): AlarmManager.AlarmClockInfo? {
        val info = systemAlarm(context) ?: return null
        // Android exposes only the earliest alarm-clock event. Do not invent a
        // later alarm when a scheduler masks it, and do not alter its settings.
        return try {
            info.takeIf {
                displayableAlarmTime(it.triggerTime, it.showIntent?.creatorPackage, System.currentTimeMillis()) != null
            }
        } catch (_: Exception) {
            null
        }
    }

    private val fallbackMutex = Mutex()
    private data class FallbackCache(val key: Long, val zone: ZoneId, val checked: Long, val time: Long?)
    private var fallbackCache: FallbackCache? = null

    /**
     * Recover a genuine clock alarm only when Tasker masks the public API.
     * The diagnostic fallback is read-only and never requests privileges.
     */
    suspend fun resolveTime(context: Context): Long? = readAlarmSafely {
        resolveTimeOnIo(context)
    }

    private suspend fun resolveTimeOnIo(context: Context): Long? = withContext(Dispatchers.IO) {
        get(context)?.let { return@withContext it.triggerTime }
        if (Process.myUserHandle() != UserHandle.getUserHandleForUid(0) ||
            !ShellUtils.usesShizukuBinder(context) ||
            !ShellUtils.hasPermission(context)) return@withContext null
        fallbackMutex.withLock {
            get(context)?.let { return@withLock it.triggerTime }
            val masked = systemAlarm(context)?.takeIf {
                isAutomationAlarmSource(it.showIntent?.creatorPackage)
            } ?: return@withLock null
            val zone = ZoneId.systemDefault()
            val now = SystemClock.elapsedRealtime()
            fallbackCache?.let {
                if (it.key == masked.triggerTime && it.zone == zone && now - it.checked < 5_000L) {
                    return@withLock it.time?.takeIf { time -> time > System.currentTimeMillis() }
                }
            }
            val time = recoverClockTime(context, zone)
            fallbackCache = FallbackCache(masked.triggerTime, zone, SystemClock.elapsedRealtime(), time)
            get(context)?.triggerTime ?: time?.takeIf {
                val current = systemAlarm(context)
                current != null && isAutomationAlarmSource(current.showIntent?.creatorPackage) &&
                    current.triggerTime == masked.triggerTime
            }
        }
    }

    private fun recoverClockTime(context: Context, zone: ZoneId): Long? {
        fun commandOutput(command: String): String? {
            if (!ShellUtils.usesShizukuBinder(context) || !ShellUtils.hasPermission(context)) return null
            return ShellUtils.runCommandWithOutput(
                context, "$command && printf '\nESSENTIALS_ALARM_READ_COMPLETE\n'",
                notifyOnError = false,
            )?.takeIf { it.endsWith("\nESSENTIALS_ALARM_READ_COMPLETE") }
                ?.removeSuffix("\nESSENTIALS_ALARM_READ_COMPLETE")
        }

        if (commandOutput("cmd user list --all")?.let(PendingClockAlarm::isSingleOwner) != true) return null
        val clockPackages = runCatching {
            fun handlers(action: String) = context.packageManager.queryIntentActivities(Intent(action), 0)
                .map { it.activityInfo.packageName }.toSet()
            handlers(AlarmClock.ACTION_SHOW_ALARMS).intersect(handlers(AlarmClock.ACTION_SET_ALARM))
        }.getOrNull().orEmpty()
        if (clockPackages.isEmpty()) return null
        val dump = commandOutput("dumpsys -t 3 alarm") ?: return null
        // Do not attribute a record to this profile if the user list has changed.
        if (commandOutput("cmd user list --all")?.let(PendingClockAlarm::isSingleOwner) != true) return null
        return PendingClockAlarm.earliest(dump, clockPackages, System.currentTimeMillis(), zone)
    }

    fun format(context: Context, millis: Long, withPeriod: Boolean): String =
        IslandTimeFormat.format(context, SettingsRepository(context), millis, period = withPeriod)

    fun formatBrief(context: Context, millis: Long, now: Long): String {
        val time = format(context, millis, withPeriod = true)
        return when (alarmDay(millis, now, ZoneId.systemDefault())) {
            AlarmDay.TODAY -> time
            AlarmDay.TOMORROW -> context.getString(R.string.island_brief_tomorrow, time)
            AlarmDay.LATER -> {
                val locale = context.resources.configuration.locales[0]
                val date = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale).format(Date(millis))
                "$date, $time"
            }
        }
    }
}
