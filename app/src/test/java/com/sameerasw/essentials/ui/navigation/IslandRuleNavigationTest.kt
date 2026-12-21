package com.sameerasw.essentials.ui.navigation

import com.sameerasw.essentials.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IslandRuleNavigationTest {
    @Test
    fun editorPreservesTheRuleListInBothNavigationLayouts() {
        for (twoPane in listOf(false, true)) {
            val navigation = AppNavigationViewModel().apply { isTwoPane = twoPane }
            val list = AppRoute.FeatureSettings(ISLAND_BEHAVIOR_FEATURE_ID, "island_display_rules")
            val editor = AppRoute.IslandRuleEditor()
            navigation.backStack.add(list)
            navigation.navigate(editor)
            assertEquals(listOf(AppRoute.Home, list, editor), navigation.backStack.toList())
            assertNull(Destinations.linkTarget(editor))
            navigation.pop()
            assertEquals(listOf(AppRoute.Home, list), navigation.backStack.toList())
        }
    }
}
