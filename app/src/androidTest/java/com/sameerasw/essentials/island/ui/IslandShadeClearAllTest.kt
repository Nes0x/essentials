package com.sameerasw.essentials.island.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.NotificationActionItem
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.IslandShadeHost
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IslandShadeClearAllTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tappingClearAllOnceDispatchesClearAll() {
        val host = RecordingHost()
        val previousHost = compose.runOnIdle { IslandShade.host }
        try {
            compose.runOnIdle { IslandShade.host = host }
            compose.setContent { ShadeListActions(0.dp) }
            val label = InstrumentationRegistry.getInstrumentation()
                .targetContext.getString(R.string.label_clear_all)
            compose.onNodeWithText(label).performTouchInput { click() }
            compose.runOnIdle { assertEquals(1, host.clearCount) }
        } finally {
            compose.runOnIdle { IslandShade.host = previousHost }
        }
    }

    private class RecordingHost : IslandShadeHost {
        var clearCount = 0

        override fun clearAll() { clearCount++ }
        override fun onShadeOpened() = Unit
        override fun onShadeClosed() = Unit
        override fun open(key: String) = Unit
        override fun dismiss(key: String) = Unit
        override fun dismissGroup(keys: List<String>) = Unit
        override fun snooze(key: String) = Unit
        override fun undo() = Unit
        override fun reply(key: String, action: NotificationActionItem, text: String) = Unit
        override fun runAction(key: String, action: NotificationActionItem) = Unit
    }
}
