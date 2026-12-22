package com.sameerasw.essentials.island.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import com.sameerasw.essentials.island.service.EdgeDrag
import com.sameerasw.essentials.island.service.notificationEdgeDrag
import com.sameerasw.essentials.island.service.notificationEdgeOpenDistance

internal class NotificationIconPull(
    val accepts: (Offset) -> Boolean,
    val open: (Float) -> Unit,
    val requiresLongPull: () -> Boolean,
)

internal val LocalNotificationIconPull = staticCompositionLocalOf<NotificationIconPull?> { null }

/** The real bubble handles its touch; a second window would steal icon taps. */
@Composable
internal fun Modifier.notificationIconPull(enabled: Boolean): Modifier {
    val action = LocalNotificationIconPull.current ?: return this
    if (!enabled) return this
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { coordinates[0] = it }.pointerInput(action) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val layout = coordinates[0]?.takeIf { it.isAttached } ?: return@awaitEachGesture
            val start = layout.localToScreen(down.position)
            if (!start.isSpecified || !action.accepts(start)) return@awaitEachGesture
            val distance = notificationEdgeOpenDistance(density, viewConfiguration.touchSlop, action.requiresLongPull())
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.singleOrNull { it.id == down.id } ?: break
                if (!change.pressed || event.changes.any { it.id != down.id && it.pressed } ||
                    change.isConsumed || !layout.isAttached
                ) break
                val position = layout.localToScreen(change.position)
                if (!position.isSpecified) break
                val delta = position - start
                when (notificationEdgeDrag(delta.x, delta.y, distance)) {
                    EdgeDrag.OPEN -> {
                        if (action.accepts(start)) {
                            change.consume()
                            action.open(start.y)
                        }
                        break
                    }
                    EdgeDrag.CANCEL -> break
                    EdgeDrag.WAIT -> {
                        // A child or the existing horizontal recognizer can claim an earlier move.
                        val final = awaitPointerEvent(PointerEventPass.Final)
                        if (final.changes.any { it.id == down.id && it.isConsumed }) break
                    }
                }
            }
        }
    }
}
