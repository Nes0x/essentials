package com.sameerasw.essentials.mediachip

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PlaybackBannerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bannerShowsOnlyTrackMetadataAndReactsToCapabilityChanges() {
        val model = mutableStateOf(IndicatorContent(
            TrackIdentity("example.player", "Overture", "Quartet"), IndicatorArt(null, Color.Cyan), null, null,
        ))
        var count = 0
        compose.setContent { MaterialTheme { PlaybackBanner(model.value) } }
        compose.onNodeWithText("Overture").assertExists()
        compose.onNodeWithText("Quartet").assertExists()
        compose.onNodeWithText("example.player", substring = true).assertDoesNotExist()
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
        compose.runOnIdle { model.value = model.value.copy(next = { count++ }) }
        compose.onNode(hasClickAction()).performClick()
        compose.runOnIdle { assertEquals(1, count) }
    }
}
