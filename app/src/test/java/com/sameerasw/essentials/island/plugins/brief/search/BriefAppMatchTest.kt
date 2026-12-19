package com.sameerasw.essentials.island.plugins.brief.search

import org.junit.Assert.assertEquals
import org.junit.Test

class BriefAppMatchTest {
    private val labels = listOf("Chrome", "Google Settings", "Messages", "Settings", "Sesame", "Phone")

    @Test
    fun ranksPrefixThenWordThenContainsAndCapsAtThree() {
        assertEquals(listOf(3, 4, 1), matchApps(labels, "se"))
        assertEquals(listOf(2, 0, 4), matchApps(labels, "ME"))
        assertEquals(emptyList<Int>(), matchApps(labels, "  "))
        assertEquals(listOf(5), matchApps(labels, "pho"))
    }

    @Test
    fun trimsInputAndTreatsPunctuationAsAWordBoundary() {
        val apps = listOf("Daily-Notes", "Notepad", "Project.Notes", "Denotes")
        assertEquals(listOf(1, 0), matchApps(apps, "  NoT  ", limit = 2))
        assertEquals(listOf(1, 0, 2, 3), matchApps(apps, "not", limit = 4))
        assertEquals(emptyList<Int>(), matchApps(apps, "not", limit = 0))
    }

    @Test
    fun keepsAppsWithIdenticalLabelsSeparate() {
        val apps = listOf("Notes", "Notes", "Daily.Notes", "Denotes")
        assertEquals(listOf(0, 1, 2), matchApps(apps, "notes"))
    }

    @Test
    fun returnsNoResultsForAnEmptyAppList() {
        assertEquals(emptyList<Int>(), matchApps(emptyList(), "notes"))
    }
}
