package com.sameerasw.essentials.ui.core.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeatureMessageTest {
    @Test
    fun transientStatusDoesNotRepeatAnInlineDescription() {
        for (severity in MessageSeverity.entries) {
            assertNull(featureSupportingText("Shows directions", null, FeatureMessage("Waiting", severity)))
        }
    }

    @Test
    fun helpAndAnIndependentValueCanCoexist() {
        assertEquals("30 seconds", featureSupportingText("30 seconds", "Sets the preview time", null))
        assertEquals("Shows directions", featureSupportingText("Shows directions", null, null))
        assertNull(featureSupportingText("More help ", "More help", null))
    }

    @Test
    fun calendarPermissionWarningDoesNotProduceInlineCopy() {
        val missingAccess = FeatureMessage("Allow Essentials to read the calendar", MessageSeverity.Warning)
        assertNull(featureSupportingText(null, "Shows events", missingAccess))
        assertNull(featureSupportingText("Grant calendar access", "Shows events", missingAccess))
    }
}
