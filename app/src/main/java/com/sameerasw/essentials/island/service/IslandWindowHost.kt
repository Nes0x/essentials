package com.sameerasw.essentials.island.service

import com.sameerasw.essentials.island.state.CameraAnchor
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.sameerasw.essentials.utils.HapticUtil
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.IntRect
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.model.PanelAction
import com.sameerasw.essentials.island.state.CameraGeometry
import com.sameerasw.essentials.island.ui.LocalNotificationIconPull
import com.sameerasw.essentials.island.ui.NotificationIconPull
import kotlin.math.roundToInt

class IslandWindowHost(
    private val context: Context,
    private val wm: WindowManager,
) {
    private var composeView: ComposeView? = null
    private var statusBarInsetsVisible: Boolean? = null
    internal var onStatusBarInsetsChanged: (() -> Unit)? = null

    fun statusBarVisible(): Boolean? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            statusBarInsetsVisible ?: composeView?.rootWindowInsets?.isVisible(WindowInsets.Type.statusBars())
        } else null

    private var drawRect: Rect? = null
    private var touchView: View? = null
    private var touchParams: WindowManager.LayoutParams? = null
    private var touchAdded = false
    private var geometry: CameraGeometry? = null
    private var targetBounds: IntRect? = null
    private var stage = IslandStage.Hidden
    private var textInput = false
    private var interactionsDisabled = false
    var maxWidthPx: Int = 0

    var hiddenTouch: ((MotionEvent) -> Boolean)? = null
    private var alwaysGestures = false
    private var gestureView: View? = null
    private var gestureParams: WindowManager.LayoutParams? = null
    private var gestureAdded = false
    private var gestureTouching = false

    // Fired for touches anywhere outside the island, via FLAG_WATCH_OUTSIDE_TOUCH.
    var onSurfaceTouch: ((Boolean) -> Unit)? = null
    var onOutsideTouch: (() -> Unit)? = null
    internal var onInteractiveBoundsChanged: (() -> Unit)? = null
    internal var interactiveBounds: EdgeRect? = null
        private set

    private var notificationEdgeZone: EdgeRect? = null
    internal var canOpenNotificationEdge: () -> Boolean = { false }
    internal var requiresLongNotificationPull: () -> Boolean = { false }
    private val notificationIconPull = NotificationIconPull(
        requiresLongPull = { requiresLongNotificationPull() },
        accepts = { start ->
            !textInput && !interactionsDisabled && canOpenNotificationEdge() &&
                notificationEdgeZone.acceptsNotificationIconPull(start.x, start.y)
        },
        open = { y ->
            if (canOpenNotificationEdge()) IslandShade.dispatch(PanelAction.SELECTED, y, fromEdge = true)
        },
    )

    private val density get() = context.resources.displayMetrics.density
    private val settleTouchWindow = Runnable { layoutTouchWindow() }
    private val touchPad get() = (8 * density).roundToInt()

    fun attach(geometry: CameraGeometry, content: @Composable () -> Unit): Boolean {
        this.geometry = geometry
        if (composeView != null) {
            layoutDrawWindow()
            return true
        }
        val compose = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setOnApplyWindowInsetsListener { view, insets ->
                    val visible = insets.isVisible(WindowInsets.Type.statusBars())
                    if (statusBarInsetsVisible != visible) {
                        statusBarInsetsVisible = visible
                        if (composeView === view) onStatusBarInsetsChanged?.invoke()
                    }
                    insets
                }
            }
            com.sameerasw.essentials.utils.ForceInvertUtils.optOut(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
            }
            setContent {
                val gated = HapticUtil.gate(LocalContext.current, LocalHapticFeedback.current)
                CompositionLocalProvider(
                    LocalHapticFeedback provides gated,
                    LocalNotificationIconPull provides notificationIconPull,
                ) { content() }
            }
        }
        val rect = currentRect() ?: return false
        if (!SharedOverlayWindow.attach(context, wm, SharedOverlayWindow.Layer.Island, compose, rect)) {
            Log.e(TAG, "Failed to add island to the shared overlay")
            return false
        }
        composeView = compose
        compose.requestApplyInsets()
        drawRect = rect
        return true
    }

    fun updateGeometry(geometry: CameraGeometry) {
        this.geometry = geometry
        layoutDrawWindow()
        layoutTouchWindow()
    }

    fun setTextInput(active: Boolean) {
        if (textInput == active) return
        textInput = active
        if (composeView == null) return
        val rect = currentRect() ?: return
        drawRect = rect
        SharedOverlayWindow.setRect(SharedOverlayWindow.Layer.Island, rect)
        if (active) {
            SharedOverlayWindow.setWindowRect(
                rect,
                focusable = true,
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED,
            )
        } else {
            SharedOverlayWindow.setWindowRect(null, focusable = false)
        }
        layoutTouchWindow()
    }

    fun setInteractionsDisabled(disabled: Boolean) {
        if (interactionsDisabled == disabled) return
        interactionsDisabled = disabled
        layoutTouchWindow()
    }

    fun setAlwaysGestures(enabled: Boolean) {
        if (alwaysGestures == enabled) return
        alwaysGestures = enabled
        layoutTouchWindow()
    }

    internal fun setNotificationEdgeZone(zone: EdgeRect?) {
        if (notificationEdgeZone == zone) return
        notificationEdgeZone = zone
        layoutTouchWindow()
    }

    fun onStageChanged(stage: IslandStage) {
        this.stage = stage
        layoutTouchWindow()
    }

    fun onTargetBoundsChanged(bounds: IntRect) {
        if (targetBounds == bounds) return
        targetBounds = bounds
        val host = composeView
        host?.removeCallbacks(settleTouchWindow)
        if (host == null || !touchAdded) layoutTouchWindow() else host.postDelayed(settleTouchWindow, TOUCH_SETTLE_MS)
    }

    fun detach() {
        composeView?.removeCallbacks(settleTouchWindow)
        if (textInput) SharedOverlayWindow.setWindowRect(null, focusable = false)
        textInput = false
        removeTouchWindow()
        removeGestureWindow()
        alwaysGestures = false
        SharedOverlayWindow.detach(SharedOverlayWindow.Layer.Island, composeView)
        composeView = null
        statusBarInsetsVisible = null
        drawRect = null
        targetBounds = null
        notificationEdgeZone = null
    }

    private fun baseParams(touchable: Boolean) = WindowManager.LayoutParams(
        1,
        1,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            (if (touchable) WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun currentRect(): Rect? {
        val geo = geometry ?: return null
        if (textInput) {
            val reach = maxWidthPx + 32 * density
            val width = if (geo.anchor == CameraAnchor.Center) reach.roundToInt().coerceAtMost(geo.screenWidth) else (reach * 2).roundToInt()
            val height = if (geo.screenWidth > geo.screenHeight) geo.screenHeight else (geo.screenHeight * 0.6f).roundToInt()
            val left = (geo.centerX - width / 2f).roundToInt()
            return Rect(left, 0, left + width, height)
        }
        val viewport = islandDrawViewport(geo)
        return Rect(viewport.left, viewport.top, viewport.right, viewport.bottom)
    }

    private fun layoutDrawWindow() {
        if (composeView == null) return
        val rect = currentRect() ?: return
        if (rect == drawRect) return
        drawRect = rect
        SharedOverlayWindow.setRect(SharedOverlayWindow.Layer.Island, rect)
        if (textInput) SharedOverlayWindow.setWindowRect(rect, focusable = true, softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun layoutGestureWindow() {
        val geo = geometry
        if (geo == null || drawRect == null || !alwaysGestures || (stage != IslandStage.Hidden && !gestureTouching) || textInput || interactionsDisabled) {
            removeGestureWindow()
            return
        }
        val lp = gestureParams ?: baseParams(touchable = true).also { gestureParams = it }
        val width = maxOf(geo.cameraSlotWidth + 48 * density, 96 * density).roundToInt()
        val moved = lp.moveTo(
            x = (geo.centerX - width / 2f).roundToInt(),
            y = geo.surfaceTop.roundToInt(),
            width = width,
            height = (geo.compactHeight + 8 * density).roundToInt(),
        )
        if (!moved && gestureAdded && gestureView?.isAttachedToWindow == true) return
        val view = gestureView ?: View(context).also { v ->
            v.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> gestureTouching = true
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        gestureTouching = false
                        v.post { layoutGestureWindow() }
                    }
                }
                hiddenTouch?.invoke(event) ?: false
            }
            gestureView = v
        }
        gestureAdded = placeWindow(view, lp, gestureAdded, "gesture")
    }

    private fun removeGestureWindow() {
        if (!gestureAdded) return
        try {
            gestureView?.let { wm.removeViewImmediate(it) }
        } catch (_: Exception) {
        }
        gestureAdded = false
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun layoutTouchWindow() {
        layoutGestureWindow()
        val draw = drawRect
        val bounds = targetBounds
        if (draw == null || bounds == null || stage == IslandStage.Hidden || textInput || interactionsDisabled) {
            removeTouchWindow()
            return
        }
        val interactive = EdgeRect(
            draw.left + bounds.left, draw.top + bounds.top, draw.left + bounds.right, draw.top + bounds.bottom,
        )
        val target = islandTouchBounds(interactive, touchPad, notificationEdgeZone)
        val lp = touchParams ?: baseParams(touchable = true).also { touchParams = it }
        val moved = lp.moveTo(
            x = target.left,
            y = target.top,
            width = target.width,
            height = target.height,
        )
        if (!moved && touchAdded && touchView?.isAttachedToWindow == true) {
            publishInteractiveBounds(interactive)
            return
        }
        val view = touchView ?: View(context).also { v ->
            v.setOnTouchListener { _, event -> forward(event) }
            touchView = v
        }
        touchAdded = placeWindow(view, lp, touchAdded, "touch")
        publishInteractiveBounds(interactive.takeIf { touchAdded })
    }

    private fun forward(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            onOutsideTouch?.invoke()
            return false
        }
        val target = composeView ?: return false
        val draw = drawRect ?: return false
        val touch = touchParams ?: return false
        val copy = MotionEvent.obtain(event)
        copy.offsetLocation((touch.x - draw.left).toFloat(), (touch.y - draw.top).toFloat())
        if (event.actionMasked == MotionEvent.ACTION_DOWN) onSurfaceTouch?.invoke(true)
        try {
            target.dispatchTouchEvent(copy)
        } finally {
            copy.recycle()
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                onSurfaceTouch?.invoke(false)
            }
        }
        return true
    }

    private fun WindowManager.LayoutParams.moveTo(x: Int, y: Int, width: Int, height: Int): Boolean {
        if (this.x == x && this.y == y && this.width == width && this.height == height) return false
        this.x = x
        this.y = y
        this.width = width
        this.height = height
        return true
    }

    private fun placeWindow(
        view: View,
        lp: WindowManager.LayoutParams,
        added: Boolean,
        name: String,
    ): Boolean {
        try {
            if (added) wm.updateViewLayout(view, lp) else wm.addView(view, lp)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to place island $name window, re-adding", e)
        }
        try {
            wm.removeViewImmediate(view)
        } catch (_: Exception) {
        }
        return try {
            wm.addView(view, lp)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to re-add island $name window", e)
            false
        }
    }

    private fun publishInteractiveBounds(bounds: EdgeRect?) {
        if (interactiveBounds == bounds) return
        interactiveBounds = bounds
        onInteractiveBoundsChanged?.invoke()
    }

    private fun removeTouchWindow() {
        publishInteractiveBounds(null)
        if (!touchAdded) return
        onSurfaceTouch?.invoke(false)
        try {
            touchView?.let { wm.removeViewImmediate(it) }
        } catch (_: Exception) {
        }
        touchAdded = false
    }

    private companion object {
        const val TAG = "IslandWindowHost"
        const val TOUCH_SETTLE_MS = 80L
    }
}
