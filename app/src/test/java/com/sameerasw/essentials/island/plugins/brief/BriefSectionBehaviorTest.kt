package com.sameerasw.essentials.island.plugins.brief

import org.junit.Assert.*
import org.junit.Test

class BriefSectionBehaviorTest {
    @Test fun chosenListIsUsedWhenBothListsExistAndFallbackWorksWhenEmpty() {
        assertTrue(briefHiddenListOpen(true, true, true))
        assertFalse(briefHiddenListOpen(false, true, true))
        assertFalse(briefHiddenListOpen(true, false, true))
        assertTrue(briefHiddenListOpen(false, true, false))
        assertFalse(briefHiddenListOpen(false, false, false))
    }

    @Test fun togglingDuringReorderMovesSectionAcrossTheHideLine() {
        val line = "hide"
        val initial = listOf(BriefSections.BATTERY, BriefSections.LIVE, line, BriefSections.CALENDAR)
        val hidden = BriefSections.withDraftVisibility(initial, BriefSections.LIVE, false, line, emptySet())
        assertEquals(listOf(BriefSections.BATTERY, line, BriefSections.LIVE, BriefSections.CALENDAR), hidden)
        val shown = BriefSections.withDraftVisibility(hidden, BriefSections.CALENDAR, true, line, emptySet())
        assertEquals(listOf(BriefSections.BATTERY, BriefSections.CALENDAR, line, BriefSections.LIVE), shown)
        assertEquals(setOf(BriefSections.LIVE, "temporarily-unavailable"), BriefSections.committedHidden(
            setOf(BriefSections.CALENDAR, "temporarily-unavailable"), shown, line,
        ))
    }

    @Test fun squareSectionsStillStayTogetherWhenShowingOne() {
        val line = "hide"
        val provider = "provider:example"
        val initial = listOf(BriefSections.LIVE, BriefSections.BATTERY, line, provider)
        val shown = BriefSections.withDraftVisibility(initial, provider, true, line, setOf(BriefSections.LIVE, provider))
        assertEquals(listOf(BriefSections.LIVE, provider, BriefSections.BATTERY, line), shown)
    }
}
