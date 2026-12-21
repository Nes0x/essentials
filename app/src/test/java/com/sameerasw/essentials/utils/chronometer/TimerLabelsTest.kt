package com.sameerasw.essentials.utils.chronometer

import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.NotificationActionItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerLabelsTest {
    @Test fun systemLanguageDoesNotSelectTheRecordingTitleOrActions() {
        for (title in listOf("Rejestrowanie zawartości ekranu", "Screen recording", null)) {
            assertEquals(R.string.island_screen_recording, TimerLabels.title(true, false, title))
        }
        for (stop in listOf("ZATRZYMAJ", "Zatrzymaj nagrywanie", "Stop recording", " Stop ")) {
            assertEquals(R.string.action_stop, TimerLabels.recordingAction(stop))
        }
        assertEquals(R.string.island_travel_pause, TimerLabels.recordingAction("Wstrzymaj"))
        assertEquals(R.string.island_travel_resume, TimerLabels.recordingAction("Resume"))
    }

    @Test fun localizesPanelSummaryWithoutChangingActionsOrTiming() {
        val source = ActiveNotificationAlert(
            key = "session",
            packageName = "com.android.systemui",
            title = "Rejestrowanie zawartości ekranu",
            text = "Dotknij, aby zatrzymać nagrywanie.",
            expandedText = "Nagrywanie ekranu\n02:34",
            icon = null,
            contentIntent = null,
            appName = "Interfejs systemu",
            actions = listOf(NotificationActionItem("Zatrzymaj", actionKey = "stop"), NotificationActionItem("OEM")),
        )
        val english = mapOf(
            R.string.island_screen_recording to "Screen recording",
            R.string.island_recording_stop_hint to "Tap to stop recording",
            R.string.island_android_system to "Android system",
            R.string.action_stop to "Stop",
        )
        val result = TimerLabels.recordingAlert(source, english::getValue)
        assertEquals(source.copy(
            title = "Screen recording",
            text = "Tap to stop recording",
            expandedText = "02:34",
            appName = "Android system",
            actions = listOf(source.actions.first().copy(title = "Stop"), source.actions.last()),
        ), result)
    }

    @Test fun externalLabelsArePreservedUnlessTheSessionIsARecording() {
        assertNull(TimerLabels.title(false, true, "Nagrywanie ekranu"))
        assertNull(TimerLabels.title(false, false, "Workout"))
        assertNull(TimerLabels.recordingAction("Add marker"))
        assertEquals(R.string.island_timer_default, TimerLabels.title(false, true, null))
        assertEquals(R.string.island_stopwatch_default, TimerLabels.title(false, false, ""))
    }
}
