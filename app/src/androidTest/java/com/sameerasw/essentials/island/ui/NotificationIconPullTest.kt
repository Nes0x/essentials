package com.sameerasw.essentials.island.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationIconPullTest {
    @get:Rule val compose = createComposeRule()

    @Test fun downwardPullOpensOnceWithoutTakingTapHoldOrHorizontalSwipe() {
        var acceptsPull = true
        var longPull = false
        var opened = 0
        var taps = 0
        var holds = 0
        var horizontalDrags = 0
        val action = NotificationIconPull(accepts = { acceptsPull }, open = { opened++ }, requiresLongPull = { longPull })
        compose.setContent {
            CompositionLocalProvider(LocalNotificationIconPull provides action) {
                Box(
                    Modifier.size(144.dp).testTag("notificationIcon")
                        .notificationIconPull(enabled = true)
                        .pointerInput(Unit) {
                            detectTapGestures(onLongPress = { holds++ }, onTap = { taps++ })
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragEnd = { horizontalDrags++ },
                                onHorizontalDrag = { change, _ -> change.consume() },
                            )
                        },
                )
            }
        }

        val icon = compose.onNodeWithTag("notificationIcon")
        icon.performTouchInput { click() }
        icon.performTouchInput { longClick() }
        icon.performTouchInput { swipeLeft() }
        icon.performTouchInput { swipeUp() }
        compose.runOnIdle {
            assertEquals(1, taps)
            assertEquals(1, holds)
            assertEquals(1, horizontalDrags)
            assertEquals(0, opened)
        }
        icon.performTouchInput { swipeDown() }
        compose.runOnIdle {
            assertEquals(1, opened)
            assertEquals(1, taps)
            assertEquals(1, holds)
            assertEquals(1, horizontalDrags)
            acceptsPull = false
        }
        icon.performTouchInput { swipeDown() }
        compose.runOnIdle {
            assertEquals(1, opened)
            acceptsPull = true
            longPull = true
        }
        icon.performTouchInput { swipeDown(startY = height * .35f, endY = height * .65f) }
        compose.runOnIdle { assertEquals(1, opened) }
        icon.performTouchInput { swipeDown() }
        compose.runOnIdle { assertEquals(2, opened) }
    }
}
