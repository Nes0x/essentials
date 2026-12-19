package com.sameerasw.essentials.domain

import com.sameerasw.essentials.domain.model.UpdateInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhatsNewReleaseNotesTest {
    @Test fun onlyInstalledForkBuildShowsItsReleaseNotes() {
        val installed = UpdateInfo("23.0-build.180", "Notes for this build", "")
        assertEquals("Notes for this build", installed.releaseNotesForInstalledBuild("23.0", 180))
        assertNull(installed.releaseNotesForInstalledBuild("23.0", 181))
        assertNull(installed.releaseNotesForInstalledBuild("22.1", 180))
        assertNull(installed.releaseNotesForInstalledBuild("23.0", 0))
        assertNull(installed.copy(releaseNotes = "").releaseNotesForInstalledBuild("23.0", 180))
    }
}
