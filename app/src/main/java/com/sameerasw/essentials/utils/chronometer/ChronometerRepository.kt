package com.sameerasw.essentials.utils.chronometer

import com.sameerasw.essentials.utils.AppIconUtil
import com.sameerasw.essentials.utils.call.CallNotificationParser
import android.os.SystemClock
import android.os.Build
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.sameerasw.essentials.R
import android.service.notification.StatusBarNotification
import com.sameerasw.essentials.utils.AppUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

class ChronometerAction(val title: String, val intent: PendingIntent?, val click: (() -> Unit)? = null) {
    fun perform(context: Context) {
        click?.invoke() ?: intent?.let { runCatching { it.send() } }
    }
}

data class ChronometerTimer(
    val label: String?,
    val countDown: Boolean,
    val base: Long,
    val running: Boolean,
    val frozenMillis: Long,
) {
    fun displayMillis(now: Long = System.currentTimeMillis()): Long = when {
        !running -> frozenMillis
        countDown -> (base - now).coerceAtLeast(0L)
        else -> (now - base).coerceAtLeast(0L)
    }
}

data class ChronometerEntry(
    val key: String,
    val packageName: String,
    val appName: String?,
    val appIcon: Bitmap?,
    val glyph: Bitmap?,
    val title: String?,

    val countDown: Boolean,
    val base: Long,
    val running: Boolean,
    
    val frozenMillis: Long,
    val actions: List<ChronometerAction>,
    val contentIntent: PendingIntent?,
    val postedAt: Long,
    val isScreenRecording: Boolean = false,
    val timers: List<ChronometerTimer> = emptyList(),
    val fromGroup: Boolean = false,
    val ringing: Boolean = false,
) {
    fun split(): List<ChronometerEntry> =
        if (timers.isEmpty()) {
            listOf(this)
        } else {
            timers.mapIndexed { index, timer ->
                copy(
                    key = "$key#$index",
                    title = timer.label ?: title,
                    countDown = timer.countDown,
                    base = timer.base,
                    running = timer.running,
                    frozenMillis = timer.frozenMillis,
                    timers = emptyList(),
                    fromGroup = true,
                )
            }
        }

    // One notification can carry several timers, so the entry follows whichever finishes next
    fun focused(expiredGraceMs: Long, now: Long = System.currentTimeMillis()): ChronometerEntry {
        val live = timers.filterNot { !ringing && it.running && it.countDown && now - it.base > expiredGraceMs }
        val next = live.filter { it.running }.minByOrNull { if (it.countDown) it.base else Long.MAX_VALUE }
            ?: live.firstOrNull()
            ?: return this
        return copy(title = next.label ?: title, countDown = next.countDown, base = next.base, running = next.running, frozenMillis = next.frozenMillis)
    }

    fun displayMillis(now: Long = System.currentTimeMillis()): Long = when {
        !running -> frozenMillis
        countDown -> (base - now).coerceAtLeast(0L)
        else -> (now - base).coerceAtLeast(0L)
    }
}


object ChronometerRepository {
    private const val EXTRA_COUNT_DOWN = "android.chronometerCountDown"
    private const val MAX_CLOCK_AGE_MS = 7L * 24 * 3600 * 1000
    private const val RINGING_SLACK_MS = 1_000L

    
    private const val EXTRA_METRICS = "android.metrics"
    private const val EXTRA_METRICS_CRITICAL_INDEX = "android.metrics.criticalIndex"
    private const val KEY_LABEL = "label"
    private const val KEY_VALUE = "value"
    private const val KEY_TYPE = "_type"
    private const val TYPE_TIME_DIFFERENCE = 1
    private const val KEY_ZERO_TIME = "zeroTime"
    private const val KEY_ZERO_ELAPSED_REALTIME = "zeroElapsedRealtime"
    private const val KEY_PAUSED_DURATION = "pausedDuration"
    private const val KEY_METRIC_COUNT_DOWN = "countDown"

    private class TimeMetric(val label: String?, val countDown: Boolean, val zeroEpochMillis: Long?, val pausedMillis: Long?)

    private fun timeMetric(extras: Bundle): TimeMetric? {
        val metrics = metricBundles(extras) ?: return null
        val critical = metrics.getOrNull(extras.getInt(EXTRA_METRICS_CRITICAL_INDEX, 0))
        return (listOfNotNull(critical) + metrics).firstNotNullOfOrNull(::parseMetric)
    }

    @Suppress("DEPRECATION")
    private fun metricBundles(extras: Bundle): List<Bundle>? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArrayList(EXTRA_METRICS, Bundle::class.java)
            } else {
                extras.getParcelableArrayList(EXTRA_METRICS)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseMetric(metric: Bundle): TimeMetric? {
        if (metric.getBundle(KEY_VALUE)?.getInt(KEY_TYPE) != TYPE_TIME_DIFFERENCE) return null
        val value = metric.getBundle(KEY_VALUE) ?: return null
        val zeroEpoch = when {
            value.containsKey(KEY_ZERO_TIME) -> value.getLong(KEY_ZERO_TIME)
            
            value.containsKey(KEY_ZERO_ELAPSED_REALTIME) ->
                System.currentTimeMillis() + (value.getLong(KEY_ZERO_ELAPSED_REALTIME) - SystemClock.elapsedRealtime())
            else -> null
        }
        val paused = if (value.containsKey(KEY_PAUSED_DURATION)) value.getLong(KEY_PAUSED_DURATION) else null
        if (zeroEpoch == null && paused == null) return null
        return TimeMetric(metric.getString(KEY_LABEL), value.getBoolean(KEY_METRIC_COUNT_DOWN), zeroEpoch, paused)
    }

    private val _entries = MutableStateFlow<List<ChronometerEntry>>(emptyList())
    val entries: StateFlow<List<ChronometerEntry>> = _entries.asStateFlow()

    private val tracked = LinkedHashMap<String, ChronometerEntry>()

    // Google Recorder posts a custom media-style view with no chronometer extras; `when` is the recording start.
    private const val RECORDER_PACKAGE = "com.google.android.apps.recorder"
    private const val RECORDER_CHANNEL = "Record"

    private fun isRecorderSession(sbn: StatusBarNotification): Boolean =
        sbn.packageName == RECORDER_PACKAGE && sbn.notification.channelId == RECORDER_CHANNEL && sbn.isOngoing

    private fun customViews(n: Notification): Sequence<RemoteViews> =
        sequenceOf(n.contentView, n.bigContentView, n.headsUpContentView).filterNotNull().distinct()

    private fun hasCustomClock(sbn: StatusBarNotification, kind: ClockNotification.Kind?): Boolean {
        val n = sbn.notification
        return (kind != null ||
            (ClockNotification.isKnownPackage(sbn.packageName) && !ClockNotification.isAlarmChannel(n.channelId))) &&
            customViews(n).any()
    }

    private fun clockKind(sbn: StatusBarNotification, labels: List<String>): ClockNotification.Kind? = ClockNotification.kind(
        sbn.packageName, sbn.notification.channelId, sbn.notification.category == Notification.CATEGORY_STOPWATCH, labels,
    )

    fun isCandidate(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        if (isRecorderSession(sbn) || sbn.isScreenRecordingSession()) return true
        if (CallNotificationParser.isCall(sbn) || n.category == Notification.CATEGORY_TRANSPORT) return false
        if (n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return false
        val labels = n.actions.orEmpty().map { it.title?.toString().orEmpty() }
        val kind = clockKind(sbn, labels)
        val activeClock = kind != null && ClockNotification.hasCounterAction(labels)
        val chronometer = n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) ||
            timeMetric(n.extras) != null || hasCustomClock(sbn, kind) || activeClock ||
            (kind != null && displayedClockMillis(n.extras) != null)
        return (chronometer && (sbn.isOngoing || activeClock || hasCustomClock(sbn, kind)) && (!hasProgress(n.extras) || kind != null)) ||
            synchronized(this) { tracked.containsKey(sbn.key) }
    }

    internal fun describeClockNotifications(active: Array<StatusBarNotification>): String = buildString {
        appendLine("Android API ${Build.VERSION.SDK_INT}")
        val recognized = entries.value.mapTo(hashSetOf()) { it.key }
        val candidates = active.filter {
            it.packageName.contains("clock", ignoreCase = true) || it.notification.category == Notification.CATEGORY_STOPWATCH
        }
        appendLine("Clock notifications: ${candidates.size}")
        candidates.take(12).forEach { sbn ->
            val summary = runCatching {
                val n = sbn.notification
                val labels = n.actions.orEmpty().map { it.title?.toString().orEmpty() }
                val views = listOfNotNull(
                    "compact".takeIf { n.contentView != null },
                    "expanded".takeIf { n.bigContentView != null },
                    "heads-up".takeIf { n.headsUpContentView != null },
                )
                buildString {
                    append("${sbn.packageName}: channel=${n.channelId}; category=${n.category}; ongoing=${sbn.isOngoing}")
                    append("; kind=${clockKind(sbn, labels)}; counterAction=${ClockNotification.hasCounterAction(labels)}")
                    append("; chronometer=${n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)}")
                    append("; metric=${timeMetric(n.extras) != null}; clockText=${displayedClockMillis(n.extras) != null}")
                    append("; views=${views.joinToString().ifEmpty { "none" }}; tracked=${sbn.key in recognized}")
                }
            }.getOrElse { "${sbn.packageName}: unreadable notification data" }
            appendLine(summary)
        }
    }.trimEnd()

    private fun hasProgress(extras: Bundle): Boolean =
        extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 ||
            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)

    @Synchronized
    fun onPosted(context: Context, sbn: StatusBarNotification) {
        val n = sbn.notification
        val extras = n.extras
        val previous = tracked[sbn.key]
        val screenRecording = sbn.isScreenRecordingSession()
        val labels = n.actions.orEmpty().map { it.title?.toString().orEmpty() }
        val clockKind = clockKind(sbn, labels)
        val activeClock = clockKind != null && ClockNotification.hasCounterAction(labels)
        if ((!sbn.isOngoing && !activeClock && !hasCustomClock(sbn, clockKind)) || (hasProgress(extras) && !screenRecording && clockKind == null)) {
            remove(sbn.key)
            return
        }
        val metric = timeMetric(extras)
        val recorder = isRecorderSession(sbn)
        val running: Boolean
        val countDown: Boolean
        val base: Long
        val frozen: Long
        val standardChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val clockViews = if (!recorder && metric == null && !standardChronometer && hasCustomClock(sbn, clockKind)) {
            customViews(n).mapNotNull { inflateCustom(context, it) }.toList()
        } else emptyList()
        val customClock = clockViews.firstNotNullOfOrNull { view ->
            findChronometer(view)?.let { view to it }
        }
        val clockText = if (clockKind != null && customClock == null && metric == null && !standardChronometer) {
            displayedClockMillis(extras) ?: clockViews.firstNotNullOfOrNull(::findClockText)
        } else null
        val now = System.currentTimeMillis()
        val custom = customClock?.first ?: clockViews.firstOrNull()
            ?: if (recorder || n.actions.isNullOrEmpty()) {
                (n.bigContentView ?: n.contentView)?.let { inflateCustom(context, it) }
            } else null
        val clock = custom?.takeIf { recorder }?.let(::findChronometer)
        if (hasCustomClock(sbn, clockKind) && customClock == null && clockText == null && metric == null && !standardChronometer) {
            remove(sbn.key)
            return
        }
        if (recorder && clock != null) {
            // The custom view's Chronometer is the real counter; `when` is reset on every pause/resume repost.
            val elapsed = (SystemClock.elapsedRealtime() - clock.base).coerceAtLeast(0L)
            running = chronometerStarted(clock) ?: !hasResumeButton(custom)
            countDown = false
            base = now - elapsed
            frozen = when {
                running -> 0L
                previous?.running == true -> previous.displayMillis(now)
                else -> elapsed
            }
        } else if (recorder) {
            running = previous?.running ?: true
            countDown = false
            base = previous?.base ?: n.`when`
            frozen = previous?.frozenMillis ?: 0L
        } else if (metric != null) {
            running = metric.zeroEpochMillis != null
            countDown = metric.countDown
            base = metric.zeroEpochMillis ?: previous?.base ?: now
            frozen = metric.pausedMillis ?: 0L
        } else if (customClock != null) {
            val (view, timer) = customClock
            running = chronometerStarted(timer) ?: (ClockNotification.isRunning(null, labels) && !hasResumeButton(view))
            countDown = timer.isCountDown
            base = ClockNotification.epochBase(timer.base, SystemClock.elapsedRealtime(), now)
            frozen = when {
                running -> 0L
                previous?.running == true -> previous.displayMillis(now)
                else -> ClockNotification.durationMillis(timer.text) ?: previous?.frozenMillis
                    ?: (if (countDown) base - now else now - base).coerceAtLeast(0L)
            }
        } else if (clockText != null) {
            running = ClockNotification.isRunning(null, labels) && (custom == null || !hasResumeButton(custom))
            countDown = clockKind == ClockNotification.Kind.Timer
            base = if (countDown) now + clockText else now - clockText
            frozen = if (running) 0L else clockText
        } else if (screenRecording && !standardChronometer) {
            running = true
            countDown = false
            base = previous?.base ?: n.`when`.takeIf { it in (sbn.postTime - MAX_CLOCK_AGE_MS)..sbn.postTime } ?: sbn.postTime
            frozen = 0L
        } else {
            if (!standardChronometer && previous == null) return
            running = standardChronometer
            countDown = if (running) extras.getBoolean(EXTRA_COUNT_DOWN) else previous?.countDown ?: false
            base = if (running) n.`when` else previous?.base ?: n.`when`
            frozen = when {
                running -> 0L
                previous?.running == true -> previous.displayMillis(now)
                else -> previous?.frozenMillis ?: parseClock(extras) ?: 0L
            }
        }
        
        if (running && !countDown && abs(now - base) > MAX_CLOCK_AGE_MS) return

        val appName = previous?.appName ?: try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (_: Exception) {
            null
        }
        val appIcon = previous?.appIcon ?: try {
            AppUtil.drawableToBitmap(AppIconUtil.islandAppIcon(context, sbn.packageName))
        } catch (_: Exception) {
            null
        }
        val glyph = previous?.glyph ?: try {
            n.smallIcon?.loadDrawable(context)?.let { AppUtil.drawableToBitmap(it) }
        } catch (_: Exception) {
            null
        } ?: runCatching { AppIconUtil.monochromeAppIcon(context, sbn.packageName) }.getOrNull()
        val notifActions = n.actions.orEmpty().mapNotNull { a ->
            val title = a.title?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            a.actionIntent?.let { ChronometerAction(title, it) }
        }
        val timers = metricBundles(extras).orEmpty().mapNotNull(::parseMetric).map {
            ChronometerTimer(
                label = it.label?.takeIf { label -> label.isNotBlank() },
                countDown = it.countDown,
                base = it.zeroEpochMillis ?: now,
                running = it.zeroEpochMillis != null,
                frozenMillis = it.pausedMillis ?: 0L,
            )
        }
        tracked[sbn.key] = ChronometerEntry(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            appIcon = appIcon,
            glyph = glyph,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
                ?: metric?.label?.takeIf { it.isNotBlank() }
                ?: custom?.let { customViewTitle(it) }
                ?: context.getString(R.string.island_recording_default).takeIf { recorder || screenRecording },
            countDown = countDown,
            base = base,
            running = running,
            frozenMillis = frozen,
            actions = notifActions.ifEmpty { custom?.let { customViewActions(it) }.orEmpty() },
            contentIntent = n.contentIntent,
            postedAt = sbn.postTime,
            isScreenRecording = screenRecording,
            timers = timers.takeIf { it.size > 1 }.orEmpty(),
            ringing = n.category == Notification.CATEGORY_ALARM && countDown && running && base <= now + RINGING_SLACK_MS,
        )
        publish()
    }

    // Apps like Recorder put their buttons only in a custom RemoteViews layout; inflate it and reuse its click handlers.
    private fun inflateCustom(context: Context, remote: RemoteViews): View? {
        if (Looper.myLooper() != Looper.getMainLooper()) return null
        return runCatching { remote.apply(context, FrameLayout(context)) }.getOrNull()
    }

    private fun findChronometer(v: View): Chronometer? {
        if (v.visibility != View.VISIBLE) return null
        if (v is Chronometer) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findChronometer(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun displayedClockMillis(extras: Bundle): Long? =
        sequenceOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_TITLE_BIG)
            .mapNotNull { extras.getCharSequence(it) }
            .firstNotNullOfOrNull(ClockNotification::durationMillis)

    private fun findClockText(view: View): Long? {
        if (view.visibility != View.VISIBLE) return null
        if (view is TextView) ClockNotification.durationMillis(view.text)?.let { return it }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) findClockText(view.getChildAt(index))?.let { return it }
        }
        return null
    }

    private fun chronometerStarted(c: Chronometer): Boolean? = runCatching {
        Chronometer::class.java.getDeclaredField("mStarted").apply { isAccessible = true }.getBoolean(c)
    }.getOrNull()

    private val RESUME_WORDS = listOf("resume", "continue", "play")

    private fun hasResumeButton(root: View): Boolean {
        val names = ArrayList<String>()
        fun walk(v: View) {
            if (v !== root && v.isClickable && v.visibility == View.VISIBLE && v.id != View.NO_ID) {
                runCatching { v.resources.getResourceEntryName(v.id) }.getOrNull()?.let { names += it.lowercase() }
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        val labels = customViewActions(root).map { it.title.lowercase() }
        val resume = names.any { n -> RESUME_WORDS.any { n.contains(it) } } || labels.any { l -> RESUME_WORDS.any { l.contains(it) } }
        val pause = names.any { it.contains("pause") } || labels.any { it.contains("pause") }
        return resume && !pause
    }

    private fun customViewTitle(root: View): String? {
        var fallback: String? = null
        fun walk(v: View): String? {
            if (v is TextView && v !is Chronometer && v.visibility == View.VISIBLE && !v.isClickable) {
                val text = v.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
                if (text != null) {
                    val entry = if (v.id != View.NO_ID) runCatching { v.resources.getResourceEntryName(v.id) }.getOrNull()?.lowercase() else null
                    if (entry == "state" || entry == "title") return text
                    if (fallback == null) fallback = text
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))?.let { return it }
            }
            return null
        }
        return walk(root) ?: fallback
    }

    private fun customViewActions(root: View): List<ChronometerAction> {
        val found = ArrayList<ChronometerAction>()
        fun walk(v: View) {
            if (v !== root && v.isClickable && v.hasOnClickListeners() && v.visibility == View.VISIBLE) {
                val label = v.contentDescription?.toString()?.takeIf { it.isNotBlank() }
                    ?: (v as? TextView)?.text?.toString()?.takeIf { it.isNotBlank() }
                if (label != null) found += ChronometerAction(label, null) { v.performClick() }
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        return found.distinctBy { it.title }
    }

    @Synchronized
    fun onRemoved(key: String) = remove(key)

    @Synchronized
    fun clear() {
        if (tracked.isEmpty()) return
        tracked.clear()
        publish()
    }

    private fun remove(key: String) {
        if (tracked.remove(key) != null) publish()
    }

    private fun publish() {
        _entries.value = tracked.values.toList()
    }

    
    private val CLOCK_PATTERN = Regex("""(\p{Nd}{1,2})[:\uFF1A\u0589\u2236](\p{Nd}{2})(?:[:\uFF1A\u0589\u2236](\p{Nd}{2}))?""")

    private fun parseClock(extras: Bundle): Long? {
        val text = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_TITLE),
        ).joinToString(" ")
        return parseClockText(text)
    }

    private fun parseClockText(text: CharSequence?): Long? {
        if (text.isNullOrBlank()) return null
        val match = CLOCK_PATTERN.find(text) ?: return null
        val (a, b, c) = match.destructured
        val seconds = if (c.isNotEmpty()) number(a) * 3600 + number(b) * 60 + number(c) else number(a) * 60 + number(b)
        return seconds * 1000L
    }

    private fun number(digits: String): Long = digits.fold(0L) { acc, ch -> acc * 10 + Character.digit(ch, 10) }
}
