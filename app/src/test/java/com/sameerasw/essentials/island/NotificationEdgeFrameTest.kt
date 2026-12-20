package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.service.NotificationEdgeFrame
import com.sameerasw.essentials.island.service.notificationEdgeFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationEdgeFrameTest {
    @Test fun statusBarModeCoversTheMeasuredBarOnTheChosenPartOfTheScreen() {
        assertEquals(NotificationEdgeFrame(540, 96, 0), notificationEdgeFrame(1080, 50, 96, 36, false))
    }

    @Test fun belowBarModeStartsBelowTheInsetAndDoesNotCoverTheBar() {
        assertEquals(NotificationEdgeFrame(1080, 36, 96), notificationEdgeFrame(1080, 100, 96, 36, true))
    }

    @Test fun smallInsetsStillAllowANarrowStripAndOffHasNoWindow() {
        assertEquals(NotificationEdgeFrame(432, 36, 0), notificationEdgeFrame(1080, 40, 0, 36, false))
        assertNull(notificationEdgeFrame(1080, 0, 96, 36, false))
        assertNull(notificationEdgeFrame(0, 50, 96, 36, false))
    }
}
