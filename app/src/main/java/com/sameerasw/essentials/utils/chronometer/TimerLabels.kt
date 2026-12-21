package com.sameerasw.essentials.utils.chronometer

import androidx.annotation.StringRes
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert

/** Resolve recorder UI at display time. External timer names and unknown OEM actions are content. */
internal object TimerLabels {
    @StringRes
    fun title(screenRecording: Boolean, countDown: Boolean, source: String?): Int? = when {
        screenRecording -> R.string.island_screen_recording
        !source.isNullOrBlank() -> null
        countDown -> R.string.island_timer_default
        else -> R.string.island_stopwatch_default
    }

    @StringRes
    fun recordingAction(source: String): Int? = when (source.trim().lowercase()) {
        "stop", "stop recording", "zatrzymaj", "zatrzymaj nagrywanie", "zakończ nagrywanie" -> R.string.action_stop
        "pause", "pause recording", "pauza", "wstrzymaj", "wstrzymaj nagrywanie" -> R.string.island_travel_pause
        "resume", "resume recording", "wznów", "wznów nagrywanie" -> R.string.island_travel_resume
        else -> null
    }

    // Match only the system prompt. Keep elapsed times, OEM details and unknown actions verbatim.
    fun recordingAlert(alert: ActiveNotificationAlert, string: (Int) -> String): ActiveNotificationAlert {
        val title = string(R.string.island_screen_recording)
        fun localize(body: String) = body.lines().mapNotNull { line ->
            when (line.trim().lowercase().trimEnd('.', '…')) {
                "nagrywanie ekranu", "rejestrowanie zawartości ekranu", "screen recording", "recording screen" -> null
                "tap to stop", "tap to stop recording", "dotknij, aby zatrzymać", "dotknij, aby zatrzymać nagrywanie",
                "kliknij, aby zatrzymać", "kliknij, aby zatrzymać nagrywanie" -> string(R.string.island_recording_stop_hint)
                else -> line
            }
        }.joinToString("\n")
        return alert.copy(
            title = title,
            appName = when (alert.packageName) {
                "android", "com.android.systemui" -> string(R.string.island_android_system)
                else -> alert.appName
            },
            text = localize(alert.text),
            expandedText = alert.expandedText?.let(::localize)?.takeIf(String::isNotBlank),
            actions = alert.actions.map { action ->
                recordingAction(action.title)?.let { action.copy(title = string(it)) } ?: action
            },
        )
    }
}
