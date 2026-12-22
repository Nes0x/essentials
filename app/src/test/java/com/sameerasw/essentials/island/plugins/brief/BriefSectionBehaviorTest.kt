package com.sameerasw.essentials.island.plugins.brief

import org.junit.Assert.*
import org.junit.Test

class BriefSectionBehaviorTest {
    @Test fun newControlsDefaultToExistingVisibleContentAndEachSwitchIsIndependent() {
        val defaults = BriefContentVisibility()
        assertTrue(BriefPart.entries.all(defaults::shows))
        val changed = defaults.with(BriefPart.CLOCK, false)
            .with(BriefPart.LIVE_TIMER, false)
            .with(BriefPart.NOTIFICATIONS, false)
        assertFalse(changed.shows(BriefPart.CLOCK))
        assertTrue(changed.shows(BriefPart.DATE))
        assertFalse(changed.showsLive("timer:123"))
        assertTrue(changed.showsLive("navigation"))
        assertTrue(changed.showsLive("future_source"))
        assertFalse(changed.bothListsEnabled())
        assertTrue(changed.shows(BriefPart.HIDDEN_ITEMS))
        assertFalse(changed.with(BriefPart.HIDDEN_ITEMS, false).shows(BriefPart.HIDDEN_ITEMS))
    }

    @Test fun mediaIsAddedAtEndOfLegacySectionOrderAndCanBeMovedOrHidden() {
        val legacy = listOf(BriefSections.BATTERY, BriefSections.LIVE, BriefSections.CALENDAR)
        assertEquals(legacy + BriefSections.MEDIA, BriefSections.ordered(legacy, emptyList()))
        val reordered = listOf(BriefSections.MEDIA) + legacy
        assertEquals(reordered, BriefSections.ordered(reordered, emptyList()))
        assertFalse(BriefSections.MEDIA in BriefSections.ordered(reordered, emptyList()).filterNot {
            it in BriefSections.hidden(setOf(BriefSections.MEDIA), emptyList())
        })
    }

    @Test fun unavailableProviderKeepsItsSavedRelativePosition() {
        val prior = listOf(BriefSections.BATTERY, "provider:missing", BriefSections.LIVE)
        val edited = listOf(BriefSections.MEDIA, BriefSections.BATTERY, BriefSections.LIVE)
        assertEquals(listOf(BriefSections.MEDIA, BriefSections.BATTERY, "provider:missing", BriefSections.LIVE),
            BriefSections.preserveUnavailableOrder(prior, edited))
    }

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
