package com.sameerasw.essentials.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusBarIconBlacklistPolicyTest {
    @Test
    fun imsManufacturerSupportIsMotorolaOnly() {
        assertTrue(StatusBarIconBlacklistPolicy.isMotorolaManufacturer("motorola"))
        assertTrue(StatusBarIconBlacklistPolicy.isMotorolaManufacturer("Motorola"))
        assertFalse(StatusBarIconBlacklistPolicy.isMotorolaManufacturer("Google"))
        assertFalse(StatusBarIconBlacklistPolicy.isMotorolaManufacturer("Samsung"))
    }

    @Test
    fun imsManufacturerSupportRejectsMissingManufacturer() {
        assertFalse(StatusBarIconBlacklistPolicy.isMotorolaManufacturer(null))
        assertFalse(StatusBarIconBlacklistPolicy.isMotorolaManufacturer(""))
    }

    private val managedNames = setOf("wifi", "volte", "middle_clock_position")

    @Test
    fun updatingManagedIconsPreservesExternalEntriesIncludingUnmanagedIms() {
        assertEquals(
            "ims,systemui_tuner_entry,volte",
            StatusBarIconBlacklistPolicy.reconcile(
                currentBlacklist = "wifi,ims,systemui_tuner_entry",
                managedNames = managedNames,
                desiredNames = setOf("volte"),
            ),
        )
    }

    @Test
    fun resetRemovesOnlyManagedNamesAndKeepsExternalEntriesInOrder() {
        assertEquals(
            "ims,external_one,external_two",
            StatusBarIconBlacklistPolicy.reconcile(
                currentBlacklist = "wifi,ims,external_one,middle_clock_position,external_two",
                managedNames = managedNames,
                desiredNames = emptySet(),
            ),
        )
    }

    @Test
    fun optionalMotorolaImsManagementCanAddOrRemoveOnlyItsOwnKey() {
        val managedWithIms = managedNames + "ims"

        assertEquals(
            "external,ims,volte",
            StatusBarIconBlacklistPolicy.reconcile(
                currentBlacklist = "external",
                managedNames = managedWithIms,
                desiredNames = setOf("ims", "volte"),
            ),
        )
        assertEquals(
            "external",
            StatusBarIconBlacklistPolicy.reconcile(
                currentBlacklist = "external,ims,volte",
                managedNames = managedWithIms,
                desiredNames = emptySet(),
            ),
        )
        assertTrue("ims" in managedWithIms)
        assertFalse("ims" in managedNames)
    }

    @Test
    fun motorolaImsVisibilityOverridesExternalStateOnlyWhileControlIsEnabled() {
        assertFalse(
            StatusBarIconBlacklistPolicy.shouldHideMotorolaIms(
                iconControlEnabled = true,
                hideRequested = false,
                wasPresentBeforeEssentials = true,
                hideOverride = false,
            ),
        )
        assertFalse(
            StatusBarIconBlacklistPolicy.shouldHideMotorolaIms(
                iconControlEnabled = true,
                hideRequested = false,
                wasPresentBeforeEssentials = false,
                hideOverride = false,
            ),
        )
        assertTrue(
            StatusBarIconBlacklistPolicy.shouldHideMotorolaIms(
                iconControlEnabled = false,
                hideRequested = true,
                wasPresentBeforeEssentials = true,
            ),
        )
        assertFalse(
            StatusBarIconBlacklistPolicy.shouldHideMotorolaIms(
                iconControlEnabled = false,
                hideRequested = true,
                wasPresentBeforeEssentials = false,
            ),
        )
        assertTrue(
            StatusBarIconBlacklistPolicy.shouldHideMotorolaIms(
                iconControlEnabled = true,
                hideRequested = true,
                wasPresentBeforeEssentials = false,
            ),
        )
    }
}
