package com.sameerasw.essentials.ui.core.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeatureMessageTest {
    @Test
    fun featureDescriptionRemainsVisibleAlongsideTechnicalMessages() {
        for (severity in MessageSeverity.entries) {
            assertEquals(
                "Shows directions",
                featureSupportingText("Shows directions", null, FeatureMessage("Waiting", severity)),
            )
        }
    }

    @Test
    fun replacementStatusHidesTheDescriptionUntilItClears() {
        val description = "Shows the next turn and distance"
        val statuses = listOf(
            FeatureMessage("Start a route", MessageSeverity.Information, replacesDescription = true),
            FeatureMessage("Grant notification access", MessageSeverity.Warning, replacesDescription = true),
            FeatureMessage("Could not read the source", MessageSeverity.Error, replacesDescription = true),
        )

        for (status in statuses) {
            assertNull(featureSupportingText(description, null, status))
        }
        assertEquals(description, featureSupportingText(description, null, null))
    }

    @Test
    fun independentValueRemainsVisibleAndIdenticalIconTextIsNotRepeated() {
        assertEquals("30 seconds", featureSupportingText("30 seconds", "Uses a system limit", null))
        assertEquals("Shows directions", featureSupportingText("Shows directions", null, null))
        assertNull(featureSupportingText("Uses a system limit ", "Uses a system limit", null))
    }

    @Test
    fun calendarPermissionWarningDoesNotReplaceOrRepeatTheDescription() {
        val missingAccess = FeatureMessage("Grant calendar access", MessageSeverity.Warning)
        assertEquals("Shows events", featureSupportingText("Shows events", null, missingAccess))
        assertNull(featureSupportingText("Grant calendar access ", null, missingAccess))
        assertNull(featureSupportingText(null, null, missingAccess.copy(replacesDescription = true)))
    }
}
