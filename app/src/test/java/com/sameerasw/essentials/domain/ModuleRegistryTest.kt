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

    @Test fun runtimeIdsMatchCatalog() {
        assertTrue(ModuleRegistry.features.keys.containsAll(ModuleRegistry.managed))
        assertTrue(ModuleRegistry.CALENDAR in ModuleRegistry.unavailable(setOf("Watch")))
        assertTrue(ModuleRegistry.unavailable(emptySet()).isEmpty())
    }
}
