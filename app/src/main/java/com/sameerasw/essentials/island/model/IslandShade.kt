package com.sameerasw.essentials.island.model

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.sameerasw.essentials.domain.model.NotificationActionItem

@Immutable
class ShadeEntry(
    val key: String,
    val appName: String,
    val title: String,
    val message: String,
    val fullMessage: String,
    val timestamp: Long,
    val accent: Color?,
    val image: android.graphics.Bitmap?,
    val actions: List<NotificationActionItem>,
    val dismissible: Boolean,
    val snoozable: Boolean,
    val conversation: Boolean,
    val thumbnail: android.graphics.Bitmap?,
    val badge: (@Composable (Dp) -> Unit)?,
    val shelfIcon: @Composable (Dp) -> Unit,
    val icon: @Composable (Dp) -> Unit,
)

@Immutable
class ShadeGroup(
    val key: String,
    val entries: List<ShadeEntry>,
    val collapsible: Boolean,
    val section: ShadeSection,
    val groupIcon: (@Composable (Dp) -> Unit)? = null,
)

enum class ShadeSection { Priority, Normal, Silent }

interface IslandShadeHost {
    fun onShadeOpened()
    fun onShadeClosed()
    fun open(key: String)
    fun dismiss(key: String)
    fun dismissGroup(keys: List<String>)
    fun snooze(key: String)
    fun undo()
    fun reply(key: String, action: NotificationActionItem, text: String)
    fun runAction(key: String, action: NotificationActionItem)
    fun clearAll()
}

object IslandShade {
    internal var gestures by mutableStateOf(NotificationGestures())
    internal var openPanel: ((PanelAction, Float, Boolean) -> Unit)? = null

    internal fun dispatch(action: PanelAction, origin: Float, fromEdge: Boolean = false): Boolean {
        if (action == PanelAction.DEFAULT) return false
        if (action != PanelAction.OFF) openPanel?.invoke(gestures.resolve(action), origin, fromEdge)
        return true
    }

    var isOpen by mutableStateOf(false)
        private set
    internal var fromEdge = false
        private set
    internal var quick = false
        private set
    var originPx by mutableFloatStateOf(0f)
        private set
    var groups by mutableStateOf(emptyList<ShadeGroup>())
    var backGesture by mutableStateOf<Float?>(null)
    var pull by mutableFloatStateOf(0f)
    var elasticity by mutableFloatStateOf(1f)
    var previewLines by mutableIntStateOf(2)
    var undoCount by mutableIntStateOf(0)
    var tapToExpand by mutableStateOf(false)
    var host: IslandShadeHost? = null
    var onOpenChanged: ((Boolean) -> Unit)? = null

    internal fun open(originPx: Float, fromEdge: Boolean = false, quick: Boolean = false) {
        val host = host ?: return
        if (isOpen) return
        this.originPx = originPx
        this.fromEdge = fromEdge
        this.quick = quick
        backGesture = null
        pull = 0f
        isOpen = true
        host.onShadeOpened()
        if (isOpen) onOpenChanged?.invoke(true)
    }

    fun close() {
        if (!isOpen) return
        isOpen = false
        host?.onShadeClosed()
        onOpenChanged?.invoke(false)
        fromEdge = false
        quick = false
    }
}

/** Captures the screen mode, not the list: notifications and rules can still update. */
internal fun <T, R> capturePanelVisibility(fullscreenAtOpen: Boolean, visible: (T, Boolean) -> R): (T) -> R =
    { item -> visible(item, fullscreenAtOpen) }

internal fun edgePanelCanStayOpen(enabled: Boolean, screenOff: Boolean, locked: Boolean): Boolean =
    enabled && !screenOff && !locked
