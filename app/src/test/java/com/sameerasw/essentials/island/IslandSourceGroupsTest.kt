package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.ui.features.display.IslandSourceGroup
import com.sameerasw.essentials.ui.features.display.IslandSourceGroups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class IslandSourceGroupsTest {
    @Test fun allBuiltInSourcesAppearExactlyOnceAndCallsStayVisible() {
        val order = IslandPriorityEntries.defaultOrder
        val entries = IslandSourceGroups.visible(order, emptySet()).flatMap { it.second }
        assertEquals(order.size + 1, entries.size)
        assertEquals((order + "calls").toSet(), entries.toSet())
        assertFalse(IslandPriorityEntries.all.any { IslandSourceGroups.group(it.id) == IslandSourceGroup.EXTERNAL })
    }

    @Test fun hiddenEntriesStayHiddenAndProvidersHaveTheirOwnGroup() {
        val provider = IslandPriorityEntries.providerId("example.provider")
        val grouped = IslandSourceGroups.visible(listOf("time", provider, "media"), setOf("time"))
        assertEquals(listOf("calls", "media", provider), grouped.flatMap { it.second })
        assertEquals(IslandSourceGroup.EXTERNAL, grouped.last().first)
    }

    @Test fun visualGroupingDoesNotModifySavedPriorityOrder() {
        val order = listOf("battery", "timer", "time", "media", "notifications")
        val original = order.toList()
        val groups = IslandSourceGroups.visible(order, emptySet()).toMap()
        assertEquals(listOf("timer", "time"), groups.getValue(IslandSourceGroup.DAILY))
        assertEquals(original, order)
        assertEquals(listOf("battery", "timer", "media", "notifications", IslandPriorityEntries.HIDE_LINE, "time"),
            IslandSourceGroups.priorityDraft(order, setOf("time")))
    }
}
