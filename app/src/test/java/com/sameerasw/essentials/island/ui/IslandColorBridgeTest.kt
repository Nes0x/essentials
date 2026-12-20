package com.sameerasw.essentials.island.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandColorBridgeTest {
    @Test
    fun providersReceiveNewAccentsWithoutEnablingTheStatusGlanceBridge() {
        val wasEnabled = IslandColorBridge.enabled
        val oldAccent = IslandColorBridge.providerAccent.value
        val oldGlance = IslandColorBridge.color
        try {
            IslandColorBridge.enabled = false
            val automatic = 0xFFA8D5B8.toInt()
            val manual = 0xFF9988DD.toInt()
            IslandColorBridge.publishProviderAccent(automatic)
            assertEquals(automatic, IslandColorBridge.providerAccent.value)
            IslandColorBridge.publishProviderAccent(manual)
            assertEquals(manual, IslandColorBridge.providerAccent.value)
            assertEquals(oldGlance, IslandColorBridge.color)
        } finally {
            IslandColorBridge.publishProviderAccent(oldAccent)
            IslandColorBridge.enabled = wasEnabled
        }
    }
}
