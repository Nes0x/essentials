package com.sameerasw.essentials.ui.core.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeatureMessageTest {
    @Test
    fun transientStatusDoesNotRepeatAnInlineDescription() {
        for (severity in MessageSeverity.entries) {
            assertNull(featureSupportingText("Shows directions", null, FeatureMessage("Waiting", severity), null))
        }
    }

    @Test
    fun helpAndAnIndependentDescriptionCanCoexist() {
        assertEquals("Shows directions", featureSupportingText("Shows directions", "More help", null, null))
        assertEquals("Shows directions", featureSupportingText("Shows directions", null, null, null))
        assertNull(featureSupportingText("More help ", "More help", null, null))
    }

    @Test
    fun requiredPermissionActionStaysVisibleWithAnAnnotation() {
        assertEquals(
            "Grant calendar access",
            featureSupportingText(
                "Shows events",
                null,
                FeatureMessage("Allow Essentials to read the calendar", MessageSeverity.Warning),
                "Grant calendar access",
            ),
        )
    }
}
