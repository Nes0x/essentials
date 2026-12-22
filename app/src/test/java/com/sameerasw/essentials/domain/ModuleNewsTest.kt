package com.sameerasw.essentials.domain

import org.junit.Assert.*
import org.junit.Test

class ModuleNewsTest {
    @Test fun skippedUpdatesRemainUnreadAndAcknowledgementPreservesUnknownIds() {
        val old = ModuleNews.entries.first()
        val latest = ModuleNews.entries.last()
        val read = setOf("future-entry")
        assertEquals(ModuleNews.entries, ModuleNews.unread(read))
        val next = ModuleNews.acknowledge(read, listOf(old))
        assertEquals(read + old.id, next)
        assertTrue(latest in ModuleNews.unread(next))
        assertFalse(old in ModuleNews.unread(next))
        assertTrue(ModuleNews.unread(ModuleNews.acknowledge(next, ModuleNews.entries)).isEmpty())
    }

    @Test fun newEntryForSameFeatureDoesNotReuseAcknowledgement() {
        val old = ModuleNews.entries.first()
        val next = old.copy(id = "next-change")
        assertEquals(listOf(next), ModuleNews.unread(setOf(old.id), listOf(old, next)))
    }

    @Test fun newsUsesEffectiveAvailabilityWithoutChangingExclusions() {
        val saved = setOf(ModuleRegistry.WATCH, "future")
        val tabs = setOf(DIYTabs.DIY)
        val hidden = ModuleRegistry.unavailable(saved)
        val calendar = ModuleNews.entries.first { it.featureId == ModuleRegistry.CALENDAR }
        val diy = ModuleNews.entries.first { it.tab == DIYTabs.DIY }
        assertTrue(calendar.isUnavailable(hidden, tabs))
        assertTrue(diy.isUnavailable(hidden, tabs))
        assertFalse(calendar.isUnavailable(emptySet(), tabs))
        ModuleNews.acknowledge(emptySet(), listOf(calendar, diy))
        assertEquals(setOf(ModuleRegistry.WATCH, "future"), saved)
        assertEquals(setOf(DIYTabs.DIY), tabs)
    }

    @Test fun beta4NewsIsUnreadWithoutResettingAcknowledgement() {
        val (beta, other) = ModuleNews.entries.partition { it.id.startsWith("beta4-") }
        val read = ModuleNews.acknowledge(emptySet(), other)
        assertEquals(3, beta.size)
        assertEquals(beta, ModuleNews.unread(read))
    }

    @Test fun onlyNewModuleChangesRemainAfterUpgradingFrom231() {
        val (current, previous) = ModuleNews.entries.partition { it.id.startsWith("23.2-") }
        val read = ModuleNews.acknowledge(emptySet(), previous)
        assertEquals(current, ModuleNews.unread(read))
        assertEquals(6, current.count { it.source == ModuleNewsSource.FORK })
        assertEquals(2, current.count { it.source == ModuleNewsSource.UPSTREAM })
        assertEquals(6, current.map { it.featureId }.distinct().size)
        assertTrue(current.any { it.id == "23.2-active-notifications" })
        assertTrue(current.any { it.id == "23.2-playback-indicator" })
        assertTrue(current.any { it.id == "23.2-display-defaults" })
        assertTrue(current.any { it.id == "23.2-daily-overview" })
    }

    @Test fun version231ModuleNewsKeepsItsAttribution() {
        val (current, previous) = ModuleNews.entries.partition { it.id.startsWith("23.1-") }
        val read = ModuleNews.acknowledge(emptySet(), previous)
        assertEquals(current, ModuleNews.unread(read))
        assertEquals(1, current.count { it.source == ModuleNewsSource.FORK })
        assertEquals(3, current.count { it.source == ModuleNewsSource.UPSTREAM })
    }

    @Test fun catalogUsesUniqueIdsAndValidTargets() {
        assertEquals(ModuleNews.entries.size, ModuleNews.entries.map { it.id }.distinct().size)
        ModuleNews.entries.forEach {
            assertTrue(it.featureId?.let { id -> id in ModuleRegistry.features } ?: (it.tab in DIYTabs.MOVABLE))
        }
    }

    @Test fun stableUpdatesRemainUnreadAndKeepTheirSourceAfterBetaWasRead() {
        val (stable, older) = ModuleNews.entries.partition { it.id.startsWith("23-") }
        assertEquals(4, stable.size)
        assertEquals(stable, ModuleNews.unread(ModuleNews.acknowledge(emptySet(), older)))
        assertEquals(2, stable.count { it.source == ModuleNewsSource.FORK })
        assertEquals(2, stable.count { it.source == ModuleNewsSource.UPSTREAM })
        assertTrue(ModuleNews.entries.filter { it.id.startsWith("beta4-") }.all { it.source == ModuleNewsSource.UPSTREAM })
    }
}
