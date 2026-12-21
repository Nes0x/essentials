package com.sameerasw.essentials.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DismissedGroupSummariesTest {
    private val child = NativeNotificationGroup("pepper-post", "0|pepper|g:deals", summary = false)
    private val header = NativeNotificationGroup("pepper-header", child.group, summary = true, payload = listOf("Pepper", "2 powiadomienia"))

    @Test
    fun dismissingChildKeepsItsUpdatedCountHeaderOutOfPanel() {
        val groups = DismissedGroupSummaries()
        assertFalse(groups.isSuppressed(header))
        assertEquals(listOf(header.key), groups.remember(listOf(child), listOf(child, header)))
        assertTrue(groups.isSuppressed(header.copy()))
        assertTrue(groups.isSuppressed(header.copy(payload = listOf("Pepper", "1 powiadomienie"))))
        assertTrue(groups.isSuppressed(header.copy(payload = listOf("Pepper", "1 notification"))))
        assertFalse(groups.isSuppressed(child.copy(key = "new-deal")))
    }

    @Test
    fun onlyObservedHeadersOfTheDismissedNativeGroupAreAffected() {
        val groups = DismissedGroupSummaries()
        val workProfileHeader = header.copy(key = "work-header", group = "10|pepper|g:deals")
        val unrelatedHeader = header.copy(key = "other", group = "0|pepper|g:subscriptions")
        val standaloneHeader = header.copy(key = "standalone")
        val sibling = child.copy(key = "sibling")
        assertEquals(listOf(header.key), groups.remember(
            listOf(child), listOf(child, sibling, header, workProfileHeader, unrelatedHeader),
        ))
        assertTrue(groups.isSuppressed(header))
        assertFalse(groups.isSuppressed(workProfileHeader))
        assertFalse(groups.isSuppressed(unrelatedHeader))
        assertFalse(groups.isSuppressed(standaloneHeader))
        assertFalse(groups.isSuppressed(sibling))
    }

    @Test
    fun removingTheHeaderLetsANewNativeLifecycleUseTheSameKey() {
        val groups = DismissedGroupSummaries()
        groups.remember(listOf(child), listOf(header))
        assertFalse(groups.isSuppressed(header.copy(group = "another-group")))
        groups.forget(header.key)
        assertFalse(groups.isSuppressed(header))
    }

    @Test
    fun meaningfulNewSummaryContentIsVisibleWithTheSameNativeKey() {
        val groups = DismissedGroupSummaries()
        groups.remember(listOf(child), listOf(header))
        assertFalse(groups.isSuppressed(header.copy(payload = listOf("Pepper", "New deal: headphones"))))
        assertFalse(groups.isSuppressed(header.copy(payload = listOf("Pepper", "1 notification", "A seller replied"))))
        groups.clear()
        assertFalse(groups.isSuppressed(header))
    }

    @Test
    fun undoOrADirectSummaryDismissalDoesNotSuppressAnUnrelatedRow() {
        val groups = DismissedGroupSummaries()
        // The panel does not call remember while dismissal is held for undo.
        assertEquals(emptyList<String>(), groups.remember(emptyList(), listOf(child, header)))
        assertEquals(emptyList<String>(), groups.remember(listOf(header), listOf(header, child)))
        assertFalse(groups.isSuppressed(header))
    }
}
