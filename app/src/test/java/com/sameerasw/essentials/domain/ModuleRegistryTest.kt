package com.sameerasw.essentials.domain

import org.junit.Assert.*
import org.junit.Test

class ModuleRegistryTest {
    @Test fun parentPausePreservesChildExclusions() {
        val saved = setOf(ModuleRegistry.POCKET, "future")
        val paused = ModuleRegistry.change(saved, setOf("Display"), false)
        assertTrue(ModuleRegistry.POCKET in ModuleRegistry.unavailable(setOf("Display")))
        assertEquals(saved, ModuleRegistry.change(paused, setOf("Display"), true))
        assertEquals(setOf("future"), ModuleRegistry.change(paused, setOf(ModuleRegistry.POCKET), true))
    }

    @Test fun categoriesPreserveIndividualChoicesAndProfilesKeepUnknownIds() {
        val category = ModuleRegistry.categoryKey(ModuleRegistry.features.getValue(ModuleRegistry.CALENDAR).category)!!
        val saved = setOf(ModuleRegistry.CALENDAR, "future")
        val paused = ModuleRegistry.change(saved, setOf(category), false)
        assertTrue(ModuleRegistry.WATCH in ModuleRegistry.unavailable(paused))
        assertEquals(saved, ModuleRegistry.change(paused, setOf(category), true))
        assertEquals(setOf("future"), ModuleRegistry.change(paused, setOf(ModuleRegistry.CALENDAR), true))
        assertEquals(setOf("future"), ModuleRegistry.profile(paused, emptySet()))
        assertTrue(ModuleRegistry.features.values.all { ModuleRegistry.categoryKey(it.category) != null })
    }

    @Test fun runtimeIdsMatchCatalog() {
        assertTrue(ModuleRegistry.features.keys.containsAll(ModuleRegistry.managed))
        assertTrue(ModuleRegistry.CALENDAR in ModuleRegistry.unavailable(setOf("Watch")))
        assertTrue(ModuleRegistry.unavailable(emptySet()).isEmpty())
    }

    @Test fun catalogListsEachFeatureOnceAfterItsLocalParent() {
        val rows = ModuleRegistry.groups.values.flatten()
        assertEquals(ModuleRegistry.features.keys - "Freeze", rows.map { it.id }.toSet())
        assertEquals(rows.size, rows.distinctBy { it.id }.size)
        ModuleRegistry.groups.forEach { (category, group) ->
            group.forEachIndexed { index, row ->
                val feature = ModuleRegistry.features.getValue(row.id)
                assertEquals(category, feature.category)
                val parent = feature.parentFeatureId ?: feature.searchTargetFeatureId
                if (parent != null && ModuleRegistry.features[parent]?.category == category) {
                    val previous = group.take(index).last { it.id == parent }
                    assertEquals(previous.depth + 1, row.depth)
                }
            }
        }
    }

    @Test fun restoringChildAcrossCategoriesExplainsAndClearsAllBlocks() {
        val child = ModuleRegistry.features.values.first { it.parentFeatureId == "Navigation" }
        val parent = ModuleRegistry.features.getValue("Input")
        val key = ModuleRegistry.categoryKey(parent.category)!!
        val saved = setOf("future", child.id, "Input", key, ModuleRegistry.WIFI)
        assertEquals(setOf(parent.title, parent.category), ModuleRegistry.blockedBy(child.id, saved).toSet())
        val next = ModuleRegistry.change(saved, setOf(child.id), true)
        assertEquals(setOf("future", ModuleRegistry.WIFI), next)
        val impact = ModuleRegistry.impact(saved, next)
        assertTrue(impact.restored.containsAll(setOf("Input", "Navigation", child.id)))
        assertTrue(impact.removed.isEmpty())
    }

    @Test fun redundantCategoryExclusionChangesChoiceWithoutPausingAgain() {
        val category = ModuleRegistry.features.getValue(ModuleRegistry.WATCH).category
        val ids = ModuleRegistry.groups.getValue(category).map { it.id }.toSet()
        val key = ModuleRegistry.categoryKey(category)!!
        val next = ModuleRegistry.change(ids, setOf(key), false)
        assertTrue(key in next)
        assertTrue(ModuleRegistry.impact(ids, next).removed.isEmpty())
        assertEquals(ids, ModuleRegistry.change(next, setOf(key), true))
    }

    @Test fun phoneProfileOnlyPausesNewlyUnavailableServices() {
        val saved = setOf("future", ModuleRegistry.CALENDAR, ModuleRegistry.POCKET)
        val next = ModuleRegistry.profile(saved, setOf(ModuleRegistry.WATCH))
        val impact = ModuleRegistry.impact(saved, next)
        assertEquals(setOf("future", ModuleRegistry.WATCH), next)
        assertEquals(
            setOf(ModuleRegistry.WATCH, ModuleRegistry.NOTIFICATIONS, ModuleRegistry.CALLS,
                ModuleRegistry.WATCH_SOUND, ModuleRegistry.WATCH_TRAVEL),
            impact.paused,
        )
        assertEquals(setOf(ModuleRegistry.POCKET), impact.restored)
        assertFalse("Freeze" in impact.removed)
    }

    @Test fun restoringOneWatchServiceKeepsIndependentExclusionsAndFutureIds() {
        val saved = setOf("future", ModuleRegistry.CALLS, ModuleRegistry.CALENDAR)
        val hidden = ModuleRegistry.change(saved, setOf(ModuleRegistry.WATCH), false)
        val next = ModuleRegistry.change(hidden, setOf(ModuleRegistry.NOTIFICATIONS), true)
        assertEquals(saved, next)
        assertEquals(
            setOf(ModuleRegistry.NOTIFICATIONS, ModuleRegistry.WATCH, ModuleRegistry.WATCH_SOUND, ModuleRegistry.WATCH_TRAVEL),
            ModuleRegistry.impact(hidden, next).restored.intersect(ModuleRegistry.managed),
        )
        assertTrue(ModuleRegistry.impact(hidden, next).paused.isEmpty())
    }

    @Test fun lightProfilePausesAllManagedFeaturesAndKeepsUnknownSelections() {
        val future = setOf("future", "@future")
        val light = ModuleRegistry.profile(future, ModuleRegistry.managed)
        assertEquals(ModuleRegistry.managed, ModuleRegistry.impact(future, light).paused)
        assertEquals(future, ModuleRegistry.profile(light, emptySet()))
        assertFalse("Freeze" in ModuleRegistry.unavailable(light))
    }

    @Test fun menuLabelsAgreeWithRealImpactForEveryFeature() {
        ModuleRegistry.features.keys.forEach { id ->
            val impact = ModuleRegistry.impact(emptySet(), setOf(id))
            assertEquals(id, impact.paused.isNotEmpty(), id in ModuleRegistry.affectsBackground)
            assertTrue(impact.paused.all { ModuleRegistry.effects.getValue(it) != 0 })
        }
    }

    @Test fun screenshotPauseIsIndependentOfOtherTools() {
        val off = setOf(ModuleRegistry.SCREENSHOTS)
        assertEquals(off, ModuleRegistry.impact(emptySet(), off).paused)
        assertEquals(off, ModuleRegistry.impact(off, emptySet()).restored)
        assertTrue(ModuleRegistry.impact(off, off).paused.isEmpty())
    }

    @Test fun reorderKeepsHiddenAndUnknownPinsInTheirOriginalSlots() {
        val saved = listOf("Display", "future", ModuleRegistry.CALENDAR, "Input")
        val visible = saved.filter { it in ModuleRegistry.features && it !in ModuleRegistry.unavailable(setOf(ModuleRegistry.WATCH)) }
        assertEquals(listOf("Input", "future", ModuleRegistry.CALENDAR, "Display"), ModuleRegistry.reorderPins(saved, visible.reversed()))
        assertEquals(saved, ModuleRegistry.reorderPins(saved, emptyList()))
    }
}
