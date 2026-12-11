package com.sameerasw.essentials.utils.chronometer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenRecordingNotificationTest {
    @Test
    fun recognizesScreenRecordingWithoutChronometerExtras() {
        assertTrue(ScreenRecordingNotification.matches(
            "com.android.systemui", "screen_record", null, true, null, null, emptyList(),
        ))
        assertTrue(ScreenRecordingNotification.matches(
            "com.android.systemui", "screen_capture", null, true,
            "Rejestrowanie zawartości ekranu", "Nagrywanie ekranu", listOf("Zatrzymaj"),
        ))
    }

    @Test
    fun ignoresSavedRecordingCastingAndOrdinaryNotifications() {
        assertFalse(ScreenRecordingNotification.matches(
            "com.android.systemui", "screen_record", null, false, "Nagranie zapisane", null, emptyList(),
        ))
        assertFalse(ScreenRecordingNotification.matches(
            "com.android.systemui", "cast", null, true, "Przesyłanie ekranu", null, listOf("Zatrzymaj"),
        ))
        assertFalse(ScreenRecordingNotification.matches(
            "com.android.systemui", "usb", null, true, "Ładowanie przez USB", null, emptyList(),
        ))
        assertFalse(ScreenRecordingNotification.matches(
            "example.unrelated", "screen_record", null, true, "Nagrywanie ekranu", null, listOf("Zatrzymaj"),
        ))
    }
}
