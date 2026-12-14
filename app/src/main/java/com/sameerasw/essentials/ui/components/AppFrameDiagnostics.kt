package com.sameerasw.essentials.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.FrameMetrics
import android.view.View
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R

/** A bounded, user-started sample of this activity window. Main-thread session
 * lifecycle, background metric delivery, no persistent monitoring or telemetry.
 */
private object AppFrameDiagnostics {
    data class State(val running: Boolean = false, val report: FrameTimingReport? = null, val error: Boolean = false)
    var state by mutableStateOf(State())
        private set
    private val main = Handler(Looper.getMainLooper())
    private var session: Session? = null

    private class Session(val window: Window) {
        val samples = FrameTimingSamples()
        var finished = false
        val worker = HandlerThread("EssentialsFrameMetrics").apply { start() }
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
            synchronized(samples) {
                if (!finished) {
                    val deadline = if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.DEADLINE) else -1L
                    samples.record(metrics.getMetric(FrameMetrics.TOTAL_DURATION), deadline, dropped)
                }
            }
        }
        val timeout = Runnable { if (session === this) stop() }
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                if (session === this@Session) stop()
            }
        }
    }

    fun start(window: Window?) {
        if (session != null) return
        if (window == null || !window.decorView.isAttachedToWindow || !window.decorView.isHardwareAccelerated) {
            state = State(error = true)
            return
        }
        val next = Session(window)
        session = next
        val attached = runCatching {
            window.addOnFrameMetricsAvailableListener(next.listener, Handler(next.worker.looper))
            window.decorView.addOnAttachStateChangeListener(next.attachListener)
            true
        }.getOrDefault(false)
        if (!attached) {
            stop()
            state = State(error = true)
            return
        }
        state = State(running = true)
        main.postDelayed(next.timeout, 10_000L)
    }

    fun stop() {
        val active = session ?: return
        session = null
        main.removeCallbacks(active.timeout)
        active.window.decorView.removeOnAttachStateChangeListener(active.attachListener)
        runCatching { active.window.removeOnFrameMetricsAvailableListener(active.listener) }
        val report = synchronized(active.samples) {
            active.finished = true
            active.samples.report()
        }
        active.worker.quitSafely()
        state = State(report = report)
    }
}

private fun Context.activityWindow(): Window? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current.window
        val base = current.baseContext
        if (base === current) break
        current = base
    }
    return (current as? Activity)?.window
}

@Composable
internal fun VisualDiagnosticsCard(modifier: Modifier = Modifier) {
    val view = LocalView.current
    val state = AppFrameDiagnostics.state
    Column(
        modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
            .padding(12.dp),
    ) {
        Text(stringResource(R.string.label_visual_diagnostics), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.desc_visual_diagnostics), style = MaterialTheme.typography.bodySmall)
        if (state.error) Text(stringResource(R.string.visual_diagnostics_error))
        if (state.running) Text(stringResource(R.string.visual_diagnostics_running))
        state.report?.let { report ->
            if (report.frames == 0) {
                Text(stringResource(R.string.visual_diagnostics_empty))
            } else {
                Text(stringResource(R.string.visual_diagnostics_report, report.frames, report.medianMs, report.p95Ms))
                Text(if (report.measuredDeadlines > 0) {
                    stringResource(R.string.visual_diagnostics_deadlines, report.missedDeadlines, report.measuredDeadlines)
                } else stringResource(R.string.visual_diagnostics_no_deadlines))
            }
            if (report.omitted > 0) Text(stringResource(R.string.visual_diagnostics_omitted, report.omitted))
        }
        TextButton(
            onClick = {
                if (state.running) AppFrameDiagnostics.stop() else AppFrameDiagnostics.start(view.context.activityWindow())
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state.running) R.string.visual_diagnostics_stop else R.string.visual_diagnostics_start))
        }
    }
}
