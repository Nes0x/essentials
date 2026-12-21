package com.sameerasw.essentials.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleNewsGroupsTest {
    @Test fun itemsFromBothSourcesStayTogetherAndUnreadModulesComeFirst() {
        val old = ModuleNewsEntry("old", 0, featureId = ModuleRegistry.BATTERIES)
        val latest = old.copy(id = "latest", source = ModuleNewsSource.UPSTREAM)
        val latestElsewhere = ModuleNewsEntry("other", 0, tab = DIYTabs.DIY)
        val read = setOf(latest.id, latestElsewhere.id)
        val groups = moduleNewsGroups(listOf(old, latest, latestElsewhere), read)

        assertEquals(2, groups.size)
        assertEquals(listOf(latest, old), groups.first().changes)
        assertEquals(old, groups.first().summary(read))
        assertEquals(listOf(old), groups.first().unread(read))
        assertEquals(latestElsewhere, groups.last().summary(read))
    }
}
